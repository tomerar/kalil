# 014 a professional tool with a face: Goldfish review (STEP 0, T660)

**Date:** 2026-12-07 · **Branch:** `014-pro-redesign` (HEAD 5b493ff; `android/` = the 1.9.3 tree on `main`) ·
**Reviewer:** fresh context (EGM Goldfish style, `skills/egm-review/SKILL.md` applied by hand as one pass: zoom-out,
comprehension, critic, implementation-readiness; no sub-agent was used). **Read:**
`specs/014-pro-redesign/{spec,plan,ux-flows,copy,tasks,qa-flows}.md`, `mockups.html` (prose skimmed; `screens/01-home.png`
looked at), `CLAUDE.md`, `.specify/memory/constitution.md`, `docs/decisions.md` D-86…D-90, D-94, D-99…D-110,
`docs/risks.md` R61, R72…R82, `docs/design-system.md` §P §Q §R, `docs/stack.md` §4,
`docs/reviews/2026-12-06_014-architect-review.md`, `docs/reviews/2026-12-07_014-pre-build-check.md` (its 47 fixes are not
re-reported), and the code under `android/` (app, core, benchmark, tests). The Vico 3.3.1 API was checked against the
`compose-android-3.3.1` classes in the Gradle cache (`javap`). The 30 colour schemes in `KalilSchemes.kt` were measured
against every plan §1.1 role with a WCAG/CIEDE2000 script. No code or spec file was changed. No Gradle run.

**Verdict:** the scope holds: **no Room schema change and no backup-format change is needed** (confirmed below). One S1:
the Today header bubble would show beside the medication card, which 013 A-21 / P13 forbids and `T645BubblePlacementTest`
row 11 asserts. Eleven S2 findings: the Food card disappears from Today whenever the hero is not RING (every fast and
every cut-off evening, and every life mode); the macro rings need carbs and fat targets that do not exist; Today's header
loses the visible gear, the three small rings, the life-mode and "planned" chips (tap counts change); the save-moment
table promises a change bar for fast start/end, which D-88 does not journal; `ChartSeries` puts FASTED before the 008 A-4
rule and applies it to water and steps; Progress has no default topic, so the 2-tap paths of 1.9.3 are not defined;
More › צום vanishes when fasting is off; Add's „הזן ידנית“, „האוכל שלי“ and „הדבק“ have no place; three new a11y keys
would break SC-H3 and F-D94 selectors; T613's "Show me walks the tips" test cannot stay green with FR-V51; and the Vico
marker cannot hold a persistent selection the way plan §3.2 describes. The colour values themselves pass everywhere.

| Severity | Count |
|---|---|
| S1 data / safety / privacy | 1 |
| S2 major (wrong behaviour, a broken promise, a test that cannot pass as written) | 11 |
| S3 minor (ambiguity, wrong reference, missing copy, hardening) | 15 |
| S4 nit | 6 |
| **Total** | **33** (proposed Amendments; 8 candidate findings rejected, see the end) |

## Data safety check (no schema / backup change — confirmed)
- **New state is in memory or in routes only.** `ChartRange`, `ChartDayKind`, `ChartPoint`, `ChartSummary`, `BubbleMood`,
  `FastWeek`, `GoalProgress`, `SaveMomentState` and the walk's step index are computed or held in memory. `ChartFullDest`
  and `FastingDest` are typed nav routes (saved-state only). No enum is stored by name.
- **No new table, column or backup field.**
  - Steps history already lives in `step_day`. `MovementRepository.history(days)` (`movement/MovementRepository.kt:368`)
    reads any span, so the YEAR range needs no Health Connect history permission.
  - Water uses `ProfileEntity.waterGoalMl`.
  - Protein uses `ProfileEntity.proteinTargetG` (`data/entity/ProfileEntities.kt:32`).
  - Targets use `target_history` through `DayTarget.kcal`.
- **Device-only flags.** The walk's "seen" flag goes into `DeviceLocalStore` (a properties file in `noBackupFilesDir`,
  `data/local/DeviceLocalStore.kt`, like `WHAT_MOVED_DONE` :550). It is not a DataStore key and not in any backup.
- **Every new control writes through an existing journaled path.**
  - The water tile: `TodayViewModel.addDrink`.
  - The weigh-in: `WeightDialog` → the existing repository.
  - The workout: `WorkoutDialog`.
  - Cups: `saveCups`.
  - The empty-state actions: see G-24.
  - The one exception is fasting start/end/edit, which D-88 leaves unjournaled on purpose (G-5).
- **The walk** draws a stateless `ChangeBar`, never `ChangeWriter` (SC-V9 test planned).
- **D-94.** A capture into a closed day is still refused at the write path. `DayClosedException` is caught in
  `ui/add/AddFoodViewModel.kt:537-541` and routed to the day-lock ask. A FAB on Progress or More therefore cannot save
  silently into a closed today, even before G-18 is fixed.
- **D-80 medication red line.**
  - Nothing new reads medication data: charts, the walk and the bubble don't.
  - `DataRepoExporter` and `CoachContextLoader` are untouched.
  - The protein chart uses food entries and the profile's protein target only.
  - Claude data chips come from `cardJson`, which already excludes module data.
- **Not data, but a P13 rule:** the medication bubble rule is broken on Today (G-1).

## Findings

