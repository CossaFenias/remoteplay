//! Local session observer and data worker. No UI calls from this thread.
use super::platform;
use remoteplay_core::data::{Event, History, Settings, Summary};
use remoteplay_pairing::{Host, access::utc};
use std::{
    path::PathBuf,
    sync::{Arc, Mutex, mpsc},
    time::{Duration, Instant},
};

pub(super) struct View {
    pub settings: Settings,
    pub counts: (u32, u32),
    pub error: bool,
    pub conflict: bool,
    pub revision: u64,
    pub rect: Option<[i32; 4]>,
}
pub(super) struct Command(pub String, pub usize, pub u64, pub bool);

pub(super) fn run(
    host: Arc<Host>,
    dir: PathBuf,
    history: History,
    view: Arc<Mutex<View>>,
    rx: mpsc::Receiver<Command>,
    media: Arc<super::video::State>,
) {
    let mut shortcut = platform::Shortcut::new();
    let mut prefs = view.lock().unwrap().settings.clone();
    view.lock().unwrap().conflict = !shortcut.bind(prefs.emergency);
    let mut session: Option<(u64, Instant, u32, u64)> = None;
    let mut reason = Event::Ended;
    let mut purge = Instant::now();
    let mut retry = Instant::now();
    loop {
        if Instant::now() >= purge {
            if let Some(sample) = media.rates.lock().unwrap()[0] {
                let _ = history.event(utc() as i64, Event::Performance, Some(sample));
            }
            if history.expire(utc() as i64).is_err() {
                view.lock().unwrap().error = true;
            }
            purge = Instant::now() + Duration::from_secs(60);
        }
        if host.waiting() && Instant::now() >= retry {
            retry = Instant::now() + Duration::from_secs(3);
            if let Some(ip) = super::shell::address().and_then(|s| s.parse().ok()) {
                let _ = host.attach_lan(ip);
            }
        }
        if shortcut.check(&host) && session.is_some() {
            reason = Event::Emergency;
        }
        let command = rx.recv_timeout(Duration::from_millis(100));
        let done = matches!(command, Err(mpsc::RecvTimeoutError::Disconnected));
        if let Ok(Command(action, i, id, flag)) = command {
            let result = (|| -> Result<(), Box<dyn std::error::Error>> {
                let bundle = dir.join("preferences.json");
                let mut next = prefs.clone();
                match action.as_str() {
                    "approve" => {
                        if !host.approve(id, flag) {
                            return Err("approval failed".into());
                        }
                    }
                    "revoke" => {
                        let active = host.alias() == i as u32 + 1;
                        if !host.edit(i, 7) {
                            return Err("vault".into());
                        }
                        if active {
                            reason = Event::Revoked;
                        }
                    }
                    "report-json" | "report-txt" => {
                        use std::sync::atomic::Ordering::Relaxed;
                        let [cpu, ram, gpu, enc] = *media.counters.lock().unwrap();
                        let [kbps, worker, send, hevc] = *media.rates.lock().unwrap();
                        let status = *media.status.lock().unwrap();
                        let json = action == "report-json";
                        let [acquire, convert] = *media.phases.lock().unwrap();
                        let values = [
                            cpu,
                            ram,
                            gpu,
                            enc,
                            kbps,
                            worker,
                            send,
                            (status > 0).then_some(status as u32),
                            hevc,
                            Some(media.devices.status.load(Relaxed) as u32),
                            Some(media.audio.load(Relaxed).into()),
                            Some(media.pad_error.load(Relaxed).into()),
                            Some(media.capabilities.load(Relaxed).into()),
                            acquire,
                            convert,
                            Some(media.simultaneous.load(Relaxed).into()),
                        ];
                        history.expire(utc() as i64)?;
                        let report = history.diagnostic(values, json)?;
                        let path = dir.join(if json {
                            "diagnostics.json"
                        } else {
                            "diagnostics.txt"
                        });
                        std::fs::write(path, report)?;
                    }
                    "export" => {
                        std::fs::create_dir_all(&dir)?;
                        std::fs::write(bundle, prefs.export()?)?;
                    }
                    "import" => {
                        if bundle.metadata()?.len() > 65536 {
                            return Err("large".into());
                        }
                        next = Settings::import(&std::fs::read(bundle)?)?;
                    }
                    "erase-history" => history.clear(false)?,
                    "erase-events" => history.clear(true)?,
                    "defaults" => next = Settings::default(),
                    "locale" => next.locale = (next.locale + 1) % 3,
                    "theme" => next.light = !next.light,
                    "pin" => next.pinned = !next.pinned,
                    "wake" => next.wake = !next.wake,
                    "close-mode" => next.close_action = (next.close_action + 1) % 3,
                    "remember-tray" => next.close_action = 1,
                    "remember-exit" => next.close_action = 2,
                    "on-connect" => next.on_connect = (next.on_connect + 1) % 3,
                    "notify1" => next.silent ^= 1,
                    "notify2" => next.silent ^= 2,
                    "notify4" => next.silent ^= 4,
                    "quiet" => next.quiet = !next.quiet,
                    "key" => next.emergency = next.emergency % 11 + 1,
                    _ => {
                        if !host.edit(i, action.parse()?) {
                            return Err("policy".into());
                        }
                    }
                }
                if next != prefs {
                    if next.emergency != prefs.emergency && !shortcut.bind(next.emergency) {
                        view.lock().unwrap().conflict = true;
                        return Err("conflict".into());
                    }
                    if let Err(e) = next.save(&dir) {
                        shortcut.bind(prefs.emergency);
                        return Err(e);
                    }
                    prefs = next;
                    let mut v = view.lock().unwrap();
                    v.settings = prefs.clone();
                    v.conflict = !shortcut.bind(prefs.emergency);
                }
                Ok(())
            })();
            if result.is_err() {
                let _ = history.event(utc() as i64, Event::Error, None);
            }
            let mut v = view.lock().unwrap();
            v.error = result.is_err();
            v.revision += 1;
        }
        let (generation, _, _, active) = host.view();
        if session.is_some_and(|s| s.3 != generation || !active || done) {
            let (started, at, device, _) = session.take().unwrap();
            let duration = at.elapsed().as_secs() as u32;
            let saved = history.finish(Summary {
                device,
                started: started as i64,
                duration,
                quality: None,
                latency: None,
                fps: None,
                reason,
            });
            if saved.is_err() {
                view.lock().unwrap().error = true;
            }
            let _ = history.event(utc() as i64, reason, Some(duration));
            reason = Event::Ended;
        }
        if done {
            if let Some(rect) = view.lock().unwrap().rect {
                prefs.rect = Some(rect);
                let _ = prefs.save(&dir);
            }
            break;
        }
        if active && session.is_none() {
            session = Some((utc(), Instant::now(), host.alias(), generation));
            let _ = history.event(utc() as i64, Event::Connected, None);
        }
        if let Ok(counts) = history.counts() {
            view.lock().unwrap().counts = counts;
        }
    }
}
