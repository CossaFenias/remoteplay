//! The authorised ADB reverse mapping is the bootstrap trust boundary.
//! Wi-Fi handoff always verifies the existing Noise identity and lease owner.
use super::*;

/// Device-side reverse port. The host side uses an ephemeral loopback port.
pub const PORT: u16 = 47985;

pub(super) struct Cable {
    pub active: bool,
    pub pending: Option<Instant>,
    pin: [u8; 6],
    failures: u8,
    wifi: bool,
}
impl Default for Cable {
    fn default() -> Self {
        let mut pin = [0; 6];
        for digit in &mut pin {
            loop {
                let byte = random()[0];
                if byte < 250 {
                    *digit = b'0' + byte % 10;
                    break;
                }
            }
        }
        Self {
            active: false,
            pending: None,
            pin,
            failures: 0,
            wifi: false,
        }
    }
}

impl Gate {
    pub(super) fn dispatch(&mut self, now: Instant, ip: Ipv4Addr, r: &[u8; 65], usb: bool) -> u8 {
        self.tick(now);
        if !(self.online || usb && self.waiting) {
            return 5;
        }
        match r[0] {
            5 if usb && !self.locked => {
                if self.lease.is_some() {
                    return 3;
                }
                if self.cable.failures >= 5 {
                    return 4;
                }
                if self.cable.pin != r[36..42] {
                    self.cable.failures += 1;
                    return if self.cable.failures == 5 { 4 } else { 5 };
                }
                self.generation += 1;
                self.invite = random();
                self.cable.pin.fill(0);
                self.cable.active = true;
                self.mobile = r[33] & 63;
                self.lease = Some(Lease {
                    owner: r[1..33].try_into().unwrap(),
                    peer: ip,
                    approved: true,
                    last: now,
                });
                self.cable.wifi = self.current().is_some();
                2
            }
            6 if !self.locked => {
                let Some(l) = &self.lease else { return 5 };
                if l.owner != r[1..33] || (!usb && !self.cable.wifi) {
                    return 5;
                }
                if self.cable.active == usb {
                    return if l.approved { 2 } else { 1 };
                }
                if !l.approved {
                    return 5;
                }
                let manual = !usb
                    && self
                        .current()
                        .is_some_and(|i| !self.registry.entries[i].auto);
                // Invalidate previous producers and suppress all resources until
                // a heartbeat on the new path reapplies the current mobile policy.
                self.pad = pad::Slot::default();
                self.mobile = 0;
                self.video = None;
                self.audio = None;
                self.cable.active = usb;
                self.cable.wifi = true;
                let l = self.lease.as_mut().unwrap();
                self.cable.pending = manual.then_some(l.last);
                l.peer = ip;
                l.approved = !manual;
                if manual {
                    1
                } else {
                    l.last = now;
                    2
                }
            }
            1 | 2 if self.cable.active == usb => self.handle(now, ip, r),
            0 | 3 if !usb && self.cable.active => 3,
            0 | 3 if !usb => self.handle(now, ip, r),
            _ => 5,
        }
    }
}

/// Keep the listener alive only while this mapping is installed.
pub struct Bridge {
    port: u16,
    live: Arc<()>,
    gate: std::sync::Weak<Mutex<Gate>>,
}
impl Drop for Bridge {
    fn drop(&mut self) {
        if let Some(gate) = self.gate.upgrade()
            && let Ok(mut g) = gate.lock()
            && g.bridge == Some(self.port)
        {
            g.bridge = None;
            if g.cable.active {
                g.pad = pad::Slot::default();
                g.mobile = 0;
                g.video = None;
                g.audio = None;
            }
        }
    }
}
impl Bridge {
    /// Destination for adb reverse. Never forward the Wi-Fi listener.
    pub fn port(&self) -> u16 {
        self.port
    }
}
impl Host {
    /// Return display digits only while the current invitation is usable.
    pub fn pin(&self) -> Option<String> {
        let mut g = self.gate.lock().unwrap();
        g.tick(Instant::now());
        (g.lease.is_none() && !g.locked && (g.online || g.waiting) && g.cable.failures < 5)
            .then(|| String::from_utf8(g.cable.pin.to_vec()).unwrap())
    }
    /// Active lease transport for the desktop.
    pub fn using_usb(&self) -> bool {
        self.gate.lock().unwrap().cable.active
    }