### G-1 · S1 · Today's header bubble shows beside the medication card (013 A-21 / P13)
- **Where:**
  - spec FR-V12 "When there is no bubble" (medication routes, the low-intake line, another bubble);
  - FR-V20 row 12 "`med` … restyled, with no bubble near `med`";
  - plan §2 `ScreenHeader` ("null on medication routes, while the low-intake line shows, and when another bubble is on
    screen");
  - T665.
- **Problem:**
  - 1.9.3 hides every Today bubble while the medication module shows anything on Today. That means the `med` dose card
    *or* the hero's protein line and chips: `calmBubble(state.lifeMode, medCard != null || LocalMedHero.current != null)`
    (`ui/today/TodayScreen.kt:652`, `calmBubble` :1357-1366, `medication -> null`).
  - 013 A-21 and design-system §Q say the same: "with the medication module showing anything on Today there is none".
  - `T645BubblePlacementTest` row 11 asserts it: "Today in Sick with the medication card - none (P13)", :151.
  - The 1.9.4 exclusion list covers only the low-intake/protein line. On an ordinary day with a dose card and no
    protein gap, the new HEADER bubble would sit on the same screen as the dose card and hop on every save. The builder
    is told to amend "any other row a 1.9.4 header changes", so row 11 would likely be rewritten rather than kept.
- **Fix (amendment text):**
  - "FR-V12 / plan §2: on Today the header bubble is null whenever `medCard != null || LocalMedHero.current != null`. Reuse
    `calmBubble`'s `medication` input for the header too, so Today has one medication rule for every bubble. The save
    hop does not play on Today while it is null.
  - T665: `T645BubblePlacementTest` row 11 stays as it is. Add a row 'Today normal with the dose card → no header bubble'.
  - More: the „התרופה שלי“ tile is a neutral link with no dose data, so More keeps its SETTINGS header bubble. Say this in
    FR-V24 so it is a decision, not an accident."

### G-2 · S2 · The Food card disappears from Today whenever the hero is FASTING or CALM
- **Where:** spec FR-V20 ("Food now lives in the hero"; the Food part is listed under "What the RING hero keeps"); plan
  §4.2; ux §1; FR-V51 step 1; F78 G6.
- **Problem:**
  - `TodayLayoutPolicy.layout` picks `Hero.CALM` in Sick/Break and `Hero.FASTING` whenever `fastActive`
    (`core/layout/TodayLayoutPolicy.kt` `layout`).
  - FASTING draws `FastingSplitHero` for an intermittent fast and `FastingCard` for `KitchenClosed`
    (`TodayScreen.kt:1413-1428`). A cut-off user is therefore in FASTING every evening, from the cut-off until the day start.
  - In 1.9.3 the Food card is always in `areas` (`ui/today/HomeCards.kt:118-135`), whatever the hero. In 1.9.4 the 2×2
    tiles are Water, Movement, Weight and Fasting, so in FASTING and CALM Today has:
    - no „+ הוסף“ (`area_quick_add_cd` „Add food“, SC-H3 / F65 G3);
    - no „Opens Food“ node;
    - no per-meal line;
    - no „פתח מחדש“ (`day_locked_pill`, F-D94 "home's Food card on a closed day", `T612aDayLockUiTest.kt:114`).
  - Adding food from Today then takes FAB + „הוסף אוכל“ = 2 taps instead of 1. That breaks SC-V1/SC-V8 and the
    evening close-day flow (D-70), which happens exactly when cut-off users are in FASTING.
  - The walk's step 1 has no anchor in these states.
- **Fix:**
  - "FR-V20: the Food part (eaten / target, the per-meal line, „+ הוסף“ or „פתח מחדש“, tap → Food with the „Opens Food“
    node) is the footer of **every** hero variant:
    - RING: under the rings;
    - FASTING: under `FastingSplitHero` / `FastingCard`, in the same card;
    - CALM: under the life-mode card, with the life mode's rule for numbers (Sick/Break show no target: „אכלת N“ only).
  - F78 E2 adds: in FASTING (both `Fasting` and `KitchenClosed`) and in CALM, „Opens Food“, „Add food“ and, on a closed
    day, „Day closed ✓ · Reopen“ exist, each one tap.
  - FR-V51: step 1 anchors to the Food footer's „+ הוסף“ in every variant."

### G-3 · S2 · The macro rings need carbs and fat targets that Kalil does not have
- **Where:** spec FR-V20 RING ("three macro rings of 42 dp, each with a name and „85/140 ג׳“"); plan §2 `RingCluster`; copy
  `macro_amount`, `hero_a11y` (%5$d of %6$d carbs, %7$d of %8$d fat); F78 G1; mockup `01-home.png` (120/200, 40/65).
- **Problem:**
  - The only macro target in 1.9.3 is `ProfileEntity.proteinTargetG` (`ProfileEntities.kt:32`).
  - There is no carbs or fat target anywhere: no field, no `:core` rule (searched `core/src/main` and `app/src/main`).
  - A ring and a "120/200" need a denominator. Inventing one is a new nutrition calculation shown to the user, which
    contradicts:
    - "every number on screen comes from data Kalil already stores";
    - D-101 (`docs/nutrition-method.md` is the single source of „איך קליל מחשב“);
    - CLAUDE.md (calculations in `:core`, test-first).
  - The spec gives no rule, so the builder would either guess or block.
- **Fix:**
  - "FR-V20 / plan §2:
    - the protein ring fills against `proteinTargetG` („85/140 ג׳“);
    - carbs and fat show grams only („120 ג׳“), as a small bar or a dot in the macro colour, with no ring fill and no
      denominator;
    - copy `macro_amount` is kept for protein; add `macro_grams` „%d ג׳“ / „%d g“; `hero_a11y` drops %6$d and %8$d
      („פחמימות 120 גרם, שומן 40 גרם“).
  - The mockup's 120/200 and 40/65 go into spec §E as item 16.
  - If the owner wants carbs and fat targets, that is a new `:core` rule with a `nutrition-method.md` section and a
    decision. Log it in `ops/questions.md` as assumed (no targets), to confirm."

