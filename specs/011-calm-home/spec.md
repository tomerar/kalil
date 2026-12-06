# Feature spec: calm home, safe changes (011) → v1.9.0

**Status**: Done — built in 1.9.0 (2026-12-05, T600–T614; local beta run 114). Approved direction (owner, 2026-12-03, two rounds of multiple-choice answers; see Clarifications).
Gates before code: mockups approved (T600 ✅ 2026-12-03), then STEP 0 Goldfish review.
**Release**: v1.9.0 · **Schema 5 → 6 (additive: one new table)** · backup formatVersion unchanged (the journal is
device-only).

**Inputs**
- Owner report 2026-12-03 (verbatim gist): a whole day of logging was partly lost. Scrolling Today deletes things by
  accident, he couldn't tell what was deleted, and there was no history. Adding food keeps jumping back to the home
  screen. "Home should summarize and lead to the areas; every add and delete must have a smart, correct undo and
  redo; professional, beautiful, phone-first."
- [research-logging.md](./research-logging.md): delete gestures and "add more" flows in Noom, MacroFactor, Lose It!,
  Cronometer, Yazio, FatSecret and MyFitnessPal.
- [research-home-undo.md](./research-home-undo.md): how home is split from the diary in 11 apps (including the
  MyFitnessPal April 2026 backlash), undo/redo and history patterns (NN/g, Apple HIG, Material), navigation and visual
  patterns.
- [gaps.md](./gaps.md): G-1…G-12 with file:line evidence.
- Pre-launch review 2026-12-03 (`docs/reviews/2026-12-03_pre-launch-review.md`).

## Why
Kalil's main promise is "data is sacred" (Constitution I). Yet today a scroll gesture can delete a meal, the only
warning is a 6-second snackbar that a scrolling user never sees, and the 30-day trash is hidden in a ⋮ menu. The data
was never actually lost (tombstones), but to the owner it **felt** lost, and that breaks trust just as much.

Home has also become the place where everything is both shown and edited: 10+ conditional banners, meals with
swipe-delete rows, chips, a FAB and a footer. The research is clear on two points:
1. Apps that separate a calm summary from a full diary do well **only** if logging stays one or two taps from home.
   MyFitnessPal's 2026 redesign hid the diary and lost the glanceable list, and users revolted. MacroFactor's split
   keeps a one-tap logger on every screen, and it is rated first.
2. Undo that disappears is easily missed (NN/g). The good pattern names the change, shows the result, and offers a
   history.

## Principle (adds to P1–P13)
**P14 Home summarizes, areas edit, every change can be reversed.**
- **Home** (Today) shows *where I stand* and *the next step*, plus one quick action per area. It never holds an
  editable list and never deletes anything.
- **An area** (Food, Water, Weight, Movement, Medication when on) owns its full list: add, edit, move, copy and
  delete. Each area is one screen with predictive back.
- **Every change** (add, edit, move, copy, delete, day state) is written to a **change journal** with a plain-language
  line and a before/after snapshot. It can be reversed from the change bar or from "Today's changes", in any order,
  for 30 days. Reversing is itself a change, so it can be re-done.
- **No destructive gesture.** Nothing is deleted by a swipe, a scroll or a single accidental tap. Deleting is
  deliberate (an item's editor, or selection mode), and never asks "are you sure?" (P9 stands: undo, don't ask).

Goes into design-system §P with D-86.

## Scope
**In**
- H1: new home.
- H2: bottom navigation (Today · Food · Progress · More).
- H3: the Food area (full diary of a day).
- H4: logging a meal without bouncing ("add more", multi-select).
- H5: the change journal + change bar + "Today's changes" + redo.
- H6: no swipe-delete anywhere.
- H7: a one-time "what moved" card.
- H8: copy, accessibility, motion and RTL.

**Out**
- Claude review changes.
- New features in the areas beyond moving the existing ones.
- Tablet layouts.
- Reminders, which the owner said work well ("they remind me of the important things, not too much"). Reminder copy
  and timing don't change.

## User stories
- **US1** As the owner, I open Kalil and in 2 seconds see calories left, water, weight trend and the next step, with
  nothing that can be deleted by mistake.
- **US2** I log a usual food from home in ≤ 2 taps; I log a 4-item meal without being sent back home between items.
- **US3** If something disappears, I see exactly what changed and can put it back, even if it wasn't the last
  thing I did, and even after reopening the app.
- **US4** I can't delete anything by scrolling.
- **US5** After the update, one card tells me where things moved; nothing I used daily is gone.

