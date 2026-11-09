# Design System v2 — Delta for 002

**Merged into `docs/design-system.md` (Part A) by T201 on 2026-11-08** — that file is now the
binding source; this delta is kept for history. Visual reference (approved 2026-11-08):
https://claude.ai/artifact/B85XBbDGqU3ub3ef6En9dw

## A. Themes (FR-D04)

| Theme | Seed / primary (light) | Light surface | Dark surface | Character |
|---|---|---|---|---|
| **Kalil** (default) | `#2F8F6B` / buttons & text `#23704F` | `#F6F9F7` | `#101513` | brand green |
| **Forest** | `#4F6B2A` (moss) | `#F6F8F2` | `#12160E` | earthy, distinct from Kalil |
| **Ocean** | `#0F6E73` (teal) | `#F4F9F9` | `#0E1717` | cool, distinct from water blue |
| **Sunset** | `#8E3B6A` (plum dusk) | `#FBF6F9` | `#171015` | warm, distinct from calories/Claude |
| **Mono** | `#4A4F55` | `#F6F7F8` | `#121417` | neutral |

- Schemes generated per theme × light/dark × contrast (standard/medium/high) with
  material-color-utilities (script from P0-10); committed as code.
- Mode: System (default) / Light / Dark. Contrast: follow system (API 34+) or override.
- **Data colors are fixed, not harmonized.** Distinctness test (FR-D04): CIEDE2000 ΔE ≥ 12
  between every pair of data colors and between each data color and the theme primary, in
  every scheme. If a seed fails, adjust the seed, never the data colors.
  Known exceptions: calories/claude, protein/fasting, carbs/water and water/fasting are held at ΔE ≥ 7.5
  and never share one chart (`ThemeQualityTest.KNOWN_CLOSE`; see `docs/design-system.md` Part A §A).

## B. Data colors — v2 "strong" tones for light theme
Graphics must reach ≥ 3:1 against the card surface (WCAG 1.4.11).

| Metric | Light (v2) | Dark | Track (light) |
|---|---|---|---|
| Calories | `#C8742A` | `#F2A766` | `#F3E4D6` |
| Protein | `#7A5AF8` | `#A48BFF` | `#ECE6FE` |
| Carbs | `#2B86B3` | `#74C3E6` | `#DDEEF6` |
| Fat | `#A87E00` | `#F0C64A` | `#F6EDCF` |
| Water | `#2E86DE` (fill) / `#1F63A8` (buttons, text) | `#62A8F0` | `#E1EEFB` |
| Fasting | `#4C5FD5` | `#8291F0` | `#E3E6FA` |
| Movement | `#E35D6A` (shapes only) / `#A3303E` (icon/text) | `#F08A94` | `#FBE1E4` |
| Claude | `#C46A43` | `#E39470` | — |

- Text on data-colored buttons must be AA (e.g., white on `#1F63A8` = 6.2:1). White on
  `#2E86DE` (3.8:1) or `#E35D6A` (3.5:1) is **not allowed** for text.
- "Planned" or "pending" states never use red/coral text; coral is for the icon only.

## C. Motion tokens (FR-D02)

| Token | Spec | Use |
|---|---|---|
| `spatial.fast` | spring damping 0.6, stiffness 800 | press feedback |
| `spatial.default` | spring 0.8 / 380 | shape morphs, sheets, FAB menu, tile reflow |
| `spatial.slow` | spring 0.8 / 200 | container transforms, shared elements |
| `effects.fast` | spring 1.0 / 3800 | color/opacity on press, label fades |
| `effects.default` | spring 1.0 / 1600 | fades |
| `effects.slow` | spring 1.0 / 800 | theme reveal |
| **`value`** | spring 1.0 / 380 | **rings, bars, numbers — never overshoot** |
| `tween.check` | 160 ms, emphasized decelerate | check-mark draw |
| `tween.fade` | 150 ms, standard | reduce-motion replacement |
| `tween.reveal` | 400 ms, emphasized | theme circular reveal |
| `stagger` | 40 ms, max 6 items | first open of the day only |

- System animator scale 0 → everything instant (Compose snaps). In-app "Reduce motion" →
  spatial animations become `tween.fade`; numbers update without roll.
