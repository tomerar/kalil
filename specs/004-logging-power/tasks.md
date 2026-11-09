# Tasks: Logging like the best apps (004) → v1.4.0 (one release, owner 2026-11-09)

**Input**: [spec.md](./spec.md), [research.md](./research.md), [gaps.md](./gaps.md).
**Precondition**: 003 Phase 20 released (v1.3.0). Spec approved 2026-11-09. Internal ✅ checkpoints at T449, T409 and T417; EGM drift-report again before T419 (no release); one release at T419.
**Order**: Phase 20.4 (v1.3 leftovers + EGM drift/Goldfish checks) → Phase 20.5 (stability, D-54) — Phases 21–22 build on its primitives (one writer per state,
inverse Undo, AlarmCoordinator, NotificationGate). T410 (migration 2 → 3 (G5, D-58)) runs right after T452, so the EGM checks can still add columns.
**Amendments (binding)**: [docs/reviews/004-goldfish-2026-11-09.md](../../docs/reviews/004-goldfish-2026-11-09.md) G1–G30
(EGM Goldfish review, D-56…D-59) override this file, spec.md and gaps.md where they differ — incl. task splits,
new tasks T410b and T447b, and the execution order in G30.
**Method**: kalil-task (🧪 = test first in `:core`), kalil-screen, kalil-migration, kalil-qa (seven shapes,
real touches, per-keystroke typing, Hebrew, tap budgets), kalil-checkpoint, kalil-release (local release
while Actions is unavailable, `ops/local-release.md`). IDs in brackets = gaps.md.

## Phase 20.4 — v1.3 leftovers + EGM checks (owner 2026-11-09: "everything left from 1.3, nothing missed")

EGM = Elephant-Goldfish Model (google/elephant-goldfish-model, Apache-2.0): drift-report (docs vs code) and
Goldfish review (fresh-context reviewers). Artifacts go to `docs/reviews/` (CLAUDE.md › EGM artifact directory).

- [ ] T450 EGM setup: `/plugin marketplace add google/elephant-goldfish-model` + `/plugin install egm@egm` (new
  session after install). If plugins can't be installed in this environment: `git clone --depth 1` it to a temp
  folder outside the repo and follow its `skills/*/SKILL.md` by reading them (EGM's own Claude guide says to read
  and follow, not use the Skill tool); Goldfish reviewers = fresh subagents that first read `agents/<persona>.md`.
  Never commit EGM files into this repo.
- [ ] T451 EGM drift-report on 1.3.0 (`/egm:egm-drift-report`) over specs/001-mvp-core, 002-design-refresh,
  003-easy-mode, `contracts/`, `docs/design-system.md`, `skills/kalil-meal/SKILL.md` → `docs/reviews/<date>_DRIFT_REPORT.md`.
  Superseded items (D-52 Gemini/photo, Phase 19c) are drift only if a doc still claims them. Merge with the
  architect's drift reports in `docs/reviews/` if present (they win on conflict). Each S1/S2/S3 code drift becomes a
  line in T453; each doc drift is fixed in the doc.
- [ ] T452 EGM Goldfish review of this release's plan (`/egm:egm-review specs/004-logging-power/tasks.md`, preset
  `uninterrupted`, Goldfish context = spec.md, gaps.md, docs/reviews/state-machines-2026-11-09.md, contracts,
  docs/stack.md): resolve every BLOCKER/MAJOR by editing spec/tasks within the constitution and D-01…D-55; log each
  resolution in `ops/questions.md`. Architect Goldfish reports in `docs/reviews/` (if present) are applied first.
- [ ] T453 Fix all 1.3 leftovers: every code drift from T451 and from the architect's `docs/reviews/2026-11-09_DRIFT_REPORT.md` (DR-01…, DD-01…); kept items C-10 (send an old ≤1.2 photo to Claude),
  C-11 (old review flashes "waiting"), C-15 (Settings wording), L13 ("yesterday" time uses the zone's offset at that
  instant, not today's); C-13 (Claude badge) and L11 are closed by T420 (FoodSource.CLAUDE) and T436 (sweep after
  restore); **every item marked Kept / Left / "next round" in `ops/questions.md`** from the 003 re-audits
  (Phase 17–20: R-17, R-20, L2, L4, L6, E-07, A-03…A-09 of rounds 3–4, N-01…N-08, C-10…C-15, L11, L13 and the
  S4s) — fix each, or, if D-52 made it obsolete (photo/Gemini items), mark it obsolete with the reason;
  the flaky Settings language-switch test — find the root cause (no retry annotations); mark 003 Phase 19c
  (T343–T347) superseded by D-52 in its tasks.md.
