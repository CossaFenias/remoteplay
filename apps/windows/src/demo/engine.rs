//! Shared host policy. Commands never contain a QR, key or device credential.
use super::{local, video};
use remoteplay_pairing::{Host, Restrictions};
use std::sync::mpsc::SyncSender;

pub(super) const HELP:&str="remoteplay.exe [--wifi PRIVATE_IPV4] [--portable] [--tray]
remoteplay.exe --demo | --version | --help
remoteplay.exe benchmark-video
remoteplay.exe status | diagnostics | show | server start | server stop | exit
remoteplay.exe pause | resume | disconnect | audio mute | audio unmute | audio both | audio android | input lock | input unlock
remoteplay.exe sources | source pattern | source primary | source ID | offer ID | cursor auto|on|off
remoteplay.exe profile auto|720p30|720p60|1080p30|1080p60|1440p60 | bitrate auto|1..30
remoteplay.exe devices | device N revoke | device N toggle image|audio|gamepad|desktop|source|quality|auto
remoteplay.exe approve GENERATION | deny GENERATION
Codes: 0 accepted, 2 syntax, 3 unavailable, 4 state, 5 operation failed.";

fn policy(mut r: Restrictions, cmd: &str) -> Option<Restrictions> {
    match cmd {
        "pause" => r.paused = true,
        "resume" => r.paused = false,
        "audio mute" => r.muted = true,
        "audio unmute" => r.muted = false,
        "input lock" => r.input_locked = true,
        "input unlock" => r.input_locked = false,
        _ => return None,
    }
    Some(r)
}

