# Decision record

| Reference | Accepted decision | Consequence |
|---|---|---|
| Q68, Q110, Q152–163 | [M10.2 diagnostics](M10.2.md) | Isolate synthetic probes from gameplay and restrict persisted fields. |
| Q141–151 | [M10.1 compact HUD](M10.1.md) | Sample locally, render independently and retain only preferences. |
| Q10–17 | [M9.2 single-source capture](M9.2.md) | Authorize each selectable source and retire stale video on change or loss. |
| Q1, Q3–8 | [M9.1 adaptive video](M9.1.md) | Retain preferences and adapt verified video output independently. |
| Q44–49, Q132–133, Q136–140 | [M8.1 Desktop](M8.1.md) | Require explicit Desktop access on the shared primary monitor. Use one input worker for both modes. |
| Q36–43 | [M7.1 touch editor](M7.1.md) | Store normalised per-control profiles, isolate draft input and exchange only validated layout JSON. |
| Q24–35 | [M6.1 virtual gamepad](M6.1.md) | Single Xbox mapping, independent touch ownership, opt-in compatibility adapter and a separate authenticated channel. |
| Q55–61 | [M5.1 authorised ADB tunnel](M5.1.md) | Use an expiring USB PIN, obtain handoff consent and retain a single approved lease across transport changes. |
| Q18–23, Q214–216 | [M4.1 system audio and playout](M4.1.md) | Independent permissions and transport, stereo Opus and bounded adaptive buffering. |
| Q86–109, Q200–203, Q278 | [M3.2 user-session server](M3.2.md) | Default to live operation, keep tray startup opt-in and restrict local commands to the logon session. |
| Q49.1, Q206–208 | Two ARM APKs, Compose pinned for API 21, x86_64 emulator deferred | Validate each native library per ABI before relying on UI tests. |
| Q204–205 | Android-specific lifecycle and preferences stay in Kotlin | Keep shared protocol, session rules and logical input in Rust. |
| Q209–213 | [M3.1 capture, encoding and playback](M3.1.md) | Validate backend/source compatibility and report unavailable choices. |
| Q69–84, Q223–227 | [M2.3 trust and local data](M2.3.md) | Keep credential material outside portable settings and export. |
| Q50–54, Q62–67 | [M2.2 offline Wi-Fi pairing](M2.2.md) | QR-pinned server, explicit approval and volatile session only. |
| Q217–222 | [M2.1](M2.1.md) TCP control, UDP media on Wi-Fi, TCP-compatible USB path | Preserve input priority and measure differences between transports. |
| Q275–288 | RemotePlay-RS by Cossa, personal use, public GitHub target per owner revision | No open-source licence, public release or upload implied. Check third-party obligations separately. |
| Q289–300 | Incremental implementation after documentation | M0 starts only on a development request. Commit approval remains separate. |

The owner chose public repository visibility for hosted Actions after Q283 and Q285. This supersedes the private repository assumption for Q303. Treat run logs, artefacts and future releases as public. Publication still requires explicit tag approval.

Q301–306 select GitHub-hosted Actions for all builds in [CossaFenias/remoteplay](https://github.com/CossaFenias/remoteplay). Branch pushes run lightweight checks. Manual builds produce separate test packages. Valid version tag pushes automatically release verified assets. Agent commits and pushes require explicit authorisation. Local downloads over 100 MB require prior approval. See the [build guide](../COMPILACAO.md).

See the [M0.1 build and dependency record](M0.1.md) for implemented boundaries and validation limits.

See [M0.2 JNI ownership and packaging](M0.2.md) for the native boundary and Android dependency choices.

See [M1.1 Windows prototype](M1.1.md) for the feature boundary, dependencies, rendering and visual comparison method.

See [M1.2 Android visual prototype](M1.2.md) for isolated APKs, dependencies, adaptive layouts and lifecycle boundaries.

## Reversible conventions

The primary task in the requirements register owns verification even when several modules contribute. Core coverage initially means line coverage. Document changes to the measurement method before comparing versions. The release report records actual source and test paths once they exist. Hardware performance and library compatibility remain unverified.
