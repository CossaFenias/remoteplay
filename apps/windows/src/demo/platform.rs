//! Windows user vault and input desktop boundary.
use std::ptr::null_mut;
use windows_sys::Win32::{
    Security::Credentials::*,
    System::StationsAndDesktops::*,
    UI::{Input::KeyboardAndMouse::*, WindowsAndMessaging::*},
};

pub(super) fn capabilities() -> u8 {
    unsafe extern "C" {
        fn rp_video_check() -> u32;
        fn rp_endpoint_check() -> u32;
    }
    // SAFETY: these synchronous independent COM checks own all resources and return flags.
    let flags = unsafe { rp_video_check() | rp_endpoint_check() };
    let pad = std::env::var_os("REMOTEPLAY_VIGEM_CLIENT")
        .map(std::path::PathBuf::from)
        .is_some_and(|path| path.is_absolute() && path.is_file());
    flags as u8 | (u8::from(pad) << 4)
}

pub(super) fn counters() -> [Option<u32>; 4] {
    unsafe extern "C" {
        fn rp_counters(out: *mut u32);
    }
    let mut raw = [u32::MAX; 4];
    // SAFETY: single sampler thread, four synchronous writes at most, no retained pointer.
    unsafe { rp_counters(raw.as_mut_ptr()) };
    raw.map(|n| (n <= 100).then_some(n))
}

fn target() -> Vec<u16> {
    if cfg!(test) {
        return format!("RemotePlay-RS/test/{}\0", std::process::id())
            .encode_utf16()
            .collect();
    }
    "RemotePlay-RS/dev/wifi/v1\0".encode_utf16().collect()
}

pub(super) fn read() -> std::io::Result<Vec<u8>> {
    let mut item = null_mut();
    // SAFETY: CredRead allocates one record. Copy before CredFree. Never log the blob.
    unsafe {
        if CredReadW(target().as_ptr(), CRED_TYPE_GENERIC, 0, &mut item) == 0 {
            let e = std::io::Error::last_os_error();
            return if e.raw_os_error() == Some(1168) {
                Ok(vec![])
            } else {
                Err(e)
            };
        }
        let len = (*item).CredentialBlobSize as usize;
        let result = if len > 0 && len <= 2560 && !(*item).CredentialBlob.is_null() {
            Ok(std::slice::from_raw_parts((*item).CredentialBlob, len).to_vec())
        } else {
            Err(std::io::ErrorKind::InvalidData.into())
        };
        CredFree(item.cast());
        result
    }
}
pub(super) fn save(blob: &[u8]) -> bool {
    let mut name = target();
    // SAFETY: the OS copies the UTF-16 name and bounded input before returning.
    let credential = CREDENTIALW {
        Type: CRED_TYPE_GENERIC,
        TargetName: name.as_mut_ptr(),
        Persist: CRED_PERSIST_LOCAL_MACHINE,
        CredentialBlobSize: blob.len() as u32,
        CredentialBlob: blob.as_ptr().cast_mut(),
        ..Default::default()
    };
    unsafe { CredWriteW(&credential, 0) != 0 }
}

fn unlocked() -> bool {
    // SAFETY: inspect the input desktop without switching it. Close exactly once.
    unsafe {
        let handle = OpenInputDesktop(0, 0, DESKTOP_READOBJECTS);
        if handle.is_null() {
            return false;
        }
        let mut name = [0u16; 64];
        let mut size = 0;
        let ok =
            GetUserObjectInformationW(handle, UOI_NAME, name.as_mut_ptr().cast(), 128, &mut size);
        CloseDesktop(handle);
        ok != 0 && name[..8].iter().copied().eq("Default\0".encode_utf16())
    }
}

pub(super) struct Shortcut(u8);
impl Shortcut {
    pub(super) fn new() -> Self {
        Self(0)
    }
    pub(super) fn bind(&mut self, key: u8) -> bool {
        if self.0 == key {
            return true;
        }
        // SAFETY: registration and cleanup occur on this worker thread only.
        unsafe {
            if RegisterHotKey(
                null_mut(),
                key.into(),
                MOD_CONTROL | MOD_ALT | MOD_NOREPEAT,
                0x6f + u32::from(key),
            ) == 0
            {
                return false;
            }
            if self.0 != 0 {
                UnregisterHotKey(null_mut(), self.0.into());
            }
        }
        self.0 = key;
        true
    }
    pub(super) fn check(&self, host: &remoteplay_pairing::Host) -> bool {
        host.lock(!unlocked());
        let mut msg = MSG::default();
        // SAFETY: a live MSG is provided and no window pointer is retained.
        if unsafe { PeekMessageW(&mut msg, null_mut(), WM_HOTKEY, WM_HOTKEY, PM_REMOVE) } != 0 {
            host.stop();
            true
        } else {
            false
        }
    }
}
impl Drop for Shortcut {
    fn drop(&mut self) {
        if self.0 != 0 {
            // SAFETY: this worker owns this nonzero registration ID.
            unsafe {
                UnregisterHotKey(null_mut(), self.0.into());
            }
        }
    }
}

#[test]
fn isolated_vault_round_trip() {
    assert!(read().unwrap().is_empty());
    assert!(save(b"synthetic-record"));
    let restored = read();
    // SAFETY: test-only per-process target previously absent, allocated by this test.
    let removed = unsafe { CredDeleteW(target().as_ptr(), CRED_TYPE_GENERIC, 0) };
    assert_ne!(removed, 0);
    assert_eq!(restored.unwrap(), b"synthetic-record");
    assert!(read().unwrap().is_empty());
}
