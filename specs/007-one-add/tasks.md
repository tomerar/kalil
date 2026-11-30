# Tasks: merge overlapping logging tools (007) → v1.6.0

**Input**: [spec.md](./spec.md) (FR-M01…M28), [gaps.md](./gaps.md) (O-1…O-12), [research.md](./research.md),
[qa-flows.md](./qa-flows.md), the Goldfish review `docs/reviews/2026-11-30_007-goldfish.md`. The `## Post-build review round (2026-11-30)
- [x] **R1–R13 + drift D7-01…D7-13:** the fresh code review's findings and the EGM drift report's code items, fixed
  test-first (regression tests named by flow id: F37 B3/R2/I2, F38 B3/B4/E3/M2/U2, F39 E3, F40 B3/I2/R2/M3/M4); the
  architect's rulings are in spec.md › Clarifications › 2026-11-30 (post-build review). Report:
  `ops/qa/report-v1.6.0.md` › Review round.

## Amendments` block
at the end is **binding** and wins over the spec.

**Rules** (as in 006)
- **Schema 3 stays frozen** (D-58): no Migration, column, table or index. `FROZEN_V3_SHA256` stays green. New DAO
  `@Query`s are allowed. New keys are device-only. Backup goldens stay byte-identical.
- Pure logic lives in `:core`, test-first. **Regression-first:** every behaviour fix has a test that fails on 1.5.0
  first. Log the test name and its red and green lines in `ops/build-log.md` under "## v1.6.0 (007)".
- UI follows P1–P11 and `kalil-screen`: he/en, 200 %, TalkBack, 48 dp targets, „…“ quotes. `CopyLintTest` stays green.
- **No function is lost** (SC-M1): before deleting any UI, its job must have a test in its new place.
- One task, one commit, with the task id in the message. Subjects end with `[skip ci]`. Gates run locally.

**Order** (A-21): T520 → T521 → T522 → T526 → T523 → T524 → T525 → T527 → T528 → T529 → T530 → T531 → T532.

## Phase 28 — v1.6.0

### A. Data safety first
- [x] **T520 [S1] One save writer; O-3 fix (FR-M11, FR-M12 data, FR-M13, D-69).**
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
- [x] **T521 [S2] `MealPicker` (FR-M22, FR-M23).**
  - One composable: a row of 4 FilterChips, an optional „אחר“, and a preselected meal from `DayClock`/the "+" source.
  - A compact form „לארוחת X ▾“ opens the picker in a small sheet.
  - It replaces SlotChips in Add food, the amount step, manual entry, barcode, MyFoodEdit, the edit sheet and review.
    Move/copy keeps its own target list (D7-10 ruling).
  - The amount step reached from Add food or My foods shows the compact form only.
  - „לפי השעה“ (`slot_auto`) is retired from the UI. The resolved meal is always explicit.
  - Tests: preselection by time; "+" source wins; compact form changes the meal; 200 % wraps to 2 rows at most without
    clipping.
- [x] **T522 [S1] `ItemEditor` with name autocomplete (FR-M01…M04, FR-M26).**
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
- [x] **T523 [S1] Manual entry (FR-M09, FR-M12 UI, FR-M14, FR-M06).**
  - Uses ItemEditor and MealPicker.
  - kcal-only items are valid; an empty name becomes „קלוריות מהירות“.
  - The checkbox „גם לשמור לאוכל שלי“ goes through T520's writer, with the clash dialog (update offered only for
    OWNER).
  - The Claude problem screen's „הזנה ידנית“ passes the meal and day.
  - A picked bank food is promoted on save, as in Add food.
  - Tests: pick → log; kcal-only; clash dialog both ways; the problem-screen route.
