//! Single-owner session policy for pre-authorised synthetic peers.

use remoteplay_protocol::{KNOWN, Offer, PROFILES, Selection, VERSION};

/// Observable connection state.
#[derive(Debug, Default, PartialEq, Eq)]
pub enum State {
    /// No active reservation.
    #[default]
    Waiting,
    /// Pending approval.
    Pairing,
    /// Approval obtained.
    Negotiating,
    /// Requested and active selections are independent.
    Streaming(Selection, Selection),
    /// Recoverable failure, reservation retained.
    Interrupted,
}

/// Policy failures returned to the adapter.
#[derive(Debug, PartialEq, Eq)]
pub enum Error {
    /// Another Android owns this reservation.
    Busy,
    /// Stale event or illegal transition.
    State,
    /// Exchange app builds and required wire revision for offline updates.
    Version([u16; 3], [u16; 3], u8),
    /// Missing required feature or unsupported selection.
    Unsupported,
}

/// One session at a time. IDs must be fresh for each reservation.
#[derive(Default)]
pub struct Session {
    owner: Option<u64>,
    state: State,
    capabilities: Option<([u8; 2], u16)>,
}

impl Session {
    /// Inspect the current phase.
    pub fn state(&self) -> &State {
        &self.state
    }

    /// Begin pairing without displacing a previous client.
    pub fn reserve(&mut self, id: u64) -> Result<(), Error> {
        if self.owner.is_some() {
            return Err(Error::Busy);
        }
        self.owner = Some(id);
        self.state = State::Pairing;
        Ok(())
    }

    /// Record external approval and intersect capabilities.
    pub fn approve(&mut self, id: u64, a: Offer, b: Offer) -> Result<(), Error> {
        if self.owner != Some(id) || self.state != State::Pairing {
            return Err(Error::State);
        }
        if [a, b].iter().any(|p| !(p.min..=p.max).contains(&VERSION)) {
            return Err(Error::Version(a.app, b.app, VERSION));
        }
        let features = a.supported & b.supported & KNOWN;
        let modes: [u8; 2] = std::array::from_fn(|i| a.profiles[i] & b.profiles[i] & 63);
        if (a.required | b.required) & !features != 0 || (modes[0] | modes[1]) & PROFILES == 0 {
            return Err(Error::Unsupported);
        }
        self.capabilities = Some((modes, features));
        self.state = State::Negotiating;
        Ok(())
    }

    /// Select a supported mode. Codec order comes from the adapter's latency ranking.
    pub fn select(&self, id: u64, profile: u8, prefer_hevc: bool) -> Result<Selection, Error> {
        if self.owner != Some(id) {
            return Err(Error::State);
        }
        let (modes, features) = self.capabilities.ok_or(Error::State)?;
        for codec in [prefer_hevc as u8, !prefer_hevc as u8] {
            if profile.is_power_of_two() && modes[codec as usize] & profile != 0 {
                return Ok(Selection {
                    codec,
                    profile,
                    features,
                });
            }
        }
        Err(Error::Unsupported)
    }

    /// Start or update only a validated stream. Contingency is never a preference.
    pub fn apply(&mut self, id: u64, wanted: Selection, active: Selection) -> Result<(), Error> {
        for s in [wanted, active] {
            if self.select(id, s.profile, s.codec == 1)? != s {
                return Err(Error::Unsupported);
            }
        }
        if wanted.profile & PROFILES == 0 {
            return Err(Error::Unsupported);
        }
        self.state = State::Streaming(wanted, active);
        Ok(())
    }

    /// Require new approval before resuming after a failure.
    pub fn interrupt(&mut self, id: u64) {
        if self.owner == Some(id) {
            self.capabilities = None;
            self.state = State::Interrupted;
        }
    }

    /// Expire an outstanding reservation using elapsed monotonic time from the adapter.
    pub fn expire(&mut self, id: u64, elapsed: std::time::Duration) {
        if self.state == State::Pairing && elapsed.as_secs() >= 120 {
            self.close(id);
        }
    }

    /// Cancel, expire or end. Duplicate and stale events are harmless.
    pub fn close(&mut self, id: u64) {
        if self.owner == Some(id) {
            *self = Self::default();
        }
    }
}
