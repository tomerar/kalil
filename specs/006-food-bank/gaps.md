# Gaps: Kalil 1.4.4 vs "a food bank that suggests and learns" (006)

This is a read-only audit of `main` @ 5f0a69b (v1.4.4), done on 2026-11-30 from the code. Paths are under
`android/app/src/main/kotlin/app/kalil/` unless they say otherwise. Severity: S1 blocks daily use · S2 friction he notices
every day · S3 polish.

**The goal (owner, 2026-11-30):** he does less work. Kalil already offers suggestions, drawn from a built-in bank of
basic foods and from his own history, and every entry he logs feeds and improves that bank.

## What exists today (short)
- **Personal library** (`library_food`, `data/entity/FoodEntities.kt:77-115`):
  - name, serving grams, kcal and P/C/F, basis (per 100 g or per serving), named portions (`servingsJson`), use
    count, last used, favorite, archived, last quantity and grams;
  - `origin` is LEARNED (from logging) or OWNER (My foods) (`core/.../model/Enums.kt:34-35`).
- **Learning:** a Claude import, a confirm or a re-log calls `learn()` or `markUsed()` inside the log transaction, with
  Undo deltas (`food/LibraryRepository.kt:83-124`; `data/repo/FoodRepository.kt:308-311, 355, 755`).
- **Reuse:**
  - "כמו אתמול" chip on each meal card (1 tap, `ui/today/TodayViewModel.kt:790-812`) and from the meal notification;
  - Move/Copy/Duplicate; saved meals; recipes;
  - re-logging a recent food costs 2 taps from the meal header (`ui/today/TodayScreen.kt:1706-1714`);
  - the amount step pre-fills his usual amount (`food/MyFoods.kt:98-112`).
- **Search:** only his own library, as a substring `LIKE` ranked by use count (`data/dao/Daos.kt:215-219`).
- **Barcode:** Open Food Facts per product, online; the library acts as the cache (`ui/add/BarcodeViewModel.kt:96-133`).
- **Seed data that already exists:**
  - `skills/kalil-meal/SKILL.md:67-93` has a 23-row baseline table (Israeli foods with named portions). Claude uses
    it; the app does not.
  - `core/.../food/DrinkCatalog.kt` is a code-embedded catalog precedent.
- **Generation precedent:** the instructions asset is generated at build time from one repo file. That means a buildSrc
  generator, a golden test and per-variant asset wiring (`android/buildSrc/.../ClaudeInstructions.kt`,
  `android/app/build.gradle.kts:182-192`, D-60).

## Gaps

| ID | Gap | Sev | Evidence |
|---|---|---|---|
| B-01 | **No built-in bank.** A new user, or any new food, starts from zero. "תפוח" finds nothing until he has logged an apple once by another route. | S1 (the owner's request) | `Daos.kt:215-219` searches only `library_food`; no bank origin (`Enums.kt:35`) |
| B-02 | **Search is weak.** Unescaped substring `LIKE`, ranked only by use count, limit 50. No prefix or recency ranking, no Hebrew normalisation (final letters, niqqud, spelling), no fuzzy matching. `aliasesJson` is never written, so English names and synonyms don't match. | S2 | `Daos.kt:215-219`; `aliasesJson` is never written (only read at `Daos.kt:217`) |
| B-03 | **Suggestions ignore the time of day and the meal.** Favorites and recents are ordered by recency and count only. The only slot-aware choice is the meal notification's `favoriteFor`, and it only considers starred foods. | S2 | `Daos.kt:203-213`; `notify/MealQuickLog.kt:35-46`; `core/.../SmartReminders.kt:153-157` |
| B-04 | **No "what you usually eat at this meal".** Recents are single library rows, not combinations. A meal repeats only as yesterday's same slot or as a saved meal. | S2 | `TodayViewModel.kt:790-812`; `LibraryRepository.kt:438-454` |
| B-05 | **Learning loses information and is inconsistent.** | S2 | `LibraryRepository.kt:93-102`; `ui/add/ManualEntryViewModel.kt:148-161`; `FoodRepository.kt:551-561, 672-692, 987-1016`; `claude/ClaudeActions.kt:124` |
| B-06 | **Identity is the exact name.** "פיתה" and "פיתה מלאה" are separate rows, and Claude's `nameEn` is not kept as an alias. | S3 | `LibraryRepository.kt:85-87` |
| B-07 | **Only OWNER foods have named portions.** Learned foods and barcode products get none; OFF `serving_size` is not stored as a portion. The SKILL.md portions are unused. | S2 | `food/barcode/OpenFoodFacts.kt:70-71`; `LibraryRepository.kt:189-206` |
| B-08 | **The Add-food row shows kcal per serving or per 100 g**, not the amount he'll actually log. | S3 | `ui/add/AddFoodScreen.kt:254` |
| B-09 | **No search latency budget**, and no QA flow covers search quality, Hebrew matching or ranking. | S3 | `docs/stack.md:79-83`; `specs/001-mvp-core/qa-flows.md` F04/F24/F25 |
| B-10 | **Two sources of truth would drift.** Claude estimates from the SKILL.md table, and the app would use a separate bank. | S3 | `skills/kalil-meal/SKILL.md:67-93` |

**What "inconsistent" means in B-05:**
- `learn()` overwrites the row with the last logged amount, and stores no basis, portions or last quantity.
- Manual entries never learn.
- Edit-sheet corrections never reach the library, against FR-005 ("corrections … preferred").
- Delete doesn't lower the use count.
- Copies don't count as uses.
- Claude's feed "Accept" learns with no Undo delta.

## Constraints that shape the design
- **Schema 3 is FROZEN** (D-58, `FROZEN_V3_SHA256`, `MigrationTest.kt:272-287`). A new column, table or index means a
  3→4 migration plus a backup-format change, done through `kalil-migration`.
- **Backups:**
  - merge is by row id only; a REPLACE restore clears `library_food` (`backup/BackupSerializer.kt:208, 266`);
  - rows seeded into `library_food` would bloat every backup, disappear on a REPLACE, and duplicate across installs
    unless their ids are stable;
  - a **read-only asset outside Room** needs no backup. Only his use of a bank food (promoted to his own row) has to
    travel, and that already happens.
- **APK budget:** 30 MB (`android/scripts/release_smoke.py`). It is 18.6 MB today, so there are about 11 MB of headroom.
- **Network:** none beyond Open Food Facts and GitHub (`docs/stack.md:87-88`). The bank must work offline.
- **AI numbers** are saved only after the owner confirms them (constitution; CLAUDE.md "Hard rules").