- [x] **T524 [S1] Add food (FR-M05, FR-M07, FR-M08, FR-M10, FR-M20, FR-M21).**
  - A number-only query shows the row „רשום N קק״ל“. The bounds are 1…2500 (A-4); ASCII digits only (A-14);
    "350 קק״ל" counts as a number.
  - Remove QuickKcal.
  - The last row is „לא מצאת? הוסף „q“ ידנית“, which carries the name and meal.
  - The placeholder changes, and a one-time hint is shown.
  - Two sections: „עכשיו בדרך כלל“ and „שלך“ (★ first, then recents, max 10, deduplicated against section 1).
  - While typing, filter chips „הכל · שלי · ארוחות ומתכונים · בסיסי“.
  - Method pills: the Claude split row (T526), barcode, „הזנה ידנית“, „האוכל שלי“.
  - Tests: every row; dedup; filters; tap budgets at 100 and 200 %.
- [x] **T525 [S2] Save a quick entry (FR-M15).**
  - After a quick-calories log, the snackbar offers „בטל“ and „שמור לאוכל שלי“.
  - „שמור לאוכל שלי“ asks for a name (a dialog with one field), then calls T520's writer.
  - TalkBack: the snackbar stays until dismissed (`showUndo` rules).
  - Test.
- [x] **T526 [S2] Claude split row (FR-M16…M18).**
  - The component is `ClaudeSplitRow`. It is used in the "+" sheet (replacing two rows) and in Add food.
  - The highlight shows when the newest Snap-loop "opened Claude" event is ≤ 30 min old (A-22; no new
    DeviceLocalStore key) and `primaryClipDescription` has text copied after it. The clip is never read.
  - Tests:
    - with a fake clipboard description and a fake clock, the highlight is on or off;
    - each part is ≥ 48 dp and labelled;
    - in RTL the main part is at start;
    - paste still routes to the 1.3 import.
- [x] **T527 [S2] One suggestion source (FR-M19).**
  - The craving sheet uses snack usual-now, filtered to kcal ≤ left, and falls back to favorites that fit.
  - The notification's "log X" uses the top usual-now food for its slot, and falls back to the 1.5.0 favorite.
  - Regression tests for both, with a fixture where usual-now and the favorite differ.
- [x] **T528 [S2] Barcode (FR-M24, FR-M25).**
  - A found product (library or OFF) opens an amount step like the shared one (its own block, D7-11 ruling) with its
    source line. A product already in his
    library logs as that row.
  - Not found shows three actions. The barcode is carried to the label form and to manual entry, and is attached when
    saved to My foods. Use the existing barcode field on the row; no schema change.
  - Offline adds „נסה שוב“. Fix the copy of `barcode_offline`.
  - Tests per state.
- [x] **T529 [S2] Review and edit sheet use ItemEditor (FR-M27).**
  - Picking a suggestion swaps the item, with values for the current amount and Undo in the editor.
  - Claude values are never saved without confirmation.
  - Tests: swap; undo; confirm writes the swapped values; the A-1 learn guard holds.
- [x] **T530 [S3] Names (FR-M28).**
  - Apply the table to the he and en strings.
  - `CopyLintTest` bans the old variants: „המאכלים שלך“, „ידני“ as a button, „הוספה ידנית“, „מתחשק לך לנשנש“, „בא לך
    לנשנש“, „מהאחרונים / חיפוש“.
  - Update the What's new text for 1.6.0 (4 items).

### D. QA and release
- [x] **T531 [S1] QA F37–F40 and the gate.**
  - Seven shapes; `qa_coverage.py` reads 007's flows, with 0 missing.
  - Screenshots, re-recorded only where the UI changed, with the Hebrew PNGs read at native size.
  - SC-M1 function table → tests: a test-name list in `ops/qa/report-v1.6.0.md`.
  - The full local gate.
- [x] **T532 [S1] Release (architect).**
  - A fresh-context review, then fixes.
  - The EGM drift report.
  - Version 1.6.0, CHANGELOG, README, `local-release` with run **110**, CLAUDE.md state.
  - Beta build, smoke, badging.
  - A PR with `[skip ci]`, merge, publish on `downloads`, the APK to the owner.

## Amendments
Accepted by the architect on 2026-11-30, all of A-1…A-34. Source: [the Goldfish review](../../docs/reviews/2026-11-30_007-goldfish.md),
verdict FAIL before amendments: 4 BLOCKER, 21 MAJOR, 9 NIT. A-26 stands: the owner chose "one row", not an order,
so the 1.5.0 time order is kept. **Binding; these win over spec.md.**

