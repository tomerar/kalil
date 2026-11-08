# QA report — v0.5.0 (organized eating, mindful snacking & fasting)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.

## Scope
Flows touched by Phase 8: **F09 Meal windows, snacking, fasting** (US4, FR-030…FR-035); F03/F04
food logging re-checked for the off-schedule flag and the fast-break rule. The whole automated suite
(unit, Robolectric integration, Compose, screenshots light/dark × en/he × 100/200 %) was re-run —
green locally and in CI.

## Coverage — F09
| Shape | Cases | Status |
|---|---|---|
| Good | G1 off-schedule → check-in once, insights from 7 days; G2 16:8 fast active → completed when the window opens | ✅ automated (+ device notification step, manual v0.5.0 step 4) |
| Bad | B1 under the floor after the eating time → fast lifts, no question; B2 (new) morning part of a fast still asks | ✅ automated |
| Mixed | M1 break early → BROKEN_EARLY, neutral copy; M2 (new) food saved from a widget/tile/snack sheet inside the fast breaks it | ✅ automated |
| Edge | E1 windows across midnight and 04:00; cut-off at 00:00 (state + daytime food stays on schedule); cut-off at 04:00 = none | ✅ automated |
| Interruption | I1 reboot / app restart → same fast, same start; boot + time change now also sync the log | ✅ automated |
| Recovery | R1 plan off mid-fast → cleared; plan switched to cut-off mid-fast → cleared; R2 (new) broken fast never recreated | ✅ automated |
| i18n / theme / font | habits_* and settings_habits_* screenshots en/he, light/dark | ✅ |
| a11y | 48 dp targets, headings, countdown no longer announced every second | ✅ |
Coverage F09: **100 %** of listed cases (10/10 automated; G2 notification timing also on device).

## Bugs
Checkpoint review: 4 HIGH, 5 MEDIUM, 4 LOW — all HIGH/MEDIUM fixed with regression tests before
this pass (details `ops/questions.md` › v0.5.0 checkpoint review). No new bugs found by the QA pass.
**Open S1/S2: 0.**

## Risks touched
- **R15 health safety** — fasting never pushes the day under the floor (FR-035), the floor lift is
  applied only after the day's eating time; short windows warn when chosen. ✅
- **R14 disengagement / shame** — breaking a fast is recorded neutrally, copy reviewed en + he, no
  streak loss language. ✅
- **R13 time** — logical day (04:00), windows across midnight, DST: a fast is complete unless food
  was logged inside it (no elapsed-time comparison). ✅
- **R01 data loss** — no schema change; check-ins, fasting config and fast log are in the backup
  (existing round-trip tests). ✅

## Known issues (changelog)
- Fasting notifications have no "End fast · Snooze" actions or live chronometer yet (planned with
  the fasting Live Update in 002). S4.

## Exploratory notes
- Weekend for patterns is Friday + Saturday (Israel).

## Recommendation
**Ship v0.5.0** to owner testing: release gate met (CI green, F09 six shapes covered, 0 open S1/S2,
data-safety suite green, owner script in `ops/manual-tests.md` › v0.5.0).
