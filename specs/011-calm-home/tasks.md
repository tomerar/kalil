# Tasks: calm home, safe changes (011) → v1.9.0

**Inputs:** [spec.md](./spec.md) (P14, FR-H01…H73, SC-H1…H6) · [plan.md](./plan.md) · [data-model.md](./data-model.md) ·
[ux-flows.md](./ux-flows.md) · [copy.md](./copy.md) · [research.md](./research.md) · [gaps.md](./gaps.md) (G-1…G-12) ·
[qa-flows.md](./qa-flows.md) (F60–F65) · [mockups.html](./mockups.html) · [design-research.md](./design-research.md)
(Material 3 Expressive, Android 16, conflicts C1–C5) · [handoff.md](./handoff.md) (tokens, states, motion) ·
`docs/reviews/2026-12-03_011-design-review.md` (design critique + WCAG audit) · `docs/design-system.md` §P.
Paths below are under `android/app/src/main/kotlin/app/kalil/` unless they start with `android/` or `specs/`.

**Status**: Ready after three gates:
1. **1.8.1 is released** (`specs/010-launch-readiness/`).
2. **The owner approves the mockups** (T600, OQ-6).
3. **STEP 0** is done: an EGM Goldfish review of spec + plan + data-model + ux-flows + tasks, plus a re-check of every
   G-id file:line on current `main` (gaps were made at b54662e). The artifacts go to `docs/reviews/`, and the
   accepted findings go into `## Amendments`, which is binding.

**Rules**
- **Schema 5 → 6, additive:** CREATE TABLE `change_journal` + 2 indices only. `MIGRATION_5_6` + test, `FROZEN_V6_SHA256`.
  Schema 5 stays frozen. The backup format is unchanged (stays 4); the journal is device-only (FR-H45). Use the
  `kalil-migration` skill.
- **Journal first, UI second:** no screen moves until every write goes through `ChangeWriter` (T601–T603) and the
  architecture test (R61) is green.
- **Regression-first:** before a function moves off Today, a UI test pins its 1.8 behaviour and tap count. The same
  test then runs against its 1.9 place (SC-H4). The red/green is logged in `ops/build-log.md` under "## v1.9.0 (011)".
- Pure logic (summaries, revert preconditions, grouping, tray totals, area-card summaries) lives in `:core`,
  test-first.
- UI per P1–P14, design-system §P and `kalil-screen`: he/en, 200 % font, TalkBack, 48 dp, RTL, „…“ quotes, light/dark.
  UI tests type input **one character at a time** (1.0.1 lesson).
- One task = one commit with the id; `[skip ci]` subjects; local gate (D-50). Medication stays behind P13 and the
  red line (D-80).

**Order:** T600 → T600a → T601 → T602 → T603 → T604 → T605 → T606 → T607 → T608 → T609 → T610 → T611 → T612 → T613 → T614.
T604 (swipe removal) may ship early as an alpha if the owner asks; it needs only the existing undo.

---

- [x] **T600 Mockups approved (OQ-6)** ✅ 2026-12-03, 15 screens, see spec › Clarifications
  - Files: `specs/011-calm-home/mockups.html` (15 screens, approved).
  - Steps: complete it to cover home, Food, add flow + tray (collapsed and expanded), the change bar (after a delete,
    after an undo, with "changed since", at 200 %), the changes sheet, More and the "what moved" card. Show each in
    light and dark, he and en, at 360 dp. Publish and ask the owner (AskUserQuestion, multiple choice) to approve or
    pick a variant per screen.
  - Accept: the owner's answer is recorded in spec › Clarifications with the date. Any change he asks for is copied
    into ux-flows.md / copy.md before T604.

