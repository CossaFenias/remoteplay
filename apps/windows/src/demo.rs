//! Internal prototype adapter. This module is absent without the visual-demo feature.

use std::cell::RefCell;
use std::rc::Rc;
use std::time::Duration;

use slint::{ComponentHandle, LogicalPosition, LogicalSize, Timer, TimerMode};

mod review;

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
    use remoteplay_pairing::Host;
    let host = Rc::new(Host::start(ip.parse()?)?);
    ui.set_network(true);
    ui.set_address(ip.into());
    let weak = ui.as_weak();
    let h = host.clone();
    let seen = Rc::new(std::cell::Cell::new(u64::MAX));
    let generation = seen.clone();
    ui.on_act(move |action| {
        if let Some(ui) = weak.upgrade() {
            match action.as_str() {
                "confirm" if ui.get_page() == "request" => h.decide(generation.get(), true),
                "back" if ui.get_page() == "request" => h.decide(generation.get(), false),
                "end" | "renew" => h.decide(generation.get(), false),
                "language" | "locale" => ui.set_locale((ui.get_locale() + 1) % 3),
                "contrast" => ui.set_contrast(!ui.get_contrast()),
                "theme" | "preferences" => ui.set_light(!ui.get_light()),
                "tray" | "exit-demo" => {
                    let _ = ui.hide();
                }
                _ => {}
            }
        }
    });
    let weak = ui.as_weak();
    let timer = Timer::default();
    timer.start(TimerMode::Repeated, Duration::from_millis(200), move || {
        if let Some(ui) = weak.upgrade() {
            let (id, left, peer, active) = host.view();
            if seen.replace(id) != id && peer.is_none() {
                let (n, y) = host.qr();
                let mut rgb = slint::SharedPixelBuffer::<slint::Rgb8Pixel>::new(n as u32, n as u32);
                for (p, c) in rgb.make_mut_bytes().chunks_exact_mut(3).zip(y) {
                    p.fill(c);
                }
                ui.set_code(slint::Image::from_rgb8(rgb));
            }
            ui.set_time_left(format!("{}:{:02}", left / 60, left % 60).into());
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
    ui.run()?;
    Ok(())
}
