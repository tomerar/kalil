# State-machine review — 2026-11-09

Read-only review of `origin/builder` at 0eec28a (v1.3.0 docs). No code was changed.
Three independent reviewers: food & UI flows (SM-F), time-driven behaviour (SM-T),
data safety & sync (SM-D). Paths are relative to `android/app/src/main/kotlin/app/kalil/`
(`core/` = `android/core/src/main/kotlin/app/kalil/core/`).

Severity: **S1** data loss / crash / never reminded · **S2** wrong, duplicate or stuck state
the owner sees · **S3** latent / maintainability. "Suspected" = timing or platform behaviour
not reproduced; everything else was verified in code.

Totals: 55 findings — **4 S1, 26 S2, 25 S3**. No crash found.

## 1. Implicit state machines found

| Area | Machine | Where | States (short) |
|---|---|---|---|
| Food | Food entry | data/entity/FoodEntities.kt, data/repo/FoodRepository.kt | aiStatus {NONE, PENDING, PROPOSED, CONFIRMED, FAILED} × deletedAt × offSchedule |
| Food | Undo bus | food/UndoEvents.kt | idle → replayed → shown → undone / expired |
| Food | Claude import | claude/ClaudeMeals.kt, ui/claudemeal/* | inbox; review loading→problem/proposed→saving→done; banner; imported/dismissed fingerprints |
| Food | Manual / Review / Barcode forms | ui/add/* | new/editing × conflict × saving × done |
| UI | Day switcher | ui/today/TodayViewModel.kt | relative dayOffset 0..7 |
| UI | Onboarding | ui/KalilApp.kt, SetupViewModel | WELCOME→FOLDER→PROFILE→DAY→REMINDERS→PHOTO→Today; onboardingDone; coachMark |
| UI | Celebrations | celebrate/Celebrations.kt | celebrated keys; playing |
| Time | Habit reminder (per type) | notify/ReminderScheduler.kt, ReminderLog | Off · Armed · Armed(snooze) · Fired · Missed |
| Time | Fast log | habits/HabitsRepository.kt | none · ACTIVE(planned/early) · BROKEN_EARLY · COMPLETED |
| Time | Fasting phase + ongoing notification | core/habits/Fasting.kt, FastingOngoing.kt | Off/Eating/Fasting/Open/KitchenClosed × manual |
| Time | Fasting / movement alarms | habits/FastingAlarms.kt, movement/MovementAlarms.kt | per-kind armed or not; "Later" only as alarms |
| Time | Claude delivery | notify/ClaudeNotifier.kt, core/messages/MessageDeliveryPolicy.kt | NEW→NOTIFIED→READ/ACCEPTED/DISMISSED/EXPIRED; held by quiet hours / hourly cap |
| Time | Workers | WeeklyTarget, WeeklySummary, DailyChecks | "ran this week" flag, weekly counters |
| Both | Life mode | lifemode/LifeModeRepository.kt | Normal · open · planned end · expired (on read) |
| Data | Folder file set | backup/FolderBackupWriter.kt | latest · latest+tmp · tmp only · daily×14 · previous-* · photos |
| Data | Backup status | BackupService, SettingsStore | folder {none, not adopted, adopted} × {ok, FOLDER_UNAVAILABLE, NEWER_FORMAT, VERIFY_FAILED, INTEGRITY_PAUSED} |
| Data | Restore | RestoreViewModel, RestoreService | Choose→Scanning→Found/NotFound/NewerFormat/Failed→Restoring→exit |
| Data | Sync permission / cursor | SyncService, SyncAdoption | {repo, token, adopted} × push cursors × syncError |
| Data | Secrets | di/SecretsModule.kt, SecretStore | absent · decryptable · present-but-undecryptable |

## 2. Findings

### S1 — data loss (all in backup/sync)

| ID | Scenario | Evidence | Fix |
|---|---|---|---|
| SM-D-01 | Reinstall → Auto Backup restores `adopted_folder_uri` with an older DB → owner re-picks the same folder → old DB overwrites newer `kalil-latest.json` and today's daily file. (Same-URI-after-reinstall is suspected; rest verified.) | SettingsStore.kt:359; res/xml/data_extraction_rules.xml; BackupService.kt:92-95; BackupFolderScreen `onFolderPicked` | Keep adoptedFolder, push cursors, lastBackupCounts in `noBackupFilesDir` (like SyncAdoption). Refuse to overwrite a folder file whose `exportedAt` is newer than this install's last successful backup. |
| SM-D-02 | Alpha and beta share one folder → fixed file names → each overwrites the other every ≤15 min; a restore can pick alpha test data. Also an older app silently drops newer fields (same formatVersion) and overwrites. | FolderBackupWriter.kt:30,110-115; BackupSerializer.kt:142,305; backup-format.md:66 | Check appId/deviceId of the existing file before writing (or per-app file names); refuse to overwrite a file written by a newer schema. |
| SM-D-03 | Photo copy rename fails silently → backup reported OK → photos past the keep limit are deleted from the phone. | FolderBackupWriter.kt:49; BackupService.kt:119,126-129 | `check(rename)`; delete a local photo only if `photos/…` exists in the folder. |
| SM-D-04 | GitHub `snapshot/latest.json` pushed at most daily → GitHub restore loses up to 24 h → then pushes older day files over fresher ones. | DataRepoExporter.kt:175,200; GitHubRestore.kt:59-61 | Push the snapshot with every push that has changes; after any restore reset the push cursors (see D-07). |

### S2 — wrong, duplicate or stuck state

| ID | Scenario | Evidence | Fix |
|---|---|---|---|
| SM-F-01 | `onboardingDone` set at PROFILE; app swiped away → next start skips DAY/REMINDERS/PHOTO, coach marks never shown. | SetupViewModel.kt:329; MainActivity.kt:124-132 | One persisted `OnboardingStep`; "done" only in `enterMain`; route to the saved step. |
| SM-F-02 | Setup `_done` never consumed → Back from DAY bounces forward; can't fix profile. | SetupViewModel.kt:111,330; SetupScreen.kt:64-71 | `consumeDone()` (as DaySetup does) or a one-shot Channel. |
| SM-F-03 | Viewing a past full day plays "ring closed" and burns today's celebration. | TodayScreen.kt ~132; Celebrations.kt:37-38 | Celebrate only when the selected day is today. |
| SM-F-04 | Life mode chosen while a past day is shown → planned end computed from the past day → expires at once. | TodayScreen.kt ~144; LifeModeSheet `choose`; LifeModeRepository.kt:49-82 | Compute planned end in the repository from `clock.today()`. |
| SM-F-05 | Double tap on Save/Log → two entries; only the last gets Undo. | ManualEntryViewModel.kt:158-168; AddFoodViewModel.kt:72-75; UndoEvents.kt:28 | `saving` guard + entry id created once and kept in SavedStateHandle (idempotent upsert). |
| SM-F-06 | Undo of a log only soft-deletes: fast stays BROKEN_EARLY, Claude fingerprint stays (re-import says "already added"), library counts stay; Undo after Review Confirm deletes the proposal. | FoodRepository.kt:131; TodayViewModel.kt:192-198; ClaudeMealViewModel.kt:185-187; ReviewProposalViewModel.kt:149 | Each UndoEvent carries its inverse; `FoodRepository.undoLog()` reverses all in one transaction. |
| SM-F-07 | Clipboard banner keeps offering a meal already imported via Share/Paste; after Import→Back it never returns. | ClaudeClipboard.kt:74-75,84-89,99 | Derive the offer from the clip fingerprint minus imported/dismissed on every focus. |
| SM-F-08 | (Suspected) Share from Claude opens a second Kalil instance; the hidden one consumes the shared Undo/check-in event. | AndroidManifest.xml:48-61; MainActivity.kt:57-59; UndoEvents.kt:37 | `launchMode="singleTask"`; collect UI events only while RESUMED. |
| SM-F-09 | (Suspected) Claude Confirm = log → learn → fingerprint → emit, cancellable and not atomic → Back/process death leaves meal saved without fingerprint → logged twice. Same in Review/Barcode. | ClaudeMealViewModel.kt:167-189; ReviewProposalViewModel.kt:143-150; BarcodeViewModel.kt:131-133 | One NonCancellable Room transaction; store the fingerprint on the food_entry row (unique). Also fixes SM-D-12. |
| SM-F-10 | Process death loses form state: Manual slot / favourite; Claude review edits (items, slot, hidden fat) after a trip to the Claude app. | ManualEntryViewModel.kt:154-156; ClaudeMealViewModel.kt:96,151-165 | Save the whole form in SavedStateHandle. |
| SM-F-11 | "Keep mine" on a meal deleted meanwhile re-logs it today, now, without Undo. | ManualEntryViewModel.kt:209-214 | Restore the tombstone with the draft and its original logicalDay. |
| SM-T-01 | (Suspected race) Two concurrent `syncFastLog` (boot, refresh alarm waking the process) insert two ACTIVE fasts → inflated stats, End needs two taps. | HabitsRepository.kt:124-158,267-272; KalilApplication.kt:79-83 | Mutex + `withTransaction`; invariant "≤1 ACTIVE". |
| SM-T-02 | Meal inside the fast breaks it; Undo/delete of that meal leaves it BROKEN_EARLY forever. | FoodRepository.kt:131,197-208; HabitsRepository.kt:136-143 | Transition "breaking food removed → reopen fast" in :core. |
| SM-T-03 | "Later" near quiet hours → moves to 07:00 next day → nags about yesterday's dinner/water. | core/reminders/ReminderRules.kt:68-73; ReminderScheduler.kt:125-147 | Store the snooze's logical day; drop it when that day ends. |
| SM-T-04 | One id per reminder type + `setOnlyAlertOnce` → next reminder silently replaces the previous one; same for Claude bundles. | ReminderScheduler.kt:212-214,400; ClaudeNotifier.kt:162,206,316-317 | OnlyAlertOnce only for in-place updates; per-slot meal ids; unique bundle ids. |
| SM-T-05 | DST fall-back: `quietEnd` = 06:00 still inside quiet hours → wake-up loop until 07:00; spring-forward releases at 08:00. | MessageDeliveryPolicy.kt:147-153; ClaudeNotifier.kt:237-256 | `toLocalDate().atTime(..).atZone(zone)` + test. (Thailand has no DST; Israel does.) |
| SM-T-06 | Weekly-target notification ignores quiet hours and life mode (can ring at night; shows kcal in Sick/Break). | WeeklyTargetWorker.kt:44-46,59-75 | Shared NotificationGate. |
| SM-T-07 | (Suspected) `rescheduleAll` arms "strictly after now" → a due-but-undelivered alarm (Doze/OEM delay) is overwritten and lost. | ReminderScheduler.kt:89-114; ReminderRules.kt:54-57; FastingAlarms.kt:61-67; MovementAlarms.kt:84,246-255 | Catch-up: if scheduled ≤ now and never fired, fire now, then re-arm. |
| SM-T-08 | (Suspected) Fast start = `now − fastedMin` in wall minutes → after DST/time-zone change it's off by an hour → an ended fast comes back. | HabitsRepository.kt:133-144 | Window instants via ZonedDateTime in :core. |
| SM-T-09 | Early "Start fast" + meal in the eating window → that night's planned fast never created. **Intent needs owner confirmation.** | HabitsRepository.kt:136-143,267-272; FastControls.kt:196 | Separate states for early fast and planned fast. |
| SM-D-05 | Push records `remote_exists`, the same run's pull clears it → Restore/Replace choice disappears, phone never pushes. | SyncService.kt:88; SyncWorker.kt:50; SettingsStore.kt:230-233 | Show the choice from `!isAdopted(repo)`; pull never clears `remote_exists`. |
| SM-D-06 | After reinstall repo name returns but token doesn't → sync silently NotConfigured; undecryptable token shows as "set". | SyncService.kt:74-82; RestoreService.kt:110; SecretStore.kt:34,47-54 | `token_missing` state; `observeIsSet` = `get() != null`. |
| SM-D-07 | "Use this phone's data" / Replace restore keeps push cursors → GitHub keeps deleted meals → Claude proposals hit ENTRY_GONE. | SyncService.kt:118-120; DataRepoExporter.kt:310-326; BackupSerializer.kt:168 | Clear LAST_PUSH and LAST_SNAPSHOT_PUSH after adopt-replace and every restore. |
| SM-D-08 | Restore doesn't reset lastBackupCounts → smaller Replace → INTEGRITY_PAUSED, worker retries forever. | RestoreService.kt:87-116; BackupService.kt:83; BackupWorker.kt:23 | `setLastBackupCounts(liveCounts())` after restore; don't retry INTEGRITY_PAUSED/NEWER_FORMAT. |
| SM-D-09 | (Suspected) Restore takes no backup/sync lock; push reads tables outside one transaction → mixed export. | RestoreService.kt:87; BackupService.kt:51; SyncService.kt:72; DataRepoExporter.kt:165-202 | One shared `DataMutex`; export inside `withTransaction`. |
| SM-D-10 | After GitHub restore, Today asks for the token just typed. | RestoreService.kt:110; GitHubRestore.kt:60-62; TodayViewModel.kt:302 | Set keysPrompt only if the token is missing. |

### S3 — latent / maintainability

| ID | Summary | Fix |
|---|---|---|
| SM-F-12 | Day switcher is relative → shown past day shifts at rollover; reset only while Today is composed. | Absolute `selectedDay: LocalDate?`, reset from app lifecycle. |
| SM-F-13 | `offSchedule` not recomputed on slot edit; check-in for an undone entry; one check-in slot overwritten. | Recompute in `saveIfUnchanged`; re-check `deletedAt`. |
| SM-F-14 | Review Confirm stuck in `saving` if entry gone; no version check. | `saveIfUnchanged`, reset `saving`. |
| SM-F-15 | ≤1.2 backup restored after the startup sweep leaves PENDING entries in WAITING. | AiStatus transitions in :core; run sweep after restore. |
| SM-F-16 | Library `markUsed` lost update; `learn()` duplicate rows; `logAmount` ignores `deletedAt`. | One DAO transaction; atomic `useCount + 1`. |
| SM-F-17 | Gemini/photo leftovers (comments, `geminiModel`/`aiEnabled` in backup). | Delete comments; mark the two backup fields deprecated in the contract. |
| SM-F-18 | `coachNext` read-then-write loses a step; same milestone can play twice. | Increment inside one `dataStore.edit`; Mutex. |
| SM-F-19 | (Suspected) `observeDay` combines two flows → momentary 0-kcal entry, ring jumps. | One `@Transaction @Relation` query. |
| SM-T-10 | Movement "Later" and craving timer not re-armed after reboot. | Persist snoozes; re-arm in shared scheduler. |
| SM-T-11 | Claude alarm ignores TIME_SET/TZ change and quiet-hours edits. | One shared re-arm trigger. |
| SM-T-12 | Reliability counters reset when alert was held; no Sunday run = never reset; phone off overnight = "missed". | Reset after posting; rolling 7-day window. |
| SM-T-13 | "Window closes soon" fires after early Start fast; ongoing notification wakes every 15 min (~64/fast). | Gate on manual state; refresh only at phase edges, chronometer counts. |
| SM-T-14 | Widgets show yesterday after 04:00 rollover until 30-min update. | Update widgets at day start and window edges. |
| SM-T-15 | Meal reminder minute not wrapped at midnight → that night's reminder skipped. | `floorMod`. |
| SM-T-16 | API 31-32 exact-alarm revocation not handled (owner's phone unaffected). | Permission-changed receiver + re-arm. |
| SM-T-17 | (Suspected) Claude posts before saving NOTIFIED → duplicate; weekly summary saves before posting → lost notice. | Save first; `noticePostedAt`. |
| SM-D-11 | Restore = DB transaction + ~6 separate settings writes; death in between → onboarding repeats, repo not adopted. | `restore_pending` record; idempotent resume. |
| SM-D-12 | Fingerprint remembered after the meal in a separate write; survives "start fresh". | Fingerprint on the food_entry row (with SM-F-09). |
| SM-D-13 | Notifier writes outcome then overwrites from stale rows; restore/importer write without the lock. | Single-column `UPDATE`s or re-read inside the lock. |
| SM-D-14 | Death between "delete latest" and "rename tmp" → next run overwrites the only good copy; kalil-previous-* never pruned. | On start, if latest missing and tmp valid → rename first; prune previous-*. |
| SM-D-15 | (Suspected) "Already scheduled?" checks only the first work entry → extra backups/commits. | `any { ENQUEUED \|\| BLOCKED }`. |
| SM-D-16 | Non-adopted phone still runs pull steps that delete GitHub outbox folders; fresh install re-imports 14 days as NEW. | Skip writing pull steps unless adopted. |
| SM-D-17 | (Suspected) Push cursor and merge use wall clock → clock jump hides edits. | Local change counter / dirty flag. |
| SM-D-18 | Crash reports written without tmp→rename; `crash/` in Auto Backup. | Exclude from Auto Backup; tmp→rename. |
| SM-D-19 | No EDITED message state; STALE proposals open forever; notifier assumes no hard deletes. | Sealed `MessageLifecycle` in :core; close STALE after N h; missing row = gone. |

### Confirmed correct
- Claude proposals are applied at most once (re-check inside `food.transaction` under a lock).
- Backup snapshot is transactional; Room 1→2 is CREATE-only, no destructive fallback.
- GitHub commits are atomic (no force).
- PendingIntents are immutable (RemoteInput one is explicit-component mutable).
- Reminder time-zone/DST math is correct; life modes gate reminders at fire time.
- No notification-id collisions among fixed ids.

## 3. Recommended fixes (best practice, simplest first)

The common root cause: state is spread over several flags/rows/prefs and changed by
several writers without one lock or one transaction. The fix pattern is the same
everywhere — **one explicit sealed state type in `:core` (pure, test-first), one writer
(Mutex + Room transaction), idempotent operations, and every trigger calling the same
"recompute from saved state" function.**

| # | Fix | Closes | Size |
|---|---|---|---|
| R1 | **Backup guardrails:** keep adoption/cursors/counts out of Auto Backup; never overwrite a newer or other-app folder file; delete local photos only after confirming the copy; reset cursors and counts after every restore; snapshot with every push. | D-01…D-04, D-07, D-08, D-14 | M |
| R2 | **One DataMutex** for backup, restore and push; export inside `withTransaction`; `restore_pending` resume. | D-09, D-11, D-13 | S |
| R3 | **Sync state as a sealed type** (NotConfigured, TokenMissing, NeedsChoice, Adopted); pull never hides NeedsChoice; skip writing pull steps unless adopted. | D-05, D-06, D-10, D-16 | S |
| R4 | **Idempotent, atomic logging:** entry id once in SavedStateHandle, `saving` guard, log+learn+fingerprint in one NonCancellable transaction, fingerprint on the row, whole form in SavedStateHandle. | F-05, F-09, F-10, D-12, F-16 | M |
| R5 | **Undo = inverse operation** (`undoLog()` reverses entry, fast, fingerprint, library, confirm); singleTask; collect UI events only while RESUMED. | F-06, F-08, F-11, T-02 | M |
| R6 | **Persisted OnboardingStep**, `done` only on leaving PHOTO, one-shot events. | F-01, F-02 | S |
| R7 | **Absolute selected day**; celebrations, life mode and "now" actions always use today. | F-03, F-04, F-12 | S |
| R8 | **Fast log state machine in :core:** sealed FastLogState, Mutex + transaction, "≤1 ACTIVE", instants not wall minutes, food-removed transition. | T-01, T-02, T-08, T-09, T-13 | M |
| R9 | **AlarmCoordinator + NotificationGate:** one idempotent re-arm for all channels with catch-up and persisted snoozes; one gate (quiet hours + life mode) for every poster; fixed `quietEnd`; alerting semantics (per-slot ids, OnlyAlertOnce only for updates). | T-03…T-07, T-10…T-12, T-15 | L |
| R10 | **Fake-clock test suite:** DST both ways, TZ jump mid-fast, reboot with two syncs, snooze across midnight/quiet hours, Doze delay, Undo of a fast-breaking meal, reinstall + same folder, alpha+beta same folder. | regression guard for all | M |

Remaining S3s (F-13…F-15, F-17…F-19, T-14, T-16, T-17, D-15, D-17…D-19) can ride along
with the area they touch.

## 4. Owner decisions (2026-11-09)

- Fix **all 55** findings in v1.4.0 → `specs/004-logging-power/tasks.md` Phase 20.5 (D-54).
- SM-T-09 → D-55: early fast and planned fast are separate; the planned night fast still starts on time.

## 5. Coverage (finding → task)

| Task | Findings |
|---|---|
| T430 | T-01, T-02, T-08, T-09 (`:core` FastLogState) |
| T431 | T-03, T-05, T-06, T-12, T-15 (`:core` NotificationGate, snooze, wrap) |
| T432 | D-05, D-06, D-19, F-15, F-01 (`:core` sealed states) |
| T433 | D-01, D-02 |
| T434 | D-03, D-14 |
| T435 | D-09, D-11, D-13 |
| T436 | D-04, D-07, D-08, D-10, F-15 |
| T437 | D-05, D-06, D-15, D-16, D-17 |
| T438 | D-18, D-19, T-17 |
| T439 | F-05, F-09, F-10, F-16, D-12 |
| T440 | F-06, F-08, F-11, T-02 |
| T441 | F-13, F-14, F-19 |
| T442 | F-07, F-17 |
| T443 | F-01, F-02, F-18 |
| T444 | F-03, F-04, F-12 |
| T445 | T-01, T-08, T-09, T-13 |
| T446 | T-07, T-10, T-11, T-16 |
| T447 | T-03, T-04, T-05, T-06, T-12, T-14, T-15 |
| T448 | F28 robustness suite (all areas) |
| T449 | Coverage gate: builder appends the test name per finding here; fresh re-review → 0 S1/S2 |