### G-4 · S2 · Today's header loses the visible gear, the three small rings and two chips; tap counts change
- **Where:** spec FR-V12 (Today keeps ‹ ›, 📅 and ⋮; "each keeps its tap count (avatar → ⋮)"); ux §1 header; F78 G5;
  design-system §R "Header".
- **Problem:** The 1.9.3 header (`TodayScreen.kt` `Header`/`HeaderRow`/`HeaderChips`, :808-1031) has more than the avatar
  menu:
  1. **A visible ⚙ Settings button**, 1 tap (:964-967, comment "R-17 / A-09: Settings has its own visible gear (P5)").
     In ⋮ it becomes 2 taps.
  2. **`TripleRings`**: the log, water and move mini-rings, which are live data. Tapping them opens the rings legend, 1 tap
     (:957-962, `rings_legend_open`). The legend explains those three rings (`RingsLegend`, :1314-1319: log %, water %,
     move %). 1.9.4 puts „מה הטבעות אומרות“ in ⋮ (2 taps), explaining rings that no longer exist. The one-time
     `rings_hint` (:839-853, T478) points at them too.
  3. **`LifeModeChip`** (Sick/Travel/Break; one tap to change, :930/1033-1044). It is not mentioned.
  4. **The "Tomorrow · planned" / "Planned" words on a day ahead** (`HeaderChips`, :1012-1019, FT2-09). Not mentioned.
  5. **The week chip** shows only on today and not while paused (:1022-1028). It "moves into the hero card's top row",
     which is specified for RING only. In FASTING the chip has no place (see G-2).
  - Also, `ScreenHeader` allows "≤ 2 actions or one chip". 📅 + ⋮ uses both, so ⚙ cannot come back without a rule change.
- **Fix:**
  - "FR-V12, Today:
    - the subtitle row is ‹ date 📅 › (in 1.9.3 📅 already sits in the date's FlowRow, :922) plus the life-mode chip and
      the planned-day words;
    - the two header actions are ⚙ (1 tap, as 1.9.3) and ⋮ (life mode, „שאל את Claude“, „נמחקו לאחרונה“, „האוכל שלי“,
      „מה הטבעות אומרות“).
  - `TripleRings` is dropped: its three numbers live in the hero and the water and movement tiles.
  - The legend is rewritten for `RingCluster` (the calorie ring, the over-lap, protein against its target, carbs and fat
    in grams) and keeps `rings_legend_*` keys where the words still fit. Tapping the macro rings opens it (1 tap; the
    calorie ring's tap stays the full view). `rings_hint` points at the macro rings.
  - The week chip sits in the top row of the RING and FASTING heroes (none in CALM, as 1.9.3 pauses it).
  - T660's function table lists each of these rows. F78 G5 is rewritten to match."

### G-5 · S2 · The save-moment table promises a change bar for fast start/end; D-88 does not journal them
- **Where:** spec FR-V40 row "Fast start / end … Change bar (D-89) yes"; T691 "Start, end and edit keep their 1.9.3
  behaviour and journal entries"; T671 "close day, fast start/end, edits, undo/redo".
- **Problem:**
  - D-88: "Every user-visible data write is journaled **except the fast's own controls** (start, end, time edits: their
    controls are their Undo, owner R10 2026-12-04)".
  - The journal treats `fast_log` as derived and never reverts it (`core/journal/JournalTables.kt:70-71`).
  - No change bar entry exists for a fast start or end. The table's "yes" can only be met by journaling the fast, which
    reverses an owner ruling, and T691's "journal entries" do not exist.
- **Fix:**
  - "FR-V40 row Fast start / end: FAB — · hop — · ring transition · change bar **— (D-88: the fast's own controls are its
    undo)**.
  - T691: 'Start, end and edit keep their 1.9.3 behaviour (not journaled, D-88)'.
  - T671: remove fast start/end from the change-bar wiring.
  - F80 G2: assert that a fast start writes no journal row."

### G-6 · S2 · `ChartSeries` puts FASTED before the 008 A-4 rule and applies it to water and steps
- **Where:** plan §3.1 "Day kind" order (2. `FASTED` → value 0 before 4. pending photos); `DayInput`; spec FR-G03 table;
  SC-G3 "a FASTED day is a 0"; F81 B1/M1.
- **Problem:**
  1. **The 008 A-4 rule.** `DayHistory.mark` (`core/history/DayHistory.kt:41-47`) says "a FASTED row on a day with food
     reads as no state", and FASTED counts only with `pendingPhotos == 0`. The plan's order would draw a real 0 for a day
     that has food or a waiting photo, which is the exact R81 failure ("a chart misleads").
  2. **The scope.** `ChartSeries.daily(days: Map<LocalDate, DayInput>, …)` is used for water and steps too, where a
     fasted day's water and steps are real values, not 0.
  3. **"Today (not over)" is undefined.** Does a today closed as COMPLETE or FASTED still count as TODAY?
- **Fix:**
  - "plan §3.1: the food kind reuses `DayHistory.mark` (or its predicate) so FASTED means a FASTED state with no live
    entry and no pending photo. Order: TODAY (the logical today, always, whatever its state), then PENDING, FASTED,
    PARTIAL, LOGGED, EMPTY.
  - The kind table applies to calories and protein only. Water and steps use value present → LOGGED, today → TODAY,
    no value → EMPTY; a day state never zeroes them.
  - SC-G1 adds:
    - a FASTED state with an entry → LOGGED with its kcal;
    - a FASTED state with a pending photo → PENDING;
    - water on a FASTED day → its real ml."

