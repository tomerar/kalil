# QA report — v0.7.0 (coach chat & weekly review)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.

## Scope
Flows touched by Phase 10: **F11 Coach chat & weekly review** (US7, FR-060…FR-063); F06 data-repo
sync re-checked (new `summaries/weekly/` file and `memory/food-knowledge.md` pull); F02 merge
restore re-checked (weekly summaries). Whole automated suite re-run (unit, Robolectric, Compose,
screenshots light/dark × en/he × 100/200 %) — green locally; CI hardened against the Robolectric
jar download flake.

## Coverage — F11
| Shape | Cases | Status |
|---|---|---|
| Good | G1 answer with today's numbers + notes in a ≤ 2k context; G2 Sunday 20:00 summary once | ✅ automated + device steps 1, 6 |
| Bad | B1 AI unavailable → numbers without narrative; B2 coach suggests a target → no data change | ✅ automated |
| Mixed | M1 owner data quoted as data, turns alternate (a bad line in notes can't take over) | ✅ automated |
| Edge | E1 huge notes still ≤ 2k tokens; missing data said plainly | ✅ automated |
| Interruption | I1 no key / AI off / rate limit / before setup; I2 missed weeks caught up | ✅ automated |
| Recovery | R1 narrative retried later; weekly file never overwrites Claude's; one summary per week on merge | ✅ automated |
| i18n / theme | coach + weekly card en/he, light/dark | ✅ |
| a11y | speaker announced, answers/errors live, labelled progress | ✅ |
Coverage F11: **100 %** of listed cases (8/8 automated; Sunday notification also on device).

## Bugs
Checkpoint review: 0 HIGH, 5 MEDIUM, 9 LOW — MEDIUM all fixed with tests; LOW fixed except L4/L9
(logged). One more found by the QA pass and fixed with a test: the weekly summary was not due right
after midnight on the logical Sunday. **Open S1/S2: 0.**

## Risks touched
- **R03 AI errors** — every AI failure has a kind message and a way forward; numbers never depend on AI. ✅
- **R09 AI advice** — coach is suggestion-only, rules can't be overridden by repo text, floor stated. ✅
- **R12 secrets** — the Gemini key only in a header; nothing logged or exported. ✅
- **R10 Claude review** — Claude-owned paths are never written (weekly narrative section stays Claude's). ✅

## Known issues (changelog)
- Coach chat isn't kept after leaving the screen (by design for now).

## Recommendation
**Ship v0.7.0** to owner testing: release gate met (F11 six shapes covered, 0 open S1/S2,
data-safety suite green, owner script in `ops/manual-tests.md` › v0.7.0).
