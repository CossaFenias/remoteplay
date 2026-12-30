# Asset inventory

The viewer exposed no verified product SVG or font export. Keep the original files pending acquisition. Never treat viewer chrome, a JPEG trace or arbitrary icons as original artwork.

| Slot | Reference | Required output |
|---|---|---|
| Logo | Windows 3, Android 13, tablet 33 | Original monitor/play SVG and verified variants for ICO, tray, Android launcher and splash |
| Pairing | 13–18 | QR corners, USB, save, sliders, shield, camera and back arrow |
| Status | 20–23 | Alert triangle, clock and connection indicators |
| Session | 24, 26–28 | Display, gear, directional cross, stick rings, shoulders and action glyphs |

## Provisional M1.1 derivatives

The visible monitor/play silhouette is represented by [dark](../../../assets/icons/monitor-play.svg) and [light](../../../assets/icons/monitor-play-light.svg) hand-authored substitutes. The minimise and external-arrow strokes are local SVGs because the first Windows font omitted those glyphs. The [synthetic pairing pattern](../../../apps/windows/ui/demo-code.svg) is a non-authenticating demo illustration. No viewer icon or original capture is a runtime resource.

The hosted [icon encoder](../../../scripts/brand_assets.py) produces a multi-size Windows ICO for the app and each tray state in dark and light modes. These are review assets. Android [adaptive icon](../../../assets/icons/android/mipmap-anydpi-v26/remoteplay.xml), [vector foreground](../../../assets/icons/android/drawable/remoteplay_mark.xml), [splash](../../../assets/icons/android/drawable/remoteplay_splash.xml) and day/night colours are staged outside the Android package for M1.2. Verify Android fallbacks, masks, splash sizing and original artwork before packaging.

The [Android demonstration](../../decisions/M1.2.md) uses the mark and splash templates, local line symbols and an original [mountain road illustration](../../../apps/android/app/src/demo/java/com/cossa/remoteplay/Landscape.kt). The illustration occupies the media slot and is deliberately distinct from the original photograph. No frame content is distributed as artwork.

Place verified source originals under icons/ and logos/ with provenance. Keep runtime derivatives in the project asset tree. Label any substitute, rationale and comparison in the review.
