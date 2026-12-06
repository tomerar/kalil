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
- **Schema 5 → 6, additive:** CREATE TABLE `change_journal` + its indices only (built: 3 indices, A-3 added `(madeDay, at)`; plan › Built as). `MIGRATION_5_6` + test, `FROZEN_V6_SHA256`.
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

**Order:** T600 → T600a → T601 → T602 → T603 → T604 → T605 → T606 → T607 → T608 → T609 → T610 → T611 → T612 → T612a → T613 → T614.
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

- [x] **T600a Compose BOM → material3 1.5 (Expressive APIs)** (design-research Verdict 1; D-31 "wait for material3 1.5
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

- [x] **T601 `:core` journal model and revert rules** (FR-H40, H41; data-model §2, §4, §5)
  - Files: `core/src/main/kotlin/app/kalil/core/journal/` → `ChangeSummary.kt`, `Area.kt`/`Kind.kt`/`Source.kt`,
    `Revert.kt` (`canRevert`, `planRevert`), `ChangeGroup.kt` (grouping of rows into groups, newest first),
    `AreaSummaries.kt` (the one-line card summaries for home, from plain inputs). Tests under `core/src/test/...`.
  - Steps: write the tests first: serialization round trip, unknown `v`, the precondition (equal / changed / absent),
    revert of a revert = redo, a group with mixed tables, and a property test of random apply/revert sequences
    (fixed seed, 1,000 runs) on an in-memory model.
  - Accept: `./gradlew :core:test` green. The property invariants of plan §3 hold. No Android imports in `:core`.

- [x] **T602 Schema 6: `change_journal`** (FR-H45; data-model §1, §6, §7, §8)
  - Files: `data/entity/ChangeJournalEntity.kt`, `data/dao/ChangeJournalDao.kt`, `KalilDatabase` (version 6, entity,
    `MIGRATION_5_6`), `android/app/schemas/.../6.json`, the frozen-hash test, `Migration5To6Test`,
    `JournalNotExportedTest`.
  - Steps: follow `kalil-migration`. The migration is exactly the statements of plan §1 (built: 4 — the table and 3 indices, after A-3). Add the masking of
    `change_journal.*Json` to crash reports and DB copies (as 009 does for the medication tables). In
    `RestoreService`, call `clearAll()` inside the restore transaction and set `DeviceLocalStore.journalResetAt`.
  - Accept: a schema-5 fixture DB with data in every table migrates with no data change. `FROZEN_V5_SHA256` is
    unchanged and `FROZEN_V6_SHA256` is set. The backup golden files are byte-identical. The repo export has no
    journal.

- [x] **T603 One writer: `ChangeWriter`** (FR-H40, H47; plan §2; G-3, G-5, G-12)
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
    2. Route each writer through `ChangeWriter.change {}`; it never takes `DataMutex` (A-1).
    3. Replace the per-kind `SideEffects` reversal with `revert(groupId)` + after-revert hooks (fasting recompute,
       day-state restore, D-54).
    4. Add `JournalArchitectureTest`: scan `app/src/main` sources and fail on a DAO `@Insert/@Update/@Upsert/@Delete`
       or a write `@Query` call outside `data/`, `ChangeWriter`, `ChangeJournalRepository`, `RestoreService`,
       `DailyChecksWorker` and the migrations.
  - Accept: all existing tests stay green (the 1.8 snackbar Undo still works, now through `revert`). The
    architecture test is green. Reverting each kind and then redoing restores the exact rows (updatedAt aside).

- [x] **T604 No destructive gestures** (FR-H50, H51; G-1, G-9; SC-H1)
  - Files: `ui/components/EntryRow.kt` (remove `SwipeToDismissBox` at ~115–127), `ui/today/WaterCard.kt` (~257–263),
    `ui/today/TodayScreen.kt` (`GestureHint` ~971 and the swipe coach marks), strings (copy.md › Removed), a guard
    test `NoSwipeDeleteTest` (source scan: no `SwipeToDismissBox` in `ui/`).
  - Steps: first a UI test F60: 20 entries; scripted diagonal swipes (dx = 0.6·dy, and dx = 1.2·dy) plus fast flings.
    It is red on 1.8 (an entry disappears) and green after. Make sure every row keeps two ways to delete (editor
    „מחק“, selection mode) and a TalkBack custom action „מחק“.
  - Accept: F60 green; the guard test green; no orphan strings; the delete tap count is ≤ 2 from the row.

- [x] **T605 The change bar** (FR-H42, H46, H71, H72; ux-flows §6; design-system §P)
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

- [x] **T606 The changes sheet** (FR-H43, H44; ux-flows §7; G-4, G-11)
  - Files: `ui/changes/ChangesSheet.kt`, `ui/changes/ChangesViewModel.kt`; entry points: the bar's „שינויים (n)“,
    🕒 in each area top bar (pre-filtered), More › „שינויים“ and „נמחקו לאחרונה“ (the 1.8 screen, kept; the sheet's „רק מחיקות“ filter links to it).
    `ui/deleted/` keeps working; its restore calls `revert` when a journal group exists, otherwise the old path
    (deletes made before 1.9).
  - Steps: day chips (today, yesterday, 30-day list), filters, rows per ux-flows §7, the post-restore info line,
    medication rows only when P13 is on.
  - Accept: undo an older change while newer ones exist (F62) works; a "changed since" row opens the editor; the
    empty state shows; a 30-day list of 600 groups scrolls at 60 fps (macrobenchmark or a frame-time check).

- [x] **T607 Retention** (FR-H45; data-model §6)
  - Files: `health/DailyChecksWorker.kt` (call `prune(now − 30 d)`), `JournalPruneTest`.
  - Accept: 31-day-old groups are deleted and 29-day-old ones are kept (fake clock); the prune is idempotent and runs
    off the main thread.

- [x] **T608 Food area** (FR-H20…H23; ux-flows §3; G-8)
  - Files: new `ui/food/FoodDayScreen.kt` + `FoodDayViewModel.kt`; **move** (not rewrite) the meal composables out
    of `ui/today/TodayScreen.kt` (`Meal` ~1917 and its helpers: `SkippedLine`, `SnapLaterChip`, `UsualFoodChip`,
    the waiting-photo badge) into `ui/food/`; the Diary calendar from `ui/diary/DiaryScreen.kt` becomes
    `ui/food/HistorySheet.kt`; the ItemEditor gets „מחק“; selection mode (004) is reused as is.
  - Steps: first, regression UI tests on 1.8 Today for every food function in the spec's function table (log usual,
    snap later, same as yesterday, skipped meal, edit, move, copy, delete, selection, past day, pending photo). Then
    build Food, re-point each test at Food and check the tap count is ≤ the old + 1 (SC-H4). The day swipe works on
    the header only.
  - Accept: all pinned tests green on Food; F60 also run on Food; screenshots he/en/dark/200 %.
  - Built as (drift D11-19): there is no `FoodDayViewModel` — Food reads `TodayViewModel` (one selected day, one state);
    the 1.8 Diary day list (`ui/diary/DiaryScreen.kt`) is unreachable (owner question open: a day list in „ימים
    קודמים“, 1.9.2). The rows keep their ⋮ (edit, move, copy, delete) beside the tap → editor (D11-20).
  - Deferred (drift D11-06, 2026-12-04): item rows (ux §13.5) — Food rows are entries in 1.9.0; owner question in
    `ops/questions.md` (safer option: 1.9.2 with new screenshots). **Built in 1.9.2 (012 T629).** Built (D11-01): the SC-H4 tests start on home and
    count the Food card tap (`T608FoodAreaTest` F65_G4 …).

- [x] **T609 Add flow without bouncing + meal tray** (FR-H30…H33; ux-flows §9; G-6)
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
  - Accept: the tap budgets hold (1 from the next-step chip when the meal is the next step, 2 via the Food card „+ הוסף“, ≤ 3 via the Food FAB, ≤ 9 for 4 items, SC-H3); no route pops
    to Today except from an origin of Today.
  - Built as (drift D11-19): no `AddGraph`/`AddFlowViewModel` — the flow's `{slot, day, origin, addedGroupIds}`
    live in the Add food entry's `SavedStateHandle` (A-28), and its steps return to it.
  - Deferred to 1.9.2 (drift D11-10, owner brief 2026-12-05 in `ops/questions.md`): tap-to-edit inside the tray (✕ only),
    the barcode icon inside the search field (the barcode stays a list method), „סרוק עוד“ after a scan
    (`tray_scan_more` not added), and the 2 s highlight of new rows on return to Food. **Built in 1.9.2 (012 T630).**

- [x] **T610 Water and other areas** (FR-H11, OQ-2 (a); ux-flows §4, §5)
  - Files: `ui/water/WaterScreen.kt` (the 1.8 `WaterCard` rows without swipe, the cups row, the drink editor with
    „מחק“, „ערוך כוסות“); `WeightRoute` from the existing weight content; `MovementRoute` from `ui/movement/`;
    `MedRoute` reuses `ui/med/` behind the P13 gate; each top bar has 🕒.
  - Accept: the drink functions keep their tap counts (pinned tests); each area is a real destination with
    predictive back; with the module off, no medication entry exists anywhere (P13 test).

- [x] **T611 The new home** (FR-H01…H06; ux-flows §2; G-7)
  - Files: `ui/today/TodayScreen.kt` (no FAB, FR-H05) shrinks to hero + `NextActionHero` + `AreaCard`s + status line + backup banner +
    footer; new `ui/components/AreaCard.kt`; `ui/today/StatusSheet.kt` (the banners at ~837–905 except backup-broken,
    plus meal-move, weekly story and spotlight); `TodayUiState` drops the meal lists and takes the `:core`
    `AreaSummaries`; the state is computed with `flowOn(Default)` and one shared minute ticker (fixes K-22).
  - Steps: a test pins each banner's action and copy in the status sheet. A test checks that home has no
    `EntryRow` and no delete action (semantics tree scan).
  - Accept: the first viewport at 360 dp shows the hero, next step and at least 3 cards; cold start ≤ 1.8 (SC-H5,
    measured with the existing benchmark module or `adb shell am start -W` ×10 median, logged); screenshots.
  - Built as (drift D11-19, D11-13, D11-04): `TodayUiState` keeps the meal lists (Food reads the same view model; home
    shows only the summaries); the backup-broken banner is first on home, not 6th (owner question open); one
    medication `AreaCard` (D11-04). Deferred to 1.9.2 (D11-13): the shared-element card → area transition (FR-H73;
    the areas use the standard screen transition).

- [x] **T612 Navigation: Today · Food · Progress · More** (FR-H10…H12; ux-flows §1, §8, §10; G-10)
  - Files: `ui/navigation/Routes.kt` (`TopLevelDestination` = TODAY, FOOD, PROGRESS, MORE; new routes), `ui/KalilApp.kt`
    (bar, FAB on FOOD only (FR-H05), the Claude badge on More), new `ui/more/MoreScreen.kt`, the notification and
    deep-link mapping (~~meal reminder → Food › meal; weigh-in → Weight;~~ ux §10 keeps those targets unchanged —
    drift D11-22; old `TodayRoute` edit requests → `FoodRoute(day)` + editor), widgets and the launcher shortcut.
  - Steps: a test per row of the ux-flows §10 table (intent → destination). Back behaviour tests (area → origin; tab
    root → Today; Today → exit).
  - Accept: the manifest already has `enableOnBackInvokedCallback="true"`; Navigation 2.10.2 supports predictive
    back; no custom `BackHandler` at a tab root. ClaudeRoute is reachable from More, the add sheet and the Food FAB long-press.

- [x] **T612a A closed day locks food** (D-94, owner 2026-12-04; spec › Clarifications 2026-12-04; ux-flows §14; copy.md)
  - Files: `data/repo/FoodRepository.kt` (one guard in the food write path: a write into a day with a state is refused
    with `DayClosed`), `DayStatusRepository.reopen` (journaled), the Food area (locked line „היום סגור ✓ · פתח מחדש“,
    no add/edit/delete/move/copy into it), the home Food card / next step, Claude import, snap later, the launcher
    shortcut, the widget/notification food actions, „העתק להיום“ and move/copy targets (the question „היום סגור.
    לפתוח ולהוסיף?“).
  - Steps: tests first — every entry point on a closed day is blocked and asks; cancel keeps the item recoverable;
    reopen → add → close again; undo close; undo reopen; water/weight/movement still writable; 008 close-day flow
    still works; F41–F45 changed only where D-94 changes the expected behaviour (each change noted in the build log).
  - Accept: the guard holds for every write path (architecture + data tests); he/en copy; TalkBack labels; screenshots.

- [x] **T613 "What moved" + copy pass** (FR-H60, H70; ux-flows §11; copy.md)
  - Files: `ui/today/WhatMovedCard.kt`, the coach marks (reuse the 1.x coach-mark component), the
    `DeviceLocalStore` flag (set on upgrade only: a fresh install never sees it), all strings of copy.md in
    `values/` and `values-iw/`, `CopyLintTest` (the new bans), the i18n check script.
  - Built as (drift D11-19): the three coach tips show in place of the card (no arrows), naming the place in words
    (copy.md › Built (T613)); ux §11's "Food card → Food tab → a demo change bar" walk is not built (deferred to 1.9.2, `ops/questions.md`).
  - Accept: an upgrade test (1.8 DB + store → first launch shows the card once; a second launch doesn't); a
    fresh-install test (never shows); 0 i18n mismatches; no orphan strings.

- [x] **T614 Checkpoint + release v1.9.0** ✅ 2026-12-05, local beta 1.9.0-beta.114 (chat file)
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
STEP 0 (2026-12-04): fresh-context Goldfish review `docs/reviews/2026-12-04_011-goldfish.md` (40 cites re-verified: 27
true, 2 moved, 11 wrong; findings J-1…J-12, C-1…C-12) + owner answers round 5 (spec › Clarifications, Q1–Q8 all (a)).
**Binding.** Where an amendment and a task or FR disagree, the amendment wins.

| A | Changes | Binding change |
|---|---|---|
| A-1 | plan §2, T603 step 2, qa F62 | `ChangeWriter.change {}` = `withContext(NonCancellable) { db.withTransaction { … } }`, stamps with `WriteClock` (B1), **never takes `DataMutex`**. It runs inside the repositories' existing `write {}` (nested `withTransaction` is fine), so the fast recompute and after-hooks stay in the same transaction. F62 "revert during a backup run" = the revert commits before or after the backup's read transaction, never inside it. |
| A-2 | data-model §1/§3/§5, plan §3, T601, T602, T603 | New column `role TEXT NOT NULL` = `ROW` · `TOUCH` · `DELTA`. `ROW`: before/after snapshot; precondition = current **content** (all columns except `updatedAt`) equals `afterJson`; revert writes `beforeJson` content with a new stamp. `TOUCH`: bookkeeping-only change (`updatedAt`, `importedAt`, `claudeRef`), recorded, never checked, never reverted. `DELTA`: `library_food` side effects store `{useCount: +1, lastUsed…}`; revert applies the inverse to the current row (clamped ≥ 0), no precondition. **Amended (1.9.1, drift D191-04):** in a library-only group (a My foods edit) a DELTA whose food definition changed since is refused as "changed since" (F1-15); a later live TOUCH with a real change blocks a ROW revert (F1-05); see data-model › Built as (1.9.1 finish). `day_status`: `ROW` but compared and reverted **field-wise** (only the fields the group changed; `skippedSlots` as set add/remove). `fast_log`: not journaled; every revert runs the fast recompute hook (D-54). ~~Fast start/end/edit groups are `DAY` groups whose revert re-applies the old fast fields via `FoodFastStep`.~~ **Amended (owner 2026-12-04, review R10 (a)):** the fast's start, end and time edit stay out of the journal in 1.9 — the fast's own controls are its Undo (spec › Clarifications 2026-12-04). |
| A-3 | data-model §1/§7, plan §1/§4, T602, T605, T606; round 5 Q8 | New column `madeDay TEXT NOT NULL` (the logical day the change was **made**) + index `(madeDay, at)`. Bar = the newest group with `at ≥` the start of the current logical day (any affected day), shown only if **that** group's `dismissedAt` is null (replaces `latestUndismissed`). „שינויים (n)“ and the sheet group by `madeDay`; a sentence about another day names it („מאתמול“ / a day label). Retention by `at` (1.9.1: `at` is monotonic, and nothing is pruned while the clock is more than 60 days past the newest change — drift D191-04). |
| A-4 | plan §2, T603 step 4, R61 | `JournalArchitectureTest` = a source scan for `.upsert(`, `.upsertAll(`, `.clear()` (and the DAOs' write `@Query` methods) whose receiver is one of the journaled DAOs, allowed only in an allow-list of files that call them inside `ChangeTx` (`FoodRepository`, `FoodDrinkStep`, `BodyRepositories`, `MovementRepository` (log rows), `HabitsRepository.checkIn`, `MedicationRepository`, `LibraryRepository` (DELTA/My foods), `ChangeWriter`, `BackupSerializer`/`RestoreService`, migrations). Plus a **runtime completeness check** in debug/test: at commit `ChangeWriter` reads the journaled tables' rows with `updatedAt > mark` and fails if one is not in the group. `CoachContextLoader`, `DataRepoExporter`, `WidgetData`, `diagnostics/*` never reference `ChangeJournalDao`. **Amended (drift D11-18, 2026-12-04):** the runtime completeness check stays a test tool (`StrayProbe` in `T603ChangeWriterTest` A-4/R14), not a debug-build assertion — the alpha is a debug APK the owner keeps his data in (D-43), so an abort would turn a journal gap into a lost write (fresh review R14). |
| A-5 | T603 Files, plan §2 inventory | The write-path inventory is review §3.5 (adds `ClaudeActions.accept`, the receiver actions, the three notification Undo actions as `revert(groupId)` with `groupId` in the extras, `WaterTileService`, `WeighInsSheet`, Progress workouts, `RecentlyDeletedViewModel`, My foods, `DayStatusRepository`; drops `OutboxImporter`, `ClaudeMeals`). `Source` is a coroutine-context element set at each entry point (receiver, widget, tile, HC worker); repository signatures don't change. |
| A-6 | data-model §6, T602, T603 | `MedicationRepository.deleteAll` is not journaled and, in its own transaction, hard-deletes every `MED` journal row **and** every group whose summary names a medication; `restoreModuleOnly` does the same before writing. Test: after deleteAll no journal column contains a former medication name, `doseText`, note or task title (D-79, D-80). |
| A-7 | T602 Accept, `backup-format.md`, plan §1 | (recommended option, architect 2026-12-04) `BackupSerializer` writes `schemaVersion = BACKUP_SCHEMA` (= 5), a constant that changes only when a backup-visible column changes; the newer-file guard compares against it. Backup format stays 4; the golden files stay byte-identical; 1.8.x keeps reading 1.9 backups (rollback path, R63). |
| A-8 | plan §4, qa F61, D-89, ux §1/§8/§9/§10, design-system §P, T609, spec tap table, FR-H43, copy | C-1…C-12 fixed in the documents in the STEP 0 commit: a tab switch never dismisses the bar; effect verbs instead of „בצע שוב“; Food card → Add food; autofocus from every entry point; budget 2 via the Food card; the usual row; the More list (Recently deleted screen kept); one name „שינויים“; `area_quick_usual` deleted; `dismissedAt` on all rows; en `moved_title`; ux §10 1.8 targets. |
| A-9 | spec SC-H2, SC-H3, SC-H4 | SC-H2: identical in every column except `updatedAt`. SC-H3: usual from home = 1 when the meal is the next step, else 2. SC-H4 exception: delete a food from home 1 (swipe) → 3 (owner: no swipe), measured against the 1.8 ⋮ path (2 → 3). |
| A-10 | T605 Files/Steps | Every existing Undo is mapped: `TodayScreen.kt` UndoEvents → bar; „אל תציע“ → bar (**amended (owner 2026-12-04, review R18 (a)):** a device-only setting, it keeps its snackbar Undo); quick save → tray/bar (built in D11-05: the Saved snackbar is gone); meal move → bar (A-24); movement → bar; `MedicationCard` undo → bar; `CloseDaySheet` → bar; `AddFoodScreen` → tray line 2; edit-not-saved „שחזר טיוטה“ **keeps** a snackbar (not a data change); `SnapHandoff` keeps its own; `MyFoodsScreen` → bar (built in drift D11-05: delete/archive/restore and an edit of a food; „אל תציע“ there keeps its snackbar); Settings module hide keeps its own (settings); `WeighInsSheet` inline undo → bar; notification Undo actions → `revert`. `UNDO_SNACKBAR_MILLIS` goes only when no caller is left (`QuickSnackbar` included). |
| A-11 | T614 step 7 | **Replaced by the owner (2026-12-04):** no public release now. T614 builds a **local beta** (`KALIL_CHANNEL=beta`, next run number **114**, `ops/local-release.md`) sent to the owner as a chat file. The D-92 Actions release stays for later. The local gate (D-50) stays. |
| A-12 | ux §6.1, §10, FR-H47; round 5 Q1 | Changes with source ≠ `APP` (notification, widget, tile, Health Connect, Claude from a notification) go to „שינויים“ with their source and **never replace the bar**; the bar keeps the user's last in-app change. |
| A-13 | spec › Function table | The STEP 0 rows (review §2) are added to the function table; each is pinned by T608–T611 like the others. |
| A-14 | FR-H03, ux §2.1, T611; round 5 Q3 | Meal due + usual → „כרגיל: <name>“ + „משהו אחר“; meal due, no usual → „רשום <ארוחה>“ → Add food for that meal, with „צלם ב-Claude“ as a small extra only when Claude is installed (fixes K-11). |
| A-15 | FR-H01, H21, ux §2.3, §3.3, T608, T611 | Days ahead: home = read-only summary („מתוכנן“); Food shows and edits planned meals like 1.8 CR-07; new logs go to today (1.8 rule). |
| A-16 | FR-H60, T613; round 5 Q6 | Show the „מה זז“ card once whenever the database holds data created before the first 1.9 launch (in-place upgrade **or** restore), never on an empty fresh install. |
| A-17 | T603, T605, T606, T611, T614 step 3 | Tests feasible here (review §3.7): an app-level Robolectric revert property test over a real in-memory Room DB (fixed seed); per-write-path completeness diff; process death = a new `ChangeBarViewModel` over the same DB (+ `ActivityScenario.recreate()` where a screen exists); the 600-group sheet = a JVM timing check (< 50 ms); cold start (SC-H5) and 60 fps = owner-phone items logged at the beta, not gates. Built (drift D11-18): `A17RevertPropertyRoomTest` — seed 20261204, 60 random writes (log, delete, move, copy, water, weight, skip) over Room; each undo restores every row that existed (new rows stay as tombstones; a new `day_status` row with its fields cleared, field-wise per A-2) and each redo the after-state, every column but `updatedAt`. |
| A-18 | FR-H45, plan §1, data-model §6 | Journal kept 30 days = the Recently-deleted window (DR-04); tombstones themselves are kept forever (D-40). |
| A-19 | copy `moved_body`, `coach_3`, sentences | „…וכל מה שתרשום אפשר לבטל 30 יום“ / "…and anything you log can be undone for 30 days". Add sentences for weight, workout, check-in, side effect, task, dose status and a no-meal `change_reverted`. |
| A-20 | plan §3, T603 | Redo of a Claude import refuses („השתנה מאז“) when a live entry has the same `claudeFingerprint`; a Health Connect sync is one group per run. |
| A-21 | T602 Steps | No "masking of DB copies" step (it doesn't exist in 009). Never `KLog` journal JSON or sentences; `Redaction`/`MedNames` already cover names in crash text. |
| A-22 | T602 | Guard test: no `change_journal` column is named `updatedAt` (keeps it out of `WriteClock.maxUpdatedAt`). |
| A-23 | T602 Steps | The journal clear runs inside `replaceAtomically`'s transaction (all rows; MED rows only for `restoreModuleOnly`); `journalResetAt` is set after commit. |
| A-24 | data-model §3, T603, T605 | `meal_window` is journaled **only** for the meal-move card's answer (area DAY, kind EDIT), so its Undo moves to the bar; other window edits stay settings. |
| A-25 | T610, T611 | The hero and `AreaSummaries` take the target from `CurrentTarget` (`SafeTarget`, D-91), never recompute. |
| A-26 | T610 | The Movement area is a **new** screen built from `WorkoutsCard`, `MovementCharts`, `WalkingBar`, micro „done“; the Weight area = `WeighInsSheet` content + the trend chart, and Progress links to it (P11). |
| A-27 | T604, FR-H50/H51; round 5 Q4 | Remove the one-tap trash icons (`ui/progress/WeighInsSheet.kt`, `ui/movement/WorkoutsCard.kt`); delete from the row's editor with „בטל“ in the bar. `NoSwipeDeleteTest` also fails on an `IconButton` whose click calls a delete outside an editor/selection bar. |
| A-28 | T609 | `AddFlowViewModel` keeps `{slot, day, origin, addedGroupIds}` in `SavedStateHandle`; the tray rebuilds from those groups. Tray "+" during an active fast shows the 1.8 break-fast confirm once per flow. |
| A-29 | ux §6.3 a11y, T605, T608 | The custom action „בטל: …“ only on rows of the area where the change happened, plus the bar. |
| A-30 | T611, T613 (owner round 5 Q7) | K-24: the welcome screen shows „התחל“ as the primary button and „שחזר מגיבוי“ as the secondary one. |
| A-31 | T602, T606 (round 5 Q5 = OQ-1 (a)) | The journal starts empty after a restore; the sheet shows one info line (`changes_after_restore`). |

Per task (folded in): **T601** A-2, A-3 (pure `madeDay` grouping), A-9. **T602** A-2/A-3 columns, A-6, A-7, A-21, A-22,
A-23, A-31; `FROZEN_V6_SHA256` is set when `6.json` is final for this release (T614 at the latest). **T603** A-1, A-2,
A-4, A-5, A-6, A-10 (notification Undo → `revert`), A-12 (source), A-17, A-20, A-24. **T604** A-27. **T605** A-3, A-10,
A-12, A-17, A-29. **T606** A-3 (Q8), A-17, A-31; the Recently-deleted screen stays (C-7). **T608** A-13, A-15, A-29.
**T609** A-8 (budget 2), A-28. **T610** A-25, A-26, A-27. **T611** A-13, A-14, A-15, A-17, A-25, A-30; water pill
„+<last drink>“ (Q2). **T612** C-12 table; state-changing new links use `InternalIntents`. **T613** A-16, A-19, A-30.
**T614** A-11 (local beta, run 114), A-17 (SC-H5 as an owner item).

## 1.9.1 finish (trace, drift D191-18, 2026-12-06)
Bug fixes and removals only — no new feature. Each commit traces to `ops/finish-prompt.md` and
`ops/qa/finish-1.9.1-fixplan.md`; each fix has its bug entry and regression test in `ops/qa/bugs.md` (BUG-035…BUG-099).

- [x] **T615** v1.9.1 finish: fixes **F1-00…F1-65** (with F1-24b and F1-40a…F1-40i) from the finish QA, the fresh
  review (R1–R10) and the 1.9.1 drift report (D191-03, -08, -10, -12); ponytail cuts **PT-01…PT-10**; test-stability
  commits **QA-3…QA-9**; doc alignment **DOC-01…DOC-12** (drift D191-01…D191-18,
  `docs/reviews/2026-12-06_1.9.1-drift-report.md`). Evidence: `ops/qa/finish-1.9.1.json`, `ops/build-log.md` › v1.9.1
  (finish). Open owner questions: `ops/questions.md` 2026-12-05 #1–#11.