## Functional requirements

### H1 Home (Today) as a summary
- **FR-H01** Top: one hero, calories left (or over) for the logical day, with the existing ring and protein/water
  mini-rings. The date switcher stays (past days open read-only summaries; editing a past day happens in its area).
- **FR-H02** Below it, one **area card** per area, all the same visual weight, in a fixed order: Food, Water,
  Weight, Movement, then Medication (only when the module is on, P13). Each card has:
  - a title and a one-line summary (Food: „בוקר 410 · צהריים 620 · ערב —“; Water: „1.2 מתוך 2.5 ל׳“; Weight:
    trend and last weigh-in);
  - **one quick action** that never changes under the thumb (Food: always „+ הוסף“ → Add food, search focused;
    Water: „+<last drink>“ like 1.8 (round 5 Q2); Weight: „שקילה“; Movement: „+ אימון“). The one-tap usual lives on the next-step card (FR-H03);
  - tap anywhere else on the card → that area.
- **FR-H03** The existing next-action hero ("what now") stays as the **one** prominent prompt (the owner likes the
  reminders). When a meal is due it shows the usual **by name**: „כרגיל: סלט עוף · 540“ (1 tap logs it) + the text
  action „משהו אחר“ (→ Add food for that meal). From 14:00, when no meal is due, it shows the 1.8 craving chip
  „בא לי לנשנש“ (`TodayRules.cravingChip`); the 10-minute check-in sheet is hosted app-wide, not only on Today. The other banners collapse into **one status line** ("2 things need attention ›") that opens a sheet.
  Backup-broken stays an inline banner (data safety, P6).
- **FR-H04** Home contains **no** entry rows, no swipe, no delete, no selection mode, no per-entry ⋮.
- **FR-H05** The "+" FAB lives in **Food only** (tap = the add sheet, long-press = Claude, D-68/D-71 unchanged). Home has
  no FAB (owner decision 2026-12-03, round 3): the Food card's „+ הוסף“ opens **Add food directly** (owner, round 4), scoped to the
  current meal, search focused; the full "+" sheet stays on the Food FAB. Home keeps one tool per job (P11).
- **FR-H06** The day footer (close the day, D-74) stays on home: it is a summary action, not an edit list.

### H2 Navigation
- **FR-H10** Bottom bar: **היום · אוכל · התקדמות · עוד** (Today · Food · Progress · More). "Diary" (the history
  calendar) merges into Food (a calendar button in its top bar). Claude moves to More, plus the FAB long-press, which
  is unchanged. Water, Weight, Movement and Medication open from their home cards and from More.
- **FR-H11** Each area is a real navigation destination: predictive back on Android 14+, back → the tab it came
  from, and state survives process death.
- **FR-H12** Deep links and notification actions that today open Today with an edit request open the right area
  instead (e.g., "log lunch" → Food › lunch).

### H3 The Food area
- **FR-H20** One screen per day: meals as sections (header with total, „+ הוסף“), compact rows (name · amount ·
  kcal; photo thumbnail when present). It is **not** MyFitnessPal's 2026 large cards (research-home-undo §1).
- **FR-H21** Day switching by arrows and by swipe on the **header only** (never on rows); a calendar button opens
  the history calendar (today's Diary).
- **FR-H22** Tap a row → the shared ItemEditor (007), which holds edit, move to meal, copy and **„מחק“**.
  Long-press → selection mode (004), with bulk move, copy and delete.
- **FR-H23** Everything that lives on Today's meals now (usual chips, „צלם לאחר כך“, skipped lines, pending photos,
  close-the-meal, „כמו אתמול“) moves to the Food area **unchanged in behaviour** (function table below).

### H4 Logging without bouncing
- **FR-H30** After saving one item (search, manual, barcode, quick calories, My foods), the user **stays** in the
  add flow for the same meal: the search clears, and a **meal tray** at the bottom reads „בוקר: 2 פריטים · 410 קק״ל
  — סיום“. „סיום“ goes back to where the flow started (home or Food). Back does the same, and nothing is lost:
  items are saved as they are added.
- **FR-H31** **Multi-select** on the usual, recent and My foods lists: a "+" on each row adds it with its default
  portion to the tray immediately (one tap per item). Tapping the row opens the amount step as today.
- **FR-H32** Each tray item can be removed from the tray (an ✕ that is a journaled delete with Undo, H5).
- **FR-H33** Claude imports and „כמו אתמול“ keep their current one-step flows (they already log a whole meal).

