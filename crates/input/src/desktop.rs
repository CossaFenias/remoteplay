//! Validated pointer and keyboard reports. Movement and key taps are one-shot.
/// One absolute button snapshot with an optional single-use action.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Desktop {
    /// 0 snapshot, 1 relative, 2 absolute, 3 key tap, 4 Unicode scalar, 5 scroll.
    pub kind: u8,
    /// Left and right button state.
    pub buttons: u8,
    /// Ctrl, Alt, Shift.
    pub modifiers: u8,
    /// Virtual key for a single stroke.
    pub key: u8,
    /// Horizontal coordinate, scalar or wheel delta.
    pub x: i32,
    /// Vertical coordinate.
    pub y: i32,
}

impl Desktop {
    /// Reject reserved fields, unbounded deltas, invalid text and unknown keys.
    pub fn decode(b: [u8; 12]) -> Option<Self> {
        let [kind, buttons, modifiers, key, ..] = b;
        let x = i32::from_le_bytes(b[4..8].try_into().ok()?);
        let y = i32::from_le_bytes(b[8..].try_into().ok()?);
        if buttons > 3 || modifiers > 7 || (kind != 3 && key != 0) {
            return None;
        }
        let valid = match kind {
            0 => x == 0 && y == 0,
            1 => x.unsigned_abs() <= 4096 && y.unsigned_abs() <= 4096,
            2 => (0..=65535).contains(&x) && (0..=65535).contains(&y),
            3 => {
                x == 0
                    && y == 0
                    && matches!(
                        key,
                        8 | 9 | 13 | 27 | 32..=40 | 45..=46 | 48..=57 | 65..=90 | 112..=123
                            | 186..=192 | 219..=222
                    )
            }
            4 => {
                modifiers == 0
                    && buttons == 0
                    && y == 0
                    && char::from_u32(x as u32).is_some_and(|c| !c.is_control())
            }
            5 => y == 0 && x.unsigned_abs() <= 1200,
            _ => false,
        };
        valid.then_some(Self {
            kind,
            buttons,
            modifiers,
            key,
            x,
            y,
        })
    }
}

/// Map an encoded 720p point into the primary monitor, excluding encoder bars.
pub fn monitor_point(x: i32, y: i32, width: i32, height: i32) -> Option<(i32, i32)> {
    if width <= 0 || height <= 0 {
        return None;
    }
    let scale = (1280.0 / width as f64).min(720.0 / height as f64);
    let axis = |value: i32, frame: i32, size: i32| {
        let inset = (frame - (size as f64 * scale) as i32) / 2;
        let span = frame - 2 * inset;
        let local = value as f64 / 65535.0 * frame as f64 - inset as f64;
        (span > 0 && local >= 0.0 && local <= span as f64)
            .then(|| (local * 65535.0 / span as f64).round() as i32)
    };
    Some((axis(x, 1280, width)?, axis(y, 720, height)?))
}

#[test]
fn bars_and_reports() {
    assert!(monitor_point(0, 32000, 1024, 768).is_none());
    assert!(monitor_point(32000, 0, 2560, 1080).is_none());
    assert_eq!(monitor_point(65535, 0, 1920, 1080), Some((65535, 0)));
    let mut r = [0; 12];
    r[..4].copy_from_slice(&[3, 1, 7, 123]);
    assert_eq!(Desktop::decode(r).unwrap().modifiers, 7);
    r[3] = 124;
    assert!(Desktop::decode(r).is_none());
    r = [0; 12];
    r[0] = 4;
    r[4..8].copy_from_slice(&0xd800_i32.to_le_bytes());
    assert!(Desktop::decode(r).is_none());
    assert_eq!(Desktop::decode([0; 12]), Some(Desktop::default()));
}
