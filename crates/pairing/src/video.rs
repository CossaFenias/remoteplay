//! Single-surface 720p60 AVC attachment. A new attachment always starts at IDR.
use super::*;
use remoteplay_transport::{Decoder, Lane, Media, Received, Role};

const CHUNK: usize = 1147;
const LIMIT: usize = 512 * 1024;

pub(super) struct Offer {
    id: [u8; 32],
    sender: Option<Sender>,
}

/// The encoder worker exclusively owns this socket and its sequence.
pub struct Sender {
    id: [u8; 32],
    media: Media,
}
impl Host {
    /// Transfer the newest approved attachment once.
    pub fn take_video(&self) -> Option<Sender> {
        self.gate.lock().unwrap().video.as_mut()?.sender.take()
    }
}
impl Sender {
    /// Recheck before capture and before submission, independently of GUI updates.
    pub fn active(&self, host: &Host) -> bool {
        let mut g = host.gate.lock().unwrap();
        if g.effective() & 1 == 0
            || g.lease
                .as_ref()
                .is_none_or(|l| l.last.elapsed() >= Duration::from_secs(3))
        {
            g.video = None;
        }
        g.video.as_ref().is_some_and(|v| v.id == self.id)
    }
    /// Send one Annex B access unit without a backlog. Only fragment zero can resync.
    pub fn send(&mut self, pts: u64, key: bool, data: &[u8]) -> Result<()> {
        if data.is_empty() || data.len() > LIMIT {
            return Err("unit size".into());
        }
        let mut packet = Vec::with_capacity(1159);
        for (i, bytes) in data.chunks(CHUNK).enumerate() {
            packet.clear();
            packet.extend_from_slice(&pts.to_be_bytes());
            packet.extend_from_slice(&(data.len() as u32).to_be_bytes());
            packet.extend_from_slice(bytes);
            self.media.send(Lane::Video, 1, key && i == 0, &packet)?;
        }
        Ok(())
    }
}

pub(super) fn offer(
    s: &mut TcpStream,
    channel: &mut snow::TransportState,
    gate: &Mutex<Gate>,
    ip: Ipv4Addr,
    r: &[u8; 65],
) -> Result<()> {
    let port = u16::from_be_bytes([r[33], r[34]]);
    if port < 1024 || r[35] != 1 {
        return Err("profile".into());
    }
    let socket = UdpSocket::bind((s.local_addr()?.ip(), 0))?;
    socket.connect((ip, port))?;
    let mut reply = [0; 34];
    reply[..2].copy_from_slice(&socket.local_addr()?.port().to_be_bytes());
    let key = random();
    reply[2..].copy_from_slice(&key);
    let id = random();
    let media = Media::video(socket, &key, Role::Host)?;
    let mut packet = [0; 50];
    channel.write_message(&reply, &mut packet)?;
    {
        let mut g = gate.lock().unwrap();
        g.tick(Instant::now());
        if g.effective() & 1 == 0
            || g.lease
                .as_ref()
                .is_none_or(|l| l.owner != r[1..33] || l.peer != ip)
        {
            return Err("access".into());
        }
        g.video = Some(Offer {
            id,
            sender: Some(Sender { id, media }),
        });
    }
    s.write_all(&packet)?;
    Ok(())
}

impl Client {
    /// Stop the producer on the next authenticated heartbeat.
    pub fn detach_video(&mut self) {
        self.viewing = false;
    }

    /// Call only after confirming an AVC 720p60 Surface decoder.
    pub fn video(&mut self) -> Result<Receiver> {
        let mut stream = TcpStream::connect_timeout(&self.addr.into(), Duration::from_secs(1))?;
        let hs = builder()
            .remote_public_key(&self.public)?
            .build_initiator()?;
        let mut channel = handshake_io(&mut stream, hs, true)?;
        let socket = UdpSocket::bind((stream.local_addr()?.ip(), 0))?;
        let mut request = [0; 65];
        request[0] = 4;
        request[1..33].copy_from_slice(&self.owner);
        request[33..35].copy_from_slice(&socket.local_addr()?.port().to_be_bytes());
        request[35] = 1;
        let mut packet = [0; 81];
        channel.write_message(&request, &mut packet)?;
        stream.write_all(&packet)?;
        let mut response = [0; 50];
        stream.read_exact(&mut response)?;
        let mut reply = [0; 34];
        channel.read_message(&response, &mut reply)?;
        socket.connect((*self.addr.ip(), u16::from_be_bytes([reply[0], reply[1]])))?;
        self.viewing = true;
        Ok(Receiver {
            media: Media::video(socket, reply[2..].try_into()?, Role::Client)?,
            decoder: Decoder::new(1),
            data: Vec::new(),
            pts: 0,
            size: 0,
            started: Instant::now(),
        })
    }
}

/// At most one partial frame per surface. Never expose partial data to JNI.
pub struct Receiver {
    media: Media,
    decoder: Decoder,
    data: Vec<u8>,
    pts: u64,
    size: usize,
    started: Instant,
}
impl Receiver {
    /// A lost reference requires a fresh authenticated attachment and IDR.
    pub fn read(&mut self) -> Result<Option<(u64, &[u8])>> {
        let now = Instant::now();
        while now.elapsed() < Duration::from_millis(40) {
            let packet = match self.media.receive(&mut self.decoder) {
                Ok(Received::Unit(Lane::Video, p)) if p.len() > 12 => p,
                Ok(Received::Discard) => continue,
                Err(e)
                    if matches!(
                        e.kind(),
                        std::io::ErrorKind::WouldBlock | std::io::ErrorKind::TimedOut
                    ) =>
                {
                    return Ok(None);
                }
                _ => return Err("resync".into()),
            };
            let pts = u64::from_be_bytes(packet[..8].try_into()?);
            let size = u32::from_be_bytes(packet[8..12].try_into()?) as usize;
            if self.data.len() == self.size || self.pts != pts {
                self.data.clear();
                self.pts = pts;
                self.size = size;
                self.started = Instant::now();
            }
            if size > LIMIT
                || self.size != size
                || self.data.len() + packet.len() - 12 > size
                || self.started.elapsed() > Duration::from_millis(90)
            {
                return Err("invalid or late frame".into());
            }
            self.data.extend_from_slice(&packet[12..]);
            if self.data.len() == size {
                return Ok(Some((pts, &self.data)));
            }
        }
        Ok(None)
    }
}
