use crate::session::{Error, Session, State};
use remoteplay_protocol::{AUDIO, GAMEPAD, KNOWN, Offer};
use std::time::Duration;

const LOCAL: Offer = Offer {
    app: [0, 1, 0],
    min: 1,
    max: 1,
    supported: KNOWN,
    required: AUDIO | GAMEPAD,
    profiles: [63, 2],
};

#[test]
fn reservation_expiry_and_stale_events() {
    let mut s = Session::default();
    s.reserve(1).unwrap();
    s.expire(1, Duration::from_secs(119));
    assert_eq!(s.reserve(2), Err(Error::Busy));
    s.expire(1, Duration::from_secs(120));
    s.reserve(2).unwrap();
    s.expire(1, Duration::from_secs(121));
    s.interrupt(1);
    assert_eq!(s.state(), &State::Pairing);
    assert_eq!(s.approve(1, LOCAL, LOCAL), Err(Error::State));
    s.close(2);
    s.close(2);
    assert_eq!(s.state(), &State::Waiting);
}

#[test]
fn reject_invalid_modes_and_retain_preference() {
    let mut s = Session::default();
    s.reserve(3).unwrap();
    let mut other = LOCAL;
    other.max = 0;
    assert!(matches!(
        s.approve(3, LOCAL, other),
        Err(Error::Version(..))
    ));
    other.max = 1;
    other.profiles = [32, 0];
    assert_eq!(s.approve(3, LOCAL, other), Err(Error::Unsupported));
    s.approve(3, LOCAL, LOCAL).unwrap();
    assert!(s.select(1, 2, false).is_err());
    assert!(s.select(3, 3, false).is_err());
    let desired = s.select(3, 2, true).unwrap();
    let fallback = s.select(3, 32, true).unwrap();
    let mut forged = desired;
    forged.features = 0;
    assert!(s.apply(3, desired, forged).is_err());
    assert!(s.apply(3, fallback, fallback).is_err());
    s.apply(3, desired, fallback).unwrap();
    assert_eq!(s.state(), &State::Streaming(desired, fallback));
    s.interrupt(3);
    assert!(s.apply(3, desired, desired).is_err());
}

#[cfg(feature = "local-data")]
#[test]
fn local_storage() -> Result<(), Box<dyn std::error::Error>> {
    use crate::data::*;
    use std::fs;
    let dir = std::env::temp_dir().join(format!(
        "rp-test-{}-{}",
        std::process::id(),
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)?
            .as_nanos()
    ));
    fs::create_dir(&dir)?;
    assert_ne!(
        folders(&dir, &dir.join("app"), true),
        folders(&dir, &dir.join("app"), false)
    );
    let mut s = Settings::load(&dir)?;
    assert!(!s.pinned && !s.wake && s.close_action == 0);
    s.rect = Some([i32::MIN, 0, 360, 520]);
    assert!(s.export().is_err());
    s.rect = Some([-1080, 20, 360, 520]);
    s.close_action = 1;
    s.layout.push(Button {
        id: 1,
        bounds: [400, 500, 100],
        opacity: 80,
    });
    s.save(&dir)?;
    let json = s.export()?;
    assert_eq!(Settings::import(&json)?, s);
    let mut invalid = serde_json::to_value(&s)?;
    invalid["trust"] = true.into();
    assert!(Settings::import(&serde_json::to_vec(&invalid)?).is_err());
    assert!(Settings::import(&[0; 65537]).is_err());
    s.layout[0].opacity = 101;
    assert!(s.save(&dir).is_err());
    assert_eq!(Settings::load(&dir)?.layout[0].opacity, 80);
    let p = dir.join("settings.toml");
    let old = "version=1\nlocale=1\nlight=true\nemergency=8";
    fs::write(&p, old)?;
    assert_eq!(Settings::load(&dir)?.version, 2);
    assert_eq!(fs::read_to_string(dir.join("settings.v1.bak"))?, old);
    let bad = old.replace("locale=1", "locale=7");
    fs::write(&p, &bad)?;
    assert!(Settings::load(&dir).is_err());
    assert_eq!(fs::read_to_string(p)?, bad);
    let h = History::open(&dir, 1)?;
    h.event(1, Event::Error, None)?;
    h.expire(2592000)?;
    assert_eq!(h.counts()?.1, 1);
    h.expire(2592001)?;
    assert_eq!(h.counts()?.1, 0);
    for json in [true, false] {
        let report = h.diagnostic([None; 12], json)?;
        assert!(report.contains("cpu_pct"));
        assert!(!report.contains("device") && !report.contains("address"));
        if json {
            let parsed: serde_json::Value = serde_json::from_str(&report)?;
            assert!(parsed["gpu_peak_pct"].is_null());
        }
    }
    h.event(3000000, Event::Performance, Some(30))?;
    h.finish(Summary {
        device: 1,
        started: 1,
        duration: 19,
        quality: Some(2),
        latency: Some(22),
        fps: Some(60),
        reason: Event::Ended,
    })?;
    drop(h);
    let h = History::open(&dir, 3000000)?;
    assert_eq!(h.counts()?, (1, 1));
    h.clear(false)?;
    assert_eq!(h.counts()?, (0, 1));
    h.clear(true)?;
    assert_eq!(h.counts()?, (0, 0));
    drop(h);
    let db = dir.join("history.sqlite3");
    rusqlite::Connection::open(&db)?.execute_batch("PRAGMA user_version=1;")?;
    assert!(History::open(&dir, 10).is_err());
    assert!(dir.join("history-v1-10.bak").exists());
    let conn = rusqlite::Connection::open(&db)?;
    assert_eq!(
        conn.query_row("PRAGMA user_version", [], |r| r.get::<_, i32>(0))?,
        1
    );
    conn.execute_batch("DROP TABLE events;")?;
    drop(conn);
    drop(History::open(&dir, 11)?);
    fs::remove_dir_all(dir)?;
    Ok(())
}
