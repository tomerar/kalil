# Tasks: merge overlapping logging tools (007) → v1.6.0

**Input**: [spec.md](./spec.md) (FR-M01…M28), [gaps.md](./gaps.md) (O-1…O-12), [research.md](./research.md),
[qa-flows.md](./qa-flows.md), the Goldfish review `docs/reviews/2026-11-30_007-goldfish.md`. The `## Amendments` block
at the end is **binding** and wins over the spec.

**Rules** (as in 006)
- **Schema 3 stays frozen** (D-58): no Migration, column, table or index. `FROZEN_V3_SHA256` stays green. New DAO
  `@Query`s are allowed. New keys are device-only. Backup goldens stay byte-identical.
- Pure logic lives in `:core`, test-first. **Regression-first:** every behaviour fix has a test that fails on 1.5.0
  first. Log the test name and its red and green lines in `ops/build-log.md` under "## v1.6.0 (007)".
- UI follows P1–P11 and `kalil-screen`: he/en, 200 %, TalkBack, 48 dp targets, „…“ quotes. `CopyLintTest` stays green.
- **No function is lost** (SC-M1): before deleting any UI, its job must have a test in its new place.
- One task, one commit, with the task id in the message. Subjects end with `[skip ci]`. Gates run locally.

**Order**: T520 → T521 → T522 → T523 → T524 → T525 → T526 → T527 → T528 → T529 → T530 → T531 → T532.

## Phase 28 — v1.6.0

### A. Data safety first
- [ ] **T520 [S1] One save writer; O-3 fix (FR-M11, FR-M12 data, FR-M13, D-69).**
  - First, a regression test that is red on 1.5.0: manual „שמור כמועדף“ named like a promoted bank food (or a LEARNED
    or product row) overwrites that row's values, basis and origin.
  - Then: one writer `LibraryWrites.saveOwner(name, parts, mode)`, where `mode` is NEW or UPDATE(id).
    - A clash check returns the live row with the same normalised name, if any.
    - UPDATE is allowed only for OWNER rows; otherwise the call fails safe.
    - "Save as new" picks the first free " (n)" suffix.
  - `favorite()` is removed. Its callers (manual entry, selection „שמור כארוחה“) move to the new writer.
  - ★ stays `favorite=true` (pin).
  - Tests: every origin × NEW/UPDATE; suffix numbering; an archived clash is not a clash; Undo restores the prior row.

### B. Shared components
- [ ] **T521 [S2] `MealPicker` (FR-M22, FR-M23).**
  - One composable: a row of 4 FilterChips, an optional „אחר“, and a preselected meal from `DayClock`/the "+" source.
  - A compact form „לארוחת X ▾“ opens the picker in a small sheet.
  - It replaces SlotChips in Add food, the amount step, manual entry, barcode, MyFoodEdit, the edit sheet, review and
    move/copy.
  - The amount step reached from Add food or My foods shows the compact form only.
  - „לפי השעה“ (`slot_auto`) is retired from the UI. The resolved meal is always explicit.
  - Tests: preselection by time; "+" source wins; compact form changes the meal; 200 % wraps to 2 rows at most without
    clipping.
- [ ] **T522 [S1] `ItemEditor` with name autocomplete (FR-M01…M04, FR-M26).**
  - The shared editor replaces ManualItemCard, Review's ItemEditDialog and recipe PartCard. Barcode's per-100 g form
    stays in T528.
  - The name field queries a shared `FoodSuggest` built on `FoodSearch` (006). It runs off the main thread and keeps
    one index per library emission. It returns ≤ 5 rows, his first.
  - Picking a suggestion fills the usual amount and values, sets a `pick` link (library id, or bank id for promotion on
    save/log through the 006 path), shows portion chips and a source line.
  - Editing a number keeps the link for identity, but the entry stores the edited values (A-14: the library is not
    rewritten).
  - Clearing the name clears the link.
  - Tests: suggestion order; pick fills values; edit-after-pick; clear; Hebrew normalisation (shared with 006); typed
    one character at a time (lesson 1.0.1).

### C. Screens
- [ ] **T523 [S1] Manual entry (FR-M09, FR-M12 UI, FR-M14, FR-M06).**
  - Uses ItemEditor and MealPicker.
  - kcal-only items are valid; an empty name becomes „קלוריות מהירות“.
  - The checkbox „גם לשמור לאוכל שלי“ goes through T520's writer, with the clash dialog (update offered only for
    OWNER).
  - The Claude problem screen's „הזנה ידנית“ passes the meal and day.
  - A picked bank food is promoted on save, as in Add food.
  - Tests: pick → log; kcal-only; clash dialog both ways; the problem-screen route.
