# Requirements and traceability

The [M0.0 audit](design/AUDIT.md) supplies upstream evidence for Q111–117, Q141–149, Q253–257 and Q280–282. M1 and M10 retain implementation acceptance. One entry per decision. Q49.1 and Q49.2 are additional to Q1–Q306. The latest clarifications supersede earlier choices. Each row points to the primary implementation task and its acceptance test. Follow the task in the [roadmap](ROADMAP.md) for target files and the test procedure. [Progress](../PROGRESS.md) records execution. During implementation replace planned references with actual source and test paths in the release report. DOC denotes project governance verified by document review. Deferred items define scope exclusions.

| ID | Question | Requirement | Task | Test |
|---|---|---|---|---|
| REQ-VIDEO-001 | Q1 | Five selectable profiles 720p30/60, 1080p30/60 and 1440p60 | M9.1 | AT-M9.1 |
| REQ-VIDEO-002 | Q2 | Target visual latency below 40 ms, see Q261 | M12.1 | AT-M12.1 |
| REQ-VIDEO-003 | Q3 | Automatic bitrate with manual override | M9.1 | AT-M9.1 |
| REQ-VIDEO-004 | Q4 | Reduce bitrate, resolution then FPS | M9.1 | AT-M9.1 |
| REQ-VIDEO-005 | Q5 | Recover gradually | M9.1 | AT-M9.1 |
| REQ-VIDEO-006 | Q6 | Negotiate AVC or HEVC automatically | M9.1 | AT-M9.1 |
| REQ-VIDEO-007 | Q7 | Detect Intel, NVIDIA and AMD | M9.1 | AT-M9.1 |
| REQ-VIDEO-008 | Q8 | CPU fallback with server warning | M9.1 | AT-M9.1 |
| REQ-VIDEO-009 | Q9 | Benchmark the reference PC and support ARMv7 from Android 5.0 | M11.1 | AT-M11.1 |
| REQ-CAP-010 | Q10 | Monitor or single window | M9.2 | AT-M9.2 |
| REQ-CAP-011 | Q11 | Fit by default, stretch and crop options | M9.2 | AT-M9.2 |
| REQ-CAP-012 | Q12 | No zoom | M9.2 | AT-M9.2 |
| REQ-CAP-013 | Q13 | Synchronise source selectors on both endpoints | M9.2 | AT-M9.2 |
| REQ-CAP-014 | Q14 | One source at a time | M9.2 | AT-M9.2 |
| REQ-CAP-015 | Q15 | Cursor automatic on use, configurable | M9.2 | AT-M9.2 |
| REQ-CAP-016 | Q16 | SDR only | M9.2 | AT-M9.2 |
| REQ-CAP-017 | Q17 | Never change physical display resolution | M9.2 | AT-M9.2 |
| REQ-AUDIO-018 | Q18 | Capture system mix | M4.1 | AT-M4.1 |
| REQ-AUDIO-019 | Q19 | Android output by default, simultaneous PC optional | M4.1 | AT-M4.1 |
| REQ-AUDIO-020 | Q20 | Local Android volume | M4.1 | AT-M4.1 |
| REQ-AUDIO-021 | Q21 | Phone microphone deferred | M4.1 | AT-M4.1 |
| REQ-AUDIO-022 | Q22 | Optional background audio off initially | M4.1 | AT-M4.1 |
| REQ-AUDIO-023 | Q23 | Pause media and neutralise input during calls, then resume if allowed | M4.1 | AT-M4.1 |
| REQ-PAD-024 | Q24 | Xbox emulation for both skins | M6.1 | AT-M6.1 |
| REQ-PAD-025 | Q25 | Xbox Series X/S and PS5 DualSense layouts | M6.1 | AT-M6.1 |
| REQ-PAD-026 | Q26 | L3/R3, Guide and Share/Create | M6.1 | AT-M6.1 |
| REQ-PAD-027 | Q27 | Click by double tap, dedicated button or hold | M6.1 | AT-M6.1 |
| REQ-PAD-028 | Q28 | Digital or analogue triggers | M6.1 | AT-M6.1 |
| REQ-PAD-029 | Q29 | Independent stick modes, fixed initially | M6.1 | AT-M6.1 |
| REQ-PAD-030 | Q30 | Clamp at radius without moving origin | M6.1 | AT-M6.1 |
| REQ-PAD-031 | Q31 | Adjustable split, initially 50/50 | M6.1 | AT-M6.1 |
| REQ-PAD-032 | Q32 | Sensitivity, inner and outer dead zones, axis inversion, response and radius | M6.1 | AT-M6.1 |
| REQ-PAD-033 | Q33 | No vibration | M6.1 | AT-M6.1 |
| REQ-PAD-034 | Q34 | Cross or separate buttons for D-pad and face cluster | M6.1 | AT-M6.1 |
| REQ-PAD-035 | Q35 | Configurable slide behaviour | M6.1 | AT-M6.1 |
| REQ-EDIT-036 | Q36 | Unlimited named layouts | M7.1 | AT-M7.1 |
| REQ-EDIT-037 | Q37 | Manual per-game profiles | M7.1 | AT-M7.1 |
| REQ-EDIT-038 | Q38 | Pinch, slider and resize handles | M7.1 | AT-M7.1 |
| REQ-EDIT-039 | Q39 | Global and individual opacity | M7.1 | AT-M7.1 |
| REQ-EDIT-040 | Q40 | Hide and restore controls | M7.1 | AT-M7.1 |
| REQ-EDIT-041 | Q41 | Grid, snap, undo/redo, duplicate, reset and position lock | M7.1 | AT-M7.1 |
| REQ-EDIT-042 | Q42 | Versioned JSON exchange | M7.1 | AT-M7.1 |
| REQ-EDIT-043 | Q43 | Live video with game input suspended during editing | M7.1 | AT-M7.1 |
| REQ-INPUT-044 | Q44 | Bluetooth and USB controllers deferred | M8.1 | AT-M8.1 |
| REQ-INPUT-045 | Q45 | Configurable overlay on physical connection when implemented | M8.1 | AT-M8.1 |
| REQ-INPUT-046 | Q46 | Relative touchpad and absolute pointer | M8.1 | AT-M8.1 |
| REQ-INPUT-047 | Q47 | Android and full keyboard | M8.1 | AT-M8.1 |
| REQ-INPUT-048 | Q48 | Gyroscope deferred | M8.1 | AT-M8.1 |
| REQ-INPUT-049 | Q49 | Switch Desktop/Gamepad in session | M8.1 | AT-M8.1 |
| REQ-ABI-49.1 | Q49.1 | ARMv7 and ARM64 | M0.2 | AT-M0.2 |
| REQ-ABI-49.2 | Q49.2 | Samsung Galaxy A03 Core reference handset | M11.1 | AT-M11.1 |
| REQ-NET-050 | Q50 | QR-only initial Wi-Fi pairing | M2.2 | AT-M2.2 |
| REQ-NET-051 | Q51 | Manual and optional automatic discovery | M2.2 | AT-M2.2 |
| REQ-NET-052 | Q52 | PC cards show name, IP, status and latency | M2.2 | AT-M2.2 |
| REQ-NET-053 | Q53 | Endpoint, verifiable identity and single-use invitation | M2.2 | AT-M2.2 |
| REQ-NET-054 | Q54 | Renew QR every 120 seconds | M2.2 | AT-M2.2 |
| REQ-NET-055 | Q55 | Six-digit USB PIN valid 120 seconds | M5.1 | AT-M5.1 |
| REQ-NET-056 | Q56 | USB through ADB | M5.1 | AT-M5.1 |
| REQ-NET-057 | Q57 | Detect ADB and offer assisted setup | M5.1 | AT-M5.1 |
| REQ-NET-058 | Q58 | Detect attached device | M5.1 | AT-M5.1 |
| REQ-NET-059 | Q59 | Ask before switching to USB | M5.1 | AT-M5.1 |
| REQ-NET-060 | Q60 | Default fallback to authorised Wi-Fi, configurable | M5.1 | AT-M5.1 |
| REQ-NET-061 | Q61 | Preserve session settings and neutralise input | M5.1 | AT-M5.1 |
| REQ-NET-062 | Q62 | Retry for 30 seconds | M2.2 | AT-M2.2 |
| REQ-NET-063 | Q63 | Blur last frame with countdown and cancel | M2.2 | AT-M2.2 |
| REQ-NET-064 | Q64 | Support both hotspot directions | M2.2 | AT-M2.2 |
| REQ-NET-065 | Q65 | Fully offline installation and use | M2.2 | AT-M2.2 |
| REQ-NET-066 | Q66 | Single client | M2.2 | AT-M2.2 |
| REQ-NET-067 | Q67 | Reject concurrent client as busy | M2.2 | AT-M2.2 |
| REQ-NET-068 | Q68 | Automatic and manual connection tests | M10.2 | AT-M10.2 |
| REQ-ACCESS-069 | Q69 | First Wi-Fi pairing requires Windows confirmation | M2.3 | AT-M2.3 |
| REQ-ACCESS-070 | Q70 | Opt-in trust | M2.3 | AT-M2.3 |
| REQ-ACCESS-071 | Q71 | Trust until revoked | M2.3 | AT-M2.3 |
| REQ-ACCESS-072 | Q72 | Authorised device list with last use, permissions and revocation | M2.3 | AT-M2.3 |
| REQ-ACCESS-073 | Q73 | Separate image, audio, gamepad, desktop input, source and quality permissions | M2.3 | AT-M2.3 |
| REQ-ACCESS-074 | Q74 | Per-device reconnection policy | M2.3 | AT-M2.3 |
| REQ-ACCESS-075 | Q75 | Optional PIN or supported biometrics | M2.3 | AT-M2.3 |
| REQ-ACCESS-076 | Q76 | Pause media and controls until local PC unlock | M2.3 | AT-M2.3 |
| REQ-ACCESS-077 | Q77 | Android lock respects background audio preference | M2.3 | AT-M2.3 |
| REQ-ACCESS-078 | Q78 | No physical display masking | M2.3 | AT-M2.3 |
| REQ-ACCESS-079 | Q79 | Optional Do Not Disturb with restoration | M2.3 | AT-M2.3 |
| REQ-ACCESS-080 | Q80 | Configurable emergency stop | M2.3 | AT-M2.3 |
| REQ-ACCESS-081 | Q81 | Local errors, performance and connection events | M2.3 | AT-M2.3 |
| REQ-ACCESS-082 | Q82 | No external telemetry | M2.3 | AT-M2.3 |
| REQ-ACCESS-083 | Q83 | Session history with device, duration, date, quality, latency, FPS and disconnect reason | M2.3 | AT-M2.3 |
| REQ-ACCESS-084 | Q84 | Selective data removal | M2.3 | AT-M2.3 |
| REQ-WIN-085 | Q85 | Installer and portable editions | M12.2 | AT-M12.2 |
| REQ-WIN-086 | Q86 | Optional Windows startup off initially | M3.2 | AT-M3.2 |
| REQ-WIN-087 | Q87 | Autostart in tray | M3.2 | AT-M3.2 |
| REQ-WIN-088 | Q88 | Listen when opened | M3.2 | AT-M3.2 |
| REQ-WIN-089 | Q89 | Remember first close-button choice | M3.2 | AT-M3.2 |
| REQ-WIN-090 | Q90 | Minimise to taskbar | M3.2 | AT-M3.2 |
| REQ-WIN-091 | Q91 | User process only | M3.2 | AT-M3.2 |
| REQ-WIN-092 | Q92 | Elevate only required setup operations | M3.2 | AT-M3.2 |
| REQ-WIN-093 | Q93 | Resizable compact layout | M3.2 | AT-M3.2 |
| REQ-WIN-094 | Q94 | Custom Figma title bar | M3.2 | AT-M3.2 |
| REQ-WIN-095 | Q95 | Remember display, size and position | M3.2 | AT-M3.2 |
| REQ-WIN-096 | Q96 | Optional always on top, initially off | M3.2 | AT-M3.2 |
| REQ-WIN-097 | Q97 | Configurable window action on connection | M3.2 | AT-M3.2 |
| REQ-WIN-098 | Q98 | Show device, transport, elapsed time, latency and source | M3.2 | AT-M3.2 |
| REQ-WIN-099 | Q99 | Pause, disconnect, source, mute, input lock, quality and diagnostics | M3.2 | AT-M3.2 |
| REQ-WIN-100 | Q100 | Pause media and input with host message | M3.2 | AT-M3.2 |
| REQ-WIN-101 | Q101 | Tray state colours | M3.2 | AT-M3.2 |
| REQ-WIN-102 | Q102 | Full tray menu | M3.2 | AT-M3.2 |
| REQ-WIN-103 | Q103 | Per-category notifications | M3.2 | AT-M3.2 |
| REQ-WIN-104 | Q104 | Persistent tray and window indicators | M3.2 | AT-M3.2 |
| REQ-WIN-105 | Q105 | Prevent PC sleep during stream | M3.2 | AT-M3.2 |
| REQ-WIN-106 | Q106 | Configurable monitor wake | M3.2 | AT-M3.2 |
| REQ-WIN-107 | Q107 | Idle without media pipeline | M3.2 | AT-M3.2 |
| REQ-WIN-108 | Q108 | Balance game and stream | M3.2 | AT-M3.2 |
| REQ-WIN-109 | Q109 | Adapt and warn on overload | M3.2 | AT-M3.2 |
| REQ-WIN-110 | Q110 | CPU, RAM, GPU, encoder and network counters | M10.2 | AT-M10.2 |
| REQ-UI-111 | Q111 | Responsive Figma fidelity | M1.1 | AT-M1.1 |
| REQ-UI-112 | Q112 | Remove demo-only elements from production | M1.1 | AT-M1.1 |
| REQ-UI-113 | Q113 | Dark default and optional light | M1.1 | AT-M1.1 |
| REQ-UI-114 | Q114 | English, PT-PT and PT-BR | M1.1 | AT-M1.1 |
| REQ-UI-115 | Q115 | Start in English | M1.1 | AT-M1.1 |
| REQ-UI-116 | Q116 | Short subtle transitions | M1.1 | AT-M1.1 |
| REQ-UI-117 | Q117 | Prefer original icons, document substitutes | M1.1 | AT-M1.1 |
| REQ-ANDROID-118 | Q118 | Adaptive menus, landscape video | M1.2 | AT-M1.2 |
| REQ-ANDROID-119 | Q119 | Both landscape rotations | M1.2 | AT-M1.2 |
| REQ-ANDROID-120 | Q120 | Figma tablet layout | M1.2 | AT-M1.2 |
| REQ-ANDROID-121 | Q121 | Edge-to-edge video with controls in safe areas | M1.2 | AT-M1.2 |
| REQ-ANDROID-122 | Q122 | Immersive only while streaming | M1.2 | AT-M1.2 |
| REQ-ANDROID-123 | Q123 | Back opens menu with disconnect | M1.2 | AT-M1.2 |
| REQ-ANDROID-124 | Q124 | Home suspends video, follows audio setting | M11.2 | AT-M11.2 |
| REQ-ANDROID-125 | Q125 | No picture-in-picture | M1.2 | AT-M1.2 |
| REQ-ANDROID-126 | Q126 | Logo without startup delay | M1.2 | AT-M1.2 |
| REQ-ANDROID-127 | Q127 | Skippable tutorial | M1.2 | AT-M1.2 |
| REQ-ANDROID-128 | Q128 | Cover installation, QR, ADB, controls, layout and diagnosis | M1.2 | AT-M1.2 |
| REQ-ANDROID-129 | Q129 | Last host shortcut preserving initial layout | M1.2 | AT-M1.2 |
| REQ-ANDROID-130 | Q130 | User triggers quick connect | M1.2 | AT-M1.2 |
| REQ-ANDROID-131 | Q131 | Optional skippable pre-stream summary | M1.2 | AT-M1.2 |
| REQ-ANDROID-132 | Q132 | Last mode, initially Gamepad | M8.1 | AT-M8.1 |
| REQ-ANDROID-133 | Q133 | Menu and configurable mode shortcut | M8.1 | AT-M8.1 |
| REQ-ANDROID-134 | Q134 | Gear plus optional gesture | M1.2 | AT-M1.2 |
| REQ-ANDROID-135 | Q135 | Follow Figma settings transitions | M1.2 | AT-M1.2 |
| REQ-ANDROID-136 | Q136 | Keep media active and neutralise input in menus | M8.1 | AT-M8.1 |
| REQ-ANDROID-137 | Q137 | Hide overlays with configurable recovery | M8.1 | AT-M8.1 |
| REQ-ANDROID-138 | Q138 | Visible by default with configurable inactivity | M8.1 | AT-M8.1 |
| REQ-ANDROID-139 | Q139 | Touch lock with unlock gesture | M8.1 | AT-M8.1 |
| REQ-ANDROID-140 | Q140 | No general shortcut builder | M8.1 | AT-M8.1 |
| REQ-HUD-141 | Q141 | Compact visible by default | M10.1 | AT-M10.1 |
| REQ-HUD-142 | Q142 | Capture FPS, received FPS and ping | M10.1 | AT-M10.1 |
| REQ-HUD-143 | Q143 | No expanded HUD | M10.1 | AT-M10.1 |
| REQ-HUD-144 | Q144 | Movable from top left | M10.1 | AT-M10.1 |
| REQ-HUD-145 | Q145 | Font size, colours, opacity and background | M10.1 | AT-M10.1 |
| REQ-HUD-146 | Q146 | Refresh from 250 ms to 5 s | M10.1 | AT-M10.1 |
| REQ-HUD-147 | Q147 | Quality indicated by colours only | M10.1 | AT-M10.1 |
| REQ-HUD-148 | Q148 | Graphs only outside stream | M10.1 | AT-M10.1 |
| REQ-HUD-149 | Q149 | Independent visibility | M10.1 | AT-M10.1 |
| REQ-HUD-150 | Q150 | Small connection warning while hidden | M10.1 | AT-M10.1 |
| REQ-HUD-151 | Q151 | Rolling RTT p95 | M10.1 | AT-M10.1 |
| REQ-DIAG-152 | Q152 | Measure all observable stages | M10.2 | AT-M10.2 |
| REQ-DIAG-153 | Q153 | Label total latency as an estimate | M10.2 | AT-M10.2 |
| REQ-DIAG-154 | Q154 | Interactive input latency test | M10.2 | AT-M10.2 |
| REQ-DIAG-155 | Q155 | First connection and repeatable calibration | M10.2 | AT-M10.2 |
| REQ-DIAG-156 | Q156 | Explain probable cause and corrective actions | M10.2 | AT-M10.2 |
| REQ-DIAG-157 | Q157 | Quick startup check plus optional full test | M10.2 | AT-M10.2 |
| REQ-DIAG-158 | Q158 | Disable only affected features | M10.2 | AT-M10.2 |
| REQ-DIAG-159 | Q159 | TXT and JSON reports | M10.2 | AT-M10.2 |
| REQ-DIAG-160 | Q160 | Redacted versions, hardware, codecs, stats, errors and settings | M10.2 | AT-M10.2 |
| REQ-DIAG-161 | Q161 | Retain diagnostics 30 days | M10.2 | AT-M10.2 |
| REQ-DIAG-162 | Q162 | Advanced debugging off initially | M10.2 | AT-M10.2 |
| REQ-DIAG-163 | Q163 | Full per-component test | M10.2 | AT-M10.2 |
| REQ-PERF-164 | Q164 | Automatic lightweight mode | M11.1 | AT-M11.1 |
| REQ-PERF-165 | Q165 | Reduce effects, refresh, animation and memory use | M11.1 | AT-M11.1 |
| REQ-PERF-166 | Q166 | Fall back to 720p30 with warning and retry | M11.1 | AT-M11.1 |
| REQ-PERF-167 | Q167 | 480p30 automatic contingency only | M11.1 | AT-M11.1 |
| REQ-PERF-168 | Q168 | Software decode at lower resolution with warning | M11.1 | AT-M11.1 |
| REQ-PERF-169 | Q169 | Benchmark automatic codec choice | M11.1 | AT-M11.1 |
| REQ-PERF-170 | Q170 | Measure A03 Core before setting memory budget | M11.1 | AT-M11.1 |
| REQ-PERF-171 | Q171 | Gamepad defaults to low latency | M11.1 | AT-M11.1 |
| REQ-PERF-172 | Q172 | Prioritise newest decodable frame | M11.1 | AT-M11.1 |
| REQ-POWER-173 | Q173 | Keep screen awake in foreground | M11.2 | AT-M11.2 |
| REQ-POWER-174 | Q174 | Configurable alerts at 20% and 10% | M11.2 | AT-M11.2 |
| REQ-POWER-175 | Q175 | Offer power saving | M11.2 | AT-M11.2 |
| REQ-POWER-176 | Q176 | Cap at 30 FPS and reduce resolution, bitrate, effects and metrics | M11.2 | AT-M11.2 |
| REQ-POWER-177 | Q177 | App-local brightness slider | M11.2 | AT-M11.2 |
| REQ-POWER-178 | Q178 | Configurable charging behaviour with thermal protection | M11.2 | AT-M11.2 |
| REQ-POWER-179 | Q179 | Report available charge and consumption data | M11.2 | AT-M11.2 |
| REQ-POWER-180 | Q180 | Monitor available thermal signals | M11.2 | AT-M11.2 |
| REQ-POWER-181 | Q181 | Warn only for elevated heat | M11.2 | AT-M11.2 |
| REQ-POWER-182 | Q182 | Pause on critical system state | M11.2 | AT-M11.2 |
| REQ-POWER-183 | Q183 | Recover gradually | M11.2 | AT-M11.2 |
| REQ-POWER-184 | Q184 | Display battery temperature only when available | M11.2 | AT-M11.2 |
| REQ-LIFE-185 | Q185 | Configurable background timeout | M11.2 | AT-M11.2 |
| REQ-LIFE-186 | Q186 | Persistent audio notification identifying PC | M11.2 | AT-M11.2 |
| REQ-LIFE-187 | Q187 | Return, pause, mute and disconnect | M11.2 | AT-M11.2 |
| REQ-LIFE-188 | Q188 | 30-second reconnect after process loss | M11.2 | AT-M11.2 |
| REQ-LIFE-189 | Q189 | End on explicit removal from recents | M11.2 | AT-M11.2 |
| REQ-LIFE-190 | Q190 | No separate audio-only mode | M11.2 | AT-M11.2 |
| REQ-ARCH-191 | Q191 | Monorepo with Cargo Workspace and Gradle | M0.1 | AT-M0.1 |
| REQ-ARCH-192 | Q192 | Use approved directory tree | M0.1 | AT-M0.1 |
| REQ-ARCH-193 | Q193 | Pin Rust Stable | M0.1 | AT-M0.1 |
| REQ-ARCH-194 | Q194 | Maintained dependencies with compatible licences | M0.1 | AT-M0.1 |
| REQ-ARCH-195 | Q195 | Lockfiles and controlled upgrades | M0.1 | AT-M0.1 |
| REQ-ARCH-196 | Q196 | Isolate and document necessary native unsafe code | M0.1 | AT-M0.1 |
| REQ-ARCH-197 | Q197 | Document public APIs, complex decisions and invariants | M0.1 | AT-M0.1 |
| REQ-ARCH-198 | Q198 | English code | M0.1 | AT-M0.1 |
| REQ-ARCH-199 | Q199 | English technical docs and Portuguese prompts and guides | M0.1 | AT-M0.1 |
| REQ-HOST-200 | Q200 | Slint | M3.2 | AT-M3.2 |
| REQ-HOST-201 | Q201 | Separate engine and UI modules in one process | M3.2 | AT-M3.2 |
| REQ-HOST-202 | Q202 | Fatal UI failure terminates process | M3.2 | AT-M3.2 |
| REQ-HOST-203 | Q203 | Full CLI | M3.2 | AT-M3.2 |
| REQ-BRIDGE-204 | Q204 | Kotlin owns lifecycle, services, notifications, local settings, thermal and battery | M0.2 | AT-M0.2 |
| REQ-BRIDGE-205 | Q205 | Direct JNI on hot paths and typed wrappers elsewhere | M0.2 | AT-M0.2 |
| REQ-BRIDGE-206 | Q206 | Pin Compose versions compatible with API 21 | M0.2 | AT-M0.2 |
| REQ-BRIDGE-207 | Q207 | Separate ARMv7 and ARM64 APKs | M12.2 | AT-M12.2 |
| REQ-BRIDGE-208 | Q208 | Defer x86_64 emulator | M0.2 | AT-M0.2 |
| REQ-MEDIA-209 | Q209 | Windows Graphics Capture and DXGI, automatic and manual | M3.1 | AT-M3.1 |
| REQ-MEDIA-210 | Q210 | Media Foundation | M3.1 | AT-M3.1 |
| REQ-MEDIA-211 | Q211 | GPU-first processing | M3.1 | AT-M3.1 |
| REQ-MEDIA-212 | Q212 | Automatic encoder with manual override | M3.1 | AT-M3.1 |
| REQ-MEDIA-213 | Q213 | Advanced options with compatible defaults | M3.1 | AT-M3.1 |
| REQ-MEDIA-214 | Q214 | Opus | M4.1 | AT-M4.1 |
| REQ-MEDIA-215 | Q215 | Stereo 48 kHz at 128 kbps | M4.1 | AT-M4.1 |
| REQ-MEDIA-216 | Q216 | Adaptive audio buffer | M4.1 | AT-M4.1 |
| REQ-WIRE-217 | Q217 | TCP control and UDP media over Wi-Fi | M2.1 | AT-M2.1 |
| REQ-WIRE-218 | Q218 | Typed versioned binary control messages | M2.1 | AT-M2.1 |
| REQ-WIRE-219 | Q219 | Allow different compatible app versions | M2.1 | AT-M2.1 |
| REQ-WIRE-220 | Q220 | Disable unsupported optional features only | M2.1 | AT-M2.1 |
| REQ-WIRE-221 | Q221 | Independent priority input channel | M2.1 | AT-M2.1 |
| REQ-WIRE-222 | Q222 | Keyframe request first, evaluate FEC and selective retransmission later | M2.1 | AT-M2.1 |
| REQ-DATA-223 | Q223 | Windows TOML | M2.3 | AT-M2.3 |
| REQ-DATA-224 | Q224 | Local SQLite history and diagnostics | M2.3 | AT-M2.3 |
| REQ-DATA-225 | Q225 | Portable settings and layouts beside executable, protected credentials elsewhere | M2.3 | AT-M2.3 |
| REQ-DATA-226 | Q226 | Export settings and layouts without trust or credentials | M2.3 | AT-M2.3 |
| REQ-DATA-227 | Q227 | Back up and migrate automatically | M2.3 | AT-M2.3 |
| REQ-PACK-228 | Q228 | Graphical EXE wizard | M12.2 | AT-M12.2 |
| REQ-PACK-229 | Q229 | Choose install location | M12.2 | AT-M12.2 |
| REQ-PACK-230 | Q230 | Optional shortcuts, startup, ADB, controller and network configuration with consent | M12.2 | AT-M12.2 |
| REQ-PACK-231 | Q231 | Complete offline and lightweight editions | M12.2 | AT-M12.2 |
| REQ-PACK-232 | Q232 | Preflight OS, architecture, media and space | M12.2 | AT-M12.2 |
| REQ-PACK-233 | Q233 | Windows x64 only | M12.2 | AT-M12.2 |
| REQ-PACK-234 | Q234 | Ask which data to retain on uninstall | M12.2 | AT-M12.2 |
| REQ-PACK-235 | Q235 | Preserve shared drivers and ask before removal | M12.2 | AT-M12.2 |
| REQ-PACK-236 | Q236 | Direct APK first | M12.2 | AT-M12.2 |
| REQ-PACK-237 | Q237 | LAN APK transfer deferred | M12.2 | AT-M12.2 |
| REQ-PACK-238 | Q238 | Assisted USB APK install deferred | M12.2 | AT-M12.2 |
| REQ-PACK-239 | Q239 | Manual offline updates | M12.2 | AT-M12.2 |
| REQ-PACK-240 | Q240 | About with versions, licences and build | M12.2 | AT-M12.2 |
| REQ-PACK-241 | Q241 | Explain incompatible versions and offline update | M12.2 | AT-M12.2 |
| REQ-PACK-242 | Q242 | Maintain CHANGELOG.md | M12.2 | AT-M12.2 |
| REQ-PACK-243 | Q243 | Development, Beta and Stable | M12.2 | AT-M12.2 |
| REQ-PACK-244 | Q244 | Isolate development and stable installations | M12.2 | AT-M12.2 |
| REQ-PACK-245 | Q245 | GitHub Actions packaging | M12.2 | AT-M12.2 |
| REQ-QA-246 | Q246 | Unit, integration, end-to-end, performance, visual and endurance tests | M12.1 | AT-M12.1 |
| REQ-QA-247 | Q247 | At least 80% Rust core unit coverage | M12.1 | AT-M12.1 |
| REQ-QA-248 | Q248 | Protocol, session, trust, transport, input, buffers and migration tests | M12.1 | AT-M12.1 |
| REQ-QA-249 | Q249 | Format, Clippy, tests, dependency and licence checks | M12.1 | AT-M12.1 |
| REQ-QA-250 | Q250 | Warnings block Beta and Stable | M12.1 | AT-M12.1 |
| REQ-QA-251 | Q251 | Compose, instrumentation and physical tests | M12.1 | AT-M12.1 |
| REQ-QA-252 | Q252 | Windows navigation and state tests | M12.1 | AT-M12.1 |
| REQ-VIS-253 | Q253 | Manual and automated screenshot comparison with report | M1.1 | AT-M1.1 |
| REQ-VIS-254 | Q254 | At most 2 logical pixels on reference geometry | M1.1 | AT-M1.1 |
| REQ-VIS-255 | Q255 | Check palette, typography, spacing, icons, borders, states and navigation | M1.1 | AT-M1.1 |
| REQ-VIS-256 | Q256 | Reuse visual patterns for missing frames | M1.1 | AT-M1.1 |
| REQ-VIS-257 | Q257 | Document reusable component catalogue | M1.1 | AT-M1.1 |
| REQ-TEST-258 | Q258 | Continuous transmission at least 1 hour | M12.1 | AT-M12.1 |
| REQ-TEST-259 | Q259 | Additional 4-hour soak before Stable | M12.1 | AT-M12.1 |
| REQ-TEST-260 | Q260 | At least 58 average displayed FPS at 60 FPS target | M12.1 | AT-M12.1 |
| REQ-TEST-261 | Q261 | Visual median below 40 ms and p95 below 60 ms | M12.1 | AT-M12.1 |
| REQ-TEST-262 | Q262 | Below 1% frame loss on stable network | M12.1 | AT-M12.1 |
| REQ-TEST-263 | Q263 | First frame within 3 s of authorisation | M12.1 | AT-M12.1 |
| REQ-TEST-264 | Q264 | Monitor switch within 1 s | M12.1 | AT-M12.1 |
| REQ-TEST-265 | Q265 | Quality change within 2 s | M12.1 | AT-M12.1 |
| REQ-TEST-266 | Q266 | Memory stabilises after warm-up | M12.1 | AT-M12.1 |
| REQ-TEST-267 | Q267 | Measure idle server before setting limits | M12.1 | AT-M12.1 |
| REQ-TEST-268 | Q268 | Simulate loss, latency, jitter, bandwidth drop, outage and transport handoff | M12.1 | AT-M12.1 |
| REQ-TEST-269 | Q269 | Test display removal, resolution, window close, lock, sleep, audio switch and overload | M12.1 | AT-M12.1 |
| REQ-TEST-270 | Q270 | Calls, rotation, lock, power saving, network change, low memory and heat | M12.1 | AT-M12.1 |
| REQ-TEST-271 | Q271 | Test hardware touch limit and at least five where supported | M12.1 | AT-M12.1 |
| REQ-TEST-272 | Q272 | 50 consecutive connect/disconnect cycles | M12.1 | AT-M12.1 |
| REQ-TEST-273 | Q273 | Missing hardware stays pending with equipment listed | M12.1 | AT-M12.1 |
| REQ-TEST-274 | Q274 | Markdown report per version | M12.1 | AT-M12.1 |
| REQ-BRAND-275 | Q275 | RemotePlay-RS | M1.1 | AT-M1.1 |
| REQ-BRAND-276 | Q276 | RemotePlay-RS Server and RemotePlay-RS Client | M1.1 | AT-M1.1 |
| REQ-BRAND-277 | Q277 | com.cossa.remoteplay | M0.2 | AT-M0.2 |
| REQ-BRAND-278 | Q278 | remoteplay.exe | M3.2 | AT-M3.2 |
| REQ-BRAND-279 | Q279 | Cossa | M1.1 | AT-M1.1 |
| REQ-BRAND-280 | Q280 | Use existing Figma logo | M1.1 | AT-M1.1 |
| REQ-BRAND-281 | Q281 | SVG, ICO, adaptive Android icons, tray states, splash and theme variants | M1.1 | AT-M1.1 |
| REQ-BRAND-282 | Q282 | Match Figma palette exactly | M1.1 | AT-M1.1 |
| REQ-PROJECT-283 | Q283 | Personal project with public source visibility (owner revision to Q283) | M0.1 | AT-M0.1 |
| REQ-PROJECT-284 | Q284 | Personal use only | M0.1 | AT-M0.1 |
| REQ-PROJECT-285 | Q285 | Public GitHub repository (owner revision to Q285) | M12.2 | AT-M12.2 |
| REQ-PROJECT-286 | Q286 | No open-source licence selected | M0.1 | AT-M0.1 |
| REQ-PROJECT-287 | Q287 | 0.1.0-dev | M0.1 | AT-M0.1 |
| REQ-PROJECT-288 | Q288 | Semantic versioning | M0.1 | AT-M0.1 |
| REQ-PROJECT-289 | Q289 | Incremental functional milestones | M0.1 | AT-M0.1 |
| REQ-PROJECT-290 | Q290 | M0 through M12 in approved order | M0.1 | AT-M0.1 |
| REQ-AGENT-291 | Q291 | Detailed AGENTS.md | DOC | AT-DOC |
| REQ-AGENT-292 | Q292 | Master, component and sequential task prompts | DOC | AT-DOC |
| REQ-AGENT-293 | Q293 | Nine required sections per implementation prompt | DOC | AT-DOC |
| REQ-AGENT-294 | Q294 | Update PROGRESS.md during work | DOC | AT-DOC |
| REQ-AGENT-295 | Q295 | Central traceability register | DOC | AT-DOC |
| REQ-AGENT-296 | Q296 | Document reversible decisions and ask on material ambiguity | DOC | AT-DOC |
| REQ-AGENT-297 | Q297 | Investigate, fix, retest and document | DOC | AT-DOC |
| REQ-AGENT-298 | Q298 | Review performance, memory, concurrency and maintainability | DOC | AT-DOC |
| REQ-AGENT-299 | Q299 | Wait for explicit approval before committing | DOC | AT-DOC |
| REQ-AGENT-300 | Q300 | Documentation and prompts only at this stage | DOC | AT-DOC |
| REQ-CI-301 | Q301 | Build exclusively on GitHub-hosted Actions runners from the first milestone | M0.1 | AT-M0.1 |
| REQ-CI-302 | Q302 | Lightweight branch push checks, full builds only by manual dispatch or version tag | M0.1 | AT-M0.1 |
| REQ-CI-303 | Q303 | Automatically publish a repository release on a validated version tag after checks pass | M12.2 | AT-M12.2 |
| REQ-CI-304 | Q304 | Obtain explicit approval before local downloads over 100 MB | DOC | AT-DOC |
| REQ-CI-305 | Q305 | Require explicit authorisation for agent commits and pushes, including tag pushes | DOC | AT-DOC |
| REQ-CI-306 | Q306 | Offer portable Windows, Windows installer, ARMv7 APK and ARM64 APK as separate downloads | M12.2 | AT-M12.2 |
