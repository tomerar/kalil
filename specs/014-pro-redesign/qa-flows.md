# QA flows: Kalil as a professional tool with a face (014), F77–F84

**Method:** `docs/qa-strategy.md`, seven shapes.
- **[A]** automated; the test name carries the id (`F77_G1`).
- **[D]** a device step in `ops/manual-tests.md` › "QA pass 1.9.4".
- **Data:** never the owner's real data. Use the 60-day and 400-day fixtures (T668).

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F77 Frame: nav, FAB, header** | Four tabs + FAB; header bubble per screen | Deep link to an area → the bar still works, back returns | Change bar showing + long scroll → nav and bar both stay | 200 % font (icon-only unselected); gesture nav vs 3-button; RTL/LTR | Rotate with the „+“ sheet open | Process death on a tab → same tab, bar visible | A stranger finds Add and Progress without help |
| **F78 Today hero + tiles** | Rings and macros match the day; tiles open their areas; tile actions work | No target yet (first run) → hero shows the onboarding prompt, not 0/0 | Over target + low protein → no red; same bubble | 0 kcal; 9,999 kcal; active fast → fasting hero; 200 %; dark | Save during the ring animation | Undo a save from the change bar → rings return | A stranger reads „820 קק״ל נשארו“ correctly |
| **F79 Food timeline** | Logged, now and later states by the clock | Meal with 0 items at its time → "now" without crash | Closed day + an item → locked row (D-94) | 12 items; midnight / 04:00 logical day; DST | Swipe days while loading | Reopen a closed day → buttons return | First empty day → the empty state (F83) |
| **F80 Add + tray + save moment** | Search → „+“ on two items → each saved → „סיום“ → hop + change bar | No results → manual / quick calories | Add items, switch the meal chip, add more | Long names; 30 items; Hebrew/English mix | Process death after two „+“ → both items exist | Undo each item from the bar → rings back | A stranger adds yogurt in ≤ the D-90 tap budget |
| **F81 Charts + full view** | Each topic × 4 ranges; tap, drag, clear; ⤢ → full view; row → its day | No data at all → first-week line, no empty axes | Unlogged, FASTED, partial, pending-photo and over-target days | Year across Jan 1; DST; 04:00 boundary; a weight span of 0.1 kg | Rotate mid-drag; predictive back half-way then cancel | Process death in the full view → same topic and range | A stranger finds Tuesday's calories in ≤ 2 taps |
| **F82 Area screens** | Water amounts + „עוד“; weigh-in typed; steps ring; fasting area | Health Connect missing → connect card; no weigh-ins → first card | Watch + manual workout same time → one row (SC-W) | 4.9 L water; ±2 kg outlier weigh-in; fast across midnight; maintenance mode | Weigh-in sheet + rotate; fasting across reboot | Undo a water add / weigh-in → value and chart back | Tile → area shared transition understood (back returns to tile) |
| **F83 Empty, close day, Claude** | Three time bands; close day with all logged → CLOSED | Close with open meals → chips, no bubble until done | Claude stale + new message | 23:59 / 04:00; 200 % | Close the day then kill the app | Reopen the closed day | Stranger on day one sees the morning page |
| **F84 Motion, a11y, performance** | Every motion in ux-flows plays once | Reduce-motion → nothing spatial (frame clock) | Reduce-motion + haptics off | Low-end device profile; 120 Hz | Animations during a configuration change | — | TalkBack-only user completes: read today, add food, read a chart day |

## F77: the frame (FR-V10, V11, V12)
- **G1** [A] Tab routes are identical to 1.9.3 (route-table test).
- **G2** [A] FAB tap opens the „+“ sheet with the 1.9.3 entries in the 1.9.3 order. A long-press opens the Claude camera. The FAB shows on all four tabs and on no area screen.
- **M1** [A] A long scroll never hides the nav, with or without the change bar.
- **E1** [A] At 200 % font, unselected nav items are icon-only with labels in semantics, no label is ellipsized, and every target is ≥ 48 dp.
- **E2** [A] A medication route header has no bubble, and neither does a screen showing the low-intake line (SC-B3 extension).
- **E3** [A] The last list item scrolls fully above the nav + change bar stack at 200 % (padding test).
- **E4** [A] Header bubble bounds are ≥ 48 dp from any calorie, weight, protein or BMI text on every tab and area (SC-V6).

