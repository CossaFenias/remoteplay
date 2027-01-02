//! Offline QR invitation and short-lived admission leases.
pub mod access;
pub mod diagnostics;
pub mod pad;
pub mod sources;
pub mod usb;
pub mod video;
use access::Registry;
use snow::Builder;
use std::io::{Read, Write};
use std::net::{Ipv4Addr, SocketAddrV4, TcpListener, TcpStream, UdpSocket};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

type Result<T> = std::result::Result<T, Box<dyn std::error::Error>>;
fn builder() -> Builder<'static> {
    Builder::new("Noise_NK_25519_ChaChaPoly_BLAKE2s".parse().unwrap())
}
fn random() -> [u8; 32] {
    let mut bytes = [0; 32];
    getrandom::fill(&mut bytes).expect("OS entropy unavailable");
    bytes
}
fn local(ip: Ipv4Addr) -> bool {
    ip.is_private() || ip.is_link_local() || cfg!(test) && ip.is_loopback()
}

/// A candidate decoded locally. Never print or persist it.
pub struct Client {
    addr: SocketAddrV4,
    usb: bool,
    usb_port: u16,
    public: [u8; 32],
    invite: [u8; 32],
    owner: [u8; 32],
    claimed: bool,
    viewing: bool,
    selection: u32,
    ping: diagnostics::Ping,
    probe: (u8, u64),
    catalog: [u8; sources::SIZE],
    quality: u32,
    listening: bool,
    trusted: bool,
    mobile: u8,
    mask: u8,
}
impl Client {
    fn parse(code: &str) -> Option<Self> {
        let mut fields = code.split('/');
        if fields.next()? != "RP1" {
            return None;
        }
        let addr: SocketAddrV4 = fields.next()?.parse().ok()?;
        if !local(*addr.ip()) || addr.port() != 47984 {
            return None;
        }
        let data = fields.next()?;
        if !data.is_ascii() || data.len() != 128 || fields.next().is_some() {
            return None;
        }
        let mut bytes = [0; 64];
        for (i, v) in bytes.iter_mut().enumerate() {
            *v = u8::from_str_radix(&data[2 * i..2 * i + 2], 16).ok()?;
        }
        Some(Self {
            addr,
            usb: false,
            usb_port: usb::PORT,
            public: bytes[..32].try_into().ok()?,
            invite: bytes[32..].try_into().ok()?,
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
        })
    }

    /// Inspect only the camera luminance plane.
    pub fn scan(w: usize, h: usize, y: &[u8]) -> Option<Self> {
        if !(64..=1920).contains(&w) || !(64..=1080).contains(&h) || y.len() < w * h {
            return None;
        }
        let mut image = rqrr::PreparedImage::prepare_from_greyscale(w, h, |x, y0| y[y0 * w + x]);
        image
            .detect_grids()
            .iter()
            .find_map(|g| Self::parse(&g.decode().ok()?.1))
    }

    /// Start, refresh, resume or cancel a reservation on a worker thread.
    pub fn poll(&mut self, cancel: bool) -> Result<u8> {
        self.exchange(
            if cancel {
                2
            } else if self.claimed {
                1
            } else if self.trusted {
                3
            } else {
                0
            },
            self.usb,
            &[],
        )
    }

    /// Time an authorized synthetic response. A tap marks the host UI only.
    pub fn probe(&mut self, tap: bool) -> u64 {
        if !self.claimed || self.mask & 1 == 0 {
            return 0;
        }
        self.probe = (if tap { 2 } else { 1 }, 0);
        let ok = self.poll(false).is_ok();
        let (_, result) = std::mem::take(&mut self.probe);
        if ok { result } else { 0 }
    }

