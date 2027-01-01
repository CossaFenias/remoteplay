//! Build the SDK-only video adapter for the internal Wi-Fi application.
fn main() {
    #[cfg(feature = "visual-demo")]
    {
        let root = "../../crates";
        for file in [
            "capture/monitor.hpp",
            "video/encoder.hpp",
            "platform-windows/video.cpp",
        ] {
            println!("cargo:rerun-if-changed={root}/{file}");
        }
        cc::Build::new()
            .cpp(true)
            .flag("/std:c++20")
            .flag("/EHsc")
            .flag("/bigobj")
            .file(format!("{root}/platform-windows/video.cpp"))
            .compile("rp_video");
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
        ] {
            println!("cargo:rustc-link-lib={lib}");
        }
    }
}
