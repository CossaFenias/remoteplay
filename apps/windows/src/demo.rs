//! Internal prototype adapter. This module is absent without the visual-demo feature.

use std::cell::RefCell;
use std::rc::Rc;
use std::time::Duration;

use slint::{ComponentHandle, LogicalPosition, LogicalSize, Timer, TimerMode};

mod local;
#[allow(unsafe_code)]
mod platform;
mod review;
#[allow(unsafe_code)]
mod video;

slint::slint! {
    export { Server } from "ui/server.slint";
}

struct Simulation {
    history: Vec<slint::SharedString>,
    remaining: u32,
}

impl Simulation {
    fn reset(&mut self, ui: &Server) {
        self.history.clear();
        self.remaining = 120;
        ui.set_time_left("2:00".into());
        ui.set_live(false);
        ui.set_page("waiting".into());
        ui.set_trust(false);
    }

    fn tick(&mut self, ui: &Server) {
        if ui.get_live() || self.remaining == 0 || ui.get_page() == "stopped" {
            return;
        }
        self.remaining -= 1;
        ui.set_time_left(format!("{}:{:02}", self.remaining / 60, self.remaining % 60).into());
        if self.remaining == 0 && ui.get_page() == "waiting" {
            ui.set_page("expired".into());
        }
    }

    fn connect(&mut self, ui: &Server, usb: bool) {
        self.history.clear();
        ui.set_live(true);
        ui.set_usb(usb);
        ui.set_page("connected".into());
    }

    fn home(&mut self, ui: &Server) {
        self.history.clear();
        let page = if ui.get_live() {
            "connected"
        } else if self.remaining == 0 {
            "expired"
        } else {
            "waiting"
        };
        ui.set_page(page.into());
    }

    fn act(&mut self, ui: &Server, action: &str) {
        let page = ui.get_page();
        match action {
            "exit-demo" => {
                let _ = ui.hide();
            }
            "language" => ui.set_locale(if ui.get_locale() == 0 { 2 } else { 0 }),
            "locale" => ui.set_locale((ui.get_locale() + 1) % 3),
            "theme" => ui.set_light(!ui.get_light()),
            "contrast" => ui.set_contrast(!ui.get_contrast()),
            "home" => self.home(ui),
            "back" => {
                if let Some(previous) = self.history.pop() {
                    ui.set_page(previous);
                    if ui.get_page() == "waiting" && self.remaining == 0 {
                        self.home(ui);
                    }
                } else if page != "stopped" {
                    self.home(ui);
                }
            }
            "renew" => self.reset(ui),
            "expire" if page == "waiting" => {
                self.remaining = 0;
                self.home(ui);
            }
            "wifi" | "usb" if page == "waiting" => self.connect(ui, action == "usb"),
            "monitor" => ui.set_second(!ui.get_second()),
            "audio" => ui.set_phones(!ui.get_phones()),
            "manual" => ui.set_manual(!ui.get_manual()),
            "cursor" => ui.set_cursor(!ui.get_cursor()),
            "trust" => ui.set_trust(!ui.get_trust()),
            "confirm" if page == "request" => self.connect(ui, false),
            "confirm" if page == "end" => self.reset(ui),
            "confirm" if page == "quit" => {
                self.reset(ui);
                ui.set_page("stopped".into());
            }
            "controls" | "diagnostics" => ui.set_page(action.into()),
            "end" if !ui.get_live() => {}
            "request" if ui.get_live() || self.remaining == 0 || page == "stopped" => {}
            "tray" | "quit" | "end" | "preferences" | "request" => {
                if page != action && !self.history.iter().any(|prior| prior.as_str() == action) {
                    self.history.push(page);
                    ui.set_page(action.into());
                }
            }
            _ => {}
        }
    }
}