- Values equal to M3 Expressive's expressive scheme → swapping to `MotionScheme.expressive()`
  later causes no visual change.

## D. Haptic vocabulary (FR-D03)

| Kalil event | Constant | Min API | Fallback below |
|---|---|---|---|
| Saved / completed (on commit) | `CONFIRM` | 30 | `CONTEXT_CLICK` |
| Invalid / impossible | `REJECT` | 30 | `LONG_PRESS` |
| Stepper step | `SEGMENT_TICK` | 34 | `CLOCK_TICK` |
| Chart scrub per day | `SEGMENT_FREQUENT_TICK` | 34 | `TEXT_HANDLE_MOVE` |
| Time picker / fasting edit | `CLOCK_TICK` | 21 | — |
| Capture menu, ring timeline | `LONG_PRESS` | 3 | — |
| Sheet settle, swipe end | `GESTURE_END` | 30 | none |

- Always `View.performHapticFeedback` (Compose `HapticFeedbackType` lacks several).
- Rate limit per type (CONFIRM/REJECT 300 ms; ticks never debounced); respects the system
  setting. Owner's phone (Android 15) supports every primary constant.

## E. Bento layout (FR-D05)
- 2 columns, 16 dp margins, 12 dp gaps; radii from the shape scale (§F).
- **Fixed anchors**: header (with avatar), hero (kcal or fasting variant), NextActionCard,
  anchor row (water tile at the start side, weight + steps stacked at the end side),
  capture FAB (bottom end), bottom nav.
- **One spotlight slot** below the anchor row: workout due, micro-workout, open meal
  window, or latest Claude note — chosen by `TodayLayoutPolicy`.
- Re-layout only on resume (`ON_RESUME`), never while visible or scrolling; animate with
  `animateItem` / `LookaheadScope` using `spatial.default`.
- Bottom content padding = nav + FAB + 16 dp. **No text under floating elements** (FR-D13).
- Font scale ≥ 1.5 → one column, same order (policy input).
- One filled primary button per region (NextActionCard); tiles use tonal or outlined actions.

## F. Shape scale (replaces ad-hoc radii)
`extraSmall 8 · small 12 · medium 16 · large 24 · largeIncreased 28 · extraLarge 32 ·
full (pill)`. Tiles = large (24); hero & NextActionCard = largeIncreased (28); sheets top =
extraLarge (32); chips 12; FAB 24.
Expressive shapes only with meaning: confidence badges (circle / soft-burst / outline +
text), confirm morph (pill → circle). Built with `androidx.graphics:graphics-shapes`.

## G. RTL rules (additions to v1 §11)
- **Rings never mirror** (progress runs clockwise in both directions; matches Compose).
- Time-series charts follow reading direction; story tap zones mirror.
- Signs and numbers are bidi-isolated: `+250`, `−0.6`, `1,310/1,950`; compact numbers are
  localized ("8 אלף" in Hebrew, "8k" in English).
- Directional icons use `autoMirror`.

## H. Typography additions
Bento hero number = displayMedium (45/52); greeting = headlineSmall (24/32); tiles' values
= titleLarge (22/28) or headlineSmall for the anchor water value.

## I. New components
`BentoGrid`, `SpotlightTile`, `FastingHero`, `WaterAnchorTile`, `KalilFabMenu`,
`KalilFloatingToolbar`, `KalilLoadingIndicator`, `ConfirmMorphButton`, `ConfidenceBadge`,
`ThemeSwatch`, `LifeModeSheet`, `StoryPager` + `StoryCard`, `FastingOngoingNotification`
(+ `FastingLiveUpdate` on API 36+), `KalilHaptics`.
Real names in code: `docs/design-system.md` Part A §I (e.g. `ThemeSwatch` = `Swatch`, `StoryPager`/`StoryCard` =
`StoryScreen`/`StoryPage`, both fasting notifications = `habits/FastingOngoing.kt`).

## J. Copy additions
Time-of-day greeting; Life-mode copy states exactly what pauses; Weekly Story headline in
plain language first, numbers second; rough-week story is kind and forward-looking.
