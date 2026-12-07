# Kalil bubble (the brand since 1.9.3; replaced the aperture mark D-65, now in `docs/brand/archive/`)

## In the app (1.9.3)
- **The real path to the app:** `android/scripts/export_bubble.py` reads the approved ChatGPT files below (never edited)
  and writes every launcher layer, the alpha's slate background, `ic_stat_kalil` / `ic_stat_plain`, the blink frame and
  22 bubble WebPs (480 px); `android/scripts/export_bubble.lock.json` pins the bytes. `build_bubble.py` and the SVGs
  are a fallback only.
- **Not exported (A-29):** `companions/25.png`, `companions/30.png`, `moods/draft_05`, `moods/draft_07`; there is no
  REMINDERS kind. BREAK reuses the sleepy art (A-21).
- **The outline** below is drawn in `KalilBubble` from the picture's own edge (DS-2), never baked into the art.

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

## Approved ChatGPT assets (2026-12-05)
The owner chose ChatGPT art for every bubble asset; the SVGs above are a fallback only.
- `chatgpt/icon-monochrome.png`: themed-icon layer, 1024², black + alpha, circle r = 0.294 W (inside the 0.3056 safe zone). Two eyes and a smile cut out, nothing else.
- `chatgpt/ic-stat.png`: notification icon, white + alpha. The ChatGPT original is cropped so the circle fills the 22/24 dp live area, which makes the face readable at 24 px.
- `chatgpt/icon-background.png`: adaptive background, an ink gradient from #1E5A4A (top) to #0F3B30 (bottom).
- `chatgpt/icon-foreground.png` and `icon-foreground-blink.png`: the ChatGPT #1 and #17 artwork with two local fixes. Each is scaled to 84%, so the circle r = 0.26 W leaves room inside the launcher mask. The grey floor shadow is re-tinted to dark ink, because a light shadow on the dark background read as a glow. The two frames are position-identical and can be swapped for the splash blink.
- `chatgpt/moods/draft_*.png`: ten mood drafts (ChatGPT numbering, not the prompt numbers). Their geometry is consistent; they still need the 6% safe-zone scale-down when exported.
- `chatgpt/companions/14.png`, `16.png`, `18.png` … `31.png`: approved 2026-12-05. These are the per-area companions with props at about 40% of the bubble, readable at 72 px. 14 "thinking" looks up, with thought dots. The bubble position varies by up to about 2% between files; that is fine because each companion appears on its own screen.
