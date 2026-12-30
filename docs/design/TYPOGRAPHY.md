# Typography

The [Windows demo](../decisions/M1.1.md) embeds Inter 4.1 provisionally. See the [comparison report](../testing/M1.1.md) for the observed fit and the remaining differences.

The player shows a proportional sans serif. Font family, exact weights, tracking and line heights are unverified. Use the following estimated sizes for initial fitting only. All values refer to reference pixels at the captured scale.

| Role | Windows | Phone | Tablet | Appearance |
|---|---|---|---|---|
| Page title | 22–24 | 32 | 38 | Bold, sentence case |
| Section heading | 16–20 | 22–24 | 22–24 | Bold |
| Body | 11–12 | 13–14 | 14 | Regular |
| Action | 11–12 | 12–13 | 12–13 | Medium or semibold |
| Eyebrow | 8–10 | 10–11 | 10–11 | Uppercase, spaced |
| HUD | — | 8 label, 13 value | 8 label, 13 value | Compact labels, bold values |

Fit “Connect to your PC” and “Conectar ao computador” on one line in 13 and 35. Preserve the two-line left heading in 17 and 20. Compare number alignment, ascenders and line breaks at 100% scale. The Windows PIN groups six digits in two triples. Android 37 presents six contiguous digits. Test PT-PT separately as a product extension.
