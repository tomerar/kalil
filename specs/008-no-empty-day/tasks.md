# Tasks: no day stays empty (008) → v1.7.0

**Input**: [spec.md](./spec.md) (FR-E01…E80, P12), [plan.md](./plan.md), [gaps.md](./gaps.md) (N-1…N-15),
[research.md](./research.md), [qa-flows.md](./qa-flows.md). STEP 0 (before T540): an EGM Goldfish review of spec +
plan + tasks (`/egm:egm-review`, artifacts in `docs/reviews/`); the accepted findings go into a `## Amendments`
block at the end of this file, which is **binding** and wins over the spec.

**Rules**
- **Schema 3 → 4, additive only** (D-58, D-72): ADD COLUMN, no index, no data rewrite. Schema 3 stays frozen
  (`FROZEN_V3_SHA256` green). Schema 4 is frozen once a build with it leaves the branch: any later column = 4 → 5.
- **Data first:** T540 → T543 land before any screen. No UI writes a state that isn't saved and backed up.
- Pure logic lives in `:core`, **test-first** (red line, then green, both in `ops/build-log.md` under
  "## v1.7.0 (008)"). **Regression-first** for every behaviour change of 1.6.0 (a test red on 1.6.0).
- UI follows P1–P12 and `kalil-screen`: he/en, 200 %, TalkBack, 48 dp, „…“ quotes, bidi-isolated names (D7-08).
  `CopyLintTest` stays green.
- **No function is lost** (SC-E8): before removing any UI (the footer switch, the streak chip), its job has a test in
  its new place.
- One task, one commit, with the task id in the message; subjects end with `[skip ci]`. Gates run locally (D-50).
- Open `[NEEDS CLARIFICATION]` items (NC-1…NC-3): build the recommended default, record it in `ops/questions.md`.

**Order:** T540 → T541 → T542 → T543 → T544 → T545 → T546 → T547 → T548 → T549 → T550 → T551 → T552 → T553 →
T554 → T555.

## Phase 29 — v1.7.0

### A. Data first
- [ ] **T540 [S1] `:core` day model (FR-E40, FR-E41, FR-E60).** Test-first, package `core/day/`.
  - `DayStateKind { COMPLETE, PARTIAL, FASTED }`; `SkippedSlots.encode/decode` (sorted, comma-separated; unknown and
    duplicate names dropped; "" ⇔ empty).
  - `DayState.of(row, entries, windows, now)`: state (a v3 row with `markedComplete` and no state = COMPLETE), open
    slots (FR-E01 incl. the NC-3 snack rule (a)), skipped, pending photos (PENDING or FAILED with a photo).
  - `LoggedDay.isLogged(...)` (FR-E60: any live entry with `loggedAt ≤ now`, a state, or a skip; water alone no).
  - Tests: every state; a v3 row; a planned entry ahead; a pending-only day is logged; water-only is not; a
    skipped-only day is logged; OTHER never open; a window not started is not open.
- [ ] **T541 [S1] Schema 4 + backup format 3 (skill `kalil-migration`; FR-E40, FR-E44, FR-E45, plan §1–§2).**
  - Entity columns, `VERSION = 4`, `MIGRATION_3_4` over `V4_COLUMNS`, `ALL_MIGRATIONS`, exported `4.json`.
  - `MigrationTest`: v3 with real-shaped rows (PENDING/FAILED photo entries, tombstones, `day_status` true / false /
    deleted, CLOSE_DAY-less reminder rows) → v4: every row and value equal, new columns at defaults; identity hash
    opens; `FROZEN_V3_SHA256` still green.
  - `FoodSource.ESTIMATE` and `ReminderType.CLOSE_DAY` appended last; `EnumTolerance`: an unknown `ReminderType` row is
    dropped (test: a fixture with `"type":"FUTURE"` restores without a second WATER row).
  - `DayStatusRepository`: `setState`, `skip`, `unskip`, `reopen` — one writer, `WriteClock`, `markedComplete` kept in
    sync (FR-E40); `FoodRepository` clears a skip in the same transaction when an entry lands in that slot and day.
  - `FormatConverters.CURRENT = 3`, `v2ToV3`; fixture `backup-v3.json`; tests: v1, v2, v3 restore; merge on
    `logicalDay` keeps the newer row; Replace and Merge round trips; a v3 export is byte-stable.
  - `observeDayTotals` / History query return `state`, `skippedSlots` and the pending-photo count.
  - `DataRepoExporter` day fields (FR-E45).
  - Same commit: `data-model.md` (Schema v4), `contracts/backup-format.md` (v3), `contracts/data-repo-layout.md`.
- [ ] **T542 [S1] Target maths (FR-E42, FR-E43).** Test-first.
  - Regression first (red on 1.6.0): a PARTIAL day with 2 meals and ≥ 60 % is complete in 1.6.0.
  - `DayIntake(state, pendingPhotos)`; `AdaptiveTdee.isComplete` in the FR-E42 order; `DayTarget`, `DayHistory.mark`
    follow; `WeeklyTarget.intake` fills the new fields and includes FASTED days with no entries (0 kcal).
  - Tests: pending excluded; PARTIAL excluded; FASTED counted at 0; COMPLETE; unknown day skipped; Sick/Break still
    excluded; `NotEnoughData` counts change accordingly; History dot per state.
