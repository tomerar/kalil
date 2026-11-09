# State-machine re-review #3 (T449 gate), 2026-11-09

This was a fresh, read-only review at commit 6a70b86, done after the fixes from re-review #2.

**GATE: PASS.** Open findings: S1 0, S2 0, S3 6 (4 of them suspected), S4 1.

## Fixes from earlier reviews
- R2-01…R2-09: all fixed. The S1/S2 regression tests were read and drive the real failure:
  - R2-02 (both tests): a write lands while the resume waits for the lock, and a writer blocked by the transaction lands after commit.
  - R2-01: B's original broadcast arrives after A's recompute.
- NEW-01…13: spot-checked, still fixed.

## Checked and correct
- Lock order is jobs → DataMutex → transaction. There is no coroutine Mutex inside `replaceAtomically`.
- No SAF or network I/O runs inside a transaction (only local safety and job files).
- DataMutex doesn't leak on timeout.
- The startup resume runs before the gated writers.
- R2-07 compare-and-clear happens under the lock.
- The push compare-and-set with the epoch is intact.
- Swept with no new findings: FastLog, WriteClock, water `addOnce`, and `kalil-previous` pruning per app.

## Remaining (S3/S4), fixed in a follow-up before 1.4.0

| ID | Sev | Title | Evidence | Suggested fix | Status |
|---|---|---|---|---|---|
| R3-01 | S3 | Two kalil-previous copies made in the same second overwrite each other (the R2-07 retry path); F's data is still in the local safety copy | `BackupService.kt:217,304`; `FolderBackupWriter.kt:106-111` | Free-name suffix; the R2-07 test also asserts that F is kept | fixed (`R3-01 two previous copies in the same second never overwrite each other` — FolderBackupWriterTest; the R2-07 test also asserts F is kept) |
| R3-02 | S3 (suspected) | R2-03's "committed" check is exact `MAX(updatedAt)` equality. A write before the next start can hold an applied restore, and "Keep" then skips the after-restore steps. A Merge of only older rows can look applied after a rollback | `RestoreService.kt:148-165,287-288` | A one-row restore marker with the job id, written inside `replaceAtomically` | fixed (`R3-02 a Replace killed after its commit is finished at the next start even when a write landed first`, `R3-02 a Merge rolled back before its commit is never taken for committed - it is merged at the next start` — T449Fixes3BackupTest; marker = a row in Room's `room_master_table`, see ops/questions.md) |
| R3-03 | S3 (suspected) | Same-kind channels due at T record a false "missed" (reliability alert) | `AlarmPlan.kt:137-142`; `AlarmCoordinator.kt:194-201,208`; `AlarmLedger.kt:126-128` | Use the broadcast `dueAt` for the outcome; `missed()` skips entries inside the grace; add a same-kind test | fixed (`R3-03 two reminders of one kind due at the same instant never record a false missed` — T449Fixes3AlarmTest) |
| R3-04 | S3 | `revive` resets a held notice's `until`, which restarts the TTL (B17), and retries without limit | `AlarmLedger.kt:149-153` | Keep the original `until` for the TTL and use a separate retry due; drop the notice once it is past its TTL | fixed (`R3-04 B17 a held notice whose delivery keeps dying keeps its TTL from quietEnd and is dropped after it` — T449Fixes3AlarmTest; `R3-04 (B17) a held retry is due at its own time but its TTL still counts from quietEnd` — AlarmPlanTest) |
| R3-05 | S3 (suspected) | The R2-05 cut-off is global, so mixed restores fight over it | `RestoreService.kt:354-364` | Re-encode restored 1.3 rows explicitly (`markLegacyHandEnds`) inside the restore transaction | fixed (`R3-05 a 1_3 backup merged later never makes this phone's 1_4 fasts 1_3 ones - its hand ends stay ended` — T449Fixes3BackupTest) |
| R3-06 | S4 (suspected) | `firstShow` compares by data-class equality, so a re-confirm after Undo skips its focus | `UndoEvents.kt:66-68` | Give each event a unique token | fixed (`R3-06 a re-confirm after Undo is a new showing - its focus runs again though the event is equal` — FoodUndoTest) |
| R3-07 | S3 | (a) Back after commit cancels the after-restore steps until the next cold start. (b) The kill window between `notify()` and `posted()` is undocumented | `RestoreService.kt:231-251`; `AlarmCoordinator.kt:293-295` | (a) NonCancellable after commit. (b) Document the window next to B17 and in the test name | fixed (`R3-07 Back after the commit never cancels the after-restore steps` — T449Fixes3BackupTest; `R3-07 B17 a kill between notify and posted re-posts the held notice once under its id - at-least-once` — T449Fixes3AlarmTest) |
