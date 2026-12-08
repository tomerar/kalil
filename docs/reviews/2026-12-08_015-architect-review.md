# 015 architect fresh review (2026-12-08)

**What:** the spec package `specs/015-data-charts/` (spec, plan, gaps, tasks, copy, qa-flows, ux-flows) was read by two fresh-context Goldfish reviewers, after the draft (85a171e6):
- **Code accuracy** (`egm-codebase-details`): every path, line, name and behaviour claim, checked against `main` at e0cbbddb (1.9.4).
- **Implementation readiness** (`egm-implementation-readiness`): read as a builder who can't ask questions.

**Verdict:** "not ready to build" before the fixes, with 4 blockers and about 20 major/minor findings. **All were accepted.** They are folded into the text, and the binding resolutions are spec › Amendments A-1…A-21. Ready for STEP 0 (T700) once 1.9.5 is on `main`.

## What the code check confirmed
These references held, within ±15 lines:
- `KalilChart.kt`: `HISTORY_DAYS = 400`, `PLOT_HEIGHT`, the WEIGHT-only crosshair, `buildModel` re-run per frame, zoom/scroll off.
- `ChartFullScreen.kt`: `FULL_PLOT`.
- The FASTED-as-0 minimum in `ChartSeries.summary`.
- The `observed=` reason (`WeeklyTarget.kt` ~205).
- `MAX_WEEKLY_LOSS_FRACTION`, `AdaptiveTdee.WINDOW_DAYS`, the haptic fallback.
- `MovementHistory` in `WorkoutsCard`, the mirrored `WeekSparkline`, `DayMovement.microDone`.
- Vico 3.3.1, and no orientation lock.

## Findings → resolution
| # | Severity | Finding | Resolution |
|---|---|---|---|
| C1 | Blocker | "Confirmed" weigh-ins via `ConfirmedWeights` = MANUAL only; Health Connect users would never get a pace | A-1: real = `!interpolated && !outlier`; F87 E4 rewritten; D-112 text |
| R1 | Blocker | Which days the slope is fitted over, and what `trendNow` is, given the carried tail (1.9.5 #7) | A-1, FR-D20, plan §4.1 |
| R2 | Blocker | No evaluation order for `GoalDate`; names differ between files; `MAINTAIN` vs `Mode.MAINTENANCE` | A-2; names unified in spec/plan/qa |
| C2 | Blocker | The Weight full view has no calorie data for the pair (one-topic VM; WEIGHT = empty) | A-10: a second `ChartFullViewModel` keyed "pair" |
| C3 | Major | MICRO has no data source, no `when` branches in `else` paths, and no zero-day meaning | A-11, new task T702b |
| C4 | Major | A second reason parser was planned, though `Reason.parse` exists; the G-13 lines were wrong | A-15, plan §4.4, gaps G-13 |
| C5 | Major | `HOW_TARGET_INDEX = 3` breaks with new items; no TABLE section; callers not listed | A-14 |
| C6 | Major | Amends FR-G01/G02/G07 and touches D-108 without naming them | spec header "It amends…", D-114 "clarifies D-108" |
| C7 | Major | New constants are missing from `nutrition-method.md` / `MethodConstantsTest`; a `MIN_SPAN_DAYS` name clash | A-16 (`MIN_SPREAD_DAYS`) |
| R3 | Major | Which "needs" line shows; `daysNeeded` undefined | FR-D21 text |
| R4–R5 | Major | Copy reads as a promise („יופיע בעוד … ימים“); „הקצב הבטוח“ judges | copy.md fixed |
| R6 | Major | Rounding: tile vs sheet | A-3; F87 G2 |
| R7 | Major | The F87 G1 fixture can't reach −0.5 (EWMA lag) | 60-day fixture |
| R8 | Major | The snap test was flaky as written | F87 E1 rewritten |
| R9 | Major | Energy gap sign inconsistent | A-5; FR-D32, copy, ux-flows, mockup |
| R10 | Major | The bar axis ignores the goal/band/energy line when zoomed | A-6 |
| R11 | Major | Double-tap delays taps; WEEK zoom undefined | A-7 |
| R12 | Major | TalkBack told to double-tap | A-8; `chart_zoom_cd` |
| R13 | Major | Pair sync one-way | A-9 |
| R14 | Major | T713/T715 ordering and ownership of compare tiles | T702b, T713 owns all, T715 bullet removed |
| R15 | Major | Tile counts for MICRO and MAINTENANCE | A-12, FR-D25 |
| R16 | Major | SC-D7 vs the weight summary; no-target variant | A-13, `chart_a11y_nogoal` |
| C8–C14, R17–R22 | Minor | `MAINTENANCE` naming; full-view tiles never stacked; `calc_title`/`CalcLink` reuse; `weeksToGoal` rounding; base line shares `grid`; `chartTicks`/`KalilChart` new params; `unitOf(STEPS)` null; the window wording; pace computed in `build()`; tests changing on purpose; „מגמה“ used for both level and change; `tooFast` thin data; compare mean rule; TABLE route; key name mismatch; G-17 task; golden matrix; "left edge"; Hebrew plurals; measurable SC-D5; reference device; band vs per-day target | A-3, A-4, A-13, A-16…A-21; copy, tasks, gaps, plan fixed |

## Not checked
- Vico 3.4.0's actual API (no docs lookup in this review). T701 checks it first and falls back to 3.3.1.
- Line numbers are against 1.9.4. T700 re-checks them on the 1.9.5 `main`.
