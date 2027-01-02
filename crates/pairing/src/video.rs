//! Single-surface adaptive video attachment. A new attachment always starts at IDR.
use super::*;
use remoteplay_transport::{Decoder, Lane, Media, Received, Role};

const CHUNK: usize = 1147;
const LIMIT: usize = 512 * 1024;

pub(super) struct Offer {
    id: [u8; 32],
    pub(super) capture: u16,
    pub(super) worker_ms: u16,
    pub(super) quality: u32,
    sender: Option<Sender>,
}

/// The encoder worker exclusively owns this socket and its sequence.
pub struct Sender {
    format: u16,
    lane: Lane,
    epoch: Instant,
    id: [u8; 32],
    media: Media,
}
impl Host {
    /// Transfer the pending independent Opus attachment once.
    pub fn take_audio(&self) -> Option<Sender> {
        self.gate.lock().unwrap().audio.as_mut()?.sender.take()
    }

    /// Transfer the newest approved attachment once.
    pub fn take_video(&self) -> Option<Sender> {
        self.gate.lock().unwrap().video.as_mut()?.sender.take()
    }
}
impl Sender {
    /// Publish capture through encoder return, including local queue work.
    pub fn worker_time(&self, host: &Host, ms: u16) {
        if let Some(slot) = host
            .gate
            .lock()
            .unwrap()
            .video
            .as_mut()
            .filter(|v| v.id == self.id)
        {
            slot.worker_ms = ms.saturating_add(1);
        }
    }

    /// Publish only to the current attachment. Reserve zero for missing data.
    pub fn capture_rate(&self, host: &Host, fps: u16) {
        let mut g = host.gate.lock().unwrap();
        if let Some(slot) = g.video.as_mut().filter(|v| v.id == self.id) {
            slot.capture = fps.saturating_add(1);
        }
    }

    /// Read capabilities and recheck quality control rights on every change.
    pub fn quality(&self, host: &Host) -> (u32, bool) {
        let g = host.gate.lock().unwrap();
        let word = g
            .video
            .as_ref()
            .filter(|v| v.id == self.id)
            .map_or(0, |v| v.quality);
        (word, g.effective() & 32 != 0)
    }
    /// Use only after extension negotiation.
    pub fn set_format(&mut self, tag: u16) {
        self.format = tag & 4095;
    }

    /// Desktop control is available only while this stream shows the primary monitor.
    pub fn desktop_ready(&self, host: &Host, ready: bool) {
        let mut g = host.gate.lock().unwrap();
        if g.video.as_ref().is_some_and(|v| v.id == self.id) {
            g.desktop_ready = ready;
            if !ready && g.pad.required == 9 {
                g.pad = pad::Slot::default();
            }
        }
    }

    /// Both attachments use the same monotonic generation origin.
    pub fn timestamp(&self) -> u64 {
        self.epoch.elapsed().as_micros() as u64
    }

    /// One stereo Opus frame per independent datagram.
    pub fn opus(&mut self, pts: u64, data: &[u8]) -> Result<()> {
        if self.lane != Lane::Audio || data.is_empty() || data.len() > 400 {
            return Err("audio size".into());
        }
        let mut packet = pts.to_be_bytes().to_vec();
        packet.extend_from_slice(data);
        self.media.send(Lane::Audio, 1, false, &packet)?;
        Ok(())
    }