fn bind(ui: &Server) -> Rc<RefCell<Simulation>> {
    let session = Rc::new(RefCell::new(Simulation {
        history: Vec::new(),
        remaining: 120,
    }));
    let state = session.clone();
    let weak = ui.as_weak();
    ui.on_act(move |action| {
        if let Some(ui) = weak.upgrade() {
            state.borrow_mut().act(&ui, action.as_str());
        }
    });
    let weak = ui.as_weak();
    ui.on_drag(move |dx, dy| {
        if let Some(ui) = weak.upgrade() {
            let w = ui.window();
            let p = w.position().to_logical(w.scale_factor());
            w.set_position(LogicalPosition::new(p.x + dx, p.y + dy));
        }
    });
    let weak = ui.as_weak();
    ui.on_resize(move |dx, dy| {
        if let Some(ui) = weak.upgrade() {
            let w = ui.window();
            let s = w.size().to_logical(w.scale_factor());
            w.set_size(LogicalSize::new(
                (s.width + dx).max(360.0),
                (s.height + dy).max(520.0),
            ));
        }
    });
    session
}

pub(super) fn run() -> Result<(), Box<dyn std::error::Error>> {
    if std::env::args().nth(1).as_deref() == Some("--audit") {
        return review::run();
    }
    let ui = Server::new()?;
    let state = bind(&ui);
    if std::env::args().nth(1).as_deref() == Some("--wifi") {
        return wifi(&ui, &std::env::args().nth(2).ok_or("Missing LAN address")?);
    }
    let weak = ui.as_weak();
    let timer = Timer::default();
    timer.start(TimerMode::Repeated, Duration::from_secs(1), move || {
        if let Some(ui) = weak.upgrade() {
            state.borrow_mut().tick(&ui);
        }
    });
    ui.run()?;
    Ok(())
}

