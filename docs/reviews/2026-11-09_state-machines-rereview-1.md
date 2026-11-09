# State-machine re-review #1 (T449 gate), 2026-11-09

Fresh, read-only reviewer at bf37bc6, after Phase 20.5 (T430–T448). Scope: `android/app/src/main/kotlin/app/kalil/`
and `android/core/src/main/kotlin/app/kalil/core/`.

**Result: GATE FAIL.** 53/55 old findings fixed, 2 partial (S3 left), 0 not fixed. New defects: 2 S1 (one
suspected), 1 S2 (suspected), 10 S3. All are fixed in the follow-up (see the status column), then a second fresh
re-review runs.

## Old findings still open (partial)

| ID | Left | Evidence | Status |
|---|---|---|---|
| SM-D-13 | S3 | Owner reactions read the row and upsert all of it, without DataMutex (`claude/ClaudeActions.kt:187-191,221-224`); G7 wants single-column UPDATEs. | fixed (`SM-D-13 a reaction never overwrites a column written meanwhile`, `SM-D-13 a reaction never brings back a message a restore removed` — T449ClaudeActionsTest) |
| SM-D-19 | S3 | Owner reactions skip `MessageLifecycle.canMove` (`ClaudeActions.kt:173-176`): an EXPIRED message can become DISMISSED. | fixed (`NEW-07 SM-D-19 an expired message can't be dismissed - closed states are final` — T449ClaudeActionsTest) |

All other 53 findings were verified as fixed with file:line evidence; the S1/S2 regression tests were read and
judged real reproductions (see the reviewer's table in the session record; summary in
`state-machines-2026-11-09.md` §6).

## New defects