- [ ] **T543 [S1] Pending photos survive (FR-E22, FR-E23, FR-E25).**
  - Regressions first (red on 1.6.0): a PENDING entry is still PENDING after `RecognitionRetired.run()`; after a
    restore; its photo file survives `removeOldPhotos` with keep-days 1.
  - Retire the PENDING sweep (startup and restore); keep the WorkManager cancel and the key removal; update
    `AiStatusTransitions` (doc, `sweep` removed) and its tests.
  - Review screen: PENDING and FAILED show the "needs details" phase (photo, „שלח ל-Claude“, sizes from T544 once it
    lands, „הזנה ידנית“, delete) — never the spinner. One badge „ממתין לפרטים“ for both.

### B. Pure rules
- [ ] **T544 [S1] `RoughSize` (FR-E30, FR-E31, FR-E34).** Test-first.
  - Percentiles over the 28 days before the day; n ≥ 5 vs the target split; rounding to 10; clamp 50…2500; strictly
    increasing with ≥ 10 % steps; ESTIMATE entries and Sick/Break days excluded.
  - Tests: n = 4 vs 5; all-equal history (steps enforced); one huge outlier; a target change mid-window (the day's
    target is used for defaults only); each slot's share; OTHER.
- [ ] **T545 [S1] `CloseDay` (FR-E01, FR-E07, FR-E10, FR-E11).** Test-first.
  - `open(...)`, the known meal rule (`כמו אתמול` first, else the top own usual pick at the window's middle; never a
    bank basic; never an estimate-only yesterday), `notification(...)` (text parts and the 3 actions per FR-E10),
    `fireMinute(setting, quiet)` (inside quiet hours → 30 min before their start), `absorbs(mealFire, setting)`
    (≥ time − 60 min while on).
  - `NotificationGate`: `CLOSE_DAY` kind — dropped in Sick/Break, posted in Travel, dropped in quiet hours; the weekly
    spacing rule (WEEKLY_SUMMARY held until close-day post + 30 min on the same logical day). `AlarmChannel.CLOSE_DAY`
    (TTL 120).
  - Tests with a fake clock: defaults → one notification 21:00, dinner absorbed; close-day off → the dinner
    reminder is back; quiet hours from 20:30 → close-day at 20:00; Sunday spacing; nothing open → no post.