    /// Bind a dedicated listener for one physical ADB device.
    pub fn bridge(&self) -> Result<Bridge> {
        let listener = TcpListener::bind((Ipv4Addr::LOCALHOST, 0))?;
        listener.set_nonblocking(true)?;
        let bridge = Bridge {
            port: listener.local_addr()?.port(),
            live: Arc::new(()),
            gate: Arc::downgrade(&self.gate),
        };
        self.gate.lock().unwrap().bridge = Some(bridge.port);
        let running = Arc::downgrade(&bridge.live);
        let gate = Arc::downgrade(&self.gate);
        let private = self.bridge_key.clone();
        let public = self.key.clone();
        std::thread::spawn(move || {
            while running.strong_count() != 0 {
                let Some(gate) = gate.upgrade() else { break };
                if let Ok((mut s, _)) = listener.accept() {
                    let _ = s.set_nonblocking(false);
                    let _ = s.set_write_timeout(Some(Duration::from_secs(1)));
                    if s.write_all(&public).is_ok() {
                        let _ = serve(&mut s, &private, &gate, Ipv4Addr::LOCALHOST, true);
                    }
                } else {
                    std::thread::sleep(Duration::from_millis(8));
                }
            }
        });
        Ok(bridge)
    }
}

fn endpoint(port: u16) -> SocketAddrV4 {
    SocketAddrV4::new(Ipv4Addr::LOCALHOST, port)
}

fn identify(port: u16) -> Result<(TcpStream, [u8; 32])> {
    let timeout = Duration::from_millis(400);
    let mut s = TcpStream::connect_timeout(&endpoint(port).into(), timeout)?;
    s.set_read_timeout(Some(timeout))?;
    let mut public = [0; 32];
    s.read_exact(&mut public)?;
    Ok((s, public))
}

