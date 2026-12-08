# Tasks: Kalil as a professional tool with a face (014) → v1.9.4

**Inputs:**
- [spec.md](./spec.md): P17, FR-V01…V51, FR-G01…G08, SC-V1…V9, SC-G1…G3.
- [plan.md](./plan.md).
- [ux-flows.md](./ux-flows.md).
- [copy.md](./copy.md).
- [qa-flows.md](./qa-flows.md): F77–F84.
- [mockups.html](./mockups.html) (approved and binding for look and motion; spec §E lists where the spec wins; the published copy is https://claude.ai/artifact/3bY6kCUrW8eTsWjTquU8hE).
- `docs/reviews/2026-12-06_194-design-grill.md`, `docs/reviews/2026-12-06_014-architect-review.md` and **`docs/reviews/2026-12-07_014-pre-build-check.md`** (the check against the 1.9.3 code; read it first: it lists every real name these tasks use).

**Status:** ready. 1.9.3 is merged to `main` (2026-12-07) and the pre-build check is folded in. Builders never wait (CLAUDE.md). An open point:
- takes the recommended option;
- is logged in `ops/questions.md` ("assumed, to confirm");
- is asked once, at the end.

The open points in spec › Clarifications › Assumed (#3–#5) are logged by T660 (#1–#2 confirmed 2026-12-06, #6–#8 confirmed 2026-12-07).

**Rules**
- **No schema or backup change.** If a task seems to need one: stop it, log it, and take the no-schema route. kalil-migration is used only to *prove* nothing changed (SC-V7).
- **Pure logic in `:core`, test-first.** That covers `ChartSeries`, `BubbleMood`, `GoalProgress`, walk minutes (on the existing `WalkMinutes`) and the fasting week. Reuse before writing: backup age is the existing `BackupAge.stale`, the day kind is `DayStateKind` + `LoggedDay.isLogged`, the target is `DayTarget.kcal`. Log red → green in `ops/build-log.md` under "## v1.9.4 (014)".
- **Every write goes through `ChangeWriter`.** The R61 architecture test stays green, and the save moment never writes anything itself.
- **Nothing is lost (SC-V8).** Every 1.9.3 item on Today, Progress and More keeps a place with the same tap count (spec FR-V20, FR-V22, FR-V24).
- **The mockups bind** for layout, colours and motion. Where the mockup and the spec differ, the spec wins (spec §E). Log every other deviation.
- **UI:** per P1–P17, design-system §P/§Q/§R and kalil-screen. That means:
  - he/en, RTL, 200 % font;
  - TalkBack, 48 dp targets;
  - light/dark;
  - „…“ quotes and bidi-isolated numbers;
  - per-keystroke typing in UI tests.
- **Goldens:** re-recording them is expected. Every re-record is listed in the commit body with its reason. A golden is never re-recorded to hide a bug.
- **Tests:** never weaken or delete one to get green. Tap **counts** (SC-H3/SC-H4) do not change. Selectors may move only as the T660 screen map lists.
- **Commits:** one task = one commit with its id, `[skip ci]`; local gate (D-50).

## Phase 0
- [x] **T660 STEP 0**
  - **Goldfish review:** an EGM review (fresh context) of spec, plan, ux-flows, copy, tasks, qa-flows and mockups.html. Accepted findings go to `## Amendments` (binding), and the review goes to `docs/reviews/`.
  - **Re-check:** every file:line in plan.md against `main` (the 2026-12-07 check already corrected them; lines are "~" and drift). Mark each "re-checked T660".
  - **Assumptions:** log the three open spec assumptions in `ops/questions.md`.
  - **Screen map:** `specs/014-pro-redesign/screen-map.md`. For every screen and sheet in the app, record:
    - what it shows today;
    - its 1.9.4 owner FR;
    - "unchanged", "restyle" or "rebuild";
    - any test selector that moves.

    Settings, onboarding and medication screens get "restyle (tokens only)".
  - **Function table (SC-V8):** every 1.9.3 item on Today, Food, Progress and More, with its 1.9.4 place and its tap count before and after. It goes in the same file.
  - **Baseline:** run the existing tap-budget, screenshot and benchmark suites on `main` and save the numbers in the build log.

## Phase 1 — foundations
- [x] **T661 Area colour roles** (Amendments A-33) (FR-V01, plan §1.1).
  - `KalilAreaColors.kt` in light and dark, with the roles of plan §1.1: accent, container, onContainer, track, **text, button, onButton**. Use the exact hex values of plan §1.1 (food accent `#B5631C`, the darker text tones `#9A5214`, `#1A63AD`, `#1A6E51`, `#4354C4`) and the dark macros.
  - The `KalilDataColors` area fields delegate to it; `KalilTheme.area` is the entry point.
  - Notifications and the fasting Live Update read `res/values/colors.xml` (`data_fasting`, `data_water`, `data_claude`), not Compose: update those resources to the same accents, with a unit test that the XML values equal `KalilAreaColors` light accents.
  - Extend `ThemeQualityTest` to every role pair in plan §1.1's contrast table, in all five themes, light and dark (SC-V2): text ≥ 4.5 on cream and on the container, onButton ≥ 4.5 on the button, the accent ≥ 3 for marks.
  - A test that no ring or bar uses `caloriesOver`.
- [x] **T662 Shape, type and motion** (Amendments A-23, A-29, A-30) (FR-V02, V03; plan §1.2–1.3).
  - **Shape:** the scale, then `CardShape` = 28.
  - **Type:** add the roles as the new `KalilTheme.type` (no M3 remapping); raise `labelSmall` from 11 to 12 sp; nothing below 12 sp.
  - **Motion scheme:** swap to `MotionScheme.expressive()`. Data marks reuse `KalilMotion.value()` (damping 1.0, stiffness 380) as `dataSpatial`, and a test proves no data mark overshoots.
  - **Tokens:** keep `ringFill` and `stagger`; add `countUp`.
  - **Reduce-motion:** the existing `rememberReduceMotion()` stays the one gate (app setting + system animator scale); add a frame-clock test helper for SC-V3.
- [x] **T663 Haptics** (FR-V04): `SEGMENT_FREQUENT_TICK` and `CONFIRM` call sites, behind the existing haptics setting. `ConfirmMorphButton` already plays CONFIRM: the save moment never plays a second one (test: one CONFIRM per save).

## Phase 2 — components and `:core`
- [x] **T690 `:core` small rules** (Amendments A-17, A-26, A-27) (test-first; plan §3.5).
  - `GoalProgress`: `(start − trend) / (start − goal)`, clamped to 0–1, `Mode.LOSS` only, otherwise null; start = the first weigh-in.
  - `WalkMinutes.forRemaining`: ⌈remaining ÷ `BRISK_STEPS`⌉, capped at 90, null at the goal (in `core/habits/Walking.kt`).
  - Backup: **no new rule.** More reuses `BackupAge.stale` (24 h) and Today's `backupBroken` (spec FR-V24).
  - `FastWeek`: 7 pills from `FastHistory`: FULL, SHORT, ACTIVE, NONE.
  - The time bands live in `BubbleMood` (T665).
- [x] **T664 `KalilScaffold` + FAB** (Amendments A-10, A-18, A-22) (FR-V10, V11; D-109).
  - **The nav:** the floating pill, in theme colours. It **never hides** on a tab; it is absent in the add flow (`AddFoodDest`). At font scale ≥ 1.5, unselected items show their icon only. The Claude dot sits on „עוד“ (`nav_more_unread_cd`).
  - **The FAB (64 dp, `primaryContainer`)** moves from Food (`FoodSelection.kt`) into the scaffold, on the four tabs:
    - tap = the restyled `KalilFabMenu` sheet, in the `captureActions` order (Snap in Claude/Paste, Add food, Barcode, Manual, Craving, Drinks, Weight, Workout);
    - long-press = `CaptureMethod.CLAUDE`;
    - the day: Food and Today → `rememberDayCapture` for the day on screen; Progress and More → today;
    - hidden on a day ahead, a closed day and in selection mode (FT3-05, F-D94 stay green); `kalilShared(SharedKeys.CAPTURE)` kept.
  - **Bottom padding:** content padding = the measured height of the bottom stack, including the change bar's two-line form at 200 %.
  - Replace `ShortNavigationBar`.
  - **Tests:** the tap tests stay unchanged and green (SC-V1). `T612NavigationTest` D01 ("no FAB on Today") changes on purpose to "the FAB on all four tabs", with D-109 in the commit body. Amend design-system §P C5 in the same commit.
- [x] **T665 `ScreenHeader` + `BubbleSize.HEADER` + `BubbleMood`** (Amendments A-1, A-4, A-16) (FR-V12, V13; D-104).
  - **`ScreenHeader`** on the 1.9.3 `AreaScaffold` + `BubbleTitle`; Today's header keeps ‹ ›, 📅 and ⋮ (avatar menu, settings, rings legend), and the week chip moves into the hero (FR-V12).
  - **`BubbleMood` in `:core`, test-first:**
    - the time bands from `dayStartHour` (default 4, and a test with 6), including SLEEPY from the close-day time;
    - the companions: Today FOOD, Food FOOD, Progress PROGRESS, More SETTINGS; an area screen shows its own kind;
    - the greeting stays `Greeting.forHour`, untouched;
    - one-shot events;
    - no value inputs (the SC-V5 structural test).
  - **`BubbleSize`:** SMALL 40, HEADER 56, MEDIUM 72, LARGE 160.
  - **No bubble:**
    - on medication routes;
    - while the low-intake line shows;
    - with a second bubble on screen.
  - **Distance:** a ≥ 48 dp rule test.
  - **013 placement test:** amend `T645BubblePlacementTest` rows 10, 14, 16 and 19 (and any other row a 1.9.4 header changes) with D-104 named in each; the medication rows stay.
- [x] **T666 `RingCluster`** (Amendments A-2, A-3, A-4) (FR-V20).
  - Reuse `KalilRing`.
  - The over-target lap in the same accent.
  - Count-up and fill on change, with no overshoot.
  - The footer action („+ הוסף“ / „פתח מחדש“).
  - The medication protein line and chips inside the card.
  - The TalkBack sentence (copy `hero_a11y` / `hero_over_a11y`).
  - The 200 % layout.
- [x] **T667 `AreaTile` + `AreaHero`** (Amendments A-10, A-17, A-20, A-21) (FR-V20, V23).
  - Container colours.
  - Each tile's quick action: water = the last drink again („+N“, as the 1.9.3 pill; J16 and `F65HomeBudgetTest` stay green), שקילה, + אימון, התחל/סיים (the fasting tile is new).
  - The wide weight tile when fasting is off.
  - The water wave, paused off-screen and under reduce-motion.
  - `kalilShared` keys.
- [x] **T668 `:core` `ChartSeries`** (Amendments A-6, A-32) (FR-G03, G04; plan §3.1).
  - Test-first, covering every SC-G1 case: the day-kind table, per-day targets, the water goal, the rolling week, and the ticks.
  - Replace `ProgressScreen.ChartRange` and `windowed`.
  - Build the 60-day and 400-day fixtures.
- [x] **T669 `KalilChart`** (Amendments A-6, A-12, A-30, A-31) (FR-G01…G03, G05, G06, G08; plan §3.2).
  - **Marks:** bars and a line on Vico. **LTR with today on the right** (R-02 kept); the axis on the right; the goal line; the day kinds; dimming.
  - **Reading:** the readout with count-up; drag selection with `SEGMENT_FREQUENT_TICK`; the keyboard; the TalkBack summary.
  - **Tests:**
    - screenshots: 4 ranges × bar/line × light/dark × he/en;
    - SC-G3: no 0 bar for an unlogged day; FASTED = 0; over-target in the same colour; a falling weight is a falling line (R-02).
- [x] **T670 Chart full view** (Amendments A-3, A-15, A-32) (FR-G07, plan §3.4).
  - `ChartFullDest` (`@Serializable`).
  - The summary tiles, the macro split, and „איך נקבע היעד“ (moved from the Target tab).
  - The table, and each row's behaviour by topic.
  - SC-G2: the table equals the plotted values (test).
- [x] **T671 Save moment** (Amendments A-5) (FR-V40).
  - The controller, wired per the spec's write-kind table:
    - each item „+“ in Add, „כרגיל“, quick calories, Claude import;
    - water, weigh-in, workout;
    - close day, fast start/end (hop only, no change bar: A-5), edits, undo/redo.
  - Inside Add: the row ✓ and the tray pulse; the hop plays when „סיום“ returns.
  - The change bar is unchanged. Under reduce-motion, only the change bar shows.

## Phase 3 — screens
- [x] **T672 Today** (Amendments A-1…A-4, A-13, A-15, A-19…A-21) (FR-V20; ux-flows §1).
  - The header, the hero by `TodayLayoutPolicy.Hero` (RING → `RingCluster` + `CalcLink`; FASTING → `FastingSplitHero`/`FastingCard`; CALM unchanged), the restyled `NextActionCard`, and the 2×2 tiles with their actions.
  - **Every 1.9.3 key keeps its order** (spec FR-V20 table), `safety_card` included. CoachMark 2 gets the key `coach_fab`; `coach_1…3` stay.
  - **Hero behaviours:** ring tap → the Calories full view at „איך נקבע היעד“; long-press → `DayTimelineSheet`; the Food part keeps „Opens Food“, „Add food“, the per-meal line and „פתח מחדש“ (SC-H3 selectors).
  - All states from ux-flows §1, with screenshots.
- [x] **T673 Food timeline** (Amendments A-13) (FR-V21; ux-flows §2).
  - `MealTimeline` with the logged, now, later and closed states.
  - The day row with swipe + ‹ ›, and the 24 dp header gap.
  - Item rows unchanged; no swipe delete (the D-89 test stays green).
- [x] **T674 Add** (Amendments A-9, A-13) (FR-V31; ux-flows §3). A restyle, with no logic change:
  - `AddFoodDest` stays a route, styled as a sheet; the nav is absent;
  - the header, the search highlight, the two way tiles (צלם, Claude) and the field's scan icon (FR-W61);
  - the `+`/✓ rows, each one saving at once (D-90);
  - the floating tray with „סיום“ (already the 1.9.3 word), its last-change line with „בטל“ and „סרוק עוד“; amends §P MealTray;
  - the D-94 question at capture.
- [x] **T675 Progress** (Amendments A-7, A-13) (FR-V22; ux-flows §4; D-107, D-110).
  - The topics and `KalilChart`.
  - **Every card in its D-110 place:** consistency, the weekly summary + Story, patterns, maintenance/regain/outlier notes under Weight.
  - **What moves:** Target → the Calories full view; Workouts → Movement; „עוד“ weigh-ins → Weight; past fasts → Fasting, with a link kept in „עוד“.
- [x] **T676 Water + Weight** (Amendments A-14, A-22, A-27) (FR-V23; ux-flows §6–§7).
  - **Water:** the glass hero; his own cups (`DrinkCups.visible`) with a visible „עוד“ and „ערוך כוסות“ (`CupsEditor`); the list; the chart against `waterGoalMl`.
  - **Weight:**
    - the chart as hero;
    - the road to the goal from `GoalProgress` („שמירה על משקל“ outside LOSS);
    - „כל השקילות“;
    - the weigh-in: the existing `WeightDialog` (already typed) restyled, ± steppers added;
    - the outlier flow unchanged;
    - all the weight states.
- [x] **T691 Fasting area `FastingDest`** (Amendments A-5, A-8, A-17, A-22, A-28) (FR-V23; ux-flows §9; D-110).
  - A new route built from `FastingSplitHero`/`FastingCard`/`FastingTimer`, `FastWeek`, „צומות קודמים“, the Live Update row and „הגדרות צום“ (→ `SettingsSection.MY_DAY`; there is no fasting section).
  - The fasting tile opens it.
  - Fasting off → no route; More › צום still opens Settings › MY_DAY.
  - Start, end and edit keep their 1.9.3 behaviour (not journaled, D-88; A-5).
- [x] **T677 Movement** (Amendments A-7, A-22) (FR-V23; ux-flows §8).
  - The steps ring and the walk suggestion from `WalkMinutes.forRemaining`.
  - The chart.
  - Workouts („מהשעון“) and „+ אימון“.
  - No calories burned (D-97).
- [x] **T678 More** (Amendments A-1, A-8, A-25) (FR-V24; ux-flows §10).
  - The 3×2 tiles, the list with „צומות קודמים“, and the backup row: `backupBroken` (`BackupAge.stale` or a failed backup) → the `BackupBanner` style, the same rule as Today.
  - The medication tile only with the module on, with no bubble.
- [x] **T679 Sheets: close day + weigh-in + others** (FR-V30, V32; ux-flows §11).
  - Every existing sheet gets the 32 corner, the handle and the scrim.
  - Close day: the tick draw and the MEDIUM 72 bubble (only when everything is logged and no medication line shows); every 008 option and „בטל“ kept; no total.
- [x] **T680 Empty and first-time states** (Amendments A-16, A-24) (FR-V41; ux-flows §12).
  - The three time bands with the LARGE 160 bubble; on Food it replaces the MEDIUM `empty_bubble` and the header bubble is dropped while it shows.
  - „כמו אתמול בבוקר“ only when it applies.
  - The charts' first week.
- [x] **T681 Claude screen** (FR-V42; ux-flows §13).
  - The chips; cards keep their actions, quick replies and feedback.
  - Data chips from `cardJson` only.
  - The typing state and the stale line.
- [x] **T682 Token-only restyle of everything else** (from the T660 screen map): Settings, onboarding, medication, „שינויים“, „נמחקו לאחרונה“, about, recovery. Shapes, type and colours only.

## Phase 4 — motion
- [x] **T683 Transitions** (Amendments A-15) (FR-V50; ux-flows §14).
  - Tile → area shared element (new: no card → area shared element exists in 1.9.3), with predictive back on area screens. The hero's Food part → Food is a fade-through (FR-V50).
  - The full chart view from the end side: a new `slideIntoContainer` pair (the 1.9.3 `KalilNavTransitions` is fade-through only), with predictive back.
  - Fade-through between tabs.
  - Stagger caps.
  - SC-V3 frame-clock tests under reduce-motion.

## Phase 5 — quality
- [x] **T684 Accessibility pass.** (Amendments A-20, A-31)
  - TalkBack order per ux-flows; 48 dp everywhere.
  - 200 % font on Today, Food, Progress, the full view, Water and the nav.
  - RTL and LTR; switch access on the chart.
  - Contrast (SC-V2).
  - The SC-B3/SC-V6 walk on every header, tile and sheet.
- [x] **T685 Performance** (SC-V4).
  - Macrobenchmark scrolls: the existing `scrollToday` plus a new Food scroll, against the T660 baseline.
  - Infinite transitions pause off-screen.
  - Today renders in < 300 ms; log → UI in < 100 ms.
  - The APK delta is noted.
- [x] **T686 What's new:** `whats_new_version` → 1.9.4 and three `whats_new_items` lines (copy.md §What's new: the new look, charts you can open, the save moment), shown by the existing `ui/settings/WhatsNew.kt` with the `:core` `WhatsNew.shouldShow` rule unchanged. Plus the walk offer („להראות לך איפה הכל?“) as its action (T692).

- [x] **T692 „הראה לי“ walk** (Amendments A-2, A-11) (FR-V51, D12-01; plan §5.1; after T686).
  - `WhatMovedCard`'s „הראה לי“ starts a three-step `WalkOverlay` on Today: the hero's „+ הוסף“, the „אוכל“ nav item, a demo change bar.
  - **It writes nothing** (SC-V9): a test counts rows in every table and journal entries before and after.
  - Offered once from What's new 1.9.4 (owner #8). TalkBack moves focus to each anchor; reduce motion → no movement; back or „סיום“ ends it.
  - The 1.9.0 tips (`coach_1…3`) and `T613WhatMovedTest` stay green.

## Phase 6 — QA and release
- [x] **T687 QA F77–F84** in seven shapes (kalil-qa), registered in `android/scripts/qa_coverage.py`.
  - The whole suite is green (F01–F84).
  - The T660 function table is walked (SC-V8), and SC-V7 is proved with kalil-migration's check.
  - Device steps go in `ops/manual-tests.md` › "QA pass 1.9.4".
- [x] **T688 Fresh review + drift.**
  - A fresh-context review of the diff (bugs, rules, a11y).
  - `/egm:egm-drift-report` (docs vs code). Fix every accepted finding with a regression test.
  - `/ponytail-review`.
  - Update `docs/design-system.md` §R with any value that changed during the build.
- [x] **T689 Release 1.9.4** (kalil-checkpoint + kalil-release). *(2026-12-08: version, changelog, README, current state, gate and local beta 118 done; the PR/merge to `main`, the owner's Actions › release run and the questions round are pending — done by the coordinator.)*
  - Version bump, changelog, README status, merge to `main` after green.
  - The owner runs Actions › release (D-92).
  - Ask the open questions from `ops/questions.md` in one round.

**Order:** T660 → T661–T663 → T690 → T664–T671 → T672–T682 (T691 after T676) → T683 → T684–T686 → T692 → T687–T689.

## Amendments
*(T660, 2026-12-07, from `docs/reviews/2026-12-07_014-goldfish-review.md` G-1…G-33 with the coordinator's rulings. They bind and override spec, plan, ux-flows, copy and qa-flows where they differ. None needs a schema, backup, library or tap-count change.)*

- **A-1 (G-1, S1) No Today bubble beside medication.** On Today the header bubble, like every Today bubble, is null whenever the medication module shows anything there (`medCard != null || LocalMedHero.current != null`). Reuse `calmBubble`'s `medication` input, so Today has one medication rule for all bubbles; the save hop does not play on Today while the bubble is null. `T645BubblePlacementTest` row 11 stays unchanged; add a row "Today normal with the dose card → no header bubble". More keeps its SETTINGS header bubble: the „התרופה שלי“ tile is a neutral link with no dose data (state this in FR-V24). Binds T665, T672, T678.
- **A-2 (G-2, S2) The Food part is in every hero.** Today's Food part (eaten / target, the per-meal line, „+ הוסף“ / "Add food" or „פתח מחדש“, tap → Food on the „Opens Food“ node) is present in EVERY hero variant: RING (under the rings), FASTING (`FastingSplitHero` and `FastingCard` / KitchenClosed) and CALM / every life mode. In FASTING and CALM it is a food card directly under the hero; in Sick/Break it shows „אכלת N“ with no target (the life mode's number rule). SC-H3 selectors and tap counts unchanged. F78 E2 adds: in FASTING (Fasting and KitchenClosed) and CALM, „Opens Food“, „Add food“ and, on a closed day, „Day closed ✓ · Reopen“ each exist at one tap. Binds T666, T672, T692 (step 1 anchors to this Food part in every variant).
- **A-3 (G-3, S2) No carbs or fat rings.** Kalil stores no carbs or fat target, so none is invented. The `RingCluster` = the calorie ring + a protein ring, and the protein ring shows only when `ProfileEntity.proteinTargetG` exists („85/140 ג׳“ via `macro_amount`). No carbs/fat element in Today's hero; the Calories full view's macro split shows grams (and share of kcal) only, no denominator. `hero_a11y` drops %5$d…%8$d (carbs/fat); without a protein target its protein clause is left out (T666 adds the second string to copy.md, he + en). Mockup 120/200 and 40/65 → spec §E item 16. "Carbs/fat targets" is logged in `ops/questions.md` as assumed (no targets), to confirm. Binds T666, T670, T672.
- **A-4 (G-4, S2) Today's header keeps every 1.9.3 tap count.** The header keeps ‹ ›, 📅, the visible ⚙ Settings button (1 tap, R-17/A-09) and ⋮ (`cd_avatar_menu`, life mode and the other avatar-menu items) — Today's `ScreenHeader` may hold these actions. The life-mode chip (1 tap to change) and the "Tomorrow · planned" / "Planned" words keep a visible place in the header subtitle or the hero's top row. The week chip shows in every hero variant (RING, FASTING, CALM, life modes) under its 1.9.3 conditions (today only, not while paused). `TripleRings` is replaced by `RingCluster`: the rings legend's content is rewritten for the cluster (calorie ring, over-target lap, protein vs target), keeping `rings_legend_*` keys where the words still fit, and it opens in 1 tap from the cluster (a 48 dp „מה הטבעות אומרות“ control on the hero; the calorie ring's tap stays the full view); `rings_hint` points at it. T660's function table lists each row; F78 G5 matches. Binds T665, T666, T672.
- **A-5 (G-5, S2) D-88 holds for the fast.** Fast start, end and time edits from the fast's own controls stay unjournaled exactly as 1.9.3. FR-V40 row Fast start/end: hop only — no change bar (the save moment never writes and never adds a change bar where 1.9.3 had none). T691 reads "keep their 1.9.3 behaviour (not journaled, D-88)"; T671 drops fast start/end from the change-bar wiring; F80 G2 asserts a fast start writes no journal row. Binds T671, T691.
- **A-6 (G-6, S2) `ChartSeries` follows 008 A-4.** The calories day kind reuses `DayHistory.mark` (or its predicate): FASTED = a FASTED state with no live entry and no pending photo; a FASTED day with food is LOGGED with its kcal, with a pending photo it is PENDING. Order: TODAY (the logical today, whatever its state), PENDING, FASTED, PARTIAL, LOGGED, EMPTY. FASTED = 0 applies to the calories topic only; water, steps, protein and weight come from their own stored data (value → LOGGED, today → TODAY, none → EMPTY; a day state never zeroes them). SC-G1 adds: FASTED + entry → LOGGED; FASTED + pending photo → PENDING; water on a FASTED day → its real ml. Binds T668, T669.
- **A-7 (G-7, S2) Progress opens on Weight; every path keeps its taps.** Progress opens on משקל by default (DR-35, as 1.9.3); the last topic is remembered in memory only (ViewModel / `rememberSaveable`, never written to storage). Every 1.9.3 Progress item keeps its tap count: „שקילה“ under Weight; a „עוד“ section at the end of every topic with „כל השקילות“, „צומות קודמים“ and a 1-tap „אימונים“ link (workouts also keep their Movement home). Binds T675, T677.
- **A-8 (G-8, S2) More › צום always there.** The צום tile always shows: fasting off → `SettingsRoute(MY_DAY)` (1.9.3 behaviour, subtitle „כבוי“); fasting on → `FastingDest`. The Claude tile keeps 1.9.3's condition. F82 G3 / F83 G5 assert both states. Binds T678, T691.
- **A-9 (G-9, S2) Add keeps every way in.** The two way tiles are the 1.9.3 split row restyled, one per distinct CaptureMethod: **צלם** = `CaptureMethod.CLAUDE` (`capture_claude`, primary) and **הדבק** = `CaptureMethod.PASTE` (`capture_paste_claude`, highlighted after a Claude visit as 1.9.3). Under them „הזן ידנית“ (`method-manual`) and „האוכל שלי“ keep their 1.9.3 tap counts; the scan icon stays in the field. `add_way_claude` is dropped; `add_way_snap` = the existing `capture_claude`. Binds T674.
- **A-10 (G-10, S2) No tested a11y label changes.** copy.md's `fab_add_cd`, `tile_water_again_a11y` and `header_menu_cd` are dropped. The FAB keeps `capture_open_menu` ("Log something" / its he string), long-press announced via `onLongClickLabel` + the existing custom action; the water tile keeps `drinks_add_again_cd` (F65 J16); ⋮ keeps `cd_avatar_menu` unchanged. Binds T664, T667, T672.
- **A-11 (G-11, S2) The walk keeps T613 green unchanged.** `T613WhatMovedTest` (incl. F65_U2) is not edited. „הראה לי“ starts the walk; its three steps show the existing `coach_1`, `coach_2`, `coach_3` texts at the three anchors (Food part, „אוכל“ nav item, demo change bar), with `coach_next_tip` and `coach_done` (→ `onDone`), and `WhatMovedCard` alone (no Today host) still renders the step texts in order. If a literal assertion truly cannot hold, the walk keeps the old tips path for that assertion — the test never changes. `walk_*` copy for the step bodies is not added. Binds T692.
- **A-12 (G-12, S2) Chart selection is KalilChart state.** `KalilChart` holds the selected index itself (survives finger-up; a tap on the selected day clears it; `rememberSaveable`). The selected day is drawn with Vico persistent markers (line) / per-column colour, dimming via a `ColumnProvider` keyed by the index (no model update, so no diff animation). Vico show-on-press is used only while dragging (`onShown`/`onUpdated` set the index, `onHidden` is ignored). "The plot never redraws" becomes "data marks do not re-animate on selection". Bar growth = a per-column fraction from an `ExtraStore` key driven by `Animatable` (`KalilMotion.value()`, `stagger`); the line draw-on = a clip reveal; both no-ops under reduce motion. The T669 spike proves selection, drag and dimming first. Binds T669.
- **A-13 (G-13, S3) Copy reuse and plurals.** Reuse the existing `meal_later` and `consistency_title` keys as they are (no new keys, no text change). Add the Hebrew "two" forms: `hero_meals_left` „שתי ארוחות נשארו“, `tray_count` „שני פריטים“, `meal_more_items` „עוד שניים“. Binds T672, T673, T674, T675. *(As built: `hero_meals_left` and `meal_more_items` were never added — A-35 and question #23 keep the 1.9.3 per-meal line and no fold; `tray_count` became the one-line `tray_line` with its „שני פריטים“ form, question #31. T688, drift D14-02.)*
- **A-14 (G-14, S3) Water keeps its day header and „שינויים“.** Water's subtitle row is ‹ date › (48 dp each, follows `SelectedDay`) and its header action is 🕒 „שינויים“, as 1.9.3, same tap counts. Binds T676.
- **A-15 (G-15, S3) Full view opens at a section.** `ChartFullDest(topic, range, section: String? = null)`; `section = TARGET` scrolls to „איך נקבע היעד“ on first composition (restored after process death). The RING shared element binds to that section's first target card; reduce motion → a fade. Binds T670, T672, T683.
- **A-16 (G-16, S3) `BubbleMood` band edges.** Bands are computed in minutes relative to `dayStartHour` (as `CloseDay.absorbs`); close-day off (`closeDayMinute == null`) → 21:00; a close-day time at or before 11:00 (relative) → no COMPANION band. Tests: off, 00:30 with day start 4, 10:30. FR-V41's empty-day bands use the same function. Binds T665, T680.
- **A-17 (G-17, S3) `FastWeek` and the fasting tile action.** A fast belongs to the logical day it started; the day's best outcome wins (FULL > SHORT); FULL = `COMPLETED`, SHORT = BROKEN or ENDED (neutral words, D-57), ACTIVE = RUNNING; cut-off nights count from `fast_log` like any row. Tile action via `FastActions`: Eating/Open → „התחל“; Fasting/KitchenClosed → „סיים“; another day → no action. Binds T690, T667, T691. *(As built: a cut-off kitchen has no fast to start or end, so Open and KitchenClosed have no action — `FastControls.button`, question #14; T688, drift D14-01.)*
- **A-18 (G-18, S3) D-94 asks first from every tab.** On Progress and More the FAB captures through `rememberDayCapture` with today's `TodayUiState` (activity-scoped `TodayViewModel`), so a closed today asks when the capture starts. F77 G3 adds the closed-today case. Binds T664.
- **A-19 (G-19, S3) CoachMark 2.** The LazyColumn key stays `coach_cards`; CoachMark 2's text becomes the new string `coach_fab`; F78 G2 asserts the text. `coach_1…3` stay (A-11). Binds T672.
- **A-20 (G-20, S3) Tiles at large font.** Tiles follow `TodayLayout.columns` (one column from font scale 1.5); `P5LargeTextLayoutTest` covers it. Binds T667, T672, T684.
- **A-21 (G-21, S3) Tile actions only on today.** Water, weigh-in, workout and fasting actions show only on today (as 1.9.3); on other days tiles show that day's values and no action. Binds T667, T672.
- **A-22 (G-22, S3) Area screens' bottom stack.** On area screens the change bar floats directly above the 60 dp bottom pill; content padding = the measured stack (pill + bar + 16 + inset), the same `KalilScaffold` measurement. Binds T664, T676, T677, T691.
- **A-23 (G-23, S3) Expressive scheme scope.** T662 lists the M3 components on Kalil's screens that read `MaterialTheme.motionScheme` and re-records their goldens with the reason; any M3 component that shows a value (progress indicator) keeps a damping-1.0 spec. Binds T662.
- **A-24 (G-24, S3) Empty-state actions use existing writers.** „כמו אתמול בבוקר“ = the 006 repeat-yesterday path for BREAKFAST (journaled, D-94 ask); „הערכה גסה“ opens the 008 close-day rough sizes. No new write path; F83 G1 asserts one journal group per tap. Binds T680.
- **A-25 (G-25, S3) More's new rows.** „צומות קודמים“ opens `FastHistorySheet` over More (tag `more_past_fasts`). The backup row (tag `more_backup`) opens Settings › BACKUP; in the warning style its „גבה עכשיו“ does the same as Today's `BackupBanner` (one rule, one action). Binds T678.
- **A-26 (G-26, S3) Method doc.** T690 adds walk minutes (⌈remaining ÷ `BRISK_STEPS`⌉, cap 90), goal progress, "near target ±10 %" and "protein ≥ 90 %" to `docs/nutrition-method.md` (§3/§5; the Constants table + `MethodConstantsTest` where a named constant exists). Binds T690.
- **A-27 (G-27, S3) `GoalProgress` edges.** Start = the first **confirmed** weigh-in (test with an unconfirmed first weigh-in); ux §7 reads "maintenance" only (`Mode` = LOSS, MAINTENANCE). Binds T690, T676.
- **A-28 (G-28, S4)** `FastingCard` lives in `ui/today/HabitCards.kt`, not `FastingHero.kt`. Binds T672, T691.
- **A-29 (G-29, S4) Reuse the shape scale.** `CardShape` = `KalilShapeScale.largeIncreased` (28), sheets = `extraLarge` (32); only `fab = 22` and `hero = 40` are new. Binds T662.
- **A-30 (G-30, S4)** No `dataSpatial` token: write `KalilMotion.value()` everywhere. Binds T662, T669.
- **A-31 (G-31, S4) Chart keyboard/switch access.** The chart is `Modifier.focusable()` with a visible focus ring plus a TalkBack custom action pair (previous / next day). Binds T669, T684.
- **A-32 (G-32, S4)** `missingProtein` = an entry with kcal > 0 and protein + carbs + fat = 0. Binds T668, T670.
- **A-33 (G-33, S4)** `KalilDataColors.waterStrong` delegates to the water `button` role and `movementStrong` to the movement `text` role, so `ThemeQualityTest` keeps its meaning. Binds T661.
- **A-34 (T660 function table F9, owner question #5 (a))** The Food "now" meal's „צלם“ **is** „צלם לאחר כך“ (the D-71 capture, label `snap_later_cd`); logged and later meals keep the chip in their card's row. Claude stays on the FAB long-press and in Add. Tap count 1, unchanged. Binds T673.
- **A-35 (T660 function table F15, question #6 (a))** Food shows every item row — no „עוד N“ fold in Food (an item's editor stays 1 tap). The „עוד N“ form is only for Today's per-meal summary line, which has no item taps. Binds T672, T673.
- **A-36 (T660 function table P10/P11, question #7 (a))** Progress's „עוד“ rows gain a fourth row „איך נקבע היעד“ → `ChartFullDest(CALORIES, section = TARGET)` (A-15), on every topic: 1 tap (2 to „איך זה מחושב?“), as 1.9.3. Binds T670, T675.
- **A-37 (BUG-089 reopened at T660)** Add food gets the „צלם לאחר כך“ chip (the 1.9.2 D11-10 promise; same capture as A-34, reuses `snap_later` / `snap_later_cd`), with a regression test; BUG-089 is closed by T674. Binds T674.

## 1.9.5 fix pass (acceptance 2026-12-08)
Bug fixes only, no new feature (owner 2026-12-08: fix every acceptance finding, S4 included, plus question #66, before
the public release). Plan and order: `ops/qa/fix-1.9.5-plan.md`; each fix has its bug entry and regression test in
`ops/qa/bugs.md` (BUG-175…BUG-203).

- [ ] **T693** v1.9.5 fixes: acceptance findings #1–#28 (`docs/reviews/2026-12-08_194-acceptance.md`) and question #66.
  S2 first (#1 BUG-175, #2 BUG-176), then S3 #3–#13, then S4 #14–#28 and #66. Gate: two full green runs on the Windows
  PC (incl. #27), the emulator checks (#1, #2, #8, #11, #12 in he/en, light/dark, 200 %), a fresh review of the diff.
