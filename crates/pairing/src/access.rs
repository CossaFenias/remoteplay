//! Per-device policy. Only platform vaults may persist these records.
use super::*;
use std::time::{SystemTime, UNIX_EPOCH};

/// Server-side capability bits in wire order.
#[derive(Clone, Copy)]
#[repr(u8)]
pub enum Resource {
    /// Screen.
    Image,
    /// System sound.
    Audio,
    /// Controller.
    Gamepad,
    /// Mouse and keyboard.
    Desktop,
    /// Capture source.
    Source,
    /// Profile.
    Quality,
}
/// UTC seconds for display only. Never used for lease expiry.
pub fn utc() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_secs()
}

#[derive(Clone)]
pub(super) struct Device {
    pub(super) owner: [u8; 32],
    pub(super) mask: u8,
    pub(super) auto: bool,
    pub(super) last: u64,
}
/// Protected user vault callback. Reject changes if storage fails.
pub type Save = fn(&[u8]) -> bool;
pub(super) struct Registry {
    identity: Vec<u8>,
    pub(super) entries: Vec<Device>,
    save: Save,
}
impl Registry {
    pub(super) fn empty() -> Self {
        Self {
            identity: vec![],
            entries: vec![],
            save: |_| false,
        }
    }
    fn store(&self, devices: &[Device]) -> bool {
        let mut bytes = self.identity.clone();
        for d in devices {
            bytes.extend(d.owner);
            bytes.extend([d.mask, u8::from(d.auto)]);
            bytes.extend(d.last.to_le_bytes());
        }
        (self.save)(&bytes)
    }
    pub(super) fn load(blob: &[u8], save: Save) -> Result<Self> {
        if blob.is_empty() {
            let keys = builder().generate_keypair()?;
            let mut identity = b"RP23".to_vec();
            identity.extend(keys.private);
            identity.extend(keys.public);
            let registry = Self {
                identity,
                entries: vec![],
                save,
            };
            if !registry.store(&[]) {
                return Err("vault unavailable".into());
            }
            return Ok(registry);
        }
        if !blob.starts_with(b"RP23")
            || blob.len() < 68
            || blob.len() > 68 + 42 * 32
            || !(blob.len() - 68).is_multiple_of(42)
        {
            return Err("invalid vault".into());
        }
        let mut entries = vec![];
        for row in blob[68..].chunks_exact(42) {
            if row[32] > 63 || row[33] > 1 {
                return Err("invalid policy".into());
            }
            entries.push(Device {
                owner: row[..32].try_into()?,
                mask: row[32],
                auto: row[33] == 1,
                last: u64::from_le_bytes(row[34..].try_into()?),
            });
        }
        Ok(Self {
            identity: blob[..68].to_vec(),
            entries,
            save,
        })
    }
}
impl Gate {
    pub(super) fn current(&self) -> Option<usize> {
        let owner = self.lease.as_ref()?.owner;
        self.registry.entries.iter().position(|d| d.owner == owner)
    }
    pub(super) fn effective(&self) -> u8 {
        if self.limits.paused || self.locked || !self.lease.as_ref().is_some_and(|l| l.approved) {
            return 0;
        }
        let mask = self.current().map_or(7, |i| self.registry.entries[i].mask);
        let audio = if self.limits.muted { 2 } else { 0 };
        let input = if self.limits.input_locked { 12 } else { 0 };
        mask & self.mobile & !(audio | input)
    }
    pub(super) fn resume(&mut self, owner: [u8; 32], peer: Ipv4Addr, now: Instant) -> u8 {
        let Some(index) = self.registry.entries.iter().position(|d| d.owner == owner) else {
            return 5;
        };
        if self.locked {
            return 5;
        }
        let auto = self.registry.entries[index].auto;
        self.renew(now);
        self.lease = Some(Lease {
            owner,
            peer,
            approved: auto,
            last: now,
        });
        if auto {
            self.touch();
            2
        } else {
            1
        }
    }
    pub(super) fn touch(&mut self) {
        if let Some(i) = self.current() {
            self.registry.entries[i].last = utc();
            self.registry.store(&self.registry.entries);
        }
    }
    fn change(&mut self, i: usize, action: u8) -> bool {
        let mut list = self.registry.entries.clone();
        if i >= list.len() {
            return false;
        }
        let active = self.current() == Some(i);
        match action {
            0..=5 => list[i].mask ^= 1 << action,
            6 => list[i].auto = !list[i].auto,
            7 => {
                list.remove(i);
            }
            _ => return false,
        }
        if action == 7 && active {
            self.renew(Instant::now());
        }
        if !self.registry.store(&list) {
            return false;
        }
        self.registry.entries = list;
        if self.effective() & self.pad.required != self.pad.required {
            self.pad = pad::Slot::default();
        }
        if self.effective() & 2 == 0 {
            self.audio = None;
        }
        if self.effective() & 1 == 0 {
            self.video = None;
        }
        true
    }
}
impl Host {
    /// Start with protected identity. An empty blob means first use.
    pub fn protected(ip: Ipv4Addr, blob: &[u8], save: Save) -> Result<Self> {
        let r = Registry::load(blob, save)?;
        let private = r.identity[4..36].to_vec();
        let public = r.identity[36..68].to_vec();
        Self::bind(ip, private, public, r)
    }
    /// Approve a displayed generation and optionally persist its device.
    pub fn approve(&self, generation: u64, remember: bool) -> bool {
        let mut g = self.gate.lock().unwrap();
        g.tick(Instant::now());
        if g.locked || generation != g.generation {
            return false;
        }
        let Some(owner) = g.lease.as_ref().map(|l| l.owner) else {
            return false;
        };
        if remember && g.current().is_none() {
            let mut entries = g.registry.entries.clone();
            if entries.len() >= 32 {
                return false;
            }
            entries.push(Device {
                owner,
                mask: 7,
                auto: false,
                last: utc(),
            });
            if !g.registry.store(&entries) {
                return false;
            }
            g.registry.entries = entries;
        }
        g.cable.pending = None;
        let lease = g.lease.as_mut().unwrap();
        lease.approved = true;
        lease.last = Instant::now();
        g.touch();
        true
    }
    /// One-based local alias for session history, zero for a guest.
    pub fn alias(&self) -> u32 {
        self.gate
            .lock()
            .unwrap()
            .current()
            .map_or(0, |i| i as u32 + 1)
    }
    /// Device count and selected public policy, never credentials.
    pub fn device(&self, i: usize) -> (usize, u8, bool, u64) {
        let g = self.gate.lock().unwrap();
        let items = &g.registry.entries;
        items.get(i).map_or((items.len(), 0, false, 0), |d| {
            (items.len(), d.mask, d.auto, d.last)
        })
    }
    /// Toggle a permission (0..5), confirmation policy (6), or forget (7).
    pub fn edit(&self, i: usize, action: u8) -> bool {
        self.gate.lock().unwrap().change(i, action)
    }
    /// Block all resources while the local desktop is inaccessible.
    pub fn lock(&self, locked: bool) {
        let mut g = self.gate.lock().unwrap();
        g.locked = locked;
        if locked {
            g.pad = pad::Slot::default();
            g.video = None;
            g.audio = None;
        }
    }
    /// Test the current generation before dispatching any resource action.
    pub fn allows(&self, generation: u64, resource: Resource) -> bool {
        let mut g = self.gate.lock().unwrap();
        g.tick(Instant::now());
        generation == g.generation && g.effective() & (1 << resource as u8) != 0
    }
    /// Invalidate all pending and active polls.
    pub fn stop(&self) {
        self.gate.lock().unwrap().renew(Instant::now());
    }
}
impl Client {
    /// Only return a ticket after Windows has explicitly persisted trust.
    pub fn ticket(&self) -> Option<[u8; 68]> {
        if !self.trusted {
            return None;
        }
        let mut data = [0; 68];
        data[..4].copy_from_slice(&self.addr.ip().octets());
        data[4..36].copy_from_slice(&self.public);
        data[36..].copy_from_slice(&self.owner);
        Some(data)
    }
    /// Restore an Android Keystore-protected ticket for an explicit reconnect.
    pub fn restore(data: [u8; 68]) -> Option<Self> {
        let ip = Ipv4Addr::from(<[u8; 4]>::try_from(&data[..4]).ok()?);
        if !local(ip) {
            return None;
        }
        Some(Self {
            addr: SocketAddrV4::new(ip, 47984),
            usb: false,
            usb_port: usb::PORT,
            public: data[4..36].try_into().ok()?,
            owner: data[36..].try_into().ok()?,
            invite: [0; 32],
            trusted: true,
            claimed: false,
            viewing: false,
            selection: 0,
            ping: diagnostics::Ping::default(),
            probe: (0, 0),
            catalog: [0; sources::SIZE],
            quality: 0,
            listening: false,
            mask: 0,
            mobile: 63,
        })
    }
    /// Apply Android restrictions before polling and report authorised bits.
    pub fn restricted_poll(&mut self, locked: bool, background: bool) -> Result<i64> {
        self.mobile = if !locked {
            63
        } else if background {
            2
        } else {
            0
        };
        let status = self.poll(false)?;
        Ok(i64::from(status) | (i64::from(self.mask) << 8) | (i64::from(self.trusted) << 16))
    }
}
