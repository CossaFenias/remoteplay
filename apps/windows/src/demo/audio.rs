//! The capture worker owns COM, the encoder and a private pipe to the mute guard.
use super::video::State;
use remoteplay_pairing::Host;
use std::{
    ffi::c_void,
    io::{Read, Write},
    process::{Child, Command, Stdio},
    ptr::NonNull,
    sync::{Arc, atomic::Ordering},
    thread::sleep,
    time::Duration,
};

unsafe extern "C" {
    fn rp_sound_open(id: *mut u16) -> *mut c_void;
    fn rp_sound_next(source: *mut c_void, out: *mut u8) -> i32;
    fn rp_sound_close(source: *mut c_void);
    fn rp_guard() -> i32;
    #[cfg(test)]
    fn rp_sound_test() -> i32;
}

pub(super) fn guard() -> u8 {
    // SAFETY: the helper validates its inherited pipes and the exact endpoint.
    unsafe { rp_guard() as u8 }
}

struct Restore(Child);
impl Restore {
    fn start(id: &[u16; 512]) -> std::io::Result<Self> {
        let mut child = Self(
            Command::new(std::env::current_exe()?)
                .arg("--audio-guard")
                .stdin(Stdio::piped())
                .stdout(Stdio::piped())
                .spawn()?,
        );
        let bytes: Vec<_> = id.iter().flat_map(|v| v.to_le_bytes()).collect();
        child.0.stdin.as_mut().unwrap().write_all(&bytes)?;
        child.0.stdout.as_mut().unwrap().read_exact(&mut [0])?;
        Ok(child)
    }
}
impl Drop for Restore {
    fn drop(&mut self) {
        drop(self.0.stdin.take());
        let _ = self.0.wait();
    }
}

struct Loopback(NonNull<c_void>);
impl Loopback {
    fn open(id: &mut [u16; 512]) -> Option<Self> {
        // SAFETY: the caller provides 512 zeroed UTF-16 units. The SDK copies
        // at most 511 and transfers exclusive ownership to this non-Send handle.
        NonNull::new(unsafe { rp_sound_open(id.as_mut_ptr()) }).map(Self)
    }
    fn next(&mut self, packet: &mut [u8; 400]) -> i32 {
        // SAFETY: Opus writes at most 400 bytes synchronously and retains none.
        unsafe { rp_sound_next(self.0.as_ptr(), packet.as_mut_ptr()) }
    }
}
impl Drop for Loopback {
    fn drop(&mut self) {
        // SAFETY: stop and destroy exactly once on the creating thread.
        unsafe { rp_sound_close(self.0.as_ptr()) }
    }
}

pub(super) fn run(host: Arc<Host>, state: Arc<State>) {
    while !state.stop.load(Ordering::Acquire) {
        let Some(mut sender) = host.take_audio() else {
            sleep(Duration::from_millis(20));
            continue;
        };
        while !state.stop.load(Ordering::Acquire) && sender.active(&host) {
            let mut id = [0; 512];
            let Some(mut source) = Loopback::open(&mut id) else {
                state.audio.store(2, Ordering::Relaxed);
                sleep(Duration::from_millis(400));
                continue;
            };
            let both = state.simultaneous.load(Ordering::Acquire);
            let _guard = if both {
                None
            } else {
                match Restore::start(&id) {
                    Ok(guard) => Some(guard),
                    Err(_) => {
                        state.audio.store(2, Ordering::Relaxed);
                        sleep(Duration::from_millis(400));
                        continue;
                    }
                }
            };
            state.audio.store(1, Ordering::Relaxed);
            let mut packet = [0; 400];
            while !state.stop.load(Ordering::Acquire)
                && both == state.simultaneous.load(Ordering::Acquire)
                && sender.active(&host)
            {
                match source.next(&mut packet) {
                    0 => sleep(Duration::from_millis(2)),
                    n @ 1..=400 if sender.active(&host) => {
                        let pts = sender.timestamp().saturating_sub(10_000);
                        if sender.opus(pts, &packet[..n as usize]).is_err() {
                            sleep(Duration::from_millis(10));
                        }
                    }
                    _ => break,
                }
            }
            drop(_guard);
            sleep(Duration::from_millis(25));
        }
        state.audio.store(0, Ordering::Relaxed);
    }
}

#[test]
fn stereo_impulse() {
    // SAFETY: the self-test owns all encoder, decoder and PCM storage.
    let offset = unsafe { rp_sound_test() };
    assert!((0..480).contains(&offset));
    println!("Opus impulse offset {offset} samples at 48000 Hz");
}