### H5 Change journal, change bar, history, redo
- **FR-H40** **Journal.** Every user-visible write to food entries and items, water, weight, workouts, day state,
  medication doses and side effects goes through one writer (`ChangeWriter`). Inside the same transaction as the
  write, it records a `change_journal` row: `id`, `at`, `logicalDay`, `area`, `kind`
  (ADD/EDIT/MOVE/COPY/DELETE/DAY/REVERT), `summary` (locale-free, rendered at display time), `before` (JSON
  snapshot), `after` (JSON snapshot), `revertsId` (nullable), `groupId` (one user action touching several rows =
  one group). The existing `UndoEvent`/`SideEffects` data is the snapshot source; no write path is lost (G-5).
- **FR-H41** **Reverse = a new change.** Reversing a group writes the `before` state back in one transaction (only if
  the rows still match `after` in content, A-2; otherwise it shows „<name> נערך אחרי זה, אז אי אפשר לבטל מכאן“ with
  „פתח“, which opens the item — D11-21) and records a REVERT
  change. Reversing a REVERT is **redo**. Order doesn't matter: any group can be reversed while its rows are
  unchanged since.
- **FR-H42** **Change bar.** After any change, a slim bar docks above the bottom navigation, in every area and on
  home: an icon, the plain sentence („נמחק: יוגורט · 150 קק״ל“), **„בטל“**, and **„שינויים (4)“**. It stays until:
  - the next change replaces it;
  - the user taps ✕;
  - a new logical day starts.

  It **stays across tabs** (owner, round 4): delete in Food, go to Today, and „בטל“ is still there.

  It does **not** time out. After „בטל“, it turns into „הוחזר לנשנוש: יוגורט“ with the effect verb („מחק שוב“, „הוסף שוב“) and the restored row scrolls into
  view with a 2-second highlight.
- **FR-H43** **Today's changes („שינויים“).** A sheet (from the bar, from each area's top bar 🕒 and from More › „שינויים“) lists the
  logical day's changes, newest first, in plain sentences grouped by time („12:40 · נמחק: יוגורט · 150 קק״ל ·
  [בטל]“). A day picker shows the last 30 days. Reversed changes show „בוטל ב-12:42“; the revert row carries the effect verb („מחק שוב“, „הוסף שוב“).
- **FR-H44** **Recently deleted** (DR-04) becomes a filter of this sheet („רק מחיקות“); the separate screen stays
  as an entry in More for people who know it.
- **FR-H45** **Retention.** Journal rows are kept 30 days (the Recently-deleted window, DR-04; tombstones themselves are kept forever, D-40) and pruned in the daily worker.
  The journal is **device-only**: not in Kalil's backup file and not in the data repo (it contains snapshots, so for
  the medication module P13/D-79 apply too). Android Auto Backup copies the whole database file, so the journal goes
  with it like every other table. After a restore it starts empty, with a „השחזור החליף את הנתונים — שינויים מלפני כן
  לא זמינים“ line.
- **FR-H46** **Process death and restarts.** The bar's last change and the history survive killing the app (they
  are rows, not memory).
- **FR-H47** Changes coming from outside the UI (notification actions, widgets, Health Connect weights) are journaled
  too, with their source line in „שינויים“ („מהתראה“, „מהווידג׳ט“, „מ-Health Connect“), so "what happened" is always
  answerable. Amended (drift D11-14, A-5/A-12): a Claude import is made in the app (source APP; A-5 dropped the outbox
  importer) and background changes never replace the bar; `CLAUDE`/`SHORTCUT` stay in the enum, unused in 1.9.

### H6 No destructive gestures
- **FR-H50** Remove `SwipeToDismissBox` from entry rows and drink rows (G-1), and the one-tap trash icons for
  weigh-ins and workouts in Progress (round 5 Q4). Delete = the editor's „מחק“, selection
  mode, or the TalkBack custom action. All of these are journaled with Undo.
- **FR-H51** A lint/test guard: no `SwipeToDismissBox` with a delete outcome anywhere in `ui/`.

### H7 After the update
- **FR-H60** First open after 1.9.0: one dismissible card on home, „מסך „היום“ התחדש“: „היומן המלא עבר ללשונית „אוכל“,
  ו-Claude עבר ל„עוד“. כבר שום דבר לא נמחק בגלילה, וכל מה שתרשום אפשר לבטל 30 יום.“ + „הראה לי“ (3 coach steps) / „הבנתי“.
  Shown once, whenever the data is from before 1.9 (an in-place update **or** a restore; never on an empty fresh
  install; round 5 Q6, A-16) (copy.md).
