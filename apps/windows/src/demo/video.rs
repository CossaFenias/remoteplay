//! Single-owner capture worker. No COM or GPU object crosses a thread boundary.
use remoteplay_pairing::Host;
use std::{
    ffi::c_void,
    ptr::NonNull,
    sync::{
        Arc, Mutex,
        atomic::{AtomicBool, AtomicU8, Ordering},
    },
    time::{Duration, Instant},
};

unsafe extern "C" {
    fn rp_primary() -> usize;
    fn rp_open(
        source: u32,
        mode: u32,
        options: u32,
        selected: usize,
        actual: *mut u32,
    ) -> *mut c_void;
    fn rp_next(handle: *mut c_void, frame: u32, dst: *mut u8, sync: *mut u32) -> i32;
    fn rp_close(handle: *mut c_void);
}

const CAP: usize = 512 * 1024;
struct Pipeline(NonNull<c_void>, u32);
impl Pipeline {
    fn open(source: u32, mode: u32, options: u32, selected: usize) -> Option<Self> {
        let mut actual = 0;
        // SAFETY: the SDK only writes actual synchronously. Non-null transfers
        // exclusive ownership to this non-Send wrapper on the current thread.
        let raw = unsafe { rp_open(source, mode, options, selected, &mut actual) };
        Some(Self(NonNull::new(raw)?, actual))
    }
    fn next(&mut self, frame: u32, bytes: &mut [u8]) -> Result<(usize, bool), ()> {
        assert_eq!(bytes.len(), CAP);
        let mut sync = 0;
        // SAFETY: both buffers remain live, unique and unretained. The adapter
        // checks capacity before copying or prepending codec parameters.
        let n = unsafe { rp_next(self.0.as_ptr(), frame, bytes.as_mut_ptr(), &mut sync) };
        if !(0..=CAP as i32).contains(&n) {
            return Err(());
        }
        Ok((n as usize, sync != 0))
    }
}
impl Drop for Pipeline {
    fn drop(&mut self) {
        // SAFETY: sole owner. Flush and release in the creating apartment.
        unsafe { rp_close(self.0.as_ptr()) }
    }
}

pub(super) fn primary() -> usize {
    // SAFETY: query an opaque identifier only. It is never dereferenced.
    unsafe { rp_primary() }
}

#[derive(Default)]
pub(super) struct State {
    pub devices: super::adb::Devices,
    pub config: Mutex<(u64, u32, u32, u32, usize)>,
    pub status: Mutex<i32>,
    pub stop: AtomicBool,
    pub wake: AtomicBool,
    pub simultaneous: AtomicBool,
    pub pad_error: AtomicBool,
    pub audio: AtomicU8,
    pub power_error: AtomicBool,
    pub load: AtomicU8,
}

fn pressure(local: Duration, network: Duration, rtt: Option<u32>) -> u8 {
    if network >= Duration::from_millis(8) || rtt.is_some_and(|ms| ms > 100) {
        2
    } else if local > Duration::from_millis(17) {
        1
    } else {
        0
    }
}

