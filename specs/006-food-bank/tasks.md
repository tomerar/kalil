# Tasks: food bank and smart reuse (006) → v1.5.0

**Input**: [spec.md](./spec.md), [research.md](./research.md), [gaps.md](./gaps.md), [qa-flows.md](./qa-flows.md),
[Goldfish review](../../docs/reviews/2026-11-30_006-goldfish.md). The `## Amendments` block at the end is **binding**
and wins over the spec text.

**Rules** (as in 004/005)
- **Schema 3 stays frozen** (D-58): no `Migration`, no column, table or index; `FROZEN_V3_SHA256` stays green. A new DAO
  `@Query` is allowed, because it doesn't change the Room identity hash. New keys are device-only. Backup goldens stay
  byte-identical.
- Pure logic goes in `:core`, test-first. **Regression-first:** every fix has a test that fails on 1.4.4 first; log it
  in `ops/build-log.md` (test name, red line, green line).
- UI follows Easy Mode P1–P10 and `kalil-screen`: he/en, 200 %, TalkBack, "קליל", „…“; `CopyLintTest` stays green.
- One task = one commit, with the task id in the message. Commit subjects end with `[skip ci]`; builds and gates run
  locally (owner 2026-11-30: save GitHub Actions minutes).

**Order** T500 → T501 → T502 → T503 → T504 → T505 → T506 → T507 → T508 → T509 → T510 → T511.

## Phase 27 — v1.5.0

### A. The bank
- [x] **T500 [S1] Bank data and generator** — done: en portions (`UNIT_EN`), fibre, `cold_rank`, A-18 as an error,
  `ids.txt`/`deny.txt`; buildSrc `generateFoodBank` → `food-bank.json` (82 KB); `:core` `BankFood`/`BankCsv`. Owner
  approval of `REVIEW.md` is open (ops/questions.md). (FR-B01–B03, A-16, A-17, A-18, A-5, A-23).
  - The maintenance script `scripts/food_bank/build_bank.py` turns `data/food-bank/picks.csv` into `bank.csv` and
    `REVIEW.md`. Its cache dir is gitignored.
  - The buildSrc generator `generateFoodBank` parses `bank.csv` (RFC 4180, UTF-8) into one compact asset.
  - It validates:
    - the A-18 tolerance and density;
    - he and en for every name and portion;
    - unique and append-only ids, checked against `data/food-bank/ids.txt`;
    - the brand deny-list (`data/food-bank/deny.txt`);
    - size limits.
  - Tests are invariant/golden.
  - `:core` gets the same CSV parser and a `BankFood` model, and its tests read `bank.csv` through a system property.
  - Owner review: `REVIEW.md` is sent to him, and the approval date goes into the spec's Clarifications.

### B. Logic (`:core`, test-first)
- [x] **T501 [S1] `FoodSearch`** — done: `:core` `FoodSearch`/`FoodSearchText`; 40 SC-B1 queries top 3; 4.6 ms median.
  (FR-B04, A-6, A-7, A-5, A-25).
  - Normalisation:
    - strip niqqud;
    - fold ״ ׳ ' " and the backtick;
    - map final letters to their regular forms;
    - drop ו/י inside a word before the last letter;
    - collapse spaces and hyphens;
    - case-fold Latin.
  - Levels: whole word > word prefix > substring.
  - Within a level: favorite, then use count with a 14-day decay, then name; his rows come before bank rows.
  - Groups: yours (unlimited), then bank (at most 8, plus "more").
  - Deduplication by link or normalised name, archived rows included (A-4). `bank:` tokens are never matched.
  - Archived rows are excluded from the results.
  - A benchmark: warm up, then the median of 20 runs, ≤ 100 ms (×3 on CI).
