# Geometry and spacing

[Token rectangles](tokens.json) use local x, y, width, height with the top-left of the application as origin. All coordinates below are rendered pixel measurements, subject to edge antialiasing.

| Frame | Anchors |
|---|---|
| 3 | 14 px outer card inset. Status starts at y56. QR card y158, PIN y296, controls y382, preview y422, footer rule y468. Action columns 160 + 12 + 160. |
| 4 | Metrics panel x14 y164, 332 × 110. Two actions y352 and destructive row y413. |
| 8, 74 | Rows start at y158, 211, 264, 317. Width 332, height 45. Done at y418. |
| 9, 2135 | Six warnings starting at y150, 40 high, 4 gap. Actions at y423. |
| 13 | Outer inset 24, header rule y59, cards y171, gaps 12, footer rule y349. Inner inset 14, QR action 243 × 44. |
| 14–23 | Left rail x24 width 256, right panel x294 width 522. Top y76, height 261. USB field 230 × 62 and keypad 3 × 4. |
| 26 | Back 40 × 40 at x24 y19. Rule y71. Two 388 px columns, 16 gap. Rows 44 high at 49 pitch. Bottom actions y326. |
| 27–28 | Preview width 486, adjustment panel 288, gap 18. Bottom controls y345. Save aligned right. |
| 30 | Dialog 412 × 215 centred on dimmed media. Two 44 px actions. |
| 33 | Same 24 inset, card widths 329, 329, 270 with 12 gaps. Footer rule y509. |

Card radius around 10 and button radius around 7 are estimates. Most standard outlines appear one pixel wide. Verify corners and selected outlines independently from content bounds.