- [ ] **T546 [S2] `Consistency`, `NextAction.Yesterday`, `LapseLine` (FR-E50, FR-E52, FR-E60…E62, FR-E70).**
  Test-first.
  - `Consistency.week(logged, paused, today)` per FR-E61 (NC-1 (a)); `bars(…, 8)`; Sunday weeks.
  - `TodayRules.nextAction`: `Yesterday(open, photos)` after a fast event, before meals, until 12:00, only with no
    state and not dismissed; `SuggestLifeMode` wins over it.
  - `LapseLine.of(...)`: missed / back / big (≥ 125 % of yesterday's target; not PARTIAL; no pending; not paused).
  - `WeeklySummaryStats` and `CoachContextLoader` take `LoggedDay` for `daysLogged` (averages unchanged).
  - Tests: every branch; a week across DST; a backfilled yesterday flips the chip.

### C. Features
- [ ] **T547 [S1] Snap now (FR-E20, FR-E21, FR-E24).**
  - `FoodRepository.snap(SnapRequest)` (no items, PENDING, PHOTO, idempotent by entry id) — test-first in the repo
    tests; Undo = soft delete.
  - `SnapNow` camera launcher (saved state, cancel = nothing, decode failure = kind line).
  - Today: the leading „צלם“ chip on today's NOW/MISSED meal (NC-2 (a)); the launcher shortcut „צלם ארוחה“
    (`shortcuts.xml`, MealPreselect); the handoff preview's „שמור לאחר כך“.
  - Today shows a pending row (thumbnail, „תמונה · 13:10“, „—“, badge) and „+ N תמונות ממתינות“ under the total.
  - Tests: budget 1 tap (he/en, 100/200 %); process death with the camera open logs once; Undo; totals unchanged.
- [ ] **T548 [S1] The close-day sheet (FR-E03…E09, FR-E12, FR-E26, FR-E33, FR-E36).**
  - `CloseDaySheet` + `CloseDayViewModel(day)`; rows, chips, „+“ to Add food (meal + day), pending section with sizes
    and ⋮, footer (close / partial / fasted / reopen). Every write with Undo (P9).
  - The Today footer row replaces the `DayFooter` switch (its job is tested in the new place first, SC-E8 #1).
  - Estimates via `FoodRepository.logEstimate` / `estimatePending` (FR-E32, E33): never learned, `source = ESTIMATE`.
  - The skipped line on Today's meal card (FR-E08).
  - Tests: each action + Undo; budgets; an earlier day from History; rotation and process death keep the sheet.
- [ ] **T549 [S1] The close-day notification and settings (FR-E10, FR-E11).**
  - `CloseDayPlanner` (an `AlarmPlanner`); actions through `ReminderActionReceiver` (one open meal: known · „בערך:
    רגילה“ · „לא אכלתי“ with the Undo answer; else „לסגור את היום“ · „לא אכלתי יותר“ · „אחר כך“); cancelled by any
    day write; `ReminderScheduler` skips absorbed MEAL fires.
  - Settings › Reminders: „סגירת היום“ on/off + time (a `reminder_config` row `CLOSE_DAY`, default `Daily(21:00)`).
  - Tests: the fake-clock suite (SC-E5); actions write and undo by ids; the notification disappears when the sheet
    closes the day; reboot re-arms.
- [ ] **T550 [S2] The Claude round (FR-E27, FR-E28).**
  - `ClaudeRound.text/ref` (`:core`, test-first); refs written to `claudeRef` of the pending entries; clipboard first;
    sequential send by default; `ClaudeHandoff.buildMultiple` behind „שליחה מרובה“ (Settings › מתקדם, OFF).
  - `ClaudeMealParser.parseAll` (test-first): blocks grouped by ref, last per ref wins; non-ref blocks keep the 1.6 rule.
  - Import: a review queue „תמונה 1 מתוך N“ completing each matching entry (CONFIRMED, CLAUDE, photo kept); the
    one-pending checkbox for a non-ref import; nothing written before Confirm.
  - `skills/kalil-meal/SKILL.md` rule + instructions version; `contracts/claude-meal-share.md` amendment (same commit).
  - Manual test **M-ROUND** in `ops/manual-tests.md` (owner, OnePlus 10T): does Claude accept several photos with the
    text in one share, and answer one block per ref?
  - Tests: refs never `ex-`; a block for an already finished photo → normal review (no silent overwrite); three blocks
    → three reviews; a correction (same ref twice) → the last; a deleted pending entry → that block imports as new.
- [ ] **T551 [S2] Yesterday card and lapse line on Today (FR-E50…E52, FR-E70, FR-E71).**
  - The hero card for `NextAction.Yesterday` → the sheet for yesterday; „לא עכשיו“ (DeviceLocalStore key per day).
  - The lapse line inside it or as a dismissible one-liner; `SuggestLifeMode` gets line B's wording.
  - Tests: until 12:00 only; dismissed stays dismissed after a restart; a finished yesterday removes it; budget 2.
- [ ] **T552 [S2] Consistency replaces the logging streak (FR-E60…E63).**
  - The header chip and its sheet (8 bars) replace `StreakChip` for logging (the fasting chip stays).
  - Progress › Insights first card „ימים עם רישום“ (dataviz rules: one neutral colour, numbers on bars, no red).
  - Remove `LoggingStreak`, its tests and strings; `observeLoggedDays` per FR-E60; History LOGGED uses `LoggedDay`.
  - Tests: chip text per NC-1 (a) incl. the week's first day; paused days; TalkBack strings; screenshots he/en.
- [ ] **T553 [S2] Copy, names and docs (FR-E71, FR-E72, FR-E80, P12).**
  - All strings he/en; `CopyLintTest` bans (FR-E72) and the retired variants („ממתין לניתוח“, „להזנה ידנית“, streak
    copy); What's new 1.7.0 (≤ 4 items).
  - `docs/design-system.md` §M: P12, the P10 rows from the spec's budget table, the §10 `meals` row (close-day
    actions), the 008 components paragraph; `ops/claude-review-prompt.md` (FR-E45).

### D. QA and release
- [ ] **T554 [S1] QA F41–F45 and the gate.**
  - Seven shapes per flow; `python3 android/scripts/qa_coverage.py --check` reads 008's flows with 0 missing.
  - Screenshots re-recorded only where the UI changed; the Hebrew PNGs read at native size.
  - SC-E8 function table → tests: a test-name list in `ops/qa/report-v1.7.0.md`.
  - A first-time audit (D-48) of the sheet, the notification, the chip and the snap flow: 0 S1/S2.
  - The full local gate (fresh, `--rerun-tasks`), `kalil-checkpoint`, `kalil-qa`.
- [ ] **T555 [S1] Release (architect).**
  - A fresh-context review, then fixes; the EGM drift report (`/egm:egm-drift-report`).
  - `FROZEN_V4_SHA256` set (D-58); risk review R41–R48.
  - Version 1.7.0, CHANGELOG, README, `ops/local-release.md` with the next run number (111), CLAUDE.md state.
  - Beta build, smoke on a v3 database (the migration on a copy of real-shaped data), badging.
  - A PR with `[skip ci]`, merge, publish on `downloads`, the APK to the owner with M-ROUND and the NC-1…NC-3
    questions (multiple choice).
