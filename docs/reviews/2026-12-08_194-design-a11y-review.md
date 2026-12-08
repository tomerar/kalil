# 1.9.4 design critique + accessibility review (T684)

**Date:** 2026-12-08 · **Build:** branch `014-pro-redesign` after T692 (`0526af51`) · **Standard:** WCAG 2.1 AA,
design-system §Accessibility, 014 SC-V2 (contrast on the real surfaces), FR-V02 (48 dp, 12 sp floor), P5 (200 %),
D-108 (colour never the only channel), R-02 (charts LTR, today on the right).

**Method.** The Design plugin's two methods (`design-critique`: first impression, usability, hierarchy, consistency,
accessibility; `accessibility-review`: WCAG perceivable / operable / understandable / robust, contrast table, keyboard,
screen reader, 200 % zoom), applied by hand — the plugin's markdown was read as data, nothing from it was run. Input:
the 1.9.4 Roborazzi goldens in `android/app/src/test/screenshots` (he + en, light + dark, 100 / 200 %) for Today
(`today_lunch`, `today_fasting`, `components_tiles`, `home_walk_1/3`), Food (`food_today`, `food_item_rows`,
`food_empty_day`), Add (`add_food`, `add_food_tray`), Progress (`progress`), the full view (`chart_full_calories`,
`chart_full_weight`), Water / Weight / Movement / Fasting (`area_*`), More (`more`), sheets (`close_day_sheet`),
Claude (`claude_feed`). Contrast was **measured on the golden pixels** (the most common colour of a text's box against
its most contrasting frequent colour), not on hex tables alone. Behaviour was checked by tests: the extended
`A11ySweepTest` (+ `A11ySweepHebrewTest`) and `T684AccessibilityTest`.

Severity: **S1** blocks a person from a task · **S2** a WCAG AA failure or a real barrier · **S3** a weakness with a
working alternative · (critique items without an a11y impact are S3 too).

## Summary

| | S1 | S2 | S3 |
|---|---|---|---|
| Found | 0 | 7 | 9 |
| Fixed in T684 | — | 7 | 1 (BUG-146) |
| Logged, not fixed | — | — | 8 (reasons below) |

## Overall impression (critique)

The redesign reads as one system: one colour per area, the area's container behind its tile and screen, numbers in
the area's darker text tone, ink/mint for the next step. The eye goes to the hero ring and its number first, then the
next-step card — right for Today. Food's timeline makes the day's shape obvious; the areas share one frame (back,
title, 🕒, bubble, one pill at the bottom). Hebrew mirrors correctly everywhere (back arrows, rails, chevrons, progress
fill from the start side) while charts stay LTR with today on the right (R-02). Large text mostly stacks instead of
squeezing. The weak spots were all at the edges: small rings and half-width tiles at 200 %, words over the water,
and state shown by a faint tint.

## Findings

### Perceivable

