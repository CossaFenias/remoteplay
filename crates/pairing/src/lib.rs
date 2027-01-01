//! Offline QR invitation and short-lived admission leases.
pub mod access;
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
    public: [u8; 32],
    invite: [u8; 32],
    owner: [u8; 32],
    claimed: bool,
    viewing: bool,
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
            public: bytes[..32].try_into().ok()?,
            invite: bytes[32..].try_into().ok()?,
            owner: random(),
            claimed: false,
            viewing: false,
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
        let mut stream = TcpStream::connect_timeout(&self.addr.into(), Duration::from_secs(1))?;
        let handshake = builder()
            .remote_public_key(&self.public)?
            .build_initiator()?;
        let mut channel = handshake_io(&mut stream, handshake, true)?;
        let mut request = [0; 65];
        request[0] = if cancel {
            2
        } else if self.claimed {
            1
        } else if self.trusted {
            3
        } else {
            0
        };
        request[1..33].copy_from_slice(&self.owner);
        if request[0] == 0 {
            request[33..].copy_from_slice(&self.invite);
        } else {
            request[33] = self.mobile;
            request[34] = u8::from(self.viewing);
        }
        let mut packet = [0; 81];
        channel.write_message(&request, &mut packet)?;
        stream.write_all(&packet)?;
        let mut reply = [0; 19];
        stream.read_exact(&mut reply)?;
        let mut status = [0; 3];
        channel.read_message(&reply, &mut status)?;
        if matches!(status[0], 1 | 2) {
            self.claimed = true;
            self.invite.fill(0);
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
struct Gate {
    registry: Registry,
    locked: bool,
    mobile: u8,
    invite: [u8; 32],
    born: Instant,
    lease: Option<Lease>,
    generation: u64,
    video: Option<video::Offer>,
}
impl Gate {
    fn new(now: Instant) -> Self {
        Self {
            invite: random(),
            born: now,
            lease: None,
            generation: 0,
            video: None,
            registry: Registry::empty(),
            locked: false,
            mobile: 63,
        }
    }
    fn renew(&mut self, now: Instant) {
        self.invite = random();
        self.born = now;
        self.generation += 1;
        self.lease = None;
        self.video = None;
    }
    fn tick(&mut self, now: Instant) {
        let expired = match &self.lease {
            Some(l) if l.approved => now.duration_since(l.last).as_secs() >= 30,
            _ => now.duration_since(self.born).as_secs() >= 120,
        };
        if expired {
            self.renew(now);
        }
    }
    fn handle(&mut self, now: Instant, ip: Ipv4Addr, r: &[u8; 65]) -> u8 {
        self.tick(now);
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
            if self.mobile & 1 == 0 || r[34] != 1 || l.peer != ip {
                self.video = None;
            }
            l.last = now;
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
        self.invite = random();
        1
    }
}

/// Windows approval handle. Network workers exit on drop.
pub struct Host {
    gate: Arc<Mutex<Gate>>,
    addr: SocketAddrV4,
    key: Vec<u8>,
}
impl Host {
    /// Bind only on the selected LAN address. UDP accepts discovery broadcasts.
    pub fn start(ip: Ipv4Addr) -> Result<Self> {
        let keys = builder().generate_keypair()?;
        Self::bind(ip, keys.private, keys.public, Registry::empty())
    }
    fn bind(ip: Ipv4Addr, private: Vec<u8>, public: Vec<u8>, registry: Registry) -> Result<Self> {
        if !local(ip) {
            return Err("LAN address required".into());
        }
        let addr = SocketAddrV4::new(ip, 47984);
        let tcp = TcpListener::bind(addr)?;
        tcp.set_nonblocking(true)?;
        let udp = UdpSocket::bind((Ipv4Addr::UNSPECIFIED, 47998))?;
        udp.set_nonblocking(true)?;
        let gate = Arc::new(Mutex::new(Gate::new(Instant::now())));
        let weak = Arc::downgrade(&gate);
        gate.lock().unwrap().registry = registry;
        std::thread::spawn(move || {
            while let Some(shared) = weak.upgrade() {
                let mut probe = [0; 32];
                if let Ok((n, peer)) = udp.recv_from(&mut probe)
                    && &probe[..n] == b"RP1?"
                    && let std::net::IpAddr::V4(source) = peer.ip()
                    && local(source)
                {
                    let busy = shared.lock().unwrap().lease.is_some();
                    let reply = format!("RP1/{ip}/{}/RemotePlay-PC", u8::from(busy));
                    let _ = udp.send_to(reply.as_bytes(), peer);
                }
                if let Ok((mut stream, peer)) = tcp.accept()
                    && let std::net::IpAddr::V4(source) = peer.ip()
                    && local(source)
                {
                    let _ = serve(&mut stream, &private, &shared, source);
                }
                drop(shared);
                std::thread::sleep(Duration::from_millis(10));
            }
        });
        Ok(Self {
            gate,
            addr,
            key: public,
        })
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
        let mut text = format!("RP1/{}/", self.addr);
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

fn serve(s: &mut TcpStream, key: &[u8], gate: &Mutex<Gate>, ip: Ipv4Addr) -> Result<()> {
    let hs = builder().local_private_key(key)?.build_responder()?;
    let mut channel = handshake_io(s, hs, false)?;
    let mut packet = [0; 81];
    s.read_exact(&mut packet)?;
    let mut request = [0; 65];
    channel.read_message(&packet, &mut request)?;
    if request[0] == 4 {
        return video::offer(s, &mut channel, gate, ip, &request);
    }
    let response = {
        let mut g = gate.lock().unwrap();
        let status = g.handle(Instant::now(), ip, &request);
        if status == 2 {
            [2, g.effective(), u8::from(g.current().is_some())]
        } else {
            [status, 0, 0]
        }
    };
    let mut reply = [0; 19];
    channel.write_message(&response, &mut reply)?;
    s.write_all(&reply)?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn offline() {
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
        assert!(b.video().is_err());
        assert!(host.take_video().is_none());
        let mut receiver = c.video().unwrap();
        let mut sender = host.take_video().unwrap();
        assert!(sender.active(&host));
        let unit = vec![42; 2456];
        sender.send(12, true, &unit).unwrap();
        assert_eq!(receiver.read().unwrap().unwrap(), (12, unit.as_slice()));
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