- [ ] **T600a Compose BOM → material3 1.5 (Expressive APIs)** (design-research Verdict 1; D-31 "wait for material3 1.5
  stable" is now met: stable 2026-11-18)
  - Files: `android/gradle/libs.versions.toml` (`composeBom` 2026.09.00 → the first BOM that maps material3 1.5.x,
    expected 2026.12.00; confirm on the BOM mapping page), `ui/theme/` (`MaterialExpressiveTheme`,
    `MotionScheme.standard()`), any `LocalMotionScheme` use (removed in 1.5).
  - Steps: bump alone, build, run all tests and the screenshot suite; diff screenshots, and accept only intended
    changes. Confirm with the compiler which of `ShortNavigationBar`, `FloatingActionButtonMenu`, `FloatingToolbar`
    are still `@ExperimentalMaterial3ExpressiveApi`; experimental ones are used only behind one wrapper in
    `ui/components/`.
  - Accept: full gate green; screenshot diffs reviewed and logged; no visual change to 1.8 screens beyond the theme
    swap.

- [ ] **T601 `:core` journal model and revert rules** (FR-H40, H41; data-model §2, §4, §5)
  - Files: `core/src/main/kotlin/app/kalil/core/journal/` → `ChangeSummary.kt`, `Area.kt`/`Kind.kt`/`Source.kt`,
    `Revert.kt` (`canRevert`, `planRevert`), `ChangeGroup.kt` (grouping of rows into groups, newest first),
    `AreaSummaries.kt` (the one-line card summaries for home, from plain inputs). Tests under `core/src/test/...`.
  - Steps: write the tests first: serialization round trip, unknown `v`, the precondition (equal / changed / absent),
    revert of a revert = redo, a group with mixed tables, and a property test of random apply/revert sequences
    (fixed seed, 1,000 runs) on an in-memory model.
  - Accept: `./gradlew :core:test` green. The property invariants of plan §3 hold. No Android imports in `:core`.

- [ ] **T602 Schema 6: `change_journal`** (FR-H45; data-model §1, §6, §7, §8)
  - Files: `data/entity/ChangeJournalEntity.kt`, `data/dao/ChangeJournalDao.kt`, `KalilDatabase` (version 6, entity,
    `MIGRATION_5_6`), `android/app/schemas/.../6.json`, the frozen-hash test, `Migration5To6Test`,
    `JournalNotExportedTest`.
  - Steps: follow `kalil-migration`. The migration is exactly the 3 statements of plan §1. Add the masking of
    `change_journal.*Json` to crash reports and DB copies (as 009 does for the medication tables). In
    `RestoreService`, call `clearAll()` inside the restore transaction and set `DeviceLocalStore.journalResetAt`.
  - Accept: a schema-5 fixture DB with data in every table migrates with no data change. `FROZEN_V5_SHA256` is
    unchanged and `FROZEN_V6_SHA256` is set. The backup golden files are byte-identical. The repo export has no
    journal.

- [ ] **T603 One writer: `ChangeWriter`** (FR-H40, H47; plan §2; G-3, G-5, G-12)
  - Files: `data/journal/ChangeWriter.kt` (+ `ChangeTx`, `JournaledTable` adapters for the 13 tables in data-model
    §3), `data/journal/ChangeJournalRepository.kt` (groups for a day, latest undismissed, revert(groupId)),
    `food/UndoEvents.kt` (events now carry `groupId`), and every writer in the inventory: `FoodRepository`,
    `TodaySaves`/`TodayEntries`, `ClaudeMeals`, `sync/OutboxImporter`, `MealQuickLog`, `QuickDrink`,
    `ReminderActionReceiver`, `health/HealthConnectWeights`, `MovementRepository`, `HabitsRepository`,
    `MedicationRepository`, `MedActionReceiver`, `SideEffectWrites`, `LibraryRepository` deltas, widgets, and
    `closeday/CloseDayViewModel`. Each sets the right `source`.
  - Steps:
    1. Write a test per write path (the function table in spec.md) asserting exactly one group with the right
       area/kind/source/summary (SC-H2). It is red first.
    2. Route each writer through `ChangeWriter.change {}`; keep `DataMutex` inside it.
    3. Replace the per-kind `SideEffects` reversal with `revert(groupId)` + after-revert hooks (fasting recompute,
       day-state restore, D-54).
    4. Add `JournalArchitectureTest`: scan `app/src/main` sources and fail on a DAO `@Insert/@Update/@Upsert/@Delete`
       or a write `@Query` call outside `data/`, `ChangeWriter`, `ChangeJournalRepository`, `RestoreService`,
       `DailyChecksWorker` and the migrations.
  - Accept: all existing tests stay green (the 1.8 snackbar Undo still works, now through `revert`). The
    architecture test is green. Reverting each kind and then redoing restores the exact rows (updatedAt aside).

- [ ] **T604 No destructive gestures** (FR-H50, H51; G-1, G-9; SC-H1)
  - Files: `ui/components/EntryRow.kt` (remove `SwipeToDismissBox` at ~115–127), `ui/today/WaterCard.kt` (~257–263),
    `ui/today/TodayScreen.kt` (`GestureHint` ~971 and the swipe coach marks), strings (copy.md › Removed), a guard
    test `NoSwipeDeleteTest` (source scan: no `SwipeToDismissBox` in `ui/`).
  - Steps: first a UI test F60: 20 entries; scripted diagonal swipes (dx = 0.6·dy, and dx = 1.2·dy) plus fast flings.
    It is red on 1.8 (an entry disappears) and green after. Make sure every row keeps two ways to delete (editor
    „מחק“, selection mode) and a TalkBack custom action „מחק“.
  - Accept: F60 green; the guard test green; no orphan strings; the delete tap count is ≤ 2 from the row.

- [ ] **T605 The change bar** (FR-H42, H46, H71, H72; ux-flows §6; design-system §P)
  - Files: `ui/changes/ChangeBar.kt`, `ui/changes/ChangeBarViewModel.kt` (activity-scoped), `ui/changes/ChangeSentence.kt`
    (renders `ChangeSummary` with plurals and bidi isolation), `ui/KalilApp.kt` (a `ChangeBarHost` slot above the
    `NavigationBar`), the removal of the 6 s snackbar (`TodayEntries.kt` `UNDO_SNACKBAR_MILLIS` and its callers),
    strings from copy.md.
  - Steps: implement the state machine of ux-flows §6.3 in the ViewModel (unit-tested with a fake repository and a
    fake clock). Wire „בטל“ → `revert`, the effect verb (copy.md `change_redo_*`) → revert of the revert, "changed since" → open the editor for the
    first changed row. Add the restored-row highlight (scroll into view + 2 s tint). Add bottom padding to every list
    under the bar.
  - Accept: the bar shows after each kind in each area and survives process death (instrumented test: change →
    kill → relaunch → bar shows the same sentence). No timeout (a test waits 60 s on a fake clock). TalkBack
    announces it once. At 200 % the sentence is not truncated (screenshot test). en/he/dark screenshots.

- [ ] **T606 The changes sheet** (FR-H43, H44; ux-flows §7; G-4, G-11)
  - Files: `ui/changes/ChangesSheet.kt`, `ui/changes/ChangesViewModel.kt`; entry points: the bar's „שינויים (n)“,
    🕒 in each area top bar (pre-filtered), More › „שינויים אחרונים“ and „נמחקו לאחרונה“ (filter „רק מחיקות“).
    `ui/deleted/` keeps working; its restore calls `revert` when a journal group exists, otherwise the old path
    (deletes made before 1.9).
  - Steps: day chips (today, yesterday, 30-day list), filters, rows per ux-flows §7, the post-restore info line,
    medication rows only when P13 is on.
  - Accept: undo an older change while newer ones exist (F62) works; a "changed since" row opens the editor; the
    empty state shows; a 30-day list of 600 groups scrolls at 60 fps (macrobenchmark or a frame-time check).

- [ ] **T607 Retention** (FR-H45; data-model §6)
  - Files: `health/DailyChecksWorker.kt` (call `prune(now − 30 d)`), `JournalPruneTest`.
  - Accept: 31-day-old groups are deleted and 29-day-old ones are kept (fake clock); the prune is idempotent and runs
    off the main thread.

- [ ] **T608 Food area** (FR-H20…H23; ux-flows §3; G-8)
  - Files: new `ui/food/FoodDayScreen.kt` + `FoodDayViewModel.kt`; **move** (not rewrite) the meal composables out
    of `ui/today/TodayScreen.kt` (`Meal` ~1917 and its helpers: `SkippedLine`, `SnapLaterChip`, `UsualFoodChip`,
    the waiting-photo badge) into `ui/food/`; the Diary calendar from `ui/diary/DiaryScreen.kt` becomes
    `ui/food/HistorySheet.kt`; the ItemEditor gets „מחק“; selection mode (004) is reused as is.
  - Steps: first, regression UI tests on 1.8 Today for every food function in the spec's function table (log usual,
    snap later, same as yesterday, skipped meal, edit, move, copy, delete, selection, past day, pending photo). Then
    build Food, re-point each test at Food and check the tap count is ≤ the old + 1 (SC-H4). The day swipe works on
    the header only.
  - Accept: all pinned tests green on Food; F60 also run on Food; screenshots he/en/dark/200 %.

