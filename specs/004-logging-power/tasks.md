# Tasks: Logging power (004) → v1.4.0 (one release, owner 2026-11-09)

**Input**: [spec.md](./spec.md), [research.md](./research.md), [gaps.md](./gaps.md). Spec approved 2026-11-09.
**Binding amendments**: [004-goldfish-2026-11-09.md](../../docs/reviews/004-goldfish-2026-11-09.md) (G1–G30, architect) and
[2026-11-10_004-goldfish-builder.md](../../docs/reviews/2026-11-10_004-goldfish-builder.md) (B0–B22, EGM run T452). This file
is the single task list: it already applies both. Where a task body cites a G-/B-number, that text is the spec.

**Order = the order of this list** (G30, B15), not the task numbers:
T450 → T451 → T452 → T410 → T410b → T447b → T453 → T454 → T455 → T430–T449 (✅ T449) → T401–T409 (✅ T409) →
T411, T412, T413, T414core, T414a–e, T418, T420b, T415, T416, T417 (✅) → T419 (release). T420a was done early (B22).

**Rules**
- One release (v1.4.0). Internal ✅ checkpoints in run order: T449, T409, T417; the release gate is T419.
- **No APK with schema 3 leaves the branch before T419** (B3, D-58): no alpha, beta or chat build in between. A column
  found missing after a schema-3 build left the branch = a 3 → 4 migration task.
- Every Phase 20.5 finding gets a regression test that fails before the fix (SC-L5); its name goes into the review
  doc's coverage table at T449.
- Method: skills kalil-task (🧪 = test first in `:core`), kalil-screen, kalil-migration, kalil-qa (seven shapes, real
  touches, per-keystroke typing, Hebrew, tap budgets), kalil-checkpoint, kalil-release (local release, `ops/local-release.md`).

**Glossary**: D-nn = docs/decisions.md · G-nn = architect Goldfish amendments · B-nn = builder EGM resolutions ·
SM-D/F/T-nn = docs/reviews/state-machines-2026-11-09.md · DR-/DD-nn = drift reports in docs/reviews/ · F-nn = QA flows
(specs/001-mvp-core/qa-flows.md) · US-L/FR-L/P8–P10 = spec.md · [Lnn] = gaps.md · S1–S4 severity = docs/qa-strategy.md ·
seven shapes = good, bad, mixed, edge, interruption, recovery, first-time · logical day = the day that starts at 04:00 ·
EGM artifacts = `docs/reviews/`.

## Phase 20.4 — v1.3 leftovers, EGM checks, schema

- [x] T450 EGM setup: plugins can't be installed in this session → `git clone --depth 1` to a temp folder outside the repo;
  skills followed by reading `skills/*/SKILL.md`; Goldfish reviewers = fresh subagents that first read `agents/<persona>.md`.
  No EGM file is committed.
- [x] T451 EGM drift-report on 1.3.0 over specs/001, 002, 003, `contracts/`, `docs/design-system.md`, `skills/kalil-meal/SKILL.md`
  → `docs/reviews/2026-11-10_DRIFT_REPORT_builder.md`, merged into `2026-11-09_DRIFT_REPORT.md` (architect wins on conflict).
- [x] T452 EGM Goldfish review of this file (preset uninterrupted) → B0–B22 in
  `docs/reviews/2026-11-10_004-goldfish-builder.md`; resolutions logged in `ops/questions.md`; this file rewritten (B0).
