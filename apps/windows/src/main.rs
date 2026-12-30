//! Windows entry point. The internal Slint prototype is opt-in.

#[cfg(feature = "visual-demo")]
mod demo;

use remoteplay_core::{PRODUCT, VERSION};

fn main() {
    #[cfg(feature = "visual-demo")]
    if std::env::args().nth(1).as_deref() != Some("--version") {
        if let Err(error) = demo::run() {
            eprintln!("{error}");
            std::process::exit(1);
        }
        return;
    }
    println!("{PRODUCT} Server {VERSION}");
}
