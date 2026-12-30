# Component anatomy

| Family | Reference | Rules |
|---|---|---|
| Brand and frame | 3, 13 | Outlined monitor/play square, product name and small uppercase platform. Windows has custom window actions. Phone has Back or demo badge. |
| Pairing | 3, 13, 14–18, 37 | Highlight Wi-Fi with thin blue border and filled action. Keep USB secondary. Right preferences column stacks two actions. Split subsequent screens into explanation and action panels. |
| Profile list | 18 | Title, bandwidth note and selection action share each row. Selected state changes outline and action together. |
| Progress and errors | 19–23 | Put route and profile above a thin progress bar. On failure retain the rail, replace the body with severity, guidance and recovery actions. |
| Server controls | 8, 72, 74 | Four setting rows. Active state has two bottom actions, idle state has one. Manual bitrate reveals scale. |
| Diagnostics | 9, 2135 | Icon, short heading and secondary explanation per warning. Return destination reflects session state. |
| Tray and confirmation | 5, 6, 69–71 | Idle disconnect unavailable. Preserve separate actions for ending the session and stopping the server. Keep Cancel first. |
| Gamepad | 24, 34 | L1/L2 and R2/R1 along upper edges. Left cross, two sticks, bottom centre Options, coloured triangle, square, circle and cross. Phone action circles about 42 px, tablet about 52. Xbox is a product extension. |
| Settings | 26 | Full-screen dark panel, two columns of four settings, four bottom actions. Avoid a generic bottom sheet. |
| Editor | 27–29, 38 | Preview left, size and opacity sliders plus Fixed/Floating right. Initial 100% and 65%. Adjusted 118% and 45%. Cancel, Reset, Import, Export left and Save right. Green confirmation above media. |
| Other session states | 30–32 | Darkened disconnect dialog, simulated Android notification, side-by-side privacy and local help panels. |

## Android implementation · M1.2

| Component | Contract and states |
|---|---|
| [Board](../../apps/android/app/src/demo/java/com/cossa/remoteplay/Board.kt) | Shared text, panel, action, local line icon, focusable target and portrait section transforms. Colour roles use central measurements, with estimated light and contrast variants. |
| [Pairing](../../apps/android/app/src/demo/java/com/cossa/remoteplay/Pairing.kt) | Brand, footer, pairing cards, status rail, scanner, custom PIN pad, profiles, handshake and recovery. |
| [Extras](../../apps/android/app/src/demo/java/com/cossa/remoteplay/Extras.kt) | Offline guide, preferences, last-host data and session summary. These are extensions without direct Figma frames. |
| [Settings](../../apps/android/app/src/demo/java/com/cossa/remoteplay/Settings.kt) | Full page, two columns, editable preview, sliders, style switch, sample transfer and local help. |
| [Stream](../../apps/android/app/src/demo/java/com/cossa/remoteplay/Stream.kt) | Phone and tablet overlays, compact metrics, two controller styles, saved toast, shade and disconnect confirmation. The media layer is an original illustration. |
| [Words](../../assets/translations/android/Words.kt) | English, PT-PT and PT-BR variants. English and dark on first launch. Locale stays independent of contrast. |

## Windows implementation · M1.1

| Component | Contract and states |
|---|---|
| [Ink, Label, Note](../../apps/windows/ui/widgets.slint) | Semantic type and colour roles shared across window states. English and dark are initial. Light mode is a proposal. Increased contrast strengthens text, footer line and link outlines. |
| Card, Setting, Warning | One-pixel edges and compact radii. Setting exposes a named value and change action. Warning stacks two lines with amber or rose severity. |
| Action | Secondary, primary, link, danger, disabled and outlined variants. Keyboard focus uses the accent outline. Space or Enter activates the focused control. Hover and press interpolate the overlay for 90 ms. |
| Mark, Dot | Provisional monitor/play SVG in two themes and a status marker. See [asset register](assets/README.md). |
| [Server](../../apps/windows/ui/server.slint) | Shared custom title bar, status strip and bottom row. Cards expand horizontally from the minimum size. Added height separates groups and keeps the footer at the bottom. |
| [Words](../../assets/translations/windows.slint) | English, PT-PT and PT-BR strings including warnings, confirmations and demo labels. Session data is isolated from production. |

Use actual platform permission and notification surfaces in production. Keep sample hosts, QR, PIN, diagnostics, background pictures and simulation controls confined to documentation or internal test fixtures.
