//! Development settings and local, bounded diagnostics. No trust fields.
use rusqlite::{Connection, params};
use serde::{Deserialize, Serialize};
use std::{
    fs,
    io::Write,
    path::{Path, PathBuf},
};

type Result<T> = std::result::Result<T, Box<dyn std::error::Error>>;
/// A normalised touch control. No executable or text payload.
#[derive(Serialize, Deserialize, Clone, Debug, PartialEq)]
#[serde(deny_unknown_fields)]
pub struct Button {
    /// Logical control ID.
    pub id: u8,
    /// Centre and diameter in thousandths of viewport.
    pub bounds: [u16; 3],
    /// Percentage.
    pub opacity: u8,
}
/// Only portable, non-sensitive preferences.
#[derive(Serialize, Deserialize, Clone, Debug, PartialEq)]
#[serde(deny_unknown_fields)]
pub struct Settings {
    /// Schema revision.
    pub version: u8,
    /// Language index.
    pub locale: u8,
    /// Light appearance.
    pub light: bool,
    /// Ctrl+Alt plus a function key.
    pub emergency: u8,
    /// Request notification suppression if supported.
    #[serde(default)]
    pub quiet: bool,
    /// Window rectangle in physical desktop coordinates, including display offset.
    #[serde(default)]
    pub rect: Option<[i32; 4]>,
    /// 0 ask, 1 tray, 2 exit.
    #[serde(default)]
    pub close_action: u8,
    /// 0 stay open, 1 minimise immediately, 2 after five seconds.
    #[serde(default)]
    pub on_connect: u8,
    /// Keep the server above other windows.
    #[serde(default)]
    pub pinned: bool,
    /// Keep the monitor awake during active video.
    #[serde(default)]
    pub wake: bool,
    /// Disabled notification categories (connection, performance, failure).
    #[serde(default)]
    pub silent: u8,
    /// Floating touch sticks.
    #[serde(default)]
    pub floating: bool,
    /// Logical touch layout.
    #[serde(default)]
    pub layout: Vec<Button>,
}
impl Default for Settings {
    fn default() -> Self {
        Self {
            version: 2,
            locale: 0,
            light: false,
            emergency: 9,
            quiet: false,
            rect: None,
            close_action: 0,
            on_connect: 0,
            pinned: false,
            wake: false,
            silent: 0,
            floating: false,
            layout: vec![],
        }
    }
}
impl Settings {
    fn validate(&self) -> Result<()> {
        if self.version != 2
            || self.locale > 2
            || self.close_action > 2
            || self.on_connect > 2
            || self.silent > 7
            || self.rect.is_some_and(|[x, y, w, h]| {
                x.unsigned_abs() > 100000
                    || y.unsigned_abs() > 100000
                    || !(360..=16384).contains(&w)
                    || !(520..=16384).contains(&h)
            })
            || !(1..=11).contains(&self.emergency)
            || self.layout.len() > 64
        {
            return Err("invalid settings".into());
        }
        for (i, b) in self.layout.iter().enumerate() {
            let [x, y, d] = b.bounds;
            if x > 1000
                || y > 1000
                || d == 0
                || d > 1000
                || b.opacity > 100
                || b.id >= 64
                || self.layout[..i].iter().any(|other| other.id == b.id)
            {
                return Err("invalid layout".into());
            }
        }
        Ok(())
    }
    /// Validate a complete JSON bundle before touching current settings.
    pub fn import(input: &[u8]) -> Result<Self> {
        if input.len() > 65536 {
            return Err("oversize".into());
        }
        let s: Self = serde_json::from_slice(input)?;
        s.validate()?;
        Ok(s)
    }
    /// Versioned interchange format.
    pub fn export(&self) -> Result<Vec<u8>> {
        self.validate()?;
        Ok(serde_json::to_vec_pretty(self)?)
    }
    /// Read TOML. Preserve the exact old file before migration.
    pub fn load(dir: &Path) -> Result<Self> {
        let p = dir.join("settings.toml");
        if !p.try_exists()? {
            return Ok(Self::default());
        }
        if p.metadata()?.len() > 65536 {
            return Err("oversize".into());
        }
        let original = fs::read_to_string(&p)?;
        let mut s: Self = toml::from_str(&original)?;
        if s.version == 1 {
            atomic(&dir.join("settings.v1.bak"), original.as_bytes())?;
            s.version = 2;
            s.save(dir)?;
        }
        s.validate()?;
        Ok(s)
    }
    /// Stage a complete validated revision before atomic replacement.
    pub fn save(&self, dir: &Path) -> Result<()> {
        self.validate()?;
        fs::create_dir_all(dir)?;
        atomic(
            &dir.join("settings.toml"),
            toml::to_string_pretty(self)?.as_bytes(),
        )
    }
}
fn atomic(p: &Path, bytes: &[u8]) -> Result<()> {
    let temp = p.with_extension(format!("{}.tmp", std::process::id()));
    let mut file = fs::File::create_new(&temp)?;
    let result = (|| {
        file.write_all(bytes)?;
        file.sync_all()?;
        drop(file);
        fs::rename(&temp, p)
    })();
    if result.is_err() {
        let _ = fs::remove_file(temp);
    }
    Ok(result?)
}

