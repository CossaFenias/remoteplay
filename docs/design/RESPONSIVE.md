# Responsive layout contract

| Surface | Captured content | Offset in 1280 × 720 | Adaptation |
|---|---|---|---|
| Windows | 360 × 520 | 460, 100 | Preserve compact starting size, footer anchor and reading order when resized. |
| Android phone | 840 × 400 | 340, 184 | Full-width pairing grid and safe edge controls in landscape. |
| Android tablet | 1000 × 560 | 260, 104 | Wider cards and deeper gaps above the fold. Dedicated stream preview action in demo. |

The M1.2 demo switches to the tablet layout at 600 dp smallest width. Home stacks the three cards in portrait. Pairing places the explanation above the actions. Large fonts allow the menus to scroll. The video layer spans the window and its controls use safe drawing insets. See [the decision record](../decisions/M1.2.md).

Compare 13 with 33 and 24 with 34. The HUD stays 228 × 40 while the D-pad grows from 86 to 108. Use separate layouts instead of uniform scaling. Recompute stick zones on rotation, keep video edge-to-edge and controls inside safe insets. The approved portrait menu, light theme and intermediate widths lack direct references. Define breakpoints by measured content fit, document decisions and test increased font scale. Do not hardcode the browser offsets into the application.
