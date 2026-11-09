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

## 6. Regression tests per finding (T449)

Generated from the test sources (every test whose name starts with the finding ID). "guard" = already fixed before
Phase 20.5 (e.g. ca132a7) and kept from regressing.

| Finding | Sev | Tests |
|---|---|---|
| SM-D-01 | S1 | `BackupServiceTest › F28_B1 SM-D-01 reinstall with an older DB never overwrites a newer folder backup`<br>`DeviceLocalStoreTest › SM-D-01 Auto Backup keys on a fresh install are never trusted`<br>`FolderOverwriteTest › SM-D-01 reinstall or fresh install that finds data asks once and never writes` |
| SM-D-02 | S1 | `BackupServiceTest › F28_B2 SM-D-02 alpha and beta share one folder - each writes its own files, restore lists both`<br>`BackupServiceTest › SM-D-02 a newer schema is never overwritten, even with the same format` |
| SM-D-03 | S1 | `BackupServiceTest › F28_B3 SM-D-03 an unrenamable photo copy fails the backup and the photo stays on the phone`<br>`BackupServiceTest › F28_B3 SM-D-03 a phone photo is deleted only after its folder copy exists` |
| SM-D-04 | S1 | `SyncServiceTest › SM-D-04 the snapshot goes with every push that has changes` |
| SM-D-05 | S2 | `SyncServiceTest › F28_B5 SM-D-05 a pull never hides the Restore or Replace choice`<br>`SyncStateTest › SM-D-05 an unadopted phone with a working token always gets the Restore or Replace choice`<br>`SyncStateTest › SM-D-05 only an adopted phone may write pull steps or push` |
| SM-D-06 | S2 | `SecretStoreTest › F28_B6 SM-D-06 a key that can't be decrypted after a reinstall never shows as set`<br>`SyncServiceTest › F28_B6 SM-D-06 a repo without a usable key says token missing instead of silently doing nothing`<br>`SyncStateTest › SM-D-06 after a reinstall the repo name is back but the token is not - TokenMissing, not NotConfigured`<br>`SyncStateTest › SM-D-06 an undecryptable token is missing even on an adopted phone` |
| SM-D-07 | S2 | `RestoreServiceTest › F28_G1 SM-D-07 every restore clears the push cursors`<br>`SyncServiceTest › SM-D-07 Use this phone's data pushes everything again - nothing deleted stays on GitHub` |
| SM-D-08 | S2 | `RestoreServiceTest › SM-D-08 a smaller Replace restore is the new baseline - backups don't pause`<br>`F03BackupFlowTest › SM-D-08 a paused or newer-format backup is not retried forever - he acts first` |
| SM-D-09 | S2 | `RestoreServiceTest › F28_M1 SM-D-09 restore takes the data lock - it never runs while a backup or push reads` |
| SM-D-10 | S2 | `RestoreServiceTest › SM-D-10 no Claude repo - no key to ask for after a restore` |
| SM-D-11 | S3 | `RestoreServiceTest › SM-D-11 a restore cut short resumes from its own copy at the next start` |
| SM-D-12 | S3 | `ClaudeMealViewModelTest › SM-D-12 start fresh forgets an imported meal - the fingerprint lived on the row` |
| SM-D-13 | S3 | `T449ClaudeActionsTest › SM-D-13 a reaction never overwrites a column written meanwhile`<br>`T449ClaudeActionsTest › SM-D-13 a reaction never brings back a message a restore removed`<br>`ClaudeNotifierTest › SM-D-13 the notifier never writes back a stale row - outcome and expiry both stay`<br>`ClaudeNotifierTest › SM-D-13 a row that is gone stays gone` |
| SM-D-14 | S3 | `FolderBackupWriterTest › SM-D-14 killed between delete latest and rename tmp - the next run never overwrites the only good copy`<br>`FolderBackupWriterTest › SM-D-14 kalil-previous copies are pruned to the newest 10` |
| SM-D-15 | S3 | `SyncSchedulerCoveredTest › SM-D-15 a waiting run anywhere in the chain covers the change - no extra backups or commits` |
| SM-D-16 | S3 | `SyncServiceTest › SM-D-16 a phone that hasn't adopted the repo never runs writing pull steps` |
| SM-D-17 | S3 | `SyncServiceTest › SM-D-17 the push cursor is the DB's write stamp, never the clock at push time` |
| SM-D-18 | S3 | `CrashLogTest › SM-D-18 a report cut off while writing is never shared as a complete one` |
| SM-D-19 | S3 | `T449ClaudeActionsTest › NEW-07 SM-D-19 an expired message can't be dismissed - closed states are final`<br>`ClaudeNotifierTest › SM-D-19 a stale proposal closes 24 h after deliverAt - never stays open forever`<br>`ClaudeNotifierTest › SM-D-19 an edited accept is ACCEPTED plus acceptedEdited, and a gone message writes nothing`<br>`MessageLifecycleTest › SM-D-19 NEW to NOTIFIED to READ to ACCEPTED or DISMISSED`<br>`MessageLifecycleTest › SM-D-19 closed states are final and nothing goes backwards`<br>`MessageLifecycleTest › SM-D-19 every open state may expire`<br>`MessageLifecycleTest › SM-D-19 G24 an edited accept is ACCEPTED plus acceptedEdited - no new stored state`<br>`MessageLifecycleTest › SM-D-19 B12 STALE is derived - an open proposal whose meal changed`<br>`MessageLifecycleTest › SM-D-19 G24 a stale proposal expires 24 h after deliverAt, not before`<br>`MessageLifecycleTest › SM-D-19 a fresh proposal stays open after 24 h, an own expiresAt still closes it`<br>`MessageLifecycleTest › SM-D-19 a closed message is never expired again`<br>`MessageLifecycleTest › SM-D-19 a missing row is Gone` |
| SM-F-01 | S2 | `F01OnboardingResumeTest › F28_I2 SM-F-01 swiped away at PROFILE resumes at PROFILE`<br>`F01OnboardingResumeTest › F28_I2 SM-F-01 done only when he leaves the last step - then the next start is Today`<br>`F01OnboardingResumeTest › SM-F-01 resumed at PROFILE - Back walks to the folder step, the earlier steps are behind it`<br>`OnboardingProgressTest › SM-F-01 a swipe-away at PROFILE resumes at PROFILE, the goal part, not at Today`<br>`OnboardingProgressTest › SM-F-01 every path and step round-trips`<br>`OnboardingProgressTest › SM-F-01 nothing saved - not started`<br>`OnboardingProgressTest › SM-F-01 unknown values are tolerated, never thrown`<br>`OnboardingProgressTest › SM-F-01 a step off the path resumes at the next step on it, the sub-step is clamped` |
| SM-F-02 | S2 | `F01OnboardingResumeTest › SM-F-02 Back from DAY returns to the goal step and stays there` |
| SM-F-03 | S2 | `CelebrationsTest › SM-F-03 a full past day shown on Today plays nothing and leaves today's moment` |
| SM-F-04 | S2 | `F17LifeModesTest › F28_R5 SM-F-04 life mode chosen while a past day is shown ends three days from today` |
| SM-F-05 | S2 | `FoodWritePathTest › F28_B7 SM-F-05 double tap on Save logs one entry`<br>`FoodWritePathTest › SM-F-05 the same entry id is written once - a repeat offers no second Undo`<br>`FoodWritePathTest › F28_B7 SM-F-05 Add food - a double tap on a favorite logs it once`<br>`ClaudeMealViewModelTest › F28_I1 SM-F-05 a Confirm after process death logs the same meal once` |
| SM-F-06 | S2 | `FoodUndoTest › SM-F-06 Undo of a Claude log forgets its fingerprint and its library learn`<br>`FoodUndoTest › SM-F-06 Undo of a library re-log puts the use count back - also after another log touched the row`<br>`FoodUndoTest › SM-F-06 Undo after Review Confirm puts the proposal back, it is not deleted` |
| SM-F-07 | S2 | `ClaudeClipboardViewModelTest › SM-F-07 a meal imported by Share or Paste stops being offered on the next focus`<br>`ClaudeClipboardViewModelTest › SM-F-07 Import then Back without Confirm - the banner comes back on the next focus`<br>`ClaudeClipboardViewModelTest › SM-F-07 an imported meal that was undone is offered again` |
| SM-F-08 | S2 | `FoodUndoTest › F28_I3 SM-F-08 MainActivity is singleTask - fixed in ca132a7`<br>`FoodUndoTest › F28_I3 SM-F-08 Undo events are taken only while the screen is resumed` |
| SM-F-09 | S2 | `ClaudeMealViewModelTest › SM-F-09 Confirm writes the meal, its fingerprint and the library in one write` |
| SM-F-10 | S2 | `FoodWritePathTest › SM-F-10 manual slot and favorite survive process death`<br>`ClaudeMealViewModelTest › SM-F-10 review edits survive a trip to the Claude app (process death)` |
| SM-F-11 | S2 | `FoodUndoTest › SM-F-11 Keep mine on a meal deleted meanwhile restores it on its own day, with Undo`<br>`F07ConcurrentEditTest › F07_M5 meal deleted while editing - Keep mine brings it back with the draft (SM-F-11)` |
| SM-F-12 | S3 | `TodaySelectedDayTest › F28_E5 SM-F-12 a past day shown at 03-30 is not shifted by the 04-00 rollover - Today shows today`<br>`TodaySelectedDayTest › SM-F-12 G18 a short trip to the background keeps the chosen date, 30 minutes resets to today`<br>`TodaySelectedDayTest › SM-F-12 never more than a week back, and next from yesterday is today`<br>`TodaySelectedDayTest › SM-F-12 Today shows the chosen date, and the shared choice survives a new Today view model` |
| SM-F-13 | S3 | `FoodFormCorrectnessTest › SM-F-13 a new time or slot recomputes off-schedule`<br>`FoodFormCorrectnessTest › SM-F-13 check-ins queue - two off-schedule meals are both asked, an undone one is skipped` |
| SM-F-14 | S3 | `FoodFormCorrectnessTest › SM-F-14 Review Confirm checks the version - a meal changed meanwhile is reloaded, nothing written`<br>`FoodFormCorrectnessTest › SM-F-14 Review Confirm of a meal deleted meanwhile is not stuck in saving - fixed in ca132a7` |
| SM-F-15 | S3 | `RestoreServiceTest › SM-F-15 a 1_2 backup restored after the startup sweep leaves no meal waiting`<br>`AiStatusTransitionsTest › SM-F-15 a PENDING entry from an old backup is swept to FAILED`<br>`AiStatusTransitionsTest › SM-F-15 the sweep is idempotent and leaves every other status alone`<br>`AiStatusTransitionsTest › SM-F-15 the legal transitions`<br>`AiStatusTransitionsTest › SM-F-15 a confirmed or manual meal never goes back to waiting` |
| SM-F-16 | S3 | `FoodWritePathTest › SM-F-16 logAmount never logs a deleted library food`<br>`FoodWritePathTest › SM-F-16 two logs at once count twice, and one name is learned into one row` |
| SM-F-17 | S3 | `ClaudeGeminiLeftoversTest › SM-F-17 no Gemini or AI-analysis leftovers in the code`<br>`ClaudeGeminiLeftoversTest › SM-F-17 aiEnabled and geminiModel are deprecated in the backup contract, still written` |
| SM-F-18 | S3 | `CelebrationsTest › SM-F-18 four checks at once celebrate the closed ring exactly once`<br>`TodayCoachMarkTest › SM-F-18 two quick Next taps move two tips - no step is lost` |
| SM-F-19 | S3 | `FoodFormCorrectnessTest › SM-F-19 Today never sees a meal without its items - one query (B14)` |
| SM-T-01 | S2 | `FastLogWiringTest › F28_M3 SM-T-01 boot and the refresh alarm syncing at once write one ACTIVE fast`<br>`FastLogWiringTest › SM-T-01 two Start fast taps at once - one fast, End fast needs one tap`<br>`FastLogTest › SM-T-01 two ACTIVE rows left by a concurrent sync merge into one fast from the earliest start`<br>`FastLogTest › SM-T-01 two recomputes on the same saved state create the same row id - an upsert, never a second fast`<br>`FastLogTest › SM-T-01 a second Start fast while one is running is refused` |
| SM-T-02 | S2 | `FoodUndoTest › F28_R1 SM-T-02 Undo of the meal that broke the fast reopens it`<br>`FastLogTest › F28_R1 SM-T-02 undoing the meal that broke the fast reopens it`<br>`FastLogTest › SM-T-02 deleting the breaking meal after the window opened completes the fast at its planned end`<br>`FastLogTest › SM-T-02 with another breaking meal left the fast ends at the earliest remaining one`<br>`FastLogTest › SM-T-02 a meal moved out of the fast reopens it - a back-dated meal inside a past fast breaks it` |
| SM-T-03 | S2 | `AlarmCoordinatorTest › F28_R2 SM-T-03 a Later stays on its day - 13 00 comes back at 13 30, a late one never nags next morning`<br>`F06QuietEdgesTest › F10_E2 SM-T-03 workout Later never lands in quiet hours - into the next day it lapses (QA C4-3)`<br>`F06RemindersFlowTest › F06_E1 SM-T-03 quiet hours - a reminder at 22 30 is not shown, a snooze at 22 15 lapses with its day`<br>`NotificationGateTest › F28_R2 SM-T-03 Later at 22 20 lands in quiet hours - the old rule moved it to 07 00 tomorrow, now dropped`<br>`NotificationGateTest › SM-T-03 a snooze within the same day holds until due, then posts`<br>`NotificationGateTest › F28_R2 SM-T-03 a snooze after midnight stays on the logical day until 04 00` |
| SM-T-04 | S2 | `ClaudeNotifierTest › SM-T-04 two Claude bundles never share a notification id`<br>`AlarmCoordinatorTest › F28_R3 SM-T-04 a second meal reminder alerts while the first is still in the shade` |
| SM-T-05 | S2 | `AlarmCoordinatorTest › F28_E1 SM-T-05 guard - a notice held on the DST fall-back night comes at 07 00 local, not 06 00`<br>`NotificationGateTest › F28_E1 SM-T-05 fall-back night - quiet ends at 07 00 local, not 06 00 (old start-of-day plus 420 min)`<br>`NotificationGateTest › F28_E1 SM-T-05 spring-forward night - quiet ends at 07 00 local, not 08 00`<br>`NotificationGateTest › SM-T-05 a held Claude message wakes once at 07 00 on the fall-back night (no 06 00 wake-up loop)`<br>`NotificationGateTest › SM-T-05 quiet end in the repeated hour is the next one after now` |
| SM-T-06 | S2 | `AlarmCoordinatorTest › F28_R4 SM-T-06 B17 the weekly target waits out quiet hours, survives a reboot, and is dropped while Sick`<br>`NotificationGateTest › F28_R4 SM-T-06 weekly target at 23 00 is held until quiet end, not posted at night`<br>`NotificationGateTest › F28_R4 SM-T-06 weekly target in Sick or Break is dropped (no kcal while resting)` |
| SM-T-07 | S2 | `AlarmCoordinatorTest › F28_I4 SM-T-07 a Doze-held meal alarm is caught up once, never overwritten`<br>`AlarmPlanTest › F28_I4 SM-T-07 a Doze-delayed alarm that never fired is caught up once`<br>`AlarmPlanTest › SM-T-07 an alarm that did fire is not caught up` |
| SM-T-08 | S2 | `FastLogWiringTest › F28_E2 SM-T-08 a time-zone jump never brings an ended fast back`<br>`FastLogWiringTest › SM-T-08 the planned fast starts at the window close as an instant`<br>`FastLogTest › F28_E1 SM-T-08 fall-back night - the fast ends at 12-00 local after 17 real hours, not start + 16 h`<br>`FastLogTest › SM-T-08 after the fall-back a fast that was ended does not come back`<br>`FastLogTest › F28_E1 SM-T-08 spring-forward night - the fast ends at 12-00 local after 15 real hours`<br>`FastLogTest › F28_E3 SM-T-08 a window closing inside the spring-forward gap starts the fast after the gap (B18)`<br>`FastLogTest › SM-T-08 a window closing in the fall-back overlap uses the earlier offset (B18)`<br>`FastLogTest › F28_E2 SM-T-08 Jerusalem to Bangkok mid-fast - one fast, same start, ends at noon Bangkok time`<br>`FastLogTest › F28_E2 SM-T-08 Bangkok to Jerusalem mid-fast - no second fast, ends at noon Jerusalem time` |
| SM-T-09 | S2 | `FastLogWiringTest › SM-T-09 an early fast broken by a meal - tonight's planned fast still starts on time`<br>`FastLogTest › SM-T-09 early start, meal in the eating window - tonight's planned fast still starts on time`<br>`FastLogTest › SM-T-09 early start ended by hand before 20-00 - tonight's planned fast still starts` |
| SM-T-10 | S3 | `AlarmCoordinatorTest › SM-T-10 a movement Later and the craving wait are armed again after a reboot`<br>`AlarmPlanTest › SM-T-10 a snooze survives a reboot`<br>`AlarmPlanTest › SM-T-10 a snooze due while the phone was off is caught up once` |
| SM-T-11 | S3 | `ClaudeNotifierTest › SM-T-11 the Claude alarm follows a quiet-hours edit`<br>`ClaudeNotifierTest › SM-T-11 the Claude alarm follows a time-zone change` |
| SM-T-12 | S3 | `AlarmCoordinatorTest › SM-T-12 reliability - a phone switched off isn't counted, an alert held by quiet hours isn't lost`<br>`ReminderReliabilityTest › SM-T-12 an alert held by quiet hours is still due the next day (old counters were reset anyway)`<br>`ReminderReliabilityTest › SM-T-12 without a Sunday run old weeks don't dilute this week's misses`<br>`ReminderReliabilityTest › SM-T-12 an alarm missed while the phone was off is not counted as missed` |
| SM-T-13 | S3 | `F19FastingLiveTest › SM-T-13 F19_E1 the ongoing notification wakes only at the window edge - the chronometer counts`<br>`FastLogWiringTest › SM-T-13 window closes soon is skipped during an early fast`<br>`FastLogWiringTest › SM-T-13 guard - without a manual fast window closes soon still rings`<br>`FastingNotificationModelTest › SM-T-13 the ongoing notification wakes only at the phase edge - the chronometer counts in between`<br>`FastHistoryTest › SM-T-13 only an early fast that is running suppresses window closes soon` |
| SM-T-14 | S3 | `AlarmCoordinatorTest › SM-T-14 widgets refresh at meal-window edges and at the 04 00 rollover`<br>`WidgetEdgesTest › SM-T-14 after the last edge of the day the next one is the 04 00 rollover`<br>`WidgetEdgesTest › SM-T-14 a meal window opening and closing are edges` |
| SM-T-15 | S3 | `AlarmCoordinatorTest › F28_E4 SM-T-15 guard - a dinner window ending 23 30 reminds at 00 15 tonight, not tomorrow night`<br>`ReminderRulesTest › F28_E4 SM-T-15 a dinner window ending 23 50 reminds at 00 35 tonight, not tomorrow night` |
| SM-T-16 | S3 | `AlarmCoordinatorTest › SM-T-16 exact alarms allowed again (API 31-32) re-arm everything through the one receiver` |
| SM-T-17 | S3 | `WeeklySummaryTest › SM-T-17 a summary saved just before a crash still gets its notice - once`<br>`WeeklySummaryTest › SM-T-17 an old summary without a notice stamp never notifies late`<br>`ClaudeNotifierTest › SM-T-17 Claude - NOTIFIED is saved with the post, and posted once` |

Coverage: 55/55 findings have a named regression test.
