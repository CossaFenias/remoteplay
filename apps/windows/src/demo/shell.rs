//! Native shell boundary. Only the Slint thread owns the hidden notification window.
use std::{ffi::c_void, net::Ipv4Addr, ptr::NonNull};

unsafe extern "C" {
    fn rp_shell() -> *mut c_void;
    fn rp_drop(handle: *mut c_void);
    fn rp_tray(handle: *mut c_void, state: u32, flags: u32, labels: *const u16, notify: i32)
    -> u32;
    fn rp_receive(handle: *mut c_void, buffer: *mut u8) -> u32;
    fn rp_reply(handle: *mut c_void, data: *const u8, len: u32);
    fn rp_call(data: *const u8, len: u32, out: *mut u8) -> u32;
    fn rp_console();
    fn rp_startup(enabled: i32, portable: i32) -> i32;
    fn rp_fit(rect: *mut i32);
    fn rp_lan() -> u32;
    fn rp_power(state: u32) -> i32;
}

pub(super) fn address() -> Option<String> {
    // SAFETY: copies an IPv4 value, never a pointer to the adapter list.
    let ip = unsafe { rp_lan() };
    (ip != 0).then(|| Ipv4Addr::from(ip).to_string())
}
pub(super) fn startup(enable: Option<bool>) -> bool {
    // SAFETY: value arguments only. The SDK obtains the path itself.
    unsafe {
        rp_startup(
            enable.map_or(-1, i32::from),
            std::env::args().any(|a| a == "--portable") as i32,
        ) != 0
    }
}
pub(super) fn fit(mut rect: [i32; 4]) -> [i32; 4] {
    // SAFETY: four validated physical coordinates, updated synchronously.
    unsafe { rp_fit(rect.as_mut_ptr()) };
    rect
}

#[derive(Default)]
pub(super) struct Power(u32);
impl Power {
    pub fn set(&mut self, active: bool, display: bool) -> bool {
        let mode = if active { 1 + u32::from(display) } else { 0 };
        if self.0 == mode {
            return true;
        }
        // SAFETY: the video worker alone changes its own execution state.
        if unsafe { rp_power(mode) } == 0 {
            return false;
        }
        self.0 = mode;
        true
    }
}
impl Drop for Power {
    fn drop(&mut self) {
        self.set(false, false);
    }
}

pub(super) struct Shell(NonNull<c_void>);
impl Shell {
    pub fn open() -> Option<Self> {
        // SAFETY: unique non-Send ownership of a window and first-instance pipe.
        NonNull::new(unsafe { rp_shell() }).map(Self)
    }
    pub fn tray(&mut self, state: u32, flags: u32, labels: &str, notify: bool) -> (bool, usize) {
        let mut slots = [0u16; 960];
        for (slot, label) in slots.chunks_exact_mut(96).zip(labels.split('|')) {
            for (item, ch) in slot[..95].iter_mut().zip(label.encode_utf16()) {
                *item = ch;
            }
        }
        // SAFETY: the native call copies all ten terminated slots synchronously.
        let r = unsafe { rp_tray(self.0.as_ptr(), state, flags, slots.as_ptr(), notify.into()) };
        (r & 256 != 0, (r & 255) as usize)
    }
    pub fn receive(&mut self) -> Option<String> {
        let mut data = [0; 256];
        // SAFETY: SDK reads one bounded message into the exclusive stack array.
        let n = unsafe { rp_receive(self.0.as_ptr(), data.as_mut_ptr()) } as usize;
        (n > 0).then(|| String::from_utf8_lossy(&data[..n]).into_owned())
    }
    pub fn reply(&mut self, status: u8, text: &str) {
        let mut data = vec![status];
        data.extend_from_slice(text.as_bytes());
        data.truncate(4096);
        // SAFETY: synchronous write of at most one pipe buffer. No retained reference.
        unsafe { rp_reply(self.0.as_ptr(), data.as_ptr(), data.len() as u32) }
    }
}
impl Drop for Shell {
    fn drop(&mut self) {
        // SAFETY: destructor runs once on the window's creating thread.
        unsafe { rp_drop(self.0.as_ptr()) }
    }
}

pub(super) fn call(command: &str) -> (u8, String) {
    let mut out = [0u8; 4096];
    if command.len() > 255 {
        return (2, "Invalid command".into());
    }
    // SAFETY: synchronous bounded request and response. No borrowed pointer escapes.
    let n = unsafe { rp_call(command.as_ptr(), command.len() as u32, out.as_mut_ptr()) } as usize;
    if n == 0 {
        return (3, "Server unavailable".into());
    }
    (out[0], String::from_utf8_lossy(&out[1..n]).into_owned())
}

pub(super) fn console() {
    // SAFETY: only attach to the calling terminal, never allocate a new one.
    unsafe { rp_console() }
}

#[test]
fn local_pipe() {
    let mut server = Shell::open().unwrap();
    assert!(Shell::open().is_none());
    let client = std::thread::spawn(|| call("status"));
    for _ in 0..100 {
        if let Some(cmd) = server.receive() {
            assert_eq!(cmd, "status");
            server.reply(0, "ready");
            break;
        }
        std::thread::sleep(std::time::Duration::from_millis(20));
    }
    assert_eq!(client.join().unwrap(), (0, "ready".to_string()));
}
