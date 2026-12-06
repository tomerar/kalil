# QA report — v1.9.2 (012 the watch fills in, plus the 1.9 leftovers)

Date 2026-12-06 · task T633 · branch `012-watch-and-finish` · method `docs/qa-strategy.md`, skill `kalil-qa` (seven
shapes). T634 (fresh-context review, EGM drift) and T635 (release) follow.

## Scope
012 T621–T632 under Amendments A-1…A-32: F66 watch workouts, F67 no nag after a watch workout, F68 the home sleep
line, F69 Food item rows and add-flow details, F70 corrupt-database protection. `specs/012-watch-and-finish/qa-flows.md`
is now in `android/scripts/qa_coverage.py` › FLOWS, so every earlier flow F01–F65 is re-checked with it by the full
suite. Health Connect is a fake (`FakeHealthReader`, A-30); device steps use Health Connect Toolbox or a second app on a
test account, never real data (A-26).

## Catalog changes (new ids, nothing renumbered)
- F66 **M3** and **R3** (A-24 pins, assumed — `ops/questions.md` #18, #19).
- F70 **M2** (T633 gap (a)): the smart-scale weight import refuses while the database is marked damaged.

## Coverage (`python3 android/scripts/qa_coverage.py --check`: 903/903, 0 missing, 0 planned)
56 cases in F66–F70: 54 [A] with a test whose name carries the id, 2 [D] in `ops/manual-tests.md` › "QA pass 1.9.2 —
watch, sleep line and the rest" (F66 R4 after a Replace restore, F67 I1 with Kalil killed). The F70 device path for a
real damaged file is in "QA pass 1.9.2 — corrupt database".

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| F66 Watch workouts | 2/2 A | 3/3 A | 3/3 A | 4/4 A | 1/1 A | 3/3 A + 1 D | 1/1 A |
| F67 No nag | 2/2 A | 1/1 A | 1/1 A | 1/1 A | 1 D | — | — |
| F68 Sleep line | 2/2 A | 2/2 A | 1/1 A | 3/3 A | 1/1 A | 2/2 A | 1/1 A |
| F69 Item rows + add-flow | 3/3 A | 1/1 A | 1/1 A | 3/3 A | 1/1 A | 1/1 A | 1/1 A |
| F70 Corrupt database | 1/1 A | 1/1 A | 2/2 A | 1/1 A | 1/1 A | 2/2 A | 1/1 A |

Tests added in T633 (ids in the names): `T623WatchWorkoutsImportTest` F66_M3, F66_R3 (app level; `:core` R3 existed);
`T626WatchBeforeReminderTest` F67_M1; `T628SleepLineTest` F68_I1 (StateRestorationTester, ✕ kept); `T629EntryPartsTest`
F69_B1, F69_M1; `T630AddFlowDetailsTest` F69_G3 (three scans, 1 + 1 + 1 taps), F69_I1 (process death with the tray
editor open); `F70RecoveryScreenTest` F70_B1 (restore disabled with its reason, the kept copy shares through the
chooser); `CopyLintTest` F70_U1 (recovery copy = copy.md word for word, no alarm words); `T631CorruptGuardsTest` F70_M2
(through the new `HealthConnectWeights.WeightSource` seam). Existing tests got their case ids in the name (no body
changed): F68_R2 on SC-W3 backup/repo/coach, F69 G1/U1 (SC-W5), G2, E1, E2, E3, R1.

## Success criteria → tests
- **SC-W1** `T623WatchWorkoutsImportTest` F66_G1 (one open, one row) + "F66 re-import adds nothing" + F66_R1 (stays
  deleted); `T625WatchWorkoutCountsTest` F66_G2 ×4 (counted once); `:core` `WatchWorkoutsTest` F66_I1/R1.
- **SC-W2** `T623 SC-W2 …switch off…`, `T626 SC-W2 …never read…`, `T627SleepReadTest F68_B1 SC-W2 …`, `T624 SC-W2 …`,
  `T629FoodRowsPinTest` SC-W2 pins ×6.
- **SC-W3** `T627SleepPrivacyTest` SCW3_room, SCW3_stores, F68_R2 SCW3_backup/_repo/_coach, SCW3_crash, SCW3_switch_off.
- **SC-W4** `F70CorruptDatabaseTest` „F70_G1 SC-W4 …“ (kept byte-identical, the latest backup restores it).
- **SC-W5** `T629FoodItemRowsTest` „F69_G1 F69_U1 SC-W5 A-19 …“ (3 taps incl. Save ≤ 1.9.1's 4 − 1).

## Spec fixes
FR-W70 and FR-W72 said "the newest 3" copies are kept; Amendment A-1 keeps every copy. The spec text now says so,
citing A-1 (and A-27 for `corrupt/` out of Auto Backup).

## Bugs
No product bug found by the T633 cases. Stability (QA-23, separate commit): the three full-run flakes and their root
causes are in the build log.

## Gate
`ops/build-log.md` › v1.9.2 › T633 and QA-23 (two consecutive full gates, counts there).

## Recommendation
**Ship** to T634/T635 with both gates green; the owner confirms the whole "assumed, to confirm" list of
`ops/questions.md` › v1.9.2 (#1–#4, #7–#22; #5 is answered, #6 is #18/#19) in the T635 question round (none blocks:
each is the as-built or safer option; drift D12-09).
