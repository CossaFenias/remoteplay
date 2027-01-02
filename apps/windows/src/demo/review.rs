//! Deterministic UI exercise on the same Slint component as the interactive demo.

use std::fs;
use std::rc::Rc;

use slint::platform::software_renderer::{MinimalSoftwareWindow, RepaintBufferType};
use slint::platform::{Key, Platform, PointerEventButton, WindowAdapter, WindowEvent};
use slint::{ComponentHandle, LogicalPosition, PhysicalSize, PlatformError, Rgb8Pixel};

use super::Server;

struct Review(Rc<MinimalSoftwareWindow>);

impl Platform for Review {
    fn create_window_adapter(&self) -> Result<Rc<dyn WindowAdapter>, PlatformError> {
        Ok(self.0.clone())
    }
}

fn click(ui: &Server, x: u32, y: u32, page: &str) {
    let position = LogicalPosition::new(x as f32, y as f32);
    let button = PointerEventButton::Left;
    ui.window()
        .dispatch_event(WindowEvent::PointerPressed { position, button });
    ui.window()
        .dispatch_event(WindowEvent::PointerReleased { position, button });
    ui.window().dispatch_event(WindowEvent::PointerExited);
    assert_eq!(ui.get_page().as_str(), page, "click at {x}, {y}");
}

fn save(window: &MinimalSoftwareWindow, key: &str, width: u32, height: u32) {
    let stride = width as usize;
    window.set_size(PhysicalSize::new(width, height));
    let mut pixels = vec![Rgb8Pixel::default(); stride * height as usize];
    window.request_redraw();
    assert!(window.draw_if_needed(|renderer| {
        renderer.render(&mut pixels, stride);
    }));
    let mut ppm = format!("P6\n{width} {height}\n255\n").into_bytes();
    for px in pixels {
        ppm.extend([px.r, px.g, px.b]);
    }
    fs::write(format!("target/review/{key}.ppm"), ppm).unwrap();
}