- [ ] **T609 Add flow without bouncing + meal tray** (FR-H30…H33; ux-flows §9; G-6)
  - Files: `ui/add/AddFlowViewModel.kt` (scoped to a new nested nav graph `AddGraph(slot, day, origin)`),
    `ui/add/MealTray.kt`, row "+" on the usual/recent/My foods lists in `ui/add/AddFoodScreen.kt`. In
    `ui/KalilApp.kt`, the ten `popBackStack(TodayRoute, inclusive = false)` calls:
    - line 472 (AddFoodDest `onLogged`)
    - line 488 (MyFoodsDest `onLogged`)
    - line 498 (MyFoodEditDest)
    - lines 509, 510, 515 (ReviewDest `onDone`/`onBack`/save)
    - line 524 (BarcodeDest `onDone`)
    - lines 542, 559 (ClaudeMealDest)
    - line 576 (ManualEntryDest `onDone`)

    The add-item saves (472, 488, 498, 524, 576 and the review save) return to the add screen inside the graph.
    Only „סיום“/Back leaves the graph, to its `origin` (Today or Food, scrolled to the meal). ClaudeMealDest
    (542, 559) and „כמו אתמול“ keep their one-step exit (FR-H33), but to the origin, not always Today.
  - Steps: UI tests first: F63 (4 items through search + "+", Back halfway → all 4 saved), the tray ✕ (a journaled
    delete with Undo), and process death mid-flow (the items are saved; the tray rebuilds from the DB for the graph's
    groups).
  - Accept: the tap budgets hold (1 from the next-step chip, ≤ 3 via the Food card „+ הוסף“ or the Food FAB, ≤ 9 for 4 items, SC-H3); no route pops
    to Today except from an origin of Today.

