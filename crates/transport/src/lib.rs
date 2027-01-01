//! Authenticated records for synthetic, pre-authorised peers.
//! Use separate owners for TCP, media UDP and priority UDP.

use chacha20poly1305::{
    ChaCha20Poly1305, KeyInit,
    aead::{Aead, Payload},
};
use remoteplay_protocol::{Control, Input, MAX_CONTROL, decode, encode};
use std::collections::VecDeque;
use std::io::{Error, ErrorKind, Read, Result, Write};
use std::net::{TcpStream, UdpSocket};
use std::time::Duration;

const HEADER: usize = 20;
const OVERHEAD: usize = HEADER + 16;
const MTU: usize = 1200;
const WAIT: Duration = Duration::from_secs(2);

/// Endpoint direction is part of every authenticated nonce.
#[derive(Clone, Copy)]
#[repr(u8)]
pub enum Role {
    /// Windows.
    Host,
    /// Android.
    Client,
}

/// Logical channels use independent sequence spaces.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
#[repr(u8)]
pub enum Lane {
    /// Ordered control.
    Reliable,
    /// Latest controller snapshot.
    Priority,
    /// Video units.
    Video,
    /// Audio units.
    Audio,
}

fn invalid() -> Error {
    ErrorKind::InvalidData.into()
}

struct Records {
    cipher: ChaCha20Poly1305,
    session: u64,
    role: Role,
    sent: [u64; 4],
    received: [u64; 4],
}

impl Records {
    fn seal(&mut self, lane: Lane, bytes: &[u8]) -> Result<Vec<u8>> {
        let counter = &mut self.sent[lane as usize];
        *counter = counter.checked_add(1).ok_or_else(invalid)?;
        let mut header = [0; HEADER];
        header[..8].copy_from_slice(&self.session.to_be_bytes());
        header[8..12].copy_from_slice(&[1, self.role as u8, lane as u8, 0]);
        header[12..].copy_from_slice(&counter.to_be_bytes());
        let payload = Payload {
            msg: bytes,
            aad: &header,
        };
        let body = self
            .cipher
            .encrypt((&header[8..]).into(), payload)
            .map_err(|_| invalid())?;
        Ok([&header[..], &body].concat())
    }

    fn open(&mut self, lane: Lane, record: &[u8]) -> Result<(Vec<u8>, bool)> {
        if record.len() < OVERHEAD
            || record[..8] != self.session.to_be_bytes()
            || record[8..12] != [1, self.role as u8 ^ 1, lane as u8, 0]
        {
            return Err(invalid());
        }
        let seq = u64::from_be_bytes(record[12..HEADER].try_into().unwrap());
        let last = &mut self.received[lane as usize];
        if seq <= *last || (lane == Lane::Reliable && seq != *last + 1) {
            return Err(invalid());
        }
        let payload = Payload {
            msg: &record[HEADER..],
            aad: &record[..HEADER],
        };
        let bytes = self
            .cipher
            .decrypt((&record[8..HEADER]).into(), payload)
            .map_err(|_| invalid())?;
        let gap = seq != *last + 1;
        *last = seq;
        Ok((bytes, gap))
    }
}

/// Independent worker handles. Drop all three on cancellation or a TCP error.
pub struct Channels {
    /// Reliable ordered control.
    pub control: Reliable,
    /// Connected media datagrams.
    pub media: Media,
    /// Connected input datagrams, independent of video backpressure.
    pub input: Priority,
}

/// Attach already connected sockets. Supply a unique fresh key per session,
/// never reused after reconnect, counter reset or role change.
pub fn attach(
    tcp: TcpStream,
    media: UdpSocket,
    input: UdpSocket,
    session: u64,
    key: &[u8; 32],
    role: Role,
) -> Result<Channels> {
    tcp.set_nodelay(true)?;
    tcp.set_read_timeout(Some(WAIT))?;
    tcp.set_write_timeout(Some(WAIT))?;
    for socket in [&media, &input] {
        socket.peer_addr()?;
        socket.set_read_timeout(Some(WAIT))?;
        socket.set_write_timeout(Some(WAIT))?;
    }
    let records = || Records {
        cipher: ChaCha20Poly1305::new(key.into()),
        session,
        role,
        sent: [0; 4],
        received: [0; 4],
    };
    Ok(Channels {
        control: Reliable(tcp, records()),
        media: Media(Wire::Datagram(media), records()),
        input: Priority(input, records()),
    })
}