    fn exchange(&mut self, op: u8, usb: bool, pin: &[u8]) -> Result<u8> {
        let mut stream = self.connect(usb)?;
        let handshake = builder()
            .remote_public_key(&self.public)?
            .build_initiator()?;
        let mut channel = handshake_io(&mut stream, handshake, true)?;
        let mut request = [0; 65];
        request[0] = op;
        request[1..33].copy_from_slice(&self.owner);
        if request[0] == 0 {
            request[33..].copy_from_slice(&self.invite);
        } else {
            request[33] = self.mobile;
            request[34] = u8::from(self.viewing);
            request[35] = u8::from(self.listening);
            if op == 1 {
                request[36..40].copy_from_slice(&self.quality.to_be_bytes());
                request[40] = 1;
                request[49] = self.probe.0;
                request[41..45].copy_from_slice(&self.selection.to_be_bytes());
                request[45..49].copy_from_slice(&self.catalog[..4]);
                self.selection = 0;
            }
            if op == 5 {
                request[36..42].copy_from_slice(pin);
            }
        }
        let mut packet = [0; 81];
        channel.write_message(&request, &mut packet)?;
        let sent = Instant::now();
        stream.write_all(&packet)?;
        let mut reply = [0; 19];
        stream.read_exact(&mut reply)?;
        let mut status = [0; 3];
        channel.read_message(&reply, &mut status)?;
        let now = Instant::now();
        if op != 1 || status[0] != 2 || status[1] & 1 == 0 || self.usb != usb || !self.viewing {
            self.ping = diagnostics::Ping::default();
        }
        if matches!(status[0], 1 | 2) {
            self.usb = usb;
            self.claimed = true;
            self.invite.fill(0);
        }
        if op == 1 && status[0] == 2 && status[2] & 128 != 0 {
            let mut extra = [0; sources::SIZE + 16];
            stream.read_exact(&mut extra)?;
            channel.read_message(&extra, &mut self.catalog)?;
            status[2] &= 127;
            if self.viewing && status[1] & 1 != 0 {
                let p95 = self.ping.record(now, now.duration_since(sent));
                self.catalog[10..12].copy_from_slice(&p95.to_be_bytes());
            }
        }
        if status[2] & 64 != 0 && self.probe.0 != 0 {
            status[2] &= !64;
            let mut bytes = vec![0; 32784];
            let mut plain = vec![0; 32768];
            stream.read_exact(&mut bytes)?;
            channel.read_message(&bytes, &mut plain)?;
            let elapsed = sent.elapsed().as_micros().max(1);
            let kbps = (32768 * 8000 / elapsed).min(0xffffff) as u64;
            let ms = now.duration_since(sent).as_millis().min(65534) as u64;
            let host = u16::from_be_bytes([plain[0], plain[1]]);
            self.probe.1 = (u64::from(host) << 40) | (kbps << 16) | (ms + 1);
        }
        self.mask = status[1];
        self.trusted = status[2] == 1;
        Ok(status[0])
    }
}

fn handshake_io(
    s: &mut TcpStream,
    mut hs: snow::HandshakeState,
    initiator: bool,
) -> Result<snow::TransportState> {
    // Winsock accepted sockets inherit the nonblocking listener mode.
    s.set_nonblocking(false)?;
    let wait = Some(Duration::from_secs(1));
    s.set_read_timeout(wait)?;
    s.set_write_timeout(wait)?;
    s.set_nodelay(true)?;
    let mut block = [0; 48];
    for writing in [initiator, !initiator] {
        if writing {
            let n = hs.write_message(&[], &mut block)?;
            s.write_all(&block[..n])?;
        } else {
            s.read_exact(&mut block)?;
            hs.read_message(&block, &mut [])?;
        }
    }
    Ok(hs.into_transport_mode()?)
}

struct Lease {
    owner: [u8; 32],
    peer: Ipv4Addr,
    approved: bool,
    last: Instant,
}
/// Temporary host restrictions, scoped to a single approved lease.
#[derive(Default, Clone, Copy, Debug, PartialEq, Eq)]
pub struct Restrictions {
    /// Stop every resource while keeping the approval alive.
    pub paused: bool,
    /// Block audio output.
    pub muted: bool,
    /// Block gamepad and desktop input.
    pub input_locked: bool,
}

