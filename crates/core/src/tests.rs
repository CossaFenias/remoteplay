use crate::session::{Error, Session, State};
use remoteplay_protocol::{AUDIO, GAMEPAD, KNOWN, Offer};
use std::time::Duration;

const LOCAL: Offer = Offer {
    app: [0, 1, 0],
    min: 1,
    max: 1,
    supported: KNOWN,
    required: AUDIO | GAMEPAD,
    profiles: [63, 2],
};

#[test]
fn reservation_expiry_and_stale_events() {
    let mut s = Session::default();
    s.reserve(1).unwrap();
    s.expire(1, Duration::from_secs(119));
    assert_eq!(s.reserve(2), Err(Error::Busy));
    s.expire(1, Duration::from_secs(120));
    s.reserve(2).unwrap();
    s.expire(1, Duration::from_secs(121));
    s.interrupt(1);
    assert_eq!(s.state(), &State::Pairing);
    assert_eq!(s.approve(1, LOCAL, LOCAL), Err(Error::State));
    s.close(2);
    s.close(2);
    assert_eq!(s.state(), &State::Waiting);
}

#[test]
fn reject_invalid_modes_and_retain_preference() {
    let mut s = Session::default();
    s.reserve(3).unwrap();
    let mut other = LOCAL;
    other.max = 0;
    assert!(matches!(
        s.approve(3, LOCAL, other),
        Err(Error::Version(..))
    ));
    other.max = 1;
    other.profiles = [32, 0];
    assert_eq!(s.approve(3, LOCAL, other), Err(Error::Unsupported));
    s.approve(3, LOCAL, LOCAL).unwrap();
    assert!(s.select(1, 2, false).is_err());
    assert!(s.select(3, 3, false).is_err());
    let desired = s.select(3, 2, true).unwrap();
    let fallback = s.select(3, 32, true).unwrap();
    let mut forged = desired;
    forged.features = 0;
    assert!(s.apply(3, desired, forged).is_err());
    assert!(s.apply(3, fallback, fallback).is_err());
    s.apply(3, desired, fallback).unwrap();
    assert_eq!(s.state(), &State::Streaming(desired, fallback));
    s.interrupt(3);
    assert!(s.apply(3, desired, desired).is_err());
}