- **FR-H70** All new strings in en + iw, „…“ quotes, bidi-isolated names and numbers (P7), supportive tone. No spec
  ids in copy.
- **FR-H71** TalkBack: the change bar is a polite live region that reads its sentence once. „בטל“ and the effect verb are
  real buttons. Area cards read "Food, 1,030 kilocalories, 3 meals, button".
- **FR-H72** 48 dp targets; the change bar works at 200 % font (it wraps to two lines and never truncates the
  sentence); landscape scrolls.
- **FR-H73** Motion: shared-element transition from an area card to its area. The highlight of a restored row
  respects "remove animations".

## Tap budgets (P10)
| Job | Today (1.8) | 1.9 target |
|---|---|---|
| Usual food for the current meal, from home | 1 (chip) | **1** (next-step card „כרגיל: <name>“ when the meal is the next step); else **2** (Food tab → meal chip) |
| Known food by search, from home | 3 | **2** (Food card „+ הוסף“ opens Add food with search focused → "+") |
| 4-item meal from search | ~4 × 3 = 12 + returns | **≤ 9** (Food card „+ הוסף“ or the Food FAB, then 4 × (search/+), then Done) |
| Cup of water from home | 1 | **1** |
| Weigh-in from home | ~2 | **≤ 2** |
| See what I ate today | 0 (on home) | **1** (Food tab), plus a glance at the Food card summary |
| Undo the last change | 1 within 6 s | **1, any time until the next change** |
| Undo an older change | Settings › ⋮ › Recently deleted (deletes only) | **2** (bar „שינויים“ → „בטל“) |

## Success criteria
- **SC-H1** A scripted diagonal scroll over a day with 20 entries deletes nothing (QA F60).
- **SC-H2** Every write path in the function table produces exactly one journal group, and reversing then
  re-applying it leaves the touched rows identical in every column except `updatedAt` (property test over all
  kinds; A-9).