struct Gate {
    bridge: Option<u16>,
    cable: usb::Cable,
    limits: Restrictions,
    online: bool,
    waiting: bool,
    rtt_ms: Option<u32>,
    marker: Option<Instant>,
    registry: Registry,
    locked: bool,
    mobile: u8,
    invite: [u8; 32],
    born: Instant,
    lease: Option<Lease>,
    generation: u64,
    pad: pad::Slot,
    sources: sources::Catalog,
    desktop_ready: bool,
    video: Option<video::Offer>,
    audio: Option<video::Offer>,
}
impl Gate {
    fn new(now: Instant) -> Self {
        Self {
            cable: usb::Cable::default(),
            bridge: None,
            limits: Restrictions::default(),
            online: true,
            waiting: false,
            rtt_ms: None,
            marker: None,
            invite: random(),
            born: now,
            lease: None,
            generation: 0,
            pad: pad::Slot::default(),
            sources: sources::Catalog::default(),
            desktop_ready: false,
            video: None,
            audio: None,
            registry: Registry::empty(),
            locked: false,
            mobile: 63,
        }
    }
    fn renew(&mut self, now: Instant) {
        self.cable = usb::Cable::default();
        self.invite = random();
        self.born = now;
        self.generation += 1;
        self.sources = sources::Catalog::default();
        self.limits = Restrictions::default();
        self.rtt_ms = None;
        self.marker = None;
        self.lease = None;
        self.desktop_ready = false;
        self.pad = pad::Slot::default();
        self.audio = None;
        self.video = None;
    }
    fn tick(&mut self, now: Instant) {
        let expired = if let Some(start) = self.cable.pending {
            now.saturating_duration_since(start) >= Duration::from_secs(30)
        } else {
            match &self.lease {
                Some(l) if l.approved => now.duration_since(l.last).as_secs() >= 30,
                _ => now.duration_since(self.born).as_secs() >= 120,
            }
        };
        if expired {
            self.renew(now);
        }
    }
    fn handle(&mut self, now: Instant, ip: Ipv4Addr, r: &[u8; 65]) -> u8 {
        self.tick(now);
        if !(self.online || self.waiting && self.cable.active) {
            return 5;
        }
        if self.lease.is_none() && r[0] == 3 {
            self.mobile = r[33] & 63;
            return self.resume(r[1..33].try_into().unwrap(), ip, now);
        }
        if let Some(l) = &mut self.lease {
            if r[0] == 0 || l.owner != r[1..33] {
                return 3;
            }
            if r[0] == 2 {
                self.renew(now);
                return 5;
            }
            if r[0] != 1 {
                return 5;
            }
            self.mobile = r[33] & 63;
            if self.mobile & self.pad.required != self.pad.required || r[34] != 1 || l.peer != ip {
                self.pad = pad::Slot::default();
            }
            if self.mobile & 2 == 0 || r[35] != 1 || l.peer != ip {
                self.audio = None;
            }
            if self.mobile & 1 == 0 || r[34] != 1 || l.peer != ip {
                self.video = None;
            } else if let Some(video) = self.video.as_mut() {
                video.quality = u32::from_be_bytes(r[36..40].try_into().unwrap());
            }
            if self.cable.pending.is_none() {
                l.last = now;
            }
            l.peer = ip;
            return if l.approved { 2 } else { 1 };
        }
        if r[0] != 0 {
            return 5;
        }
        if self.invite != r[33..] {
            return 4;
        }
        self.mobile = 63;
        self.lease = Some(Lease {
            owner: r[1..33].try_into().unwrap(),
            peer: ip,
            approved: false,
            last: now,
        });
        self.generation += 1;
        self.sources = sources::Catalog::default();
        self.invite = random();
        1
    }
}

fn listen(addr: SocketAddrV4) -> Result<(TcpListener, UdpSocket)> {
    if !local(*addr.ip()) {
        return Err("LAN address required".into());
    }
    let tcp = TcpListener::bind(addr)?;
    tcp.set_nonblocking(true)?;
    let udp = UdpSocket::bind((Ipv4Addr::UNSPECIFIED, 47998))?;
    udp.set_nonblocking(true)?;
    Ok((tcp, udp))
}

