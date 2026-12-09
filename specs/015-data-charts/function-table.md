# SC-D8 function table: every 1.9.5 chart item and its 1.9.6 place (015 T716, D-110)

**How taps are counted:** as in 014 `screen-map.md` §3. From the screen that holds the item, already open; scrolling
is not a tap. "=" means equal. A row marked **moved** names the new place; no row grows.

## Progress (the tab)

| # | 1.9.5 item | 1.9.6 place | 1.9.5 | 1.9.6 | |
|---|---|---|---|---|---|
| P1 | Topic selector (Calories · Weight · Steps · Protein) | same (`topics`) | 1 | 1 | = |
| P2 | Topic chart card: `KalilChart`, readout, scrub | same (`chart`); the plot is 220 dp, with a unit label and, on Calories, the band (FR-D01…D07) | 0 | 0 | = |
| P3 | Range chips: week · month · 3 months · year | same | 1 | 1 | = |
| P4 | ⤢ → the full view | same | 1 | 1 | = |
| P5 | — | the „פתח את הטבלה“ TalkBack action → the full view at the table (FR-D14) | — | 1 | new |
| P6 | Weight: summary tiles (trend, 7-day, 30-day) | same (`summary`), plus the pace tile and the date line (FR-D21, D22) | 0 | 0 | = |
| P7 | Weight: „שקילה“ / weigh-in | same (`weigh`) | 1 | 1 | = |
| P8 | Maintenance card, regain note, unconfirmed weigh-ins | same (`maintenance`, `regain`, `unconfirmed`) | 0–1 | 0–1 | = |
| P9 | „ימים עם רישום“ consistency bars | same (`consistency`) | 0 | 0 | = |
| P10 | Calories: „לצפייה בשבוע שלך“ (Story), the weekly summary | same (`story`, `weekly`) | 1 / 0 | 1 / 0 | = |
| P11 | Patterns card | same (`patterns`) | 0 | 0 | = |
| P12 | „איך זה מחושב?“ (`CalcLink`) | same (`calc_link`) | 1 | 1 | = |
| P13 | „עוד“ rows (all weigh-ins, past fasts, workouts) | same (`more`) | 1 | 1 | = |

## The full view (`ChartFullDest`, every topic)

| # | 1.9.5 item | 1.9.6 place | 1.9.5 | 1.9.6 | |
|---|---|---|---|---|---|
| C1 | The chart with range chips and scrub | same (`chart`), 300 dp, ≤ 5 ticks, zoom and pan, landscape (FR-D10…D13) | 0 | 0 | = |
| C2 | Summary tiles (average, lowest, highest, days near the goal) | same (`tiles`); plus compare on every topic, the balance on Calories, pace and date on Weight | 0 | 0 | = |
| C3 | Weight: the 7- and 30-day tiles | same place, Progress › Weight `summary` (P6), two by two with the trend and the pace (F32 E1) | 0 | 0 | = |
| C4 | Calories: the macro split | same (`split`) | 0 | 0 | = |
| C5 | — | „קלוריות ומשקל יחד“ (`pair`): Weight after the tiles, Calories after the split (FR-D33) | — | 0 | new |
| C6 | „איך נקבע היעד“ (`ChartFullDest` section TARGET) | same (`how_target`), plus the energy note on Calories | 0 | 0 | = |
| C7 | The table („כל הנתונים“, section TABLE) | same (`table_title`, `table`) | 0 | 0 | = |

## Areas

| # | 1.9.5 item | 1.9.6 place | 1.9.5 | 1.9.6 | |
|---|---|---|---|---|---|
| A1 | Water area: `KalilChart(WATER)` + ⤢ | same, plus the table action | 0 / 1 | 0 / 1 | = |
| A2 | Weight area: `KalilChart(WEIGHT)` + ⤢ | same, plus the date line and the table action | 0 / 1 | 0 / 1 | = |
| A3 | Movement area: `KalilChart(STEPS)` + ⤢ | same, plus the table action | 0 / 1 | 0 / 1 | = |
| A4 | Workouts card: steps per day, 7 / 30 days (`MovementHistory`) | **moved:** the steps chart above it in the same area (A3), with four ranges | 0 / 1 | 0 / 1 | = |
| A5 | Workouts card: quick exercises per day, 7 / 30 days | **moved:** `KalilChart(MICRO)` in the same card, four ranges, ⤢ and the table (FR-D40) | 0 / 1 | 0 / 1 | = |
| A6 | `WeekSparkline` in the water and steps sheets | same; today on the right in both languages (FR-D41) | 0 | 0 | = |

**Totals:** 13 Progress + 7 full view + 6 areas = 26 rows. 2 new (P5, C5), 2 moved within their screen (A4, A5),
none lost and none with more taps. Proved by `F90 G3` (see `ops/qa/coverage.md`).
