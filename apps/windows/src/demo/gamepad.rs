//! The device, library and transport are confined to one input worker.
use super::video;
use remoteplay_pairing::{
    Host,
    pad::{Device, State},
};
use std::ffi::c_void;
use std::ptr::NonNull;
use std::sync::Arc;
use std::sync::atomic::Ordering;
use std::time::Duration;

unsafe extern "C" {
    fn rp_pad_open() -> *mut c_void;
    fn rp_pad_send(device: *mut c_void, report: *const State) -> i32;
    fn rp_pad_close(device: *mut c_void);
}

struct Xbox(NonNull<c_void>);
impl Device for Xbox {
    fn submit(&mut self, state: State) -> bool {
        // SAFETY: exclusive live handle, synchronous copy of the repr(C) report.
        unsafe { rp_pad_send(self.0.as_ptr(), &state) == 1 }
    }
}
impl Drop for Xbox {
    fn drop(&mut self) {
        // SAFETY: one owner. Neutralise, unplug and free on the allocating thread.
        unsafe { rp_pad_close(self.0.as_ptr()) }
    }
}

pub(super) fn run(host: Arc<Host>, media: Arc<video::State>) {
    while !media.stop.load(Ordering::Acquire) {
        let Some(mut reader) = host.take_gamepad() else {
            std::thread::sleep(Duration::from_millis(5));
            continue;
        };
        if reader.desktop() {
            super::pointer::run(&mut reader, &host, &media);
            continue;
        }
        // SAFETY: null means unavailable, otherwise unique ownership passes to Xbox.
        let mut device = NonNull::new(unsafe { rp_pad_open() }).map(Xbox);
        media.pad_error.store(device.is_none(), Ordering::Release);
        while let Ok(snapshot) = reader.next_state(&host) {
            if media.stop.load(Ordering::Acquire) {
                break;
            }
            if let Some(pad) = &mut device
                && !pad.submit(snapshot)
            {
                media.pad_error.store(true, Ordering::Release);
                device = None;
            }
        }
    }
}
