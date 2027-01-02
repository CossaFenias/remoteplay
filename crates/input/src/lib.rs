//! Full-state Xbox reports shared by both touch skins.

pub mod desktop;

/// XUSB layout. The reserved button bit is always clear.
#[repr(C)]
#[derive(Default, Copy, Clone, Debug, PartialEq, Eq)]
pub struct State {
    /// XInput mask including Guide.
    pub buttons: u16,
    /// Left and right trigger pressure.
    pub triggers: [u8; 2],
    /// LX, LY, RX, RY with positive Y pointing up.
    pub axes: [i16; 4],
}

impl State {
    /// Decode a fixed-size little-endian snapshot.
    pub fn decode(bytes: [u8; 12]) -> Option<Self> {
        let buttons = u16::from_le_bytes([bytes[0], bytes[1]]);
        if buttons & 0x800 != 0 || buttons & 3 == 3 || buttons & 12 == 12 {
            return None;
        }
        Some(Self {
            buttons,
            triggers: [bytes[2], bytes[3]],
            axes: std::array::from_fn(|i| i16::from_le_bytes([bytes[4 + i * 2], bytes[5 + i * 2]])),
        })
    }
}

/// Exclusive device sink. A failed submission retires the attachment.
pub trait Device {
    /// Submit a full snapshot, including all releases.
    fn submit(&mut self, state: State) -> bool;
}

/// Deterministic test device.
#[derive(Default)]
pub struct Memory(pub Vec<State>);
impl Device for Memory {
    fn submit(&mut self, state: State) -> bool {
        self.0.push(state);
        true
    }
}

/// Sequence numbers are scoped to one authenticated stream.
#[derive(Default)]
pub struct Sequence(u64);
impl Sequence {
    /// Ignore repeats, backwards motion and invalid reports.
    pub fn accept(&mut self, bytes: [u8; 20]) -> Option<State> {
        self.parse(bytes, State::decode)
    }

    /// Validate the payload for this attachment before advancing the sequence.
    pub fn parse<T>(&mut self, bytes: [u8; 20], decode: fn([u8; 12]) -> Option<T>) -> Option<T> {
        let next = u64::from_le_bytes(bytes[..8].try_into().ok()?);
        let state = decode(bytes[8..].try_into().ok()?)?;
        if next <= self.0 {
            return None;
        }
        self.0 = next;
        Some(state)
    }
}

#[test]
fn quick_press() {
    let mut seq = Sequence::default();
    let mut device = Memory::default();
    let mut packet = [0; 20];
    packet[0] = 1;
    packet[9] = 16;
    packet[10] = 255;
    packet[13] = 128;
    device.submit(seq.accept(packet).unwrap());
    assert!(seq.accept(packet).is_none());
    packet = [0; 20];
    packet[0] = 2;
    packet[8] = 3;
    assert!(seq.accept(packet).is_none());
    packet[8] = 0;
    device.submit(seq.accept(packet).unwrap());
    assert_eq!(device.0[0].axes[0], i16::MIN);
    assert_eq!(device.0[0].buttons, 4096);
    assert_eq!(device.0[0].triggers, [255, 0]);
    assert_eq!(device.0[1], State::default());
}