pub(super) fn execute(
    host: &Host,
    media: &video::State,
    tx: &SyncSender<local::Command>,
    id: u64,
    cmd: &str,
) -> (u8, String) {
    let (generation, _, peer, active) = host.view();
    let (online, locked, limits, rtt) = host.status();
    let deny = || (4, "Unavailable in the current state".into());
    let ok = || (0, "OK".into());
    let syntax = || (2, "Invalid command. See --help".into());
    let failed = || (5, "Operation failed".into());
    let queue = |op: &str, index: usize| {
        if tx
            .try_send(local::Command(op.into(), index, id, false))
            .is_ok()
        {
            (0, "Queued".into())
        } else {
            failed()
        }
    };
    let words: Vec<_> = cmd.split_ascii_whitespace().collect();
    match words.as_slice() {
        ["status"] | ["diagnostics"] => {
            let status = *media.status.lock().unwrap();
            let usb = host.using_usb();
            let source = host.sources().active;
            let (_, _, engine, options, _) = *media.config.lock().unwrap();
            let audio = media.audio.load(std::sync::atomic::Ordering::Relaxed);
            let both = media
                .simultaneous
                .load(std::sync::atomic::Ordering::Relaxed);
            let load = media.load.load(std::sync::atomic::Ordering::Relaxed);
            let applied = media.applied.lock().unwrap().clone();
            let pending = peer.is_some() && !active;
            return (
                0,
                format!(
                    "online={online} usb={usb} active={active} pending={pending} generation={generation} locked={locked} paused={} muted={} input_locked={} rtt_ms={rtt:?} source={source} encoder={engine} options={options} video={status} load={load} audio={audio} both={both} applied={applied}",
                    limits.paused, limits.muted, limits.input_locked
                ),
            );
        }
        ["sources"] if active && !locked => {
            let c = host.sources();
            let mut result = format!("active={} epoch={}", c.active, c.epoch);
            for r in c.rows {
                let kind = match r.kind {
                    2 => "primary",
                    3 => "window",
                    _ => "monitor",
                };
                result.push_str(&format!(
                    "\n{} {kind} {}x{} offered={}",
                    r.id, r.width, r.height, r.allowed
                ));
            }
            return (0, result);
        }
        ["devices"] => {
            let count = host.device(0).0;
            let mut result = format!("devices={count}");
            for i in 0..count {
                let (_, mask, auto, _) = host.device(i);
                result.push_str(&format!("\nAndroid {} mask={mask} auto={auto}", i + 1));
            }
            return (0, result);
        }
        ["server", "stop"] => return host.listen(false).map_or_else(|_| failed(), |_| ok()),
        ["server", "start"] if !locked => {
            return host.listen(true).map_or_else(|_| failed(), |_| ok());
        }
        _ => {}
    }
    if id != generation || locked {
        return deny();
    }
    match words.as_slice() {
        [verb @ ("approve" | "deny"), number] => {
            if number.parse::<u64>() != Ok(id) || peer.is_none() || active {
                return deny();
            }
            if *verb == "approve" {
                return queue("approve", 0);
            }
            host.decide(id, false);
            return ok();
        }
        ["device", n, rest @ ..] => {
            let Ok(index) = n.parse::<usize>() else {
                return syntax();
            };
            if index == 0 || index > host.device(0).0 {
                return deny();
            }
            let op = match rest {
                ["revoke"] => "revoke",
                ["toggle", resource] => match *resource {
                    "image" => "0",
                    "audio" => "1",
                    "gamepad" => "2",
                    "desktop" => "3",
                    "source" => "4",
                    "quality" => "5",
                    "auto" => "6",
                    _ => return syntax(),
                },
                _ => return syntax(),
            };
            return queue(op, index - 1);
        }
        _ => {}
    }
    if let Some(next) = policy(limits, cmd) {
        return if active && host.restrict(id, next) {
            ok()
        } else {
            deny()
        };
    }
    if let [key @ ("source" | "offer" | "cursor"), value] = words.as_slice() {
        if !active {
            return deny();
        }
        if *key == "cursor" {
            let mut cfg = media.config.lock().unwrap();
            if cfg.0 != id {
                return deny();
            }
            cfg.4 = match *value {
                "auto" => 0,
                "on" => 1,
                "off" => 2,
                _ => return syntax(),
            };
            return ok();
        }
        let selected = match *value {
            "pattern" => 0,
            "primary" => match host.sources().rows.iter().find(|r| r.kind == 2) {
                Some(row) => row.id,
                None => return deny(),
            },
            n => match n.parse::<u32>() {
                Ok(i) => i,
                Err(_) => return syntax(),
            },
        };
        return if host.choose(id, selected, *key == "offer") {
            ok()
        } else {
            deny()
        };
    }
    if let [key @ ("profile" | "bitrate"), value] = words.as_slice() {
        if !active || media.config.lock().unwrap().0 != id {
            return deny();
        }
        let mut setting = media.overrides.lock().unwrap();
        if *key == "profile" {
            setting.0 = match *value {
                "auto" => None,
                name => match video::NAMES[..5].iter().position(|v| *v == name) {
                    Some(i) => Some(i as u8),
                    None => return syntax(),
                },
            };
        } else {
            setting.1 = match *value {
                "auto" => None,
                number => match number.parse::<u8>() {
                    Ok(n @ 1..=30) => Some(n),
                    _ => return syntax(),
                },
            };
        }
        return ok();
    }
    match cmd {
        "disconnect" if !active => deny(),
        "disconnect" => {
            host.decide(id, false);
            ok()
        }
        "audio both" | "audio android" if active => {
            media
                .simultaneous
                .store(cmd == "audio both", std::sync::atomic::Ordering::Release);
            ok()
        }
        _ => syntax(),
    }
}

#[test]
fn session_commands() {
    let r = Restrictions::default();
    assert!(policy(r, "pause").unwrap().paused);
    assert_eq!(policy(policy(r, "pause").unwrap(), "resume"), Some(r));
    assert!(policy(r, "input lock").unwrap().input_locked);
    assert!(policy(r, "audio mute").unwrap().muted);
    assert!(policy(r, "pause now").is_none());
}
