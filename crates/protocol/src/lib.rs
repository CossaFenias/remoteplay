//! Shared binary session contract. Enum order is frozen for version one.

use serde::{Deserialize, Serialize};

/// Protocol revision independent of application builds.
pub const VERSION: u8 = 1;
/// Upper bound including the revision byte.
pub const MAX_CONTROL: usize = 4096;
/// Stereo Opus at 48 kHz and 128 kbit/s.
pub const AUDIO: u16 = 1;
/// Logical controller independent of the Android skin.
pub const GAMEPAD: u16 = 2;
/// Optional desktop input.
pub const DESKTOP: u16 = 4;
/// Supported v1 features.
pub const KNOWN: u16 = AUDIO | GAMEPAD | DESKTOP;
/// Selectable modes in ascending order, excluding automatic 480p30.
pub const PROFILES: u8 = 0b11111;

/// Bounded peer advertisement.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct Offer {
    /// Application major, minor and patch for diagnostics.
    pub app: [u16; 3],
    /// Minimum supported protocol.
    pub min: u8,
    /// Maximum supported protocol.
    pub max: u8,
    /// Available feature flags.
    pub supported: u16,
    /// Mandatory subset for this session.
    pub required: u16,
    /// Profile masks for H.264 and HEVC respectively, bit five means contingency.
    pub profiles: [u8; 2],
}

/// Negotiated stream parameters.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct Selection {
    /// Codec index, zero for H.264 or one for HEVC.
    pub codec: u8,
    /// Single profile bit.
    pub profile: u8,
    /// Common feature set.
    pub features: u16,
}

/// Reliable messages. Each revision appends variants only.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum Control {
    /// Advertise versions and capabilities before streaming.
    Hello(Offer),
    /// Request initial configuration.
    Select(Selection),
    /// Confirm applied settings and generation.
    Start(Selection, u32),
    /// Change source by opaque ID, request number and source kind (true for window).
    Switch(u64, u32, bool),
    /// Confirm request number and new generation.
    Applied(u32, u32),
    /// Report failed request.
    Failed(u32),
    /// Update requested quality.
    Change(Selection),
    /// Local monotonic elapsed microseconds and dropped unit count.
    Stats(u64, u32),
    /// Request a fresh reference for the active generation.
    Keyframe(u32),
    /// Release session.
    End,
    /// Refuse a second client.
    Busy,
}

/// Absolute snapshot, never a delta requiring older commands.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct Input {
    /// Logical buttons.
    pub buttons: u16,
    /// Left and right X/Y axes.
    pub axes: [i16; 4],
    /// Left and right triggers.
    pub triggers: [u8; 2],
}

/// Malformed and unsupported messages have distinct outcomes.
#[derive(Debug, PartialEq, Eq)]
pub enum Error {
    /// Unsupported envelope.
    Version(u8),
    /// Incomplete, unknown, oversized or non-exact message.
    Invalid,
}

/// Encode a bounded control message with a stable bootstrap revision.
pub fn encode<'a>(message: &Control, out: &'a mut [u8; MAX_CONTROL]) -> &'a [u8] {
    out[0] = VERSION;
    let n = postcard::to_slice(message, &mut out[1..])
        .expect("fixed-width control fields fit the envelope")
        .len();
    &out[..n + 1]
}

/// Reject trailing bytes, unknown types and incompatible envelopes.
pub fn decode(bytes: &[u8]) -> Result<Control, Error> {
    if bytes.is_empty() || bytes.len() > MAX_CONTROL {
        return Err(Error::Invalid);
    }
    if bytes[0] != VERSION {
        return Err(Error::Version(bytes[0]));
    }
    exact(&bytes[1..])
}

fn exact<'a, T: Deserialize<'a>>(bytes: &'a [u8]) -> Result<T, Error> {
    let (value, rest) = postcard::take_from_bytes(bytes).map_err(|_| Error::Invalid)?;
    rest.is_empty().then_some(value).ok_or(Error::Invalid)
}

impl Input {
    /// Encode into caller-owned storage.
    pub fn encode(self, out: &mut [u8; 17]) -> &[u8] {
        postcard::to_slice(&self, out).expect("five 16-bit varints and two bytes")
    }

    /// Decode a single complete snapshot.
    pub fn decode(bytes: &[u8]) -> Result<Self, Error> {
        exact(bytes)
    }
}
