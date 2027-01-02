//! Desktop actions shared by the live Slint page and native menu.
use super::{Server, engine, local, shell, video};
use remoteplay_pairing::Host;
use slint::ComponentHandle;
use std::{
    sync::{atomic::Ordering, mpsc::SyncSender},
    time::Instant,
};

pub(super) fn console(args: &[String]) -> Option<u8> {
    match args.first().map(String::as_str) {
        None | Some("--demo" | "--audit" | "--portable" | "--tray" | "--wifi") => return None,
        _ => {}
    }
    shell::console();
    if args == ["benchmark-video"] {
        return Some(video::benchmark());
    }
    if matches!(args[0].as_str(), "--help" | "help" | "-h") {
        println!("{}", engine::HELP);
        return Some(0);
    }
    if args[0] == "--version" {
        println!(
            "{} Server {}",
            remoteplay_core::PRODUCT,
            remoteplay_core::VERSION
        );
        return Some(0);
    }
    let (code, reply) = shell::call(&args.join(" "));
    println!("{reply}");
    Some(code)
}

pub(super) fn open(ui: &Server) {
    let _ = ui.show();
    ui.window().set_minimized(false);
}
fn hide(ui: &Server) {
    if ui.get_tray_ok() {
        let _ = ui.hide();
    } else {
        ui.window().set_minimized(true)
    }
}

pub(super) fn action(
    ui: &Server,
    host: &Host,
    media: &video::State,
    tx: &SyncSender<local::Command>,
    id: u64,
    action: &str,
) -> bool {
    let panel = |p: &str| {
        ui.set_manage(false);
        ui.set_advanced(false);
        ui.set_zoom(false);
        ui.set_panel(p.into());
    };
    let apply = |command: &str| {
        let (code, _) = engine::execute(host, media, tx, id, command);
        ui.set_action_error(code != 0);
    };
    match action {
        "preferences" | "diagnostics" | "quit" | "end" | "session" | "adb" => panel(action),
        "choose-adb" => media.devices.choose.store(true, Ordering::Relaxed),
        "next-usb" => {
            media.devices.index.fetch_add(1, Ordering::Relaxed);
        }
        "back" if !ui.get_panel().is_empty() => panel(""),
        "back" if ui.get_zoom() => ui.set_zoom(false),
        "done" => panel(""),
        "minimize" => ui.window().set_minimized(true),
        "close" => match ui.get_close_mode() {
            1 => hide(ui),
            2 => {
                let _ = slint::quit_event_loop();
            }
            _ => panel("close"),
        },
        "report-json" | "report-txt" | "remember-tray" | "remember-exit" | "close-mode"
        | "wake" | "pin" | "notify1" | "notify2" | "notify4" | "on-connect" => {
            if tx
                .try_send(local::Command(action.into(), 0, id, false))
                .is_err()
            {
                ui.set_action_error(true);
            } else if action == "remember-tray" {
                panel("");
                hide(ui);
            } else if action == "remember-exit" {
                let _ = slint::quit_event_loop();
            }
        }
        "startup" => {
            let ok = shell::startup(Some(!ui.get_startup()));
            ui.set_action_error(!ok);
            ui.set_startup(shell::startup(None));
        }
        "server" => apply(if ui.get_online() || ui.get_waiting_lan() || ui.get_usb() {
            "server stop"
        } else {
            "server start"
        }),
        "toggle-pause" => apply(if ui.get_paused() { "resume" } else { "pause" }),
        "route" => apply(if ui.get_simultaneous() {
            "audio android"
        } else {
            "audio both"
        }),
        "mute" => apply(if ui.get_muted() {
            "audio unmute"
        } else {
            "audio mute"
        }),
        "input" => apply(if ui.get_blocked() {
            "input unlock"
        } else {
            "input lock"
        }),
        "share" => {
            ui.set_choice(ui.get_current_id().max(0));
            panel("sources");
        }
        "next-source" => {
            let list = host.sources();
            let current = ui.get_choice() as u32;
            let next = list
                .rows
                .iter()
                .position(|s| s.id == current)
                .map_or(0, |i| i + 1);
            ui.set_choice(list.rows.get(next).map_or(0, |s| s.id as i32));
        }
        "select-source" | "offer-source" => {
            let toggle = action == "offer-source";
            let ok = host.choose(id, ui.get_choice() as u32, toggle);
            ui.set_action_error(!ok);
            if ok && !toggle {
                panel("session");
            }
        }
        "cursor-mode" => apply(match ui.get_pointer_mode() {
            0 => "cursor on",
            1 => "cursor off",
            _ => "cursor auto",
        }),
        "exit-demo" | "exit" => {
            let _ = slint::quit_event_loop();
        }
        "disconnect" => {
            apply("disconnect");
            panel("");
        }
        "advanced" => {
            panel("");
            ui.set_advanced(true);
        }
        "devices" => {
            panel("");
            ui.set_manage(true);
        }
        _ => return false,
    }
    true
}

