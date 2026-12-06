# QA flows: Kalil as a professional tool with a face (014), F77–F84

**Method:** `docs/qa-strategy.md`, seven shapes.
- **[A]** automated; the test name carries the id (`F77_G1`).
- **[D]** a device step in `ops/manual-tests.md` › "QA pass 1.9.4".
- **Data:** never the owner's real data. Use the 60-day and 400-day fixtures (T668).

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F77 Frame: nav, FAB, header** | Four tabs + FAB; header bubble per screen | Deep link to an area → the bar still works, back returns | Change bar showing + scroll down → bar stays | 200 % font; gesture nav vs 3-button; RTL/LTR | Rotate mid-hide | Process death on a tab → same tab, bar visible | A stranger finds Add and Progress without help |
| **F78 Today hero + tiles** | Rings and macros match the day; tiles open their areas | No target yet (first run) → hero shows the onboarding prompt, not 0/0 | Over target + low protein → no red; same bubble | 0 kcal; 9,999 kcal; 200 %; dark | Save during the ring animation | Undo a save from the change bar → rings return | A stranger reads „820 קק״ל נשארו“ correctly |
| **F79 Food timeline** | Logged, now and later states by the clock | Meal with 0 items at its time → "now" without crash | Closed day + an item → locked row (D-94) | 12 items; midnight / 04:00 logical day; DST | Swipe days while loading | Reopen a closed day → buttons return | First empty day → the empty state (F83) |
| **F80 Add + tray + save moment** | Search → + two items → שמור → save moment, change bar | No results → manual / quick calories | Tray + switch the meal chip | Long names; 30 items; Hebrew/English mix | Background the app with a full tray | Undo the save → both items gone, rings back | A stranger adds yogurt in ≤ the D-90 tap budget |
| **F81 Charts + full view** | Each topic × 4 ranges; tap, drag, clear; ⤢ → full view; row → Food day | No data at all → first-week line, no empty axes | Unlogged days + partial today + over-target days | Year across Jan 1; DST; 04:00 boundary; a weight span of 0.1 kg (ticks still clean) | Rotate mid-drag; predictive back half-way then cancel | Process death in the full view → same topic and range | A stranger finds Tuesday's calories in ≤ 2 taps |
| **F82 Area screens** | Water amounts; weigh-in ±; steps ring; fasting clock | Health Connect missing → connect card; no weigh-ins → first card | Watch + manual workout same time → one row (SC-W) | 4.9 L water; ±2 kg off-trend weigh-in; fast across midnight | Weigh-in sheet + rotate; fasting across reboot | Undo a water add / weigh-in → value and chart back | Tile → area shared transition understood (back returns to tile) |
| **F83 Empty, close day, Claude** | Three time bands; close day with all logged → CLOSED | Close with open meals → chips, no bubble until done | Claude stale + new message | 23:59 / 04:00; 200 % | Close the day then kill the app | Reopen the closed day | Stranger on day one sees the morning page |
| **F84 Motion, a11y, performance** | Every motion in ux-flows plays once | Reduce-motion → nothing spatial (frame clock) | Reduce-motion + haptics off | Low-end device profile; 120 Hz | Animations during a configuration change | — | TalkBack-only user completes: read today, add food, read a chart day |

## F77: the frame (FR-V10, V11)
- **G1** [A] Tab routes are identical to 1.9.3 (route-table test). The FAB opens Add; a long-press opens the menu.
- **M1** [A] With the change bar shown, a scroll-down doesn't hide the nav.
- **E1** [A] At 200 % font, the nav labels fit or truncate with an ellipsis and keep 48 dp targets.
- **E2** [A] A medication route header has no bubble (SC-B3 extension).

## F78: Today (FR-V20, V12)
- **G1** [A] The hero values equal `TodayUiState` (calories left, macros, eaten, meals left).
- **M1** [A] SC-V5: same save, weight up versus down, calories under versus over → identical bubble kinds and frames.
- **E1** [A] Over target → `hero_over` copy, no minus sign, no `caloriesOver` colour.
- **R1** [A] Undo restores the rings and numbers (journal revert).

## F79: Food timeline (FR-V21)
- **G1** [A] Slot states by clock: 08:00 logged, 12:41 now, 16:30 later.
- **E1** [A] The logical day at 03:59 versus 04:01 puts the "now" meal on the right day.
- **B1** [A] No swipe-to-delete on rows (the D-89 test is still green).

## F80: Add, tray, save moment (FR-V31, V40)
- **G1** [A] Two items → tray → save → one journal group; the change bar names it.
- **I1** [A] Background with a full tray → it returns intact (D-90 behaviour unchanged).
- **E1** [A] Reduce-motion → no FAB morph frames; the change bar still shows.

## F81: charts (FR-G01…G08)
- **G1** [A] `ChartSeries` SC-G1 suite (`:core`).
- **G2** [A] Screenshot: 4 topics × 4 ranges, light/dark, he/en.
- **G3** [A] SC-G2: the full-view table equals the plotted points for every topic and range.
- **B1** [A] SC-G3: unlogged → dot, never a 0 bar; over target → same colour.
- **E1** [A] Ticks stay clean for spans 0.1–100 kg and 0–40,000 steps.
- **I1** [A] Keyboard: ←/→/Home/End/Escape move or clear the selection; a TalkBack summary is present.
- **F1** [D] A stranger finds a given day's value in ≤ 2 taps.

## F82: areas (FR-V23)
- **G1** [A] Water +150/+250/+500 adds rows and updates the glass; the goal line is at 2.5 L.
- **E1** [A] A weigh-in ±2 kg from the trend is saved and marked „מחוץ למגמה“; the trend line doesn't jump.
- **B1** [A] Health Connect unavailable → the connect card; no crash.
- **G2** [A] Fasting clock: the state button switches between start and end; tabular digits don't shift width (layout test).

## F83: empty, close day, Claude (FR-V41, V32, V42)
- **G1** [A] Empty Food at 08:00, 13:00 and 19:00 → the three bands, with the right actions.
- **E1** [A] „כמו אתמול בבוקר“ is hidden when yesterday had no breakfast.
- **G2** [A] Close day: no calorie text node on the sheet (SC-B3).
- **G3** [A] A Claude correction never saves without „עדכן“ (existing test, re-run).

## F84: motion, accessibility, performance (FR-V03, SC-V3, SC-V4)
- **G1** [A] Frame clock under reduce-motion: Today, Food, Add, a chart and the save moment show 0 spatial frames.
- **E1** [A] Macrobenchmark: Today and Food scroll — no frozen frames, janky frames < 5 %, against the T660 baseline.
- **E2** [A] Infinite transitions (wave, pulse, bubble) produce no frames off-screen or in the background.
- **F1** [D] A TalkBack-only run: read today, add a food, read one chart day.