### G-7 · S2 · Progress has no default topic, so the 1.9.3 2-tap paths are not defined
- **Where:** spec FR-V22, D-107 (topic order קלוריות · משקל · צעדים · חלבון); plan §4.1 („כל השקילות“ and „שקילה“ under
  Weight only; "the „עוד“ menu keeps „צומות קודמים“", no topic named); ux §4; F83 G5 "„צומות קודמים“ in 2 taps".
- **Problem:**
  - 1.9.3 Progress opens on Weight (`ProgressScreen.kt:130-131`, `initialTab = ProgressTab.WEIGHT`, DR-35). From the
    Progress tab, three paths are each 2 taps:
    - log a weight („רשום משקל“, :217-221);
    - „כל השקילות“ (`MoreSection`, :545-558);
    - „צומות קודמים“ (T463; `MoreSection` on the Weight tab).
  - Workouts is also 2 taps (Progress › Workouts tab).
  - If 1.9.4 opens on קלוריות, the first match the order suggests, then weigh-in, weigh-ins and workouts become 3 taps,
    and past fasts depends on where „עוד“ sits. The spec never says which topic opens first or whether the choice is
    remembered, so SC-V8 cannot be checked.
- **Fix:**
  - "FR-V22: Progress opens on the last topic used (`rememberSaveable` + process death), first time משקל (keeps DR-35 and
    every 1.9.3 2-tap path).
  - The „עוד“ section (`MoreSection`: „כל השקילות“, „צומות קודמים“) sits at the end of **every** topic.
  - The „שקילה“ pill sits under the Weight topic.
  - „אימונים ←“ sits under צעדים.
  - The workouts path from Progress (1.9.3: 2 taps) is logged in the T660 table as Progress › צעדים › „אימונים ←“ = 3, or
    Today › Movement tile = 1. Ask the owner at the end (assumed: accepted, because Movement is 1 tap from Today)."

### G-8 · S2 · More › צום disappears when fasting is off; spec and D-110 disagree
- **Where:** spec FR-V24 tiles "צום (when fasting is on)"; FR-V23 / D-110 / F82 G3 "Fasting off … More › צום opens
  `SettingsRoute(MY_DAY)`, as today"; ux §9/§10.
- **Problem:**
  - In 1.9.3 the צום row is always in More (`ui/more/MoreScreen.kt:66-74`, `moreItems` filters only CLAUDE and MED) and
    opens Settings › MY_DAY (`KalilApp.kt:928/935`).
  - Turning fasting **on** is done there. A tile shown only when fasting is on removes the 1-tap way to turn it on
    (More › הגדרות › היום שלי = 2), and F82 G3 cannot pass.
- **Fix:**
  - "FR-V24: the צום tile is always shown. Fasting on → `FastingDest`; off → `SettingsRoute(MY_DAY)` (as 1.9.3), with the
    subtitle „כבוי“.
  - The Claude tile keeps 1.9.3's condition (`ui.claude`: shown once Claude is set up).
  - F83 G5 / F82 G3 assert both states."

### G-9 · S2 · Add's „הזן ידנית“, „האוכל שלי“ and „הדבק“ have no place; the two tiles are ambiguous
- **Where:** spec FR-V31 ("two tiles, **צלם** (primary) and **Claude**, plus the field's scan icon"); ux §3; copy
  `add_way_snap` / `add_way_claude`; T674; F80.
- **Problem:**
  - 1.9.3 Add (`ui/add/AddFoodScreen.kt:301-323`) has:
    - the Claude split row „צלם ב-Claude | הדבק“ (`ClaudeSplitRow`, with the paste highlight, 007 FR-M16/M17);
    - „הזן ידנית“ (`capture_manual`, tag `method-manual`);
    - „האוכל שלי“ (T412).
  - "צלם" and "Claude" are both the Claude camera in Kalil (D-52: photos are recognised in Claude). It is unclear which
    tile is Paste, and Manual and My foods are not mentioned.
  - Manual stays reachable through the FAB sheet, but from inside Add it would be lost (SC-V8, P8 "two ways"), and the
    `method-manual` tests would have nothing to find.
- **Fix:**
  - "FR-V31: the two way tiles are the 1.9.3 split row restyled:
    - **צלם** = `CaptureMethod.CLAUDE` (`capture_claude`, primary);
    - **הדבק** = `CaptureMethod.PASTE` (`capture_paste_claude`, highlighted after a Claude visit as in 1.9.3).
  - Under them, two chips stay: „הזן ידנית“ (`method-manual`) and „האוכל שלי“.
  - The scan icon stays in the field.
  - Drop `add_way_claude`; `add_way_snap` = the existing `capture_claude`."

### G-10 · S2 · Three new a11y keys would break the SC-H3 and F-D94 selectors
- **Where:** copy `fab_add_cd` („הוסף · לחיצה ארוכה מצלמת ב-Claude“), `tile_water_again_a11y` („שוב %1$s, %2$s מ״ל“),
  `header_menu_cd`; spec SC-V1, F78 G6 ("SC-H3 is green with its selectors").
