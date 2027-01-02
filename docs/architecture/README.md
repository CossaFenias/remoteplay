# System architecture

Target design for 0.1.0-dev. Module names refer to the planned workspace. See the [decision record](../decisions/README.md).

| Boundary | Ownership | Contract |
|---|---|---|
| apps/windows | Slint window, tray, full CLI | One engine in the user process. Both interfaces use identical session and permission checks. Fatal UI failure terminates the process. |
| crates/core | Session state, policies, quality and capability negotiation | Typed state transitions. A generation identifies the current session and source configuration. |
| crates/protocol, transport, pairing | Versioned messages, channel scheduling, consent and trust | Authorised peers only. Wi-Fi and ADB implement the same logical channels. |
| crates/capture, video, platform-windows | Source isolation, GPU conversion, Media Foundation encode | Select Windows Graphics Capture or DXGI automatically or manually. Disable incompatible source/backend pairs with an explanation. Never substitute a whole monitor for a window. |
| crates/audio | WASAPI loopback and Opus | Stereo, 48 kHz, 128 kbps. Share presentation time with video. |
| crates/input | Controller state, desktop events, neutralisation | Single Xbox device for both skins. Release keys and axes before mode or session changes. |
| crates/pairing, crates/core and platform workers | [Local samples and reports](../decisions/M10.2.md) | Bounded history, 30-day diagnostic retention, no external telemetry. |
| crates/android-jni | Kotlin/Rust boundary | Direct JNI for hot paths, typed wrappers otherwise. Define buffer owner and release event for every crossing. |
| apps/android | Kotlin, Compose, MediaCodec, AudioTrack and touch | Kotlin owns navigation, lifecycle, services, notifications, local preferences, battery and thermal management. Rust owns protocol, session policy and logical input. |

## Build environment

All compilation runs on GitHub-hosted Actions runners, including development builds. Devices consume selected prebuilt packages offline. See the [build guide](../COMPILACAO.md).

## Runtime

Capture one authorised source into GPU surfaces. Convert and scale without changing desktop resolution. Encode negotiated H.264 or HEVC. Deliver complete video units to the Android Surface path. Drop stale units safely, request a keyframe after reference loss and discard previous generations after a switch. Audio uses an adaptive jitter buffer. Input has an independent priority queue.

Keep rendering independent from capture, transport and codec workers. Specify queue bounds and measure occupancy before tuning. Stop accepting input before releasing the virtual device. On exit cancel producers, release consumers and restore temporary audio, notification and power settings. Test abrupt termination separately from normal cleanup.

## Storage

Windows preferences use TOML. Session history and diagnostics use local SQLite. Portable preferences and layouts stay beside the executable. Platform-protected storage holds trust material. Export only non-sensitive preferences and layouts. Back up before schema migrations and restore on failure. Isolate Development from Stable.

## Compatibility checks

Verify both capture paths on Windows 10, including availability by build. Pin a compatible Compose dependency graph and test API 21 on both ARM ABIs. A successful build on the reference PC or phone alone cannot establish the complete compatibility matrix.