/// User-owned data directories. Trust belongs to the system vault.
pub fn folders(local: &Path, exe: &Path, portable: bool) -> (PathBuf, PathBuf) {
    let db = local.join("RemotePlay-RS-dev");
    (
        if portable {
            exe.join("RemotePlay-RS-dev")
        } else {
            db.clone()
        },
        db,
    )
}

/// Only enumerated events can reach diagnostics.
#[derive(Clone, Copy)]
pub enum Event {
    /// Explicit admission.
    Connected,
    /// Local failure.
    Error,
    /// Observed performance sample.
    Performance,
    /// Disconnected normally.
    Ended,
    /// Trust removed.
    Revoked,
    /// Emergency stop.
    Emergency,
    /// Lease timeout.
    Timeout,
}

/// Session summary. Unobserved metrics remain NULL.
pub struct Summary {
    /// Public alias number, independent of credential bytes.
    pub device: u32,
    /// UTC epoch seconds.
    pub started: i64,
    /// Monotonic elapsed seconds.
    pub duration: u32,
    /// Applied profile bit.
    pub quality: Option<u8>,
    /// Mean round-trip milliseconds.
    pub latency: Option<u32>,
    /// Frames presented per second.
    pub fps: Option<u16>,
    /// Stop cause.
    pub reason: Event,
}
/// One local SQLite owner per worker.
pub struct History(Connection);
impl History {
    /// Open or upgrade atomically. SQLite rolls back uncommitted DDL on error.
    pub fn open(dir: &Path, now: i64) -> Result<Self> {
        fs::create_dir_all(dir)?;
        let mut db = Connection::open(dir.join("history.sqlite3"))?;
        let version: i32 = db.query_row("PRAGMA user_version", [], |r| r.get(0))?;
        if !(0..=2).contains(&version) {
            return Err("unsupported schema".into());
        }
        if version == 1 {
            let path = dir.join(format!("history-v1-{now}.bak"));
            db.execute("VACUUM INTO ?1", [path.to_str().ok_or("path")?])?;
        }
        let tx = db.transaction()?;
        if version == 0 {
            tx.execute_batch("CREATE TABLE sessions(device INTEGER,started INTEGER,duration INTEGER,quality INTEGER,latency INTEGER,fps INTEGER,reason INTEGER);")?;
        }
        if version < 2 {
            tx.execute_batch("CREATE TABLE events(at INTEGER,kind INTEGER,value INTEGER); PRAGMA user_version=2;")?;
        }
        tx.execute("DELETE FROM events WHERE at <= ?1", [now - 2592000])?;
        tx.commit()?;
        Ok(Self(db))
    }
    /// Delete expired events even when the server stays open for weeks.
    pub fn expire(&self, now: i64) -> Result<()> {
        self.0
            .execute("DELETE FROM events WHERE at <= ?1", [now - 2592000])?;
        Ok(())
    }

    /// Build only from fixed keys, numeric counters and enumerated events.
    pub fn diagnostic(&self, values: [Option<u32>; 16], json: bool) -> Result<String> {
        let keys = [
            "cpu_pct",
            "ram_pct",
            "gpu_peak_pct",
            "video_encode_peak_pct",
            "video_kbps",
            "worker_ms",
            "send_us",
            "encoder_code",
            "hevc",
            "adb_state",
            "audio_state",
            "pad_error",
            "capabilities",
            "acquire_us",
            "convert_submit_us",
            "simultaneous_audio",
        ];
        let mut data = serde_json::json!({
            "version":env!("CARGO_PKG_VERSION"),"arch":std::env::consts::ARCH,
            "debug":false,"recent_errors":self.0.query_row(
                "SELECT count(*) FROM events WHERE kind=?1", [Event::Error as i32], |r| r.get::<_,u32>(0))?
        });
        for (key, value) in keys.into_iter().zip(values) {
            data[key] = value.into();
        }
        if json {
            return Ok(serde_json::to_string_pretty(&data)?);
        }
        Ok(data
            .as_object()
            .unwrap()
            .iter()
            .map(|(k, v)| format!("{k}={v}\n"))
            .collect())
    }

    /// Record numeric local metrics or fixed event codes only.
    pub fn event(&self, at: i64, kind: Event, value: Option<u32>) -> Result<()> {
        self.0.execute(
            "INSERT INTO events VALUES(?,?,?)",
            params![at, kind as i32, value],
        )?;
        Ok(())
    }
    /// Record a completed session.
    pub fn finish(&self, s: Summary) -> Result<()> {
        self.0.execute(
            "INSERT INTO sessions VALUES(?,?,?,?,?,?,?)",
            params![
                s.device,
                s.started,
                s.duration,
                s.quality,
                s.latency,
                s.fps,
                s.reason as i32
            ],
        )?;
        Ok(())
    }
    /// Delete exactly one category.
    pub fn clear(&self, events: bool) -> Result<()> {
        self.0.execute(
            if events {
                "DELETE FROM events"
            } else {
                "DELETE FROM sessions"
            },
            [],
        )?;
        Ok(())
    }
    /// Expose counts without exposing sensitive content.
    pub fn counts(&self) -> Result<(u32, u32)> {
        Ok(self.0.query_row(
            "SELECT (SELECT count(*) FROM sessions),(SELECT count(*) FROM events)",
            [],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )?)
    }
}