- [ ] **T524 [S1] Add food (FR-M05, FR-M07, FR-M08, FR-M10, FR-M20, FR-M21).**
  - A number-only query shows the row „רשום N קק״ל“. The bounds are 1–5000; Hebrew and Latin digits; "350 קק״ל"
    counts as a number.
  - Remove QuickKcal.
  - The last row is „לא מצאת? הוסף „q“ ידנית“, which carries the name and meal.
  - The placeholder changes, and a one-time hint is shown.
  - Two sections: „עכשיו בדרך כלל“ and „שלך“ (★ first, then recents, max 10, deduplicated against section 1).
  - While typing, filter chips „הכל · שלי · ארוחות ומתכונים · בסיסי“.
  - Method pills: the Claude split row (T526), barcode, „הזנה ידנית“, „האוכל שלי“.
  - Tests: every row; dedup; filters; tap budgets at 100 and 200 %.
- [ ] **T525 [S2] Save a quick entry (FR-M15).**
  - After a quick-calories log, the snackbar offers „בטל“ and „שמור לאוכל שלי“.
  - „שמור לאוכל שלי“ asks for a name (a dialog with one field), then calls T520's writer.
  - TalkBack: the snackbar stays until dismissed (`showUndo` rules).
  - Test.
- [ ] **T526 [S2] Claude split row (FR-M16…M18).**
  - The component is `ClaudeSplitRow`. It is used in the "+" sheet (replacing two rows) and in Add food.
  - The highlight shows when `lastClaudeOpenAt` ≤ 30 min (DeviceLocalStore, set wherever Kalil opens Claude) and
    `primaryClipDescription` has text. The clip is never read.
  - Tests:
    - with a fake clipboard description and a fake clock, the highlight is on or off;
    - each part is ≥ 48 dp and labelled;
    - in RTL the main part is at start;
    - paste still routes to the 1.3 import.
- [ ] **T527 [S2] One suggestion source (FR-M19).**
  - The craving sheet uses snack usual-now, filtered to kcal ≤ left, and falls back to favorites that fit.
  - The notification's "log X" uses the top usual-now food for its slot, and falls back to the 1.5.0 favorite.
  - Regression tests for both, with a fixture where usual-now and the favorite differ.
- [ ] **T528 [S2] Barcode (FR-M24, FR-M25).**
  - A found product (library or OFF) opens the shared amount step with its source line. A product already in his
    library logs as that row.
  - Not found shows three actions. The barcode is carried to the label form and to manual entry, and is attached when
    saved to My foods. Use the existing barcode field on the row; no schema change.
  - Offline adds „נסה שוב“. Fix the copy of `barcode_offline`.
  - Tests per state.
- [ ] **T529 [S2] Review and edit sheet use ItemEditor (FR-M27).**
  - Picking a suggestion swaps the item, with values for the current amount and Undo in the editor.
  - Claude values are never saved without confirmation.
  - Tests: swap; undo; confirm writes the swapped values; the A-1 learn guard holds.
- [ ] **T530 [S3] Names (FR-M28).**
  - Apply the table to the he and en strings.
  - `CopyLintTest` bans the old variants: „המאכלים שלך“, „ידני“ as a button, „הוספה ידנית“, „מתחשק לך לנשנש“, „בא לך
    לנשנש“, „מהאחרונים / חיפוש“.
  - Update the What's new text for 1.6.0 (4 items).

### D. QA and release
- [ ] **T531 [S1] QA F37–F40 and the gate.**
  - Seven shapes; `qa_coverage.py` reads 007's flows, with 0 missing.
  - Screenshots, re-recorded only where the UI changed, with the Hebrew PNGs read at native size.
  - SC-M1 function table → tests: a test-name list in `ops/qa/report-v1.6.0.md`.
  - The full local gate.
- [ ] **T532 [S1] Release (architect).**
  - A fresh-context review, then fixes.
  - The EGM drift report.
  - Version 1.6.0, CHANGELOG, README, `local-release` with run **110**, CLAUDE.md state.
  - Beta build, smoke, badging.
  - A PR with `[skip ci]`, merge, publish on `downloads`, the APK to the owner.

## Amendments
(Added after the Goldfish review. Binding.)