/// TCP records with bounded length prefix.
pub struct Reliable(TcpStream, Records);

impl Reliable {
    /// Send a complete control record.
    pub fn send(&mut self, message: &Control) -> Result<()> {
        let mut buf = [0; MAX_CONTROL];
        let body = self.1.seal(Lane::Reliable, encode(message, &mut buf))?;
        self.0.write_all(&(body.len() as u16).to_be_bytes())?;
        self.0.write_all(&body)
    }

    /// Any error is terminal for this connection.
    pub fn receive(&mut self) -> Result<Control> {
        let mut prefix = [0; 2];
        self.0.read_exact(&mut prefix)?;
        let n = u16::from_be_bytes(prefix) as usize;
        if !(OVERHEAD..=MAX_CONTROL + OVERHEAD).contains(&n) {
            return Err(invalid());
        }
        let mut body = vec![0; n];
        self.0.read_exact(&mut body)?;
        let (bytes, _) = self.1.open(Lane::Reliable, &body)?;
        decode(&bytes).map_err(|_| invalid())
    }
}

/// Dedicated input socket.
pub struct Priority(UdpSocket, Records);

impl Priority {
    /// Send immediately, independently of the media queue.
    pub fn send(&mut self, state: Input) -> Result<()> {
        let data = self.1.seal(Lane::Priority, state.encode(&mut [0; 17]))?;
        self.0.send(&data)?;
        Ok(())
    }

    /// Ignore stale snapshots by returning an error to the caller.
    pub fn receive(&mut self) -> Result<Input> {
        let mut buf = [0; OVERHEAD + 18];
        let n = self.0.recv(&mut buf)?;
        if n == buf.len() {
            return Err(invalid());
        }
        let (bytes, _) = self.1.open(Lane::Priority, &buf[..n])?;
        Input::decode(&bytes).map_err(|_| invalid())
    }
}

enum Wire {
    Datagram(UdpSocket),
    Tunnel(TcpStream),
}

/// Independent media socket, including one TCP stream per ADB media lane.
pub struct Media(Wire, Records);

/// Result of a media read.
#[derive(Debug, PartialEq, Eq)]
pub enum Received {
    /// Complete current-generation data.
    Unit(Lane, Vec<u8>),
    /// Discard dependent video and enqueue this reliable request.
    Recover(Control),
    /// Retired configuration or dependent frame.
    Discard,
}

/// Receiver state scoped to one video generation.
pub struct Decoder {
    generation: u32,
    waiting: bool,
    requested: Option<std::time::Instant>,
}

impl Decoder {
    /// Require an initial keyframe.
    pub fn new(generation: u32) -> Self {
        Self {
            generation,
            waiting: true,
            requested: None,
        }
    }
}

impl Media {
    /// Attach a video socket with a fresh, single-use key from admission.
    pub fn video(socket: UdpSocket, key: &[u8; 32], role: Role) -> Result<Self> {
        socket.peer_addr()?;
        socket.set_read_timeout(Some(Duration::from_millis(40)))?;
        socket.set_write_timeout(Some(Duration::from_millis(20)))?;
        Ok(Self(
            Wire::Datagram(socket),
            Records {
                cipher: ChaCha20Poly1305::new(key.into()),
                session: 1,
                role,
                sent: [0; 4],
                received: [0; 4],
            },
        ))
    }

    /// Frame the same sealed media records inside the authorised ADB tunnel.
    pub fn tunnel(stream: TcpStream, key: &[u8; 32], role: Role) -> Result<Self> {
        stream.set_nodelay(true)?;
        stream.set_read_timeout(Some(Duration::from_millis(40)))?;
        stream.set_write_timeout(Some(Duration::from_millis(80)))?;
        Ok(Self(
            Wire::Tunnel(stream),
            Records {
                cipher: ChaCha20Poly1305::new(key.into()),
                session: 1,
                role,
                sent: [0; 4],
                received: [0; 4],
            },
        ))
    }