- **SC-H3** The tap budgets above hold, measured by UI tests.
- **SC-H4** Every function on 1.8 Today exists in 1.9 at ≤ its old tap count + 1 (function table).
- **SC-H5** Cold start to the first frame of home is not slower than 1.8 (benchmark on the owner's phone).
- **SC-H6** First-time QA shape: a stranger finds where food went, and how to get back a deleted item, without help.

## Risks
- **R60** Moving logging off home adds taps or hides the glanceable list (the MyFitnessPal effect). *Prevent:* FR-H02
  summary line + quick action, SC-H3/H4, the function table.
- **R61** A journal that misses one write path makes "history" lie. *Prevent:* one `ChangeWriter`, G-5 inventory, and
  an architecture test that fails if a DAO write is called outside it.
- **R62** Reversing an old change over newer edits corrupts data. *Prevent:* FR-H41 precondition (rows must equal
  `after`), else open the editor.
- **R63** A big UI move surprises the owner after an auto-update. *Prevent:* H7 card + coach mark; the alpha first.
- **R64** Journal snapshots leak medication data. *Prevent:* device-only, excluded from backup and the data repo, and
  crash-log masking also covers journal reads.

## Decisions (to add to docs/decisions.md)
- **D-86** P14, and home becomes a summary. It amends the 002 bento Today (D-30…) and the 007/008 placement of meal
  chips on Today (D-71): those move to the Food area unchanged.
- **D-87** Bottom bar Today · Food · Progress · More; Diary merges into Food; Claude moves to More (the FAB
  long-press is unchanged).
- **D-88** Change journal: a device-only Room table (schema 6, CREATE only), 30 days, reverse = a new change, redo =
  reverse of a reverse, precondition before reversing.
- **D-89** No destructive gestures: swipe-delete is removed (it amends 004 P8's "two ways": the two ways are now the
  editor and selection mode).
- **D-90** Stay in the meal after adding; the meal tray and multi-select "+".

## Function table (1.8 Today → 1.9)
| 1.8 on Today | 1.9 place | Taps 1.8 → 1.9 |
|---|---|---|
| Meal lists, rows, swipe-delete | Food area (rows, no swipe) | 0 → 1 to see |
| Usual-now chip on the current meal | Next-step card (by name) + Food area meal chips + Add food „עכשיו בדרך כלל“ | 1 → 1 |
| „צלם לאחר כך“ chip | Add food (chip by the Claude row) + Food area meal; launcher shortcut | 1 → 2 (0 via the shortcut) |
| Craving chip „בא לי לנשנש“ (14:00–04:00) + 10-min check-in | Next-step card from 14:00 when no meal is due; "+" sheet; check-in sheet app-wide | 1 → 1 |
| Quick calories „שמור לאוכל שלי“ (FR-M15) | Tray line after a quick log; editor of a nameless entry | 1 → 1 |
| Fasting split hero + fasting screen | Hero on home (stays) + More › „צום“ | same |
| Copy a past meal | Food on a past day: „העתק להיום“ on each meal header | ~5 → 3 |
| Skipped line / „לא אכלתי“ | Food area | 1 → 2 |
| Pending photos line | Hero line on home (stays) | 1 → 1 |
| Water card with drink rows | Water card (+cup) → Water area (rows) | 1 → 1 (+cup) |
| Weight, fasting, movement, medication cards | Their area cards | same |
| Banners (reminders limited, sync, keys…) | One status line → sheet | 1 → 2 to read |
| Backup broken banner | Inline on home (stays) | same |
| Meal-move suggestion, story, spotlight | Status sheet / Progress | same or +1 |
| Close the day footer | Home (stays) | same |
| ⋮ › Recently deleted | Change bar › history, and More | 3 → 2 |
| *Rows added by STEP 0 (`docs/reviews/2026-12-04_011-goldfish.md` §2, A-13):* | | |
| Next action „צלם את <ארוחה>“ → Snap in Claude | Next-step „רשום <ארוחה>“ → Add food, „צלם ב-Claude“ as a small extra when Claude is installed (round 5 Q3); Food card „+ הוסף“ → Claude split row; Food FAB long-press | 1 → 1 (extra) / 2; launcher shortcut 0 |
| Next action `LogMissed(slot)` „רשום <ארוחה>“ | Next-step card, same rule; action = Add food for that slot | 1 → 1 |
| Next action `FastClosesSoon`, `DrinkWater`, `ClaudeNudge`, `Yesterday` (+ lapse card), `SuggestLifeMode` | Next-step card, unchanged (while one of these is the next step the usual is not on home, A-9) | 1 → 1 |
| Avatar menu: Settings, Life mode, Coach, My foods | ⚙ on the Today top bar; Life mode: header chip when on + More; Coach → More › Claude; My foods → More. **As built (1.9.0/1.9.1, drift D191-09):** the avatar menu stays on home as a second way (P8) and is life mode's only entry; More has no life-mode row (questions 2026-12-05 #2, assumed (a), owner to confirm) | 1 → 1; 2 → 2 |
| Life-mode chip on the header | Today top bar when a mode is active | 1 → 1 |
| Consistency chip „השבוע: X מתוך Y“ + sheet (D-77) | Hero | 1 → 1 |
| Rings legend (tap) + day timeline (long-press ring) | Hero, unchanged | same |
| Protein-gap chips + low-intake header (med on, P13) | Hero, unchanged, P13-gated | same |
| Fasting start / end / edit start / edit end + fast history | Hero, all four actions kept; history sheet | 1 → 1 |
| Water tile „+ <last drink>“ (T414a) | Water card pill „+<last drink>“ (round 5 Q2) | 1 → 1 |
| Water sheet: add any drink, remove last, edit, delete, „ערוך כוסות“ | Water area | 1 → 2 (remove last 2 → 3) |
| Steps tile → 7-day sheet | Movement card → Movement area | 1 → 1 |
| Micro-exercise „done“ (one tap) | Movement area, or the workout spotlight on the next-step card | 1 → 2 |
| Workout log (tile/sheet → `WorkoutDialog`) | Movement card „+ אימון“ | 2 → 1 |
| Weight tile → sheet → weight dialog; widget `ACTION_LOG_WEIGHT` | Weight card „שקילה“; widget unchanged | 2 → 1 |
| Spotlight: Claude note → feed; workout spotlight + micro done | Claude note → status sheet; workout spotlight → next-step card | +1 / same |
| "+" FAB sheet from home (Claude, paste, barcode, manual, water, weight, workout, craving) | Home: card pills + Food card „+ הוסף“ (barcode/paste in Add food); full sheet = Food tab + FAB | 1 → 2 |
| Craving before 14:00 via the "+" sheet | Food → FAB → „בא לי לנשנש“ | 2 → 3 |
| Break-fast confirm when logging during a fast | Kept for Add food / tray "+" logs, once per flow (A-28) | same |
| Selection mode: move, copy, delete all, save as My food, select all | Food area, unchanged | 2 → 3 |
| Per-entry ⋮ and tap → `EditEntrySheet` (`editRequest` from Review › Enter manually) | Food row → ItemEditor, and the row's ⋮ (edit, move, copy, delete) is kept (drift D11-20); `editRequest` → `FoodRoute(day)` + editor | 1 → 2 |
| „אל תציע“ on a usual chip + undo | Food meal chips + Add food „עכשיו בדרך כלל“; undo in the bar | same |
| Meal-move card „להזיז?“ + undo | Status sheet; undo via the bar (`meal_window` journaled for this answer only, A-24) | same or +1 |
| Coach marks 0/1/2 + gesture hint | Coach marks re-pointed to the new home (T613); gesture hint deleted | — |
| Days ahead (CR-07: planned meals, ⋮, swipe; new logs go to today) | Home = read-only summary; Food shows and edits planned meals like 1.8, new logs go to today (A-15) | same |
| Celebration overlay | App-wide host | same |
| Med card: due line, „נלקח“ + site chips, 4-week strip, menu, its own undo | Medication card pill „נלקח“ (site chips: a sheet, 1 → 2); strip + menu → Medication area; undo in the bar | 1 → 1 / 2 |
| Delete a food from home (swipe) | Food › row › „מחק“ (owner: no swipe) — the SC-H4 exception, measured against the 1.8 ⋮ path | 2 → 3 |

## Clarifications
### 2026-12-03 (owner, multiple choice)
- Delete: **no swipe at all** (recommended).
- After adding one item: **stay in the meal and multi-select** ("both").
- Knowing what was deleted: a clear undo with a link, and a "deleted today" line. Later refined to:
- Undo design: **a persistent change bar** (recommended), not a timed snackbar. The owner: "the undo is too short,
  you don't realize you made a mistake, then it disappears; it needs a better, architecturally correct solution,
  nicer and more practical".
- Home: **summary + one card per area** (recommended).
- Navigation: **bottom bar Today · Food · Progress · More** (recommended).
- Logging a known food from home: **≤ 2 taps** (recommended).
- Reminders: keep as they are ("they remind me of the important things, not too much"). There was no single annoying
  banner: the complaint was the home screen itself.

### 2026-12-03, second round (owner, multiple choice)
- **OQ-5 Release:** (a) **one v1.9.0** with everything, after the 1.8.1 launch fixes (`specs/010-launch-readiness/`).
- **OQ-6 Look:** (a) **mockups first**, approved by the owner before any UI is built. A first draft is in
  [mockups.html](./mockups.html) (T600). The builder refines it and asks the owner to approve it.
- **OQ-2 Water:** (a) **its own Water area**, opened from the Water card. +cup stays one tap on home.
- **OQ-1 Journal after a restore:** the answer was ambiguous ("yes, one…"), so the recommended (a) is recorded: the
  journal is device-only and starts empty after a restore, with an explaining line. *The builder confirms with the
  owner in one multiple-choice question before T602.*
- **OQ-3 / OQ-4** (not asked, recommended defaults): past days on home are a read-only summary, editing happens in the
  area; the change bar also shows on home after a change made in an area, until dismissed.
- Owner instruction: another agent (the builder) builds this. Everything it needs is in this folder, and the brief is
  `ops/launch-and-calm-home-prompt.md`.

### 2026-12-03 (third round)
- **C4 How long the change bar stays (design-research C4):** the owner chose **until he closes it**. It goes only on
  the next change, ✕, a tab switch or a new logical day (round 4: a tab switch no longer hides it); there is no time limit, on home or anywhere else.
- **FAB on home (design critique, 2026-12-03):** at rest the FAB covered the quick action of the card behind it (and
  the Food card's „+ הוסף“ at large text), and it duplicated that action. The owner chose **no FAB on home**; FR-H05
  updated. Snap in Claude stays one long-press away in Food, in the add sheet and in the launcher shortcut.

### 2026-12-03 (fourth round: fresh flow review `docs/reviews/2026-12-03_011-flow-review.md`)
- **Food card „+ הוסף“** opens **Add food directly** (search focused, current meal); the "+" sheet stays on the Food FAB.
  A known food from home = 2 taps (owner, recommended).
- **Change bar across tabs:** it **stays on every tab** until ✕, the next change or a new day (owner, recommended).
  FR-H42 and ux-flows §6.3 updated.
- Architect decisions from the review (no owner choice reversed): the usual lives on the next-step card by name; the
  craving chip returns there from 14:00; Add food follows 007 (MealPicker, „עכשיו בדרך כלל“/„שלך“, Claude split row,
  „חפש מזון או הקלד קלוריות“, barcode in the field); focus and tray rules, the amount step, item vs entry, effect verbs
  in history, and the copy fixes are in ux-flows §13 and copy.md.

### 2026-12-03 (T600: mockups approved)
- The owner approved the 15 screens in [mockups.html](./mockups.html) (multiple choice: "approve, go ahead"). These
  screens are the visual reference for T604–T612. Next: STEP 0 Goldfish, then the build after 1.8.1.

### Round 5 (2026-12-04, owner, all (a); questions Q1–Q8 of the STEP 0 review)
- **Q1 Background changes:** changes that don't come from a tap in Kalil (Health Connect, a notification button, the
  widget or the Quick Settings tile) go only to „שינויים“, with their source. The bar keeps the user's last in-app
  change (A-12).
- **Q2 Water quick button:** stays „+<last drink>“ like 1.8 (e.g. „+330“), not a default cup.
- **Q3 No usual / no Claude:** when a meal is due and there is no usual, the next-step card shows „רשום <ארוחה>“ → Add
  food for that meal; „צלם ב-Claude“ is a small extra only when Claude is installed (fixes pre-launch K-11; A-14).
- **Q4 One-tap trash icons in Progress:** removed for weigh-ins and workouts; delete from the row's editor, with
  „בטל“ in the bar (A-27).
- **Q5 = OQ-1 (a):** the journal starts empty after a restore, with one info line in the sheet.
- **Q6 „מה זז“ card:** shows whenever the data is from before 1.9 (an in-place update or a restore), never on an empty
  fresh install (A-16).
- **Q7 K-24:** fixed in 1.9: on the welcome screen „התחל“ is primary and „שחזר מגיבוי“ secondary.
- **Q8 Past-day changes:** a change is listed under the day it was **made** (`madeDay`), with „מאתמול“ / a day label
  for the day it affects (A-3).
- **Release (owner 2026-12-04):** no public release now. T614 builds a local beta (`KALIL_CHANNEL=beta`, next run number
  114 per `ops/local-release.md`) sent as a chat file; the D-92 Actions release stays for later (A-11 replaced).

### Round 5 addendum (2026-12-04, owner, binding)
- **C1 Past-day changes in both lists (refines Q8):** a change to a past day appears in „שינויים“ of **today** (the
  day it was made, `madeDay`) **and** in that past day's own list (`logicalDay`, and `toDay` for a move/copy). The
  journal keeps both days (A-3); the sheet's query returns a group when either matches, once (de-duplicated). Applied in
  T606 (`ChangeGroups.onDay`).
- **C2 Delete from the editor (refines Q4):** the trash icons in Progress stay removed, but delete stays possible from
  inside the editor (the item editor, the weigh-in editor, the workout's sheet), with the same „בטל“ through
  `ChangeWriter`. Applied in T604 (`WeightDialog.onDelete`, the workout sheet's „מחק“; test
  `T604DeleteFromEditorTest`: the editor's delete writes one journal group and its revert brings the row back).

### 2026-12-04 (owner, binding: close-day Undo and D-94)
- **Close-day sheet „בטל“ (T605 question):** (a) the sheet keeps its own „בטל“ line. After the sheet closes, the change
  bar shows that same change once; there are never two Undo surfaces for one change at the same time and never two
  journal groups for it.
- **D-94 A closed day locks food (amends 008).** Reason (owner): closing is a commitment, "the kitchen is closed"; it
  helps stop night snacking, so reopening must be a conscious act.
  - On a closed day (any state: complete, partial, fasted) food cannot be added, edited, deleted, moved or copied
    **into** it. In place of „+ הוסף“ the Food area shows „היום סגור ✓ · פתח מחדש“.
  - „פתח מחדש“ = one tap, written through `ChangeWriter` to „שינויים“, revertible; after reopening the day can be closed
    again. The close itself can be undone (in the sheet and in the bar).
  - Food arriving from outside for a closed day (Claude import, „צלם לאחר כך“, a notification, the widget, „העתק
    להיום“, the launcher shortcut, a move/copy from another day) is never saved silently and never lost: Kalil asks
    „‹יום› סגור. לפתוח אותו ולהוסיף?“ (open and add / cancel); cancel keeps the item where it was (a pending photo
    stays pending, a Claude block stays importable). F1-37 (1.9.1): the question always names its day, e.g. „יום שבת ·
    7.11 סגור. לפתוח אותו ולהוסיף?“.
    The widget and the quick-settings tile cannot ask: a calorie cup there on a closed day writes nothing and posts a
    notice „היום סגור, אז המשקה לא נשמר. הקש כדי לפתוח את קליל, ושם תוכל לפתוח את היום ולהוסיף אותו שוב.“
    (`drink_not_saved_day_closed`, F1-21 / F1-61); its tap opens Kalil — the ask shows there while the phone still
    keeps it in memory, else he adds the cup again (1.9.1 finish, D191-03).
  - Only food locks: plain water, weight and movement stay open (a drink with calories locks — see the follow-ups below).
  - Enforced in one place (the food write path) plus the UI, so no entry point bypasses it. Task T612a.

### 2026-12-04 (owner, binding: D-94 follow-ups)
- A drink with calories (juice, milk, a latte — the water row's linked food entry) **locks like food** on a closed day
  and asks „‹יום› סגור. לפתוח אותו ולהוסיף?“; plain water stays open. This also covers a meal that holds a drink item.
- A meal action inside a notification on a closed day writes nothing; the ask waits until Kalil opens while the phone
  still keeps it in memory — else he taps the action again (owner (a) 2026-12-04; drift D11-16).

### 2026-12-04 (owner, binding: drift rulings D11-03, D11-05, D11-07, D11-08; D-94 follow-ups 2)
- **D11-03 Undo, redo and restore into a closed day ask.** An undo, a redo („הוסף שוב“) or a restore from „נמחקו
  לאחרונה“ that would put food into a closed day asks „‹יום› סגור. לפתוח אותו ולהוסיף?“ like any food entering a closed day.
  The rule (`DayLock.lockedDay`): a revert is blocked only when the day **remains closed at the end of its group**. A
  revert that opens the day (the undo of a close, including a close that logged estimated food in the same group)
  always passes, and so does the redo of a close. After „פתח והוסף“ the revert runs once.
- **D11-08 A closed day's meal ⋮** shows only „פתח מחדש כדי לערוך“ and „העתק להיום“ (the copy is hidden when the closed
  day is today). No delete, edit or move on a closed day's rows until it is reopened.
- **D11-05 My foods:** a delete/archive/restore or an edit of a food, and the quick save to My foods, show their Undo in
  the change bar only (no snackbar). A snackbar that belongs to „אל תציע“ stays (R18).
- **R10 (D11-07) The fast stays out of the journal in 1.9:** start, end and the time edits of a fast are not journaled;
  the fast's own controls (end, edit start, edit end) are its Undo. A-2's last sentence and D-88 are amended.
- **R18 (D11-07) „אל תציע“ keeps its snackbar Undo** (a suggestion setting kept on the device, not a data change), in
  Food and in Add food. A-10's „אל תציע“ → bar entry is amended.
- **R4 A weigh-in Undo on a re-weighed day is refused:** an Undo that would bring back a weigh-in while the day already
  has a newer one shows „נערך אחרי זה“ with „פתח“ and writes nothing (`ONE_LIVE_PER`).

### 2026-12-05 (owner, multiple choice, binding)
- D11-06 Food rows: **(a)** one row per meal entry in 1.9.0; one row per item in 1.9.1 (its own task, screenshots to
  approve). → Moved to 1.9.2 (owner brief 2026-12-05: 1.9.1 is a finish pass). **Built in 1.9.2 (012 T629).**
- D11-10 T609 add-flow details (edit inside the tray, barcode in the field, „סרוק עוד“, highlight on return):
  **(a)** in 1.9.1. → Moved to 1.9.2 (owner brief 2026-12-05). **Built in 1.9.2 (012 T630).**
- T611 backup-broken banner: **(a)** at the top of home while backups are broken.
- T612 the 1.8 day list: **now, in 1.9.0** — Food's 📅 „ימים קודמים“ opens the existing day list (full screen, no
  new design; it keeps its calendar icon; a tapped day opens on Food). No 1.8 job may be lost (SC-H4).
- More row name: **(a)** „האוכל שלי“ everywhere.
- Process rule: builders never wait for an answer — take the recommended option, log it, ask all in one round at the
  end (CLAUDE.md, owner 2026-12-05).