- **Problem:**
  - The FAB is found by `capture_open_menu` "Log something" in 16 test files (FT3-05, F-D94, D02, `F171…`, the `Eventually`
    helper).
  - F65 J16 asserts `hasContentDescription("Log again: Water · 330 ml")` (`drinks_add_again_cd`,
    `F65HomeBudgetTest.kt:338`).
  - The avatar menu is found by `cd_avatar_menu` in five tests.
  - New texts on these nodes change the selectors the spec says stay. The copy rule ("reuse existing strings where they
    exist") already forbids it.
- **Fix:**
  - "copy.md: drop `fab_add_cd`, `tile_water_again_a11y` and `header_menu_cd`.
  - The FAB keeps `capture_open_menu`. The long-press is announced through `onLongClickLabel` plus the existing TalkBack
    custom action, as `CaptureFab` does today.
  - The water tile keeps `drinks_add_again_cd`.
  - ⋮ keeps `cd_avatar_menu`, reworded in he/en only if every test using it changes in the same commit (list them in the
    T660 screen map)."

### G-11 · S2 · `T613WhatMovedTest` cannot stay green with FR-V51
- **Where:** T692 "The 1.9.0 tips (`coach_1…3`) and `T613WhatMovedTest` stay green"; spec FR-V51 („הראה לי“ starts the walk).
- **Problem:**
  - `F65_U2 FR-H60 the card - Got it, and Show me walks the three tips` (`T613WhatMovedTest.kt:104-117`) clicks
    `moved_show` and asserts `coach_1`, `coach_2`, `coach_3` and `coach_done`.
  - With FR-V51, the same button starts the three-step `WalkOverlay` with `walk_*` strings.
  - Also, `coach_1` is CoachMark 2's text today (`TodayScreen.kt:1652` `else -> R.string.coach_1`), which G-19 moves to
    `coach_fab`.
- **Fix:**
  - "T692: F65_U2 changes on purpose (FR-V51 / D12-01 named in the commit): „הראה לי“ starts the walk, „הבא“ × 2, then
    „סיום“ ends it and calls `onDone`.
  - The `coach_1…3` strings stay in the resources only if something still shows them. Otherwise they are deleted in the
    same commit (CopyLint unused-key rule).
  - The rest of T613 (visibility A-16, off the main thread, restore) stays green unchanged."

### G-12 · S2 · The Vico marker cannot hold the persistent selection that plan §3.2 describes
- **Where:** plan §3.2 Selection ("a Vico `CartesianMarker` with an empty label … `CartesianMarkerVisibilityListener` →
  `onSelect(index)`"; drag via `CartesianMarkerController.rememberShowOnPress(consumeMoveEvents = true)`); §3.2 Motion
  ("bars grow … staggered left → right; the line draws in 1,000 ms"); §6 ("On selection, the readout recomposes alone,
  never the plot"); spec FR-G05.
- **Problem:**
  1. **The API names exist** in `compose-android-3.3.1` (`CartesianMarkerController$Companion.rememberShowOnPress(boolean
     consumeMoveEvents)`, `CartesianMarkerVisibilityListener.onShown/onUpdated/onHidden`,
     `VerticalAxis.rememberEnd`, `decoration.HorizontalLine`, `ColumnCartesianLayer.ColumnProvider`,
     `rememberVicoScrollState(scrollEnabled)`). But show-on-press hides the marker on release: `onHidden` fires.
     FR-G05 wants:
     - the selection kept after the finger lifts;
     - a second tap on the same day clearing it;
     - the other columns dimmed to 30 %.
     None of that is Vico state.
  2. **Dimming needs the plot to redraw** (a new `ColumnProvider` per selection), so "never the plot" is not achievable as
     written.
  3. **No built-in animation.** Vico has no staggered per-column grow and no line draw-on. Its host animates the model
     difference as a whole.
  4. **The pre-build note is imprecise.** P-29 says "Vico 3.3.1 has no `Interaction.Pointer`". That is true, but
     `compose.cartesian.marker.Interaction` exists with `Press`, `Move`, `Tap`, `LongPress`, `Release`, so a custom
     `CartesianMarkerController` is possible.
- **Fix:**
  - "plan §3.2:
    - the selected index is Compose state in `KalilChart` (`rememberSaveable`);
    - `onShown` / `onUpdated` set it, and `onHidden` is ignored;
    - a press on the selected index clears it;
    - the persistent crosshair on lines uses `persistentMarkers`;
    - dimming is a `ColumnProvider` keyed by the selected index. The model does not change, so there is no diff animation
      on selection.
  - §6 reads: 'selection redraws the plot without a model update; the readout recomposes'.
  - Bar growth is a per-column fraction read from an `ExtraStore` key that a Compose `Animatable` drives (KalilMotion.value,
    staggered by `stagger`). The line draw-on is a clip reveal (`Modifier.drawWithContent` + `clipRect`) over the host.
    Both are no-ops under reduce-motion.
  - The T669 spike proves the persistent selection, the drag and the dimming first."

### G-13 · S3 · Copy: two keys already exist, three plurals lack the Hebrew "two" form
- **Duplicates:**
  - `meal_later` exists („בהמשך היום“ / "Later today", `values/strings.xml:36`, used by `MealSlotSection.kt:114`);
  - `consistency_title` exists (`:1620`, en "Days logged"; he „ימים עם רישום“).
  Re-adding them is a duplicate-resource build error, or a silent text change for 1.9.3 screens. Fix: reuse
  `consistency_title` as it is; name the timeline chip `meal_later_chip` „בהמשך“ / "Later".
- **Plurals.** The copy rule says one / two / many. Missing:
  - `hero_meals_left`: add „שתי ארוחות נשארו“;
  - `tray_count`: add „שני פריטים“;
  - `meal_more_items`: add „עוד שניים“.
  `readout_bucket` carries counts but is written as one sentence for any n, which is fine; keep it as it is.

### G-14 · S3 · Water: the day header and „שינויים“ of the 1.9.3 area are not placed
- 1.9.3 Water draws `DayHeader(state, previousDay, nextDay, withKcal = false)` (`ui/areas/AreaScreens.kt:136`) and 🕒
  „שינויים“. Water follows `SelectedDay`, which is how F81 G4's "water → Water on that day" works.
- ux §6 lists back, title, the goal and the bubble only.
- Fix: "ux §6 / FR-V23: the subtitle row is ‹ date › (48 each) and the header action is 🕒 „שינויים“, as 1.9.3 Water, in
  the same tap counts".

### G-15 · S3 · `ChartFullDest` cannot open "at „איך נקבע היעד“", and the RING shared element has no visible target
- The route is `ChartFullDest(topic, range)` only (plan §3.4).
- The ring tap (FR-V20, F78 G4) must land on a section far below the chart. `SharedKeys.RING` today lands on the first
  `TargetCard` (`ProgressScreen.kt:318-326`).
- Fix: "`ChartFullDest(topic, range, section: String? = null)`; `TARGET` scrolls to „איך נקבע היעד“ on first composition
  (restored from the route after process death). The RING element binds to that section's first target card; with
  reduce-motion, a fade".

### G-16 · S3 · `BubbleMood` time bands at the edges
- **Close-day reminder off.** The close-day reminder can be off: `closeDayMinute == null`
  (`core/day/CloseDay.kt:49-54`, "the minute it really rings, null = off").
- **Late close-day times.** It can sit after midnight inside the logical day.
- **Early close-day times.** It could fall before 11:00.
- Fix: "plan §5:
  - bands are computed in minutes relative to `dayStartHour` (as `CloseDay.absorbs` does);
  - close-day off → the default 21:00;
  - a close-day time at or before 11:00 (relative) → no COMPANION band (MORNING then SLEEPY).
  - Tests: off, 00:30 with day start 4, and 10:30.
  - FR-V41's empty-day bands use the same function."

### G-17 · S3 · `FastWeek` and the fasting tile action are not defined for every fast
- **Gaps:**
  - a day with two fasts (an EARLY one and a planned one);
  - a fast that crosses midnight;
  - cut-off mode (`FastState.Open` / `KitchenClosed`, `core/habits/Fasting.kt:34-48`);
  - D-57: a broken EARLY fast is not a failure.
- **Tile action.** The tile's „התחל“ / „סיים“ is "by state" with no table.
- **Fix:** "plan §3.5 `FastWeek`:
  - a fast belongs to the logical day it started;
  - the best outcome of the day wins (FULL > SHORT);
  - FULL = `FastResult.COMPLETED`; SHORT = BROKEN or ENDED (neutral words);
  - ACTIVE = RUNNING;
  - cut-off nights count from `fast_log` like any other row.
- **Tile action, reusing `FastActions` as `FastingCard` does:**
  - `Eating` / `Open` → „התחל“ (start now);
  - `Fasting` / `KitchenClosed` → „סיים“;
  - another day → no action (as 1.9.3 pills)."

### G-18 · S3 · The FAB on Progress and More with a closed today asks at the first "+", not "when the capture starts"
- FR-V11 gives hide rules only for Food and Today.
- On Progress and More, a capture for a closed today reaches Add, and the D-94 question comes from `DayClosedException` at
  the first "+" (`AddFoodViewModel.kt:537-541`). FR-V31 and F80 E2 promise it "when the capture starts".
- Fix: "FR-V11: on Progress and More the FAB captures through `rememberDayCapture` with today's `TodayUiState` (the
  activity-scoped `TodayViewModel` already backs the Water and Weight areas, `AreaScreens.kt:116-122`), so the question
  comes first. F77 G3 adds the closed-today case."

### G-19 · S3 · CoachMark 2: "key `coach_fab`" means two different things
- The LazyColumn key is `coach_cards` (`TodayScreen.kt:718`). The text is `coach_1` (:1652). The spec says "CoachMark 2
  gets a new key `coach_fab`" (FR-V20 row 10, T672, F78 G2) and copy calls `coach_fab` a string.
- Fix: "the LazyColumn key stays `coach_cards` (the 1.9.3 order); CoachMark 2's text becomes the new string `coach_fab`;
  F78 G2 asserts the text, not a new key".

### G-20 · S3 · Today's tiles at font scale ≥ 1.5
- `TodayLayoutPolicy` already returns `columns = 1` from font scale 1.5 (`ONE_COLUMN_FROM`).
- FR-V20 says the 2×2 tiles "grow in height". At 200 % a 2-column tile with a Hebrew name, a value and an action pill
  will cut text.
- Fix: "tiles use `TodayLayout.columns` (one column at ≥ 1.5, the weight span rule then moot); `P5LargeTextLayoutTest`
  covers it".

### G-21 · S3 · Tile actions on another day
- 1.9.3 shows the water, weigh-in and workout pills only on today (`TodayScreen.kt:728-733`, `takeIf { state.dayOffset ==
  0 }`).
- ux §1 "Viewing another day … the tiles show that day" does not say whether the actions or the new fasting action show.
- Fix: "tile actions only on today (as 1.9.3); the fasting tile shows its state only on today and no action on other days".

### G-22 · S3 · Area screens: the change bar and the 60 dp bottom pill share the bottom
- FR-V10's stack and padding rule is written for the tabs (the pill). Area screens have no nav but a 60 dp primary pill
  (FR-V23), and the change bar shows there (it is in the Scaffold's bottom bar on every route but Add,
  `KalilApp.kt:403-412`).
- Fix: "FR-V23: on area screens the change bar floats directly above the bottom pill; content padding = the measured stack
  (pill + bar + 16 + inset), the same `KalilScaffold` measurement".

### G-23 · S3 · `MotionScheme.expressive()` changes M3 components, not `KalilMotion`
- The `KalilMotion` KDoc ("a later swap … changes nothing visible", `KalilMotion.kt:4-6`) is about Kalil's own tokens.
- The scheme swap changes the springs of every M3 component that reads `MaterialTheme.motionScheme`: sheets, menus,
  segmented buttons, switches, the FAB menu. "T662 proves it with the existing motion tests" will not see that.
- Fix: "T662 lists the M3 components on Kalil's screens that read the scheme, and re-records their goldens with the reason.
  Any M3 component that shows a value (a progress indicator) keeps a damping-1.0 spec (FR-V03 'data never bounces')".

### G-24 · S3 · The empty-state actions must name their existing writers
- „כמו אתמול בבוקר“ and „הערכה גסה“ (FR-V41, ux §12) are new entry points to writes.
- Fix: "„כמו אתמול בבוקר“ = the 006 repeat-yesterday path for the BREAKFAST slot (journaled, D-94 ask); „הערכה גסה“ opens
  the 008 close-day sheet's rough sizes (no new write path). F83 G1 asserts one journal group per tap."

### G-25 · S3 · More's new rows: „צומות קודמים“ is a sheet, and „גבה עכשיו“ needs a definition
- **„צומות קודמים“.** FR-V24 calls it "the T463 route". It is `FastHistorySheet` (`ProgressScreen.kt:142`), not a route.
- **The backup row is new.** More has no backup row in 1.9.3, so `MoreViewModel` needs the last-backup time and
  `backupBroken`.
- **„גבה עכשיו“ is undefined.** It could run a backup or open Settings › BACKUP; the 1.9.3 `BackupBanner` opens
  Settings › BACKUP (`TodayScreen.kt:633`).
- Fix: "„צומות קודמים“ opens `FastHistorySheet` over More (tag `more_past_fasts`); the backup row (tag `more_backup`) opens
  Settings › BACKUP, and in the warning style its button „גבה עכשיו“ does the same as Today's banner (one rule, one
  action)".

### G-26 · S3 · New user-visible rules are missing from `docs/nutrition-method.md`
- The walk minutes (⌈remaining ÷ 100⌉, cap 90), the goal progress formula, "near target ±10 %" and "protein ≥ 90 %" are
  shown to the user.
- D-101 makes `nutrition-method.md` the single source of „איך קליל מחשב“.
- Fix: "T690 adds them to §3/§5 of `nutrition-method.md` (and to the Constants table where a named constant exists, with
  `MethodConstantsTest`)".

