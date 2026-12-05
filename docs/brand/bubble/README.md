# Kalil bubble (1.9.3 brand, replaces the aperture mark D-65 when 013 ships)

The owner chose concept **B1** (face + lifted) on 2026-12-05 from ChatGPT Image boards (`concept-b1-chatgpt.png`).
The architect redrew it as clean geometry from the construction sheet (`construction-sheet-chatgpt.png`).

**Idea:** a soft cream bubble that floats just above its shadow: light without saying it. Kind face, glows at night.
Name stays „קליל“ / "Kalil"; tagline „קליל. ושבע.“ / "Light. And full."

| Element | Value (fractions of the bubble diameter D) |
|---|---|
| Colours | ink `#0F3B30`, cream surface `#F4EFE3`, mint `#9BE3C3`, bubble `#F4E2C4`, highlight `#FFFBF2`, night glow `#FFF2B8` |
| Eyes | Ø 12 %, centres 36 % apart, at 48 % from the top |
| Smile | 20 % wide, stroke 6 %, at 56 % from the top |
| Highlight | 28 × 18 %, 10 %/10 % from the top-left, rotated −32° |
| Float | gap 12 %; shadow ellipse 52 × 12 %, ink at 14 % |
| Icon | 108 canvas, D = 46, bubble + shadow centred inside the 66 dp safe circle; no sparkle ticks in the icon |

**Rules:** one bubble per screen at most; never next to calorie or weight numbers (it never reacts to a number);
never on medication screens (P13); no sad or angry face exists; on light surfaces the bubble has a 1 dp ink outline
at 12 % (cream on cream disappears). Reduce-motion turns every animation off.

**Files:** `build_bubble.py` (edit numbers here, re-run; never hand-edit SVGs), `icon-background.svg`,
`icon-foreground.svg`, `icon-full.svg`, `icon-dark.svg`, `icon-monochrome.svg`, `ic-stat.svg`, `splash-icon.svg`,
`mood-*.svg` (hello, logging, nicejob, nudge, empty, closed, glow, sleep, welcome, thinking, oops, safe).