    /// Recheck before capture and before submission, independently of GUI updates.
    pub fn active(&self, host: &Host) -> bool {
        let mut g = host.gate.lock().unwrap();
        let audio = self.lane == Lane::Audio;
        if g.effective() & (if audio { 2 } else { 1 }) == 0
            || g.lease
                .as_ref()
                .is_none_or(|l| l.last.elapsed() >= Duration::from_secs(3))
        {
            if audio {
                g.audio = None;
            } else {
                g.video = None;
            }
        }
        let offer = if audio { &g.audio } else { &g.video };
        offer.as_ref().is_some_and(|v| v.id == self.id)
    }
    /// Send one Annex B access unit without a backlog. Only fragment zero can resync.
    pub fn send(&mut self, pts: u64, key: bool, data: &[u8]) -> Result<()> {
        if self.lane != Lane::Video || data.is_empty() || data.len() > LIMIT {
            return Err("unit size".into());
        }
        let mut packet = Vec::with_capacity(1159);
        for (i, bytes) in data.chunks(CHUNK).enumerate() {
            packet.clear();
            packet.extend_from_slice(&pts.to_be_bytes());
            packet.extend_from_slice(
                &((data.len() as u32) | (u32::from(self.format) << 20)).to_be_bytes(),
            );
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
    usb: bool,
) -> Result<()> {
    let port = u16::from_be_bytes([r[33], r[34]]);
    if (if usb { port != 0 } else { port < 1024 }) || !matches!(r[35], 1 | 2) {
        return Err("profile".into());
    }
    let mut reply = [0; 34];
    let key = random();
    reply[2..].copy_from_slice(&key);
    let id = random();
    let media = if usb {
        Media::tunnel(s.try_clone()?, &key, Role::Host)?
    } else {
        let socket = UdpSocket::bind((s.local_addr()?.ip(), 0))?;
        socket.connect((ip, port))?;
        reply[..2].copy_from_slice(&socket.local_addr()?.port().to_be_bytes());
        Media::video(socket, &key, Role::Host)?
    };
    let mut packet = [0; 50];
    channel.write_message(&reply, &mut packet)?;
    {
        let mut g = gate.lock().unwrap();
        g.tick(Instant::now());
        if (usb && g.bridge != Some(s.local_addr()?.port()))
            || g.cable.active != usb
            || g.effective() & r[35] == 0
            || g.lease
                .as_ref()
                .is_none_or(|l| l.owner != r[1..33] || l.peer != ip)
        {
            return Err("access".into());
        }
        let epoch = g.born;
        let (lane, slot) = if r[35] == 2 {
            (Lane::Audio, &mut g.audio)
        } else {
            if g.sources.active == sources::LOST || g.sources.epoch.to_be_bytes() != r[45..49] {
                return Err("retired source".into());
            }
            g.desktop_ready = false;
            g.pad = pad::Slot::default();
            (Lane::Video, &mut g.video)
        };
        s.write_all(&packet)?;
        *slot = Some(Offer {
            capture: 0,
            worker_ms: 0,
            quality: u32::from_be_bytes(r[36..40].try_into()?),
            id,
            sender: Some(Sender {
                format: 0,
                id,
                media,
                lane,
                epoch,
            }),
        });
    }
    Ok(())
}

impl Client {
    /// Stop the producer on the next authenticated heartbeat.
    pub fn detach_video(&mut self) {
        self.viewing = false;
    }

    /// Advertise decoder masks and preferences on attachment and heartbeat.
    pub fn set_quality(&mut self, word: u32) {
        self.quality = word;
    }

    /// Attach the surface after capability probing.
    pub fn video(&mut self) -> Result<Receiver> {
        self.attach(1)
    }

    /// Start Opus delivery using a distinct socket and fresh key.
    pub fn audio(&mut self) -> Result<Receiver> {
        self.attach(2)
    }

    /// Withdraw the audio subscription on the next heartbeat.
    pub fn detach_audio(&mut self) {
        self.listening = false;
    }

    fn attach(&mut self, profile: u8) -> Result<Receiver> {
        let mut stream = self.connect(self.usb)?;
        let hs = builder()
            .remote_public_key(&self.public)?
            .build_initiator()?;
        let mut channel = handshake_io(&mut stream, hs, true)?;
        let socket = if self.usb {
            None
        } else {
            Some(UdpSocket::bind((stream.local_addr()?.ip(), 0))?)
        };
        let mut request = [0; 65];
        request[0] = 4;
        request[1..33].copy_from_slice(&self.owner);
        if let Some(socket) = &socket {
            request[33..35].copy_from_slice(&socket.local_addr()?.port().to_be_bytes());
        }
        request[35] = profile;
        if profile == 1 {
            request[36..40].copy_from_slice(&self.quality.to_be_bytes());
            request[45..49].copy_from_slice(&self.catalog[..4]);
        }
        let mut packet = [0; 81];
        channel.write_message(&request, &mut packet)?;
        stream.write_all(&packet)?;
        let mut response = [0; 50];
        stream.read_exact(&mut response)?;
        let mut reply = [0; 34];
        channel.read_message(&response, &mut reply)?;
        let key = reply[2..].try_into()?;
        let media = if let Some(socket) = socket {
            socket.connect((*self.addr.ip(), u16::from_be_bytes([reply[0], reply[1]])))?;
            Media::video(socket, key, Role::Client)?
        } else {
            Media::tunnel(stream, key, Role::Client)?
        };
        if profile == 1 {
            self.viewing = true;
        } else {
            self.listening = true;
        }
        Ok(Receiver {
            profile,
            media,
            decoder: Decoder::new(1),
            data: Vec::new(),
            pts: 0,
            format: 0,
            size: 0,
            started: Instant::now(),
        })
    }
}

/// At most one partial frame per surface. Never expose partial data to JNI.
pub struct Receiver {
    profile: u8,
    media: Media,
    decoder: Decoder,
    data: Vec<u8>,
    pts: u64,
    format: u16,
    size: usize,
    started: Instant,
}
impl Receiver {
    /// Metadata associated with the most recent complete video unit.
    pub fn format(&self) -> u16 {
        self.format
    }

    /// A lost reference requires a fresh authenticated attachment and IDR.
    pub fn read(&mut self) -> Result<Option<(u64, &[u8])>> {
        let now = Instant::now();
        while now.elapsed() < Duration::from_millis(40) {
            let packet = match self.media.receive(&mut self.decoder) {
                Ok(Received::Unit(Lane::Audio, p))
                    if self.profile == 2 && (9..=408).contains(&p.len()) =>
                {
                    self.data = p;
                    let pts = u64::from_be_bytes(self.data[..8].try_into()?);
                    return Ok(Some((pts, &self.data[8..])));
                }
                Ok(Received::Unit(Lane::Video, p)) if self.profile == 1 && p.len() > 12 => p,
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
            let header = u32::from_be_bytes(packet[8..12].try_into()?);
            let size = (header & 0xfffff) as usize;
            let format = (header >> 20) as u16;
            if self.data.len() == self.size || self.pts != pts {
                self.data.clear();
                self.pts = pts;
                self.size = size;
                self.format = format;
                self.started = Instant::now();
            }
            if size > LIMIT
                || self.format != format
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
