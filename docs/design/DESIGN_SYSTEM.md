# Rendered design system · M0.0

The two player flows are Windows · Start server and Android · Connect. The [inventory](NAVIGATION.md) distinguishes Windows, phone and tablet. The [viewer](gallery.html) clips each unmodified JPEG to its application rectangle at native size. Use the left or right button to compare variants. No network is needed.

## Source hierarchy

1. Product requirements define behaviour and approved differences. Use [exceptions](VISUAL_ACCEPTANCE.md) to keep those differences explicit.
2. For represented screens use the observed frame, layout and interaction. Verify precise layer values against design exports when available.
3. For an unrepresented state reuse a documented component. Label any new treatment as a proposal. Do not claim Figma approval for it.
4. Maintain [tokens.json](tokens.json) as the shared input to Slint and Compose resource generation. Use semantic role names, retain provenance and version any corrections. Keep JPEG measurements separate from estimates. Do not substitute stock Material or platform styling for observed controls.

## Evidence boundaries

The published viewer rendered the product as a canvas. It did not expose a reliable product typography inspector, source SVGs, editable layers or animation curves. Viewer chrome and its resources are excluded. The measurements below apply to these renderings. They do not establish exact source HEX, font names or design-layer sizes. Hidden or unlinked screens and untested interactions remain outside verified coverage. [AT-M1.1](../testing/M1.1.md) records Windows implementation screenshots. [AT-M1.2](../testing/M1.2.md) covers the Android demo.

See [colours](COLORS.md), [type](TYPOGRAPHY.md), [spacing](SPACING.md), [components](COMPONENTS.md), [responsive layouts](RESPONSIVE.md), [motion](ANIMATIONS.md) and [asset inventory](assets/README.md).