/// Windows approval handle. Network workers exit on drop.
pub struct Host {
    gate: Arc<Mutex<Gate>>,
    addr: Mutex<SocketAddrV4>,
    key: Vec<u8>,
    bridge_key: Vec<u8>,
    sockets: Arc<Mutex<Option<(TcpListener, UdpSocket)>>>,
}
impl Host {
    /// Bind only on the selected LAN address. UDP accepts discovery broadcasts.
    pub fn start(ip: Ipv4Addr) -> Result<Self> {
        if !local(ip) {
            return Err("LAN address required".into());
        }
        let keys = builder().generate_keypair()?;
        Self::bind(ip, keys.private, keys.public, Registry::empty())
    }
    fn bind(ip: Ipv4Addr, private: Vec<u8>, public: Vec<u8>, registry: Registry) -> Result<Self> {
        let addr = SocketAddrV4::new(ip, 47984);
        let initial = if ip.is_unspecified() {
            None
        } else {
            Some(listen(addr)?)
        };
        let sockets = Arc::new(Mutex::new(initial));
        let network = sockets.clone();
        let gate = Arc::new(Mutex::new(Gate::new(Instant::now())));
        let weak = Arc::downgrade(&gate);
        let bridge_key = private.clone();
        gate.lock().unwrap().registry = registry;
        gate.lock().unwrap().online = !ip.is_unspecified();
        gate.lock().unwrap().waiting = ip.is_unspecified();
        std::thread::spawn(move || {
            while let Some(shared) = weak.upgrade() {
                let binding = network.lock().unwrap();
                let Some((tcp, udp)) = binding.as_ref() else {
                    drop(binding);
                    drop(shared);
                    std::thread::sleep(Duration::from_millis(50));
                    continue;
                };
                let mut probe = [0; 32];
                if let Ok((n, peer)) = udp.recv_from(&mut probe)
                    && &probe[..n] == b"RP1?"
                    && let std::net::IpAddr::V4(source) = peer.ip()
                    && local(source)
                {
                    let busy = shared.lock().unwrap().lease.is_some();
                    let ip = tcp.local_addr().expect("bound listener").ip();
                    let reply = format!("RP1/{ip}/{}/RemotePlay-PC", u8::from(busy));
                    let _ = udp.send_to(reply.as_bytes(), peer);
                }
                let incoming = tcp.accept();
                drop(binding);
                if let Ok((mut stream, peer)) = incoming
                    && let std::net::IpAddr::V4(source) = peer.ip()
                    && local(source)
                {
                    let _ = serve(&mut stream, &private, &shared, source, false);
                }
                drop(shared);
                std::thread::sleep(Duration::from_millis(10));
            }
        });
        Ok(Self {
            gate,
            addr: Mutex::new(addr),
            key: public,
            bridge_key,
            sockets,
        })
    }

    /// Address selected for this instance. An unspecified address has no sockets.
    pub fn address(&self) -> Ipv4Addr {
        *self.addr.lock().unwrap().ip()
    }

    /// Automatic startup is enabled but no private address is bound yet.
    pub fn waiting(&self) -> bool {
        self.gate.lock().unwrap().waiting
    }

    /// Retry first startup after the system obtains a private address.
    pub fn attach_lan(&self, ip: Ipv4Addr) -> Result<()> {
        let mut binding = self.sockets.lock().unwrap();
        let mut addr = self.addr.lock().unwrap();
        if !addr.ip().is_unspecified() || binding.is_some() {
            return Err("already configured".into());
        }
        let mut g = self.gate.lock().unwrap();
        if !g.waiting {
            return Err("server stopped".into());
        }
        let target = SocketAddrV4::new(ip, 47984);
        *binding = Some(listen(target)?);
        *addr = target;
        g.waiting = false;
        g.online = true;
        if !g.cable.active {
            g.renew(Instant::now());
        }
        Ok(())
    }

    /// Stop admission and release both ports, or bind them before advertising.
    pub fn listen(&self, enabled: bool) -> Result<()> {
        let mut binding = self.sockets.lock().unwrap();
        if self.address().is_unspecified() {
            let mut g = self.gate.lock().unwrap();
            g.waiting = enabled;
            if !enabled {
                g.renew(Instant::now());
            }
            return Ok(());
        }
        if binding.is_some() == enabled {
            return Ok(());
        }
        let next = if enabled {
            Some(listen(*self.addr.lock().unwrap())?)
        } else {
            None
        };
        let mut g = self.gate.lock().unwrap();
        g.online = enabled;
        g.renew(Instant::now());
        *binding = next;
        Ok(())
    }

    /// Listener, desktop lock, temporary restrictions and control round trip.
    pub fn status(&self) -> (bool, bool, Restrictions, Option<u32>) {
        let g = self.gate.lock().unwrap();
        (g.online, g.locked, g.limits, g.rtt_ms)
    }

    /// Restrict an approved session. A desktop lock always takes precedence.
    pub fn restrict(&self, id: u64, limits: Restrictions) -> bool {
        let mut g = self.gate.lock().unwrap();
        g.tick(Instant::now());
        if g.generation != id || !g.lease.as_ref().is_some_and(|l| l.approved) {
            return false;
        }
        if limits.paused {
            g.video = None;
        }
        if limits.paused || limits.muted {
            g.audio = None;
        }
        if limits.paused || limits.input_locked {
            g.pad = pad::Slot::default();
        }
        g.limits = limits;
        true
    }