| ID | Sev | Title | Evidence | Suggested fix | Status |
|---|---|---|---|---|---|
| NEW-01 | S1 | A failed/abandoned Replace restore is silently re-applied at a later cold start, with no safety copy, over everything logged since | `backup/RestoreService.kt:112-152` (pending kept on timeout/cancel; `resumePending` from `KalilApplication.kt:128` runs with `keepSafety = false`); REPLACE clears all tables; `files/restore-pending/` not excluded from Auto Backup | Safety snapshot before any resumed REPLACE when the DB has data, or store the DB high-water mark in the job and resume only if nothing changed (else ask); drop the job on a user cancel / reported failure; exclude `restore-pending/` from Auto Backup | fixed (`NEW-01 an abandoned Replace restore never wipes meals logged since`, `NEW-01 the owner can still finish a held Replace - a fresh safety copy first`, `NEW-01 a resumed Replace over unchanged data still keeps a safety copy first`, `NEW-01 a failure reported to the owner drops the pending job` — T449BackupFixesTest; restore-pending/ in AutoBackupRulesTest) |
| NEW-02 | S1 (suspected) | After restoring another app's (or a daily) file, the next backup overwrites this app's own latest without a previous copy | `RestoreService.kt:123-125,170-171` adopts this app's own file checksum whatever was restored; `adoptedFolder = uri` skips `preserveExisting` (`BackupService.kt:164`) | Adopt the checksum only when the source is this app's own latest/tmp; otherwise force `preserveExisting` before the first write | fixed (`NEW-02 restoring another app's file keeps this app's own folder file as kalil-previous`, `NEW-02 restoring a daily file keeps this install's own latest as kalil-previous before the first write` — T449BackupFixesTest) |
| NEW-03 | S2 (suspected) | A backup snapshot read before a restore is written after it and overwrites `lastBackupCounts` | `BackupService.kt:106-139` (write + counts after the lock is released) | Restore epoch like `pushEpoch`: re-lock after the folder write; commit only if no restore happened, else redo | fixed (`NEW-03 a backup that read its snapshot before a restore never commits after it` — T449BackupFixesTest) |
| NEW-04 | S3 | A moved breaking meal would turn the fast into "ended by hand" for good (latent until T401 move) | `data/repo/FoodFastStep.kt:63-70` | Limit the legacy heuristic to rows from before the T445 re-encoding | fixed (`NEW-04 a moved breaking meal reopens the fast - it never turns into a hand end` — FastLogWiringTest) |
| NEW-05 | S3 | Coroutine Mutex inside a Room transaction (B5 letter) | `DeviceLocalStore.ready()` (`data/local/DeviceLocalStore.kt:54,64-88`) called inside `withTransaction` (`SyncService.kt:140,195-197`) | `ready()` before the transaction or a JVM lock | fixed (`NEW-05 no coroutine Mutex - the store is safe to call inside a Room transaction (B5)` — DeviceLocalStoreTest) |
| NEW-06 | S3 | Claude "entry gone" expiry stamped with the wall clock | `claude/ClaudeActions.kt:131` | WriteClock | fixed (`NEW-06 the entry-gone expiry is stamped by the WriteClock - it is always pushed` — T449ClaudeActionsTest) |
| NEW-07 | S3 | Owner reactions bypass `MessageLifecycle` | `ClaudeActions.kt:173-176,221-224` | `canMove` check | fixed (`NEW-07 SM-D-19 an expired message can't be dismissed - closed states are final` — T449ClaudeActionsTest) |
| NEW-08 | S3 (suspected) | Catch-up armed while the original broadcast is in flight → two posts | `notify/AlarmCoordinator.kt:227-233`, `core/notify/AlarmPlan.kt:123-136` | Record "dispatching" first in `onReceive` | fixed (`NEW-08 a recompute in flight never arms a catch-up for a firing that is being dispatched`, `NEW-08 dispatching records the firing at once, before any delivery work` — T449AlarmFixesTest) |
| NEW-09 | S3 | Reliability "missed" repeats for a planner that throws | `AlarmCoordinator.kt:182-187` | Only managed channels; de-dup (channel, scheduledAt) | fixed (`NEW-09 a planner that throws never makes reliability count the same missed alarm again and again` — T449AlarmFixesTest) |
| NEW-10 | S3 | Undo lost if Today leaves RESUMED while its snackbar shows | `ui/today/TodayScreen.kt:191-208`, `food/UndoEvents.kt:68-73` | Consume after the snackbar ends; re-emit on cancel | fixed (`NEW-10 Undo is kept when Today leaves RESUMED while its snackbar shows - shown again, consumed once ended`, `NEW-10 guard - ending an older snackbar never drops a newer Undo` — FoodUndoTest) |
| NEW-11 | S3 | Startup resume can delete a newer restore's pending copy | `KalilApplication.kt:128`, `RestoreService.kt:150-152,219-231` | Job ids; clear only your own; UI restore waits for resume | fixed (`NEW-11 a startup resume never deletes a newer restore's pending copy` — T449BackupFixesTest) |
| NEW-12 | S3 | kalil-previous copies pruned across apps, duplicated on failed first writes | `BackupService.kt:164`, `FolderBackupWriter.kt:119-125,199` | appId in previous names; preserve once per (folder, checksum) | fixed (`NEW-12 kalil-previous names carry the appId and each app prunes only its own`, `NEW-12 a failed first write never makes a second kalil-previous copy of the same file` — T449BackupFixesTest) |
| NEW-13 | S3 | Water +250/+500 from the notification not idempotent | `notify/ReminderActionReceiver.kt:57-62` | Per-firing action id, add once | fixed (`NEW-13 the same +250 tap delivered twice saves 250 ml once - the next reminder's tap saves again` — F06ReminderReceiversTest) |

Checked and correct: lock order DataMutex → transaction → coordinator (no cycle); DataMutex timeout/cancel never
leaks; push compare-and-set with the epoch; lock-free WriteClock; FastLog idempotent (deterministic ids, ≤ 1
ACTIVE); gate quiet-end across DST; snooze logical day; ledger in `noBackupFilesDir`; B6 detection; v1→v2 converter.
