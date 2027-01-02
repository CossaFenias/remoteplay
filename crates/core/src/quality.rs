//! M9 video policy. One tick per completed second of video.

/// Width, height, frame rate and automatic target in megabits/s.
pub const MODES: [(u32, u32, u32, u8); 6] = [
    (1280, 720, 30, 5),
    (1280, 720, 60, 8),
    (1920, 1080, 30, 10),
    (1920, 1080, 60, 15),
    (2560, 1440, 60, 24),
    (854, 480, 30, 2),
];

/// Authenticated capabilities and authorized preferences.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Request {
    /// Codec masks in AVC, HEVC order.
    pub masks: [u8; 2],
    /// Preferred mode index, never contingency.
    pub wanted: u8,
    /// Manual ceiling, zero for automatic.
    pub rate: u8,
    /// Trial number changed by explicit retry.
    pub trial: u8,
}

impl Request {
    /// Host overrides take priority. A legacy receiver only supports AVC 720p60.
    pub fn parse(word: u32, allowed: bool, profile: Option<u8>, rate: Option<u8>) -> Self {
        if word & (1 << 30) == 0 {
            return Self {
                masks: [2, 0],
                wanted: 1,
                rate: 0,
                trial: 0,
            };
        }
        let wanted = ((word >> 12) & 7) as u8;
        let manual = ((word >> 15) & 31) as u8;
        Self {
            masks: [(word & 63) as u8, ((word >> 6) & 63) as u8],
            wanted: profile
                .filter(|v| *v < 5)
                .unwrap_or(if allowed && wanted < 5 { wanted } else { 1 }),
            rate: rate.unwrap_or(if allowed { manual } else { 0 }).min(30),
            trial: if allowed { (word >> 22) as u8 } else { 0 },
        }
    }
}

/// One applied encoder configuration.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Format {
    /// Index into MODES.
    pub mode: u8,
    /// Target megabits per second.
    pub mbps: u8,
    /// False selects AVC.
    pub hevc: bool,
}

impl Format {
    /// Authenticated video header extension.
    pub fn tag(self, reason: u8) -> u16 {
        u16::from(self.mode)
            | (u16::from(self.hevc) << 3)
            | (u16::from(self.mbps) << 4)
            | (u16::from(reason & 7) << 9)
    }
}

/// Finite ladder of mutually supported modes and rate steps.
pub struct Ladder {
    steps: Vec<Format>,
    index: usize,
    stable: u8,
    /// 0 normal, 1 local, 2 network, 3 decoder, 4 capability.
    pub reason: u8,
    initial: u8,
}

impl Ladder {
    /// Prefer resolution reductions before dropping frames. Skip unsupported modes.
    pub fn new(r: Request) -> Option<Self> {
        let order: &[u8] = match r.wanted {
            4 => &[4, 3, 1, 0, 5],
            3 => &[3, 1, 0, 5],
            2 => &[2, 0, 5],
            1 => &[1, 0, 5],
            _ => &[0, 5],
        };
        let mut steps = Vec::new();
        let mut ceiling = if r.rate == 0 { 30 } else { r.rate };
        for &mode in order {
            let [avc, hevc] = r.masks.map(|mask| mask & (1 << mode) != 0);
            if !avc && !hevc {
                continue;
            }
            let target = MODES[mode as usize].3;
            if !steps.is_empty() || r.rate == 0 || mode == 5 {
                ceiling = ceiling.min(target);
            }
            let first = Format {
                mode,
                mbps: ceiling,
                hevc,
            };
            steps.push(first);
            if steps.len() == 1 && ceiling > 1 {
                ceiling = ceiling.div_ceil(2);
                steps.push(Format {
                    mbps: ceiling,
                    ..first
                });
            }
        }
        let initial = if steps.first()?.mode == r.wanted {
            0
        } else {
            4
        };
        Some(Self {
            steps,
            index: 0,
            stable: 0,
            initial,
            reason: initial,
        })
    }

    /// Current format, retained through brief transients.
    pub fn current(&self) -> Format {
        self.steps[self.index]
    }

    /// One step down per pressured window or one up per five stable windows.
    pub fn tick(&mut self, cause: u8) {
        if cause != 0 {
            self.reason = cause;
            self.stable = 0;
            self.index = (self.index + 1).min(self.steps.len() - 1);
        } else if self.index > 0 {
            self.stable += 1;
            if self.stable == 5 {
                self.index -= 1;
                self.stable = 0;
            }
        }
        if self.index == 0 {
            self.reason = self.initial;
        }
    }
}

#[test]
fn adaptive_sequence() {
    let r = Request::parse((1 << 30) | 4095 | (4 << 12), true, None, None);
    let mut ladder = Ladder::new(r).unwrap();
    let mut expected = Vec::new();
    for (mode, mbps) in [(4, 24), (4, 12), (3, 12), (1, 8), (0, 5), (5, 2)] {
        let f = ladder.current();
        assert_eq!(
            f,
            Format {
                mode,
                mbps,
                hevc: true
            }
        );
        expected.push(f);
        ladder.tick(2);
    }
    expected.pop();
    while let Some(next) = expected.pop() {
        let now = ladder.current();
        for _ in 0..4 {
            ladder.tick(0);
            assert_eq!(now, ladder.current());
        }
        ladder.tick(0);
        assert_eq!(next, ladder.current());
    }
    assert_eq!(ladder.reason, 0);
}

#[test]
fn restricted_and_unavailable() {
    let word = (1 << 30) | 1 | (4 << 12) | (12 << 15);
    let r = Request::parse(word, false, None, None);
    assert_eq!((r.wanted, r.rate), (1, 0));
    let l = Ladder::new(r).unwrap();
    assert_eq!((l.current().mode, l.reason), (0, 4));
    let r = Request::parse(word, true, None, None);
    assert_eq!(Ladder::new(r).unwrap().current().mbps, 12);
    assert!(Ladder::new(Request { masks: [0; 2], ..r }).is_none());
    assert_eq!(Request::parse(0, true, None, None).masks, [2, 0]);
}
