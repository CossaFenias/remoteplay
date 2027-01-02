//! Single-owner capture worker. No COM or GPU object crosses a thread boundary.
use remoteplay_core::quality::{Format, Ladder, MODES, Request};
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
    fn rp_list(out: *mut Description) -> u32;
    fn rp_open(
        source: u32,
        mode: u32,
        options: u32,
        selected: usize,
        format: *const u32,
        actual: *mut u32,
    ) -> *mut c_void;
    fn rp_next(handle: *mut c_void, frame: u32, dst: *mut u8, sync: *mut u32) -> i32;
    fn rp_phases(out: *mut u32);
    fn rp_close(handle: *mut c_void);
}

const CAP: usize = 512 * 1024;
struct Pipeline(NonNull<c_void>, u32);
impl Pipeline {
    fn open(source: u32, mode: u32, options: u32, selected: usize, f: Format) -> Option<Self> {
        let (width, height, fps, _) = MODES[f.mode as usize];
        let parameters = [width, height, fps, u32::from(f.mbps), u32::from(f.hevc)];
        let mut actual = 0;
        // SAFETY: the SDK reads five live words and writes actual synchronously. Non-null transfers
        // exclusive ownership to this non-Send wrapper on the current thread.
        let raw = unsafe {
            rp_open(
                source,
                mode,
                options,
                selected,
                parameters.as_ptr(),
                &mut actual,
            )
        };
        Some(Self(NonNull::new(raw)?, actual))
    }
    fn next(&mut self, frame: u32, bytes: &mut [u8]) -> Result<(usize, bool, u32), ()> {
        assert_eq!(bytes.len(), CAP);
        let mut sync = 0;
        // SAFETY: both buffers remain live, unique and unretained. The adapter
        // checks capacity before copying or prepending codec parameters.
        let n = unsafe { rp_next(self.0.as_ptr(), frame, bytes.as_mut_ptr(), &mut sync) };
        if !(0..=CAP as i32).contains(&n) {
            return Err(());
        }
        Ok((n as usize, sync & 1 != 0, sync >> 1))
    }
}
impl Drop for Pipeline {
    fn drop(&mut self) {
        // SAFETY: sole owner. Flush and release in the creating apartment.
        unsafe { rp_close(self.0.as_ptr()) }
    }
}

#[repr(C)]
#[derive(Clone, Copy)]
pub(super) struct Description {
    pub id: u32,
    pub kind: u32,
    pub width: u32,
    pub height: u32,
    pub left: i32,
    pub top: i32,
    pub name: [u16; 96],
}

fn refresh(host: &Host, state: &State, due: &mut Instant) {
    if Instant::now() < *due {
        return;
    }
    *due = Instant::now() + Duration::from_millis(350);
    let (generation, _, _, active) = host.view();
    if !active {
        state.items.lock().unwrap().clear();
        return;
    }
    let mut rows = [Description {
        id: 0,
        kind: 0,
        width: 0,
        height: 0,
        left: 0,
        top: 0,
        name: [0; 96],
    }; 32];
    // SAFETY: rp_list writes up to 32 matching repr(C) records synchronously.
    // The capture worker retains all native handles. The copy contains only values.
    let n = unsafe { rp_list(rows.as_mut_ptr()) } as usize;
    let rows = &rows[..n];
    *state.items.lock().unwrap() = rows.to_vec();
    host.publish(
        generation,
        rows.iter()
            .map(|item| remoteplay_pairing::sources::Source {
                id: item.id,
                kind: item.kind,
                width: item.width as u16,
                height: item.height as u16,
                allowed: false,
            })
            .collect(),
    );
}