*Source: the Goldfish review of 2026-11-30 (`docs/reviews/2026-11-30_007-goldfish.md`, G7-1…G7-34). The 006
Amendments A-1, A-2, A-3, A-4, A-5, A-6, A-7, A-10, A-14, A-15 and A-16 keep binding, except where these say
otherwise.*

### Blockers
- **A-1 (🔴 G7-1): Update only within the same shape.**
  - „עדכן אותו“ is offered only when the clashing row is OWNER **and** has the same shape as what is being saved:
    - an item over a per-serving, non-meal, non-recipe row with no barcode and no portions;
    - a meal over a meal (`isMeal && totalGrams == null`).
  - For every other row, the dialog offers only „שמור כחדש“ and „ביטול“. That covers LEARNED, bank-linked, product
    or barcode rows, per-100 g rows, rows with portions, and recipes.
  - The update goes through `ownerFood` and keeps the row's id, star, use count, aliases and link.
  - Tests:
    - an OWNER per-100 g food with 2 portions plus a manual item of the same name → no update offered; the row is
      byte-equal after the save;
    - the same for an OWNER recipe and an OWNER barcode row.
- **A-2 (🔴 G7-2): Barcode on not-found.**
  - „הזנה ידנית“ from barcode NOT_FOUND opens manual entry with:
    - one item;
    - the barcode carried in its saved state;
    - „גם לשמור לאוכל שלי“ **on**;
    - the grams field marked as required while the barcode is carried.
  - On Log, the barcode is attached to the saved OWNER row only if grams > 0, and the row is per 100 g, built from
    the item (`FoodBasis.PER_100G`, values × 100 / grams). It is saved through `saveFood`'s rules.
  - With no grams, the save is refused with the marked field (P3), and nothing is written.
  - „צלם את התווית ב-Claude“ only opens Snap with the meal and day hints, and never attaches a barcode. Its subtitle
    says "הברקוד לא יישמר — לשמירה עם ברקוד: צור מהתווית".
  - Test: a rescan after a manual save with 30 g finds the row and logs the correct per-100 g values.
- **A-3 (🔴 G7-3): Offline keeps its form.**
  - OFFLINE keeps the 1.5.0 per-100 g product form below the message, plus „נסה שוב“.
  - The three not-found actions are added **above** the form, not instead of it.
  - `barcode_offline` is not a wrong promise: it stays, or it is reworded only to name the form ("…או מלא את הערכים
    למטה").
  - Gaps' "wrong promise" note is struck.
  - F40 B2 becomes: offline → the message, „נסה שוב“, the form, and the three actions; logging from the form saves
    the product with its barcode, as in 1.5.0.
- **A-4 (🔴 G7-4): Quick-row bounds.**
  - The quick row's bounds are 1…`NutritionValidator.MAX_KCAL_PER_ITEM` (2500). The validator is not changed (it
    also checks Claude blocks).
  - Above the bound, there is no quick row; the „לא מצאת…“ row still shows.
  - F37 B1 uses "0", "2501", "99999", "-5" and "3.5.1".

### Major
- **A-5 (G7-5): kcal-only items in manual entry.**
  - A kcal-only item with an empty name is logged with the localized string `quick_kcal_item`, through the **same**
    item shape as Add food's quick row (MANUAL, grams null, macros 0).
  - It is never learned: `learn` is false for that item; per-item `learn` is a `NewItem` flag, not schema.
  - A named kcal-only item learns like any other manual item.
  - Test: no library row named „קלוריות מהירות“ / "Quick calories" exists after either path.
