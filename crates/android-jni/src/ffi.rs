//! JNI entry points for com.cossa.remoteplay.NativeBridge.
//! The VM supplies a live, thread-local environment and local references for this
//! call only. No JNI pointer, array or critical section survives the return.

use std::panic::catch_unwind;
use std::sync::Mutex;

use jni_sys::{JNIEnv, jbyteArray, jint, jlong, jobject};

use super::{Bridge, Error, Result};

static BRIDGE: Mutex<Bridge> = Mutex::new(Bridge::new());

// No Java calls while the state is locked. Poisoned state fails closed.
fn with_bridge<T>(operation: impl FnOnce(&mut Bridge) -> Result<T>) -> Result<T> {
    let mut bridge = BRIDGE.lock().map_err(|_| Error::Unavailable)?;
    operation(&mut bridge)
}

// Keep Rust unwinding inside the JNI boundary.
fn status(operation: impl FnOnce() -> Result<i64> + std::panic::UnwindSafe) -> i64 {
    catch_unwind(operation)
        .unwrap_or(Err(Error::Unavailable))
        .unwrap_or_else(|error| error as i64)
}

// SAFETY: each symbol below uniquely matches a non-overloaded Kotlin external
// instance method. Longs carry opaque integers, including on 32-bit ARM.
#[unsafe(no_mangle)]
extern "system" fn Java_com_cossa_remoteplay_NativeBridge_open(
    _: *mut JNIEnv,
    _: jobject,
) -> jlong {
    status(|| with_bridge(Bridge::open))
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_cossa_remoteplay_NativeBridge_probe(
    _: *mut JNIEnv,
    _: jobject,
    owner: jlong,
    sequence: jint,
) -> jlong {
    status(|| with_bridge(|bridge| bridge.probe(owner, sequence)))
}

#[unsafe(no_mangle)]
unsafe extern "system" fn Java_com_cossa_remoteplay_NativeBridge_read(
    env: *mut JNIEnv,
    _: jobject,
    owner: jlong,
    token: jlong,
    output: jbyteArray,
) -> jlong {
    status(|| {
        if output.is_null() {
            return Err(Error::InvalidSize);
        }
        let mut snapshot = [0_u8; 128];
        let size = with_bridge(|bridge| {
            let bytes = bridge.read(owner, token)?;
            snapshot[..bytes.len()].copy_from_slice(bytes);
            Ok(bytes.len() as jint)
        })?;

        // SAFETY: the JVM supplies its valid JNIEnv and a byte[] local reference.
        // Size is bounded by the snapshot and the Java array length. The region
        // call copies synchronously. A pending Java exception returns to the VM.
        unsafe {
            let api = &**env;
            let length = api.GetArrayLength.ok_or(Error::Unavailable)?;
            let copy = api.SetByteArrayRegion.ok_or(Error::Unavailable)?;
            if length(env, output) < size {
                return Err(Error::InvalidSize);
            }
            copy(env, output, 0, size, snapshot.as_ptr().cast());
        }
        Ok(i64::from(size))
    })
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_cossa_remoteplay_NativeBridge_release(
    _: *mut JNIEnv,
    _: jobject,
    owner: jlong,
    token: jlong,
) -> jlong {
    status(|| {
        with_bridge(|bridge| {
            bridge.release(owner, token);
            Ok(0)
        })
    })
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_cossa_remoteplay_NativeBridge_close(
    _: *mut JNIEnv,
    _: jobject,
    owner: jlong,
) -> jlong {
    status(|| {
        with_bridge(|bridge| {
            bridge.close(owner);
            Ok(0)
        })
    })
}

// SAFETY: Kotlin passes a live ByteArray. Copy only its bounded Y plane,
// release all JNI references on return and serialize client operations.
#[unsafe(no_mangle)]
unsafe extern "system" fn Java_com_cossa_remoteplay_WifiNative_step(
    env: *mut JNIEnv,
    _: jobject,
    w: jint,
    h: jint,
    data: jbyteArray,
) -> jlong {
    use remoteplay_pairing::Client;
    static CLIENT: Mutex<Option<Client>> = Mutex::new(None);
    static VIDEO: Mutex<Option<remoteplay_pairing::video::Receiver>> = Mutex::new(None);
    status(|| {
        static AUDIO: Mutex<Option<remoteplay_pairing::video::Receiver>> = Mutex::new(None);
        static PAD: Mutex<Option<(i32, remoteplay_pairing::pad::Writer)>> = Mutex::new(None);
        if w == -13 || w == -16 {
            let client = CLIENT.lock().map_err(|_| Error::Unavailable)?;
            let writer = client
                .as_ref()
                .ok_or(Error::Closed)?
                .input(w == -16)
                .map_err(|_| Error::Unavailable)?;
            *PAD.lock().map_err(|_| Error::Unavailable)? = Some((h, writer));
            return Ok(1);
        }
        if w == -14 || w == -15 {
            let mut slot = PAD.lock().map_err(|_| Error::Unavailable)?;
            let (_, writer) = slot
                .as_mut()
                .filter(|(id, _)| *id == h)
                .ok_or(Error::Closed)?;
            let mut bytes = [0; 12];
            if w == -15 {
                let _ = writer.send(bytes);
                *slot = None;
                return Ok(1);
            }
            // SAFETY: copy one fixed report before returning to the VM.
            unsafe {
                let api = &**env;
                if data.is_null() || api.GetArrayLength.ok_or(Error::Unavailable)?(env, data) != 12
                {
                    return Err(Error::InvalidSize);
                }
                api.GetByteArrayRegion.ok_or(Error::Unavailable)?(
                    env,
                    data,
                    0,
                    12,
                    bytes.as_mut_ptr().cast(),
                );
            }
            writer.send(bytes).map_err(|_| Error::Unavailable)?;
            return Ok(1);
        }
        if w == -18 {
            let video = VIDEO.lock().map_err(|_| Error::Unavailable)?;
            return Ok(i64::from(video.as_ref().ok_or(Error::Closed)?.format()));
        }
        if w == -5 || w == -8 {
            let slot = if w == -5 { &VIDEO } else { &AUDIO };
            let mut video = slot.lock().map_err(|_| Error::Unavailable)?;
            let frame = video
                .as_mut()
                .ok_or(Error::Closed)?
                .read()
                .map_err(|_| Error::Unavailable)?;
            let Some((pts, bytes)) = frame else {
                return Ok(0);
            };
            if data.is_null() {
                return Err(Error::InvalidSize);
            }
            let len = bytes.len() as jint;
            // SAFETY: the receiver owns the complete bounded unit under this lock.
            // The VM copies the payload before returning. No pointer survives JNI.
            unsafe {
                let api = &**env;
                if api.GetArrayLength.ok_or(Error::Unavailable)?(env, data) < len {
                    return Err(Error::InvalidSize);
                }
                api.SetByteArrayRegion.ok_or(Error::Unavailable)?(
                    env,
                    data,
                    0,
                    len,
                    bytes.as_ptr().cast(),
                );
            }
            return Ok((((pts & 0x7ff_ffff_ffff) as i64) << 20) | i64::from(len));
        }
        let mut client = CLIENT.lock().map_err(|_| Error::Unavailable)?;
        if w == -20 {
            return Ok(client.as_mut().ok_or(Error::Closed)?.probe(h == 1) as i64);
        }
        if w == -19 {
            let bytes = client.as_mut().ok_or(Error::Closed)?.sources(h as u32);
            let n = bytes.len() as jint;
            // SAFETY: the locked client owns the snapshot. Copy synchronously into a checked VM array.
            unsafe {
                let api = &**env;
                if data.is_null() || api.GetArrayLength.ok_or(Error::Unavailable)?(env, data) != n {
                    return Err(Error::InvalidSize);
                }
                api.SetByteArrayRegion.ok_or(Error::Unavailable)?(
                    env,
                    data,
                    0,
                    n,
                    bytes.as_ptr().cast(),
                );
            }
            return Ok(1);
        }
        if w == -17 {
            client.as_mut().ok_or(Error::Closed)?.set_quality(h as u32);
            return Ok(1);
        }
        if w == -10 {
            let mut pin = [0; 6];
            if data.is_null() {
                return Err(Error::InvalidSize);
            }
            // SAFETY: copy exactly six checked bytes, never retain a VM pointer.
            unsafe {
                let api = &**env;
                if api.GetArrayLength.ok_or(Error::Unavailable)?(env, data) != 6 {
                    return Err(Error::InvalidSize);
                }
                api.GetByteArrayRegion.ok_or(Error::Unavailable)?(
                    env,
                    data,
                    0,
                    6,
                    pin.as_mut_ptr().cast(),
                );
            }
            let previous = client.take().filter(|_| h == 1);
            let result = Client::pair_usb(&pin, previous);
            pin.fill(0);
            let (next, code) = result.map_err(|_| Error::Unavailable)?;
            if code == 2 {
                *client = Some(next);
            }
            return Ok(i64::from(code));
        }
        if w == -11 {
            return Ok(i64::from(
                client.as_ref().is_some_and(Client::cable_present),
            ));
        }
        if w == -12 {
            let c = client.as_mut().ok_or(Error::Closed)?;
            if h == 0 && !c.can_return() {
                return Ok(0);
            }
            let code = c.switch(h == 1).map_err(|_| Error::Unavailable)?;
            if matches!(code, 1 | 2) {
                *VIDEO.lock().map_err(|_| Error::Unavailable)? = None;
                *AUDIO.lock().map_err(|_| Error::Unavailable)? = None;
            }
            return Ok(i64::from(code));
        }
        if w == -7 {
            let receiver = client
                .as_mut()
                .ok_or(Error::Closed)?
                .audio()
                .map_err(|_| Error::Unavailable)?;
            *AUDIO.lock().map_err(|_| Error::Unavailable)? = Some(receiver);
            return Ok(1);
        }
        if w == -9 || w == -1 {
            *AUDIO.lock().map_err(|_| Error::Unavailable)? = None;
            if w == -9 {
                if let Some(c) = client.as_mut() {
                    c.detach_audio();
                }
                return Ok(0);
            }
        }
        if w == -4 {
            let receiver = client
                .as_mut()
                .ok_or(Error::Closed)?
                .video()
                .map_err(|_| Error::Unavailable)?;
            *VIDEO.lock().map_err(|_| Error::Unavailable)? = Some(receiver);
            return Ok(1);
        }
        if w == -6 || w == -1 {
            *VIDEO.lock().map_err(|_| Error::Unavailable)? = None;
            if w == -6 {
                if let Some(c) = client.as_mut() {
                    c.detach_video();
                }
                return Ok(0);
            }
        }
        if w == -2 || w == -3 {
            if data.is_null() {
                return Err(Error::InvalidSize);
            }
            // SAFETY: exact-length byte array, synchronous region copy only.
            unsafe {
                let api = &**env;
                if api.GetArrayLength.ok_or(Error::Unavailable)?(env, data) != 68 {
                    return Err(Error::InvalidSize);
                }
                if w == -2 {
                    let ticket = client
                        .as_ref()
                        .and_then(Client::ticket)
                        .ok_or(Error::Closed)?;
                    api.SetByteArrayRegion.ok_or(Error::Unavailable)?(
                        env,
                        data,
                        0,
                        68,
                        ticket.as_ptr().cast(),
                    );
                } else {
                    let mut bytes = [0; 68];
                    api.GetByteArrayRegion.ok_or(Error::Unavailable)?(
                        env,
                        data,
                        0,
                        68,
                        bytes.as_mut_ptr().cast(),
                    );
                    *client = Client::restore(bytes);
                    if client.is_none() {
                        return Err(Error::InvalidSize);
                    }
                }
            }
            return Ok(1);
        }
        if w < 0 {
            if let Some(mut c) = client.take() {
                let _ = c.poll(true);
            }
            return Ok(0);
        }
        if w > 0 {
            if data.is_null() || !(64..=1920).contains(&w) || !(64..=1080).contains(&h) {
                return Err(Error::InvalidSize);
            }
            let mut bytes = vec![0; (w * h) as usize];
            // SAFETY: array bounds checked, VM copies synchronously into owned memory.
            unsafe {
                let api = &**env;
                if api.GetArrayLength.ok_or(Error::Unavailable)?(env, data) < w * h {
                    return Err(Error::InvalidSize);
                }
                api.GetByteArrayRegion.ok_or(Error::Unavailable)?(
                    env,
                    data,
                    0,
                    w * h,
                    bytes.as_mut_ptr().cast(),
                );
            }
            *client = Client::scan(w as usize, h as usize, &bytes);
            return Ok(if client.is_some() { 1 } else { 0 });
        }
        let c = client.as_mut().ok_or(Error::Closed)?;
        c.restricted_poll(h & 1 != 0, h & 2 != 0)
            .map_err(|_| Error::Unavailable)
    })
}