pub(super) fn run() -> Result<(), Box<dyn std::error::Error>> {
    fs::create_dir_all("target/review")?;
    let window = MinimalSoftwareWindow::new(RepaintBufferType::NewBuffer);
    slint::platform::set_platform(Box::new(Review(window.clone())))?;
    let ui = Server::new()?;
    let session = super::bind(&ui);
    ui.show()?;
    let capture = |key: &str| save(&window, key, 360, 520);
    let tap = |x, y, page| click(&ui, x, y, page);

    assert_eq!(ui.get_locale(), 0);
    assert!(!ui.get_light());
    capture("2-3");
    tap(201, 491, "waiting");
    assert_eq!(ui.get_locale(), 2);
    capture("2-11");
    tap(201, 491, "waiting");
    tap(270, 491, "waiting");
    assert!(ui.get_contrast());
    capture("2-12");
    tap(270, 491, "waiting");
    tap(72, 394, "controls");
    tap(282, 287, "controls");
    assert!(ui.get_manual());
    tap(282, 287, "controls");
    assert!(!ui.get_manual());
    tap(80, 433, "waiting");
    tap(242, 396, "diagnostics");
    capture("2-9");
    tap(262, 442, "waiting");
    for _ in 0..120 {
        session.borrow_mut().tick(&ui);
    }
    assert_eq!(ui.get_page(), "expired");
    capture("2-10");
    tap(126, 246, "waiting");
    tap(327, 26, "tray");
    capture("2-69");
    tap(231, 370, "tray");
    tap(231, 418, "quit");
    capture("2-71");
    tap(245, 350, "stopped");
    capture("2-7");
    tap(182, 260, "waiting");

    tap(80, 441, "connected");
    capture("2-4");
    tap(97, 371, "controls");
    capture("2-8");
    for y in [179, 227, 280, 338] {
        tap(298, y, "controls");
    }
    assert!(ui.get_second() && ui.get_phones() && ui.get_manual() && ui.get_cursor());
    capture("2-72");
    tap(259, 437, "end");
    capture("2-70");
    tap(99, 352, "controls");
    tap(263, 434, "end");
    tap(239, 353, "waiting");

    // The idle reference retains all four choices from the previous session.
    tap(72, 394, "controls");
    assert!(ui.get_second() && ui.get_phones() && ui.get_manual() && ui.get_cursor());
    capture("2-74");
    tap(205, 384, "controls");
    assert_eq!(ui.get_rate(), 16);
    tap(80, 433, "waiting");
    tap(260, 443, "connected");
    assert!(ui.get_usb());
    capture("2-4-usb");
    tap(263, 370, "diagnostics");
    capture("2-2135");
    tap(253, 440, "connected");
    tap(287, 29, "tray");
    capture("2-5");
    tap(233, 419, "quit");
    capture("2-6");
    tap(93, 350, "tray");
    tap(226, 333, "connected");
    tap(178, 436, "end");
    tap(250, 353, "waiting");
    tap(23, 23, "preferences");
    tap(111, 286, "request");
    tap(150, 299, "request");
    assert!(ui.get_trust());
    tap(232, 353, "connected");

    let press = |key: Key| {
        let text: slint::SharedString = key.into();
        ui.window()
            .dispatch_event(WindowEvent::KeyPressed { text: text.clone() });
        ui.window()
            .dispatch_event(WindowEvent::KeyReleased { text });
    };
    tap(98, 371, "controls");
    press(Key::RightArrow);
    assert_eq!(ui.get_rate(), 17);
    press(Key::LeftArrow);
    assert_eq!(ui.get_rate(), 16);
    press(Key::Escape);
    press(Key::F1);
    assert_eq!(ui.get_page(), "preferences");
    press(Key::F2);
    assert!(ui.get_light());
    press(Key::F3);
    assert_eq!(ui.get_locale(), 1);
    press(Key::Escape);
    assert_eq!(ui.get_page(), "connected");

    for locale in 0..3 {
        ui.set_locale(locale);
        for light in [false, true] {
            ui.set_light(light);
            for page in ["waiting", "connected", "controls", "diagnostics", "end"] {
                ui.set_live(page != "waiting");
                ui.set_page(page.into());
                let key = format!("variant-{locale}-{light}-{page}");
                save(&window, &key, 420, 580);
            }
        }
    }
    ui.set_network(true);
    ui.set_usb(false);
    ui.set_address("192.0.2.1".into());
    ui.set_peer("192.0.2.2".into());
    for locale in 0..3 {
        ui.set_locale(locale);
        for light in [false, true] {
            ui.set_light(light);
            for page in ["waiting", "request", "paired"] {
                ui.set_live(page == "paired");
                ui.set_page(page.into());
                capture(&format!("wifi-{locale}-{light}-{page}"));
            }
            ui.set_video_status(1);
            ui.set_applied("720p30 · H.264 · 4 Mb/s · CPU".into());
            ui.set_choice(2);
            ui.set_choice_kind(3);
            ui.set_choice_name("RemotePlay-RS".into());
            ui.set_choice_size("1280 × 720".into());
            ui.set_capabilities("DX ✓ · AVC ✓ · HEVC — · PCM ✓ · ViGEm —".into());
            ui.set_phases("350 / 153 µs".into());
            ui.set_resources("CPU 21% · RAM 52% · GPU 34% · ENC 15%".into());
            ui.set_throughput("8200 kb/s · 9 ms · TX 215 µs".into());
            ui.set_panel("sources".into());
            capture(&format!("wifi-{locale}-{light}-sources"));
            ui.set_panel("".into());
            ui.set_advanced(true);
            capture(&format!("wifi-{locale}-{light}-video"));
            ui.set_advanced(false);
            for page in [
                "preferences",
                "close",
                "session",
                "diagnostics",
                "end",
                "quit",
            ] {
                ui.set_panel(page.into());
                capture(&format!("wifi-{locale}-{light}-{page}"));
            }
            ui.set_panel("".into());
            ui.set_video_status(0);
            ui.set_applied("".into());
            ui.set_paused(true);
            capture(&format!("wifi-{locale}-{light}-paused"));
            ui.set_paused(false);
            ui.set_total(2);
            ui.set_rights(7);
            ui.set_emergency(9);
            ui.set_manage(true);
            capture(&format!("wifi-{locale}-{light}-devices"));
            ui.set_manage(false);
            ui.set_usb(true);
            capture(&format!("wifi-{locale}-{light}-usb-session"));
            ui.set_live(false);
            ui.set_usb(false);
            ui.set_page("waiting".into());
            ui.set_adb_state(3);
            ui.set_usb_pin("••• •••".into());
            capture(&format!("wifi-{locale}-{light}-usb-pin"));
            ui.set_adb_state(0);
            ui.set_usb_pin("".into());
            ui.set_panel("adb".into());
            capture(&format!("wifi-{locale}-{light}-adb"));
            ui.set_panel("".into());
        }
    }
    // Exercise the actual network title bar and the CLI policy without binding a LAN.
    let host = remoteplay_pairing::Host::protected(std::net::Ipv4Addr::UNSPECIFIED, &[], |_| true)?;
    let media = super::video::State::default();
    let (tx, _rx) = std::sync::mpsc::sync_channel(8);
    let actions = Rc::new(std::cell::RefCell::new(Vec::new()));
    let events = actions.clone();
    ui.on_act(move |event| events.borrow_mut().push(event.to_string()));
    ui.set_page("paired".into());
    ui.set_live(true);
    capture("check-host");
    tap(287, 29, "paired");
    tap(327, 26, "paired");
    tap(166, 310, "paired");
    assert_eq!(*actions.borrow(), ["minimize", "close", "toggle-pause"]);
    let dispatch = |cmd| super::desktop::action(&ui, &host, &media, &tx, 0, cmd);
    assert!(dispatch("close"));
    assert_eq!(ui.get_panel().as_str(), "close");
    assert!(dispatch("done"));
    assert!(dispatch("toggle-pause"));
    assert!(ui.get_action_error());
    assert_eq!(super::engine::execute(&host, &media, &tx, 0, "pause").0, 4);
    assert_eq!(
        super::engine::execute(&host, &media, &tx, 0, "server stop").0,
        0
    );
    assert!(dispatch("server"));
    assert!(!host.status().0);
    ui.hide()?;
    Ok(())
}
