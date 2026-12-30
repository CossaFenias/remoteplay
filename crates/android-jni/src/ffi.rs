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