- [ ] T454 Distribution: publish each local beta as the GitHub **Latest** release through the REST API (create
  release, upload `kalil-beta.apk` to uploads.github.com) so the README link always gives the newest version; if the
  proxy blocks uploads, say so in `ops/local-release.md`, keep the chat-file fallback, and make the README state the
  current beta version and date (never silently point to an old one).
- [ ] T455 T357 follow-up: the owner's 3 real meals (via the skill) and anything unclear he reports in
  `ops/feedback.md` become fixes in this release (no waiting — fold them in when they arrive).

## Phase 20.5 — Stability foundation (state machines, D-54)

Source: [docs/reviews/state-machines-2026-11-09.md](../../docs/reviews/state-machines-2026-11-09.md) — 55 findings
(SM-D data, SM-F food/UI, SM-T time). **Every finding is fixed in v1.4.0** (owner 2026-11-09). Pattern for all:
one explicit sealed state in `:core` (test-first) · one writer (Mutex + Room transaction) · idempotent
operations · every trigger calls the same "recompute from saved state". Each fix gets a regression test that
fails before the fix. IDs in brackets = review findings.

**Run T410 (below, Phase 22) right after T452**, extended with the columns these fixes need (e.g. a non-unique indexed
`food_entry.claudeFingerprint`, fast-log kind PLANNED/EARLY, `noticePostedAt` where a notice is posted) — full v3 column list in G5; schema frozen once a build leaves the branch (D-58).

### :core first (🧪 test-first, pure Kotlin)
- [ ] T430 🧪 `FastLogState` + fast windows as instants (ZonedDateTime, never "now − minutes"): transitions
  plan start, manual early start, manual end, breaking food logged, **breaking food removed → reopen**,
  plan change; invariant ≤ 1 ACTIVE; D-55 (early fast and planned fast are separate) [SM-T-01, T-02, T-08, T-09]
- [ ] T431 🧪 `NotificationGate(kind, now, quietHours, lifeMode)` for every poster; `quietEnd` via
  `toLocalDate().atTime(..).atZone(zone)`; `Snooze(logicalDay)` expires when its day ends; meal-reminder
  minute `floorMod 1440`; reliability = rolling 7-day window [SM-T-03, T-05, T-06, T-12, T-15]
- [ ] T432 🧪 Sealed `SyncState` (NotConfigured, TokenMissing, NeedsChoice, Adopted), `MessageLifecycle`
  (incl. AcceptedEdited, STALE closes after N h, missing row = gone), `AiStatus` transitions, `OnboardingStep`
  [SM-D-05, D-06, D-19, F-15, F-01]

### Data safety (S1 first)
- [ ] T433 Backup identity guardrails: adoptedFolder, push cursors and lastBackupCounts move to a store that is
  never auto-backed-up (`noBackupFilesDir`, one-time copy on upgrade + test); before writing, refuse to overwrite a
  folder file that is newer than this install's last good backup, from another app id/device, or from a newer
  schema (preserve it as kalil-previous-* and show a clear banner) (skill kalil-migration) [SM-D-01, D-02]
- [ ] T434 Folder file set: `check(rename)` for photos; delete a local photo only after the folder copy exists;
  at write start, if latest is missing and tmp is valid → rename tmp first; prune kalil-previous-* [SM-D-03, D-14]
- [ ] T435 One `DataMutex` for backup, restore, push and message writes; export built inside `withTransaction`;
  restore writes a `restore_pending` record and resumes idempotently on next start; notifier uses single-column
  UPDATEs under the lock [SM-D-09, D-11, D-13]
- [ ] T436 After every restore / "use this phone's data": clear LAST_PUSH + LAST_SNAPSHOT_PUSH, set
  lastBackupCounts = live counts, run the AiStatus sweep, keys prompt only for keys really missing; snapshot is
  pushed with every push that has changes; BackupWorker doesn't retry INTEGRITY_PAUSED / NEWER_FORMAT
  [SM-D-04, D-07, D-08, D-10, F-15]
- [ ] T437 Sync wiring from `SyncState`: Restore/Replace choice from `!isAdopted(repo)`; pull never clears
  remote_exists; token_missing shown with a fix button; `observeIsSet` = decryptable; pull steps that write to
  GitHub skipped unless adopted; "already scheduled?" = any ENQUEUED/BLOCKED; push cursor and merge use a local
  change counter, not wall clock [SM-D-05, D-06, D-15, D-16, D-17]
- [ ] T438 Messages & crash files: `MessageLifecycle` wired (edited accept, STALE close, hard-deleted row);
  save NOTIFIED before posting, weekly summary `noticePostedAt` (post-then-mark, idempotent); crash reports
  tmp→rename and `crash/` excluded from Auto Backup [SM-D-18, D-19, T-17]