- **A-6 (G7-6): The pick link.**
  - A picked item carries `NewItem.libraryFoodId` (his row), or a bank id for promotion.
  - `LogRequest.promote` becomes a list of `Promotion` (code only). Each promoted item's `libraryFoodId` is
    `BankFoods.promotedId`.
  - Items that carry a link, or that are promoted, are **never** passed to `learn()`. They get exactly one
    `markUsed` (or one promotion) with their amount. Only unlinked items learn (FR-005).
  - This makes FR-M03 hold for every origin.
  - The link drops when the name text changes from the picked name (normalised compare per A-10), not only when the
    name is cleared.
  - Tests:
    - F37 M1 on a plain LEARNED row: the row keeps 76;
    - two bank foods picked in one manual entry → two promoted rows, use count 1 each;
    - a second log → no duplicate, use count 2.
- **A-7 (G7-7): Amount after a pick.**
  - `ItemForm` gains `pickId`, `bankId`, `qty` and `unit`. They are serialised in the saved state; old forms decode
    with defaults.
  - After a pick, changing the amount (a portion chip or grams) rescales the values from the picked food's
    definition (`MyFoods.item`).
  - Typing a value directly freezes the values: later amount changes scale those values linearly, using the edit
    sheet's CR-17 rule.
  - A source line shows „מתוך: שלך“ or „מקור: …“; it changes to „הערכים שלך“ once he types a value.
- **A-8 (G7-8): Save and log as one action.**
  - Manual entry runs the clash check **before** any write. While the dialog is open, nothing is written (no entry,
    no row). The dialog state is in the SavedStateHandle.
  - On the answer, the log and the save run in **one** `FoodRepository` transaction. The save's `LibraryDelta`
    joins the log's Undo, so one Undo removes the entry and reverts the row.
  - Idempotency: the save is keyed by the entry id (a retry finds `AlreadySaved` and skips the save). The BUG-022
    `observeFavorites` guard is removed.
  - F37 R1 stands: the snackbar save of a quick entry is its own action with its own Undo, „נשמר לאוכל שלי · בטל“.
- **A-9 (G7-9): The one writer.**
  - The one writer is `LibraryWrites.ownerFood` plus `LibraryWrites.clash(name, kind)`. `saveFood`, `saveRecipe`
    and `saveMeal` stay as thin entry points that call it.
  - `favorite()` and `LibraryRepository.saveAsFavorite()` are deleted. The callers are:
    - manual entry (through A-8);
    - selection („שמור לאוכל שלי“, today `TodayViewModel.saveMeal`, which loses its silent same-name update for the
      clash dialog);
    - My foods „חדש“.
  - Architecture test: no other `library_food` writer.
- **A-10 (G7-10): The clash compare.**
  - A clash is a live (`deletedAt == null`), non-archived row whose `NameKey` equals the new name's.
  - `NameKey` is 006's `FoodSearchText` normalisation **without** the ו/י drop: niqqud, quotes and backtick, final
    letters, spaces and hyphens, and Latin case.
  - Rows of every kind clash; A-1 decides what is offered.
  - `learn()`'s `named()` is unchanged, and the difference is documented.
  - F38 E2 tests niqqud, „ם/מ“ and spacing, and also that "גבינה" and "גבנה" do **not** clash.
- **A-11 (G7-11): MealPicker preselection.**
  - The preselected meal is:
    - the meal of the "+" he tapped, otherwise
    - `FoodRepository.slotAt(now)` on today, using his meal windows.
  - When that is OTHER (outside the windows), or the day is earlier and no meal was given, the picker shows a fifth
    chip „אחר“, preselected. That is the 1.5.0 auto result, now visible.
  - The resolved meal is always passed explicitly to the write.
  - F39 E1 adds 16:30 (between windows) → „אחר“, and a back-filled day from the FAB → „אחר“.
- **A-12 (G7-12): One suggestion source, for his rows only where it logs without a choice.**
  - The notification's "log X" uses the top `UsualFood.Mine` for the slot (non-archived, not dismissed). Otherwise it
    uses the 1.5.0 ★ favorite (`favoriteFor`). Bank basics are never offered there.
  - The craving sheet also uses `UsualFood.Mine` only. It filters by the **usual-amount** kcal (`rowKcal(f,
    usual(f))`) ≤ kcal left, then falls back to ★ foods that fit by the same kcal.
  - FR-M13 is reworded: "★ moves a food to the top of „שלך“ and is the notification's fallback".
  - Tests: a fixture with a recipe whose pot is 2000 kcal and whose usual share is 300 kcal; a cold start → no bank
    food in the notification.
