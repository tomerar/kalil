# Feature spec: merge overlapping logging tools (007) → v1.6.0

**Status**: Approved direction (owner 2026-11-30: „נהדר זה הכיוון“, Q-1…Q-4 answered) · Goldfish-reviewed (tasks.md Amendments
A-1…A-34 bind and win where they differ) · **Created**: 2026-11-30 · **Release**: v1.6.0 · **No schema or backup change**

**Inputs**:
- [gaps.md](./gaps.md): round 1 G-01…G-11; round 2 overlaps O-1…O-12, with file:line evidence.
- [research.md](./research.md): S1–S29.
- The owner-facing summary is the artifact „קליל — מאחדים חפיפות“ v4.

## Why
After a day on 1.5.0 the owner said it was "still not user friendly". He rejected a one-button redesign (draft v1)
and set the rule: *many buttons are fine if each has its own purpose and nothing overlaps; merge the overlaps; lose no
function; more options are welcome.*

The code audit found 5 jobs done by 2–5 tools each, with different rules (gaps.md O-1…O-12). Examples:
- manual entry cannot search;
- quick calories exists twice;
- four ways to save, through two writers, and one of them overwrites stored foods (O-3, a data bug);
- "snap" and "paste" are two buttons for one round trip;
- three suggestion rules;
- the meal chooser on 7 screens, asked twice per flow;
- four item editors.

## Principle (adds to P1–P10)
**P11 One job, one tool.**
- Map the job before adding or removing a control.
- Two tools that do the same job merge into the better one.
- A tool with its own job stays.
- The same job follows the same rules everywhere.
- Merging never removes a function and never adds taps.

Goes into design-system §M as **D-68**.

## Scope
**In:** merges M1–M8 (below), the O-3 fix, one name per thing, tap budgets, i18n/a11y, QA flows F37–F40.

**Out:**
- schema and backup changes (D-58 frozen);
- the bank's content;
- recognition in Claude (D-52);
- reminders logic, except the notification's suggestion source (M5);
- removing the "+" sheet (rejected);
- removing manual entry (rejected).

## User stories
- **US-M1 (P1):** typing a name in manual entry suggests my foods and the bank; picking one fills the values. When search
  finds nothing, I go to manual entry with the name already typed.
- **US-M2 (P1):** I log "350 kcal" by typing 350 into the search. In manual entry, kcal alone is enough.
- **US-M3 (P1):** there is one way to save a food or a meal to My foods. Saving never silently overwrites a food I
  already have. ★ only pins.
- **US-M4 (P1):** "snap in Claude" and "paste from Claude" are one row with two parts. Paste lights up when I'm back from
  Claude.
- **US-M5 (P2):** suggestions are the same everywhere (Add food, Today, the craving sheet, the notification). Before
  typing I see "usual now" and one list of my foods. While typing I can filter to mine, meals and recipes, or the bank.
- **US-M6 (P2):** I choose the meal once per log, in one row. The next steps show it and let me change it.
- **US-M7 (P2):** a found barcode opens the usual amount step. A missing barcode offers create-from-label, manual entry
  or Claude.
- **US-M8 (P2):** every place I edit an item (manual entry, edit sheet, Claude review, recipe parts) is the same editor,
  and its name field suggests foods. I can swap a recognised item for my saved food.

## Functional requirements

### M1 Manual entry searches (O-1, O-10)
- **FR-M01:** the item name field is an autocomplete. From 2 characters it shows ≤ 5 suggestions from `FoodSearch` (006):
  his foods first ("שלך"), then the bank ("בסיסי"). Each suggestion shows its name and usual amount · kcal. The work runs
  off the main thread and uses the same index rules as Add food (006 A-6).
- **FR-M02:** picking a suggestion fills the name, the usual amount and the values for that amount. It links the item to
  the food, through the same promotion rules as 006 for a bank food. The amount becomes the food's portion chips plus
  grams. A source line shows „מתוך: שלך“ or „מקור: …“ (006 FR-B11).
- **FR-M03:** after picking, he can still edit any number. The edited values belong to this entry only. The library
  row is never rewritten by an entry edit (006 A-1, A-14).
- **FR-M04:** typing without picking behaves exactly as in 1.5.0. Clearing the name after a pick removes the link.
- **FR-M05:** every non-empty Add food query ends with the row „לא מצאת? הוסף „<text>“ ידנית“. It opens manual entry
  with the name prefilled and the chosen meal kept. For a number-only query the row is „לא מצאת? הזנה ידנית“ and opens
  manual entry with the **kcal** prefilled and the name empty (A-14).