### G-27 · S3 · `GoalProgress` edge rules
- **The start weigh-in.** "start = the first weigh-in on record" can be an unconfirmed outlier.
- **A wrong mode name.** ux §7 says "maintenance or gain", but `Mode` is `{LOSS, MAINTENANCE}` (`TargetCalculator.kt`).
- Fix: "start = the first **confirmed** weigh-in; ux §7 reads 'maintenance' only; a test with an unconfirmed first
  weigh-in".

### G-28 · S4 · Plan §4 names `FastingCard` in `FastingHero.kt`
- It is in `ui/today/HabitCards.kt:60`.

### G-29 · S4 · The shape scale already has 28 and 32
- `KalilShapeScale.largeIncreased` = 28 and `extraLarge` = 32 (`Shape.kt:17-18`).
- Reuse them (`CardShape = largeIncreased`; sheets `extraLarge`) instead of adding `tile` and `sheet` (ponytail). Only
  `fab = 22` and `hero = 40` are new.

### G-30 · S4 · `dataSpatial` is still named
- plan §3.2 Motion, T662, and ux §1 and §6 name `dataSpatial`; plan §1.3 says none is added.
- Write `KalilMotion.value()` everywhere.

### G-31 · S4 · Keyboard and switch access on the chart need a focusable node
- `onPreviewKeyEvent` fires only on a focused node. Add `Modifier.focusable()` with a visible focus ring and a TalkBack
  custom action pair (previous / next day) for switch access (FR-G06).