- **A-13 (G7-13): Filters in Add food.**
  - The filters are „הכל · שלך · ארוחות ומתכונים · בסיסי“: „שלך“, not „שלי“, because „שלי“ stays My foods' OWNER
    filter (006 A-15).
  - Predicates:
    - שלך = every non-archived library row;
    - ארוחות ומתכונים = `MyFoodFilter.MEALS ∪ RECIPES`;
    - בסיסי = bank only, uncapped (no „עוד“).
  - The filter is kept in the SavedStateHandle with the query, and resets when the screen closes.
- **A-14 (G7-14): The number query.**
  - The quick row shows for `^\s*(\d{1,4})\s*(קק["״]?ל|קלוריות|kcal|cal)?\s*$` (case-insensitive), with only
    ASCII digits 0–9. No decimals, no gematria. "Hebrew digits" is struck.
  - For a number-only query, the last row is „לא מצאת? הזנה ידנית“, which opens manual entry with **kcal**
    prefilled and the name empty, never „הוסף „350“ ידנית“.
- **A-15 (G7-15): Corrected tap-budget table.**
  Counted from Today, typing not counted, the way `T407RelogTest` counts taps.

  | Action | 1.5.0 | 1.6.0 |
  |---|---|---|
  | Quick calories | 2 | 2 |
  | Manual item from a known food | 2 + fields | 4, values filled |
  | Not found → manual form open with the name | 4 + retype | 2 (Log is the 3rd) |
  | Recipe from Add food | 2 | 2 (filter optional: 3) |
  | Barcode not found → manual | — | 1 after the scan |

  The "Why" copy does not claim a speed-up for quick calories; its gain is one place instead of two.
- **A-16 (G7-16): The quick-calories snackbar.**
  - The quick-calories log emits `UndoEvent.Logged` with a `quickKcal = true` marker. This is in memory only.
  - Today shows a custom snackbar for it, with two TextButtons („בטל“, „שמור לאוכל שלי“), each ≥ 48 dp. It uses the
    6 s / TalkBack-indefinite rules of `showUndo`.
  - Every other Undo keeps the M3 one-action snackbar.
- **A-17 (G7-17): ItemEditor is shared UI, not shared state.**
  - `ItemEditor` is one composable: the name autocomplete, amount, kcal, P/C/F and the source line.
  - Each host keeps its own model and maps to and from it:
    - manual `ItemForm`;
    - the edit sheet's `EditItem` (rescale base, CR-17, `storedUnit`, `ml`, PIECE/PORTION);
    - review `ReviewItem` (Claude count, drink);
    - recipe `PartForm`.
  - No host behaviour is removed. The existing tests of each host stay green unchanged.
  - Recipe parts copy picks by value, never promote (006 A-6). MyFoodEdit's ingredient picker becomes the part's
    name autocomplete (one tool, P11), not a second one.
- **A-18 (G7-18): Swaps.**
  - In the Claude review, a swap sets `matchedLibraryId` (his row) or a bank id. Confirm promotes swapped bank
    foods per A-6, and linked items are not learned.
  - In the edit sheet, a swap to his food sets `libraryFoodId`. A swap to a bank food is by value with no link and
    no library write (006 A-14 stands).
  - `SavedItem` gains `bankId` and the pre-swap values (`origName`, `origKcal`…), so the editor's Undo and F40 R1
    survive process death.
  - Claude's numbers are written only on Confirm (constitution).
- **A-19 (G7-19): Barcode FOUND.**
  - The amount step is reused as UI only. Log stays `BarcodeViewModel.log` (`saveProduct` then `logAmount`, source
    BARCODE, `usedGrams`).
  - A product already in his library opens the amount step on that row, at its `lastGrams`, and logs through
    `logAmount(row.id)`.
  - The per-100 g label values are not editable, as in 1.5.0.