## F78: Today (FR-V20, V12, V13)
- **G1** [A] The hero values equal `TodayUiState` (calories left, macros, eaten, meals left).
- **G2** [A] Today's key order equals the 1.9.3 order (the spec table); no key is missing.
- **G3** [A] Each tile action works in one tap: water +250 (journaled), weight → the weigh-in sheet, movement → the workout sheet, fasting start/end.
- **M1** [A] SC-V5: the same save with weight up versus down, and calories under versus over → identical bubble kinds and frames.
- **E1** [A] Over target → `hero_over` copy, no minus sign, no `caloriesOver` colour.
- **E2** [A] An active fast → the fasting hero (`Hero.FASTING`) with its actions.
- **E3** [A] Fasting off → the weight tile spans both columns.
- **E4** [A] Bands: 10:59 MORNING, 11:00 FOOD, 21:00 SLEEPY, 03:59 SLEEPY, 04:00 MORNING.
- **R1** [A] Undo restores the rings and numbers (journal revert).

## F79: Food timeline (FR-V21)
- **G1** [A] Slot states by the clock: 08:00 logged, 12:41 now, 16:30 later.
- **E1** [A] The logical day at 03:59 versus 04:01 puts the "now" meal on the right day.
- **B1** [A] No swipe-to-delete on rows (the D-89 test is still green).
- **E2** [A] 12 items in one meal → 4 rows + „עוד 8“, which expands in place.

## F80: Add, tray, save moment (FR-V31, V40)
- **G1** [A] Two „+“ taps → two items saved at once, two journal entries, and the tray shows both. „סיום“ closes the sheet without writing anything.
- **I1** [A] Process death after two „+“ taps → both items are in the database, and nothing is lost (D-90).
- **E1** [A] Reduce-motion → no FAB morph or hop frames; the change bar still shows.
- **E2** [A] Add on a closed day → the D-94 question appears when the capture starts, naming the day.
- **G2** [A] The save-moment table: each write kind triggers only its listed effects (one test per row).

## F81: charts (FR-G01…G08)
- **G1** [A] The `ChartSeries` SC-G1 suite (`:core`).
- **G2** [A] Screenshot: 4 topics × 4 ranges, light/dark, he/en.
- **G3** [A] SC-G2: the full-view table equals the plotted points for every topic and range.
- **B1** [A] SC-G3: unlogged → a dot, never a 0 bar; FASTED → a 0 with „צום“; over target → the same colour.
- **B2** [A] R-02 regression: a falling weight series draws a line whose rightmost point is lowest, in he and en.
- **E1** [A] Ticks stay clean for spans of 0.1–100 kg and 0–40,000 steps.
- **E2** [A] Per-day targets: a target change mid-range → each point's readout shows its own day's target.
- **I1** [A] Keyboard: ← moves older and → newer in both languages; Home, End and Escape work; a TalkBack summary is present.
- **F1** [D] A stranger finds a given day's value in ≤ 2 taps.

## F82: areas (FR-V23)
- **G1** [A] Water +150/+250/+500 adds rows and updates the glass. „עוד“ opens the amount sheet. The chart's goal line is the user's water goal.
- **E1** [A] A weigh-in 2 kg from the trend runs the 1.9.3 outlier confirmation unchanged.
- **E2** [A] `GoalProgress`: LOSS gives a percentage; maintenance and gain give „שמירה על משקל“ with no %.
- **B1** [A] Health Connect unavailable → the connect card, and no crash.
- **G2** [A] The fasting area: the state button switches between start and end, and tabular digits don't shift width (layout test).
- **G3** [A] Fasting off → no `FastingDest`; More › צום opens the Settings section.
- **G4** [A] Movement: no text node contains burned calories (D-97). The walk suggestion's N = ⌈remaining ÷ 100⌉.

## F83: empty, close day, Claude (FR-V41, V32, V42)
- **G1** [A] Empty Food at 08:00, 13:00 and 22:00 → the three bands, with the right actions.
- **E1** [A] „כמו אתמול בבוקר“ is hidden when yesterday had no breakfast.
- **G2** [A] Close day: no calorie text node on the sheet (SC-B3). Every 008 option and „בטל“ are present.
- **G3** [A] A Claude correction never saves without „עדכן“ (existing test, re-run).
- **G4** [A] Claude cards keep their actions, quick replies and feedback buttons.

## F84: motion, accessibility, performance (FR-V03, SC-V3, SC-V4)
- **G1** [A] Frame clock under reduce-motion: Today, Food, Add, a chart and the save moment show 0 spatial frames.
- **G2** [A] Data marks never overshoot: a ring and a bar sampled every frame never exceed their final value.
- **E1** [A] Macrobenchmark of the Today and Food scrolls: no frozen frames, janky frames < 5 %, against the T660 baseline.
- **E2** [A] Infinite transitions (wave, pulse, bubble) produce no frames off-screen or in the background.
- **F1** [D] A TalkBack-only run: read today, add a food, read one chart day.
