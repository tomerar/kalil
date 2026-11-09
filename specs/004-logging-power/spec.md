# Feature Spec: Logging like the best apps (004)

**Status**: Approved 2026-11-09 — one release (v1.4.0) · **Created**: 2026-11-09 · **Input**: owner request,
[research.md](./research.md) (53 sources), [gaps.md](./gaps.md) (code audit).
**Starts after** 003 Phase 20 (v1.3.0, Claude meal import). Easy Mode P1–P7 still apply.

## Why
Logging is the core habit; the owner's main struggle is consistency. Today the basics work but feel
rigid: one way to delete, no move/copy/repeat, no amount step when re-logging, grams don't rescale,
time/day can't be fixed, no "My foods", water is +250/+500 only. The best apps make every daily action
1–3 taps and offer several ways to do it.

## New principles (added to `docs/design-system.md` Part A)
- **P8 Two ways to everything.** Every core action has a visible way (button/menu) and a fast way
  (gesture, chip, notification). Every gesture has a visible alternative and a one-time hint.
- **P9 Undo, don't ask.** Deletes, moves and edits are undoable from a snackbar; confirm dialogs only for
  "delete the whole day", with specific labels ("מחק 7 פריטים" / "השאר").
- **P10 Budgets.** Core actions have tap budgets (below), checked in QA like performance budgets.

## Tap budgets (from Today)
| Action | Budget |
|---|---|
| Add a recent/favorite food at its usual amount | ≤ 2 |
| Repeat yesterday's meal | ≤ 2 |
| Delete one item | 1 (+ undo) |
| Delete a whole meal | ≤ 3 |
| Change an item's amount | ≤ 3 |
| Move an item to another meal | ≤ 3 |
| Add water (usual cup) | 1 |
| Edit a drink | ≤ 3 |
| Create a custom food from a label | ≤ 8 fields + save |

## User stories
- **US-L1 One editor for everything (P1).** Tap any food row → bottom sheet: amount with keypad
  pre-selected and ×½ / ×2 chips, unit (g / portion / piece), meal, time and day, note, Duplicate, Delete.
  Changing the amount rescales kcal and macros live. Save closes the sheet; Undo restores the old values.
- **US-L2 Delete any way (P1).** Full swipe + Undo; Delete in the sheet; long-press → selection mode;
  "select meal" on the meal header; Select all (day). Bulk delete shows "נמחקו N פריטים · בטל".
- **US-L3 Move, copy, repeat (P1).** Selection bar: Move · Copy · Delete · Save as meal. Move/Copy to a
  meal, Today, Tomorrow, or chosen dates (several). Each meal card: **"כמו אתמול"** chip when yesterday had
  that meal, and **"+"** to add to it. Saved meals log as editable rows.
- **US-L4 Re-log with the right amount (P1).** Tapping a recent/favorite opens a small amount step (last
  amount pre-filled, ×½/×1/×2, grams, portions); the row's "+" logs the last amount in one tap. Quick
  calories (kcal ± macros, not saved as a food) at the top of the add sheet.
- **US-L5 My foods (P2).** One screen with filters מועדפים · שלי · ארוחות · מתכונים: create (per 100 g by
  default, or per portion; several named portions; values in label order), edit, rename, favorite,
  Duplicate & edit, **archive** (past entries keep their values). Barcode miss → "צור מהתווית" with what
  is known pre-filled. Claude-imported foods keep qty/unit ("4 יחידות").
- **US-L6 Recipes (P3).** Ingredients + total cooked weight; log by grams or by share.
- **US-L7 Drinks my way (P1).** "מים" becomes **"שתייה"**: an interactive drinks diary toward a daily
  fluid goal (water preferred, every drink counts). 4–6 cups he edits (name, drink, size, order, hide);
  "+ אחרון" one tap; "אחר…" keypad; "−" removes the last. Drink types: מים, מים מוגזים, תה, קפה, קפה עם
  חלב, חלב, מיץ, משקה מוגז, משקה דיאט, בירה, אחר — each counts **100 % toward the fluid goal** (owner
  2026-11-09; Beverage Hydration Index: tea, coffee, cola, diet cola, lager not different from water, milk
  and juice higher — we cap at 100 % to stay simple). Drinks with calories (milk, latte, juice, soda,
  beer) also log their calories as food automatically, editable and undoable. A day timeline where each
  drink can be edited (type, amount, time) or swiped away with Undo; past days; goal setting in "היום שלי"
  with a plain explanation. Notification and widget offer his two most-used cups and confirm "נשמר · בטל".