- [x] **T502 [S1] `UsualNow`** — done: `:core` `UsualNow` (score, A-8 counting, 0.25, top 6, cold-start fill).
  (FR-B05, A-8, A-9, A-3, Q-2).
  - Score: `closeness = max(slotMatch ? 0.5 : 0, linear(1 at ≤ 90 min → 0 at 180 min))` × a recency half-life of 14
    days, using local wall time from `tzOffsetMin`.
  - Counting:
    - one hit per entry and food;
    - copies count at their source's hour;
    - planned and back-filled entries count for frequency only (0.5 when the slot matches);
    - Sick/Break days are excluded.
  - Shown when the score is ≥ 0.25; top 6; dismissed foods are excluded.
  - Cold start: with fewer than 7 logging days, fill from the bank's `coldRank` for the slot.

### C. Data (app, no schema change)
- [x] **T503 [S1] Promotion and learning** — done: A-1 regression red on 1.4.4 → green; `promote`, `LogRequest.promote`,
  `NewItem.nameEn`, item ← row id, DAO `usualSince`/`lastUnits`. (FR-B07, FR-B08, A-1, A-2, A-3, A-4, A-14).
  - `learn()` never rewrites a row that has a `basis` or a bank link; it only calls `markUsed`. This is a regression
    test first: it must fail on 1.4.4.
  - `learn()` writes the library row id back onto its item.
  - `LibraryWrites.promote(bank)` returns a `LibraryDelta`. Its id is `UUID.nameUUIDFromBytes("bank:<id>")`. It
    revives a tombstone and unarchives an archived row.
  - Promotion is a `LogRequest.promote` inside `FoodRepository.log`, and Undo tombstones the row.
  - New `NewItem.nameEn`, kept as an alias.
  - A new DAO `@Query` returns items joined with entry times since a date.
  - Tests:
    - two backups that both promoted the same food merge into one row;
    - Undo, then logging again;
    - archived, then bank;
    - a language switch after promotion.

### D. UI
- [x] **T504 [S2] Add food** — done: `FoodPick`, A-12 order, „שלך“/„בסיסי“ + „עוד“, usual amounts (batch), ⋮ „אל תציע“
  + Undo; taps 3 (bank) / 2 (usual) at 100 and 200 %; screenshots `add_food*`. (FR-B04, FR-B05, FR-B09, FR-B10, A-2, A-10, A-12, A-15, A-27).
  - Results are `FoodPick { Library | Bank }`.
  - Order: slot chips, search, usual now, favorites, recents (minus the ones shown in usual now), quick kcal,
    methods.
  - Group headings: "שלך" / "Yours" and "בסיסי" / "Basics".
  - The amount step runs on a transient definition for a bank food; only logging promotes it.
  - Rows show the usual amount and its kcal, using one batch last-unit query.
  - ⋮ "אל תציע" with Undo.
  - Screenshots in he/en × light/dark × 100/200 %.
- [x] **T505 [S2] Repeat yesterday's meal** (FR-B06, A-13). It is row 1 of usual now; yesterday only; it reuses
  `sameAsYesterday` with action id `usual-repeat:<showingId>:<slot>`. Undo. — done: `repeatYesterday` + `copyOnce`, 2 taps.
- [x] **T506 [S2] Usual now on Today** (done: `TodayRules.usualChips`, chips after „כמו אתמול“, 1 tap, resume-only) (FR-B13, A-11).
  - Up to 3 chips in the meal footer FlowRow, after "כמו אתמול".
  - Only for the slot in state NOW, and only when `dayOffset == 0`.
  - Never shown:
    - on SNACK while the craving chip shows;
    - during a fast or cut-off;
    - in selection mode;
    - on Sick/Break days.
  - Recompute only on resume. Undo. ⋮ or a TalkBack action dismisses.
