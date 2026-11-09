# Tasks: Logging like the best apps (004) → v1.4.0 (one release, owner 2026-11-09)

**Input**: [spec.md](./spec.md), [research.md](./research.md), [gaps.md](./gaps.md).
**Precondition**: 003 Phase 20 released (v1.3.0). Spec approved 2026-11-09. Internal ✅ checkpoints at T409 and T417 (no release); one release at T419.
**Method**: kalil-task (🧪 = test first in `:core`), kalil-screen, kalil-migration, kalil-qa (seven shapes,
real touches, per-keystroke typing, Hebrew, tap budgets), kalil-checkpoint, kalil-release (local release
while Actions is unavailable, `ops/local-release.md`). IDs in brackets = gaps.md.

## Phase 21 — Edit, delete, repeat

- [ ] T401 🧪 `:core` PortionMath.scale (grams/portion/multiplier), LogicalDay re-stamp on time/day change, CopyPlan rules [L2, L3, L4]
- [ ] T402 🧪 FoodRepository: update, move, copy (new ids, re-stamped), duplicate, softDeleteMany/restoreMany; batch Undo events [L4, L10, L12]
- [ ] T403 Edit sheet (US-L1): amount keypad pre-selected + ×½/×2, unit, meal (incl. "אחר"), time & day, note, Duplicate, Delete; live rescale; Undo for the edit [L2, L3, L12, L14]
- [ ] T404 Delete any way (US-L2): keep full swipe (verify RTL physically), Delete in sheet, long-press menu; one-time hint [P8, FR-L05, FR-L11]
- [ ] T405 Selection mode (FR-L04): long-press, contextual top bar, meal-header select, Select all, bottom bar Move/Copy/Delete/Save as meal, Back exits, TalkBack actions [L10]
- [ ] T406 Move/Copy targets: meal, Today, Tomorrow, multi-date picker; "כמו אתמול" chip and "+" on every meal card [L4, L5]
- [ ] T407 Re-log amount step + "+" quick-log (last amount per food) + quick calories in the add sheet; barcode slot picker [L1, L5]
- [ ] T408 Past days: barcode and Claude import target the selected day [L9 part]
- [ ] T409 QA F23 + F24 in seven shapes with tap budgets; ✅ internal checkpoint (no release)

## Phase 22 — My foods, drinks, smart reminders

- [ ] T410 Migration 2 → 3 (additive): food_item.qty/unit, library_food.basis/servingsJson/archivedAt/totalGrams, water_entry.drink/foodEntryId, food_entry.claudeRef; MigrationTest; backup optional fields + fixtures; exporter (skill kalil-migration) [L8, L11]
- [ ] T411 🧪 `:core` FoodDefinition math: per 100 g ↔ per portion, named portions, recipe share by grams [L6, L13]
- [ ] T412 My foods screen (filters מועדפים/שלי/ארוחות/מתכונים) + create/edit form (label order, per 100 g default, portions), rename, favorite, Duplicate & edit, archive; manual items can be saved [L6]
- [ ] T413 Barcode miss → "צור מהתווית" pre-filled; Claude import keeps qty/unit [L6, L8]
- [ ] T414a 🧪 `:core` DrinkCatalog (types, 100 % toward goal, kcal/macros per 100 ml) + FluidPace + MealTimeLearner [US-L7, US-L9]
- [ ] T414 Drinks (US-L7): "שתייה" with editable cups, "+ אחרון", "אחר…", "−", drink types, caloric drinks auto-log linked food (edit/delete follow), timeline edit/swipe/undo, past days, goal in "היום שלי", notification + widget usual cups with "נשמר · בטל" [L7, L11]
- [ ] T418 Smart reminders (US-L9): pace-based drink reminders, meal-time learning with "להזיז?" suggestion, notification actions (usual cup, כמו אתמול, צלם ב-Claude, snooze, mute today)
- [ ] T420 🧪 Claude meals first-class (US-L10, FR-L13): parser accepts `ref`/`drink`/`ml`; FoodSource.CLAUDE; update-by-ref (default replace, one Undo) and duplicate detection; qty/unit saved and editable; drink items into the drinks diary; imported meals use the edit sheet, move/copy, delete, כמו אתמול, save as My food; fixtures = all examples in skills/kalil-meal/SKILL.md [L15]
- [ ] T415 Recipes: ingredients + total cooked weight, log by grams/share [L13]
- [ ] T416 History: calendar to any past day; Diary tab = day list [L9]
- [ ] T417 QA F25 + F26 + F27 + F05 (Claude import: correction re-share, duplicate, drink block) in seven shapes with tap budgets; migration + backup round trip on an old backup; ✅ internal checkpoint
- [ ] T419 Independent first-time re-audit of all logging, drinks and reminders → 0 S1/S2; ✅ checkpoint + local release **v1.4.0** (APK to the owner); README "How to log" + What's new
