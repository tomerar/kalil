# Builder prompt — 004 Logging like the best apps (v1.4.0)

Paste after v1.3.0 (003 Phase 20: Claude skill import, Gemini removed) is released.

```
Pull main. v1.3.0 is done; next is specs/004-logging-power (approved, D-53) → ONE release v1.4.0.

Read first: specs/004-logging-power/spec.md (P8 two ways to everything, P9 undo don't ask, P10 tap
budgets, US-L1…L10), research.md, gaps.md (exact files, incl. L15), tasks.md T401–T420;
specs/001-mvp-core/contracts/claude-meal-share.md (updated: optional ref, drink, ml + "Kalil behaviour");
skills/kalil-meal/SKILL.md (the skill the owner uses now — its examples are your fixtures);
specs/003-easy-mode/spec.md (P1–P7); docs/qa-strategy.md.

Work T401 → T420 in order without stopping:
- :core first, test-first: PortionMath, LogicalDay re-stamp, CopyPlan, FoodDefinition, DrinkCatalog,
  FluidPace, MealTimeLearner, ClaudeMealParser additions (ref/drink/ml).
- Migration 2→3 additive only (incl. food_entry.claudeRef, food_item.qty/unit, water_entry.drink/
  foodEntryId, library_food fields) with MigrationTest and a backup round trip on an old backup.
- Claude meals are first-class: imported meals use the same edit sheet, move/copy/duplicate, delete,
  "כמו אתמול", save as My food; a re-share with the same ref UPDATES the meal (one Undo); identical
  re-share is detected; qty/unit kept and editable; drink items also go to the drinks diary.
- One edit sheet; delete by swipe / in sheet / long-press / multi-select / whole meal, always Undo;
  move/copy/copy to dates; amount step + "+" quick-log + quick calories; My foods (per 100 g, portions,
  archive, duplicate & edit, create from label); drinks diary (editable cups, types, every drink 100%
  toward the fluid goal, caloric drinks log calories, timeline edit, past days, goal); smart reminders
  (pace-based drinks, learned meal times, notification actions incl. "כמו אתמול" and "צלם ב-Claude").
- Every gesture has a visible alternative and a one-time hint; verify swipe direction in Hebrew RTL.
- QA: F23–F27 and F05 (Claude import) in seven shapes, tap budgets measured, real touches,
  per-keystroke typing, Hebrew. Internal checkpoints at T409 and T417; T419 = independent first-time
  re-audit by a fresh subagent → 0 S1/S2.
- Release v1.4.0 locally (ops/local-release.md, next run number). Send me kalil-beta.apk here with a short
  Hebrew what's-new (max 8 bullets) and a 10-minute check that includes: import a Claude meal, correct it
  in Claude and share again (must update, not duplicate), edit it, move it, delete several items at once.
Don't stop to ask; log assumptions in ops/questions.md. Never touch the alpha key or the .beta app id.
```
