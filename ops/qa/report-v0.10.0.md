# QA report — v0.10.0 (002 Phase 15: lock-screen fasting, widgets, charts)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.

## Scope
US-D6 (ongoing fasting notification + Android 16 Live Update fallback, canonical widgets, notification
polish) and US-D7 (charts v2): T222–T228. New flow **F19** in six shapes; F14/F15 regressions re-run with
the whole suite and screenshots.

## Coverage (`android/scripts/qa_coverage.py --check`)
**164 / 164 cases (100 %)** of built flows (F01–F16, F19 incl. the new F19_E3); F17–F18 (Phase 16) planned.

| F19 | Case | Proof |
|---|---|---|
| Good | G1 ongoing countdown + progress + End fast · +250 ml, public (P1) · G2 promoted Live Update with ProgressStyle | F19FastingLiveTest + device step 1 |
| Bad | B1 promotion not allowed → P1 | F19FastingLiveTest |
| Mixed | M1 End fast → recorded, notification leaves | F19FastingLiveTest + device step 2 |
| Edge | E1 ≤ 15 min / phase-edge cadence · E2 widgets: checklist, weigh-in, next action | FastingNotificationModelTest, WidgetDataTest + device step 3 |
| Interruption | I1 reboot during a fast | device step 4 |

Charts: range windowing unit-tested (`ChartRangeTest`); scrub haptic and RTL checked on device (step 5).

**Open S1/S2: 0.**

## Known issues
- Widgets read the theme when they render (every update), not instantly on a theme change.
- The checklist widget marks a meal done when an entry counts (a pending photo stays "○").

## Recommendation
**Ship v0.10.0** to owner testing; device steps in `ops/manual-tests.md` › v0.10.0.

## Checkpoint review (independent reviewer)
2 HIGH (End fast left the notification; cut-off "kitchen closed" never posted on time), 4 MEDIUM, 5 LOW.
All HIGH/MEDIUM and 4 LOW fixed with regression tests (F19_M1 strengthened, F19_E3 added, ChartRangeTest
goal line, FastingNotificationModelTest cadence); a stale "active" fast found while fixing was closed too.
Remaining LOW items logged in ops/questions.md. Full gate green (344 app tests, :core, lint, detekt, screenshots).
**Recommendation: ship v0.10.0.**