#[derive(Default)]
pub(super) struct State {
    pub items: Mutex<Vec<Description>>,
    pub devices: super::adb::Devices,
    pub config: Mutex<(u64, u32, u32, u32, usize)>,
    pub status: Mutex<i32>,
    pub stop: AtomicBool,
    pub wake: AtomicBool,
    pub simultaneous: AtomicBool,
    pub pad_error: AtomicBool,
    pub audio: AtomicU8,
    pub power_error: AtomicBool,
    pub overrides: Mutex<(Option<u8>, Option<u8>)>,
    pub applied: Mutex<String>,
    pub load: AtomicU8,
    pub rates: Mutex<[Option<u32>; 4]>,
    pub phases: Mutex<[Option<u32>; 2]>,
    pub capabilities: AtomicU8,
    pub counters: Mutex<[Option<u32>; 4]>,
}

pub(super) const NAMES: [&str; 6] = [
    "720p30", "720p60", "1080p30", "1080p60", "1440p60", "480p30",
];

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
    let mut due = Instant::now();
    let mut loss_history: Option<(u64, Instant, u8)> = None;
    while !state.stop.load(Ordering::Acquire) {
        refresh(&host, &state, &mut due);
        let Some(mut sender) = host.take_video() else {
            std::thread::sleep(Duration::from_millis(25));
            continue;
        };
        let mut buffer = vec![0; CAP];
        let generation = host.view().0;
        let catalog = host.sources();
        let selected = catalog.active as usize;
        let window_source = catalog
            .rows
            .iter()
            .any(|r| r.id == catalog.active && r.kind == 3);
        let mut previous = None;
        let mut pipeline = None;
        let mut ladder = None;
        let mut software = false;
        let mut rejected = [0u8; 2];
        let mut candidate = 0;
        let mut last = Instant::now();
        let mut next = last;
        let mut frame = 0;
        let mut window = last;
        let mut stats = [0u64; 4];
        let mut capture = remoteplay_pairing::diagnostics::Capture::new(last);
        let mut ready = false;
        while !state.stop.load(Ordering::Acquire) && sender.active(&host) {
            refresh(&host, &state, &mut due);
            let config = *state.config.lock().unwrap();
            let (id, backend, mode, mut options, cursor) = config;
            let source = if selected == 0 {
                0
            } else if window_source || cursor != 0 {
                2
            } else {
                backend.max(1)
            };
            options |= (cursor as u32) << 16;
            let (word, allowed) = sender.quality(&host);
            let (profile, rate) = *state.overrides.lock().unwrap();
            let request = Request::parse(word, allowed, profile, rate);
            if previous != Some((config, request)) {
                let loss_steps = if previous.is_none() && word & (1 << 20) != 0 {
                    let depth = match loss_history {
                        Some((id, time, steps)) if id == generation && time > Instant::now() => {
                            (steps + 1).min(5)
                        }
                        _ => 1,
                    };
                    let until = Instant::now() + Duration::from_secs(5);
                    loss_history = Some((generation, until, depth));
                    depth
                } else {
                    0
                };
                sender.desktop_ready(&host, false);
                pipeline = None;
                rejected = [0; 2];
                software = mode == 2;
                candidate = 0;
                previous = Some((config, request));
                ladder = Ladder::new(request);
                if let Some(l) = &mut ladder {
                    for _ in 0..loss_steps {
                        l.tick(2);
                    }
                }
            }
            let Some(policy) = &mut ladder else {
                *state.status.lock().unwrap() = -1;
                if selected != 0 {
                    host.lost_source(generation, catalog.epoch);
                    break;
                }
                state.applied.lock().unwrap().clear();
                std::thread::sleep(Duration::from_millis(50));
                continue;
            };
            let format = policy.current();
            let fps = MODES[format.mode as usize].2;
            let period = Duration::from_nanos(1_000_000_000 / u64::from(fps));
            if pipeline.is_none() {
                if !sender.active(&host) {
                    break;
                }
                let engine = if software { 2 } else { 1 };
                pipeline =
                    Pipeline::open(source, engine, options | (candidate << 8), selected, format);
                frame = 0;
                ready = false;
                last = Instant::now();
                next = last;
                window = last;
                stats = [0; 4];
            }
            std::thread::sleep(next.saturating_duration_since(Instant::now()));
            next = (next + period).max(Instant::now());
            if !sender.active(&host) {
                break;
            }
            let before = Instant::now();
            let result = pipeline
                .as_mut()
                .ok_or(())
                .and_then(|p| p.next(frame, &mut buffer));
            frame += 1;
            let local = before.elapsed();
            let acquired = result.map_or(0, |(_, _, count)| count);
            if let Some(rate) = capture.sample(Instant::now(), acquired) {
                sender.capture_rate(&host, rate);
            }
            match result {
                Ok((n, key, _))
                    if (n == 0 || (!ready && !key))
                        && last.elapsed() < Duration::from_millis(900) =>
                {
                    continue;
                }
                Ok((n, key, _)) if n > 0 && (ready || key) => {
                    last = Instant::now();
                    if !sender.active(&host) {
                        break;
                    }
                    if *state.config.lock().unwrap() != config {
                        continue;
                    }
                    let reason = if word & (1 << 21) != 0 {
                        3
                    } else {
                        policy.reason
                    };
                    sender.set_format(if word & (1 << 30) != 0 {
                        format.tag(reason)
                    } else {
                        0
                    });
                    let send_start = Instant::now();
                    if sender.send(sender.timestamp(), key, &buffer[..n]).is_err() {
                        break;
                    }
                    let network = send_start.elapsed();
                    if !ready {
                        let actual = pipeline.as_ref().unwrap().1;
                        let engine = ["GPU", "Intel", "NVIDIA", "AMD"][(actual >> 8) as usize];
                        let codec = if format.hevc { "HEVC" } else { "H.264" };
                        let encoder = if software { "CPU" } else { engine };
                        *state.applied.lock().unwrap() = format!(
                            "{} · {codec} · {} Mb/s · {encoder}",
                            NAMES[format.mode as usize], format.mbps
                        );
                        *state.status.lock().unwrap() = 1 + (actual & 7) as i32;
                        ready = true;
                    }
                    state.load.store(reason, Ordering::Relaxed);
                    sender.desktop_ready(&host, id == generation && source != 0 && !window_source);
                    let awake = power.set(true, state.wake.load(Ordering::Relaxed));
                    state.power_error.store(!awake, Ordering::Relaxed);
                    let cause = pressure(local * fps / 60, network, host.status().3);
                    stats[cause as usize] += 1;
                    stats[3] += n as u64;
                    if window.elapsed() >= Duration::from_secs(1) {
                        let total = stats[0] + stats[1] + stats[2];
                        let ms = local.as_millis().min(65534) as u32;
                        sender.worker_time(&host, ms as u16);
                        let mut times = [u32::MAX; 2];
                        // SAFETY: current pipeline thread, two live writable words, no retention.
                        unsafe { rp_phases(times.as_mut_ptr()) };
                        *state.phases.lock().unwrap() = times.map(|t| (t != u32::MAX).then_some(t));
                        *state.rates.lock().unwrap() = [
                            Some((stats[3] * 8 / window.elapsed().as_millis() as u64) as u32),
                            Some(ms),
                            Some(network.as_micros() as u32),
                            Some(u32::from(format.hevc)),
                        ];
                        let congested = stats[2] * 5 >= total
                            || (stats[2] > 0 && stats[3] * 8 > u64::from(format.mbps) * 1_200_000);
                        let slow = stats[1] * 5 >= total || total * 5 < u64::from(fps) * 4;
                        if slow && format.hevc && request.masks[0] & (1 << format.mode) != 0 {
                            rejected[1] = 63;
                            ladder = Ladder::new(Request {
                                masks: [request.masks[0] & !rejected[0], 0],
                                ..request
                            });
                            pipeline = None;
                            candidate = 0;
                        } else {
                            policy.tick(if congested {
                                2
                            } else if slow {
                                1
                            } else {
                                0
                            });
                            if policy.current() != format {
                                pipeline = None;
                            }
                        }
                        stats = [0; 4];
                        window = Instant::now();
                    }
                }
                _ => {
                    sender.desktop_ready(&host, false);
                    power.set(false, false);
                    pipeline = None;
                    if !software && candidate < 2 {
                        candidate += 1;
                        continue;
                    }
                    candidate = 0;
                    if format.hevc {
                        rejected[1] = 63;
                    } else if mode == 0 && !software {
                        software = true;
                        rejected[1] = 63;
                    } else {
                        rejected[0] |= 1 << format.mode;
                    }
                    let masks = [
                        request.masks[0] & !rejected[0],
                        request.masks[1] & !rejected[1],
                    ];
                    ladder = Ladder::new(Request { masks, ..request });
                }
            }
        }
        state.applied.lock().unwrap().clear();
        sender.desktop_ready(&host, false);
        *state.rates.lock().unwrap() = [None; 4];
        *state.phases.lock().unwrap() = [None; 2];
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

/// Standalone synthetic run. No server, capture target, audio or input attachment.
pub(super) fn benchmark() -> u8 {
    let mut bytes = vec![0; CAP];
    println!("codec,backend,ticks,outputs,elapsed_ms,worker_p50_us,worker_p95_us,bytes");
    let mut success = false;
    for (hevc, codec) in [(false, "avc"), (true, "hevc")] {
        for (backend, name) in [(1, "gpu"), (2, "cpu")] {
            let format = Format {
                mode: 1,
                mbps: 8,
                hevc,
            };
            let Some(mut pipeline) = Pipeline::open(0, backend, 0, 0, format) else {
                println!("{codec},{name},0,0,0,,,0");
                continue;
            };
            let mut times = Vec::with_capacity(300);
            let mut outputs = 0;
            let mut ticks = 0;
            let mut size = 0;
            let mut start = Instant::now();
            let mut due = start;
            for frame in 0..330 {
                std::thread::sleep(due.saturating_duration_since(Instant::now()));
                let before = Instant::now();
                if frame == 30 {
                    start = before;
                }
                due = (due + Duration::from_nanos(16_666_667)).max(before);
                let Ok((n, _, _)) = pipeline.next(frame, &mut bytes) else {
                    break;
                };
                if frame >= 30 {
                    ticks += 1;
                    let elapsed = before.elapsed().as_micros();
                    if n > 0 {
                        times.push(elapsed);
                        outputs += 1;
                        size += n;
                    }
                }
            }
            std::thread::sleep(due.saturating_duration_since(Instant::now()));
            let ms = start.elapsed().as_millis();
            times.sort_unstable();
            let percentile = |p: usize| {
                let rank = (times.len() * p).div_ceil(100);
                times.get(rank.wrapping_sub(1)).map_or(0, |n| *n)
            };
            success |= outputs > 0;
            println!(
                "{codec},{name},{ticks},{outputs},{ms},{},{},{size}",
                percentile(50),
                percentile(95)
            );
        }
    }
    u8::from(!success)
}

#[test]
fn animated_avc() {
    for _ in 0..2 {
        let mut p = Pipeline::open(
            0,
            2,
            0,
            0,
            Format {
                mode: 1,
                mbps: 8,
                hevc: false,
            },
        )
        .expect("Media Foundation software AVC");
        let mut bytes = vec![0; CAP];
        let mut first = Vec::new();
        let mut changed = false;
        for i in 0..90 {
            let (n, key, acquired) = p.next(i, &mut bytes).unwrap();
            assert_eq!(acquired, 1);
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

#[test]
fn software_profile_switch() {
    for mode in [1, 0, 5, 1] {
        let start = Instant::now();
        let mut p = Pipeline::open(
            0,
            2,
            0,
            0,
            Format {
                mode,
                mbps: 4,
                hevc: false,
            },
        )
        .unwrap();
        let mut bytes = vec![0; CAP];
        assert!((0..90).any(|i| p.next(i, &mut bytes).unwrap().1));
        assert!(start.elapsed() <= Duration::from_secs(2));
    }
}
