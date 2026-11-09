# Gaps: Kalil logging today vs. the best apps (004)

Read-only audit of `origin/builder` @ 2bf0dee (v1.3.0 WIP, 2026-11-09). Paths are under
`android/app/src/main/kotlin/app/kalil/` unless stated. Severity: S1 blocks daily use · S2 friction ·
S3 nice to have.

## What exists today (short)
- **Entries**: `food_entry` (time, logical day, slot, source, photo, note, soft delete) + `food_item`
  (name, grams?, kcal, P/C/F, origin, confidence, libraryFoodId). **No quantity/unit** (FoodEntities.kt:16-57).
- **Add**: main sheet (Claude photo, paste from Claude, recent/search, barcode, manual, craving, water,
  weight, workout); Add Food hub (8 favorites, 12 recents, search) — **one tap logs the stored portion
  with no amount step** (AddFoodViewModel.kt:72-78); barcode with grams but no slot picker; manual
  multi-item; Claude import with grams ± scaling (ClaudeMealViewModel.kt:121-170).
- **Edit**: tap row → manual form; slot, name, kcal, g, macros. **Changing grams doesn't rescale kcal/
  macros; time and day can't be edited** (ManualEntryViewModel.kt:158-197).
- **Delete**: swipe end→start with Undo, trash in the edit bar, TalkBack action (EntryRow.kt:70-134).
- **Past days**: ‹ day › switcher, 7 days back; every method falls back to Manual at 12:00, slot OTHER
  (TodayScreen.kt:384-404,1115).
- **Library**: `library_food` (one serving, barcode, isMeal + componentsJson, favorite, useCount, aliases).
  **No "My foods" screen**; `setFavorite` has no caller (LibraryRepository.kt:170).
- **Water**: `water_entry(ml, loggedAt, logicalDay)`; +250 tile; sheet +250/+500 hard-coded, custom
  1–5000 ml, today's list with × and Undo; notification +250/+500; widgets/tile +250 with **no undo**;
  goal 2500 with **no setting** (WaterCard.kt:51-117; ProfileEntities.kt:33).

## Gaps

| ID | Gap | Sev | Files |
|---|---|---|---|
| L1 | Re-logging a recent/favorite skips the amount (no ×½/×2, no grams) | S2 (high) | AddFoodScreen/VM, LibraryRepository.log, core PortionMath |
| L2 | Editing grams doesn't rescale kcal/macros | S2 | ManualEntryScreen/VM, PortionMath |
| L3 | Time and day of a meal can't be edited; Claude's time display-only | S2 | ManualEntry*, ClaudeMeal*, FoodRepository, core LogicalDay/MealTiming |
| L4 | No move / copy / duplicate; no "same as yesterday"; no copy to dates | S2 | FoodRepository (copy, move), EntryRow, MealSlotSection, Today* |
| L5 | No "add to this meal" on a slot that already has food; barcode has no slot picker | S2 | MealSlotSection, TodayScreen, BarcodeScreen |
| L6 | No "My foods": create (per 100 g / serving), rename, edit, archive, unfavorite; saved meals auto-named; manual items never learned | S2 | new ui/library/*, LibraryRepository, Daos, Routes, KalilApp |
| L7 | Water goal can't be set | S2 | Settings (My day / Reminders), ProfileRepository |
| L8 | Units lost: Claude's qty/unit dropped; one serving per food | S2/S3 | FoodEntities (migration), ReviewProposalVM, ClaudeMealVM, EntryRow |
| L9 | Barcode/Claude unreachable for past days; history only 7 days; Diary stub | S3 | TodayScreen, ClaudeMealVM, DiaryScreen |
| L10 | No multi-select, bulk delete, delete whole meal | S3 → **S2 (owner asked)** | TodayScreen, EntryRow, FoodRepository (batch + batch undo), UndoEvents |
| L11 | Water: cups not configurable; no drink types; can't edit amount/time; no past days; no undo after widget/tile/notification | S3 → **S2 (owner asked)** | WaterCard, ReminderScheduler, widgets, BodyRepositories, BodyEntities (migration), SettingsStore |
| L12 | Edits can't be undone; undo is one level | S3 | UndoEvents, ManualEntryVM |
| L13 | Recipes (ingredients + yield) | S3 | LibraryRepository (componentsJson), new UI |
| L14 | Edit slot chips hide OTHER | S3 | AddFoodScreen SlotChips |
| L15 | Claude imports saved as `TEXT`, no `ref`: a corrected re-share creates a duplicate meal; qty/unit dropped on save; drinks in a block don't reach water | S2 | core ClaudeMealParser, ClaudeMealViewModel, FoodRepository, Enums.FoodSource, FoodEntities (migration) |

## Data model impact
- **No migration**: L1–L5, L7, L9, L10, L12, L14, L6 basics (`servingGrams = 100` = per 100 g).
  ~~archive = soft delete~~ — corrected by G23: **archive ≠ delete**. `archivedAt` hides a food from recents,
  search and My foods (an "archived" filter restores it; past entries keep their values); `deletedAt` stays the
  tombstone.
- **Room 2 → 3 (additive, defaults, MigrationTest; skill `kalil-migration`)**: `food_item.qty REAL?`,
  `food_item.unit TEXT?` (L8); `library_food.servingsJson TEXT?` (named portions), `library_food.basis
  TEXT?` (`per100g`/`perServing`), `library_food.archivedAt INTEGER?`, `library_food.totalGrams REAL?`
  (recipes); `water_entry.drink TEXT NOT NULL DEFAULT 'water'`, `water_entry.foodEntryId TEXT?` (L11, caloric drinks); `food_entry.claudeRef TEXT?` (L15).
  The final, complete v3 list (G5) is in `specs/001-mvp-core/data-model.md` › Schema v3.
- **Backup**: optional additive fields; ~~`formatVersion` stays 1~~ → `formatVersion` 2 (G1, D-56),
  `schemaVersion` 3; fixtures, RecordMerger and `sync/DataRepoExporter.kt` updated so Claude sees drinks and units.
