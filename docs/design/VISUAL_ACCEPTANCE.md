# Visual acceptance and exceptions

## M0.0 evidence

Validate all JPEGs against the manifest, one node per filename prefix and explicit suffixes for variants. Check the crop rectangles and RGB samples. Ensure each capture has a navigation row. Revisit incomplete observations on access to design layers. The internal audit records what could be observed. It does not award a visual pass to the application.

## Intentional differences

| Reference | Production rule |
|---|---|
| 13, 18 Balanced 1080p60 and three selectable presets | Start at 720p60. Offer five selectable profiles and automatic contingency. |
| 24, 25, 34 centred and expandable HUD | Q142–144 compact only, upper left by default, movable. No expansion action or prompt. |
| 3, 69 minimise to tray and X to tray | Q89–90 remember X choice and minimise to taskbar. Preserve tray support. |
| 4 shows technical metrics | Q98 keeps device, connection, duration, latency and source on the main panel. Move additional metrics into diagnostics. |
| 19 USB can lead to a Wi-Fi badge | Show actual transport. Never copy sample values as live data. |
| 23 recovery page | Q63 uses a blurred last frame, countdown and cancel. Hide imagery when access is lost. |
| 26 example background audio enabled | Off initially. Replace demo reconnect control with real state handling. |
| 24, 26 and 34 Desktop | Reuse the connection badge, gear and settings grid. Toolbar, pointer buttons, keys and recovery gestures are live extensions pending manual review. |
| 27–29 and 38 touch layout | Live video, extra controls, undo/redo, tools, profiles, local document picker and actual transport replace sample interactions. Keep the audited panel and action anchors. |
| 31 and 34 OS mock and tablet preview | Real system notifications, real tablet layout. Preserve rotation and locale across state changes. |

## AT-M1.1, AT-M1.2 and AT-M12.1

1. Use matching state, language, theme, data and logical dimensions. Crop only viewer chrome using tokens.json. Record density, OS scaling and font scale. Preserve the original reference and candidate separately.
2. In GitHub Actions compare aligned screenshots automatically. Report x, y, width and height delta for every reference anchor. Fail deviations above 2 logical px. Mask only recorded dynamic regions such as live video, changing codes or telemetry values. Preserve overlay geometry. Do not mask a missing control.
3. Manually compare typography, colours, borders, icons, alignment, navigation, states and readable labels. Show paired images and a difference image. Treat JPEG differences as review evidence. Exact palette approval requires original fills. Do not silently bless regenerated baselines.
4. Record frame, requirement, build SHA, evidence, expected exception, observed difference, owner and Pass/Fail/Pending in the [version report](../testing/REPORT.md). Require both manual and automated evidence before marking fidelity verified. Missing references stay pending.

## M9.1 live exceptions

Match the two panels and three card bounds of 2-18 and the shared 2-26 rows in English, European Portuguese and Brazilian Portuguese, in both themes. The live settings header replaces the demo brand strip. Applied status, retry and manual rate occupy the left rail. Paired FPS actions replace the single demo action on two cards. Keep the Desktop and editor entries of live settings. The Windows status and diagnostics show the applied encoder and rate. Live CPU warning, reduction reasons and unsupported modes need physical evidence. The authenticated stream has no reference for the complete set of state combinations.

## M10.2 live diagnostics

Measure the six Windows rows, status and bottom actions against 2-2135, shared with 2-9. Use live counters and corrective hints instead of static example warnings. Neutral rows use a dot. The header export controls, green marker, calibration suggestion and Android diagnostic content extend the reference. Compare the eight Android rows and two outer buttons against 2-26. Check all three locales and both themes. Physical timing, DPI and actual warning states need separate review.

## M10.1 live HUD

Measure the approved compact rectangle (14, 62, 228, 40) and gear on 2-24 and 2-34. The p95 label and unavailable values replace sample data. Keep left shoulder buttons at y=110 regardless of HUD visibility. The Desktop permission notice moves below the default HUD. Reuse the 2-26 grid and bottom actions for appearance settings. The placement gesture, warning, translated values and custom styles have no exact source frame. Review the measured default and the six language/theme variants separately from the static reference fixture.

## M9.2 live exceptions

Reuse the 2-8 row and action bounds for the Windows source panel and 2-26 rows for the Android selector. Retain the original simulated pages for baseline comparisons. The authorized list, host offer switch, pending status, source-loss state and monitor-only Desktop gating are live additions with no exact reference. The automated Android check excludes the optional paging button. Review translated text and real source names separately.
