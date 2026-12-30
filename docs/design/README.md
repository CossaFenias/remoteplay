# Design reference and component catalogue

Use the [Figma prototype](https://www.figma.com/proto/yBGD617Nv4kcDBGaOYYEkw/RemptePlay-Prototype?node-id=2-13&p=f&scaling=min-zoom&content-scaling=fixed&page-id=0%3A1&starting-point-node-id=2%3A13&show-proto-sidebar=1) and [interface prompt](../prompts/00_figma.md). Match the reference palette exactly for the original theme. Derive light and high-contrast variants separately. Do not invent exact values for unmeasured tokens.

| Family | Reusable elements | Review |
|---|---|---|
| Foundations | Colour roles, font styles, spacing, radii, borders | Extract values at reference scale and document density mapping. |
| Navigation | Title bar, back action, host cards, tabs, session panels | Verify focus, navigation, return and disabled states. |
| Controls | Buttons, fields, PIN, sliders, switches, dialogs | Check touch targets, keyboard navigation, localisation and errors. |
| Feedback | Tray icons, status chips, warnings, notifications, compact HUD | Verify hidden and interrupted states. |
| Gamepad | Two skins, stick bases, triggers, editor handles | Verify fixed and floating placement, opacity and simultaneous touches. |

The [Windows catalogue](COMPONENTS.md) and [17 comparisons](../testing/M1.1.md) cover the first Slint implementation. See [asset provenance](assets/README.md) for the substitutes awaiting original exports.

See [the Android comparison](../testing/M1.2.md) for 27 phone frames, two tablet frames, product exceptions and additional portrait checks.

## Reference inventory

The [M0.0 audit](AUDIT.md) covers 46 captures from 42 distinct nodes. Open the [offline gallery](gallery.html), [navigation register](NAVIGATION.md), [design system](DESIGN_SYSTEM.md), [tokens](tokens.json) and [acceptance rules](VISUAL_ACCEPTANCE.md). Verify remaining interactions against Figma before claiming fidelity. Reuse catalogue patterns for new states and identify them in the review.

Retain the original RemotePlay-RS logo. Prepare SVG, Windows ICO, tray state icons, adaptive Android icons, API 21-compatible launcher assets, splash logo and theme variants in M1. Keep Server and Client as product suffixes and preserve the prototype header treatment.

Compare screenshots manually and automatically. Report per-element geometry differences above 2 logical pixels, colours, typography, spacing, icons, border details and state transitions. Exclude the Figma viewer chrome.
