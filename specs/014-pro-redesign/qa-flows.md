# QA flows: Kalil as a professional tool with a face (014), F77–F84

**Method:** `docs/qa-strategy.md`, seven shapes.
- **[A]** automated; the test name carries the id (`F77_G1`).
- **[D]** a device step in `ops/manual-tests.md` › "QA pass 1.9.4" (written `F77 U1`).
- **Data:** never the owner's real data. Use the 60-day and 400-day fixtures (T668).
- **Format:** `android/scripts/qa_coverage.py` reads `## F77 — title` headings and `- **G1** [A] …` bullets with the shape letters G B M E I R U (U = first-time). Every cell of the table below has at least one bullet. T687 adds this file to `FLOWS`.

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F77 Frame: nav, FAB, header** | Four tabs + FAB on each; header bubble per screen | Deep link to an area → the bar still works, back returns | Change bar showing + long scroll → nav and bar both stay | 200 % font (icon-only unselected); gesture nav vs 3-button; RTL/LTR; FAB hidden on a day ahead / closed day / selection | Rotate with the „+“ sheet open | Process death on a tab → same tab, bar visible | A stranger finds Add and Progress without help |
| **F78 Today hero + tiles** | Rings and macros match the day; tiles open their areas; tile actions work | No target yet (first run) → the onboarding prompt, not 0/0 | Over target + low protein → no red; same bubble | 0 kcal; 9,999 kcal; active fast → fasting hero; 200 %; dark; non-default day start | Save during the ring animation | Undo a save from the change bar → rings return | A stranger reads „820 קק״ל נשארו“ correctly; the „הראה לי“ walk |
| **F79 Food timeline** | Logged, now and later states by the clock | Meal with 0 items at its time → "now" without crash | Closed day + an item → locked row (D-94) | 12 items; the day-start boundary; DST | Swipe days while loading | Reopen a closed day → buttons return | First empty day → the empty state (F83) |
| **F80 Add + tray + save moment** | Search → „+“ on two items → each saved → „סיום“ → hop + change bar | No results → manual / quick calories | Add items, switch the meal chip, add more | Long names; 30 items; Hebrew/English mix | Process death after two „+“ → both items exist | Undo each item from the bar → rings back | A stranger adds yogurt in ≤ the D-90 tap budget |
| **F81 Charts + full view** | Each topic × 4 ranges; tap, drag, clear; ⤢ → full view; row → its day | No data at all → first-week line, no empty axes | Unlogged, FASTED, partial, pending-photo and over-target days | Year across Jan 1; DST; the day-start boundary; a weight span of 0.1 kg | Rotate mid-drag; predictive back half-way then cancel | Process death in the full view → same topic and range | A stranger finds Tuesday's calories in ≤ 2 taps |
| **F82 Area screens** | Water cups + „עוד“; weigh-in typed; steps ring; fasting area | Health Connect missing → connect card; no weigh-ins → first card | Watch + typed workout at the same time (012 #18) | 4.9 L water; ±2 kg outlier weigh-in; fast across midnight; maintenance mode | Weigh-in sheet + rotate; fasting across reboot | Undo a water add / weigh-in → value and chart back | Tile → area shared transition understood (back returns to the tile) |
| **F83 Empty, close day, Claude, More** | Three time bands; close day with all logged → CLOSED; More's rows | Close with open meals → chips, no bubble until done; backup broken → banner row | Claude stale + new message | 23:59 / the day start; 200 %; a non-default close-day time | Close the day then kill the app | Reopen the closed day | A stranger on day one sees the morning page |
| **F84 Motion, a11y, performance, nothing lost** | Every motion in ux-flows plays once; every 1.9.3 item has its place | Reduce-motion → nothing spatial (frame clock) | Reduce-motion + haptics off | Low-end device profile; 120 Hz; contrast in five themes | Animations during a configuration change | Old routes and deep links still land | A TalkBack-only user: read today, add food, read a chart day |

## F77 — the frame (FR-V10, V11, V12)
- **G1** [A] Tab routes are identical to 1.9.3 (route-table test).
- **G2** [A] FAB tap opens the „+“ sheet with the 1.9.3 `captureActions` entries in the 1.9.3 order. A long-press starts `CaptureMethod.CLAUDE`. The FAB shows on all four tabs (Today included: `T612NavigationTest` D01 updated per D-109) and on no area screen.
- **G3** [A] The FAB's day: on Food and Today a capture targets the day on screen (yesterday on screen → the D-94 question names yesterday); on Progress and More it targets today.
- **G4** [A] Each tab header shows its bubble at HEADER 56 with the tab's companion in the 11:00 band.
- **B1** [A] A deep link into Water → the nav is absent on the area screen, back returns to the tab and the nav is there.
- **M1** [A] A long scroll never hides the nav, with or without the change bar.
- **E1** [A] At 200 % font, unselected nav items are icon-only with labels in semantics, no label is ellipsized, and every target is ≥ 48 dp.
- **E2** [A] A medication route header has no bubble, and neither does a screen showing the low-intake line (SC-B3 extension).
- **E3** [A] The last list item scrolls fully above the nav + change bar stack at 200 % (padding test).
- **E4** [A] Header bubble bounds are ≥ 48 dp from any calorie, weight, protein or BMI text on every tab and area (SC-V6).
- **E5** [A] The FAB is hidden on a day ahead, on a closed day and in selection mode (FT3-05 and F-D94 stay green), and the nav is absent in the add flow.
- **E6** [A] RTL and LTR: the nav order mirrors; the FAB sits at the end side.
- **E7** [D] Gesture navigation and 3-button navigation: the pill clears the system bar in both.
- **I1** [A] Rotate with the „+“ sheet open → the sheet stays open with the same entries.
- **R1** [A] Process death on Progress → the app returns to Progress with the nav visible.
- **U1** [D] A stranger, with no help, finds where to add food and where to see a trend.

## F78 — Today (FR-V20, V12, V13, V51)
- **G1** [A] The hero values equal `TodayUiState` (calories left, macros, eaten, meals left).
- **G2** [A] Today's order equals the 1.9.3 order (spec FR-V20 table), `safety_card` included; no key is missing; CoachMark 2 has the key `coach_fab`.
- **G3** [A] Each tile action works in one tap: water = the last drink again („+N“, journaled), weight → the weigh-in dialog, movement → the workout sheet, fasting start/end.
- **G4** [A] Ring tap → the Calories full view at „איך נקבע היעד“; ring long-press → `DayTimelineSheet`; `CalcLink` is under the hero.
- **G5** [A] The header keeps ‹ ›, 📅 and ⋮; ⋮ holds the avatar menu items, „הגדרות“ and „מה הטבעות אומרות“, each in the 1.9.3 tap count; the week chip is in the hero.
- **G6** [A] SC-H3 (`F65HomeBudgetTest`) is green with its selectors: „Opens Food“, „Add food“, the per-meal line, the water „+N“ pill.
- **B1** [A] No target yet (first run) → the hero shows the onboarding prompt, never „0 / 0“.
- **M1** [A] SC-V5: the same save with weight up versus down, and calories under versus over → identical bubble kinds and frames.
- **M2** [A] Over target and low protein together → no red, no `caloriesOver` colour, the same bubble as on target.
- **E1** [A] Over target → `hero_over` copy, no minus sign, no `caloriesOver` colour.
- **E2** [A] An active fast → the fasting hero (`Hero.FASTING`, `FastingSplitHero`) with its actions; a CALM life mode → the 1.9.3 life-mode card.
- **E3** [A] Fasting off → the weight tile spans both columns.
- **E4** [A] Bands with the default day start (4): 10:59 MORNING, 11:00 FOOD, 21:00 SLEEPY, 03:59 SLEEPY, 04:00 MORNING.
- **E5** [A] Bands with `dayStartHour` = 6 and a close-day time of 22:30: 05:59 SLEEPY, 06:00 MORNING, 22:29 FOOD, 22:30 SLEEPY. The greeting follows `Greeting.forHour`, unchanged.
- **E6** [A] 0 kcal and 9,999 kcal render without clipping at 200 % in he and en, light and dark.
- **I1** [A] A save while the ring is still animating → the ring ends at the new value, never overshoots.
- **R1** [A] Undo from the change bar restores the rings and numbers (journal revert).
- **U1** [A] The „הראה לי“ walk (FR-V51): three steps on their anchors, „הבא“ and „סיום“; afterwards the row count of every table and the journal are unchanged (SC-V9).
- **U2** [A] TalkBack reaches every walk step and moves focus to its anchor; back ends the walk at any step.
- **U3** [D] A stranger reads „820 קק״ל נשארו“ as "what is left today" without help.

## F79 — Food timeline (FR-V21)
- **G1** [A] Slot states by the clock: 08:00 logged, 12:41 now, 16:30 later.
- **B1** [A] No swipe-to-delete on rows (the D-89 test is still green).
- **B2** [A] A meal with 0 items at its time → the "now" state, no crash.
- **M1** [A] A closed day with items → locked rows and the D-94 question on add (D-94).
- **E1** [A] The logical day one minute before and after `dayStartHour` puts the "now" meal on the right day (default 4 and 6).
- **E2** [A] 12 items in one meal → 4 rows + „עוד 8“, which expands in place.
- **E3** [A] A DST change day keeps the slot times right.
- **E4** [A] The 24 dp gap between the header bubble and the day summary at 100 % and 200 %.
- **I1** [A] Swiping days while the next day loads → the right day ends on screen, no stale rows.
- **R1** [A] Reopen a closed day → the add buttons and the FAB return.
- **U1** [A] The first empty day → the F83 empty state with the LARGE bubble and no header bubble.

## F80 — Add, tray, save moment (FR-V31, V40)
- **G1** [A] Two „+“ taps → two items saved at once, two journal entries, and the tray shows both. „סיום“ closes the sheet without writing anything.
- **G2** [A] The save-moment table: each write kind triggers only its listed effects (one test per row).
- **G3** [A] One save = one CONFIRM haptic, including saves through `ConfirmMorphButton`.
- **B1** [A] No search results → the manual entry and quick calories rows.
- **M1** [A] Add items, switch the meal chip, add more → each item lands in its chosen meal.
- **E1** [A] Reduce-motion → no FAB morph or hop frames; the change bar still shows.
- **E2** [A] Add on a closed day → the D-94 question appears when the capture starts, naming the day.
- **E3** [A] Long Hebrew/English names and 30 items → the tray's second line and „סרוק עוד“ stay reachable at 200 %.
- **I1** [A] Process death after two „+“ taps → both items are in the database, and nothing is lost (D-90).
- **R1** [A] Undo each item from the bar → the rings go back step by step.
- **U1** [A] Yogurt added from the home in ≤ the D-90 tap budget (SC-H3 count unchanged).

## F81 — charts (FR-G01…G08)
- **G1** [A] The `ChartSeries` SC-G1 suite (`:core`).
- **G2** [A] Screenshot: 4 topics × 4 ranges, light/dark, he/en.
- **G3** [A] SC-G2: the full-view table equals the plotted points for every topic and range.
- **G4** [A] Row taps: calories → Food on that day via `SelectedDay.jumpTo`; water → Water on that day; weight → that weigh-in.
- **B1** [A] SC-G3: unlogged → a dot, never a 0 bar; FASTED → a 0 with „צום“; over target → the same colour.
- **B2** [A] R-02 regression: a falling weight series draws a line whose rightmost point is lowest, in he and en.
- **B3** [A] No data at all → the first-week line, no empty axes.
- **M1** [A] One range with unlogged, FASTED, PARTIAL, PENDING and over-target days → each drawn per the FR-G03 table; averages count LOGGED and FASTED only.
- **E1** [A] Ticks stay clean for spans of 0.1–100 kg and 0–40,000 steps.
- **E2** [A] Per-day targets: a target change mid-range → each point's readout shows its own day's target (`DayTarget.kcal`).
- **E3** [A] YEAR across January 1; a DST day; the `dayStartHour` boundary.
- **I1** [A] Keyboard: ← moves older and → newer in both languages; Home, End and Escape work; a TalkBack summary is present.
- **I2** [A] Rotate mid-drag → the selection is kept or cleared, never wrong; predictive back half-way then cancel → the full view is intact.
- **R1** [A] Process death in the full view → the same topic and range.
- **U1** [D] A stranger finds a given day's value in ≤ 2 taps.

## F82 — areas (FR-V23)
- **G1** [A] Water: his cups (`DrinkCups.visible`) add rows and update the glass. „עוד“ opens the amount sheet; „ערוך כוסות“ opens `CupsEditor`. The chart's goal line is `waterGoalMl`.
- **G2** [A] The fasting area: the state button switches between start and end, the week shows FULL/SHORT/ACTIVE/NONE, and tabular digits don't shift width (layout test).
- **G3** [A] Fasting off → no `FastingDest`; More › צום opens Settings › MY_DAY.
- **G4** [A] Movement: no text node contains burned calories (D-97). The walk line's N = ⌈remaining ÷ 100⌉ (`WalkMinutes`), capped at 90.
- **G5** [A] The weigh-in is typed first, with ± steppers; saving goes through `ChangeWriter`.
- **B1** [A] Health Connect unavailable → the connect card, and no crash.
- **B2** [A] No weigh-ins yet → the first-weigh-in card, no empty chart.
- **M1** [A] A typed workout first, then the watch session for the same time → the watch session is skipped (one row).
- **M2** [A] A watch session first, then a typed workout at the same time → two rows (012 #18, as built).
- **E1** [A] A weigh-in more than `OUTLIER_KG` from the trend runs the 1.9.3 outlier confirmation unchanged.
- **E2** [A] `GoalProgress`: LOSS gives a whole %, clamped 0–100; maintenance gives „שמירה על משקל“ with no %.
- **E3** [A] 4.9 L of water and a fast across midnight render right.
- **I1** [A] The weigh-in dialog survives a rotation with the typed text; a running fast survives a reboot (the existing fasting test, re-run).
- **R1** [A] Undo a water add and a weigh-in → the value and the chart go back.
- **U1** [D] Tile → area: the shared transition reads as "this card opened"; back returns to the tile.

## F83 — empty, close day, Claude, More (FR-V41, V32, V42, V24)
- **G1** [A] Empty Food at 08:00, 13:00 and 22:00 → the three bands, with the right actions.
- **G2** [A] Close day: no calorie text node on the sheet (SC-B3). Every 008 option and „בטל“ are present.
- **G3** [A] A Claude correction never saves without „עדכן“ (existing test, re-run).
- **G4** [A] Claude cards keep their actions, quick replies and feedback buttons.
- **G5** [A] More: the 3×2 tiles and every 1.9.3 row in its D-110 place; „צומות קודמים“ reaches the list in 2 taps (T463).
- **B1** [A] Close with open meals → the meal chips, no CLOSED bubble until done.
- **B2** [A] Backup broken (`BackupAge.stale` or a failed backup) → More's row in the `BackupBanner` style, the same rule as Today's.
- **M1** [A] A stale Claude message and a new one → the new one on top, the stale line on the old.
- **E1** [A] „כמו אתמול בבוקר“ is hidden when yesterday had no breakfast.
- **E2** [A] A close-day time of 22:30 → the SLEEPY band starts at 22:30 and the close-day prompt follows it.
- **E3** [A] 23:59 and one minute after `dayStartHour` → the right day and band; 200 % on the empty state.
- **I1** [A] Close the day, then kill the app → the day is still closed.
- **R1** [A] Reopen the closed day → the buttons return.
- **U1** [D] A stranger on day one sees the morning page and knows what to do.

## F84 — motion, accessibility, performance, nothing lost (FR-V03, SC-V2, SC-V3, SC-V4, SC-V8)
- **G1** [A] Frame clock under reduce-motion: Today, Food, Add, a chart and the save moment show 0 spatial frames.
- **G2** [A] Data marks never overshoot: a ring and a bar sampled every frame never exceed their final value.
- **G3** [A] The T660 function table (SC-V8): every 1.9.3 item on Today, Food, Progress and More is found in its 1.9.4 place with the same tap count.
- **B1** [A] Reduce-motion on → the tile → area and full-view transitions are fades only.
- **M1** [A] Reduce-motion on and haptics off → no frames and no haptics; the change bar still shows.
- **E1** [A] Macrobenchmark of the Today (`scrollToday`) and Food scrolls: no frozen frames, janky frames < 5 %, against the T660 baseline.
- **E2** [A] Infinite transitions (wave, pulse, bubble) produce no frames off-screen or in the background.
- **E3** [A] Contrast (SC-V2): every role pair of plan §1.1 in the five themes, light and dark; `colors.xml` `data_*` equal the light accents.
- **I1** [A] A configuration change mid-animation → the screen ends in its final state.
- **R1** [A] Old routes and notification deep links (fasting, water, Claude) still land on the right screen.
- **U1** [D] A TalkBack-only run: read today, add a food, read one chart day.