### G-32 · S4 · "Missing protein" is not null in the data
- Quick-calories items store `proteinG` 0, not null.
- Define `missingProtein` = an entry with kcal > 0 and protein + carbs + fat = 0.

### G-33 · S4 · `waterStrong` and `movementStrong`
- These `KalilDataColors` fields (`KalilDataColors.kt:24-25`) are asserted by `ThemeQualityTest` ("white on
  waterStrong", "movementStrong text").
- T661 says which role they delegate to (`button` / `text`) so the test keeps its meaning.

## Rejected candidate findings
- **R-a: the new tones fail contrast or ΔE in the other four themes.** Rejected.
  - Measured all 30 schemes (`KalilSchemes.kt`): every light text tone and every dark accent is ≥ 4.5:1 on `surface`,
    `background`, `surfaceContainerLow` and `surfaceContainer`, and every accent is ≥ 3:1.
  - ΔE to each scheme's primary is ≥ 12 except weight. Weight is ΔE 6.7 vs KALIL dark mint, 10.9 / 11.8 vs OCEAN; it is
    exempt as `weightTrend` in `SHADES`, and stays exempt if the field delegates.
  - The KNOWN_CLOSE pairs stay above their 7.5 floor: food/claude 8.9 light and 9.7 dark; water/carbs 10.9; water/fasting
    10.3 and 11.9; protein/fasting 9.1 and 11.0.
  - Accent on track: lowest is movement 3.44 on `#EEE8DA`.
- **R-b: the Vico API in plan §3.2 does not exist.** Rejected: every named type and function is in `compose-3.3.1` (G-12
  is about behaviour, not names).
- **R-c: the YEAR steps range needs Health Connect history reads (a new permission).** Rejected: steps are stored per
  day in `step_day`; days before Kalil was installed are EMPTY dots.
- **R-d: the walk's "seen" flag is a new DataStore key (against "no new DataStore key").** Rejected: `DeviceLocalStore`
  is a no-backup properties file, not DataStore.
- **R-e: a FAB on Progress or More saves silently into a closed day (S1).** Rejected: `ChangeWriter` → `DayLockGuard`
  refuses it and the ask follows; only the timing differs (G-18).
- **R-f: F77 B1 "the nav is absent on area screens" contradicts FR-V10.** Rejected: 1.9.3 shows the bar only on
  top-level routes (`KalilApp.kt:126`).
- **R-g: past days' targets use today's manual target.** Rejected: `DayTarget.kcal` behaves this way in 1.9.3 History
  too. The chart reuses the same rule, so it is not a 014 change.
- **R-h: the „מה זז“ card's numbers sit within 48 dp of the Today header bubble.** Rejected: it shows counts of changes,
  not calorie, weight, protein or BMI values.

## plan.md line refs re-checked
Checked against the code on 2026-12-07 (branch `014-pro-redesign`, `android/` = 1.9.3). Another agent's uncommitted T660
edit of `plan.md` adds "re-checked T660" marks; the results below agree with it.

| plan.md reference | Points at | Status |
|---|---|---|
| `FastingOngoing.kt` ~:159 `data_fasting` | `habits/FastingOngoing.kt:159` `.setColor(R.color.data_fasting)` | ✓ (path: `habits/`, not `ui/`) |
| `ReminderScheduler.kt` ~:375/514/537 `data_water` | `notify/ReminderScheduler.kt:375, 514, 537` | ✓ |
| `ClaudeNotifier.kt` ~:204 `data_claude` | `notify/ClaudeNotifier.kt:204` | ✓ |
| `KalilRing.kt:48` `caloriesOver` | `ui/components/KalilRing.kt:48` `overflowColor = KalilTheme.data.caloriesOver` | ✓ |
| `ui/theme/KalilTheme.kt:27` `MotionScheme.standard()` | `KalilTheme.kt:27` | ✓ |
| `KalilMotion.kt` ~:93 `rememberReduceMotion()` | `ui/theme/KalilMotion.kt:93` (`LocalReduceMotion` :89, `value()` :43) | ✓ |
| `KalilApp.kt` ~:417 `ShortNavigationBar` | `ui/KalilApp.kt:417` (items :422; `showBottomBar` :126) | ✓ |
| `FoodSelection.kt` ~:135 FAB | `ui/food/FoodSelection.kt:135` `BoxScope.CaptureFab(capture)`; the composable is `ui/components/CaptureFab.kt:54`; drawn at `FoodDayScreen.kt:342`; `rememberDayCapture` :159 | ✓ |
| `AreaScreens.kt` ~:75 `AreaScaffold` | `ui/areas/AreaScreens.kt:75` (`BubbleTitle` :87) | ✓ |
| `KalilBubble.kt` ~:94 `BubbleSize` | `ui/components/KalilBubble.kt:94-98` | ✓ |
| `HomeCards.kt` ~:118 `HomeAreaCards` | `ui/today/HomeCards.kt:118` | ✓ |
| `HomeCards.kt` `waterPill` ~:201 | `ui/today/HomeCards.kt:201` | ✓ |
| `ProgressScreen.kt` ~:332 `ChartRange` | `ui/progress/ProgressScreen.kt:332` | ✓ |
| `ProgressScreen.kt` ~:335 `windowed` | `ProgressScreen.kt:335` | ✓ |
| `ProgressScreen.kt` ~:483 LTR provider | `ProgressScreen.kt:482-483` | ✓ |
| `ProgressScreen.kt` ~:462 scrub tick (pre-build P-40) | `ProgressScreen.kt:462` `SEGMENT_FREQUENT_TICK` | ✓ |
| `SharedTransitions.kt` ~:56 `KalilNavTransitions` | `ui/navigation/SharedTransitions.kt:56` (`SharedKeys` :29) | ✓ |
| `TodayScreen.kt` ~:615–745 the list | `ui/today/TodayScreen.kt:610` LazyColumn, header item :615, `footer` :745 | ✓ |
| `TodayScreen.kt` ~:765 `captureActions` | `TodayScreen.kt:765` | ✓ |
| `KalilApp.kt` ~:927/935 More › צום | `openMoreItem` :927, `section = MY_DAY` :928, `FASTING ->` :935 | ✓ |
| plan §4 "`ui/today/FastingHero.kt` (`FastingSplitHero`, `FastingCard`)" | `FastingSplitHero` in `FastingHero.kt`; `FastingCard` in `ui/today/HabitCards.kt:60` | ✗ file (G-28) |
| `core` sources named in §3.1/§3.5 (`history/DayHistory.kt`, `today/WeekSeries.kt`, `trend/WeightTrend.kt`, `logicalday/LogicalDay.kt`, `target/DayTarget.kt`, `habits/Walking.kt`, `habits/FastHistory.kt`, `today/TodayHeader.kt`) | all exist under `core/src/main/kotlin/app/kalil/core/` | ✓ |
| `ui/movement/MovementCharts.kt` "reads the movement repo's daily history" | `MovementViewModel.kt:116` → `MovementRepository.history(30)` (`movement/MovementRepository.kt:368`) | ✓ (the 30 is the VM's window; the repository takes any span) |
| `BackupAge.stale` | `core/backup/DataIntegrity.kt:22-27` (24 h; never backed up = not stale) | ✓ |
| `SelectedDay.jumpTo` / `HistoryViewModel` | `ui/today/TodayViewModel.kt:1277/1313`; `ui/diary/HistoryViewModel.kt:79` | ✓ |