### Logging & Undo
- [ ] T439 Idempotent, atomic logging (Manual, AddFood, Library, Barcode, Review, Claude): entry id created
  once and kept in SavedStateHandle (upsert), `saving` guard on every save/log button, log + learn + fingerprint
  in one NonCancellable Room transaction, fingerprint stored on the entry row, whole form state in
  SavedStateHandle; library `useCount = useCount + 1` and find-or-create in one DAO transaction, `logAmount`
  respects deletedAt [SM-F-05, F-09, F-10, F-16, D-12]
- [ ] T440 Undo = inverse operation: every UndoEvent carries its inverse; `FoodRepository.undoLog()` reverses
  entry, broken fast (reopen), fingerprint, library counts, Review confirm (back to PROPOSED) in one transaction;
  "Keep mine" on a deleted meal restores its tombstone with the original day; `launchMode="singleTask"`; UI events
  collected only while RESUMED (T402 batch Undo builds on this) [SM-F-06, F-08, F-11, T-02]
- [ ] T441 Form correctness: Review Confirm uses `saveIfUnchanged` and always resets `saving`; offSchedule
  recomputed when slot/time changes; check-in re-checks deletedAt and queues more than one; `observeDay` = one
  `@Transaction @Relation` query [SM-F-13, F-14, F-19]
- [ ] T442 Claude clipboard banner: offer = clip fingerprint − imported − dismissed, re-checked on every focus
  (disappears after any import path, returns after Import → Back); delete Gemini leftovers; mark
  `geminiModel`/`aiEnabled` deprecated in `contracts/backup-format.md` (still read) [SM-F-07, F-17]

### Flows & day
- [ ] T443 Onboarding: persisted `OnboardingStep`, "done" only when leaving the last step, start routes to the
  saved step; one-shot events (`consumeDone`) so Back works; `coachNext` increment inside one `dataStore.edit`;
  celebrations guarded by a Mutex [SM-F-01, F-02, F-18]
- [ ] T444 Absolute selected day: `selectedDay: LocalDate?` (null = today), reset from the app lifecycle
  (ProcessLifecycleOwner), stable across the 04:00 rollover; celebrations only for today; life-mode planned end
  computed in the repository from `clock.today()` [SM-F-03, F-04, F-12]

### Time
- [ ] T445 Fast log wiring: `syncFastLog` under a Mutex + `withTransaction` using T430; early vs planned per
  D-55; "window closes soon" heads-up skipped when a manual fast is active; ongoing notification refreshes only
  at phase edges (Chronometer counts) [SM-T-01, T-08, T-09, T-13]
- [ ] T446 `AlarmCoordinator` — single source of truth for reminders, fasting, movement, craving and Claude
  wake-ups: one Mutex, recompute next alarm from saved state, idempotent, catch-up for due-but-never-fired
  alarms; snoozes (movement, craving) persisted and re-armed; every trigger calls it: boot, update, TIME_SET,
  TIMEZONE_CHANGED, settings, quiet-hours edit, restore, exact-alarm permission change (API 31-32 receiver)
  (T418 smart reminders plug into it) [SM-T-07, T-10, T-11, T-16]
- [ ] T447 Notification semantics: every poster (reminders, WeeklyTarget, DailyChecks, weekly summary, Claude,
  fasting) goes through `NotificationGate`; new firings alert (OnlyAlertOnce only for in-place updates);
  per-slot meal ids; unique Claude bundle ids; snooze dropped when its logical day ends; reliability counters
  reset only after posting; widgets also update at day start and meal-window edges [SM-T-03, T-04, T-05, T-06,
  T-12, T-14, T-15]

### QA & gate
- [ ] T448 **F28 State & time robustness** (seven shapes; fake clock, Robolectric + device where marked): reinstall
  → same folder (old DB must not overwrite) [D]; alpha + beta in one folder [D]; photo rename failure; GitHub
  restore from an older snapshot; remote_exists + pull in one run; reinstall without token; Replace restore then
  push; restore during backup/push; double-tap Save; process death mid-confirm (Claude/Review/Barcode/Manual);
  Share from Claude while Kalil is open [D]; Undo of a fast-breaking meal; onboarding killed at every step [D];
  04:00 rollover while a past day is shown; life mode chosen on a past day; DST fall-back and spring-forward
  (Asia/Jerusalem) and a time-zone jump mid-fast (Asia/Bangkok ↔ Asia/Jerusalem); reboot at window close with two
  concurrent syncs; Doze-delayed alarm (catch-up); "Later" across quiet hours and midnight; two reminders while
  the first is still in the shade (must alert); weekly target at night / in Sick mode
