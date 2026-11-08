# QA report — v0.8.0 (002 Phase 13: tokens, haptics, themes)

Date 2026-11-08 · Method `docs/qa-strategy.md` · Skill `kalil-qa` · Builder session.

## Scope
002 US-D1 (motion, shape, haptics) and US-D2 (themes): T201–T211. New flow **F14** in six shapes;
F01–F13 re-run as the regression baseline (whole suite + screenshots incl. the four new themes).

## Coverage (`android/scripts/qa_coverage.py --check`)
**141 / 141 cases (100 %)** of built flows (F01–F14); F15–F19 (Phases 14–16) listed as planned.

| F14 | Case | Test |
|---|---|---|
| Good | G1 every theme renders Today (light/dark, he) · G2 data vs primary ΔE ≥ 12 · G3 AA text in 30 schemes | ShellScreenshotTest, ThemeQualityTest |
| Bad | B1 unknown appearance values → Kalil/System | SettingsStoreTest |
| Mixed | M1 theme changes with a sheet open: re-themes, input kept | F14ThemesFlowTest |
| Edge | E1 contrast override vs phone · E2 animator 0 / in-app reduce motion | F14ThemesFlowTest, KalilMotionTest |
| Interruption | I1 theme saved before the reveal (process death keeps it) | F14ThemesFlowTest |
| Recovery | R1 restore brings the appearance back | F14ThemesFlowTest |

Plus: occlusion check (no text under the capture FAB on Today, en/he × 100/200 %), haptic fallback
table and rate limit, motion-token values, confirm morph returns once.

## Bugs found while building
- A theme chosen during the reveal could be lost on process death → saved before the animation (I1).
- Theme swatch labels weren't part of the tap target (TalkBack + touch) → swatch + name are one item.
- Ocean seed failed data-vs-primary in dark (ΔE 11.4) → seed adjusted (spec: never the data colors).
**Open S1/S2: 0.**

## Known issues / questions
- Seven data-color pairs from design-system v2 §B measure ΔE 7.9–11.9 (tracked, never share a chart) —
  architect question in `ops/questions.md`.
- Theme reveal is a color wipe over the switched UI (the app is composed once), not a two-theme reveal.

## Recommendation
**Ship v0.8.0** — 100 % coverage of built flows, 0 open S1/S2, every scheme passes contrast.
