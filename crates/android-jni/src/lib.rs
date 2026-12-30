//! Single-client JNI bridge. Tokens are process-local counters, never addresses.

use remoteplay_core::{PRODUCT, VERSION};

#[allow(unsafe_code)]
mod ffi;

#[derive(Debug, PartialEq)]
#[repr(i64)]
enum Error {
    Busy = -1,
    Closed = -2,
    StaleBuffer = -3,
    InvalidSize = -4,
    Unavailable = -5,
}

type Result<T> = std::result::Result<T, Error>;

struct Buffer {
    token: i64,
    bytes: Vec<u8>,
}

#[derive(Default)]
struct Bridge {
    serial: i64,
    owner: Option<i64>,
    buffer: Option<Buffer>,
}

impl Bridge {
    const fn new() -> Self {
        Self {
            serial: 0,
            owner: None,
            buffer: None,
        }
    }

    fn next_token(&mut self) -> Result<i64> {
        self.serial = self.serial.checked_add(1).ok_or(Error::Unavailable)?;
        Ok(self.serial)
    }

    fn open(&mut self) -> Result<i64> {
        if self.owner.is_some() {
            return Err(Error::Busy);
        }
        let owner = self.next_token()?;
        self.owner = Some(owner);
        Ok(owner)
    }

    fn check(&self, owner: i64) -> Result<()> {
        if self.owner != Some(owner) {
            return Err(Error::Closed);
        }
        Ok(())
    }

    // Local probe format only. Never allocate based on a caller-provided size.
    fn probe(&mut self, owner: i64, sequence: i32) -> Result<i64> {
        self.check(owner)?;
        if self.buffer.is_some() {
            return Err(Error::Busy);
        }
        let token = self.next_token()?;
        let size = 6 + PRODUCT.len() + VERSION.len();
        if size > 128 {
            return Err(Error::InvalidSize);
        }
        let mut bytes = Vec::with_capacity(size);
        bytes.extend(sequence.to_le_bytes());
        bytes.push(usize::BITS as u8);
        bytes.extend(PRODUCT.as_bytes());
        bytes.push(0);
        bytes.extend(VERSION.as_bytes());
        self.buffer = Some(Buffer { token, bytes });
        Ok(token)
    }

    fn read(&self, owner: i64, token: i64) -> Result<&[u8]> {
        self.check(owner)?;
        match &self.buffer {
            Some(buffer) if buffer.token == token => Ok(&buffer.bytes),
            _ => Err(Error::StaleBuffer),
        }
    }

    fn release(&mut self, owner: i64, token: i64) {
        if self.read(owner, token).is_ok() {
            self.buffer = None;
        }
    }

    fn close(&mut self, owner: i64) {
        if self.owner == Some(owner) {
            self.buffer = None;
            self.owner = None;
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn close_reclaims_unreleased_data_and_invalidates_old_ids() {
        let mut bridge = Bridge::new();
        assert_eq!(bridge.probe(0, 1), Err(Error::Closed));
        let old = bridge.open().unwrap();
        assert_eq!(bridge.open(), Err(Error::Busy));
        let first = bridge.probe(old, 1).unwrap();
        assert_eq!(bridge.probe(old, 2), Err(Error::Busy));
        bridge.close(old);
        bridge.close(old);
        let owner = bridge.open().unwrap();
        let next = bridge.probe(owner, -42).unwrap();
        bridge.release(old, first);
        bridge.release(owner, first);
        bridge.close(old);
        assert_eq!(bridge.read(old, next), Err(Error::Closed));
        assert_eq!(bridge.read(owner, first), Err(Error::StaleBuffer));
        let bytes = bridge.read(owner, next).unwrap();
        assert_eq!(&bytes[..4], &(-42_i32).to_le_bytes());
        assert_eq!(bytes[4], usize::BITS as u8);
        let identity = format!("{PRODUCT}\0{VERSION}");
        assert_eq!(&bytes[5..], identity.as_bytes());
        bridge.release(owner, next);
        bridge.release(owner, next);
        assert_eq!(bridge.read(owner, next), Err(Error::StaleBuffer));
    }

    #[test]
    fn exhausted_tokens_never_wrap() {
        let mut bridge = Bridge {
            serial: i64::MAX,
            ..Bridge::new()
        };
        assert_eq!(bridge.open(), Err(Error::Unavailable));
    }
}
