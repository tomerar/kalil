# Builder prompt — 004 Logging like the best apps (v1.4.0)

Paste after v1.3.0 (Phase 20) is released.

```
Pull main. Next: specs/004-logging-power (approved, D-53) → ONE release v1.4.0.
Read first: spec.md (P8 two ways to everything, P9 undo don't ask, P10 tap budgets), research.md
(patterns from MacroFactor/MFP/Cronometer/Yazio/water apps), gaps.md (exact files), tasks.md T401–T419,
plus specs/003-easy-mode/spec.md (P1–P7) and docs/qa-strategy.md.

Work T401 → T419 in order without stopping:
- :core first and test-first (PortionMath, LogicalDay re-stamp, CopyPlan, FoodDefinition, DrinkCatalog,
  FluidPace, MealTimeLearner).
- Migration 2→3 additive only, with MigrationTest and backup round trip on an old backup (kalil-migration).
- UI: one edit sheet; delete by swipe / in sheet / long-press / multi-select / whole meal, always Undo;
  move/copy/duplicate/"כמו אתמול"/copy to dates; amount step + "+" quick-log + quick calories; My foods
  (per 100 g, portions, archive, duplicate & edit, create from label); drinks diary (editable cups, drink
  types, every drink 100% toward the fluid goal, caloric drinks auto-log calories, timeline edit, past
  days, goal setting); smart reminders (pace-based drinks, learned meal times, notification actions).
- Every gesture has a visible alternative + one-time hint; verify swipe direction in Hebrew RTL.
- QA: F23–F27 in seven shapes with tap budgets measured; real touches; per-keystroke typing; Hebrew.
  Internal checkpoints at T409 and T417; T419 = independent first-time re-audit (fresh subagent) → 0 S1/S2.
- Release v1.4.0 locally (ops/local-release.md, next run number) and send me kalil-beta.apk here with a
  short Hebrew "what's new" (max 8 bullets) and a 10-minute check list.
Don't stop to ask; log assumptions in ops/questions.md. Never touch the alpha key or the .beta app id.
```
