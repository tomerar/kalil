# QA report — v0.7.2 (002 Phase 12.5: carry-over hardening from 001 QA)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.
Source: `ops/architect-answers-2026-11-08.md` (A1–A11), `ops/qa/report-v0.7.1.md`.

## Scope
T250–T257 and the flows they touch, re-run in six shapes: **F01** (day setup, tips), **F02**
(backup settings fields, safety copies), **F06** (quiet-hours edges re-checked), **F07** (daily summary
time, exact staleness, edit conflict, auto-close, bundle clear), **F08** (target unaffected — re-run
green), **F11** (weekly summary Sunday 21:00). Full suite re-run incl. screenshots
(light/dark × en/he × 100/200 %).

## Coverage (`android/scripts/qa_coverage.py --check`)
**132 / 132 cases (100 %)** — 12 new cases: F01 G3/B5/I3/E3, F02 E3/M3, F07 G4/E3/R4/M5/M6/M7.

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery |
|---|---|---|---|---|---|---|
| F01 | ✅ G3 day setup | ✅ B5 short day / backwards window | — | ✅ E3 tips once | ✅ I3 process death | ✅ restore → no tips |
| F02 | — | — | ✅ M3 safety copies | ✅ E3 settings fields | — | ✅ old backups untouched |
| F07 | ✅ G4 summary time | — | ✅ M5 Keep mine / M6–M7 basedOn | ✅ E3 deleted meal | — | ✅ R4 bundle cleared |
| F11 | ✅ G2 Sunday 21:00 (20:30 = not yet) | — | — | — | — | — |

## Bugs
Found while building: the edit form's version check was outside the save transaction (fixed: T253),
a day-setup draft could be overwritten by the initial load (fixed with a "touched" guard + I3 test),
a flaky reboot/update test waited for alarms but not for the log write (fixed). **Open S1/S2: 0.**

## Risks touched
- **R09 notification fatigue** — daily summary and weekly review both arrive before quiet hours. ✅
- **R11 bad data** — exact `basedOn` staleness; deleted-meal corrections close. ✅
- **R05/R19 data safety** — safety copies visible, restorable; delete only after confirmation. ✅

## Known issues
- Tips are cards next to what they explain (not anchored pop-overs) — the 002 design system replaces them.

## Recommendation
**Ship v0.7.2** — 100 % coverage, 0 open S1/S2, owner script unchanged except F11 G2 (now 21:00).
