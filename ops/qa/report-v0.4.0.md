# QA report — v0.4.0 (weight trend & adaptive target)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.

## Scope
Flows touched by Phase 7: **F08 Weight & adaptive target** (US5, FR-040…FR-045). Also re-ran the
whole automated suite (unit, Robolectric integration, Compose, screenshots light/dark × en/he ×
100/200%) — green locally and in CI.

## Coverage — F08
| Shape | Cases | Status |
|---|---|---|
| Good | G1 21-day fixture → expected estimate/target, reason shown | ✅ automated |
| Bad | B1 < 10/14 complete; B2 typo jump > 2 kg asks; B3 (new) no weigh-ins → honest reason | ✅ automated |
| Mixed | M1 goal → maintenance proposal → accepted (target = estimate today) → regain alert | ✅ automated |
| Edge | E1 ±150/week, pace cap re-applied after the limit, floor, interpolation, outliers | ✅ automated |
| Interruption | I1 missed Sunday → runs next day, once, takes effect from that day | ✅ automated |
| Recovery | R1 (new) merge restore keeps one row per week | ✅ automated |
| i18n / theme / font | Progress screenshots en/he, light/dark, 100/200% | ✅ |
| a11y | chart description; weigh-in field name (BUG-001 fixed) | ✅ |
Coverage F08: **100 %** of listed cases (8/8 automated). Device-only: Health Connect import is in
`ops/manual-tests.md` › v0.4.0 step 7.

## Bugs
| ID | Sev | Status |
|---|---|---|
| BUG-001 weigh-in field has no accessible name | S3 | fixed + verified (regression F08_B2_*) |
Checkpoint review findings (3 HIGH, 4 MEDIUM) were fixed before this pass — see `ops/questions.md`.
**Open S1/S2: 0.**

## Risks touched
- **R15 health safety** — floor and pace cap enforced in `:core` on every target path (initial,
  weekly, maintenance, manual); tests: TargetCalculatorTest, AdaptiveTdeeTest (floor, pace), WeeklyTargetTest. ✅
- **R08 AI underestimates** — adaptive TDEE self-corrects from the weight trend (observed vs logged);
  the explicit "logged vs trend-implied gap" line in Insights is planned with T080/T110. ⚠ partial.
- **R14 disengagement** — maintenance mode + regain alert in app and notification; supportive copy. ✅
- **R13 time** — weekly row keyed by run day; logical day used throughout. ✅

## Known issues (changelog)
- Today's weigh-in dialog compares with the latest weight, Progress with the trend (S4, logged).

## Exploratory notes
- "Confirm" for a past imported outlier is done by typing that weight today (no per-day editor yet) —
  copy now says exactly that.

## Recommendation
**Ship v0.4.0** to owner testing: release gate met (CI green, F08 six shapes covered, 0 open S1/S2,
data-safety suite green, owner script written).
