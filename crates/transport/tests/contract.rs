//! AT-M2.1 binary fixtures and real loopback sockets with synthetic payloads.

use remoteplay_core::session::{Error, Session, State};
use remoteplay_protocol::*;
use remoteplay_transport::*;
use std::net::{TcpListener, TcpStream, UdpSocket};

const OFFER: Offer = Offer {
    app: [0, 1, 0],
    min: 1,
    max: 1,
    supported: KNOWN,
    required: AUDIO | GAMEPAD,
    profiles: [63, 2],
};
const PAD: Input = Input {
    buttons: u16::MAX,
    axes: [i16::MIN, i16::MAX, 0, -1],
    triggers: [0, 255],
};

#[test]
fn exact_binary_contract() {
    let s = Selection {
        codec: 0,
        profile: 2,
        features: KNOWN,
    };
    let mut buf = [0; MAX_CONTROL];
    assert_eq!(encode(&Control::Keyframe(300), &mut buf), [1, 8, 172, 2]);
    for message in [
        Control::Hello(OFFER),
        Control::Select(s),
        Control::Start(s, 1),
        Control::Switch(55, 2, false),
        Control::Applied(2, 3),
        Control::Failed(4),
        Control::Change(s),
        Control::Stats(u64::MAX, u32::MAX),
        Control::Keyframe(3),
        Control::End,
        Control::Busy,
    ] {
        let bytes = encode(&message, &mut buf);
        assert_eq!(decode(bytes), Ok(message));
        for end in 0..bytes.len() {
            assert!(decode(&bytes[..end]).is_err());
        }
        let mut extra = bytes.to_vec();
        extra.push(0);
        assert!(decode(&extra).is_err());
    }
    assert!(decode(&[2, 0]).is_err());
    assert!(decode(&[1, 99]).is_err());
    assert!(decode(&[1; MAX_CONTROL + 1]).is_err());
}

#[test]
fn versions_features_and_session_ownership() {
    let mut session = Session::default();
    let mut peer = Offer {
        app: [3, 1, 4],
        min: 2,
        max: 3,
        ..OFFER
    };
    session.reserve(1).unwrap();
    assert_eq!(session.reserve(2), Err(Error::Busy));
    assert_eq!(session.approve(2, OFFER, peer), Err(Error::State));
    assert_eq!(
        session.approve(1, OFFER, peer),
        Err(Error::Version(OFFER.app, peer.app, 1))
    );
    peer.min = 1;
    peer.supported = AUDIO;
    assert_eq!(session.approve(1, OFFER, peer), Err(Error::Unsupported));
    peer.supported |= GAMEPAD;
    session.approve(1, OFFER, peer).unwrap();
    assert!(session.select(2, 2, true).is_err());
    assert!(session.select(1, 3, true).is_err());
    let wanted = session.select(1, 2, true).unwrap();
    let active = session.select(1, 32, true).unwrap();
    assert_eq!((wanted.codec, active.codec), (1, 0));
    assert_eq!(wanted.features, AUDIO | GAMEPAD);
    assert!(session.apply(1, active, active).is_err());
    session.apply(1, wanted, active).unwrap();
    session.close(2);
    assert_eq!(session.state(), &State::Streaming(wanted, active));
    session.interrupt(1);
    assert_eq!(session.reserve(2), Err(Error::Busy));
    assert!(session.apply(1, wanted, active).is_err());
    session.close(1);
    session.close(1);
    assert_eq!(session.state(), &State::Waiting);
}

fn tcp() -> (TcpStream, TcpStream) {
    let listener = TcpListener::bind("127.0.0.1:0").unwrap();
    let client = TcpStream::connect(listener.local_addr().unwrap()).unwrap();
    (listener.accept().unwrap().0, client)
}

fn udp() -> (UdpSocket, UdpSocket) {
    let a = UdpSocket::bind("127.0.0.1:0").unwrap();
    let b = UdpSocket::bind("127.0.0.1:0").unwrap();
    a.connect(b.local_addr().unwrap()).unwrap();
    b.connect(a.local_addr().unwrap()).unwrap();
    (a, b)
}

