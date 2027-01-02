//! Independent ordered input attachment over LAN or authorised ADB.
use super::*;
pub use remoteplay_input::desktop::{Desktop, monitor_point};
pub use remoteplay_input::{Device, State};
use std::io::ErrorKind;

const LIMIT: Duration = Duration::from_millis(200);

/// Owned by the Android input worker only.
pub struct Writer {
    socket: TcpStream,
    channel: snow::TransportState,
    serial: u64,
    desktop: bool,
}
impl Client {
    /// Bind to the active lease without waiting for a media frame.
    pub fn gamepad(&self) -> Result<Writer> {
        self.input(false)
    }
    /// Select a distinct operation so older peers cannot interpret mouse data as a pad.
    pub fn input(&self, desktop: bool) -> Result<Writer> {
        let mut socket = self.connect(self.usb)?;
        let hs = builder()
            .remote_public_key(&self.public)?
            .build_initiator()?;
        let mut channel = handshake_io(&mut socket, hs, true)?;
        let mut request = [0; 65];
        request[0] = if desktop { 8 } else { 7 };
        request[1..33].copy_from_slice(&self.owner);
        let mut packet = [0; 81];
        channel.write_message(&request, &mut packet)?;
        socket.write_all(&packet)?;
        let mut ack = [0; 17];
        socket.read_exact(&mut ack)?;
        let mut status = [0];
        channel.read_message(&ack, &mut status)?;
        if status != [request[0]] {
            return Err("input denied".into());
        }
        socket.set_write_timeout(Some(LIMIT))?;
        Ok(Writer {
            socket,
            channel,
            serial: 0,
            desktop,
        })
    }
}
impl Writer {
    /// Send each transition separately, including rapid press/release pairs.
    pub fn send(&mut self, state: [u8; 12]) -> Result<()> {
        if self.desktop {
            Desktop::decode(state).ok_or("invalid desktop report")?;
        } else {
            State::decode(state).ok_or("invalid report")?;
        }
        self.serial += 1;
        let mut plain = [0; 20];
        plain[..8].copy_from_slice(&self.serial.to_le_bytes());
        plain[8..].copy_from_slice(&state);
        let mut packet = [0; 36];
        self.channel.write_message(&plain, &mut packet)?;
        self.socket.write_all(&packet)?;
        Ok(())
    }
}

#[derive(Default)]
pub(super) struct Slot {
    id: Option<[u8; 32]>,
    pending: Option<Reader>,
    pub(super) required: u8,
}

pub(super) fn offer(
    socket: &TcpStream,
    mut channel: snow::TransportState,
    gate: &Mutex<Gate>,
    ip: Ipv4Addr,
    request: &[u8; 65],
    usb: bool,
) -> Result<()> {
    let mut socket = socket.try_clone()?;
    socket.set_read_timeout(Some(Duration::from_millis(15)))?;
    socket.set_write_timeout(Some(LIMIT))?;
    let mut g = gate.lock().unwrap();
    g.tick(Instant::now());
    let required = if request[0] == 8 { 9 } else { 5 };
    if (usb && g.bridge != Some(socket.local_addr()?.port()))
        || g.cable.active != usb
        || g.input_mask() & required != required
        || g.video.is_none()
        || g.lease.as_ref().is_none_or(|l| {
            l.owner != request[1..33] || l.peer != ip || l.last.elapsed() >= Duration::from_secs(3)
        })
    {
        return Err("input denied".into());
    }
    let id = random();
    let mut ack = [0; 17];
    channel.write_message(&[request[0]], &mut ack)?;
    socket.write_all(&ack)?;
    g.pad = Slot {
        id: Some(id),
        required,
        pending: Some(Reader {
            socket,
            channel,
            id,
            desktop: required == 9,
            sequence: Default::default(),
            last: Instant::now(),
        }),
    };
    Ok(())
}

/// One exclusive input subscription per host.
pub struct Reader {
    desktop: bool,
    socket: TcpStream,
    channel: snow::TransportState,
    id: [u8; 32],
    sequence: remoteplay_input::Sequence,
    last: Instant,
}
impl Gate {
    pub(super) fn input_mask(&self) -> u8 {
        let available = self.desktop_ready && self.video.is_some();
        self.effective() & if available { 63 } else { 55 }
    }
}

impl Host {
    /// Transfer the pending input socket to the device worker.
    pub fn take_gamepad(&self) -> Option<Reader> {
        self.gate.lock().unwrap().pad.pending.take()
    }
}
impl Reader {
    /// True only on an approved Desktop stream.
    pub fn desktop(&self) -> bool {
        self.desktop
    }
    /// Read a one-shot Desktop action with its full held state.
    pub fn next_desktop(&mut self, host: &Host) -> Result<Desktop> {
        if !self.desktop {
            return Err("wrong mode".into());
        }
        self.read(host, Desktop::decode)
    }
    fn active(&self, host: &Host) -> bool {
        let g = host.gate.lock().unwrap();
        g.pad.id == Some(self.id)
            && g.input_mask() & g.pad.required == g.pad.required
            && g.video.is_some()
            && g.lease
                .as_ref()
                .is_some_and(|l| l.last.elapsed() < Duration::from_secs(3))
            && self.last.elapsed() < LIMIT
    }
    /// Process one complete report. Partial frames share the silence deadline.
    pub fn next_state(&mut self, host: &Host) -> Result<State> {
        if self.desktop {
            return Err("wrong mode".into());
        }
        self.read(host, State::decode)
    }
    fn read<T>(&mut self, host: &Host, decode: fn([u8; 12]) -> Option<T>) -> Result<T> {
        let mut packet = [0; 36];
        let mut offset = 0;
        while offset < packet.len() && self.active(host) {
            match self.socket.read(&mut packet[offset..]) {
                Ok(0) => break,
                Ok(n) => offset += n,
                Err(e) if matches!(e.kind(), ErrorKind::TimedOut | ErrorKind::WouldBlock) => {}
                Err(e) => return Err(e.into()),
            }
        }
        if offset != packet.len() || !self.active(host) {
            return Err("input retired".into());
        }
        let mut plain = [0; 20];
        self.channel.read_message(&packet, &mut plain)?;
        let state = self.sequence.parse(plain, decode).ok_or("stale input")?;
        self.last = Instant::now();
        Ok(state)
    }
}
