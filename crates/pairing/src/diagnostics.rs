//! Bounded, monotonic sampling for the internal video session.
use std::collections::VecDeque;
use std::time::{Duration, Instant};

#[derive(Default)]
pub(super) struct Ping(VecDeque<(Instant, u16)>);

impl Ping {
    pub fn record(&mut self, now: Instant, elapsed: Duration) -> u16 {
        let ms = elapsed.as_millis().min(65534) as u16;
        self.0
            .retain(|(t, _)| now.duration_since(*t) < Duration::from_secs(10));
        if self.0.len() == 64 {
            self.0.pop_front();
        }
        self.0.push_back((now, ms));
        let count = self.0.len();
        if count < 5 {
            return 0;
        }
        let mut values = [0; 64];
        for (slot, sample) in values.iter_mut().zip(&self.0) {
            *slot = sample.1;
        }
        values[..count].sort_unstable();
        // Zero is missing, one is a measured sub-millisecond response.
        values[(95 * count).div_ceil(100) - 1] + 1
    }
}

/// Counts newly acquired frames, including the synthetic counter.
pub struct Capture {
    start: Instant,
    frames: u32,
}

impl Capture {
    /// Begin a fresh window with the current attachment.
    pub fn new(start: Instant) -> Self {
        Self { start, frames: 0 }
    }

    /// Return a rounded rate once a full second has elapsed.
    pub fn sample(&mut self, now: Instant, frames: u32) -> Option<u16> {
        self.frames = self.frames.saturating_add(frames);
        let elapsed = now.duration_since(self.start);
        if elapsed < Duration::from_secs(1) {
            return None;
        }
        let fps = (f64::from(self.frames) / elapsed.as_secs_f64()).round();
        *self = Self::new(now);
        Some(fps.min(65534.0) as u16)
    }
}

impl super::Host {
    /// Short-lived visual acknowledgement. Never sent to the input queue.
    pub fn marker(&self) -> bool {
        self.gate
            .lock()
            .unwrap()
            .marker
            .is_some_and(|t| t.elapsed() < Duration::from_millis(600))
    }
}

#[test]
fn rolling_percentile() {
    let mut ping = Ping::default();
    let t = Instant::now();
    for n in (1..=20).rev() {
        let result = ping.record(t, Duration::from_millis(n));
        if n > 16 {
            assert_eq!(result, 0);
        } else if n == 1 {
            assert_eq!(result, 20); // 19 ms plus the wire offset.
        }
    }
    let later = t + Duration::from_secs(10);
    assert_eq!(ping.record(later, Duration::ZERO), 0);
    for _ in 0..100 {
        ping.record(later, Duration::ZERO);
    }
    assert_eq!(ping.0.len(), 64);
    assert_eq!(ping.record(later, Duration::from_secs(1)), 1);
}

#[test]
fn capture_clock() {
    let t = Instant::now();
    let mut capture = Capture::new(t);
    assert_eq!(capture.sample(t, 30), None);
    assert_eq!(
        capture.sample(t + Duration::from_millis(1500), 15),
        Some(30)
    );
    assert_eq!(capture.sample(t + Duration::from_secs(3), 0), Some(0));
}
