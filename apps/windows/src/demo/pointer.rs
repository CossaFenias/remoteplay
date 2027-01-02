//! The sole input worker owns the held state. No global keyboard hook.
use super::video;
use remoteplay_pairing::Host;
use remoteplay_pairing::pad::{Desktop, Reader};
use std::sync::atomic::Ordering;
use windows_sys::Win32::UI::Input::KeyboardAndMouse::*;
use windows_sys::Win32::UI::WindowsAndMessaging::{
    GetSystemMetrics, SM_CXVIRTUALSCREEN, SM_CYVIRTUALSCREEN, SM_XVIRTUALSCREEN, SM_YVIRTUALSCREEN,
};

fn mouse(flags: u32, dx: i32, dy: i32, wheel: u32) -> INPUT {
    INPUT {
        r#type: INPUT_MOUSE,
        Anonymous: INPUT_0 {
            mi: MOUSEINPUT {
                dx,
                dy,
                mouseData: wheel,
                dwFlags: flags,
                ..Default::default()
            },
        },
    }
}

fn key(code: u16, scan: u16, flags: u32) -> INPUT {
    INPUT {
        r#type: INPUT_KEYBOARD,
        Anonymous: INPUT_0 {
            ki: KEYBDINPUT {
                wVk: code,
                wScan: scan,
                dwFlags: flags,
                ..Default::default()
            },
        },
    }
}

fn submit(events: &[INPUT]) -> usize {
    // SAFETY: the slice contains initialised INPUTs with the matching union arm.
    // SendInput copies them synchronously and never retains the pointer.
    unsafe {
        SendInput(
            events.len() as u32,
            events.as_ptr(),
            size_of::<INPUT>() as i32,
        ) as usize
    }
}

struct Held<F: FnMut(&[INPUT]) -> usize> {
    bits: u8,
    send: F,
}
impl<F: FnMut(&[INPUT]) -> usize> Held<F> {
    fn set(&mut self, next: u8) -> bool {
        for i in 0..5 {
            let bit = 1 << i;
            if (self.bits ^ next) & bit == 0 {
                continue;
            }
            let up = next & bit == 0;
            let event = match i {
                0 => mouse(
                    if up {
                        MOUSEEVENTF_LEFTUP
                    } else {
                        MOUSEEVENTF_LEFTDOWN
                    },
                    0,
                    0,
                    0,
                ),
                1 => mouse(
                    if up {
                        MOUSEEVENTF_RIGHTUP
                    } else {
                        MOUSEEVENTF_RIGHTDOWN
                    },
                    0,
                    0,
                    0,
                ),
                _ => key(
                    [VK_CONTROL, VK_MENU, VK_SHIFT][i - 2],
                    0,
                    if up { KEYEVENTF_KEYUP } else { 0 },
                ),
            };
            if (self.send)(&[event]) == 1 {
                self.bits ^= bit;
            } else if !up {
                return false;
            }
        }
        self.bits == next
    }

    fn tap(&mut self, vk: u16, unit: u16, flags: u32) -> bool {
        let pair = [key(vk, unit, flags), key(vk, unit, flags | KEYEVENTF_KEYUP)];
        match (self.send)(&pair) {
            2 => true,
            1 => (self.send)(&pair[1..]) == 1,
            _ => false,
        }
    }

    fn apply(&mut self, r: Desktop) -> bool {
        let bits = r.buttons | r.modifiers << 2;
        if r.kind == 2 {
            if (self.send)(&[mouse(
                MOUSEEVENTF_MOVE | MOUSEEVENTF_ABSOLUTE | MOUSEEVENTF_VIRTUALDESK,
                r.x,
                r.y,
                0,
            )]) != 1
            {
                return false;
            }
        }
        if !self.set(bits) {
            return false;
        }
        match r.kind {
            1 => (self.send)(&[mouse(MOUSEEVENTF_MOVE, r.x, r.y, 0)]) == 1,
            3 => {
                let ext = if matches!(r.key, 33..=40 | 45..=46) {
                    KEYEVENTF_EXTENDEDKEY
                } else {
                    0
                };
                self.tap(r.key.into(), 0, ext)
            }
            4 => char::from_u32(r.x as u32).is_some_and(|c| {
                c.encode_utf16(&mut [0; 2])
                    .iter()
                    .all(|u| self.tap(0, *u, KEYEVENTF_UNICODE))
            }),
            5 => (self.send)(&[mouse(MOUSEEVENTF_WHEEL, 0, 0, r.x as u32)]) == 1,
            _ => true,
        }
    }
}
impl<F: FnMut(&[INPUT]) -> usize> Drop for Held<F> {
    fn drop(&mut self) {
        self.set(0);
    }
}

pub(super) fn run(reader: &mut Reader, host: &Host, media: &video::State) {
    let mut held = Held {
        bits: 0,
        send: submit,
    };
    let initial = host.sources();
    while let Ok(mut report) = reader.next_desktop(host) {
        let id = media.config.lock().unwrap().0;
        let Some(item) = media
            .items
            .lock()
            .unwrap()
            .iter()
            .find(|i| i.id == initial.active && i.kind != 3)
            .copied()
        else {
            break;
        };
        if report.kind == 2 {
            // SAFETY: read-only virtual desktop metrics. Android already removed scale and bars.
            unsafe {
                report.x = axis(
                    report.x,
                    item.left,
                    item.width,
                    GetSystemMetrics(SM_XVIRTUALSCREEN),
                    GetSystemMetrics(SM_CXVIRTUALSCREEN),
                );
                report.y = axis(
                    report.y,
                    item.top,
                    item.height,
                    GetSystemMetrics(SM_YVIRTUALSCREEN),
                    GetSystemMetrics(SM_CYVIRTUALSCREEN),
                );
            }
        }
        if media.stop.load(Ordering::Acquire)
            || id != host.view().0
            || initial.epoch != host.sources().epoch
            || !held.apply(report)
        {
            break;
        }
    }
}

fn axis(point: i32, start: i32, size: u32, origin: i32, total: i32) -> i32 {
    let offset =
        i64::from(start - origin) * 65535 + i64::from(point) * i64::from(size.saturating_sub(1));
    (offset / i64::from((total - 1).max(1))).clamp(0, 65535) as i32
}

#[test]
fn negative_origin() {
    assert_eq!(axis(0, -1280, 1280, -1280, 3200), 0);
    assert_eq!(axis(65535, 0, 1920, -1280, 3200), 65535);
}

#[test]
fn release_on_exit() {
    let mut sent = 0;
    {
        let mut held = Held {
            bits: 0,
            send: |events: &[INPUT]| {
                sent += events.len();
                events.len()
            },
        };
        let report = Desktop {
            buttons: 3,
            modifiers: 7,
            ..Default::default()
        };
        assert!(held.apply(report));
        assert!(held.apply(report));
        assert_eq!(held.bits, 31);
    }
    assert_eq!(sent, 10);
}