fn pair(id: u64, key: u8) -> (Channels, Channels, UdpSocket, UdpSocket) {
    let (a, b) = tcp();
    let (v, w) = udp();
    let (i, j) = udp();
    let tx = v.try_clone().unwrap();
    let rx = w.try_clone().unwrap();
    let host = attach(a, v, i, 42, &[7; 32], Role::Host).unwrap();
    let client = attach(b, w, j, id, &[key; 32], Role::Client).unwrap();
    (host, client, tx, rx)
}

#[test]
fn all_channels_require_matching_key_and_session() {
    for (id, key) in [(42, 8), (41, 7)] {
        let (mut a, mut b, _, _) = pair(id, key);
        a.control.send(&Control::Hello(OFFER)).unwrap();
        assert!(b.control.receive().is_err());
        b.input.send(PAD).unwrap();
        assert!(a.input.receive().is_err());
        a.media.send(Lane::Audio, 1, false, &[4]).unwrap();
        assert!(b.media.receive(&mut Decoder::new(1)).is_err());
    }
}

#[test]
fn tampering_replay_loss_and_generation() {
    let (mut a, mut b, tx, rx) = pair(42, 7);
    let mut d = Decoder::new(1);
    a.media.send(Lane::Video, 1, true, &[1]).unwrap();
    let mut buf = [0; 1200];
    let n = rx.recv(&mut buf).unwrap();
    buf[n - 1] ^= 1;
    tx.send(&buf[..n]).unwrap();
    assert!(b.media.receive(&mut d).is_err());
    buf[n - 1] ^= 1;
    tx.send(&buf[..n]).unwrap();
    assert_eq!(
        b.media.receive(&mut d).unwrap(),
        Received::Unit(Lane::Video, vec![1])
    );
    tx.send(&buf[..n]).unwrap();
    assert!(b.media.receive(&mut d).is_err());
    a.media.send(Lane::Video, 1, false, &[2]).unwrap();
    rx.recv(&mut buf).unwrap();
    a.media.send(Lane::Video, 1, false, &[3]).unwrap();
    let Received::Recover(request) = b.media.receive(&mut d).unwrap() else {
        panic!("missing recovery");
    };
    b.control.send(&request).unwrap();
    assert_eq!(a.control.receive().unwrap(), Control::Keyframe(1));
    a.media.send(Lane::Audio, 0, false, &[4]).unwrap();
    assert_eq!(
        b.media.receive(&mut d).unwrap(),
        Received::Unit(Lane::Audio, vec![4])
    );
    a.media.send(Lane::Video, 0, true, &[5]).unwrap();
    assert_eq!(b.media.receive(&mut d).unwrap(), Received::Discard);
    a.media.send(Lane::Video, 1, true, &[6]).unwrap();
    assert_eq!(
        b.media.receive(&mut d).unwrap(),
        Received::Unit(Lane::Video, vec![6])
    );
    assert!(a.media.send(Lane::Video, 1, true, &[0; 1200]).is_err());
}

#[test]
fn priority_with_saturated_video() {
    let (mut a, mut b, _, _) = pair(42, 7);
    a.control.send(&Control::Hello(OFFER)).unwrap();
    assert_eq!(b.control.receive().unwrap(), Control::Hello(OFFER));
    let mut queue = Queue::default();
    for _ in 0..8 {
        assert!(queue.video(&[1; 1000]));
    }
    std::thread::scope(|scope| {
        scope.spawn(|| {
            for _ in 0..2048 {
                a.media.send(Lane::Video, 1, true, &[1; 1000]).unwrap();
            }
        });
        for buttons in 0..256 {
            assert!(!queue.video(&[2]));
            let current = Input { buttons, ..PAD };
            queue.input(PAD);
            queue.input(current);
            assert_eq!(queue.pop(), Some(Work::Input(current)));
            b.input.send(current).unwrap();
            assert_eq!(a.input.receive().unwrap(), current);
        }
    });
    assert_eq!(queue.pop(), Some(Work::Video(vec![1; 1000])));
}

#[test]
fn truncated_and_oversized_tcp() {
    use std::io::Write;
    for bytes in [&[0, 50, 1][..], &[255, 255], &[0, 1], &[0]] {
        let (a, mut b) = tcp();
        let (v, i) = udp();
        let mut host = attach(a, v, i, 42, &[7; 32], Role::Host).unwrap();
        b.write_all(bytes).unwrap();
        drop(b);
        assert!(host.control.receive().is_err());
    }
}
