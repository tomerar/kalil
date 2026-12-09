# QA report — v1.9.6 (015 charts you can read, analysis you can trust)

Date 2026-12-09 · builder run BUG-205, T700–T716 · branch `015-data-charts` · method `docs/qa-strategy.md`, skill
`kalil-qa`.

## Scope
015 T700–T716 under Amendments A-1…A-67: F85 (the chart look on every topic), F86 (zoom, pan, landscape), F87 (pace and
the projected date), F88 (comparison and energy balance), F89 (calories and weight together), F90 (accessibility,
performance, nothing lost). Every earlier flow F01–F84 is re-run by the full suite. Cross-cutting: he/en, light/dark,
100/200 %, TalkBack (the spoken summary, „פתח את הטבלה“, zoomed state), RTL (today on the right everywhere, R-02).

## Coverage (`qa_coverage.py` logic: 1146/1147)
`specs/015-data-charts/qa-flows.md` is in `FLOWS`. Python is not installed on the build machine, so the check ran
through a line-for-line Perl port of the same rules (case catalog × test names × `ops/manual-tests.md`).
- Every [A] case of F85–F90 has a test whose name carries its id, except **F90 E1** (Macrobenchmark,
  `ChartsBenchmark.scrubWeightYear`): it needs the reference phone with a year of weigh-ins. No device or emulator was
  attached, so it was compiled, not run (`ops/manual-tests.md` › "Performance 1.9.6", questions v1.9.6 #9).
- The [D] cases F85–F90 U1 are in `ops/manual-tests.md` › "QA pass 1.9.6".
- Wrong flow ids in core tests were corrected (GoalDateTest F88 → F87, EnergyTest F90 → F88).

## Bugs found in the pass (all fixed, each with its test)
- **BUG-205** Hilt tests wrote a settings DataStore file (a rename race on Windows); in memory now. F01_I1 still runs
  on the real `KalilApplication` and recurred once, then green on every later full run.
- **BUG-206** a fake weigh-in dot on the weight YEAR chart (an empty series' placeholder point drew a dot).
- **DS-1 (High)** the pace share read „%0.5“ in Hebrew: "%" now inside the number's isolate (pace_pct, pace_fast,
  how_pace_capped).
- Review fixes, no behaviour change beyond the finding: DS-2…DS-5, D15-01/03/04/06, R-2…R-5
  (`docs/reviews/2026-12-09_015-*.md`, build log "T716 review fixes").
- **R-1** a JVM crash dump with local paths had been committed in T711; removed from the unpushed history.

## Reviews
Fresh (R-1…R-5), design critique + accessibility (DS-1…DS-14), EGM drift by hand (D15-01…D15-15). Left for the owner:
DS-6 (band contrast), DS-7 (partial bars), DS-9 (one outlier widens the axis) — questions v1.9.6 #12–#14; the other Low
items are listed in the build log.

## Contrast (F90 E3, measured from theme colours)
Bars over the calorie band ≥ 3.73:1 light, ≥ 7.38:1 dark; the dashed burn line ≥ 5.10:1 light, ≥ 7.87:1 dark; its halo
where it crosses a bar ≥ 3.84:1.

## Data safety
No schema or backup change: schema 6 `FROZEN_V6_SHA256` matches, no `7.json`, backup format 4 (`F90 E2`). No Health
Connect energy permission is requested (`F88 E3`).

## Release gate (`docs/qa-strategy.md` §6)
0 open S1/S2. Full suite: `:core` 1180, `:app` 3101 (0 failed, 1 skipped as before), ktlint, detekt, lint, Roborazzi.
Open: F90 E1 on the phone; the owner's phone check (`ops/manual-tests.md` › "QA pass 1.9.6"), including that signed
numbers read „−0.4“ (minus first) on the phone — the test renderer draws the minus after the number in Hebrew.