- [x] **T507 [S2] My foods and the ingredient picker use `FoodSearch`** (done: picker by value, edit in place,
  „הערכים שלך“, „הצע שוב“, Settings list, DAO search retired) (A-6, A-10, A-15, A-24).
  - The ingredient picker can add bank foods by value, with no promotion.
  - Editing a promoted food goes through `ownerFood`: it becomes OWNER, keeps its link, and its source label becomes
    "הערכים שלך".
  - ⋮ "הצע שוב" undoes a dismissal; Settings lists the dismissed foods.
  - The DAO `search` is retired.
- [x] **T508 [S2] Manual entry learns** (done: `learn = !saveAsFavorite`; red on 1.4.4 → green) (FR-B08, A-14). Only `ManualEntryViewModel` sets `learn=true`; quick calories
  never learn; saving as a favorite skips the learn (no double count). Edit-sheet corrections stay out of scope, logged
  in `ops/questions.md`.
- [x] **T509 [S3] Source and credit** (done: source line in the amount step and the form; About › „נתוני מזון“) (FR-B11, A-22, A-24). A bank food's detail shows its source. Settings › מתקדם ›
  About lists the National Nutrition Database (Ministry of Health, data.gov.il) and USDA FoodData Central.

### E. QA and release
- [x] **T510 [S2] QA** (done: 449/449, taps 3/2/1/2 at 100 and 200 %, gate green, `ops/qa/report-v1.5.0.md`) (A-19). F34–F36 in the seven shapes; `ops/qa/coverage.md`; `ops/qa/report-v1.5.0.md`. The tap
  budgets count from the meal header "+", with typing excluded, and are also checked at 200 %.
- [ ] **T511 [S2] Release 1.5.0.**
  - A fresh-context review after the last fix round.
  - The EGM drift report and a ponytail pass.
  - The `kalil-checkpoint` gate, run fresh.
  - Version 1.5.0, CHANGELOG (known limit A-26), README, build log.
  - A local release, run 109.
  - The APK on the `downloads` branch and sent to the owner as a file.