- [x] T410 Migration 2 → 3 (additive), exactly the G5 columns (food_entry claudeRef, claudeFingerprint + non-unique index,
  copiedFromId, importedAt · food_item qty, unit, ml · library_food basis, servingsJson, archivedAt, totalGrams, origin
  DEFAULT 'LEARNED', lastQty, lastGrams · water_entry drink DEFAULT 'water', foodEntryId, foodItemId · fast_log kind DEFAULT
  'PLANNED' · weekly_summary noticePostedAt). No push-sequence column (B1). MigrationTest (every v2 row survives, defaults
  set), schema-freeze test (G5), downgrade guard (G6: an older app opening a v3 DB shows "this data needs Kalil ≥ 1.4" +
  Export, never a crash loop). Files: data/entity/*, data/KalilDatabase(.Factory).kt, schemas/3.json, MigrationTest. (kalil-migration)
- [x] T410b Docs (G29): data-model.md v3 · backup-format.md v2 (per-app names, installId/writeSeq, the G3 table, keep the
  newest 10 kalil-previous-*, the G3 table as amended by B6, `writeSeq` = the envelope's write-clock high-water mark
  (informational, B1; G4's pushSeq is superseded by B1), unknown enum → default: FoodSource → TEXT, drink → other; `geminiModel`/`aiEnabled`
  deprecated, still written) · design-system.md Part A P8–P10 · data-repo-layout.md + ops/claude-review-prompt.md (fluids,
  drink type, qty/unit) · claude-meal-share.md Kalil behaviour G9–G13 · risks.md R27–R31 · spec.md (FR-L02 check =
  "updatedAt unchanged and not deleted", FR-L05 without "pager", FR-L09 = G5) · gaps.md (archivedAt per G23).
- [x] T447b QA cases first (G28): write F23–F28 in `specs/001-mvp-core/qa-flows.md`; each case: shape, steps, expected
  result, Robolectric or `[D]` (also on the OnePlus 10T).
- [x] T453 Fix all 1.3 leftovers. One line per ID is added below after T451 (B10): file · change · regression test, or
  "obsolete: D-52 (reason)". Sources: every code drift in `docs/reviews/*DRIFT_REPORT*.md` (DR-…), every doc drift (DD-…,
  fixed in the doc), C-10 (send an old ≤ 1.2 photo to Claude), C-11 (old review flashes "waiting"), C-15 (Settings
  wording), L13 (yesterday's time uses the zone offset at that instant), every Kept / Left / "next round" item in
  `ops/questions.md` from the 003 re-audits (Phases 17–20), the flaky Settings language-switch test (root cause, no
  retry), 003 Phase 19c (T343–T347) marked superseded by D-52. C-13 and L11 close in T420b and T436.
  **T453 checklist (B10)** — `[ ]` until fixed; each has a test or a doc diff:
  - Drift S2: DR-01 ✓ day file fasting/trend/check-ins + contract test · DR-02 ✓ notification intensity (Calm/Normal/Intense,
    `:core` rule, Settings › Reminders; onboarding step not added — see ops/questions) · DR-03 ✓ Claude's focus card (coach notes) · DR-04 ✓ "Recently
    deleted" (30 days, Restore via G20) · DR-05 ✓ fast history + fasting streak (FastHistoryTest, FastingHeroTest) · DR-20 ✓ parser test · DR-21 ✓ DR-22 ✓ (T420b: update by ref; drinks to the drinks diary).
  - Drift S3: DR-06 ✓ walk reminder pace rule (`:core`) · DR-07 ✓ (T446c) · DR-08 → T433b · DR-09 ✓ target resolution + day
    `complete` from `:core` · DR-10 ✓ clock bypasses → DayClock · DR-11 ✓ contract narrowed · DR-12 ✓ cleanup (gemini fixtures,
    stale comment) · DR-23 ✓ hidden fat already included note · DR-24 ✓ import validation (null confidence = LOW, unit list,
    P+C+F>0 guard) · DR-25 ✓ Claude tab only when token valid + a review synced (ClaudeTabVisibleTest) · DR-26 ✓ (1.3) guard test · DR-27 ✓ Gemini
    leftovers + 12 unused strings · DR-28 ✓ Claude note spotlight on Today · DR-29 ✓ haptics wiring · DR-30 ✓ value spring,
    animated numbers, compact numbers · DR-31 **narrowed** (T419, D4-05): drinks done in 1.4 (today + 7-day sheet,
    T414c); weight/steps/workouts/micro detail sheets → **1.4.1** (each tile already opens its full screen — weight
    chart, Progress › Workouts, steps settings — so nothing is unreachable; a sheet per tile is polish, not a gap) · DR-32 ✓ greeting + streak chip · DR-33 ✓
    fasting hero split + editable times · DR-34 ✓ baseline profile, Claude card shared element, remove true-black toggle ·
    DR-35 ✓ highlight after log, pull-to-refresh, segmented Progress tabs (ProgressTabsTest; intensity onboarding step → with DR-02) · DR-B01 ✓ Claude badge (T420b) · DR-B02 ✓
    NextAction water pace / fast event / NUDGE · DR-B03 ✓ steps chart + micro bars · DR-B09 ✓ workout vs micro channels ·
    DR-B10 ✓ meal reminder "Log favorite" (built in T418: `T418MealReminderActionsTest`; D4-11).
  - Drift S4: DR-B04 ✓ `pendingPhotos` · DR-B05 ✓ FAB radius · DR-B06 ✓ NextActionCard radius · DR-B07 ✓ bento gaps · DR-B08 ✓ hero
    type · DR-B11 fasting notification actions.
  - Doc drift DD-01…DD-10, DD-20…DD-25 and DD-B01…DD-B11 ✓ fixed in the docs (T410b + fb44c82 + DD-B03 in fed4aca; status in the drift report).
  - 003 kept items: R-17 + A-09 gear icon ✓ · R-20 30-day tile text ✓ · L2 ✓ Back inside Settings (Leftovers003GuardTest) · L4 → T444 · L6 ✓
    hub subtitles (test on API 36; Android 12 itself is manual, owner on 15) · E-07 weekly notifications open Progress ✓ · A-03/N-01 → T443 · A-04 ✓ monthly drill
    "check the backup" button · A-05 ✓ Claude wizard create-repo step + plain words, weigh-in jump confirm in the
    notification + edit/delete past weigh-ins ✓ (WeighInsTest) · A-06 ✓ steps permission hand-off (F15_U4, F10_U1) · A-07 Undo 6 s (G20) + DR-04, life-mode
    Save button ✓ · A-08 sheet scrolls ✓, Welcome GitHub restore under "more ways" ✓ (WelcomeMoreWaysTest) · N-02 ✓ battery/missed banner on
    Today · N-06 ✓ past-day note · N-07 ✓ "weight from scale" link + plainer Claude copy · N-08 ✓ remembered HC "no" · N-09 ✓ units
    in labels + article · N-10 ✓ folder permission check · N-11 ✓ LTR minus (SignedKgRtlTest) · N-12 ✓ ring text at 200 % ·
    N-13 ✓ copy pass · Phase 12 S4s: PortableSettings Claude limit + HC steps ✓ (already carried), ENTRY_GONE closes (T438), bundle summary
    dismiss, conflict keeps typed text (T403) · C-10 ✓ send an old photo to Claude · C-11 ✓ no "waiting" flash · C-15 ✓
    Settings wording · L13 ✓ zone offset for "yesterday" · flaky F12_G1 ✓ (root cause: waitUntil + runBlocking starved the
    main looper; shared `eventually`) · Phase 19c superseded ✓.
  - Found by the doc-drift pass: ✓ `review_waiting_hint` no longer promises Gemini recognition (D-52 copy) ·
    `kalil-previous-*` safety copies are never pruned but backup-format v2 says "newest 10 kept" → done in T433b (D-56).
  - Obsolete by D-52 (feature removed): N-03, N-04, N-05, A-06 (coach copy), Phase 19 LOWs (403/SSL/picker/thinking).
  - **Closed in T419 (D4-11).** Moves to **1.4.1**: DR-31 tile sheets for weight, steps, workouts and micro (above);
    the drink values editor (FR-L10 / G12 "editable drink values", D4-12). DR-B11 fasting notification actions follow
    T419's D4-10 decision (data/notification fixes). Logged in `ops/questions.md` (T419 fixes B).
- [x] T454 Distribution (B3: no schema-3 APK before T419 → here only the script and a dry run; the first real publish is
  T419's v1.4.0): publish each local beta as the GitHub **Latest** release through the REST API with the session's
  GitHub credentials (never written to the repo, B21); if the proxy blocks uploads, say so in `ops/local-release.md`, keep
  the chat-file fallback, and the README states the current beta version and date.
  ✓ `android/scripts/publish_release.py` + dry run: REST OK, binary uploads refused by the proxy (415) → chat file; the
  README line with version/date is written at T419 (logged in `ops/local-release.md` and `ops/questions.md`).
- [x] T455 The owner's 3 real meals (T357) and `ops/feedback.md` items received **before T417 starts** become fixes in
  1.4.0; later items go to 1.4.1 (B3).

## Phase 20.5 — Stability foundation (state machines, D-54)

Source: [state-machines-2026-11-09.md](../../docs/reviews/state-machines-2026-11-09.md), 55 findings. Pattern for all: one
explicit sealed state in `:core` (test first) · one writer (Room transaction; never a coroutine Mutex inside it, B5) ·
idempotent operations · every trigger calls the same "recompute from saved state". Findings already fixed in ca132a7
(SM-F-08 singleTask, Review `saving` reset, the share + copy double save) get a guard test marked "fixed in ca132a7" (G27).

### `:core` first (🧪 test first, pure Kotlin)
- [x] T430 🧪 `FastLogState` = the persisted fast row's lifecycle (Create `core/habits/FastLog.kt`; `FastState`/
  `FastingStateMachine` stay the derived display state, B11): windows as zoned instants, never "now − minutes"; transitions
  plan start, manual early start, manual end, breaking food logged, breaking food removed → reopen, plan change; invariant
  ≤ 1 ACTIVE; G15 rules (threshold `fastBreakKcal`, reopen, early/planned merge, broken EARLY not a failure) [SM-T-01, T-02, T-08, T-09]
- [x] T431 🧪 `NotificationGate` (Create `core/notify/NotificationGate.kt`, built on `QuietHours`; replaces
  `MessageDeliveryPolicy.isQuiet/quietEnd` and the per-file quietEnd copies, B11): G16 matrix as a table test; quietEnd
  DST-correct; snooze bound to its logical day; meal-reminder minute wraps at midnight; reliability = rolling 7 days
  [SM-T-03, T-05, T-06, T-12, T-15]
- [x] T432 🧪 Sealed `SyncState` (NotConfigured, TokenMissing, NeedsChoice, Adopted), `MessageLifecycle` (edited accept =
  ACCEPTED + `acceptedEdited`, STALE = derived predicate, EXPIRED 24 h after deliverAt, missing row = gone; G24, B12),
  `AiStatus` transitions, `OnboardingStep` + `OnboardingPath` moved to `core/onboarding/` and persisted (path, step,
  profileSubStep; G27) [SM-D-05, D-06, D-19, F-15, F-01]

### Data safety (S1 first)
- [x] T433a Device-local store (Modify: `SyncAdoption` generalised, `noBackupFilesDir`): adoptedFolder, push cursors,
  lastBackupCounts, installId, deviceId, adoptedFromChecksum, alarm ledger (G4); one-time copy only on a real upgrade
  (no installId yet + legacy keys present, B6), otherwise old keys deleted; the G3 overwrite decision table with the one
  blocking choice (Restore · Replace with this phone · Keep separate), answer persisted [SM-D-01]
- [x] T433b Per-app files (G2): `kalil-<appId>-latest.json`, `daily/kalil-<appId>-<date>.json`; legacy names still read; Also prune `kalil-previous-*` to the newest 10 (backup-format v2; found in T453).
  restore lists every app's files (appId, version, exportedAt; newest suggested, DR-08); backup format v2 (G1, 1→2
  converter, fixture) incl. `PortableSettings.fastBreakKcal` (B9), `cups`, `drinkOverrides`. Files: backup/FolderBackupWriter.kt,
  BackupSerializer.kt, BackupService.kt, RestoreService.kt, fixtures [SM-D-02]
- [x] T434 Folder file set: rename checked for photos; a local photo is deleted only after its folder copy exists;
  at write start, latest missing + tmp valid → rename tmp first; keep the newest 10 kalil-previous-*. Files:
  backup/FolderBackupWriter.kt, BackupService.kt [SM-D-03, D-14]
- [x] T435 One `DataMutex` for backup, restore, push (G7: no network/SAF I/O while holding it; read snapshot → release →
  upload → re-lock → compare-and-set cursor); export inside one read transaction; restore copies its source to
  `files/restore-pending/` and resumes idempotently; message writes are single-column UPDATEs; 30 s timeout outcome per
  B20. Files: Create backup/DataMutex.kt; Modify BackupService, RestoreService, SyncService, DataRepoExporter,
  ClaudeNotifier [SM-D-09, D-11, D-13]
- [x] T436 After every restore / adopt: the write-clock high-water mark reloaded (B1), push cursors cleared, lastBackupCounts = live counts, AiStatus sweep, keys
  prompt only for keys really missing; snapshot pushed with every push that has changes; BackupWorker doesn't retry
  INTEGRITY_PAUSED / NEWER_FORMAT [SM-D-04, D-07, D-08, D-10, F-15, L11]
- [x] T437 Sync wiring from `SyncState`: the Restore/Replace choice from `!isAdopted(repo)`; pull never clears
  remote_exists; token_missing with a fix button; `observeIsSet` = decryptable; pull steps that write to GitHub skipped
  unless adopted; "already scheduled?" = any ENQUEUED/BLOCKED; push cursor = DB-derived monotonic write clock (B1, G8;
  merge stays last-write-wins). Files: sync/SyncService.kt, SyncWorker.kt, DataRepoExporter.kt, data/secrets/SecretStore.kt
  [SM-D-05, D-06, D-15, D-16, D-17]
- [x] T438 Messages & crash files: `MessageLifecycle` wired (edited accept, STALE sweep, hard-deleted row); save NOTIFIED
  before posting; weekly summary `noticePostedAt` (post, then mark; idempotent); crash reports tmp → rename; `crash/` and
  `reminder_log` excluded in `data_extraction_rules.xml` and `backup_rules.xml`, with a test parsing both (G26)
  Files: notify/ClaudeNotifier.kt, claude/ClaudeActions.kt, coach/WeeklySummaryNotice.kt, diagnostics/CrashLog.kt,
  res/xml/*backup*rules.xml [SM-D-18, D-19, T-17]

### Logging & Undo
- [x] T439 Idempotent, atomic logging (Manual, AddFood, Library, Barcode, Review, Claude): entry id created once and kept
  in SavedStateHandle (upsert); `saving` guard on every save/log button; all food mutations through FoodRepository with
  the side-effect steps in one NonCancellable `withTransaction` (B4: fast recompute, fingerprint on the row with the 24 h
  duplicate check of G9, library deltas, Undo snapshot; alarms/widgets after commit) + architecture test; whole form in
  SavedStateHandle; library `useCount + 1` and find-or-create in one DAO transaction; `logAmount` respects deletedAt;
  **WriteClock** (B1): one injected stamper for every repository `updatedAt`, `max(now, hwm + 1, row.updatedAt + 1)`, plus an
  architecture test banning raw `updatedAt = clock…` stamps. Files: data/repo/*, food/LibraryRepository.kt, ui/add/*,
  ui/claudemeal/ClaudeMealViewModel.kt [SM-F-05, F-09, F-10, F-16, D-12]
- [x] T440 Undo = inverse (G20; Modify the sealed `UndoEvent` in food/UndoEvents.kt, keep replay/consume): `FoodRepository.undo(event)`
  reverses entry, broken fast (reopen), fingerprint, library deltas, Review confirm (back to PROPOSED) in one transaction,
  writing updatedAt from the WriteClock (B1); UI events collected only while RESUMED; singleTask guard test (fixed in ca132a7)
  [SM-F-06, F-08, F-11, T-02]
- [x] T441 Form correctness: Review Confirm version check (`saveIfUnchanged`; the `saving` reset is fixed in ca132a7 →
  guard test); offSchedule recomputed when slot/time changes; check-in re-checks deletedAt and queues more than one;
  `observeDay` = one query via `EntryWithItemsRow` (@Embedded + @Relation, deleted items filtered, B14). Files:
  ui/add/ReviewProposalViewModel.kt, data/repo/FoodRepository.kt, data/dao/Daos.kt [SM-F-13, F-14, F-19]
- [x] T442 Claude clipboard banner: offer = clip fingerprint minus imported (live entry with that fingerprint in 24 h, or
  the legacy set) minus dismissed, re-checked on every focus; Gemini leftovers deleted; `geminiModel`/`aiEnabled`
  deprecated in the contract (still written). Files: ui/claudemeal/ClaudeClipboard.kt [SM-F-07, F-17]

### Flows & day
- [x] T443 Onboarding: persisted `OnboardingStep`; "done" only when leaving the last step; start routes to the saved
  step; one-shot events so Back works; coach-mark step increments inside one `dataStore.edit`; celebrations serialized.
  Files: ui/onboarding/*, ui/KalilApp.kt, MainActivity.kt, celebrate/Celebrations.kt [SM-F-01, F-02, F-18]
- [x] T444 Absolute selected day: `selectedDay: LocalDate?` (null = today), reset per G18 (ON_START after ≥ 30 min in the
  background, or when the logical day changes); celebrations only for today; life-mode planned end from `clock.today()`
  in the repository. Files: ui/today/TodayViewModel.kt, TodayScreen.kt, lifemode/LifeModeRepository.kt [SM-F-03, F-04, F-12]

### Time
- [x] T445 Fast log wiring: recompute (T430) inside the food-write transaction (B5); early vs planned per D-55/G15;
  "window closes soon" skipped while a manual fast is active; the ongoing notification uses a system Chronometer and is
  updated only at phase edges; `fastBreakKcal` DataStore key + Settings › Habits row (B9). Files: habits/HabitsRepository.kt,
  FastingAlarms.kt, FastingOngoing.kt, data/settings/SettingsStore.kt, ui/settings/HabitSettings.kt [SM-T-01, T-08, T-09, T-13]
- [x] T446a 🧪 `:core` AlarmPlan: next alarm per channel from saved state + catch-up rule (G17 TTLs; at most one per kind;
  the condition must still hold), channels incl. PLANNED_ENTRY (B8) and held notifications (B17)
- [x] T446b `AlarmCoordinator` owns AlarmManager (one mutex, idempotent recompute); existing schedulers
  (ReminderScheduler, FastingAlarms, MovementAlarms, ClaudeNotifier, CravingTimer) become pure planners; AlarmLedger =
  ReminderLog generalised, device-local (B11); snoozes persisted; legacy request codes cancelled once on MY_PACKAGE_REPLACED
  [SM-T-07, T-10]
- [x] T446c One receiver for every trigger (boot, update, TIME_SET, TIMEZONE_CHANGED, settings, quiet-hours edit,
  restore) + the API 31–32 exact-alarm permission receiver; exact-alarm-denied notice with a fix (DR-07). Files: Create
  notify/AlarmTriggers.kt; Modify AndroidManifest.xml, notify/ReminderReceivers.kt [SM-T-11, T-16]
- [x] T447a Every poster goes through `NotificationGate` (reminders, WeeklyTarget, DailyChecks, weekly summary, Claude,
  fasting). Files: notify/*, target/WeeklyTargetWorker.kt, health/DailyChecksWorker.kt, coach/WeeklySummaryNotice.kt,
  habits/FastingAlarms.kt [SM-T-03, T-05, T-06, T-12]
- [x] T447c Notification ids and alerting: new firings alert (OnlyAlertOnce only for in-place updates); per-slot meal
  ids; unique Claude bundle ids; reliability counters reset only after posting; widgets also update at day start and
  meal-window edges. Files: notify/ReminderScheduler.kt, ClaudeNotifier.kt, widget/* [SM-T-04, T-12, T-14, T-15]

### QA & gate
- [x] T448a F28 data cases (reinstall → same folder [D]; alpha + beta in one folder [D]; photo rename failure; GitHub
  restore from an older snapshot; remote_exists + pull in one run; reinstall without token; Replace restore then push;
  restore during backup/push; fresh install → Keep separate → update → still separate (B6))
- [x] T448b F28 food/UI cases (double-tap Save; process death mid-confirm in Claude/Review/Barcode/Manual; Share from
  Claude while Kalil is open [D]; Undo of a fast-breaking meal; onboarding killed at every step [D]; 04:00 rollover while
  a past day is shown; life mode chosen on a past day; log a meal while the fasting alarm fires (B5))
- [x] T448c F28 time cases (DST fall-back and spring-forward in Asia/Jerusalem; time-zone jump mid-fast Asia/Bangkok ↔
  Asia/Jerusalem; re-stamp in a DST gap (B18); reboot at window close with two concurrent syncs; Doze-delayed alarm;
  phone off 22:00–08:00 → ≤ 1 per kind; "Later" across quiet hours and midnight; two reminders while the first is in the
  shade (must alert); weekly target at night / in Sick mode; Claude message held across a 03:00 reboot (B17);
  notification "בטל" (Undo) after process death (B7); clock set back 2 h after an edit → still pushed (B1))
- [x] T449 Coverage gate: finding → task → test table appended to the review doc (every SM-* ID has a regression test);
  a fresh subagent re-reviews the state machines → 0 S1/S2; ✅ internal checkpoint (no release)
  ✓ 2026-11-09: re-review #1 FAIL (13 new) → fixed; #2 FAIL (R2-01/02) → fixed; #3 **PASS** (0 S1/S2; R3 S3/S4 fixed
  in a follow-up). Reports: `docs/reviews/2026-11-09_state-machines-rereview-{1,2,3}.md`; coverage table 55/55 in the
  review doc §6. Ponytail plugin not installable here → ponytail review done by a fresh "simplify" pass at T417/T419.

## Phase 21 — Edit, delete, repeat

- [x] T401 🧪 `:core` extend `PortionMath` (grams / portion / multiplier), LogicalDay re-stamp on time/day change (G18, B18),
  `CopyPlan` (G19) [L2, L3, L4]
- [x] T402 🧪 FoodRepository: update, move, copy (new ids, re-stamped, `copiedFromId`, ref/fingerprint null), duplicate,
  softDeleteMany/restoreMany; batch Undo events (G20) [L4, L10, L12]
- [x] T403 Edit sheet (US-L1, G11, G21): items each with amount (keypad pre-selected) + unit; meal-level ×½ / ×2; meal
  (incl. "אחר" = Other), time and day, note, Duplicate, Delete, per-item "העבר את הפריט" (move this item); live rescale;
  saves through `saveIfUnchanged(expectedUpdatedAt)` with Keep mine / Use theirs; edit mode removed from ManualEntry;
  Undo for the edit [L2, L3, L12, L14, SM-F-10 edit part, F-11, F-13 slot edit]
- [x] T404 Delete any way (US-L2, G22): full swipe (RTL Compose test, owner confirms on device at T419), Delete in the
  sheet, ⋮ row menu; one-time hint [P8, FR-L05, FR-L11]
- [x] T405 Selection mode (FR-L04, G22): long-press, contextual top bar "N נבחרו" (N selected), meal-header select, Select
  all ("מחק N פריטים" / "השאר" = delete N items / keep), bottom bar Move / Copy / Delete / Save as meal, Back exits,
  swipe off, FAB hidden, TalkBack actions [L10]
- [x] T406 Move/Copy targets (G19): a meal, the shown day, the next day, chosen dates up to +7 (planned entries); the
  "כמו אתמול" (Same as yesterday) chip and "+" on every meal card [L4, L5]
- [x] T407 Re-log amount step + "+" quick-log (lastQty/lastGrams, G23) + quick calories in the add sheet; barcode slot
  picker [L1, L5]
- [x] T408 Past days: barcode and Claude import target the selected day [L9 part]
- [x] T409 QA F23 + F24 in seven shapes with tap budgets; ✅ internal checkpoint (no release)
  ✅ internal checkpoint 2026-11-09, 25 cases (F23 14 incl. new G4/B3, F24 11; all [A] automated, [D] in
  `ops/manual-tests.md` › "QA pass 1.4 (F23/F24)"; coverage 299/299 + 27 planned F25–F28), bugs BUG-024 S2 (edit sheet
  had no "+ Add item": an old waiting photo was a dead end; F05_R1 restored end to end), BUG-025 S4, BUG-027 S4 fixed;
  BUG-026 S4 open (backlog). Tap budgets measured: amount 2–3/≤3, delete item 1/1, delete meal 3/≤3, move item 3/≤3,
  repeat yesterday 1/≤2, re-log usual 2/≤2. Gate green: ktlint, detekt, lint, :core:test 481, :app 802, Roborazzi, APK.

## Phase 22 — My foods, drinks, smart reminders, Claude meals (run in this order)

- [x] T411 🧪 `:core` FoodDefinition on top of PortionMath: per 100 g ↔ per portion, named portions, recipe share by
  grams (G23) [L6, L13]
- [x] T412 My foods screen (filters מועדפים / שלי / ארוחות / מתכונים = favorites / mine / meals / recipes, G23) +
  create/edit form (label order, per 100 g default, portions), rename, favorite, Duplicate & edit, archive (+ archived
  filter); manual items can be saved [L6]
- [x] T413 Barcode miss → "צור מהתווית" (create from the label) pre-filled (barcode only, G30) [L6]
- [x] T414core 🧪 `:core` DrinkCatalog (G12, 100 % toward the goal, owner overrides), FluidPace (G14), MealTimeLearner
  (G14; ignores copies and planned entries, B8) [US-L7, US-L9]
- [x] T414a Cups (G14): "שתייה" (Drinks) card with editable cups, "+ אחרון" (+ last), "אחר…" (other…), "−" [L7]
- [x] T414b Drink types and the caloric link (G13): one FoodRepository function owns both sides (B4); possible-duplicate
  prompt [L7, L11]
- [x] T414c Drinks timeline: edit, swipe, Undo, past days (shared detail-sheet pattern, DR-31) [L7]
- [x] T414d Fluid goal in "היום שלי" (My day) with a plain explanation [L7]
- [x] T414e Notification + widget usual cups with "נשמר · בטל" (Saved · Undo; idempotent receiver, B7) [L7]
- [x] T418 Smart reminders (US-L9, G14): FluidPace alarm via AlarmCoordinator, meal-time "להזיז?" (Move it?) card, actions
  usual cup / כמו אתמול / צלם ב-Claude (hidden when Claude isn't installed, G25) / snooze 30 min / mute today [US-L9, G14]
  ✓ `:core` SmartReminders (pace alarm: today's next or tomorrow's first, no nudge 30 min after a drink, intensity
  spacing; meal actions max 3 — Android shows three — with Later always; DR-B10 favorite per meal); water pace = one
  setting in the water row's scheduleJson (`pace`, absent = on; the fixed interval stays when off); "mute today" and
  pace nudges in the AlarmLedger (device-local, survive reboot); mute is also offered on the "Later" answer;
  FoodRepository.copyOnce (ids from the firing's action id, B7); Today "להזיז?" card (MealMoves) under the meals.
  Tests: SmartRemindersTest, T418SmartRemindersTest, T418MealReminderActionsTest (Hilt, real receiver), T418MealMoveTest.
  Tap budget "log same as yesterday from the notification" = 1.
- [x] T420a 🧪 Parser accepts `ref` (ex- ignored) / `drink` (G12 codes, unknown → other) / `ml`; fixtures = every SKILL.md
  example (done early with DR-20, B22)
- [x] T420b Claude meals first-class (US-L10, FR-L13): FoodSource.CLAUDE (1.3 imports stay TEXT, B13); update-by-ref per
  G10 (Jaccard on normalised names, B19; one `Replaced` Undo; one-line kcal diff); duplicate detection (G9); qty/unit
  saved and editable; drink items into the drinks diary (G13); imported meals use the edit sheet, move/copy, delete, כמו
  אתמול, save as My food; badge "Claude" (C-13) [L15]
- [x] T415 Recipes: ingredients + total cooked weight, log by grams/share (G23) [L13]
- [x] T416 History: calendar to any past day; Diary tab = day list [L9]
- [x] T417 QA F25 + F26 + F27 + F05 (correction re-share, duplicate, drink block) in seven shapes with tap budgets;
  migration + backup round trip on an old backup; ✅ internal checkpoint
  ✅ internal checkpoint 2026-11-09, 53 cases (F25 9, F26 9, F27 9, F05 26 incl. 11 new: G5 G6 B6 B7 M2 E2–E4 I2 R2
  U3), coverage 337/337; bugs BUG-028 (S3, drinks − removed the wrong drink after midnight), BUG-029 (S4, refused macro
  not marked), BUG-030 (S3, empty My foods filters gave no way forward), BUG-031 (S3, Hebrew diff arrow backwards) —
  all fixed with regression tests; 1.3.0 backups (v1/schema 2) → schema 3 → 1.4 features → backup v2 → restore:
  every table identical (OldBackupRoundTripTest, MigrationTest T417); tap budgets met (label food 5 fields + Save,
  My food 2, usual cup 1, edit drink ≤ 3, Claude correction 1); full gate green (core 516, app 917 tests).

## Release v1.4.0

- [x] T419 EGM drift-report on 004 against the new code (0 S1/S2 drift) + independent first-time re-audit of all logging,
  drinks and reminders + F28 re-run → 0 S1/S2; full gate fresh (`--rerun-tasks`); ✅ checkpoint + local release
  **v1.4.0** (run number ≥ 104, Latest via REST per T454; schema 3 frozen from here: set `FROZEN_V3_SHA256`); README "How
  to log" + What's new

## Phase 23 — v1.4.1 targeted fixes (owner request 2026-11-11)

Amended by the Goldfish review `docs/reviews/2026-11-11_phase23-goldfish.md` (#1–#18). Rules:
- **Schema 3 is frozen for 1.4.1** (owner rule 2026-11-11; D-58 freezes v3 itself): no `Migration`, no column; the gate
  shows `FROZEN_V3_SHA256` green. New DataStore keys are **device-only** and never added to `PortableSettings`; the
  backup golden fixtures stay byte-identical (#11).
- Pure logic in `:core`, test-first. **Regression-first** (a test that fails on 1.4.0 before the fix, logged as
  command + test name in `ops/build-log.md`) applies to: T460a (#1 marker), T460b (Snap always copies), T460d, T461
  tap behaviour, T462 ordering, T463 entry, T464 round trip.
- Hebrew + English, RTL, TalkBack, 200 % (P1–P10, Constitution IV).

- [x] T459 First: this Goldfish review applied (done) + **F29 "Snap first-time"** cases written in
  `specs/001-mvp-core/qa-flows.md` (seven shapes) before any T460 code (#10).
- [x] T460 🧪 Snap in Claude — first-time gap (D-60, amends D-52).
  - T460a 🧪 Bundled instructions (#1, #3): `android/buildSrc` pure function `generateClaudeInstructions(skillMd)` +
    Gradle task (`@InputFile` = `skills/kalil-meal/SKILL.md`, output `build/generated/assets/claude/kalil-instructions.txt`,
    never checked in, wired into the app's assets). Output = first line `KALIL-INSTRUCTIONS v<sha8 of SKILL.md>` + the
    SKILL.md body without frontmatter, keeping only what lies between `<!-- compact:start -->` / `<!-- compact:end -->`
    markers added to SKILL.md (block format, fields, rules, ONE example: packaged fruit), ≤ 6,000 characters.
    `ClaudeMealParser.parse` returns `NoBlock` for any text containing `KALIL-INSTRUCTIONS` (amended 2026-11-11,
    V1-02 / V2-03: only the header line `^KALIL-INSTRUCTIONS v[0-9a-f]{8}$` on a line of its own; the word in prose
    parses — `claude-meal-share.md`). Tests: buildSrc golden
    (`kalil-instructions.golden.txt`, a SKILL.md edit forces a golden update in the same PR); every field name in
    SKILL.md's Fields table appears in the output; app: the text given to ClipboardManager == the asset; regression
    (fail on 1.4.0): banner `check()` with the bundled text → no offer, `parse(bundled)` → NoBlock; T350 fixtures
    still parse.
  - T460b The existing Snap action (capture sheet, Add-food chip, meal reminder action, widget) **always** copies the
    bundled text, then opens Claude — no second button (#2). Hint as a snackbar before Claude opens: "הדבק בתחילת צ'אט
    חדש, צרף תמונה ושלח" / "Paste at the start of a new chat, attach the photo, send" — no own toast on API 33+ (#12).
    If the clipboard holds a not-yet-imported Claude meal, offer its import first (#13). The guide dialog, Settings ›
    Log food with Claude and the onboarding step say **"העתק הוראות ופתח את Claude" / "Copy instructions & open
    Claude"**. Device-only DataStore flag `claudeProjectSetUp` ("I set up the Project", T460c) switches Snap to
    open-only (with a way back). Tap budget Snap → Claude = 1. Claude not installed → the existing fallback.
  - T460c "הגדרה חד-פעמית (מומלץ)" / "One-time setup (recommended)" screen: 1. "צור ב-Claude פרויקט בשם Kalil" /
    "Create a Claude Project named Kalil" 2. "הדבק את ההוראות ב׳הוראות הפרויקט׳" / "Paste the instructions into
    Project instructions" 3. "התחל ארוחות מתוך הפרויקט" / "Start meals from that Project"; "קל יותר במחשב" / "Easier
    on a computer"; buttons "העתק הוראות" / "Copy instructions" and "הגדרתי את הפרויקט" / "I set up the Project".
  - T460d (#6) Share and "הדבק מ-Claude" only: the NoBlock screen keeps its question line and replaces the skill
    sentence with "אם Claude לא קיבל את ההוראות, העתק אותן שוב והדבק בתחילת צ'אט חדש" / "If Claude didn't get the
    instructions, copy them again and paste them at the start of a new chat" + [העתק הוראות / Copy instructions].
  - T460e (#18) One line under T460c: "כבר משתמש ב-skills של Claude במחשב? ה-skill kalil-meal עושה את אותו הדבר." /
    "Already use Claude skills on a computer? The kalil-meal skill does the same." No install steps in the app.
  - T460f (#4) Replace `claude_guide_skill`, `claude_skill_*`, the skill help dialog; skills README (drop "work in the
    Claude Android app too", update "Until Kalil 1.4"); claude-meal-share.md line 3; record **D-60**.
  - QA (#5): device steps in `ops/manual-tests.md` — (a) pasted ~6k text + photo → `kalil` block; (b) Project created
    / instructions edited on Android or only on the web; (c) a photo chat in the Project → block. Unverified here →
    the copy says "easier on a computer" and ops/questions.md lists it for the owner.
- [x] T461 (#7, #17) DR-31 detail sheets: tapping a tile body opens its sheet; the sheet's primary action keeps
  today's tap (weight "פתח את גרף המשקל" → Progress with the shared element; workouts "Log workout"; micro "+1").
  `:core` `WeekSeries` (generalised from `DrinkCups.week`, nullable): weight = last weigh-in per day (null = none);
  steps = Health Connect daily total (no sheet when steps are off); workouts = count per day; micro = count per day
  (no sheet when the target is 0). `WeekSparkline` moves to `ui/components` (colour + spoken text; nulls skipped;
  time runs right→left in Hebrew like the drinks one) — screenshot per tile, en/he. TalkBack reads the 7 values.
- [x] T462 (#8) Restore list (DR-08) in Settings › Backup: "Restore from folder" lists every backup in the chosen
  folder — per-app `latest`, `daily/`, `kalil-previous-*` and local safety copies — with app (alpha/beta/this),
  date and record count, newest `exportedAt` first and pre-selected; a newer-format file shown disabled; choosing
  one goes through the existing confirm + the D-56 table. Read-only listing via `RestoreService`; no format change.
  (Amended 2026-11-11, V1-06 / V2-03: each row says its kind — backup, earlier copy, safety copy — and the newest
  restorable **regular backup** is pre-selected, never a safety or earlier copy; the order stays newest first.)
- [x] T463 (#15) Progress gets a "צומות קודמים" / "Past fasts" row that opens the existing `FastHistorySheet`
  (Progress → row = 2 taps); D-55/D-57 rules unchanged.
- [x] T464 🧪 (#9) Named portions keep qty/unit: `unit` may hold a named-portion name from the linked food's
  `servingsJson` — a documentation fix to backup-format.md (no field/type/formatVersion change); the UI falls back
  to "serving" (grams kept) only when there is no `libraryFoodId` or the name left its portions. Test round-trips
  qty + unit + grams through save → edit sheet → backup JSON → restore → re-log, plus a renamed-portion case.
- [x] T465 (#16) Distribution: README's main link = the `downloads` branch with version/date, no README link resolves
  to 1.1.0.8 (`grep -c 1.1.0.8 README.md` == 0); upload retried only on 5xx/timeout (on 415 straight to
  `downloads`); `downloads` is never force-pushed; documented in `ops/local-release.md` + `kalil-release` skill.
- [x] T466 Housekeeping: stale Java/Gradle processes stopped before the final gate; CHANGELOG, README status,
  `ops/build-log.md`; version 1.4.1; beta APK (`app.kalil.beta`, fixed key, versionCode base·1000+n, run ≥ 105);
  merge; publish via `downloads`.
  — 2026-11-11: daemons stopped before the gate; 1.4.1 beta APK built (1.4.1-beta.105, versionCode 10401105, smoke
  OK, holds `assets/kalil-instructions.txt`); merge + `downloads` publish done in the release step (owner/architect),
  not in this build session (review-3 R3-09).
- [x] T467 Final gate: kalil-qa seven shapes (F29 + touched screens), one fresh-context review after the last fix
  round, a ponytail-style simplification pass, full gate fresh (`--rerun-tasks`).
  — 2026-11-11: fresh-context review #2 (`docs/reviews/2026-11-11_1.4.1-review-2.md`, V2-01…06) and review #3
  (`docs/reviews/2026-11-11_1.4.1-review-3.md`, R3-01…09) both fixed regression-first; ponytail-style pass from
  review #3: P-01 (one `copyAndOpen` branch) and P-02 (`LocalCopyAndOpenClaude` is `(Context) -> Unit`) applied,
  P-03 declined — the 3 s focus timeout stays because review #2 asked for it and ON_STOP alone doesn't cover a Snap
  that never gets focus while Kalil stays in front (conservative). F29 covered (0 missing); full gate fresh green.
  Ticked after review #3 was recorded.
