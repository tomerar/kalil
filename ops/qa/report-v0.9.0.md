# QA report — v0.9.0 (002 Phase 14: bento Today, capture, continuity)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.

## Scope
US-D3 (bento Today, fixed anchors), US-D4 (capture FAB menu, Review v2), US-D5 (shared elements,
fade-through, predictive back), T212–T221. New flows **F15** and **F16** in six shapes; F01–F14 re-run.

## Coverage (`android/scripts/qa_coverage.py --check`)
**156 / 156 cases (100 %)** of built flows (F01–F16); F17–F19 (Phases 15–16) planned.

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery |
|---|---|---|---|---|---|---|
| F15 | G1 personas → hero/spotlight/order · G2 anchors same bounds | B1 empty tiles | M1 no re-layout while visible | E1 one column ≥ 1.5 · E2 occlusion | I1 same state → same layout | R1 back to Normal |
| F16 | G1 six ways to log · G2 one CONFIRM | B1 failed analysis: Confirm disabled, manual path | M1 scroll to the new entry | E1 10 taps → 10 logs, 10 ticks · E2 cancelled back | I1 process death on Review | — |

## Performance (owner action)
Macrobenchmark + Baseline Profile module ready (`:benchmark`); numbers come from the phone
(`ops/manual-tests.md` › v0.9.0 performance). SC-D2/SC-D3 are confirmed only after that run.

## Bugs found while building
- Anchors moved when the hero changed (ring vs fasting) or NextActionCard disappeared → fixed hero height,
  NextActionCard always present (F15 G2).
**Open S1/S2: 0.**

## Known issues
- Claude note spotlight and Claude card → detail transition wait for a Claude detail screen (Phase 16).
- Sheet scrim dims without blur (M3 1.4 has no blur API; spec allows "blur only when supported").

## Recommendation
**Ship v0.9.0** to owner testing; run the performance script once on the phone.