- **FR-M06:** the Claude problem screen's „הזנה ידנית“ opens manual entry for the same meal and day (O-10, A-23).
  Nothing from Claude is written until Log.

### M2 Quick calories (O-2)
- **FR-M07:** a query that is only a number from 1 to `NutritionValidator.MAX_KCAL_PER_ITEM` (2500; A-4), in ASCII
  digits 0–9 with an optional calories unit („350 קק״ל“, "350 kcal"; A-14 — no decimals, no gematria, no Hebrew
  digits), shows a first row: „רשום N קק״ל“, subtitled „קלוריות מהירות“. Above the bound there is no quick row. "+"
  logs it as quick calories (US-L4 unchanged: never a food).
- **FR-M08:** the always-visible quick-calories field and its Add button are removed from Add food.
- **FR-M09:** manual entry accepts an item that has only kcal. An empty name is saved as the localized
  `quick_kcal_item` („קלוריות מהירות“ / "Quick calories"), in Add food's quick shape, and is never learned (A-5). A
  named kcal-only item is a normal manual item. A name with no kcal is refused with the kcal field marked; Log stays
  enabled (A-25).
- **FR-M10:** the search placeholder is „חפש מזון או הקלד קלוריות“. A one-time hint (DeviceLocalStore, device-only) explains it
  the first time Add food opens, once per install (A-31).

### M3 One save path, ★ only pins (O-3)
- **FR-M11:** "save to My foods" has one writer, with `saveMeal`-style rules. It creates or updates an OWNER row for one
  item or a meal. `LibraryWrites.favorite` is retired. In code (A-9): `LibraryWrites.saveOwner` + `clash` over
  `ownerFood`; `saveFood` / `saveRecipe` / `saveMeal` are thin entry points. Every caller uses the one writer:
  - manual entry („גם לשמור לאוכל שלי“);
  - selection („שמור לאוכל שלי“);
  - My foods „חדש“.
- **FR-M12:** on a name clash with a live row (any origin), Kalil asks: „כבר יש „X“ באוכל שלך — עדכן אותו / שמור
  כחדש“.
  - **Update** overwrites values only on an OWNER row **of the same shape** (A-1): an item over a per-serving,
    non-meal, non-recipe row with no barcode, no portions and no bank link; a meal over a meal.
  - On every other row (LEARNED, bank-linked, product or barcode, per 100 g, with portions, a recipe), **update** is
    not offered; only „שמור כחדש“ and „ביטול“ are.
  - A clash is a live, non-archived row with the same `NameKey` (A-10: niqqud, quotes, final letters, spaces, hyphens
    and Latin case folded; ו/י are not dropped).
  - **Save as new** appends " (2)" (next free number), stored as plain ASCII; every displayed name is bidi-isolated
    (D7-08).
  - My foods „חדש“ (and Duplicate) asks too, with only „שמור כחדש“ / „ביטול“: the form is a whole definition, so it
    never updates another food (to change that one, he edits it) (D7-02).
  - A picked item left as it was is already his: saving it again asks nothing and writes nothing; a picked item's
    values are for its amount, so „עדכן אותו“ is never offered for it (review R1).
  - A save that can't happen when answered (the row is gone, its shape changed, a value fails the check) aborts its
    log too: nothing is written and a kind line says so (review R7).
  - Restoring an archived food whose name a live food has asks „שחזר בכל זאת“ / „ביטול“; restore anyway brings it
    back under the first free " (n)" (A-33, D7-01).
  - This is the only confirm added (P9 exception: it guards stored values).
- **FR-M13:** ★ means *pin*. It moves a food to the top of „שלך“ and is the meal notification's fallback for "log X"
  (A-12; M5). Saving does not star by itself. Exception: a meal saved from selection keeps 1.5.0 behaviour (starred);
  a selection of a single item saves a food, not starred (D7-12).
- **FR-M14:** manual entry's switch „שמור כמועדף“ becomes the checkbox „גם לשמור לאוכל שלי“, off by default.
- **FR-M15:** after a quick-calories log, the Undo snackbar has a second action, „שמור לאוכל שלי“. It asks for a name
  and saves a kcal-only OWNER food.

### M4 Claude split button (O-5)
- **FR-M16:** wherever Snap and Paste were two controls (the "+" sheet, Add food), there is one split row:
  - main part: a camera icon + „צלם ב-Claude“ (the emoji is not in the string; A-27);
  - trailing part: „הדבק“.
  - Each part is ≥ 48 dp with its own label for TalkBack.
  - Order follows RTL: main at start.