- [ ] T449 Coverage gate: append a finding → task → test table to the review doc; every SM-* ID has a regression
  test (findings already fixed in ca132a7 get a guard test); a fresh subagent re-reviews the state machines on the result → 0 S1/S2;
  ✅ internal checkpoint (no release)

## Phase 21 — Edit, delete, repeat

- [ ] T401 🧪 `:core` PortionMath.scale (grams/portion/multiplier), LogicalDay re-stamp on time/day change, CopyPlan rules [L2, L3, L4]
- [ ] T402 🧪 FoodRepository: update, move, copy (new ids, re-stamped), duplicate, softDeleteMany/restoreMany; batch Undo events [L4, L10, L12]
- [ ] T403 Edit sheet (US-L1): amount keypad pre-selected + ×½/×2, unit, meal (incl. "אחר"), time & day, note, Duplicate, Delete; live rescale; Undo for the edit [L2, L3, L12, L14]
- [ ] T404 Delete any way (US-L2): keep full swipe (verify RTL physically), Delete in sheet, long-press menu; one-time hint [P8, FR-L05, FR-L11]
- [ ] T405 Selection mode (FR-L04): long-press, contextual top bar, meal-header select, Select all, bottom bar Move/Copy/Delete/Save as meal, Back exits, TalkBack actions [L10]
- [ ] T406 Move/Copy targets: meal, Today, Tomorrow, multi-date picker; "כמו אתמול" chip and "+" on every meal card [L4, L5]
- [ ] T407 Re-log amount step + "+" quick-log (last amount per food) + quick calories in the add sheet; barcode slot picker [L1, L5]
- [ ] T408 Past days: barcode and Claude import target the selected day [L9 part]
- [ ] T409 QA F23 + F24 in seven shapes with tap budgets; ✅ internal checkpoint (no release)

## Phase 22 — My foods, drinks, smart reminders

- [ ] T410 **(runs right after T452, before T453/T430)** Migration 2 → 3 (additive), exact columns in G5 (D-58), incl. the Phase 20.5 columns: food_item.qty/unit, library_food.basis/servingsJson/archivedAt/totalGrams, water_entry.drink/foodEntryId, food_entry.claudeRef; MigrationTest; backup optional fields + fixtures; exporter (skill kalil-migration) [L8, L11]
- [ ] T411 🧪 `:core` FoodDefinition math: per 100 g ↔ per portion, named portions, recipe share by grams [L6, L13]
- [ ] T412 My foods screen (filters מועדפים/שלי/ארוחות/מתכונים) + create/edit form (label order, per 100 g default, portions), rename, favorite, Duplicate & edit, archive; manual items can be saved [L6]
- [ ] T413 Barcode miss → "צור מהתווית" pre-filled; Claude import keeps qty/unit [L6, L8]
- [ ] T414a 🧪 `:core` DrinkCatalog (types, 100 % toward goal, kcal/macros per 100 ml) + FluidPace + MealTimeLearner [US-L7, US-L9]
- [ ] T414 Drinks (US-L7): "שתייה" with editable cups, "+ אחרון", "אחר…", "−", drink types, caloric drinks auto-log linked food (edit/delete follow), timeline edit/swipe/undo, past days, goal in "היום שלי", notification + widget usual cups with "נשמר · בטל" [L7, L11]
- [ ] T418 Smart reminders (US-L9): pace-based drink reminders, meal-time learning with "להזיז?" suggestion, notification actions (usual cup, כמו אתמול, צלם ב-Claude, snooze, mute today)
- [ ] T420 🧪 Claude meals first-class (US-L10, FR-L13): parser accepts `ref`/`drink`/`ml`; FoodSource.CLAUDE; update-by-ref (default replace, one Undo) and duplicate detection; qty/unit saved and editable; drink items into the drinks diary; imported meals use the edit sheet, move/copy, delete, כמו אתמול, save as My food; fixtures = all examples in skills/kalil-meal/SKILL.md [L15]
- [ ] T415 Recipes: ingredients + total cooked weight, log by grams/share [L13]
- [ ] T416 History: calendar to any past day; Diary tab = day list [L9]
- [ ] T417 QA F25 + F26 + F27 + F05 (Claude import: correction re-share, duplicate, drink block) in seven shapes with tap budgets; migration + backup round trip on an old backup; ✅ internal checkpoint
- [ ] T419 Independent first-time re-audit of all logging, drinks and reminders + F28 re-run + EGM drift-report on 004 (0 S1/S2 drift) → 0 S1/S2; ✅ checkpoint + local release **v1.4.0** (APK to the owner); README "How to log" + What's new
