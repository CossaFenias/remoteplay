//! Build the native media adapters for the internal Wi-Fi application.
fn main() {
    #[cfg(feature = "visual-demo")]
    {
        let root = "../../crates";
        for file in [
            "capture/monitor.hpp",
            "capture/sources.hpp",
            "video/encoder.hpp",
            "platform-windows/video.cpp",
            "platform-windows/gamepad.cpp",
            "platform-windows/shell.cpp",
            "audio/loopback.cpp",
        ] {
            println!("cargo:rerun-if-changed={root}/{file}");
        }
        cc::Build::new()
            .cpp(true)
            .flag("/std:c++20")
            .flag("/EHsc")
            .flag("/bigobj")
            .include("../../target/opus/opus-1.5.2/include")
            .file(format!("{root}/audio/loopback.cpp"))
            .file(format!("{root}/platform-windows/video.cpp"))
            .file(format!("{root}/platform-windows/gamepad.cpp"))
            .file(format!("{root}/platform-windows/shell.cpp"))
            .compile("rp_video");
        let opus = std::path::Path::new("../../target/opus/build/Release");
        println!(
            "cargo:rustc-link-search=native={}",
            opus.canonicalize().unwrap().display()
        );
        println!("cargo:rustc-link-lib=static=opus");
        for lib in [
            "windowsapp",
            "d3d11",
            "dxgi",
            "mfplat",
            "mfuuid",
            "ole32",
            "oleaut32",
            "strmiids",
            "uuid",
            "user32",
            "comdlg32",
            "advapi32",
            "shell32",
            "pdh",
            "iphlpapi",
            "ws2_32",
        ] {
            println!("cargo:rustc-link-lib={lib}");
        }
    }
}
