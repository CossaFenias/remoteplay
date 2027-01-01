//! Windows entry point. The internal Slint prototype is opt-in.

#![cfg_attr(all(windows, feature = "visual-demo"), windows_subsystem = "windows")]

#[cfg(feature = "visual-demo")]
mod demo;

#[cfg(not(feature = "visual-demo"))]
use remoteplay_core::{PRODUCT, VERSION};

fn main() {
    #[cfg(feature = "visual-demo")]
    {
        if let Some(code) = demo::command(&std::env::args().skip(1).collect::<Vec<_>>()) {
            std::process::exit(code.into());
        }
        if let Err(error) = demo::run() {
            eprintln!("{error}");
            std::process::exit(1);
        }
        return;
    }
    #[cfg(not(feature = "visual-demo"))]
    println!("{PRODUCT} Server {VERSION}");
}
