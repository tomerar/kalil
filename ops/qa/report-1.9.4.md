# QA report 1.9.4 (014 pro redesign) — T687

**Recommendation: Ship → T688/T689.** 0 open S1 or S2 bugs. Coverage is 1077/1077. Two full runs in a row are green.

## Scope
Flows F77–F84 from `specs/014-pro-redesign/qa-flows.md` in seven shapes, registered in `android/scripts/qa_coverage.py`.
- 113 cases: 106 [A] are automated tests and 7 [D] are manual steps in `ops/manual-tests.md` › QA pass 1.9.4.
- The 7 [D] cases: F77 E7, F77 U1, F78 U3, F81 U1, F82 U1, F83 U1, F84 U1.

## Success criteria → tests
| Criterion | Tests |
|---|---|
| SC-V1 | Tap-budget tests: F65HomeBudgetTest (18), T608 (20), T610 (3), F60 (8), T416 (10), T609 (9); counts and selectors unchanged |
| SC-V2 | ThemeQualityTest SC-V2 F84_E3 ×2 |
| SC-V3 | Reduce motion: F84_G1/F84_B1 in T666, T669, T671, T675, T680, T683 |
| SC-V4 | T685 F84_E2 ×3; F84_E1 on a device only — numbers not measured yet: a device item with a table to fill in, `ops/manual-tests.md` › Performance 1.9.4 (1.9.5 BUG-187) |
| SC-V5 | F78_M1 ×2 |
| SC-V6 | T645 F77_E2, T665 F77_E4; 1.9.5 BUG-187: BUG187AreaNamesTest (every area screen's heading and every home tile names its area, en + he) |
| SC-V7 | MigrationTest v6 schema frozen; F46_R1 Replace and Merge round trips of a v4 backup |
| SC-V8 | F84_G3 walk by row group: T665, T666, T667, T672, T673, T675 (P rows), T678, T612, T676; 1.9.5 BUG-193: ScreenMapLedgerTest names a test for each of the 111 rows, BUG193ScreenMapTapsTest taps the rows that had none (T6, T11, T31, T32, P8, P15, M1–M12, W9) |
| SC-V9 | T692WalkWritesNothingAppTest; T692 F78_U2 |
| SC-G1 | ChartSeriesTest F81_* |
| SC-G2 | T670 F81_G3 ×5; T669 F81_I1 |
| SC-G3 | T669 F81_B1 ×2; ChartSeries F81_B1/B2 |

## Bugs
| Bug | Severity | Problem | Fix |
|---|---|---|---|
| BUG-145 | flake | F20 F05_G1 depended on the time of day | Fixed clock, one case per day part, scoped selector (question #58) |
| BUG-153 | S2 (a11y) | Hero caption cut at 200 % with 9,999 kcal | `KalilRing` value row `weight(1f, fill = false)`, proportional hero line height; 52 goldens re-recorded and checked |
| BUG-154 | test harness | Taps lost on rows that were still moving | `clickWhenStill` / `scrollAndClickWhenStill` |
| BUG-155 | test harness | Clipboard ViewModel read Room after the database closed | Stop ViewModels and scopes before closing |
| BUG-156 | test harness | `resetMain` raced ViewModel work | Stop rig/ViewModels first, in 10 classes |
| BUG-157 | test harness | T629 FR-W52 checked the screen before Food re-emitted | Wait for the re-emit |
| BUG-158 | test harness | T628 leaked coroutine scopes | Owned scope, cancelled in @After |
| BUG-159 | test harness | T627 privacy check matched "310" inside a UUID | Mask random ids first; new regression test |
| BUG-160 | test harness | T628 read the stored day before the ✕ wrote it | Wait for the stored value |

## Flake pass
Method: the target classes were run round after round with three busy-loop processes on four cores. Each named flake was traced to a root cause (BUG-154…160). F41CloseDaySheetTest did not reproduce and was most likely a victim of the leaks.

Full runs (490 classes):
| Run | Result |
|---|---|
| 1 | 1 failed → found and fixed BUG-159 |
| 2 | green |
| 3 | 1 failed → found and fixed BUG-160 |
| 4 | green: 2895 tests, 0 failed, 1 skipped |
| 5 | green: 2895 tests, 0 failed, 1 skipped (straight after run 4) |

The gate is green: ktlint, detekt, :core 1119 tests, lintDebug.

## Known limits
- F81_R1 tests restoring saved state only, because NavHost clears its entries on a full recreate.
- F81_G2 goldens cover both renderers.
- F84_E1 can only be checked on a device.
- F79_E2 follows A-35.
- Question #59: about 30 older ViewModel tests close the database without stopping their ViewModels. Each will be fixed on its first failure.
- Independent reviews for T688 (fresh review, EGM drift D14-01…11, ponytail PT-01…11) found no High/S1/S2 issue; their Medium findings are fixed in T688.