- **FR-M17:** „הדבק“ is highlighted (a tonal accent and „↩“) when both of these are true:
  - Kalil opened Claude ≤ 30 min ago: the newest `SNAP_TAP`, `HANDOFF_SENT` or `COPY_INSTRUCTIONS` event in the
    existing Snap-loop store (A-22; no new DeviceLocalStore key);
  - `ClipboardManager.primaryClipDescription` has a `text/*` MIME, is not marked sensitive, and its timestamp is at or
    after that open (A-22).
  The clip itself is never read for this (an injected `ClipSource` seam). A highlight is never a requirement to paste.
- **FR-M18:** the other routes stay unchanged: Share → Kalil, the Today clipboard banner, Settings › paste, and the
  dialogs. FAB long-press → Claude is unchanged.

### M5 One suggestion rule, two lists, filters (O-4, O-6)
- **FR-M19:** one source, `UsualNowSource`, feeds four places:
  - Add food;
  - Today chips;
  - the craving sheet: his own snack usual-now foods (`UsualFood.Mine`, never a bank basic) whose usual-amount kcal
    is ≤ kcal left, with the ★-that-fit fallback when it is empty (A-12);
  - the meal notification's "log X": his top usual-now food for that slot (`UsualFood.Mine`), else the 1.5.0 favorite;
    never a bank basic (A-12).
- **FR-M20:** Add food before typing shows two sections:
  1. „עכשיו בדרך כלל“: „כמו אתמול“ first, then usual foods.
  2. „שלך“: ★ first by use, then recents, at most 10. A food that is already in section 1 is never repeated.

  „מועדפים“ and „אחרונים“ are no longer separate headings.
