# Screen map and function table (014, T660) → v1.9.4

**Written by:** T660 STEP 0, 2026-12-07, from the 1.9.3 code on branch `014-pro-redesign` at `5b493ff` (= `main` after the
1.9.3 merge + the 014 docs). Every route was walked from the `NavHost` in `ui/KalilApp.kt` (~:478–889), every sheet and
dialog from a search of `ModalBottomSheet` / `AlertDialog` / `BasicAlertDialog` / `DropdownMenu` under `ui/`, and every
moving selector from the tests under `android/app/src/test` (there is no `androidTest` source set in this project).
**Binding with the spec:** this file is the list SC-V1 and the tasks point at ("selectors may move only as the T660
screen map lists"); SC-V8 is checked against §3 at T687. **Aligned with the binding Amendments A-1…A-37 (`tasks.md`;
A-1…A-33 at commit `d53659b`, A-34…A-37 from this map's own function table; header fixed at T688, drift D14-10)** — where an Amendment settles a place or a label, this map follows it and names it.

**Legend — change:**
- **unchanged:** no visible change beyond what the theme already gives every screen.
- **restyle (tokens only):** the new colour roles, shapes (FR-V02), type roles and sheet shape (FR-V30) reach it through
  the theme; no layout or behaviour change, no new FR. Settings, onboarding, medication, „שינויים“, „נמחקו לאחרונה“, about
  and recovery are in this group by rule.
- **restyle:** same parts and behaviour, re-laid out to an FR (new header, tiles, colours).
- **rebuild:** the screen's layout is new (its route and ViewModel stay: plan §4 "restyle before rebuild; routes and
  ViewModels stay").
- **new:** a route that does not exist in 1.9.3.

**Selector rule used below:** a selector "stays" when the same string resource sits on the node in its new place (the test
finds it unchanged). It "moves" when the node or its text changes; each move names the tests that change in the same
commit as the screen task. Tap **counts** never change (SC-V1); §3 checks them.

---

## 1. Routes

| # | Route (file) | What it shows in 1.9.3 | 1.9.4 owner FR | Change | Test selectors that move (→ where) |
|---|---|---|---|---|---|
| R1 | `TodayRoute` (`today/TodayScreen.kt`) | Header (greeting, ‹ date ›, 📅, week chip, life-mode chip, the three small rings → legend, ⚙ Settings, avatar menu: Settings, life mode, „שאל את Claude“, „נמחקו לאחרונה“, „האוכל שלי“; one-time rings hint), `backup`, `sleep_line`, CoachMark 0, `what_moved`, `safety_card`, `hero` (RING / FASTING / CALM; pending-photos line; protein line + med chips; `CalcLink`), CoachMark 1, `past`/`ahead`/`next`, `spotlight`, `coach_cards` (CoachMark 2), `areas` (four full-width cards Food · Water · Weight · Movement with one pill each), `med`, `status`, `footer` (close / reopen day). **No FAB** (011 FR-H05). | FR-V12, V20, V11, V13, V40, V50, V51 | **rebuild** (header, hero = `RingCluster` = calorie ring + protein ring only (A-3) with the Food part — the Food part is in **every** hero variant, RING, FASTING and CALM (A-2) — 2×2 tiles incl. the new fasting tile, tile actions on today only (A-21)); the other keyed items restyle | **Move (on purpose):** `T612NavigationTest` D01 — "Log something" on home 0 → 1 (D-109). **Move (node):** the Food card's `a11y_area_card` cd „Food, … Opens Food“ (`F65HomeBudgetTest`, `T611HomeTest`, `T608FoodAreaTest`, `T612NavigationTest`, `TodayRound3FixesTest`, `F132DoubleDoneTest`, `T416HistoryTest`, `F171TrayStepRecreateTest`) → the hero's Food part, **same string** (the „Opens Food“ node, kept by FR-V20); `area_quick_add_cd` „Add food“ (F65 G3/J4, `T611HomeTest`, `T612aDayLockUiTest` …) → the Food part's „+ הוסף“, same cd; `day_locked_pill` „Day closed ✓ · Reopen“ (`T612aDayLockUiTest` F-D94) → the hero footer, same text (copy's new `day_closed_row` has the same words). Water card cd „Water, 1.3 of 2.5 L. Opens Water“ (`T611HomeTest`, `T612NavigationTest`, `F126DoubleTapNavTest`, `F15BentoTodayTest`) → the water tile, same `a11y_area_card` cd; the pill „Log again: Water · 330 ml“ (`drinks_add_again_cd`; F65 J16, `T611HomeTest`, `T414DrinksTodayTest`, `T612aDayLockUiTest`, `TodayRound3FixesTest`) → the water tile's „+N“, **same cd** (the tile keeps `drinks_add_again_cd`; `tile_water_again_a11y` is dropped, A-10). „Weigh in“ (`area_quick_weigh`; F65, `T611HomeTest`, `T610AreasTest`) and „+ Workout“ (`area_quick_workout`; F65, `T461DetailSheetsTest`) → tile actions, same words (`tile_weight_action`, `tile_move_action`). „Weight, …“ / „Movement, …“ card cds (`T461DetailSheetsTest`, `F08FirstWeighInHomeTest`, `F15PolishTest`, `F15BentoTodayTest`, `P5LargeTextLayoutTest`) → tiles, same cd. **Header (A-4, A-10):** ⚙ „Settings“ (`F126DoubleTapNavTest`) **stays** a visible header button (1 tap); the avatar cd „Settings and life mode“ (`cd_avatar_menu`; `T407AmountShownTest`, `DR04RecentlyDeletedFlowTest`, `T460SnapAppTest`, `F01OnboardingFlowTest`, `ReauditFixesTest`) **stays** on ⋮ (`header_menu_cd` dropped); the life-mode chip and „Tomorrow · planned“ keep a visible place (subtitle or hero top row). **Moves:** „Explain the rings“ (`rings_legend_open`, the OnClick label `F136HomePolishTest` reads on the small `TripleRings`) → the hero's 48 dp „מה הטבעות אומרות“ control, same click label; the legend's content is rewritten for the cluster (`T478StreakRingsWordsTest` legend texts move with it where words change); the rings hint (`rings_hint`, `T478`, golden `today_rings_hint`) points at that control; „This week: 3 of 3“ + its cd (`TodayPolishUiTest`, `T478StreakRingsWordsTest`) → the hero's top row in every hero variant (A-4), same strings; „Previous day“ / „Next day“ / „Calendar: go to any day“ / the date „Nov 7, 2026“ (`TodayRound2FixesTest`, `TodayT419FixesTest`, `F04TodayDaysTest`, `T416HistoryTest`, F65 J19) → the subtitle row, same strings. `T611HomeTest` "at 360 dp the first viewport shows the hero, the next step and at least 3 cards" keeps its meaning with Food counted as the hero's Food part + 2 tiles (the hero is taller; T667 re-measures). `T645BubblePlacementTest` row 10 (Today normal: none → HEADER by time band, D-104); row 11 unchanged; a new row "Today normal with the dose card → no header bubble" (A-1). F78 E2 gains the FASTING / CALM „Opens Food“ / „Add food“ / „Day closed ✓ · Reopen“ checks (A-2). Goldens: every `today_*`, `home_*`, `morning_cards`, `components_rings`, `components_cards` re-record. |
| R2 | `FoodRoute` (`food/FoodDayScreen.kt`, `FoodMeals.kt`, `FoodSelection.kt`) | Top bar „אוכל“ + „שינויים“ + 📅 (Past days → `PastDaysRoute` sheet); day row ‹ „היום · N קק״ל“ ›; the D-94 locked line; one section per meal: „+“ (Add to X), usual chips (⋮ › „אל תציע“), „בא לי לנשנש“, „צלם לאחר כך“, „כמו אתמול“, „העתק להיום“ (past day), select, row ⋮ (edit, move, copy, delete, save as meal), 012 item rows, pending photo „ממתין לפרטים“, „לא אכלתי“ undo; MEDIUM `empty_bubble` (013 A-3); `DayTotals`; footer (close day); **the app's only FAB** (`CaptureFab`, hidden on a day ahead, a closed day and in selection mode); selection bars. | FR-V21, V12, V41, V11 | **rebuild** (`MealTimeline`, day summary + macro bar, header bubble, 24 dp gap); item rows, menus, selection and D-94 unchanged | **Move:** the FAB leaves the screen for `KalilScaffold` — „Log something“ (`capture_open_menu`; `TodayRound3FixesTest` FT3-05, `T612aDayLockUiTest` F-D94, `T608FoodAreaTest`, `T612NavigationTest` D02, `F171TrayStepRecreateTest`, `ComponentBehaviorTest`, `LoggingFlowTest`, `T453ClaudeFeedPolishTest`, the `Eventually.kt` helper and 7 more files, 16 in all) **stays**: the frame FAB keeps `capture_open_menu`, the long-press via `onLongClickLabel` (`fab_add_cd` dropped, A-10); the rigs that compose `FoodDayScreen` alone must host the scaffold FAB (`rig.Food` / `FoodWired`). `P509FoodFabClearanceTest` (the last control clears the FAB) → the measured bottom stack of FR-V10. `T645BubblePlacementTest` row 14 (entries: none → FOOD header, D-104) and E7 (empty: MEDIUM → LARGE 160, header dropped, FR-V41). **Stay:** „Add to Lunch“ (`add_to_meal_cd`, `T612NavigationTest` D02), „Changes“, „Past days“, „Previous day“, `DAY_LOCKED_TAG`, „More options: Soup“ (row ⋮), „I want a snack“, „Snap for later“ (`T608FoodAreaTest`, `F42SnapNowTest`), the 012 item-row cds (`T629*`). Goldens `food_*` re-record. |
| R3 | `ProgressRoute` (`progress/ProgressScreen.kt`) | Title; segmented tabs **Weight · Target · Workouts · Insights** (opens on Weight, DR-35); Weight: line chart (2W/1M/3M/All, `SharedKeys.WEIGHT`, LTR inside RTL, scrub tick), `Summary` tiles, „רשום משקל“, an „עוד“ section (`MoreSection`: „כל השקילות“ → `WeighInsSheet` / editor, „צומות קודמים“ → `FastHistorySheet`), the unconfirmed-weigh-ins note, `MaintenanceCard`, `RegainNote`, empty PROGRESS bubble; Target: weekly targets with reasons + `CalcLink` (`SharedKeys.RING`); Workouts: `WorkoutsCard`; Insights: `ConsistencyCard`, „לצפייה בשבוע שלך“ (Story), `WeeklySummaryCard`, `PatternsCard`. | FR-V22, G01–G08, D-107, D-110 | **rebuild** (topic selector + `KalilChart` + the topic card list of plan §4.1; **opens on משקל**, last topic kept in memory only; a „עוד“ row section at the end of every topic: „כל השקילות“, „צומות קודמים“, „אימונים“ — A-7) | **Move:** `ProgressTabsTest` (tab labels „Target“, „Workouts“, range „2W“) → the topic selector + ranges „שבוע · חודש · 3 חודשים · שנה“ and the Calories full view (D-110); `ChartRangeTest` (the 1.9.3 `ChartRange` / `windowed`, replaced by `:core ChartSeries`) → its three cases (window, longer-than-data, goal line kept or dropped) must be re-expressed against `ChartSeries` / `KalilChart` in T666, not deleted; `T463PastFastsTest` and `T479ProgressMoreTest` („More“, „Past fasts“, „All weigh-ins“, scroll position, 200 %) → the „עוד“ rows at the end of every topic (A-7: same labels, same 1 tap; `T479`'s "More" heading stays); `T645BubblePlacementTest` row 19 + E2/E3 (none with a trend → PROGRESS header, D-104). **Stay:** `T604DeleteFromEditorTest` `weight_delete` (the weigh-in editor is reused). Goldens `progress*` re-record. |
| R4 | `MoreRoute` (`more/MoreScreen.kt`) | `TopAppBar` „עוד“ + one list, rows tagged `more_<item>`: Claude (once set up, unread dot), Water, Weight, Movement, Medication (module on), צום (→ `SettingsRoute(MY_DAY)`), שינויים, נמחקו לאחרונה, האוכל שלי, הגדרות, על קליל. | FR-V24, V12 | **rebuild** (header bubble SETTINGS by band, 3×2 tiles, list, backup row → Settings › BACKUP, „צומות קודמים“ row → `FastHistorySheet` (A-25); the צום tile **always** shows — off → MY_DAY with „כבוי“, on → `FastingDest` (A-8); Claude tile keeps its 1.9.3 condition) | **Stay if tagged the same:** `moreTag(item)` (`T612MoreTest`, `T612NavigationTest`, `D1108ClosedDayRowMenuTest`, `TodayRound2FixesTest`, `F53FirstDoseTest`, `MoreScreenshotTest`) — the tiles and rows keep `more_<item>`; the new rows get `more_backup` / `more_past_fasts`. `T612MoreTest` "every row is one 48 dp tap" and "Hebrew RTL 200 %" keep their meaning over tiles + rows. Goldens `more`, `more_plain` re-record. |
| R5 | `WaterDest` (`areas/AreaScreens.kt` ~:116, `today/WaterCard.kt`) | `AreaScaffold` (back, „שתייה“ + WATER bubble in the title, 🕒 שינויים) + `DrinksCard`: his cups (`DrinkCups.visible`), „+ last“, „Other…“ (drink sheet), „−“ remove last, „Edit cups“ (`CupsEditor`), today's drinks (row → editor), the week. | FR-V23, V12, G01 | **rebuild** (`AreaHero` glass, `KalilChart(WATER)`, bottom pill; keeps its ‹ date › subtitle and 🕒 „שינויים“, A-14) | **Move:** „Other…“ (`drinks_other`) → „עוד“ (`water_more`) in `T610WaterAreaTest` / `T414DrinksTodayTest` where they tap it. **Stay:** cup cds (`drinks_add_cup_cd`), „Edit cups“ (`water_edit_cups` = same words), remove-last cd, „Changes“. `T645BubblePlacementTest` row 15 (WATER in the header; size → HEADER 56). Goldens `area_water`, `water_sheet` re-record. |
| R6 | `WeightDest` (`areas/AreaScreens.kt` ~:147) | `AreaScaffold` (no bubble), `WeightChart`, LARGE WEIGHT empty bubble (E6), „שקילה“, weigh-in rows → `WeighInEditor`, `WeightDialog` (typed). | FR-V23, G01–G08, V12 | **rebuild** (the chart card is the hero, „הדרך ליעד“, ± steppers, 24 dp gap) | `T645BubblePlacementTest` row 16 (none → WEIGHT header, D-104); E6 stays. **Stay:** „Weigh in“ (`T610AreasTest`), `WeightDialog`'s „Weight“ field + „Save“ (F65), `weight_delete`. Goldens `area_weight*` re-record. |
| R7 | `MovementDest` (`areas/AreaScreens.kt` ~:231) | `AreaScaffold` + MOVEMENT bubble, `StepsWeekContent` (steps + 7 days), „connect steps“ link, „+ אימון“ → `WorkoutDialog`, `WorkoutsCard` (walking bar, micro, workouts + editor, „מהשעון“), `WatchLinkRow`. | FR-V23, G01, V12 | **rebuild** (steps ring hero, walk minutes, `KalilChart(STEPS)`) | `T645BubblePlacementTest` row 17 (HEADER size). **Stay:** „+ Workout“ (`T610AreasTest`), `T625WatchRowTest`, `MovementHistoryCardTest`, `F50WalkingBarTest` (the walking bar stays in `WorkoutsCard`). Goldens `area_movement`, `workouts_card_watch`, `tile_sheet_steps` re-record. |
| R8 | `MedDest` (`areas/AreaScreens.kt` ~:317, `med/MedicationScreen.kt`) | The medication area: dose log, next dose, side effects, tasks, visit summary (`VisitSummaryRoute`), its menus and dialogs. | P13 (no 014 FR; FR-V50 for the card → area element) | **restyle (tokens only)**, never a bubble | none (`med_*` tags stay). Goldens `med_*` may re-record for tokens only. |
| R9 | `ClaudeRoute` (`claude/ClaudeFeedScreen.kt`) | The Claude feed: cards with actions (`actionsJson`), quick replies, feedback, `EditProposalDialog`, empty THINKING (E1), connection state. | FR-V42 | **restyle** (header with THINKING bubble + status, filter chips, data chips from `cardJson`) | `T645BubblePlacementTest` E1 stays. `T453ClaudeFeedPolishTest` keeps its texts. Goldens `claude_feed*` re-record. |
| R10 | `SettingsRoute(section)` (`settings/SettingsScreen.kt`) | The hub and places BACKUP, GOAL, REMINDERS, MY_DAY (fasting lives here), WORKOUTS, PHOTO_AI, APPEARANCE, ADVANCED, MEDICATION; deep links by `SettingsSection`. | — (FR-V23 links „הגדרות צום“ to MY_DAY) | **restyle (tokens only)** | none (`T645` rows 24–30 stay). Goldens `settings_*` may re-record for tokens. |
| R11 | `AddFoodDest` (`add/AddFoodScreen.kt`) | ✕ „סיום“, „הוספת מזון · לצהריים ▾“ (MealPicker), the search field with the scan icon (FR-W61), the Claude split row „צלם ב-Claude | הדבק“, „הזן ידנית“, usual-now (with „כמו אתמול“), yours, filter chips, results with „+“, quick kcal, „לא מצאת?“, the tray (count, last change + „בטל“, „סרוק עוד“, „סיום“). No nav, no change bar. | FR-V31, V30 | **restyle** (drawn as a sheet; „מה אכלת?“ + meal chip; two way tiles = the split row restyled: **צלם** = `CaptureMethod.CLAUDE` (`capture_claude`) and **הדבק** = `PASTE` (`capture_paste_claude`), then „הזן ידנית“ and „האוכל שלי“ (A-9); floating 64 dp tray); D-90 logic unchanged | **Node move, same strings:** the split row „Snap in Claude“ / „Paste“ (`T504AddFoodBankTest`, `T477EmptyFavoritesTest`, `T460SetupScreenTest`) → the two way tiles with the same labels (A-9; `add_way_claude` dropped); `method-manual` stays. **Stay:** „Scan a barcode“ (F65 J4), „Done“ (`tray_done`), `add-quick`, `pick-add-*`, „Log X, the usual amount“, „Lunch: 4 added …“, „Remove X“. Goldens `add_food*` re-record. |
| R12 | `ReviewDest` (`add/ReviewProposalScreen.kt`) | Review of a Claude / pending entry, `ItemEditDialog`. | — | restyle (tokens only) | none |
| R13 | `BarcodeDest` (`add/BarcodeScreen.kt`) | Scan, lookup, „רשום“, not-found ways. | — | restyle (tokens only) | none |
| R14 | `ClaudeMealDest` (`claudemeal/ClaudeMealScreen.kt`) | The imported `kalil` block, problem screen (OOPS). | — | restyle (tokens only) | none (`T645` rows 35–36 stay) |
| R15 | `ManualEntryDest` (`add/ManualEntryScreen.kt`) | Manual entry. | — | restyle (tokens only) | none |
| R16 | `MyFoodsDest` (`library/MyFoodsScreen.kt`) | „האוכל שלי“ list, rename, amount sheet. | — (More tile FR-V24) | restyle (tokens only) | none |
| R17 | `MyFoodEditDest` (`library/MyFoodEditScreen.kt`) | The food / meal / recipe form, `SaveClashDialog`. | — | restyle (tokens only) | none |
| R18 | `StoryDest` (`story/StoryScreen.kt`) | One Weekly Story. | — (reached from Progress › Calories, FR-V22) | restyle (tokens only) | none |
| R19 | `AboutDest(page, section)` (`about/AboutScreen.kt`) | „על קליל“: WHAT, CALC („איך קליל מחשב“ at a `CalcSection`), BRAND. | — | restyle (tokens only) | none (`about_*` tags stay) |
| R20 | `SafetyCheckDest` (`safety/SafetyCheckScreen.kt`) | The 013 safety check (no bubble). | — | restyle (tokens only) | none |
| R21 | `RecentlyDeletedDest` (`deleted/RecentlyDeletedScreen.kt`) | „נמחקו לאחרונה“ (30 days, restore). | — | restyle (tokens only) | none |
| R22–R28 | `OnboardingRestoreRoute`, `OnboardingFolderRoute`, `OnboardingSetupRoute` (+ `LowGoalDialog`), `OnboardingSafetyRoute`, `OnboardingDayRoute`, `OnboardingRemindersRoute`, `OnboardingPhotoRoute` (`onboarding/*`) | Restore, backup folder, profile and goal, safety check, „היום שלי“, reminders + battery, the Claude photo step. | — | restyle (tokens only) | none (`T645` rows 3, 5, 7, 9 stay) |
| R29 | `CorruptDataRoute` (outside the graph, `MainActivity.kt` ~:187; `corrupt/CorruptDataScreen.kt`) | 012 recovery screen and its two dialogs. | — | restyle (tokens only) | none |
| R30 | `NewerDataScreen` (`MainActivity.kt` ~:174) | Data from a newer version. | — | restyle (tokens only) | none |
| R31 | **`ChartFullDest(topic, range)`** (new, `ui/components` / `ui/progress`) | — | FR-G07, V50 | **new** | new tests only (SC-G2 table = plot) |
| R32 | **`FastingDest`** (new, `ui/fasting/FastingAreaScreen.kt`) | — (fasting had no area; More › צום → `SettingsRoute(MY_DAY)`) | FR-V23, D-110 | **new** | `T463PastFastsTest`'s „Past fasts“ list now lives here too (the Progress row stays, question 7) |

**Frame (not a route):** `Scaffold.bottomBar` in `KalilApp.kt` ~:404–455 — the change bar (`ChangeBarHost`, hidden in the add
flow) over `ShortNavigationBar` (~:417). 1.9.4 → `KalilScaffold` (FR-V10/V11, **rebuild**). Selectors: the nav items are
found as `hasText(label) and isSelectable()` (`T612NavigationTest` F65_G2 and others) — the pill must keep each label in
semantics and the selectable role, also icon-only at ≥ 1.5 (FR-V10); `nav_more_unread_cd` stays on „עוד“;
`CHANGE_BAR_TAG` stays. The clipboard dialogs at ~:301/~:321 (Claude import) are **restyle (tokens only)**.

## 2. Sheets, dialogs and menus

| # | Sheet / dialog (file) | Opened from (1.9.3) | 1.9.4 owner FR | Change | Selectors that move |
|---|---|---|---|---|---|
| S1 | „+“ sheet (`components/CaptureFab.kt` via `KalilFabMenu`; entries = `TodayScreen.kt` `captureActions` ~:765) | Food's FAB only | FR-V11, V30 (D-109) | **restyle** (same 8 entries, same order); opened from the frame FAB on all four tabs | „What to log?“ (`capture_sheet_title`, `T612NavigationTest` D02 asserts no sheet between) stays; `SNAP_TAG`, entry labels `capture_*` stay |
| S2 | Rings legend (`RingsLegend`, `TodayScreen.kt` ~:1309) | the header's small rings, the one-time hint | FR-V12, A-4 | restyle; content rewritten for the cluster; **entry moves** to the hero's 48 dp „מה הטבעות אומרות“ (1 tap) | click label `rings_legend_open` kept (R1) |
| S3 | Today avatar menu (`DropdownMenu`, `TodayScreen.kt` ~:955) | avatar | FR-V12, A-4, A-10 | restyle (⋮ keeps the five items, cd `cd_avatar_menu`; ⚙ stays beside it) | none |
| S4 | `ConsistencySheet` (`today/ConsistencyChip.kt`) | the header week chip | FR-V20 (hero top row) | restyle | none |
| S5 | `HistoryCalendarRoute` / `HistoryCalendarSheet` (`food/HistorySheet.kt`) | Today 📅 | FR-V12 | restyle (sheet shape) | none |
| S6 | `PastDaysRoute` / `DiaryScreen` (`diary/DiaryScreen.kt`) | Food 📅 | FR-V21 | restyle (sheet shape) | none (`T416HistoryTest` „Past days“ stays) |
| S7 | `DayTimelineSheet` (`TodayScreen.kt` ~:1693) | ring long-press | FR-V20 | restyle | none |
| S8 | `StatusSheet` (`today/StatusSheet.kt`) | the status line | FR-V20 (`status`) | restyle | none (`STATUS_LINE_TAG`) |
| S9 | `LifeModeSheet` (`lifemode/LifeModeSheet.kt`) | avatar menu, life-mode chip | FR-V12 | restyle (tokens + sheet) | none (`T645` row 47) |
| S10 | `CloseDayRoute` / `CloseDaySheet` + `PendingMenu` (`closeday/CloseDaySheet.kt`) | Today / Food footer, the pending line, the 21:00 card | FR-V32 | **restyle** (32 corner, ticks, CLOSED MEDIUM, „היום נסגר ✓“) | none (`T645` row 43 stays) |
| S11 | `WaterSheet` (drinks / „אחר“, `today/WaterCard.kt` ~:76) and `CupsEditor` (~:380) | Water area „Other…“, „Edit cups“; the „+“ sheet's שתייה opens the area | FR-V23 | restyle (sheet shape) | „Other…“ → „עוד“ (R5) |
| S12 | `WeightDialog` (`components/WeightDialog.kt`) | home „שקילה“, Weight area, „+“ sheet | FR-V23 | **restyle** (± 0.1 steppers added; typed stays first) | none („Weight“, „Save“ stay) |
| S13 | `WeighInEditor` / `WeighInsSheet` (`progress/WeighInsSheet.kt`) | Weight area rows, Progress „כל השקילות“ | FR-V23, V22 | restyle (tokens + sheet) | none (`weight_delete`) |
| S14 | `WorkoutDialog` (`movement/WorkoutDialog.kt`), `WorkoutsCard`'s editor dialog | home „+ אימון“, Movement, „+“ sheet | FR-V23 | restyle (tokens + sheet) | none |
| S15 | `FastHistorySheet` (`today/FastingHero.kt` ~:133) | Progress „צומות קודמים“ | FR-V23 (FastingDest list), V22, A-7, A-25 | restyle; also from Progress „עוד“ on every topic, More „צומות קודמים“ and `FastingDest` | none („Past fasts“ stays) |
| S16 | `BreakFastDialog`, `CheckInSheet`, `SnackSheet` (`today/HabitCards.kt`), `CravingSheet` (`food/FoodHosts.kt`) | the fasting hero, next step, craving chip | FR-V20 (restyled hero / next step) | restyle (tokens + sheet) | none („I want a snack“, „Wait 10 min with water“ stay) |
| S17 | `DoseSheet` (`today/MedicationCard.kt`), `MedicationMenu`, `DeleteDialog`, `ExtraDoseDialog`, `DoseEditSheet`, `FirstDoseDialog`, `CareCardSheet`, `SideEffectSheet`, `MedTasksSection` and `MedicationForm` dialogs (`med/*`) | the med card and area | P13 | restyle (tokens only), no bubble | none |
| S18 | `EditEntrySheet` + `ItemMenu` (`edit/EditEntrySheet.kt`), row ⋮ `RowMenu` (`components/EntryRow.kt`) | Food rows, „שינויים“ rows, Review „הזן ידנית“ | FR-V21 (item rows unchanged) | restyle (sheet shape) | none |
| S19 | `MoveCopyDialog`, `QuickSaveDialog`, `DeleteAllDialog`, `SaveMealDialog` (`today/TodayEntries.kt`), the selection bars (`food/FoodSelection.kt`) | Food selection / ⋮ | FR-V21 | restyle (tokens only) | none |
| S20 | `MealPicker` (`components/MealPicker.kt`) | Add's meal chip, move / copy | FR-V31 | restyle (sheet) | none |
| S21 | `ChangesSheet` (`changes/ChangesSheet.kt`), `ChangeBarHost` | „שינויים“ (Food, areas, More, the bar) | D-89 (FR-V10 places the bar) | restyle (tokens only) | none (`CHANGE_BAR_TAG`, `T645` E8) |
| S22 | `DayLockDialogHost` (`daylock/DayLockDialog.kt`) | a food capture on a closed day | FR-V31 (D-94 as today) | restyle (tokens only) | none |
| S23 | `SnapSourceSheet`, `HandoffPreviewDialog`, `HandoffWorkedDialog` (`claudemeal/SnapHandoff.kt`); `ClaudeGuideDialog`, `ClaudeProjectSetupDialog` (`claudemeal/ClaudeGuide.kt`); the two Claude-clipboard dialogs (`KalilApp.kt` ~:301/~:321) | Claude capture | — | restyle (tokens only) | none (`T645` row 44) |
| S24 | `WhatsNewDialog` (`settings/WhatsNew.kt`) | first start of a version | FR-V51 (offers the walk once; T683/T692) | restyle | none |
| S25 | Settings dialogs: `RestoreListDialog` + 3 backup dialogs (`BackupSettings.kt`), `TimeDialog` (`ReminderSettings.kt`), `ExerciseDialog` (`MovementSettings.kt`), `ClaudeSyncSettings` dialog | Settings | — | restyle (tokens only) | none |
| S26 | `RenameDialog`, `AmountSheet` (`library/MyFoodsScreen.kt`), `SaveClashDialog` | My foods | — | restyle (tokens only) | none |
| S27 | `EditProposalDialog` (`claude/ClaudeFeedScreen.kt`) | a correction card | FR-V42 („עדכן“ only) | restyle (tokens only) | none |
| S28 | `LaterMenu` (`today/MorningCards.kt`) | the morning cards | FR-V20 (`next`) | restyle (tokens only) | none |
| S29 | **Walk overlay** (`WalkOverlay`, new) | „מה זז“ › „הראה לי“, What's new 1.9.4 | FR-V51 | **new** | new tests only |

**Counts:** 32 routes (30 in 1.9.3 + 2 new) and 29 sheet / dialog / menu groups (≈ 60 composables). Route changes:
rebuild 8 (Today, Food, Progress, More, Water, Weight, Movement + the frame), restyle 2 (Add, Claude), restyle (tokens
only) 20, new 2.

---

## 3. SC-V8 function table — every 1.9.3 item on Today, Food, Progress and More

**How taps are counted:** from the tab's own screen, already open (scrolling and typing are not taps, 004 P10). A tab
switch from Today adds 1 to both columns equally, so it is left out unless the 1.9.4 place is on another tab or route
(then the column says so). "=" means equal, "−1" fewer. **⚠** marks a count that would grow with the spec as written —
each is either settled by an Amendment (named) or logged in `ops/questions.md` (v1.9.4 #5–#7) with a recommended option
that keeps the count; **none is accepted as growth.**

### 3.1 Today (the tab = home)

| # | 1.9.3 item (code) | 1.9.4 place | Taps 1.9.3 | Taps 1.9.4 | |
|---|---|---|---|---|---|
| T1 | ‹ previous day (`cd_previous_day`) | header subtitle ‹ (also a swipe, P5) | 1 | 1 | = |
| T2 | › next day | header subtitle › | 1 | 1 | = |
| T3 | Greeting + date (`Greeting.forHour`, `formatDay`) | header title + subtitle | 0 | 0 | = |
| T4 | 📅 calendar (`history_open_calendar` → `HistoryCalendarRoute`) | header action 1 (📅) | 1 | 1 | = |
| T5 | Week chip „השבוע: X מתוך Y“ → `ConsistencySheet` | hero card's top row | 1 | 1 | = |
| T6 | Life-mode chip (only when a mode is on) → `LifeModeSheet` | header subtitle row (A-4) | 1 | 1 | = |
| T7 | The three small rings (log · water · move) → rings legend | the hero's 48 dp „מה הטבעות אומרות“ (A-4; content rewritten for the cluster) | 1 | 1 | = |
| T8 | One-time rings hint „הקש על הטבעות להסבר“ → legend | one-time hint pointing at the hero control (A-4) | 1 | 1 | = |
| T9 | ⚙ Settings (own visible gear, R-17 / A-09) | visible ⚙ in the header (A-4) | 1 | 1 | = |
| T10 | Avatar › „הגדרות“ | ⋮ › „הגדרות“ (cd `cd_avatar_menu`) | 2 | 2 | = |
| T11 | Avatar › „מצב חיים“ | ⋮ › „מצב חיים“ (cd `cd_avatar_menu`) | 2 | 2 | = |
| T12 | Avatar › „שאל את Claude“ (`coach_menu`) | ⋮ › „שאל את Claude“ (cd `cd_avatar_menu`) | 2 | 2 | = |
| T13 | Avatar › „נמחקו לאחרונה“ | ⋮ › „נמחקו לאחרונה“ (cd `cd_avatar_menu`) | 2 | 2 | = |
| T14 | Avatar › „האוכל שלי“ | ⋮ › „האוכל שלי“ (cd `cd_avatar_menu`) | 2 | 2 | = |
| T15 | Backup banner „תקן“ (`backup`) | `backup`, same banner | 1 | 1 | = |
| T16 | Sleep line (dismiss / open) (`sleep_line`) | restyled, same place | 1 | 1 | = |
| T17 | CoachMark 0 / 1 / 2 („הבא“, „דלג“) | restyled; CoachMark 2 text → `coach_fab` | 1 | 1 | = |
| T18 | „מה זז“ › „הראה לי“ (the three tips) | „מה זז“ › „הראה לי“ = the walk (FR-V51); tips kept | 1 | 1 | = |
| T19 | „מה זז“ dismiss | same | 1 | 1 | = |
| T20 | Safety card actions (`safety_card` → `SafetyCheckDest`, dismiss) | same, restyled | 1 | 1 | = |
| T21 | Hero ring tap → Progress (opens on its Weight tab) | ring tap → Calories full view at „איך נקבע היעד“ (D-110); the weight chart is one tap away on the Weight tile | 1 (Progress) | 1 (full view) | = (the target: 2 → 1, −1) |
| T22 | Hero ring long-press → `DayTimelineSheet` | same | 1 | 1 | = |
| T23 | Pending-photos line → close-day / Claude round | inside the hero, same | 1 | 1 | = |
| T24 | „איך זה מחושב?“ (`CalcLink`) | under the hero | 1 | 1 | = |
| T25 | Med protein-first line + protein-gap chips (module on) | inside the hero under the macro rings | 1 | 1 | = |
| T26 | FASTING hero: start / end / edit start / edit end (`FastingSplitHero`, `FastingCard`) | same hero (restyled) + the new fasting tile „התחל / סיים“ | 1 | 1 | = |
| T27 | `FastingCard` line under the ring while eating / open | under the macro rings | 1 | 1 | = |
| T28 | CALM hero (life-mode card) and its actions | same | 1 | 1 | = |
| T29 | `next`: usual chip „כרגיל“ (F65 G3, J3) | `next` (`NextActionCard`) „כרגיל · N“ | 1 | 1 | = |
| T30 | `next`: „צלם“ / „Snap in Claude“, „Something else“ → Add, water, weigh-in, „לסגור את היום“, „בא לי לנשנש“ (J11) | same card, restyled | 1 | 1 | = |
| T31 | `past`: „הוסף“ for that day; `ahead`: „חזרה להיום“ | same | 1 | 1 | = |
| T32 | `spotlight` (workout / meal / micro „done“) | same | 1 | 1 | = |
| T33 | Food card body → Food („Opens Food“) | hero's Food part → Food (same cd), in every hero variant (A-2) | 1 | 1 | = |
| T34 | Food card summary „בוקר 520 · צהריים —“ | hero footer, per-meal line | 0 | 0 | = |
| T35 | Food card „+ הוסף“ → Add food (shown day; „Add food“ cd) | hero Food part „+ הוסף“ (every variant, A-2) | 1 | 1 | = |
| T36 | Food card on a closed day „היום סגור ✓ · פתח מחדש“ | hero footer „פתח מחדש“ | 1 | 1 | = |
| T37 | Water card body → Water | water tile body | 1 | 1 | = |
| T38 | Water „+N“ (last drink again, J16) | water tile „+N“ | 1 | 1 | = |
| T39 | Weight card body → Weight | weight tile body | 1 | 1 | = |
| T40 | „שקילה“ → `WeightDialog` (F65: 2 taps to save) | weight tile „שקילה“ | 1 (2 to save) | 1 (2 to save) | = |
| T41 | Movement card body → Movement | movement tile body | 1 | 1 | = |
| T42 | „+ אימון“ → `WorkoutDialog` | movement tile „+ אימון“ | 1 | 1 | = |
| T43 | (fasting: no tile; start/end only from the hero) | new fasting tile body → `FastingDest`; „התחל / סיים“ | — | 1 | new |
| T44 | `med` card → `MedDest` / its dose sheet | same | 1 | 1 | = |
| T45 | `status` line → `StatusSheet` → a row's action | same | 1 (2) | 1 (2) | = |
| T46 | `footer`: „סיים את היום“ / „פתח מחדש“ | same | 1 | 1 | = |
| T47 | Snackbars („בטל“, quick-calories two actions) | same | 1 | 1 | = |
| T48 | The „+“ sheet from home (1.9.3: Food tab + FAB) | frame FAB on Today | 2 | 1 | −1 |
| T49 | Each „+“ sheet entry from home (Claude / Paste, Add food, Barcode, Manual, Craving, Drinks, Weight, Workout) | frame FAB › entry | 3 | 2 | −1 |
| T50 | Claude camera by FAB long-press from home | frame FAB long-press | 2 | 1 | −1 |
| T51 | Change bar „בטל“ / „שינויים“ | the bar above the pill | 1 | 1 | = |

### 3.2 Food (the tab)

| # | 1.9.3 item | 1.9.4 place | 1.9.3 | 1.9.4 | |
|---|---|---|---|---|---|
| F1 | „שינויים“ (`food_changes`) | header action 1 | 1 | 1 | = |
| F2 | 📅 „ימים קודמים“ → `PastDaysRoute` | header action 2 | 1 | 1 | = |
| F3 | ‹ / › day | day summary row ‹ › (+ swipe) | 1 | 1 | = |
| F4 | Day row „היום · 1,130 קק״ל“ | day summary „1,130 מתוך 1,950 קק״ל“ + macro bar | 0 | 0 | = |
| F5 | Locked line „היום סגור ✓ · פתח מחדש“ | the same row | 1 | 1 | = |
| F6 | Meal „+“ (Add to X) → Add food for that meal | „+ הוסף“ on the now card; a later meal: a tap on the card; a logged meal keeps its „+“ | 1 | 1 | = (the spec must keep a „+“ on logged meals — they are in 1.9.3; listed for T670) |
| F7 | Usual chip „כרגיל“ | now card „כרגיל · N“ (logged / later meals keep their chips) | 1 | 1 | = |
| F8 | Usual chip ⋮ › „אל תציע“ | same chip menu | 2 | 2 | = |
| F9 | „צלם לאחר כך“ (`snap_later`) | not named: FR-V21's now card has „צלם“ without saying which capture (A-9 makes Add's „צלם“ = Claude) | 1 | ? | ⚠ question 5 |
| F10 | „בא לי לנשנש“ (snack, from 14:00) | the snack card | 1 | 1 | = |
| F11 | „כמו אתמול“ (`repeat_add_cd`) | its meal card | 1 | 1 | = |
| F12 | „העתק להיום“ (past day) | its meal card | 1 | 1 | = |
| F13 | Select (checkbox) → selection bars (move, copy, delete, save as meal) | same | 1 (2) | 1 (2) | = |
| F14 | Row ⋮ › edit / move / copy / delete / save as meal | same (012 rows unchanged) | 2 | 2 | = |
| F15 | Item row → its editor (012 D11-06), **any item of the meal** | item rows; meals with more than 4 items fold behind „עוד N“ | 1 | 1 for items 1–4; **2 for the 5th and later** | ⚠ question 6 |
| F16 | Pending photo „ממתין לפרטים“ → review | same card | 1 | 1 | = |
| F17 | „לא אכלתי“ line → undo (`close_day_unskip_cd`) | same card | 1 | 1 | = |
| F18 | MEDIUM empty bubble | LARGE 160 + one sentence + two actions (FR-V41) | — | 1 | new actions |
| F19 | `DayTotals` | the day summary + macro bar | 0 | 0 | = |
| F20 | Footer „סיים את היום“ | same | 1 | 1 | = |
| F21 | FAB → „+“ sheet; long-press → Claude | frame FAB (same day context and hide rules) | 1 | 1 | = |

### 3.3 Progress (the tab; 1.9.3 and 1.9.4 both open on Weight — A-7)

| # | 1.9.3 item | 1.9.4 place | 1.9.3 | 1.9.4 | |
|---|---|---|---|---|---|
| P1 | Weight chart (`WeightChart`, scrub) | topic משקל (`KalilChart(WEIGHT)`), the default | 0 | 0 | = |
| P2 | Range 2W / 1M / 3M / All | range שבוע / חודש / 3 חודשים / שנה; older days in the full view's table (questions #3) | 1 | 1 | = |
| P3 | Summary tiles (trend, 30-day change) | the readout (+ the Weight full view's tiles) | 0 | 0 | = |
| P4 | „רשום משקל“ | the Weight topic's „שקילה“ pill | 1 | 1 | = |
| P5 | „עוד“ › „כל השקילות“ | „עוד“ rows at the end of every topic (A-7) | 1 | 1 | = |
| P6 | „עוד“ › „צומות קודמים“ (T463) | „עוד“ rows, every topic (A-7) | 1 | 1 | = |
| P7 | Unconfirmed weigh-ins note | under the Weight topic | 0 | 0 | = |
| P8 | `MaintenanceCard` „עבור לשמירה“ | under the Weight topic | 1 | 1 | = |
| P9 | `RegainNote` | under the Weight topic | 0 | 0 | = |
| P10 | Target tab: weekly targets with reasons | Calories full view › „איך נקבע היעד“: from the tab = topic קלוריות + „⤢“ (A-7's „עוד“ rows do not list it); from Today the ring is 1 (A-15) | 1 | **2** | ⚠ question 7 |
| P11 | Target tab › „איך זה מחושב?“ (`CalcLink`) | inside „איך נקבע היעד“ | 2 | **3** | ⚠ question 7 |
| P12 | Workouts tab (`WorkoutsCard`) | „עוד“ › „אימונים“ → Movement (A-7) | 1 | 1 | = |
| P13 | Insights: `ConsistencyCard` („ימים עם רישום“) | under every topic | 1 | 0 | −1 |
| P14 | Insights: „לצפייה בשבוע שלך“ (Story) | under קלוריות | 2 | 2 | = |
| P15 | Insights: `WeeklySummaryCard` | under קלוריות | 1 | 1 | = |
| P16 | Insights: `PatternsCard` | under every topic | 1 | 0 | −1 |
| P17 | Empty states (PROGRESS bubble) | the header bubble + FR-V41 chart empty line | 0 | 0 | = |

### 3.4 More (the tab)

| # | 1.9.3 row (`MoreItem`) | 1.9.4 place | 1.9.3 | 1.9.4 | |
|---|---|---|---|---|---|
| M1 | Claude (once set up; unread dot) | tile Claude (mint, dot), same visibility | 1 | 1 | = |
| M2 | Water | tile שתייה | 1 | 1 | = |
| M3 | Weight | tile משקל | 1 | 1 | = |
| M4 | Movement | tile תנועה | 1 | 1 | = |
| M5 | Medication (module on) | neutral tile „התרופה שלי“ | 1 | 1 | = |
| M6 | צום → `SettingsRoute(MY_DAY)` (always shown) | tile צום, always shown: off → `SettingsRoute(MY_DAY)` („כבוי“), on → `FastingDest` (A-8) | 1 | 1 | = |
| M7 | שינויים → `ChangesSheet` | list row | 1 | 1 | = |
| M8 | נמחקו לאחרונה | list row | 1 | 1 | = |
| M9 | האוכל שלי | tile (food roles) | 1 | 1 | = |
| M10 | הגדרות | list row | 1 | 1 | = |
| M11 | על קליל | list row | 1 | 1 | = |
| M12 | — | backup row (new; → Settings › BACKUP, `BackupBanner` style when `backupBroken`, tag `more_backup`, A-25) | — | 1 | new |
| M13 | — (past fasts were 2 taps via Progress) | „צומות קודמים“ row → `FastHistorySheet` (tag `more_past_fasts`, A-25) | 2 (from Today: Progress + row) | 2 (from Today: More + row) | = / new |

### 3.5 Water area (SC-V8 names it)

| # | 1.9.3 item (`DrinksCard`) | 1.9.4 place | 1.9.3 | 1.9.4 | |
|---|---|---|---|---|---|
| W1 | His cups (`DrinkCups.visible`), long-press shortcut, TalkBack actions | the cup buttons (water `button` role) | 1 | 1 | = |
| W2 | „+ last“ (again) | first list action | 1 | 1 | = |
| W3 | „Other…“ → drink sheet | „עוד“ | 1 | 1 | = |
| W4 | „−“ remove last | first list action | 1 | 1 | = |
| W5 | „Edit cups“ → `CupsEditor` | „ערוך כוסות“ under the buttons | 1 | 1 | = |
| W6 | Drink row → editor | today's list | 1 | 1 | = |
| W7 | The week (7 days) | `KalilChart(WATER)` with his goal | 0 | 0 | = |
| W8 | „שינויים“ (🕒) | header action (A-14) | 1 | 1 | = |
| W9 | ‹ date › (follows `SelectedDay`) | header subtitle (A-14) | 1 | 1 | = |

**Totals:** 51 Today + 21 Food + 17 Progress + 13 More + 9 Water = **111 rows**. New (no 1.9.3 count): 3 (T43, F18,
M12). Equal or fewer with the spec + Amendments A-1…A-33: **104** — fewer: T48, T49, T50 (the „+“ sheet from home),
P13, P16 (and the target via the ring from Today, T21: 2 → 1). The Amendments settled 12 rows the spec alone would have
grown or left without a place (T6–T9 by A-4, M6 by A-8, P1, P3–P9, P12 by A-7; the tested labels by A-10).
**Still ⚠ (would grow or have no named place): 4 rows** — F9 (`ops/questions.md` v1.9.4 #5), F15 (#6), P10 and P11 (#7).
With each question's option (a) every row is equal or fewer.