impl Client {
    pub(super) fn connect(&self, usb: bool) -> Result<TcpStream> {
        if usb {
            let (stream, key) = identify(self.usb_port)?;
            if self.public != key {
                return Err("different host".into());
            }
            return Ok(stream);
        }
        Ok(TcpStream::connect_timeout(
            &self.addr.into(),
            Duration::from_secs(1),
        )?)
    }
    /// Consume a one-use PIN. A locally unlocked ticket can supply a known
    /// Wi-Fi route only when the USB identity matches the stored server.
    pub fn pair_usb(pin: &[u8], previous: Option<Self>) -> Result<(Self, u8)> {
        Self::pair_at(PORT, pin, previous)
    }
    fn pair_at(port: u16, pin: &[u8], previous: Option<Self>) -> Result<(Self, u8)> {
        if pin.len() != 6 || !pin.iter().all(u8::is_ascii_digit) {
            return Err("pin length".into());
        }
        let (_, public) = identify(port)?;
        let mut client = previous
            .filter(|c| c.trusted && c.public == public && !c.claimed)
            .unwrap_or_else(|| Self {
                addr: endpoint(port),
                usb: true,
                usb_port: port,
                public,
                invite: [0; 32],
                owner: random(),
                claimed: false,
                viewing: false,
                selection: 0,
                ping: diagnostics::Ping::default(),
                probe: (0, 0),
                catalog: [0; sources::SIZE],
                quality: 0,
                listening: false,
                trusted: false,
                mobile: 63,
                mask: 0,
            });
        client.usb_port = port;
        let status = client.exchange(5, true, pin)?;
        Ok((client, status))
    }
    /// A probe never sends the session credential or changes transport.
    pub fn cable_present(&self) -> bool {
        !self.usb
            && self.claimed
            && identify(self.usb_port).is_ok_and(|(_, key)| key == self.public)
    }
    /// Current transport and availability of a previously authorised LAN route.
    pub fn using_usb(&self) -> bool {
        self.usb
    }
    /// Only return to an address obtained through a QR or verified ticket.
    pub fn can_return(&self) -> bool {
        self.usb && self.addr.port() == 47984
    }
    /// Call after affirmative consent for USB, or configured recovery for Wi-Fi.
    pub fn switch(&mut self, usb: bool) -> Result<u8> {
        if !self.claimed || (!usb && !self.can_return()) {
            return Err("no authorised route".into());
        }
        let code = self.exchange(6, usb, &[])?;
        if matches!(code, 1 | 2) {
            self.viewing = false;
            self.listening = false;
        }
        Ok(code)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pin_limits() {
        let now = Instant::now();
        let mut g = Gate::new(now);
        let mut r = [0; 65];
        r[0] = 5;
        for _ in 0..4 {
            assert_eq!(g.dispatch(now, Ipv4Addr::LOCALHOST, &r, true), 5);
        }
        assert_eq!(g.dispatch(now, Ipv4Addr::LOCALHOST, &r, true), 4);
        r[36..42].copy_from_slice(&g.cable.pin);
        assert_eq!(g.dispatch(now, Ipv4Addr::LOCALHOST, &r, true), 4);
        g.tick(now + Duration::from_secs(120));
        assert_eq!(g.cable.failures, 0);
        assert_eq!(
            g.dispatch(
                now + Duration::from_secs(120),
                Ipv4Addr::LOCALHOST,
                &r,
                false
            ),
            5
        );
    }

    #[test]
    fn recovery_deadline() {
        let now = Instant::now();
        let mut g = Gate::new(now);
        let mut r = [0; 65];
        r[0] = 5;
        r[36..42].copy_from_slice(&g.cable.pin);
        let ip = Ipv4Addr::LOCALHOST;
        assert_eq!(g.dispatch(now, ip, &r, true), 2);
        let id = g.generation;
        g.tick(now + Duration::from_secs(29));
        assert_eq!(id, g.generation);
        g.tick(now + Duration::from_secs(30));
        assert!(g.lease.is_none());
        assert!(!g.cable.active);
        r[0] = 6;
        assert_eq!(g.dispatch(now + Duration::from_secs(31), ip, &r, true), 5);
    }

    #[test]
    fn offline_bridge() {
        let host = Host::protected(Ipv4Addr::UNSPECIFIED, &[], |_| true).unwrap();
        let bridge = host.bridge().unwrap();
        let pin = host.pin().unwrap();
        let (mut c, status) = Client::pair_at(bridge.port(), pin.as_bytes(), None).unwrap();
        assert_eq!(status, 2);
        assert!(host.pin().is_none());
        assert!(!c.can_return());
        assert!(c.switch(false).is_err());
        assert_eq!(
            Client::pair_at(bridge.port(), pin.as_bytes(), None)
                .unwrap()
                .1,
            3
        );
        let mut picture = c.video().unwrap();
        let mut writer = c.gamepad().unwrap();
        let mut reader = host.take_gamepad().unwrap();
        let mut held = [0; 12];
        held[2] = 255;
        writer.send(held).unwrap();
        assert_eq!(reader.next_state(&host).unwrap().triggers[0], 255);
        assert!(reader.next_state(&host).is_err());
        let mut writer = c.gamepad().unwrap();
        let mut reader = host.take_gamepad().unwrap();
        writer.send(held).unwrap();
        let mut sound = c.audio().unwrap();
        let mut v = host.take_video().unwrap();
        let mut a = host.take_audio().unwrap();
        v.send(77, true, &[5; 4000]).unwrap();
        a.opus(77, &[9; 160]).unwrap();
        assert_eq!(sound.read().unwrap().unwrap().1, &[9; 160]);
        assert_eq!(picture.read().unwrap().unwrap().1, &[5; 4000]);
        assert_eq!(c.poll(false).unwrap(), 2);
        host.listen(false).unwrap();
        assert!(reader.next_state(&host).is_err());
        assert!(!v.active(&host));
        assert!(!a.active(&host));
        assert_eq!(c.poll(false).unwrap(), 5);
    }
}
