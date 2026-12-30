//! Windows build probe. No server, capture or UI is started in M0.1.

use remoteplay_core::{PRODUCT, VERSION};

fn main() {
    println!("{PRODUCT} Server {VERSION}");
}