fn wifi(ui: &Server, ip: &str) -> Result<(), Box<dyn std::error::Error>> {
    use remoteplay_core::data::{History, Settings, folders};
    use remoteplay_pairing::Host;
    use remoteplay_pairing::access::utc;
    use std::{
        path::PathBuf,
        sync::{Arc, Mutex, mpsc},
    };
    let exe = std::env::current_exe()?;
    let base = PathBuf::from(std::env::var("LOCALAPPDATA")?);
    let (dir, db) = folders(
        &base,
        exe.parent().ok_or("path")?,
        std::env::args().any(|a| a == "--portable"),
    );
    let settings = Settings::load(&dir)?;
    let history = History::open(&db, utc() as i64)?;
    let host = Arc::new(Host::protected(
        ip.parse()?,
        &platform::read()?,
        platform::save,
    )?);
    host.lock(true);
    let view = Arc::new(Mutex::new(local::View {
        settings,
        counts: (0, 0),
        error: false,
        conflict: false,
        revision: 0,
    }));
    let (tx, rx) = mpsc::sync_channel(8);
    let worker = {
        let host = host.clone();
        let view = view.clone();
        std::thread::spawn(move || local::run(host, dir, history, view, rx))
    };
    let media = Arc::new(video::State::default());
    let encoder = {
        let host = host.clone();
        let media = media.clone();
        std::thread::spawn(move || video::run(host, media))
    };
    ui.set_network(true);
    ui.set_address(ip.into());
    let weak = ui.as_weak();
    let h = host.clone();
    let seen = Rc::new(std::cell::Cell::new(u64::MAX));
    let generation = seen.clone();
    let controls = media.clone();
    let feedback = media.clone();
    ui.on_act(move |action| {
        if let Some(ui) = weak.upgrade() {
            match action.as_str() {
                "trust" => ui.set_trust(!ui.get_trust()),
                "back" if ui.get_advanced() => ui.set_advanced(false),
                "share" | "engine" | "backend" | "video-reset" | "v1" | "v2" | "v4" | "v8"
                | "v16" | "v32"
                    if ui.get_live() =>
                {
                    let mut c = controls.config.lock().unwrap();
                    if c.0 != generation.get() {
                        return;
                    }
                    match action.as_str() {
                        "share" if c.1 == 0 => {
                            c.4 = video::primary();
                            c.1 = 1;
                        }
                        "share" => c.1 = 0,
                        "backend" if c.1 != 0 => c.1 = c.1 % 3 + 1,
                        "backend" => (),
                        "engine" => c.2 = (c.2 + 1) % 3,
                        "video-reset" => *c = (c.0, 0, 0, 0, 0),
                        _ => c.3 ^= action.as_str()[1..].parse::<u32>().unwrap(),
                    }
                    ui.set_source_mode(c.1 as i32);
                    ui.set_engine(c.2 as i32);
                    ui.set_options(c.3 as i32);
                }
                "manage" | "preferences" => ui.set_manage(!ui.get_manage()),
                "next-device" => ui.set_selection((ui.get_selection() + 1) % ui.get_total().max(1)),
                "back" if ui.get_manage() => ui.set_manage(false),
                "confirm" if ui.get_page() == "request" => {
                    let _ = tx.try_send(local::Command(
                        "approve".into(),
                        0,
                        generation.get(),
                        ui.get_trust(),
                    ));
                }
                "back" if ui.get_page() == "request" => h.decide(generation.get(), false),
                "end" | "renew" => h.decide(generation.get(), false),
                "language" | "locale" | "theme" | "key" | "export" | "import" | "defaults"
                | "erase-events" | "erase-history" | "revoke" | "quiet" | "0" | "1" | "2" | "3"
                | "4" | "5" | "6" => {
                    let op = if action == "language" {
                        "locale"
                    } else {
                        action.as_str()
                    };
                    let _ = tx.try_send(local::Command(
                        op.into(),
                        ui.get_selection() as usize,
                        generation.get(),
                        false,
                    ));
                }
                "contrast" => ui.set_contrast(!ui.get_contrast()),

                "tray" | "exit-demo" => {
                    let _ = ui.hide();
                }
                _ => {}
            }
        }
    });
    let weak = ui.as_weak();
    let timer = Timer::default();
    let mut started = std::time::Instant::now();
    timer.start(TimerMode::Repeated, Duration::from_millis(200), move || {
        if let Some(ui) = weak.upgrade() {
            let (id, left, peer, active) = host.view();
            let changed = seen.replace(id) != id;
            ui.set_video_status(*feedback.status.lock().unwrap());
            if changed {
                *feedback.config.lock().unwrap() = (id, 0, 0, 0, 0);
                ui.set_advanced(false);
                ui.set_engine(0);
                ui.set_source_mode(0);
                ui.set_options(0);
                ui.set_trust(false);
                ui.set_manage(false);
            }
            let (count, mask, auto, last) = host.device(ui.get_selection() as usize);
            if ui.get_selection() as usize >= count {
                ui.set_selection(0);
            }
            ui.set_total(count as i32);
            ui.set_rights(mask.into());
            ui.set_auto_login(auto);
            ui.set_age((utc().saturating_sub(last) / 60).min(i32::MAX as u64) as i32);
            if let Ok(v) = view.try_lock() {
                ui.set_light(v.settings.light);
                ui.set_locale(v.settings.locale.into());
                ui.set_emergency(v.settings.emergency.into());
                ui.set_problem(v.error || v.conflict);
                ui.set_quiet(v.settings.quiet);
                ui.set_sessions(v.counts.0 as i32);
                ui.set_events(v.counts.1 as i32);
                ui.set_revision(v.revision as i32);
            }
            if changed && peer.is_none() {
                let (n, y) = host.qr();
                let mut rgb = slint::SharedPixelBuffer::<slint::Rgb8Pixel>::new(n as u32, n as u32);
                for (p, c) in rgb.make_mut_bytes().chunks_exact_mut(3).zip(y) {
                    p.fill(c);
                }
                ui.set_code(slint::Image::from_rgb8(rgb));
            }
            if !active || changed {
                started = std::time::Instant::now();
            }
            let seconds = if active {
                started.elapsed().as_secs()
            } else {
                left
            };
            ui.set_time_left(format!("{}:{:02}", seconds / 60, seconds % 60).into());
            ui.set_live(active);
            ui.set_peer(peer.map(|p| p.to_string()).unwrap_or_default().into());
            ui.set_page(
                if active {
                    "paired"
                } else if peer.is_some() {
                    "request"
                } else {
                    "waiting"
                }
                .into(),
            );
        }
    });
    let result = ui.run();
    media.stop.store(true, std::sync::atomic::Ordering::Release);
    let _ = encoder.join();
    drop(timer);
    ui.on_act(|_| {});
    let _ = worker.join();
    result?;
    Ok(())
}