- [ ] **T610 Water and other areas** (FR-H11, OQ-2 (a); ux-flows §4, §5)
  - Files: `ui/water/WaterScreen.kt` (the 1.8 `WaterCard` rows without swipe, the cups row, the drink editor with
    „מחק“, „ערוך כוסות“); `WeightRoute` from the existing weight content; `MovementRoute` from `ui/movement/`;
    `MedRoute` reuses `ui/med/` behind the P13 gate; each top bar has 🕒.
  - Accept: the drink functions keep their tap counts (pinned tests); each area is a real destination with
    predictive back; with the module off, no medication entry exists anywhere (P13 test).

- [ ] **T611 The new home** (FR-H01…H06; ux-flows §2; G-7)
  - Files: `ui/today/TodayScreen.kt` (no FAB, FR-H05) shrinks to hero + `NextActionHero` + `AreaCard`s + status line + backup banner +
    footer; new `ui/components/AreaCard.kt`; `ui/today/StatusSheet.kt` (the banners at ~837–905 except backup-broken,
    plus meal-move, weekly story and spotlight); `TodayUiState` drops the meal lists and takes the `:core`
    `AreaSummaries`; the state is computed with `flowOn(Default)` and one shared minute ticker (fixes K-22).
  - Steps: a test pins each banner's action and copy in the status sheet. A test checks that home has no
    `EntryRow` and no delete action (semantics tree scan).
  - Accept: the first viewport at 360 dp shows the hero, next step and at least 3 cards; cold start ≤ 1.8 (SC-H5,
    measured with the existing benchmark module or `adb shell am start -W` ×10 median, logged); screenshots.

- [ ] **T612 Navigation: Today · Food · Progress · More** (FR-H10…H12; ux-flows §1, §8, §10; G-10)
  - Files: `ui/navigation/Routes.kt` (`TopLevelDestination` = TODAY, FOOD, PROGRESS, MORE; new routes), `ui/KalilApp.kt`
    (bar, FAB on FOOD only (FR-H05), the Claude badge on More), new `ui/more/MoreScreen.kt`, the notification and
    deep-link mapping (meal reminder → Food › meal; weigh-in → Weight; old `TodayRoute` edit requests →
    `FoodRoute(day)` + editor), widgets and the launcher shortcut.
  - Steps: a test per row of the ux-flows §10 table (intent → destination). Back behaviour tests (area → origin; tab
    root → Today; Today → exit).
  - Accept: the manifest already has `enableOnBackInvokedCallback="true"`; Navigation 2.10.2 supports predictive
    back; no custom `BackHandler` at a tab root. ClaudeRoute is reachable from More, the add sheet and the Food FAB long-press.

- [ ] **T613 "What moved" + copy pass** (FR-H60, H70; ux-flows §11; copy.md)
  - Files: `ui/today/WhatMovedCard.kt`, the coach marks (reuse the 1.x coach-mark component), the
    `DeviceLocalStore` flag (set on upgrade only: a fresh install never sees it), all strings of copy.md in
    `values/` and `values-iw/`, `CopyLintTest` (the new bans), the i18n check script.
  - Accept: an upgrade test (1.8 DB + store → first launch shows the card once; a second launch doesn't); a
    fresh-install test (never shows); 0 i18n mismatches; no orphan strings.

- [ ] **T614 Checkpoint + release v1.9.0**
  - Steps (skills `kalil-checkpoint`, `kalil-qa`, `kalil-release`):
    1. Full gate twice: build, `:core` + app tests, lint, detekt, ktlint, screenshots he/en/dark/200 %, i18n.
    2. QA F60–F65 in the seven shapes (qa-flows.md), plus the tap-budget tests (SC-H3) and the function-table tests
       (SC-H4).
    3. The cold-start benchmark (SC-H5).
    4. A fresh-context review (Goldfish) after the last fix round.
    5. The EGM drift report.
    6. CHANGELOG in user words.
    7. The release per `ops/local-release.md`.
  - Accept: all green; the QA report in `docs/reviews/`; CLAUDE.md "Current state" updated; the owner gets a
    3-line Hebrew summary.

## Amendments
*(empty until STEP 0)*