    /// A partial TCP write invalidates this attachment.

    pub fn send(&mut self, lane: Lane, generation: u32, key: bool, data: &[u8]) -> Result<()> {
        if !matches!(lane, Lane::Video | Lane::Audio)
            || data.is_empty()
            || data.len() > MTU - OVERHEAD - 5
        {
            return Err(invalid());
        }
        let mut bytes = generation.to_be_bytes().to_vec();
        bytes.push(key as u8);
        bytes.extend_from_slice(data);
        let body = self.1.seal(lane, &bytes)?;
        match &mut self.0 {
            Wire::Datagram(socket) => {
                socket.send(&body)?;
            }
            Wire::Tunnel(stream) => {
                let mut frame = [0; MTU + 2];
                frame[..2].copy_from_slice(&(body.len() as u16).to_be_bytes());
                frame[2..2 + body.len()].copy_from_slice(&body);
                if let Err(error) = stream.write_all(&frame[..2 + body.len()]) {
                    let _ = stream.shutdown(std::net::Shutdown::Both);
                    return Err(error);
                }
            }
        }
        Ok(())
    }

    /// Detect video loss without interrupting audio.
    pub fn receive(&mut self, decoder: &mut Decoder) -> Result<Received> {
        let mut buf = [0; MTU + 1];
        let n = match &mut self.0 {
            Wire::Datagram(socket) => socket.recv(&mut buf)?,
            Wire::Tunnel(stream) => {
                let mut header = [0; 2];
                stream.read_exact(&mut header[..1])?;
                // Once a frame starts a timeout requires a new attachment.
                stream.read_exact(&mut header[1..]).map_err(|_| invalid())?;
                let size = u16::from_be_bytes(header) as usize;
                if size > MTU {
                    return Err(invalid());
                }
                stream.read_exact(&mut buf[..size]).map_err(|_| invalid())?;
                size
            }
        };
        if !(OVERHEAD + 6..=MTU).contains(&n) {
            return Err(invalid());
        }
        let lane = match buf[10] {
            2 => Lane::Video,
            3 => Lane::Audio,
            _ => return Err(invalid()),
        };
        let (data, gap) = self.1.open(lane, &buf[..n])?;
        if lane == Lane::Video {
            if data[..4] != decoder.generation.to_be_bytes() {
                return Ok(Received::Discard);
            }
            if data[4] == 1 {
                decoder.waiting = false;
                decoder.requested = None;
            } else if gap || decoder.waiting {
                decoder.waiting = true;
                if let Some(last) = decoder.requested
                    && last.elapsed() < Duration::from_millis(250)
                {
                    return Ok(Received::Discard);
                }
                decoder.requested = Some(std::time::Instant::now());
                return Ok(Received::Recover(Control::Keyframe(decoder.generation)));
            }
        }
        Ok(Received::Unit(lane, data[5..].to_vec()))
    }
}

/// Bounded staging for a multiplexed writer, with latest-state input.
#[derive(Default)]
pub struct Queue {
    input: Option<Input>,
    media: VecDeque<Vec<u8>>,
}

/// Next item to dispatch at a record boundary.
#[derive(Debug, PartialEq, Eq)]
pub enum Work {
    /// Complete controller state.
    Input(Input),
    /// Synthetic video payload.
    Video(Vec<u8>),
}

impl Queue {
    /// Coalesce pending state.
    pub fn input(&mut self, value: Input) {
        self.input = Some(value);
    }

    /// Reject excess video without allocating backlog.
    pub fn video(&mut self, data: &[u8]) -> bool {
        if self.media.len() >= 8 || data.is_empty() || data.len() > MTU - OVERHEAD - 5 {
            return false;
        }
        self.media.push_back(data.to_vec());
        true
    }

    /// Input always gets the next slot.
    pub fn pop(&mut self) -> Option<Work> {
        self.input
            .take()
            .map(Work::Input)
            .or_else(|| self.media.pop_front().map(Work::Video))
    }
}