fn indicator(online: bool, active: bool, problem: bool, load: i32) -> u32 {
    if problem {
        4
    } else if !online {
        0
    } else if load != 0 {
        3
    } else if active {
        2
    } else {
        1
    }
}

pub(super) struct Desktop {
    pub shell: shell::Shell,
    pub first: bool,
    pub minimise: Option<Instant>,
    pub exit: Option<Instant>,
}
impl Desktop {
    pub fn tick(
        &mut self,
        ui: &Server,
        host: &Host,
        video: &video::State,
        tx: &SyncSender<local::Command>,
        id: u64,
    ) {
        let (online, locked, limits, rtt) = host.status();
        ui.set_marker(host.marker());
        let flags = video.capabilities.load(Ordering::Acquire);
        let check = |mask: u8| if flags & mask != 0 { "✓" } else { "—" };
        ui.set_capabilities(
            format!(
                "DX {} · AVC {} · HEVC {} · PCM {} · ViGEm {}",
                check(1),
                check(2),
                check(4),
                check(8),
                check(16)
            )
            .into(),
        );
        let show = |v: Option<u32>| v.map_or_else(|| "—".into(), |n| n.to_string());
        let [cpu, ram, gpu, enc] = video.counters.lock().unwrap().map(show);
        let [kbps, ms, send, _] = video.rates.lock().unwrap().map(show);
        ui.set_resources(format!("CPU {cpu}% · RAM {ram}% · GPU {gpu}% · ENC {enc}%").into());
        ui.set_throughput(format!("{kbps} kb/s · {ms} ms · TX {send} µs").into());
        let [acquire, convert] = video.phases.lock().unwrap().map(show);
        ui.set_phases(format!("{acquire} / {convert} µs").into());
        ui.set_online(online);
        ui.set_usb(host.using_usb());
        ui.set_waiting_lan(host.waiting() && !ui.get_usb());
        let devices = &video.devices;
        let status = devices.status.load(Ordering::Relaxed);
        let total = devices.total.load(Ordering::Relaxed);
        ui.set_adb_state(status as i32);
        ui.set_usb_count(total as i32);
        ui.set_usb_index((devices.index.load(Ordering::Relaxed) % total.max(1) + 1) as i32);
        let pin = if status == 3 { host.pin() } else { None };
        ui.set_usb_pin(
            pin.map(|p| format!("{} {}", &p[..3], &p[3..]))
                .unwrap_or_default()
                .into(),
        );
        ui.set_locked(locked);
        ui.set_paused(limits.paused);
        ui.set_muted(limits.muted);
        ui.set_simultaneous(video.simultaneous.load(Ordering::Relaxed));
        ui.set_sound_error(video.audio.load(Ordering::Relaxed) == 2);
        ui.set_pad_error(video.pad_error.load(Ordering::Acquire));
        ui.set_blocked(limits.input_locked);
        ui.set_latency(
            rtt.map_or_else(|| "—".to_string(), |ms| format!("{ms} ms"))
                .into(),
        );
        ui.set_alias(host.alias() as i32);
        let (_, source, engine, options, cursor) = *video.config.lock().unwrap();
        let catalog = host.sources();
        let selected = catalog.rows.iter().find(|s| s.id == catalog.active);
        let forced = cursor != 0 || selected.is_some_and(|s| s.kind == 3);
        ui.set_wgc_only(forced);
        ui.set_pointer_mode(cursor as i32);
        ui.set_source_mode(if selected.is_none() {
            0
        } else if forced {
            2
        } else {
            source.max(1) as i32
        });
        ui.set_current_id(catalog.active as i32);
        ui.set_current_kind(selected.map_or(0, |s| s.kind as i32));
        let items = video.items.lock().unwrap();
        if let Some(item) = items.iter().find(|s| s.id == ui.get_choice() as u32) {
            let end = item
                .name
                .iter()
                .position(|v| *v == 0)
                .unwrap_or(item.name.len());
            let name = String::from_utf16_lossy(&item.name[..end]);
            ui.set_choice_name(name.replace(['\r', '\n'], " ").into());
            ui.set_choice_size(format!("{} × {}", item.width, item.height).into());
            ui.set_choice_kind(item.kind as i32);
            ui.set_offered(catalog.rows.iter().any(|s| s.id == item.id && s.allowed));
        } else {
            ui.set_choice(0);
            ui.set_choice_name("".into());
            ui.set_choice_size("".into());
            ui.set_choice_kind(0);
            ui.set_offered(false);
        }
        drop(items);
        ui.set_engine(engine as i32);
        ui.set_options(options as i32);
        ui.set_applied(video.applied.lock().unwrap().as_str().into());
        ui.set_override_rate(video.overrides.lock().unwrap().1.unwrap_or_default().into());
        ui.set_load(video.load.load(Ordering::Relaxed).into());
        let error = ui.get_video_status() < 0
            || ui.get_problem()
            || ui.get_action_error()
            || video.power_error.load(Ordering::Relaxed);
        let level = indicator(online || ui.get_usb(), ui.get_live(), error, ui.get_load());
        ui.set_health(level as i32);
        let mut enabled = 0b111000011;
        if ui.get_live() && !locked {
            enabled |= 0b11100
        }
        if ui.get_page() == "waiting" && online && !locked {
            enabled |= 32
        }
        let category = match level {
            3 => 2,
            4 => 4,
            _ => 1,
        };
        let (tray, clicked) = self.shell.tray(
            level,
            enabled,
            ui.get_tray_labels().as_str(),
            ui.get_silent() & category == 0,
        );
        ui.set_tray_ok(tray);
        if self.first {
            self.first = false;
            if tray && std::env::args().any(|arg| arg == "--tray") {
                hide(ui)
            }
        }
        if !tray && !ui.window().is_visible() {
            open(ui)
        }
        if clicked != 0 && enabled & (1 << (clicked - 1)) != 0 {
            if !matches!(clicked, 2 | 3) {
                open(ui)
            }
            match clicked {
                1 => self.minimise = None,
                2 => ui.invoke_act("server".into()),
                3 => ui.invoke_act("toggle-pause".into()),
                4 => ui.invoke_act("end".into()),
                5 => ui.invoke_act("share".into()),
                6 => {
                    ui.invoke_act("done".into());
                    ui.set_zoom(true);
                }
                7 => ui.invoke_act("preferences".into()),
                8 => ui.invoke_act("diagnostics".into()),
                9 => ui.invoke_act("quit".into()),
                _ => {}
            }
        }
        if let Some(command) = self.shell.receive() {
            let (code, text) = match command.as_str() {
                "show" => {
                    open(ui);
                    (0, "OK".into())
                }
                "exit" => {
                    self.exit = Some(Instant::now());
                    (0, "Stopping".into())
                }
                _ => engine::execute(host, video, tx, id, &command),
            };
            self.shell.reply(code, &text);
        }
        if self.exit.is_some_and(|at| at.elapsed().as_millis() > 300) {
            let _ = slint::quit_event_loop();
        }
        if let Some(at) = self.minimise
            && Instant::now() >= at
        {
            if ui.get_live() {
                ui.window().set_minimized(true)
            }
            self.minimise = None;
        }
    }
}

#[test]
fn tray_priority() {
    assert_eq!(indicator(false, false, false, 0), 0);
    assert_eq!(indicator(true, false, false, 0), 1);
    assert_eq!(indicator(true, true, false, 0), 2);
    assert_eq!(indicator(true, true, false, 2), 3);
    assert_eq!(indicator(true, true, true, 1), 4);
}