| # | Finding | Screen · golden | WCAG | Sev | Status |
|---|---|---|---|---|---|
| A1 | Water glass: „L of 2.5“ / „ליטר מתוך 2.5“ and the lower half of the litres over the wave — **2.0:1** in dark (`#DEE4E0` on `#5AA6F0`), **3.3:1** in light (ink on `#1D6FC2`). | Water · `area_water_dark_en_100pct`, `area_water_light_he_100pct` | 1.4.3 | S2 | Fixed — BUG-149 |
| A2 | Chart range buttons: the selected range is a `#D5E7DD` tint on cream / the card (**1.1–1.2:1**), its check icon removed; dark `#3B4A43` on `#0B1714`. The state is invisible to low vision. | Progress, Weight, Movement, full view · `progress_light_he_100pct`, `chart_full_calories_light_he_100pct`, `area_weight_*` | 1.4.11 | S2 | Fixed — BUG-150 |
| A3 | Fasting week pills: SHORT = the accent at 35 %, FULL = solid, NONE = an outline — which day was short is told by tint only; the SHORT pill is ~1.6:1 on its card. The line under the pills says the counts in words („5 צומות מלאים, אחד קצר יותר“) and the pills are hidden from TalkBack for that reason. | Fasting · `area_fasting_light_he_100pct` | 1.4.1, 1.4.11 | S3 | Logged — the words carry the information (D-108 satisfied by the line); a SHORT outline is a candidate for 1.9.5 |
| A4 | Weight chart: the weigh-in dots are the accent at 35 % (~1.5:1 on the weight container / card). The trend line (the chart's subject) is 5:1+, and every weigh-in is in the list and the full view's table. | Weight, Progress · `area_weight_light_he_100pct`, `progress_light_he_100pct` | 1.4.11 | S3 | Logged — supplementary marks; data in text elsewhere |
| A5 | Bar charts: today / partial / pending days are muted bars (~2.7:1 in dark). By design (FR-G06: not in the average); the readout, TalkBack's day text and the full view's table name the kind. | Full view · `chart_full_calories_dark_en_100pct` | 1.4.11 | S3 | Logged — the mute is the meaning; text says it too |
| A6 | Add: the „הדבק“ / "Paste" tile is white on cream (~1.1:1 boundary); Food's later-meal cards are dashed `outlineVariant` outlines. Each has a visible label and icon, so it reads as a control. | Add · `add_food_light_he_100pct`; Food · `food_today_light_he_100pct` | 1.4.11 | S3 | Logged — identified by label + icon (1.4.11 does not require a boundary then) |
| A7 | Measured and **passing**: area text tones on cream / cards / containers (ThemeQualityTest, 30 schemes); water tile caption `#0D4A86` on the wave tint 5.5:1; `+330` white on `#1A63AD` 6.1:1; Today's dark „+ Add“ `#F0A35E` on `#3A2413` 7.0:1; „Now“ chip 8.4:1; Food's „בהמשך היום“ 8.2:1; the dark „+1“ 7.3:1. | Today, Food, tiles | 1.4.3 | — | Pass |

### Operable

| # | Finding | Screen · golden | WCAG | Sev | Status |
|---|---|---|---|---|---|
| O1 | Touch targets: every tappable node on Today, Today fasting, Food, Add, Water, Weight, Movement, Fasting, More, Progress, the full view, Claude, the frame (nav + „+“) and the walk is ≥ 48 dp, LTR and RTL, at 100 % and 200 %. | all | 2.5.5 | — | Pass (`A11ySweepTest`, now on 15 screens × en/he × 100/200 %) |
| O2 | The chart: focusable with a visible 2 dp ring, ←/→ day by day, Home/End, Esc; TalkBack custom actions „היום הקודם / הבא“ (A-31). Left = older in both languages (the plot is LTR). | KalilChart | 2.1.1, 2.4.7 | — | Pass (T669 tests) |
| O3 | The walk is modal for TalkBack, back ends it at any step (T692). | `home_walk_1_*` | 2.4.3 | — | Pass |

### Understandable / 200 % text

| # | Finding | Screen · golden | Sev | Status |
|---|---|---|---|---|
| U1 | Fasting split hero at 200 %: the timer ring shows „13:1(“, the kcal ring „820 k(“ / „ל׳,820“; „Started –End / s –“ and „התחיל– מסתיים– / –“ break inside words. | Today fasting · `today_fasting_light_he_200pct`, `today_fasting_dark_en_200pct` | S2 | Fixed — BUG-147 |
| U2 | Movement's steps ring at 200 % cuts its caption „Steps“ / „צעדים“ under „6,240“. | Movement (found by the sweep; the golden matrix records it at 100 % only) | S2 | Fixed — BUG-147 |
| U3 | More at 200 %: „My medication“ breaks as „My / medicatio / n“. | More · `more_dark_en_200pct` | S2 | Fixed — BUG-148 |
| U4 | Progress in Hebrew at 200 %: the month axis labels run together — „17.1024.1031.10 היום“ (English thins to „24.10 · Today“). | Progress · `progress_light_he_200pct` | S2 | Fixed — BUG-151 |
| U5 | Settings › Movement at 200 %: a planned workout's „30 min“ gets 22 dp and is cut („30 דק׳“ breaks). Not a redesigned screen; found by the sweep. | Settings › Movement | S3 | Fixed — BUG-146 (one line) |
| U6 | Food item rows in Hebrew at 100 %: the three macro dots sit inside the macro text, so a line can end „פחמימות•••“ and „שומן 26“ wraps alone. Readable, uneven. | Food · `food_today_light_he_100pct` | S3 | Logged — cosmetic, no loss; for T688's design pass |
| U7 | A tile's „+ אימון“ / „+ Workout“ pill at 200 % wraps the „+“ alone on the first line. | `components_tiles_light_he_200pct` | S3 | Logged — the label stays whole and the target ≥ 48 dp |

### Robust (TalkBack)

| # | Finding | Screen | WCAG | Sev | Status |
|---|---|---|---|---|---|
| R1 | Today's quick-exercise button is announced as „+1, button“ only — no name of what it does, apart from its title. | Today · `today_lunch_*` | 4.1.2 | S2 | Fixed — BUG-152 („תרגיל קצר, בוצע“, existing keys) |
| R2 | Every swept screen exposes at least one heading (screen titles via `ScreenHeader` / `AreaScaffold`). | all swept | 1.3.1 | — | Pass (new sweep check) |
| R3 | The rings, the glass, the tiles and the week pills are single TalkBack sentences (`a11y_area_card`, `hero_a11y`, `water_progress`); decorative copies (the wave's words, the bubble, sparklines) are hidden. | Today, areas | 1.1.1 | — | Pass |
| R4 | Bidi: numbers are isolated (`ltr()` / `isolate()` — the sweep saw `⁦6,240⁩`, `⁦13:10⁩`); „80.0 ← 94.0“ reads start → goal in Hebrew; „כמו בדרך כלל: Shakshuka • 420“ wraps correctly at 200 %. | Weight, close day | 1.3.2 | — | Pass |

### Critique items (no a11y failure)

| # | Finding | Screen · golden | Sev | Status |
|---|---|---|---|---|
| C1 | Today's header at 100 % puts ⚙ alone on a second row under the date — the row's only item, so the hero starts lower than it needs to. | `today_lunch_light_he_100pct` | S3 | Logged for T688 (A-4 keeps every control; only their arrangement) |
| C2 | The quick-exercise „+1“ button is a tonal button on a tile of the same container colour, so it looks like plain text. | `today_lunch_dark_en_100pct` | S3 | Logged — its label and (now) its name are clear; a contrasting container is a 1.9.5 polish |

## Colour contrast check (measured)

| Element | Foreground | Background | Before | After | Need |
|---|---|---|---|---|---|
| Water glass caption, dark | `#DEE4E0` | `#5AA6F0` | 2.00 | onButton `#0F3B30` on `#5AA6F0` ≈ 7.1 | 4.5 |
| Water glass caption, light | `#1D1C14` | `#1D6FC2` | 3.34 | white on button `#1A63AD` ≈ 6.1 | 4.5 |
| Selected range, light | `#D5E7DD` | card | 1.2 | ink `primary` on card | 3.0 |
| Selected range, dark | `#3B4A43` | `#0B1714` | 2.0 | mint `primary` on the card | 3.0 |
| Water tile caption | `#0D4A86` | wave tint `#AFCEEF` | 5.51 | — | 4.5 |
| Dark „+ Add“ (Today) | `#F0A35E` | `#3A2413` | 7.01 | — | 4.5 |
| Muted bar (dark) | `#725635` | `#0B1714` | 2.70 | — (A5, by design) | 3.0 |

## Keyboard / switch access

| Element | Order | Enter/Space | Escape | Arrows |
|---|---|---|---|---|
| KalilChart | after the range buttons | — | clears the day | ←/→ day, Home/End |
| Range buttons | reading order | select | — | — |
| Walk card | modal, card then anchor | „הבא“ / „הבנתי“ | back ends | — |

## Tests added / extended

- `A11ySweepTest` (+ `A11ySweepHebrewTest`, Hebrew RTL): 6 → 16 screens (Today, Today fasting, Food, Add, Water,
  Weight, Movement, Fasting, More, Progress, the full view, Claude, the frame, the walk, two settings screens), each at
  100 % and 200 % text; new checks — a heading exists; at 200 % no text is cut without an ellipsis and no word breaks
  across lines (real text measurement, `GraphicsMode.NATIVE`).
- `T684AccessibilityTest`: the water glass's words against what is behind them (light, dark), the selected range vs
  the others (light, dark), the „+1“ name.

## Not done here

- A device pass with TalkBack and Switch Access (owner step, `ops/manual-tests.md` › QA pass 1.9.4, T687).
- S3 items A3–A6, U6, U7, C1, C2 — logged above with the reason; none blocks a task.