    /// Generation, remaining seconds, peer and approval state.
    pub fn view(&self) -> (u64, u64, Option<Ipv4Addr>, bool) {
        let mut state = self.gate.lock().unwrap();
        state.tick(Instant::now());
        let l = state.lease.as_ref();
        (
            state.generation,
            120u64.saturating_sub(state.born.elapsed().as_secs()),
            l.map(|v| v.peer),
            l.is_some_and(|v| v.approved),
        )
    }
    /// Ignore stale UI actions.
    pub fn decide(&self, generation: u64, allow: bool) {
        let mut state = self.gate.lock().unwrap();
        let now = Instant::now();
        state.tick(now);
        if state.generation != generation {
            return;
        }
        if allow {
            drop(state);
            self.approve(generation, false);
        } else {
            state.renew(now)
        }
    }
    /// Monochrome QR including a four-module quiet zone.
    pub fn qr(&self) -> (usize, Vec<u8>) {
        use std::fmt::Write;
        let mut text = format!("RP1/{}/", *self.addr.lock().unwrap());
        let invite = self.gate.lock().unwrap().invite;
        for b in self.key.iter().chain(&invite) {
            write!(text, "{b:02X}").unwrap();
        }
        let code = qrcode::QrCode::new(text).unwrap();
        let side = (code.width() + 8) * 6;
        let mut pixels = vec![255; side * side];
        for y in 24..side - 24 {
            for x in 24..side - 24 {
                if code[(x / 6 - 4, y / 6 - 4)] == qrcode::Color::Dark {
                    pixels[y * side + x] = 0
                }
            }
        }
        (side, pixels)
    }
}

