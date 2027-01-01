//! Bounded ADB subprocesses. Never log serial numbers, stdout or private paths.
use super::video::State;
use remoteplay_pairing::{
    Host,
    usb::{Bridge, PORT},
};
use std::{
    env,
    io::Read,
    os::windows::{ffi::OsStringExt, process::CommandExt},
    path::{Path, PathBuf},
    process::{Command, Stdio},
    sync::{
        Arc,
        atomic::{AtomicBool, AtomicUsize, Ordering::Relaxed},
    },
    thread,
    time::{Duration, Instant},
};

#[derive(Default)]
pub(super) struct Devices {
    pub status: AtomicUsize,
    pub choose: AtomicBool,
    pub index: AtomicUsize,
    pub total: AtomicUsize,
}

unsafe extern "C" {
    fn rp_choose_adb(path: *mut u16) -> i32;
}
fn choose() -> Option<PathBuf> {
    let mut path = [0u16; 4096];
    // SAFETY: the Windows picker writes at most 4096 UTF-16 units, synchronously.
    if unsafe { rp_choose_adb(path.as_mut_ptr()) } == 0 {
        return None;
    }
    let p = PathBuf::from(std::ffi::OsString::from_wide(
        &path[..path.iter().position(|v| *v == 0)?],
    ));
    (p.is_absolute() && p.file_name()?.to_str()?.eq_ignore_ascii_case("adb.exe")).then_some(p)
}

fn find() -> Option<PathBuf> {
    let sdk = ["ANDROID_HOME", "ANDROID_SDK_ROOT"]
        .into_iter()
        .filter_map(env::var_os)
        .map(|p| PathBuf::from(p).join("platform-tools"));
    let path = env::var_os("PATH").unwrap_or_default();
    let cwd = env::current_dir().ok();
    sdk.chain(env::split_paths(&path))
        .filter(|p| p.is_absolute() && Some(p) != cwd.as_ref())
        .map(|p| p.join("adb.exe"))
        .find(|p| p.is_file())
}

fn adb(path: &Path, args: &[&str]) -> Option<String> {
    let mut child = Command::new(path)
        .creation_flags(0x08000000)
        .args(args)
        .stdin(Stdio::null())
        .stderr(Stdio::null())
        .stdout(Stdio::piped())
        .spawn()
        .ok()?;
    let start = Instant::now();
    loop {
        match child.try_wait() {
            Ok(Some(status)) if status.success() => break,
            Ok(Some(_)) => return None,
            Ok(None) if start.elapsed() < Duration::from_secs(4) => {
                thread::sleep(Duration::from_millis(40))
            }
            _ => {
                let _ = child.kill();
                let _ = child.wait();
                return None;
            }
        }
    }
    let mut text = String::new();
    child
        .stdout
        .take()?
        .take(16384)
        .read_to_string(&mut text)
        .ok()?;
    Some(text)
}

fn candidates(list: &str, wired: Option<&str>) -> Vec<String> {
    list.lines()
        .filter_map(|line| {
            let mut fields = line.split_ascii_whitespace();
            let serial = fields.next()?;
            if fields.next()? != "device" || !(wired == Some(serial) || line.contains(" usb:")) {
                return None;
            }
            let id = fields.find_map(|s| s.strip_prefix("transport_id:"))?;
            Some(id.parse::<u32>().ok()?.to_string())
        })
        .collect()
}

fn owns(list: &str, port: u16) -> bool {
    let src = format!("tcp:{PORT}");
    let dst = format!("tcp:{port}");
    list.lines().any(|row| {
        let mut words = row.split_ascii_whitespace().rev();
        words.next() == Some(dst.as_str()) && words.next() == Some(src.as_str())
    })
}

struct Mapping {
    path: PathBuf,
    id: String,
    bridge: Bridge,
}
impl Mapping {
    fn valid(&self) -> bool {
        adb(&self.path, &["-t", &self.id, "reverse", "--list"])
            .is_some_and(|list| owns(&list, self.bridge.port()))
    }
    fn open(path: &Path, id: &str, host: &Host) -> Option<Self> {
        let bridge = host.bridge().ok()?;
        adb(
            path,
            &[
                "-t",
                id,
                "reverse",
                "--no-rebind",
                &format!("tcp:{PORT}"),
                &format!("tcp:{}", bridge.port()),
            ],
        )?;
        Some(Self {
            path: path.to_owned(),
            id: id.to_owned(),
            bridge,
        })
    }
}
impl Drop for Mapping {
    fn drop(&mut self) {
        if self.valid() {
            let _ = adb(
                &self.path,
                &[
                    "-t",
                    &self.id,
                    "reverse",
                    "--remove",
                    &format!("tcp:{PORT}"),
                ],
            );
        }
    }
}

pub(super) fn run(host: Arc<Host>, state: Arc<State>) {
    let devices = &state.devices;
    let mut path = find();
    let mut mapping: Option<Mapping> = None;
    let mut picker: Option<thread::JoinHandle<Option<PathBuf>>> = None;
    while !state.stop.load(Relaxed) {
        if devices.choose.swap(false, Relaxed) && !host.using_usb() && picker.is_none() {
            picker = Some(thread::spawn(choose));
        }
        if picker.as_ref().is_some_and(thread::JoinHandle::is_finished)
            && let Some(selected) = picker.take().unwrap().join().ok().flatten()
            && !host.using_usb()
        {
            path = Some(selected);
        }
        let mut status = 0;
        let mut target = None;
        if (host.status().0 || host.waiting())
            && let Some(exe) = &path
        {
            status = 4;
            if let Some(list) = adb(exe, &["devices", "-l"]) {
                let serial = if list
                    .lines()
                    .any(|l| l.split_ascii_whitespace().nth(1) == Some("device"))
                {
                    adb(exe, &["-d", "get-serialno"])
                } else {
                    None
                };
                let ids = candidates(&list, serial.as_deref().map(str::trim));
                devices.total.store(ids.len(), Relaxed);
                if !ids.is_empty() {
                    let index = devices.index.load(Relaxed) % ids.len();
                    target = Some((exe, ids[index].clone()));
                }
                status = if list.contains("unauthorized") { 2 } else { 1 };
            }
        }
        if let Some((exe, id)) = target {
            if mapping
                .as_ref()
                .is_none_or(|m| m.id != id || m.path != *exe || !m.valid())
            {
                drop(mapping.take());
                mapping = Mapping::open(exe, &id, &host);
            }
            status = if mapping.is_some() { 3 } else { 4 };
        } else {
            drop(mapping.take());
        }
        devices.status.store(status, Relaxed);
        for _ in 0..15 {
            if state.stop.load(Relaxed) || devices.choose.load(Relaxed) {
                break;
            }
            thread::sleep(Duration::from_millis(100));
        }
    }
}

#[test]
fn selection_and_cleanup() {
    let list = "test device usb:1-1 transport_id:12\nother unauthorized transport_id:13\nlan device transport_id:14";
    assert_eq!(candidates(list, None), ["12"]);
    assert_eq!(
        candidates("wired device transport_id:2", Some("wired")),
        ["2"]
    );
    assert!(owns("UsbFfs tcp:47985 tcp:56789", 56789));
    assert!(!owns("UsbFfs tcp:47985 tcp:56788", 56789));
}