- **FR-M21:** while typing, a filter row: „הכל · שלך · ארוחות ומתכונים · בסיסי“ (A-13: „שלך“, because „שלי“ is My
  foods' OWNER filter; „בסיסי“ is uncapped). „הכל“ is the default, and the choice
  resets on leaving the screen. „ארוחות ומתכונים“ shows his meals and recipes. My foods stays the place to manage
  (create, rename, archive).

### M6 One meal picker (O-7)
- **FR-M22:** one `MealPicker` component is used everywhere a meal is chosen for a log: Add food, manual entry,
  barcode, Claude review and the edit sheet. Move/copy keeps its own target list („השאר בארוחה“ + one button per
  meal): its job differs (D7-10).
  - It is one row of 4 chips in the 1.5.0 time order: בוקר · צהריים · נשנוש · ערב (A-26).
  - The meal "+" he tapped, else the clock's meal window on today, is preselected (A-11).
  - When that is „אחר“ (outside the windows, or an earlier day with no meal given), a fifth chip „אחר“ shows,
    preselected (A-11).
  - There is no „לפי השעה“ chip.
  - The edit sheet offers „אחר“. Once „אחר“ was shown, it stays after another meal is picked (review R9).
- **FR-M23:** a flow shows the picker only on its first screen. Later steps show „לארוחת X ▾“, and tapping it opens the
  picker in a small sheet. Specifically, the amount step after Add food or My foods no longer has chips.

### M7 Barcode (O-8)
- **FR-M24:** a found product, from his library or OpenFoodFacts, opens an amount step like the shared one (its own
  block, same values and log path, A-19; D7-11), with the source line
  „מקור: ברקוד“ or „מקור: Open Food Facts“. Grams and portions work as in the amount step. A product he already has logs
  as his row.
- **FR-M25:** "not found" offers three actions:
  - „צור מהתווית“ (today's form);
  - „הזנה ידנית“;
  - „צלם את התווית ב-Claude“.

  The barcode is attached to the food when it is saved to My foods. Offline adds „נסה שוב“. The wrong promise in
  `barcode_offline` is fixed.

### M8 One item editor (O-9)
- **FR-M26:** one `ItemEditor` (name autocomplete per M1, amount, kcal, P/C/F, grams) is used in:
  - manual entry;
  - the edit sheet;
  - Claude review (replacing ItemEditDialog);
  - recipe/meal parts.
- **FR-M27:** in Claude review and the edit sheet, picking a suggestion swaps the item for his food or the bank food,
  with values for the current amount. It is undoable from the editor (P9). Claude's original numbers are never saved
  without confirmation (constitution).

### Names (one each; copy rules P7)
- **FR-M28:** one name for each thing:

| Thing | Name (he) | Name (en) |
|---|---|---|
| The library | „האוכל שלי“ | "My foods" |
| An item | „מזון“ | "food" |
| Manual entry | „הזנה ידנית“ | "Manual entry" |
| The "+" sheet's search entry | „הוספת מזון“ | "Add food" |
| Snacking | „בא לי לנשנש“ (chip, sheet, "+" row) | "I want a snack" |
| Same as yesterday | „כמו אתמול“ (TalkBack: „רשום כמו אתמול“) | "Same as yesterday" |
| Logging verb | „רשום“ | "Log" |
| Saving to the library | „שמור“ (only there) | "Save" |

  `CopyLintTest` gets the banned variants.

## Tap budgets (P10; counted from Today; typing not counted)

Corrected by A-15 (counted the way `T407RelogTest` counts taps):

| Action | 1.5.0 | 1.6.0 |
|---|---|---|
| Quick calories | 2 | **2** from a meal's "+" (+ › type › row) |
| Manual item from a known food | 2 + all fields | **4**, values filled (+ › הזנה ידנית › suggestion › רשום) |
| Not found → manual form open with the name | 4 + retype | **2**, name kept (Log is the 3rd) |
| Snap in Claude | 1 / 2 | 1 / 2 (unchanged) |
| Paste from Claude | 2 | 2 (unchanged; highlighted) |
| Log a recipe from Add food | 2 | **2** (with the filter: 3) |
| Barcode not found → manual | not possible | 1 after the scan |

## Success criteria
- **SC-M1:** every row of the function table (artifact v4) has a test or a manual step that proves it still works.
- **SC-M2:** every 1.6.0 budget above is met in UI tests at 100 % and 200 %, in he and en.
- **SC-M3:** the O-3 regression test fails on 1.5.0 and passes on 1.6.0. No library row of another origin is changed by
  a save.
- **SC-M4:** a first-time audit (D-48 shape) of Add food, manual entry, barcode and review finds 0 S1/S2.
- **SC-M5:** `FROZEN_V3_SHA256` is green, and the backup goldens are byte-identical.

## Risks
- **R38:** autocomplete fills wrong values silently. Mitigations: the source line, values that stay editable, and the
  entry-only edits (FR-M03).
- **R39:** quick calories is harder to find without its field. Mitigations: the placeholder, a one-time hint, and the
  manual kcal-only path.
- **R40:** the paste highlight is a false positive, because any text copied after Kalil opened Claude lights it (A-22). It is only a highlight, and
  paste still validates the block (1.3 rules).

## Decisions
- **D-68:** P11, one job one tool. Merges M1–M8; nothing removed.
- **D-69:** saving vs pinning. "Save to My foods" (one writer) creates foods; ★ pins. A name clash asks
  update / new, and update is offered only for OWNER rows of the same shape (A-1).

## Function table
A-20 / SC-M1: every 1.5.0 food-logging function, where it lives in 1.6.0, and the test (or `[D]` step) that proves it
still works. Test names are `class › test`; `[D]` steps are in `ops/manual-tests.md` › QA pass 1.6.0.

| # | 1.5.0 function | 1.6.0 place | Proved by |
|---|---|---|---|
| 1 | "+" sheet › „צלם ב-Claude“ | the split row's main part („צלם ב-Claude \| הדבק“) | `F39ClaudeSplitRowTest › F39_G1`; `F20FirstRunAppTest › F20_U8` |
| 2 | "+" sheet › „הדבק מ-Claude“ | the split row's trailing „הדבק“ (highlighted after a Claude visit) | `F39ClaudeSplitRowTest › F39_G1`, `F39_G2`; `F20FirstRunAppTest › F05_G1` |
| 3 | Add food › Claude and Paste pills | Add food's split row | `T477EmptyFavoritesTest › F32_G2` |
| 4 | Long-press the FAB → Claude | unchanged | `ComponentBehaviorTest` (FAB long-press → Claude), `› F16_G1 FAB - tap opens the labelled sheet, TalkBack action Snap in Claude…` |
| 5 | "+" sheet › „מהאחרונים / חיפוש“ | „הוספת מזון“ (same screen) | `LoggingFlowTest › F04_G1`; `CopyLintTest › F40_U1` |
| 6 | Barcode: product found (OFF) | the amount block + „מקור: Open Food Facts“ | `F40BarcodeTest › F40_G1` |
| 7 | Barcode: his product again | logs as his row, last grams, „מקור: ברקוד“ | `F40BarcodeTest › F40_G2`; `F04LoggingFlowTest › F04_G5` |
| 8 | Barcode not found › „צור מהתווית“ | one of three ways | `BarcodeMissTest › F25_G3`; `F40BarcodeTest › F40_B1` |
| 9 | Barcode offline › the per-100 g form | kept, with „נסה שוב“ and the three ways above it | `F40BarcodeTest › F40_B2`; `F04LoggingFlowTest › F04_B1` |
| 10 | Manual entry: several items, macros, mismatch note | the shared ItemEditor | `ManualEntryViewModelTest › create with two items saved to My foods…`; `F04LoggingFlowTest › F04_B3` |
| 11 | Manual entry „שמור כמועדף“ | „גם לשמור לאוכל שלי“ (one writer, clash dialog, ★ not set) | `F38SaveToMyFoodsTest › F38_G1`, `F38_B1`, `F38_M1`, `F38_I1`, `F38_R1` |
| 12 | Manual entry for an earlier day / a meal | unchanged (route `day`, MealPicker) | `F39MealPickerTest › F39_E1 …back-filled day…`; `T408PastDayImportTest` |
| 13 | Add food › quick-calories field + Add | a number typed in the search › „רשום N קק״ל“ | `F37AddFoodBudgetTest › F37_G2 …` (en/he × 100/200 %); `T407RelogTest › F24_U1 F37_G2`; `T508ManualLearnsTest › F36_B2` |
| 14 | Add food › „מועדפים“ list | „שלך“ (★ first) | `F39AddFoodListsTest › F39_G3`; `T477EmptyFavoritesTest › F32_M1` |
| 15 | Add food › „אחרונים“ list | „שלך“ (after ★, ≤ 10, nothing twice) | `F39AddFoodListsTest › F39_G3` |
| 16 | Add food › „עכשיו בדרך כלל“ + „כמו אתמול“ row | unchanged (section 1) | `T505RepeatYesterdayTest › F35_G4`; `F39AddFoodListsTest › F39_G3` |
| 17 | ⋮ „אל תציע“ + Undo | unchanged | `T511AddFoodFixesTest`; `T506UsualChipsTodayTest › T506 A-10…` |
| 18 | Search his foods + the bank, „עוד“ | unchanged + filters (בסיסי uncapped) | `F39AddFoodListsTest › F39_G4`; `T504AddFoodBankTest › F34_M1` |
| 19 | Row "+" at the usual amount | unchanged | `T407RelogTest › F24_G4…`; `F37AddFoodBudgetTest › F39_G4 …` |
| 20 | Amount step (tap a row) with meal chips | amount step with „לארוחת X ▾“ | `F39MealPickerTest › F39_E1 the compact form…`; `T407RelogTest` |
| 21 | Meal chips incl. „לפי השעה“ | MealPicker (4 + „אחר“ when it is the meal; the clock preselects) | `F39MealPickerTest › F39_E1` ×3, `F39_E2` ×2; `MealPreselectTest` |
| 22 | Edit sheet: meal incl. „אחר“ | MealPicker with „אחר“ | `EditEntrySheetTest › T403 L14 …` |
| 23 | Claude review: meal chips | MealPicker | `T420bClaudeImportTest`, `ClaudeMealViewModelTest` |
| 24 | Claude review: edit an item (dialog) | the ItemEditor (suggestions, swap, Undo) | `F40ReviewSwapTest › F40_M1`, `F40_R1`; `F40ReviewRotateTest › F40_I1` |
| 25 | Edit sheet: an item's values | the ItemEditor (swap his food / a bank food by value) | `F40EditSwapTest › F40_M2`, `A-18 …`; `EditEntryViewModelTest` |
| 26 | Edit sheet: a new item (T409) | the ItemEditor (ManualItemCard) | `F23EditDeleteFlowTest › F23_U1 …` |
| 27 | MyFoodEdit › ingredient search ("Add from My foods") | each part's name field | `F40RecipePartEditorTest › F40_E1`; `MyFoodViewModelsTest › T415 L13…`; `T507MyFoodsBankTest` |
| 28 | Selection › „שמור כארוחה“ | „שמור לאוכל שלי“ (one writer; a meal stays ★; a taken name asks) | `T405SelectionModeTest › T405 save the selection…`; `F38SaveToMyFoodsTest › F38_G2` |
| 29 | My foods: ★, rename, archive, log with an amount, „חדש“ | unchanged; ★ = pin | `F38SaveToMyFoodsTest › F38_U1`; `MyFoodsFlowTest`; `F25MyFoodsQaTest` |
| 30 | The craving sheet's planned snacks | usual-now snacks that fit, else ★ that fit | `F39CravingUsualTest › F39_M1` ×2 |
| 31 | Meal notification › „Log favorite“ | top usual food, else the favorite | `F39NotificationUsualTest › F39_M2` ×2; `T418MealReminderActionsTest` |
| 32 | Today: usual chips, „כמו אתמול“ chip, a meal's „+“ | unchanged (+ TalkBack „רשום כמו אתמול“) | `T506UsualChipsTodayTest › F35_G3`; `T406MoveCopyTargetsTest › T406 L5 the + on every meal card…`; `CopyLintTest › F40_U1 … one names` |
| 33 | Claude problem screen › „הזנה ידנית“ | manual entry for the same meal and day | `F37ClaudeManualRouteTest › F37 FR-M06…`, `A-23 …` |
| 34 | Legacy (≤ 1.2) review › „Enter manually“ | unchanged (the edit sheet, with its items) | `ReviewProposalViewModelTest` |
| 35 | Paste of a non-Kalil clip | unchanged (the 1.3 no-block screen) | `F37ClaudeManualRouteTest › F39_B1`; `F20FirstRunAppTest › F05_G1` |
| 36 | Share → Kalil, the clipboard banner, Settings › paste | unchanged | `ClaudeClipboardTest › F05_U1`; `F20FirstRunAppTest › F05_G2` |
| 37 | Undo after a log | unchanged; a quick log also offers „שמור לאוכל שלי“ | `F37QuickSaveTest › F37_R1`, `A-16 …` ×2 |
| 38 | Water, weight, workout rows in the "+" sheet | unchanged (kept by decision, G-09) | `F16CaptureMotionTest › F16_G1` |
| 39 | A day of real use | — | `[D] F40 U2` |

## Clarifications
- 2026-11-30: v1 ("one door") rejected; merge overlaps instead. The owner: "many buttons are fine if each has a purpose;
  merge overlaps; for example, why doesn't manual entry search?"
- 2026-11-30, draft v3 approved as the direction (owner: "נהדר זה הכיוון"). His multiple-choice answers:
  - **Q-1:** the Claude split button „📷 צלם ב-Claude | הדבק“ (M4).
  - **Q-2:** the meal picker is one row of 4 on the flow's first screen, then „לארוחת X ▾“ (M6).
  - **Q-3:** a name clash asks „עדכן אותו / שמור כחדש“ (M3).
  - **Q-4:** the O-3 favorite-overwrite bug is fixed **with 1.6.0** (not as a 1.5.1 hotfix).
- 2026-11-30: owner, "do everything properly, the spec way; build, check, save Actions, don't stop until done". The
  architect resolves open details, and the builder records assumptions in `ops/questions.md`.

- **2026-11-30 (post-build review)** — the architect's rulings on the EGM drift report
  (`docs/reviews/2026-11-30_007_DRIFT_REPORT.md`) and the fresh code review (R1–R13):
  - **D7-05 accepted:** the Claude review edits items inline through the ItemEditor; manual entry never carries the
    review's items. The review's toolbar „הזנה ידנית“ is reachable and opens manual entry with the review's meal and
    day (so `manualTarget`'s review branch stays: it is not dead code); the problem screen opens it with the meal he
    chose and the day. A-23 is read that way.
  - **D7-08:** " (n)" is stored as plain ASCII; every displayed name is isolated (`isolate()`, R6) — the clash
    dialog, Add food's not-found row and My foods' snackbars.
  - **D7-09 (G-06) accepted:** ⋮ only on suggestion rows („עכשיו בדרך כלל“), where „אל תציע“ means something.
  - **D7-10 accepted:** move/copy keeps its own target list (FR-M22 reworded).
  - **D7-11 accepted:** barcode FOUND keeps its own amount block (an A-19 deviation: the same values and log path).
  - **D7-12 accepted:** a selection of one item saves an unstarred food (FR-M13 reworded).
  - Builder choices under R5: My foods „חדש“ asks only „שמור כחדש“ / „ביטול“ (the form is a whole definition); a
    restore whose name is taken comes back as " (n)" (A-33's „שחזר בכל זאת“, never two live rows with one name).

[NEEDS CLARIFICATION: none blocking.]