fn serve(s: &mut TcpStream, key: &[u8], gate: &Mutex<Gate>, ip: Ipv4Addr, usb: bool) -> Result<()> {
    let hs = builder().local_private_key(key)?.build_responder()?;
    let mut channel = handshake_io(s, hs, false)?;
    let sent = Instant::now();
    let mut packet = [0; 81];
    s.read_exact(&mut packet)?;
    let mut request = [0; 65];
    channel.read_message(&packet, &mut request)?;
    if matches!(request[0], 7 | 8) {
        return pad::offer(s, channel, gate, ip, &request, usb);
    }
    if request[0] == 4 {
        return video::offer(s, &mut channel, gate, ip, &request, usb);
    }
    let mut extra = None;
    let mut probe = None;
    let response = {
        let mut g = gate.lock().unwrap();
        if usb && g.bridge != Some(s.local_addr()?.port()) {
            return Err("retired bridge".into());
        }
        let status = g.dispatch(Instant::now(), ip, &request, usb);
        if status == 2 {
            g.rtt_ms = Some(sent.elapsed().as_millis().min(9999) as u32);
            if request[0] == 1 && request[40] == 1 {
                extra = Some(g.source_reply(&request));
                if matches!(request[49], 1 | 2) && g.effective() & 1 != 0 {
                    if request[49] == 2 {
                        g.marker = Some(Instant::now());
                    }
                    probe = Some(g.video.as_ref().map_or(0, |v| v.worker_ms));
                }
            }
            let mask = g.input_mask() | (u8::from(g.limits.paused) << 6);
            [
                2,
                mask,
                u8::from(g.current().is_some())
                    | (u8::from(extra.is_some()) << 7)
                    | (u8::from(probe.is_some()) << 6),
            ]
        } else {
            [status, 0, 0]
        }
    };
    let mut reply = [0; 19];
    channel.write_message(&response, &mut reply)?;
    s.write_all(&reply)?;
    if let Some(data) = extra {
        let mut encrypted = [0; sources::SIZE + 16];
        channel.write_message(&data, &mut encrypted)?;
        s.write_all(&encrypted)?;
    }
    if let Some(ms) = probe {
        let mut plain = vec![0; 32768];
        plain[..2].copy_from_slice(&ms.to_be_bytes());
        let mut packet = vec![0; 32784];
        channel.write_message(&plain, &mut packet)?;
        s.write_all(&packet)?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn offline() {
        let standby = Host::protected(Ipv4Addr::UNSPECIFIED, &[], |_| true).unwrap();
        assert!(!standby.status().0);
        assert!(standby.waiting());
        standby.listen(false).unwrap();
        assert!(!standby.waiting());
        assert!(standby.attach_lan(Ipv4Addr::LOCALHOST).is_err());
        standby.listen(true).unwrap();
        assert!(standby.waiting());
        assert!(standby.attach_lan(Ipv4Addr::UNSPECIFIED).is_err());
        assert!(standby.attach_lan(Ipv4Addr::new(8, 8, 8, 8)).is_err());
        static VAULT: Mutex<Vec<u8>> = Mutex::new(vec![]);
        let host = Host::protected(Ipv4Addr::LOCALHOST, &[], |data| {
            *VAULT.lock().unwrap() = data.to_vec();
            true
        })
        .unwrap();
        let discovery = UdpSocket::bind((Ipv4Addr::LOCALHOST, 0)).unwrap();
        let wait = Some(Duration::from_secs(2));
        discovery.set_read_timeout(wait).unwrap();
        discovery.connect((Ipv4Addr::LOCALHOST, 47998)).unwrap();
        let discover = || {
            discovery.send(b"RP1?").unwrap();
            let mut reply = [0; 96];
            let n = discovery.recv(&mut reply).unwrap();
            String::from_utf8(reply[..n].to_vec()).unwrap()
        };
        assert_eq!(discover(), "RP1/127.0.0.1/0/RemotePlay-PC");
        let (n, bytes) = host.qr();
        let scan = || Client::scan(n, n, &bytes).unwrap();
        let mut a = scan();
        let mut b = scan();
        assert_eq!(a.poll(false).unwrap(), 1);
        assert_eq!(discover(), "RP1/127.0.0.1/1/RemotePlay-PC");
        assert_eq!(b.poll(false).unwrap(), 3);
        host.decide(host.view().0, false);
        assert_eq!(a.poll(false).unwrap(), 5);
        assert_eq!(b.poll(false).unwrap(), 4);
        let (n, bytes) = host.qr();
        let mut c = Client::scan(n, n, &bytes).unwrap();
        assert_eq!(c.poll(false).unwrap(), 1);
        assert!(host.approve(host.view().0, false));
        assert_eq!(c.poll(false).unwrap(), 2);
        assert_eq!(b.probe(true), 0);
        assert!(!host.marker());
        assert_ne!(c.probe(false), 0);
        assert!(!host.marker());
        assert_ne!(c.probe(true), 0);
        assert!(host.marker());
        assert!(b.video().is_err());
        assert!(host.take_video().is_none());
        let mut receiver = c.video().unwrap();
        let mut sender = host.take_video().unwrap();
        assert!(b.gamepad().is_err());
        let mut writer = c.gamepad().unwrap();
        let mut reader = host.take_gamepad().unwrap();
        let mut press = [0; 12];
        press[9] = 1;
        writer.send(press).unwrap();
        writer.send([0; 12]).unwrap();
        assert_eq!(reader.next_state(&host).unwrap().axes[2], 256);
        assert_eq!(reader.next_state(&host).unwrap(), pad::State::default());
        assert!(sender.active(&host));
        assert!(b.audio().is_err());
        let mut sound = c.audio().unwrap();
        let mut audio = host.take_audio().unwrap();
        assert!(audio.active(&host));
        audio.opus(12, &[42; 160]).unwrap();
        assert_eq!(sound.read().unwrap().unwrap(), (12, &[42; 160][..]));
        let unit = vec![42; 2456];
        sender.capture_rate(&host, 37);
        c.set_quality(0x4000_4003);
        assert_eq!(c.poll(false).unwrap(), 2);
        assert_eq!(&c.sources(0)[8..10], &38u16.to_be_bytes());
        assert_eq!(sender.quality(&host), (0x4000_4003, false));
        sender.set_format(0xb21);
        sender.send(12, true, &unit).unwrap();
        assert_eq!(receiver.read().unwrap().unwrap(), (12, unit.as_slice()));
        assert_eq!(receiver.format(), 0xb21);
        let id = host.view().0;
        let entry = sources::Source {
            id: 17,
            kind: 3,
            width: 900,
            height: 600,
            allowed: false,
        };
        host.publish(id, vec![entry]);
        assert!(host.choose(id, 17, true));
        c.sources(17);
        assert_eq!(c.poll(false).unwrap(), 2);
        assert_eq!(host.sources().active, 0);
        assert_eq!(c.sources(0)[15], 0);
        assert!(host.choose(id, 17, false));
        assert!(!sender.active(&host));
        assert!(audio.active(&host));
        assert!(c.video().is_err());
        c.poll(false).unwrap();
        assert_eq!(c.sources(0)[7], 17);
        let _window = c.video().unwrap();
        let window = host.take_video().unwrap();
        host.publish(id, vec![]);
        assert_eq!(host.sources().active, sources::LOST);
        assert!(!window.active(&host));
        assert!(!host.choose(id, 17, false));
        assert!(host.choose(id, 0, false));
        c.poll(false).unwrap();
        let _pattern = c.video().unwrap();
        let sender = host.take_video().unwrap();
        let bridge = host.bridge().unwrap();
        c.usb_port = bridge.port();
        assert!(c.cable_present());
        assert!(!host.using_usb());
        assert!(sender.active(&host));
        assert_eq!(c.switch(true).unwrap(), 2);
        assert!(!sender.active(&host));
        assert!(!audio.active(&host));
        assert!(!host.allows(id, access::Resource::Gamepad));
        assert_eq!(c.poll(false).unwrap(), 2);
        assert!(host.using_usb());
        assert_eq!(c.exchange(1, false, &[]).unwrap(), 5);
        drop(bridge);
        assert_eq!(c.switch(false).unwrap(), 2);
        assert_eq!(c.poll(false).unwrap(), 2);
        assert_eq!(id, host.view().0);
        assert!(!host.using_usb());
        let pause = Restrictions {
            paused: true,
            ..Default::default()
        };
        assert!(!host.restrict(id - 1, pause));
        assert!(host.restrict(id, pause));
        assert!(!audio.active(&host));
        assert!(c.audio().is_err());
        assert_eq!(c.restricted_poll(false, false).unwrap() >> 8 & 127, 64);
        assert!(!sender.active(&host));
        assert!(c.video().is_err());
        host.lock(true);
        assert!(host.restrict(id, Restrictions::default()));
        assert!(!host.allows(id, access::Resource::Image));
        host.lock(false);
        assert!(host.restrict(
            id,
            Restrictions {
                paused: false,
                muted: true,
                input_locked: true
            }
        ));
        assert_eq!(c.restricted_poll(false, false).unwrap() >> 8 & 63, 1);
        assert!(c.audio().is_err());
        assert!(host.restrict(id, Restrictions::default()));
        let _sound = c.audio().unwrap();
        let music = host.take_audio().unwrap();
        assert!(music.active(&host));
        assert_eq!(c.restricted_poll(true, true).unwrap() >> 8 & 63, 2);
        assert!(music.active(&host));
        assert!(c.video().is_err());
        assert_eq!(c.restricted_poll(true, false).unwrap() >> 8 & 63, 0);
        assert!(!music.active(&host));
        assert_eq!(c.poll(false).unwrap(), 2);
        c.restricted_poll(false, false).unwrap();
        let _sound = c.audio().unwrap();
        let music = host.take_audio().unwrap();
        c.detach_audio();
        c.poll(false).unwrap();
        assert!(!music.active(&host));
        let _first = c.video().unwrap();
        let sender = host.take_video().unwrap();
        c.detach_video();
        assert_eq!(c.poll(false).unwrap(), 2);
        assert!(!sender.active(&host));
        let _receiver = c.video().unwrap();
        let sender = host.take_video().unwrap();
        host.lock(true);
        assert!(!sender.active(&host));
        assert!(c.video().is_err());
        host.lock(false);
        assert_eq!(c.poll(true).unwrap(), 5);
        assert!(host.view().2.is_none());
        assert!(c.ticket().is_none());
        let (n, y) = host.qr();
        let mut phone = Client::scan(n, n, &y).unwrap();
        assert_eq!(phone.poll(false).unwrap(), 1);
        let id = host.view().0;
        assert!(!host.approve(id - 1, true));
        assert!(host.approve(id, true));
        assert_eq!(phone.poll(false).unwrap(), 2);
        let ticket = phone.ticket().unwrap();
        host.publish(
            id,
            vec![
                entry,
                sources::Source {
                    id: 18,
                    kind: 2,
                    ..entry
                },
            ],
        );
        assert!(host.edit(0, 4));
        assert!(host.choose(id, 17, true));
        phone.sources(18);
        phone.poll(false).unwrap();
        assert_eq!(host.sources().active, 0);
        assert_eq!(phone.sources(0)[15], 17);
        phone.sources(17);
        let start = Instant::now();
        phone.poll(false).unwrap();
        assert_eq!(host.sources().active, 17);
        assert!(start.elapsed() < Duration::from_secs(1));
        assert!(host.choose(id, 18, false));
        phone.sources(17);
        phone.poll(false).unwrap();
        assert_eq!(host.sources().active, 18);
        host.publish(id, vec![entry]);
        assert_eq!(host.sources().active, sources::LOST);
        assert!(host.edit(0, 4));
        assert!(host.choose(id, 0, false));
        phone.sources(17);
        phone.poll(false).unwrap();
        assert_eq!(host.sources().active, 0);
        let _screen = phone.video().unwrap();
        let source = host.take_video().unwrap();
        source.desktop_ready(&host, true);
        assert!(phone.input(true).is_err());
        assert!(host.edit(0, 3));
        source.desktop_ready(&host, false);
        assert!(phone.input(true).is_err());
        source.desktop_ready(&host, true);
        let mut pc = phone.input(true).unwrap();
        let mut rx = host.take_gamepad().unwrap();
        assert!(rx.next_state(&host).is_err());
        let mut down = [0; 12];
        down[1] = 1;
        down[2] = 7;
        pc.send(down).unwrap();
        assert_eq!(rx.next_desktop(&host).unwrap().modifiers, 7);
        let _pad = phone.gamepad().unwrap();
        assert!(rx.next_desktop(&host).is_err());
        let mut pc = phone.input(true).unwrap();
        let mut rx = host.take_gamepad().unwrap();
        pc.send(down).unwrap();
        assert!(host.edit(0, 3));
        assert!(rx.next_desktop(&host).is_err());
        let link = host.bridge().unwrap();
        phone.usb_port = link.port();
        assert_eq!(phone.switch(true).unwrap(), 2);
        assert_eq!(phone.poll(false).unwrap(), 2);
        assert!(host.allows(id, access::Resource::Gamepad));
        drop(link);
        assert!(!host.allows(id, access::Resource::Gamepad));
        assert_eq!(phone.switch(false).unwrap(), 1);
        assert_eq!(phone.poll(false).unwrap(), 1);
        assert!(!host.allows(id, access::Resource::Image));
        assert!(host.approve(id, false));
        assert_eq!(phone.poll(false).unwrap(), 2);
        assert_eq!(host.view().0, id);
        // Rehydrate the protected record without reusing the original registry.
        let stored = VAULT.lock().unwrap().clone();
        let restored = Registry::load(&stored, |_| true).unwrap();
        assert_eq!(restored.entries.len(), 1);
        assert!(restored.entries[0].owner == phone.owner);
        assert!(Registry::load(&stored[..stored.len() - 1], |_| true).is_err());
        use access::Resource::*;
        for r in [Image, Audio, Gamepad, Desktop, Source, Quality] {
            let before = host.allows(id, r);
            assert!(host.edit(0, r as u8));
            assert_ne!(host.allows(id, r), before);
            assert!(host.edit(0, r as u8));
        }
        assert_eq!(phone.restricted_poll(true, true).unwrap() >> 8 & 63, 2);
        assert_eq!(phone.restricted_poll(true, false).unwrap() >> 8 & 63, 0);
        host.lock(true);
        assert_eq!(phone.restricted_poll(false, false).unwrap() >> 8 & 63, 0);
        host.lock(false);
        assert_eq!(host.device(0).0, 1);
        host.stop();
        assert_eq!(phone.poll(false).unwrap(), 5);
        let mut again = Client::restore(ticket).unwrap();
        assert_eq!(again.poll(false).unwrap(), 1);
        host.stop();
        assert!(host.edit(0, 6));
        let mut automatic = Client::restore(ticket).unwrap();
        assert_eq!(automatic.poll(false).unwrap(), 2);
        assert!(host.edit(0, 7));
        assert_eq!(automatic.poll(false).unwrap(), 5);
        assert_eq!(Client::restore(ticket).unwrap().poll(false).unwrap(), 5);
        assert!(!host.edit(0, 0));
        assert!(!host.allows(id, Image));
        host.listen(false).unwrap();
        assert!(!host.status().0);
        assert!(TcpStream::connect(*host.addr.lock().unwrap()).is_err());
        host.listen(true).unwrap();
        assert_eq!(discover(), "RP1/127.0.0.1/0/RemotePlay-PC");
    }
    #[test]
    fn deadlines() {
        let now = Instant::now();
        let mut g = Gate::new(now);
        let old = g.invite;
        g.tick(now + Duration::from_secs(120));
        assert_ne!(old, g.invite);
        let mut r = [0; 65];
        r[33..].copy_from_slice(&g.invite);
        let ip = Ipv4Addr::new(192, 168, 43, 2);
        assert_eq!(g.handle(now, ip, &r), 1);
        g.lease.as_mut().unwrap().approved = true;
        r[0] = 1;
        assert_eq!(
            g.handle(
                now + Duration::from_secs(29),
                Ipv4Addr::new(192, 168, 137, 5),
                &r
            ),
            2
        );
        g.tick(now + Duration::from_secs(59));
        assert!(g.lease.is_none());
    }
}