## Amendments
*Binding. Source: the Goldfish review of 2026-11-30 (`docs/reviews/2026-11-30_006-goldfish.md`, #1–#27).*

### Blockers
- **A-1 (🔴 #1)** `learn()` never rewrites a row with a non-null `basis` or a `bank:` link (nor an OWNER row); it only
  calls `markUsed` and remembers the grams. Regression test: promote "תפוח", then import "תפוח" 150 g from Claude; the
  per-100 g values are unchanged, and "+" logs the bank portion.
- **A-2 (🔴 #2)** `LibraryWrites.promote(bank): LibraryDelta` runs inside `FoodRepository.log` through
  `LogRequest.promote`, and its delta joins `libraryDeltas` (Undo tombstones it). Results and suggestions are a sealed
  `FoodPick { Library(entity) | Bank(food) }`. The amount step runs on a transient definition; only logging promotes.
  The "like `product()`" comparison is struck.
- **A-3 (🔴 #3)** The identity for "usual now" is the library row. Use `libraryFoodId`; otherwise, the live,
  non-archived row that `learn()`'s name rule resolves to; items with no row are skipped. From now on `learn()` writes
  the row id back onto its item (an existing column). Count at most one hit per entry and food; a saved meal counts as
  one food. One new `@Query` joins items and entries since a date.

### Major
- **A-4** The promoted id is `UUID.nameUUIDFromBytes("bank:<id>")`. Promoting again revives a tombstone or unarchives
  the row. Deduplication treats an archived linked row as linked. Test: two backups that both promoted the same food
  merge into one row.
- **A-5** No search path ever matches `bank:` tokens. Bank ids are append-only and never reused (`ids.txt`, checked by
  the generator). A bank rename never touches his row.
- **A-6** One `FoodSearch` is used by Add food, My foods and the ingredient picker; the picker copies bank foods by
  value. It normalises once per row, runs on `Dispatchers.Default`, and excludes archived rows. Within a level: favorite
  → use count with a 14-day decay → name. DAO `search` is retired.
- **A-7** Normalisation also folds the ASCII `'` `"` and the backtick, and drops ו/י inside a word before the last
  letter. Aliases carry the other spellings. Every SC-B1 query names the variant it tests. "Spelling differences don't
  matter" is removed from US-B1.
- **A-8** A copy counts for frequency at its source's hour. Planned and back-filled entries count for frequency only
  (closeness 0.5 if the slot matches). Sick/Break days are excluded. Local wall time comes from `tzOffsetMin`, following
  `MealTimeLearner`'s rules.
- **A-9** `closeness = max(slotMatch ? 0.5 : 0, linear(1 at ≤ 90 min → 0 at 180 min))`. The minimum score to show is
  0.25. A logging day is a logical day with at least one counted entry. The slot is the Add-food chip when set;
  otherwise, the window of now.
- **A-10** A dismissal lasts until he restores it: ⋮ "הצע שוב" in My foods, or the Settings list. Logging the food
  doesn't clear it. It is keyed by the library id or the bank id and lives in `DeviceLocalStore`; losing it on a
  reinstall is a documented known limit. Dismiss through ⋮ on the Add-food row, or ⋮ / a TalkBack action on a Today
  chip.
- **A-11** The Today chips go in the existing footer FlowRow, after "כמו אתמול", only for the slot in state NOW and
  only when `dayOffset == 0`. Never on SNACK while the craving chip shows, never during a fast or cut-off, never in
  selection mode or Sick/Break. Recompute on resume only.
- **A-12** Add food order: slot chips → search → usual now → favorites → recents (minus usual) → quick kcal →
  methods. The SC-B3 count also runs at 200 % with no scrolling.
- **A-13** Yesterday only. Reuse `sameAsYesterday`. The action id is `usual-repeat:<showingId>:<slot>`; it is row 1
  and counts toward the 6.
- **A-14** Only `ManualEntryViewModel` sets `learn=true`; quick calories never learn. Saving as a favorite skips the
  learn. Add `NewItem.nameEn` and keep it as an alias. Edit-sheet corrections are out of scope (logged).
- **A-15** The search group heading is a new string, "שלך" / "Yours". Editing a promoted food is in place via
  `ownerFood`: it becomes OWNER and keeps its link; there is no copy.
- **A-16** Every portion has he and en names. The promoted name is in the app's language at that moment, and the other
  language goes into aliases. The generator rejects a row without both languages.
- **A-17** buildSrc parses the CSV into one compact asset. `:core` tests read `data/food-bank/bank.csv` through a
  system property, with the same parser kept in `:core`. The asset loads lazily, off the main thread. A CSV outside
  `android/` is accepted as a declared task input.
- **A-18** Add `sourceDate` and `coldRank` (per meal). Tolerance: |kcal − (4P + 4C + 9F)| ≤ max(15 %, 20 kcal), using
  carbs without fiber where the source gives them. The deny-list is `data/food-bank/deny.txt`.
- **A-19** `qa-flows.md` defines F34 (bank and search), F35 (usual now, dismiss, Today) and F36 (promotion, learning,
  backup), each in the seven shapes, with the regression cases named in T503/T504/T506.

### Nits
- **A-20** D-66 and D-67 are recorded. FR-B03's table is `data/food-bank/REVIEW.md`.
- **A-21** FR numbering and "an Undo delta" are fixed in spec.md.
- **A-22** The credit lives at Settings › מתקדם › About.
- **A-23** `scripts/food_bank/.cache/` is gitignored.
- **A-24** An edited promoted food shows "הערכים שלך".
- **A-25** The timing test warms up, takes the median of 20 runs, and allows ×3 on CI.
- **A-26** Claude's SKILL baseline may differ from the bank: a known limit, noted in the CHANGELOG.
- **A-27** One batch query gets the last unit for the listed ids; a row's text and its "+" use the same `usual()`.
- **A-28** (T511 review, 2026-11-30): FR-B01 portions = 1–5 per food, at least one household unit where one exists; the generator enforces 1–5.
