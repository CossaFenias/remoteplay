# M0.0 · RemotePlay-RS visual audit

**Status — recorded baseline for the observed prototype. [Windows comparison](../testing/M1.1.md) is available. [Phone and tablet comparisons](../testing/M1.2.md) are available. Source-layer verification remains pending.**

[Offline gallery](gallery.html) · [Frame register](NAVIGATION.md) · [Design system](DESIGN_SYSTEM.md) · [Product exceptions](VISUAL_ACCEPTANCE.md) · [Source prototype](https://www.figma.com/proto/yBGD617Nv4kcDBGaOYYEkw/RemptePlay-Prototype?node-id=2-13&p=f&scaling=min-zoom&content-scaling=fixed&page-id=0%3A1&starting-point-node-id=2%3A13&show-proto-sidebar=1)

## Scope and method

Inspected the Windows · Start server and Android · Connect flows through the published player. Followed interactive controls, compared the rendered outcome with the node identifier and retained significant variants. Kept unmodified browser captures and excluded viewer chrome in the gallery through viewport clipping. Each file has a [SHA-256 manifest entry](manifest.json). These are visual QA fixtures only. Never ship screenshots, sample addresses, codes or background media as product assets.

| Platform | Captures | Distinct nodes | Entry | Critical review |
|---|---:|---:|---|---|
| Windows | 17 | 16 | [Waiting](references/windows/2-3.jpg) | Idle vs active controls, diagnostics, expiry, tray and separate exit confirmations |
| Phone | 27 | 24 | [Connect](references/android/2-13.jpg) | QR and USB, recovery, settings, HUD, editor, notification and disconnect |
| Tablet | 2 | 2 | [Connect](references/tablet/2-33.jpg) | Wider grid and [stream](references/tablet/2-34.jpg) with larger input targets |

## Findings that change implementation

1. Session settings occupy the whole phone frame. The touch editor separates a 486 px preview and 288 px controls panel. A floating menu would change both workflows.
2. The display icon in the streaming view opens the background notification simulation. Source selection is a settings row. Do not infer an action from the glyph alone.
3. Four node IDs have two saved variants each. Windows 2-4 and Android 2-19 vary by transport, 2-24 by HUD visibility, 2-26 by settings. Include variant keys in screenshot tests.
4. In the player, a USB handshake can end on a Wi-Fi-labelled stream, a tablet HUD can jump to phone size and contrast selection can reset language. These are prototype inconsistencies. Preserve actual runtime state.
5. Product choices supersede demo defaults where documented. The [exception table](VISUAL_ACCEPTANCE.md) separates these changes from visual defects.

## AT-M0.0

Verified 46 distinct JPEG hashes, 1280 × 720 capture dimensions, platform-specific crops and ten sampled RGB values. The [navigation register](NAVIGATION.md) links evidence and distinguishes exercised paths from visible alternatives. The published viewer did not provide a complete design-layer inventory. Source vectors, exact fonts, authoring colours, original motion settings and any unreachable states remain unverified. To close these gaps obtain inspectable design access or original exports and compare against the existing evidence. Keep estimates labelled until confirmed.

M1.1 supplies Slint captures and differences. M1.2 supplies Compose captures and manual review. This audit alone does not certify application fidelity.
