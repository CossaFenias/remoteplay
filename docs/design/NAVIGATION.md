# Frame register and interaction map

[Prototype](https://www.figma.com/proto/yBGD617Nv4kcDBGaOYYEkw/RemptePlay-Prototype?node-id=2-13&p=f&scaling=min-zoom&content-scaling=fixed&page-id=0%3A1&starting-point-node-id=2%3A13&show-proto-sidebar=1) · [Offline viewer](gallery.html) · [Visual checks](VISUAL_ACCEPTANCE.md)

46 reference captures, 42 distinct node IDs. Read a bare number as node 2-number. Suffixes identify local variants of the same node. Arrows record observed routes. Actions described as shown or offered are visible affordances whose destinations were not independently verified. Some entry labels describe the observed state rather than a click. The viewer provides no authoritative list of unpublished or disconnected frames.

| Evidence | Screen | Entry | Exits and variants |
|---|---|---|---|
| [2-3](references/windows/2-3.jpg) | Waiting for connection | Start server, launch or renew | Wi-Fi/USB → 4, controls → 74, diagnostics → 9, PT → 11, tray or X → 69. Expiry → 10. |
| [2-4](references/windows/2-4.jpg) | Wi-Fi connected | 3 Preview Wi-Fi | Controls → 8, end → 70. Two-column metrics and full-width destructive action. |
| [2-4-usb](references/windows/2-4-usb.jpg) | USB connected | 3 Preview USB | Same node as Wi-Fi. Diagnostics → 2135, minimise → 5. |
| [2-5](references/windows/2-5.jpg) | Active tray | 4 minimise | Open, Disconnect, Exit → 6. Green session line. |
| [2-6](references/windows/2-6.jpg) | Exit active | 5 Exit completely | Warns that the server and session stop. Cancel and Exit shown. |
| [2-7](references/windows/2-7.jpg) | Server stopped | 71 Exit completely | Launch server → 3. Grey status, no session. |
| [2-8](references/windows/2-8.jpg) | Live controls | 4 Session controls | Change monitor and audio in place. Set manual → 72. End → 70. |
| [2-9](references/windows/2-9.jpg) | Idle diagnostics | 3 Diagnostics | Six stacked warnings. Back to pairing → 3. |
| [2-10](references/windows/2-10.jpg) | Pairing expired | Idle pairing expired | Generate new QR & PIN → 3. Amber strip. |
| [2-11](references/windows/2-11.jpg) | Windows PT-BR | 3 PT-BR | Translated pairing view. High contrast → 12. |
| [2-12](references/windows/2-12.jpg) | Windows high contrast | 11 contrast | Brighter boundaries. Minimise → 69. |
| [2-69](references/windows/2-69.jpg) | Idle tray | 3 X or minimise | Open window → 3, disconnect disabled, Exit → 71. |
| [2-70](references/windows/2-70.jpg) | End session | 8 or 72 End session | Confirm → 3. Server remains available. Cancel visible. |
| [2-71](references/windows/2-71.jpg) | Exit idle | 69 Exit completely | Confirm → 7. Warns pairing will stop. |
| [2-72](references/windows/2-72.jpg) | Manual bitrate in an active session | 8 Set manual | Cursor toggles in place. End → 70. Auto option and sample scale shown. |
| [2-74](references/windows/2-74.jpg) | Idle controls | 3 Session controls | Four defaults, no End session. Change bitrate in place. Done → 3. |
| [2-2135](references/windows/2-2135.jpg) | Live diagnostics | 4 Diagnostics | Back to session → 4. Same warning stack as 9 with active status. |
| [2-13](references/android/2-13.jpg) | Connect to your PC | Android Connect or 30 Disconnect | QR → 14, PIN → 16, hosts → 17, quality → 18, PT → 35, tablet → 33. |
| [2-14](references/android/2-14.jpg) | Camera access | 13 QR or 20 Wi-Fi | While using app → 15. Deny → 13. |
| [2-15](references/android/2-15.jpg) | Scan the host QR | 14 Allow | Demo QR → 19, expired example → 22. |
| [2-16](references/android/2-16.jpg) | Enter USB PIN | 13 Enter PIN | Six empty slots, keypad 3 × 4. Sample → 37. |
| [2-37](references/android/2-37.jpg) | PIN filled | 16 Use sample PIN | Connect → 19 USB. Clear and Cancel shown. |
| [2-17](references/android/2-17.jpg) | Saved hosts | 13 Saved hosts | Connect → 19. Alternative USB row offers PIN entry. |
| [2-18](references/android/2-18.jpg) | Choose stream quality | 13 Stream quality | Balanced selected. Performance or Back → 13. |
| [2-19](references/android/2-19.jpg) | Connecting over Wi-Fi | 15 Use demo QR | Start → 24, authentication → 20, busy → 21. Cancel and expired actions shown. |
| [2-19-usb](references/android/2-19-usb.jpg) | Connecting over ADB | 37 Connect | Start → 24. Wi-Fi badge on the next demo screen is inconsistent. |
| [2-20](references/android/2-20.jpg) | Authentication failed | 19 authentication outcome | Re-enter PIN → 16, Wi-Fi → 14. |
| [2-21](references/android/2-21.jpg) | Host busy | 19 Host busy | Retry → 19. Saved host action shown. |
| [2-22](references/android/2-22.jpg) | Pairing expired | 15 Expired code demo | Two recovery actions shown for QR and new PIN. |
| [2-23](references/android/2-23.jpg) | Reconnecting | 26 Reconnect demo | Resume → 24, return to pairing offered. |
| [2-24](references/android/2-24.jpg) | Active phone stream | 19 Start | Metrics → 25, gear → 26, display icon → 31. |
| [2-24-hidden](references/android/2-24-hidden.jpg) | Hidden HUD | 23 Resume after hiding HUD | Display → 31. Other overlay controls remain visible. |
| [2-25](references/android/2-25.jpg) | Expanded HUD | 24 or 34 metrics | Gear → 26. Five values. Reference only under Q143. |
| [2-26](references/android/2-26.jpg) | Session settings | 24 or 25 gear | Full page. Stick mode or editor → 27, help → 32, reconnect → 23. Back to stream shown. |
| [2-26-alt](references/android/2-26-alt.jpg) | Changed settings | 26 Change rows | Reduced 720p30, manual 12 Mb/s, monitor 2, HUD hidden, Bluetooth 40%, background off. |
| [2-27](references/android/2-27.jpg) | Touch layout editor | 26 Edit touch layout | Size or Floating → 28. Import and Export → 29. Reset on original stays here. |
| [2-28](references/android/2-28.jpg) | Adjusted layout | 27 size or 29 sample | 118%, 45%, Floating. Save → 38. |
| [2-29](references/android/2-29.jpg) | Import or export | 27 Import or Export | Use sample preset → 28. Preview export → 38. |
| [2-38](references/android/2-38.jpg) | Layout saved | 28 Save or 29 Preview export | Green confirmation over stream. Gear → 26. |
| [2-30](references/android/2-30.jpg) | Disconnect confirmation | 31 Disconnect | Disconnect → 13. Keep streaming offered. Dimmed backdrop. |
| [2-31](references/android/2-31.jpg) | Background notification | 24 display icon | Disconnect → 30. Resume offered. Simulated notification shade. |
| [2-32](references/android/2-32.jpg) | Privacy and offline help | 26 Privacy | Back to settings → 26. |
| [2-35](references/android/2-35.jpg) | Android PT-BR | 13 PT-BR | High contrast → 36. English return offered. |
| [2-36](references/android/2-36.jpg) | Android high contrast | 35 Alto contraste | Tablet → 33. Contrast variant uses English. |
| [2-33](references/tablet/2-33.jpg) | Connect on tablet | 13 or 36 Tablet preview | Preview tablet stream → 19. Phone preview shown. |
| [2-34](references/tablet/2-34.jpg) | Tablet stream | 19 Start after 33 | HUD → 25, which uses phone dimensions in the demonstration. |

## Android demo additions and returns

The table above records the viewer. These changes belong to the internal [Compose build](../decisions/M1.2.md). The app uses no real camera, host, pairing key, consent prompt or system notification.

| Entry | Destination and action | Return |
|---|---|---|
| First launch | Six offline guide steps for Windows setup, Wi-Fi QR, USB, touch, layout and diagnostics | Skip, Back or Done opens 2-13 or 2-33 |
| Home logo, prototype badge or preferences heading | Language, theme, contrast, optional video double tap, summary, Desktop/Gamepad, data and guide | Back restores home |
| Data | Clear last-host shortcut or history independently | Back restores preferences |
| Recent PC shortcut | 2-19 on explicit tap | Cancel → home |
| 2-19 Start with summary enabled | Show PC, route, simulated latency, profile, monitor, audio, layout and mode | Back → 2-19, skip or start → video |
| 2-16 | Incomplete PIN stays in place, wrong six digits → 2-20, sample → 2-37 | Clear or cancel |
| 2-24, 2-34 and 2-38 | Compact HUD under the upper-left controls, no expansion. Transport follows the selected route. Tap transport to switch mode. | Gear, Back, Options or enabled double tap → 2-26 |
| 2-26 | Change values in place. Background audio initially off. Explicit Disconnect → 2-30 | Back → video, cancellation keeps the session |
| 2-27 | Drag the cross, each stick or the face cluster. Tap the preview badge for Xbox or PlayStation. Size and opacity sliders edit the draft. | Cancel → 2-26, save → 2-38 |
| 2-29 | Import and export are simulated. Sample applies the adjusted draft. | Back restores editor |
| 2-23 | Thirty-second countdown on the reference recovery page | Cancel or expiry → home. Resume → video |
| 2-31 | Notification preview only | Resume → video, disconnect → 2-30 |

## M8.1 live Desktop

Use 2-24 or 2-34 transport badge to switch modes when enabled. In 2-26 switch directly with the mode row or open input options for touchpad, absolute mapping, image fit, shortcut, restoration, idle behaviour, hiding and touch lock. Desktop keys and text open from the stream toolbar. Back restores the settings menu from hidden controls, locked controls or a keyboard. These live extensions use the [M8.1 policy](../decisions/M8.1.md).

## M7.1 live editor

In a live session, the settings editor row opens 2-27. Tap a part to select individual opacity, tap the opacity label to switch scope, and drag a corner or pinch to resize. The badge switches skin. Tools provides a selector for hidden controls. Profiles opens a named draft with optional game association. Cancel discards the draft. Save activates it and returns to the stream with the 2-38 notice. Import and Export lead to 2-29 and the system picker. A valid import opens a new draft. A cancelled picker leaves the draft intact. See the [editor decision](../decisions/M7.1.md).

2-25 is a comparison-only exception under Q143. High contrast preserves language. The M1.2 prototype remains simulated. Check the live milestones for implementation status.

## Windows demo additions and returns

The 17 Windows rows above remain the Figma observations. The following actions are internal prototype extensions without separate source frames.

| Action | Outcome | Return |
|---|---|---|
| Click the monitor/play mark or press F1 | Preferences with language, theme, contrast and simulated Wi-Fi approval | Done or Escape restores the previous screen |
| F2, F3, F4 | Toggle theme, cycle EN / PT-PT / PT-BR, toggle contrast | Keep current page and preserve locale |
| Footer language link | Quick switch between English and PT-BR | Use Preferences for PT-PT |
| F5, expiry chip or 120 seconds at idle | 2-10 | Generate new credentials → 2-3 |
| F6 or Wi-Fi request in Preferences while waiting | Simulated permission and optional trust, no storage | Allow → 2-4, Deny → previous screen |
| Manual bitrate in an active session | Click, drag or use the left and right arrows to adjust the sample value from 8 to 24 Mb/s | Auto hides the sample scale |
| Cancel on 2-6, 2-70 or 2-71 | Restore the initiating controls, connection or tray | Escape performs the same return |
| F10 or Exit in Preferences | Close the prototype process | Distinct from the simulated server exit to 2-7 |

The stateful player can carry changes across previews. Compare by key and visible data, not node ID alone. Tablet preview goes through a phone-sized handshake. After USB the sample can show a Wi-Fi badge. Production follows the actual connection and viewport.

## M9.1 live video

The first 2-26 row opens the [2-18](references/android/2-18.jpg) card grid inside the running session. Back restores settings and the bottom action restores video. Performance and Balanced split their action into separate frame rates. Quality offers 60 FPS. The left panel shows applied mode, codec, target rate, reduction reason, rate controls and decoder retry. Guest access is read-only. The 2-24 badge follows applied quality. The offline walkthrough retains its three original actions.

## M10.2 live diagnostics

Windows Diagnostics uses the [2-9](references/windows/2-9.jpg) and [2-2135](references/windows/2-2135.jpg) six-row layout, with TXT and JSON actions above. The first bottom button opens session controls when connected. The second returns to pairing or the session. A received test tap briefly draws a green border and central disc over the server window.

Android shows the preflight suggestion before Play. From the gear select Diagnostics above the left column of [2-26](references/android/2-26.jpg). Run full test, tap the third right row while watching the PC, export or return to playback. The sample bars appear only on the separate diagnostics page.

## M10.1 live HUD

On [phone](references/android/2-24.jpg) and [tablet](references/tablet/2-34.jpg) the compact panel has no touch action during play. Open the gear and choose the fourth left row of [settings](references/android/2-26.jpg). The first row toggles visibility, the second enters placement. Drag anywhere in placement, then use Done or Back to return. Other rows cycle display preferences. Reset restores all HUD defaults. The layout editor returns to the first bottom button.

## M9.2 live source controls

From the live Windows session open Source or use the monitor tray action. The [2-8](references/windows/2-8.jpg) layout cycles the candidate in the first row. The next rows offer it to the authorized phone, disclose system audio and set cursor capture. Done selects the candidate. Controls returns without selecting it. Offers and cursor changes apply immediately.

The third left [2-26](references/android/2-26.jpg) row opens a second grid with up to four authorized choices per page and the selection status, framing, audio scope and permission on the right. Input options contain the Desktop switch. Back returns to settings. Source loss opens a blank state with a settings action. No gesture zoom.
