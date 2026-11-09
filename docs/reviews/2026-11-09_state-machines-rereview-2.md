# State-machine re-review #2 (T449 gate), 2026-11-09

Fresh read-only reviewer at 8f8b4dc, after the re-review #1 fixes.

**Result: GATE FAIL.**
- Original 55 findings: all fixed.
- NEW-01…13: 12 fixed, NEW-08 partial (see R2-01).
- SM-D-13 and SM-D-19: fixed.
- New defects: S1 1 (suspected), S2 1 (suspected), S3 5, S4 2.

The reviewer read the main regression tests for the S1/S2 items (SM-D-01/02/04/07/08/09, F-01/03/05/06, T-01/02/05/07,
NEW-01/02/03) and confirmed that each one really drives the failure. Two test gaps: the NEW-08 test does not cover a
broadcast still queued (R2-01), and no test covers a write landing between the resume check and the Replace (R2-02).

| ID | Sev | Title | Evidence | Suggested fix | Status |
|---|---|---|---|---|---|
| R2-01 | S2 (suspected) | Two alarms due at the same instant post twice. Broadcasts are delivered one at a time; A's recompute sees B as due and unfired and arms a catch-up, then B's original arrives as well. A `now` read before T has the same effect | `notify/AlarmTriggers.kt:40-53`; `AlarmCoordinator.kt:119,250-268,279-289`; `core/notify/AlarmPlan.kt:129-136,186-187,247-251` | Idempotent per (key, due time): drop a dispatch when `firedAt >= scheduledAt`; a catch-up keeps the original scheduledAt; short grace for catch-ups | fixed (`R2-01 two alarms due at the same instant post once each - B's broadcast arrives after A's recompute` — T449Fixes2AlarmTest; `R2-01 an alarm due a moment ago is caught up only after the grace - its own broadcast may be on its way` — AlarmPlanTest) |
| R2-02 | S1 (suspected) | A resumed Replace can wipe a write made at app start, with no safety copy (the check runs outside the lock; startup writers run in parallel). The UI path has a smaller gap: the safety export and the Replace are separate transactions | `backup/RestoreService.kt:138-144,190-201`; `KalilApplication.kt:126-130` | Check, safety export and Replace in one transaction: re-read the high-water mark there; if it moved, take a fresh copy or hold. Also await the startup resume before the other startup writers | fixed (`R2-02 a write at app start is never wiped by a resumed Replace`, `R2-02 the safety copy and the Replace are one transaction - a write between them is never lost` — T449Fixes2BackupTest) |
| R2-03 | S3 (suspected) | A Replace killed after its commit but before `applied` is saved is held as "not finished"; "Keep" then skips the after-restore steps (SM-D-07/08 again) | `RestoreService.kt:193-201,139-145,161-164` | Save the expected post-restore high-water mark in the job; a match means applied, so re-run the idempotent steps | fixed (`R2-03 a Replace killed after its commit is finished at the next start - never held` — T449Fixes2BackupTest) |
| R2-04 | S3 | A failed "Finish the restore" leaves the banner up and a second tap reports success | `RestoreService.kt:150-158,204-214`; `ui/settings/BackupSettingsViewModel.kt:121-131` | Clear `held` wherever the job is cleared; a null result from finishHeld shows no success | fixed (`R2-04 a failed Finish the restore clears the banner - a second tap reports nothing done` — T449Fixes2BackupTest) |
| R2-05 | S3 | The legacy fast cut-off is per install and ignores restores (a 1.4 backup restored later counts as 1.3) | `data/repo/FoodFastStep.kt:84`; `habits/HabitsRepository.kt:150-160`; `SettingsStore.kt:372-379` | After a ≥ 1.4 restore, lower the cut-off to the restored rows' minimum stamp, or mark legacy rows explicitly | fixed (`R2-05 a 1_4 backup restored after the re-encoding is never taken for 1_3 - a moved meal reopens its fast` — T449Fixes2BackupTest) |
| R2-06 | S3 (suspected) | A held notice is removed before it is posted; a kill in between loses it (B17) | `AlarmCoordinator.kt:254-265,282`; `notify/AlarmLedger.kt:263` | For HELD keys, record firedAt at dispatch and remove the record after `notice()` posts | fixed (`R2-06 B17 a held notice survives a kill between dispatch and post, and is never posted twice` — T449Fixes2AlarmTest) |
| R2-07 | S3 | A backup can clear a newer restore's "preserve" flag | `BackupService.kt:205-208`; `DeviceLocalStore.kt:133-138` | Compare-and-clear, or clear in `commit()` under the data lock with the epoch check | fixed (`R2-07 a backup never clears a newer restore's keep-a-copy flag` — T449Fixes2BackupTest) |
| R2-08 | S4 | `firstShown` uses `remember`, so a replayed Undo re-runs focus and highlight | `ui/today/TodayScreen.kt:191-197` | `rememberSaveable` keyed by entry id, or keep it in the ViewModel | fixed (`R2-08 an Undo offered again after Today is recreated never re-runs its focus and highlight` — FoodUndoTest) |
| R2-09 | S4 | kalil-previous names use a local-time stamp, so they collide in the DST fall-back hour | `BackupService.kt:302`; `FolderBackupWriter.kt:110,131` | Stamp in UTC | fixed (`R2-09 kalil-previous copies made an hour apart in the DST fall-back hour never collide` — T449Fixes2BackupTest) |

Checked and correct:
- Lock order (data lock → transaction → coordinator; JVM locks only in the store and the ledger).
- DataMutex never leaks.
- The push epoch compare-and-set.
- The restore epoch vs the backup commit.
- kalil-previous naming and pruning.
- The water action id.
- Undo consumption.
- Restore job ids.
- Claude single-column reactions.