- **A-20 (G7-20): The function table.** It is copied into `spec.md` as `## Function table` (every 1.5.0 function,
  its 1.6.0 place, and its test or `[D]` step). SC-M1 and T531 point at that section; the artifact is not a source.
- **A-21 (G7-21): Order.** T520 → T521 → T522 → T526 → T523 → T524 → T525 → T527 → T528 → T529 → T530 → T531 →
  T532.
- **A-22 (G7-22): The paste highlight.**
  - "Opened Claude" is the newest `SNAP_TAP`, `HANDOFF_SENT` or `COPY_INSTRUCTIONS` event in the existing Snap-loop
    store. No new DeviceLocalStore key.
  - The highlight needs both:
    - the newest event ≤ 30 min ago;
    - `primaryClipDescription` with `text/*`, not marked sensitive, and with `getTimestamp()` ≥ that event (the clip
      was copied after Kalil opened Claude).
  - It is recomputed each time the sheet or Add food is shown while the window has focus.
  - The clip is reached through an injected `ClipSource` seam. F39 G2 asserts zero `getPrimaryClip` calls, plus a
    clip copied *before* the open → not highlighted.
- **A-23 (G7-23): „הזנה ידנית“ from Claude.** In the Claude meal review and on the problem screen, it opens manual
  entry with the review's meal and day. The review's items are not carried: the review edits them inline in the
  ItemEditor (D7-05 ruling, 2026-11-30). Nothing from Claude is written until Log.
- **A-24 (G7-24): 006 Amendments that 007 replaces.**
  - FR-M20 replaces 006 A-12's order: MealPicker → search → „עכשיו בדרך כלל“ → „שלך“ → methods.
  - The quick-kcal field (T504) is removed by FR-M08.
  - A-11 (Today chips), A-10 (dismissals) and A-13 (repeat) are unchanged.
- **A-25 (G7-25): Manual entry stays enabled.** Log stays enabled: a name with no kcal is refused with the marked
  kcal field and shake (P3, `itemProblem` KCAL). F37 B2 is reworded to match.

### Nits
- **A-26 (G7-26):** MealPicker keeps the time order of 1.5.0, בוקר · צהריים · נשנוש · ערב (U-D-14).
- **A-27 (G7-27):** The split row uses icon + text. The emoji is not in the string. `CaptureAction` gains an optional
  `trailing: CaptureAction?`. TalkBack labels: „צלם ב-Claude“ and „הדבק מ-Claude“.
- **A-28 (G7-28):** The „רשום/שמור“ rule covers the food-logging screens only. `CopyLintTest` bans the listed
  variants as whole string values ("ידני" = an exact value).
- **A-29 (G7-29):** design-system §M P9 lists the save-clash dialog as the third allowed confirm. §M gets P11 (D-68).
- **A-30 (G7-30):** gaps.md gets a G → FR map:
  - G-01 → M4/FR-M28;
  - G-02 → M4/T524;
  - G-03 → M2;
  - G-04 → M6;
  - G-05 → FR-M20;
  - G-06: kept: ⋮ on suggestion rows („עכשיו בדרך כלל“), where „אל תציע“ applies (D7-09 ruling);
  - G-07 → FR-M23;
  - G-08 → M4;
  - G-09: kept by decision;
  - G-10 → M1;
  - G-11: deferred, logged in `ops/questions.md`.
- **A-31 (G7-31):** The hint shows once per install, the first time Add food opens (a fresh install too). Losing it
  on reinstall is accepted.
- **A-32 (G7-32):** The suffix is ` (n)` with n from `formatNumber`, wrapped as LTR inside RTL text. It is the same in en.
  Ruling D7-08: stored as plain ASCII; the displayed name is bidi-isolated (`isolate()`).
- **A-33 (G7-33):** Restoring an archived row whose `NameKey` clashes with a live row shows the same dialog (only
  „שחזר בכל זאת“ / „ביטול“), with no merge. „שחזר בכל זאת“ brings it back under the first free " (n)" (review R5).
- **A-34 (G7-34):** The snackbar save does not change the logged entry. Its item stays an unlinked quick entry
  (US-L4).
