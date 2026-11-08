# QA report — v0.6.0 (workouts, micro-workouts & steps)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.

## Scope
Flows touched by Phase 9: **F10 Workouts, micro-workouts, steps** (US6, FR-050…FR-055); F07
reminders re-checked for shared quiet hours; F02 backup merge re-checked for seeded rows; the
Claude day file (F06) for the new movement fields. The whole automated suite (unit, Robolectric,
Compose, screenshots light/dark × en/he × 100/200 %) was re-run — green locally and in CI.

## Coverage — F10
| Shape | Cases | Status |
|---|---|---|
| Good | G1 plan 3/week → log → adherence/streak; G2 run pace; G3 (new) done → no reminder/nudge | ✅ automated + device steps 2–4 |
| Bad | B1 Health Connect off/unavailable/revoked → steps hidden with "Turn on" | ✅ automated + device step 6 |
| Mixed | M1 micro Done/Skip from the notification with the app closed → tally | ✅ automated + device step 5 |
| Edge | E1 Sunday week boundary, 0 planned; two workouts on one weekday | ✅ automated |
| Interruption | I1 (new) reboot / time change → alarms re-armed | ✅ automated + device step 9 |
| Recovery | R1 (new) merge restore vs seeds, concurrent seeding, undo/delete a workout | ✅ automated |
| i18n / theme / font | today_lunch, progress_workouts, settings_movement en/he, light/dark | ✅ |
| a11y | 48 dp targets, headings, labelled steppers/delete | ✅ |
Coverage F10: **100 %** of listed cases (9/9 automated; notification timing also on device).

## Bugs
Checkpoint review: 2 HIGH, 6 MEDIUM, 12 LOW. HIGH/MEDIUM all fixed with regression tests; LOW fixed
except L4/L5/L6/L8 (logged in `ops/questions.md` with reasons). No new bugs from the QA pass.
**Open S1/S2: 0.**

## Risks touched
- **R01 data loss** — no schema change; seeds can't override or resurrect backup rows (F10_R1). ✅
- **R14 disengagement** — gentle copy ("Still possible today — even 15 minutes counts"), one nudge,
  nothing after the workout is done; undo for mistakes. ✅
- **R13 time** — logical day for steps and "done today"; wall-clock alarms across DST. ✅ (L4 logged)
- **R15 health safety** — workout calories never raise the eating budget (US6 #4). ✅

## Known issues (changelog)
- Steps refresh while Kalil is open (background reads need an extra Health Connect permission).
- Workout reminders inside quiet hours are skipped, not moved.

## Recommendation
**Ship v0.6.0** to owner testing: release gate met (F10 six shapes covered, 0 open S1/S2,
data-safety suite green, owner script in `ops/manual-tests.md` › v0.6.0).