pub(super) fn run(host: Arc<Host>, state: Arc<State>) {
    let mut power = super::shell::Power::default();
    while !state.stop.load(Ordering::Acquire) {
        let Some(mut sender) = host.take_video() else {
            std::thread::sleep(Duration::from_millis(25));
            continue;
        };
        let mut buffer = vec![0; CAP];
        let mut slow = 0;
        let mut reduced = 0;
        let generation = host.view().0;
        let mut previous = None;
        let mut pipeline = None;
        let mut failed = false;
        let mut software = false;
        let origin = Instant::now();
        let mut next = origin;
        let mut last = origin;
        let period = Duration::from_nanos(16_666_667);
        let mut frame = 0;
        while !state.stop.load(Ordering::Acquire) && sender.active(&host) {
            let config = *state.config.lock().unwrap();
            let (id, source, mode, options, selected) = config;
            if previous != Some(config) {
                sender.desktop_ready(&host, false);
                pipeline = None;
                failed = false;
                software = mode == 2;
                previous = Some(config);
                reduced = 0;
                slow = 0;
                state.load.store(0, Ordering::Relaxed);
            }
            if failed {
                std::thread::sleep(Duration::from_millis(50));
                continue;
            }
            if pipeline.is_none() {
                let source = if id == generation { source } else { 0 };
                let engine = if software { 2 } else { 1 };
                pipeline = Pipeline::open(
                    source,
                    engine,
                    if reduced != 0 { options | 64 } else { options },
                    selected,
                );
                frame = 0;
                last = Instant::now();
                next = last;
            }
            std::thread::sleep(next.saturating_duration_since(Instant::now()));
            let step = if reduced != 0 { 2 } else { 1 };
            next = (next + period * step).max(Instant::now());
            if !sender.active(&host) {
                break;
            }
            let before = Instant::now();
            let result = pipeline
                .as_mut()
                .ok_or(())
                .and_then(|p| p.next(frame, &mut buffer));
            frame += step;
            let local = before.elapsed();
            match result {
                Ok((0, _)) if last.elapsed() < Duration::from_secs(2) => continue,
                Ok((n, key)) if n > 0 => {
                    last = Instant::now();
                    if !sender.active(&host) {
                        break;
                    }
                    if *state.config.lock().unwrap() != config {
                        continue;
                    }
                    let send_start = Instant::now();
                    if sender.send(sender.timestamp(), key, &buffer[..n]).is_err() {
                        break;
                    }
                    sender.desktop_ready(&host, id == generation && source != 0 && selected != 0);
                    let awake = power.set(true, state.wake.load(Ordering::Relaxed));
                    state.power_error.store(!awake, Ordering::Relaxed);
                    let reason = pressure(local, send_start.elapsed(), host.status().3);
                    if reduced == 0 {
                        slow = if reason != 0 { slow + 1 } else { 0 };
                        if slow >= 30 {
                            reduced = reason;
                            pipeline = None;
                            state.load.store(reason, Ordering::Relaxed);
                            continue;
                        }
                    }
                    *state.status.lock().unwrap() = 1 + pipeline.as_ref().unwrap().1 as i32;
                }
                _ => {
                    sender.desktop_ready(&host, false);
                    power.set(false, false);
                    pipeline = None;
                    if mode == 0 && !software {
                        software = true
                    } else {
                        failed = true;
                        *state.status.lock().unwrap() = -1;
                    }
                }
            }
        }
        sender.desktop_ready(&host, false);
        state.load.store(0, Ordering::Relaxed);
        state
            .power_error
            .store(!power.set(false, false), Ordering::Relaxed);
        *state.status.lock().unwrap() = 0;
    }
}

#[test]
fn overload_sources() {
    let fast = Duration::from_millis(1);
    let slow = Duration::from_millis(20);
    assert_eq!(pressure(fast, fast, None), 0);
    assert_eq!(pressure(slow, fast, None), 1);
    assert_eq!(pressure(fast, slow, None), 2);
    assert_eq!(pressure(fast, fast, Some(150)), 2);
}

#[test]
fn animated_avc() {
    for _ in 0..2 {
        let mut p = Pipeline::open(0, 2, 0, 0).expect("Media Foundation software AVC");
        let mut bytes = vec![0; CAP];
        let mut first = Vec::new();
        let mut changed = false;
        for i in 0..90 {
            let (n, key) = p.next(i, &mut bytes).unwrap();
            if n == 0 {
                continue;
            }
            if first.is_empty() {
                assert!(key);
                assert!(
                    bytes[..n]
                        .windows(4)
                        .any(|v| v[..3] == [0, 0, 1] && v[3] & 31 == 7)
                );
                first.extend_from_slice(&bytes[..n]);
            } else if first != bytes[..n] {
                changed = true;
                break;
            }
        }
        assert!(changed);
    }
}