- **US-L9 Smart, personal reminders (P2).** Drink reminders follow pace: between wake and sleep the app
  compares what he drank with an even pace to the goal; on track → no reminder; behind → a reminder with
  his usual cup as a one-tap action; never in quiet hours. Meal reminders learn his real eating times
  (median of the last 14 days) and offer to move the meal windows ("אתה בדרך כלל אוכל צהריים ב-14:00 —
  להזיז?"). Meal reminder actions: "רשום כמו אתמול" and "צלם ב-Claude". Every reminder type can be
  snoozed, muted for today, or tuned from the notification itself.
- **US-L10 Claude meals are first-class (P1).** A meal imported from the `kalil-meal` skill behaves like
  any meal: one edit sheet, move/copy/duplicate, delete any way, "כמו אתמול", save its items as My foods.
  When he corrects Claude and shares again (same `ref`), Kalil **updates** the imported meal instead of
  adding a second one (one Undo). Quantities from Claude ("4 יח׳") are kept and editable; drinks in a
  block (latte, juice) also count toward fluids. Contract: `contracts/claude-meal-share.md` › Kalil
  behaviour.
- **US-L8 History (P3).** Any past day reachable (calendar), with all add methods (barcode, Claude
  import for that day); Diary tab becomes the day list.

## Functional requirements
- **FR-L01** `:core` (test-first): `PortionMath.scale` for items by grams / portions / multipliers;
  `LogicalDay` re-stamp on time/day change (incl. offSchedule); `CopyPlan` (target day/slot/time rules).
- **FR-L02** `FoodRepository`: `update(entry, items)` with optimistic check (**updatedAt unchanged and not
  deleted** — `saveIfUnchanged(expectedUpdatedAt)`; on conflict Keep mine / Use theirs, G21), `move`, `copy`
  (new ids, re-stamped), `duplicate`, `softDeleteMany` / `restoreMany` (one undo for a batch).
- **FR-L03** Edit sheet replaces the manual form for editing (manual form stays for new manual entries).
- **FR-L04** Selection mode: long-press (≈500 ms) on a row; contextual top bar "N נבחרו", Select all, ✕;
  meal-header checkbox; bottom bar Move / Copy / Delete / Save as meal; Back exits; TalkBack actions.
- **FR-L05** Swipe direction verified in RTL (Compose test with `LayoutDirection.Rtl`, then the owner on device
  at T419); swipe is off in selection mode (G22).
- **FR-L06** Undo: one snackbar per action (single, batch, edit, move); 6 s; survives recomposition.
- **FR-L07** Amount step + quick calories in the add sheet; "+" quick-log keeps the last amount per food.
- **FR-L08** My foods screen + create/edit form (per 100 g / per portion, named portions, archive);
  barcode miss → create from label; barcode gets a slot picker.
- **FR-L09** Migration 2 → 3 (additive, D-58 freeze rule; full list with meanings in `data-model.md` › Schema v3,
  G5): `food_entry.claudeRef/claudeFingerprint/copiedFromId/importedAt` (fingerprint with a non-unique index);
  `food_item.qty/unit/ml`; `library_food.basis/servingsJson/archivedAt/totalGrams/origin('LEARNED')/lastQty/
  lastGrams`; `water_entry.drink('water')/foodEntryId/foodItemId`; `fast_log.kind('PLANNED')`;
  `weekly_summary.noticePostedAt`. Backup `formatVersion` 2 (`backup-format.md`); exporter includes drinks/units.
- **FR-L10** Drinks (US-L7): cups in DataStore settings (backup PortableSettings); `:core` DrinkCatalog
  (type → counts toward goal, kcal and macros per 100 ml, editable — the values editor is **1.4.1**, D4-12: 1.4.0
  stores and backs up `drinkOverrides` and uses the G12 catalog values); drink with kcal → linked food entry
  (`water_entry.foodEntryId`), deleting/editing the drink updates it; timeline edit, past days, goal
  setting, notification/widget usual cups with undo.
- **FR-L12** Smart reminders (US-L9): `:core` FluidPace (expected intake by time between wake and sleep;
  remind only when behind) and MealTimeLearner (median of 14 days, suggestion threshold ≥ 45 min shift);
  notification actions: usual cup, "כמו אתמול", "צלם ב-Claude", snooze, mute today.
- **FR-L13** Claude meal integration (US-L10): `FoodSource.CLAUDE` for new imports (meals imported by 1.3 stay
  `TEXT` with no ref; no backfill, B13),
  `food_entry.claudeRef` (migration 2→3), update-by-ref and duplicate detection on import, qty/unit kept,
  drink items to the drinks diary; parser accepts optional `ref`, `drink`, `ml` (`v` stays 1).
- **FR-L11** One-time hints for each gesture (swipe, long-press), shown once, dismissible.

## Stability: explicit state machines (D-54, Phase 20.5)
The 2026-11-09 review ([docs/reviews/state-machines-2026-11-09.md](../../docs/reviews/state-machines-2026-11-09.md))
found 55 issues in implicit state (4 S1, 26 S2, 25 S3, no crash). All are fixed in v1.4.0 before new features.
- **FR-L14** Backups never overwrite newer data, another app's data or a newer schema; local photos are deleted
  only after their folder copy is confirmed; install-specific state is never restored by Android Auto Backup.
- **FR-L15** Restore, backup, push and message writes share one lock; every restore/adopt resets push cursors and
  integrity counts and resumes safely after process death.
- **FR-L16** Sync, onboarding, message lifecycle, AI status and fast log are explicit sealed states in `:core`.
- **FR-L17** Logging is idempotent and atomic (no duplicate on double tap or process death); Undo reverses every
  side effect of the action (fast, fingerprint, library, confirm).
- **FR-L18** The selected day is an absolute date; "today" actions (celebrations, life modes) never use a past day.
- **FR-L19** One `AlarmCoordinator` arms every alarm idempotently with catch-up; one `NotificationGate` (quiet
  hours + life mode) is used by every notification; a new reminder always alerts.
- **FR-L20** Time math uses instants/zoned times (DST and time-zone safe); a fake-clock suite (F28) guards it.

## QA
- New flows **F23 Edit & delete**, **F24 Move/copy/repeat**, **F25 My foods**, **F26 Drinks**, **F27 Smart
  reminders**, **F28 State & time robustness** (T448), each in
  the seven shapes; tap budgets measured in the first-time shape (UI test counts performed actions).
- Gesture checklist (research §3): visible alternative, hint, no conflict with system/back gestures,
  RTL direction, TalkBack.
- Independent first-time re-audit at each release; owner acceptance on device.

## Success criteria
- SC-L1 All tap budgets met in tests. SC-L2 Every action in the "multiple ways" matrix has ≥ 2 working
  entry points. SC-L3 0 S1/S2 in the re-audit. SC-L4 No data loss across migration (MigrationTest +
  backup round trip). SC-L5 Every SM-* finding has a passing regression test; a fresh state-machine re-review
  finds 0 S1/S2.

## Out of scope
Weather-based fluid goals (paid APIs), hydration factors above 100 %, micronutrients, social features, meal plans.

## Clarifications
### Session 2026-11-09 (owner)
- Drinks: many kinds (water, tea, coffee, …); the app decides each drink's value from guidance; the goal is
  total fluids, water preferred; everything easy to add, delete and change ("not a Catholic wedding"); the
  app is an interactive diary for calories, drinks and more; reminders accurate and personal. → US-L7,
  US-L9 (every drink counts 100 %, caloric drinks also log calories).
- Release order: **all in one release** (v1.4.0), with internal checkpoints.
- State-machine review: **fix all 55 findings in v1.4.0**, organised, nothing missed — the goal is a stable app
  the owner can use daily (he is still doing manual QA, not living on it). → Phase 20.5, FR-L14…L20, D-54.
- Early "Start fast" (SM-T-09): owner asked the architect to decide → D-55: an early fast and the planned night
  fast are separate; eating after an early start breaks only the early fast; the planned fast still starts on time
  (if the early fast is still running then, it simply continues as one fast). Kind, predictable, never "punishes".

Source for drink values: Maughan RJ et al. (2016) "A randomized trial to assess the potential of different
beverages to affect hydration status: development of a beverage hydration index", Am J Clin Nutr
103(3):717–723.
