# QA flows: calm home, safe changes (011), F60–F65

Method: `docs/qa-strategy.md`. Each flow runs in the seven shapes (good, bad, mixed, edge, interruption, recovery,
first-time). Input realism (D-48): real touches and gestures, per-keystroke typing, Hebrew and English, 200 % font,
TalkBack. Register every case in `qa_coverage.py` (planned → passed).

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| **F60 Scroll never deletes** | Scroll a day of 20 entries up and down | Fast diagonal flings at 30°, 45° and 60° over rows (Compose `swipe` with x+y) | Scroll while the change bar is visible | 360 dp, 200 %, RTL; a TalkBack scroll gesture | A call arrives mid-scroll | n/a | A stranger scrolls the Food area: no "delete" affordance appears on a gesture |
| **F61 Delete → see → undo → redo** | Editor „מחק“ → the bar names the item → „בטל“ → the row is back and highlighted → the effect verb „מחק שוב“ → gone again | „בטל“ after the row was edited elsewhere → „השתנה מאז“ path | Delete 3 in selection mode = 1 group, 1 sentence, one undo restores all 3 | Delete the last item of a meal with a pending photo; delete on a past day | Kill the process between delete and undo; rotate; switch tabs (the bar stays on every tab; history has it too) | Reopen the app → the history shows the delete → undo works | A stranger who deleted by mistake finds it again without help (SC-H6) |
| **F62 Undo an older change** | 5 changes, undo the 2nd from the sheet | Undo a group whose row was changed since | Undo an edit, then redo, then undo the earlier add | Undo across the 04:00 day start; undo a change from 29 days ago; a 31-day-old change is gone | Revert during a backup run (one transaction, A-1; no DataMutex) | After a restore the history starts empty with its line | — |
| **F63 Meal tray** | Search → add 4 items → „סיום“ → back where started; totals right | Back halfway: items stay saved; the tray ✕ removes one with Undo | Mix search, a usual "+" and quick calories in one tray | 20 items; 0 kcal items; a Claude import mid-flow | Process death inside the add graph: the tray rebuilds from the DB | Restart the flow → the tray shows today's items for that meal | A stranger logs a 3-item lunch in ≤ 9 taps |
| **F64 Outside sources are journaled** | Notification „נלקח“, quick drink, weigh-in reply, Claude outbox, Health Connect weight each appear with their source | A duplicate notification tap → one group (idempotent) | A drink from a notification + one in-app, undo each separately | Module off: med changes are hidden from the sheet but still revertible after on | The receiver runs while the app is closed | Undo a notification change from the app | — |
| **F65 New home + navigation** | Home: hero + cards; each card opens its area; quick actions within their tap budgets | A 1.9 deep link (ux §10: OPEN_FEED → More › Claude; there is no "log lunch" link) | Med module on/off: the card appears/disappears (P13) | Past day on home = read-only summary | Predictive back from each area; process death in an area | The "what moved" card shows once, never again | A stranger finds yesterday's lunch and the water history |

## Regression pins (before anything moves, SC-H4)
For each row of the spec's function table: one UI test on 1.8 that records the path and tap count. The same test is
then edited only in its navigation steps for 1.9, and asserts tap count ≤ old + 1. Built (T608, drift D11-01): the
1.8 counts are `T608FoodAreaTest.Pin18` (measured on 1.8 Today at 08f228e) and the spec's function table (checked
against 1.8 at eace9361); the 1.9 tests start on home and count every tap — the table is under § SC-H4 below.

## Case catalog (011 QA, coverage-checked; drift D11-01)

Every cell above as a numbered case. [A] = an automated test whose name carries the id (`F60_G1`); [D] = a device
step in `ops/manual-tests.md` › "QA pass 1.9.0". `python3 android/scripts/qa_coverage.py --check` reads this list.
A tap is one performed action (P10): a tap, a long-press or a "+"; typing a search and scrolling are not taps.
Changes since the matrix was written: F62 has no DataMutex (A-1: a revert is one Room transaction, like any change);
F65's deep link is the 1.9 list in ux §10 (there is no "log lunch" link); a Claude import is an in-app change
(source APP — D11-14).

## F60 — Scroll never deletes (FR-H50, FR-H51, SC-H1)
- **G1** [A] SC-H1: a day of 20 entries on Food, the list flung up and down (fast full-height swipes) → all 20 stay,
  no journal row is written, no Undo is offered.
- **B1** [A] SC-H1: diagonal flings at 30°, 45° and 60° from the horizontal over each of the 20 rows, both ways
  across and along, slow and fast → nothing deleted, nothing journaled.
- **B2** [A] The 1.8 delete gesture — full horizontal swipes and flings both ways, and steep diagonals — over every
  row → nothing deleted, no Undo.
- **M1** [A] Scrolling and scrubbing while the change bar shows a change → nothing deleted or journaled; the bar still
  shows its sentence.
- **E1** [A] English (LTR) at 360 dp and 200 % font: flings, swipes and 30°/45°/60° diagonals → nothing deleted.
- **E2** [A] Hebrew (RTL) at 360 dp and 200 % font: every gesture → nothing deleted.
- **E3** [A] On Food, sideways drags and flings over rows change no day and delete nothing (the day swipe lives on
  the header only, FR-H21).
- **E4** [A] FR-H51 source rule: no swipe-to-dismiss and no one-tap trash icon on a data row anywhere in `ui`.
- **E5** [D] TalkBack on: scroll the Food list with the two-finger gesture → nothing is deleted.
- **I1** [D] A phone call arrives while scrolling Food; end it → Food as it was, nothing deleted.
- **U1** [A+D] Delete keeps one visible way (⋮ → „מחק“ = 2 taps) and a TalkBack action; home has no entry row, no
  delete and no row menu (semantics scan). Device: a stranger scrolls Food and finds no gesture that deletes.
- **R1** [A] After the fling session the process dies → Food reopens with the same 20 entries, the journal has nothing new, and the rebuilt bar shows the same newest add. *(added 1.9.1 finish)*

## F61 — Delete → see → undo → redo (FR-H40…H45, SC-H6)
- **G1** [A] „מחק“ → the bar names the item → „בטל“ → the row is back → „מחק שוב“ → gone again.
- **G2** [A] R3: the editor's delete offers its Undo in the bar (the change's group), never a snackbar.
- **G3** [A] SC-H3: undo the last change is one tap on the bar, a minute later too (no timeout).
- **B1** [A] „בטל“ after the row was edited elsewhere → the bar says it was edited after this and writes nothing.
- **B2** [A] R11: a double tap on the bar's „בטל“ undoes once — never an undo and a redo.
- **M1** [A] Three entries deleted in selection mode → one journal group, one sentence („Deleted 3 items“), one
  „בטל“ brings all three back.
- **E1** [A] A delete on a past day made today → the sentence names that day („מאתמול“ / d.M, D11-02).
- **E2** [D] Delete the last item of a meal that still has a photo waiting → the bar names it, „בטל“ brings the item
  back and the photo is still waiting.
- **I1** [A] No timeout: a minute later, and after a process death, the same bar and its „בטל“ work.
- **I2** [A] One bar for the whole app (KalilApp hosts it once): a change in any area shows on it, whichever tab is
  open.
- **I3** [D] Rotate the phone while the bar shows a delete → the same sentence, „בטל“ works.
- **R1** [A] A 1.9 delete restored later (Recently deleted) comes back as the revert of its group.
- **U1** [D] SC-H6: a stranger deletes a meal "by mistake" and gets it back without help.
- **U2** [A] SC-H6: a deleted item comes back from home in 2 taps (the bar's „שינויים“ → its „החזר“), and an older
  change is undone in 2.

## F62 — Undo an older change (FR-H42…H46, A-1, T607)
- **G1** [A] Five changes; the 2nd is undone from the bar's „שינויים“ in 2 taps — only it; the other four stay.
- **G2** [A] A food log is one FOOD ADD group from the app, and its Undo event carries that group.
- **B1** [A] Undo a group whose row was changed since → refused, nothing written; the row offers „פתח“, which opens
  that row.
- **M1** [A] Undo reverts the group as a REVERT group; reverting that is the redo; an older change undoes while newer
  ones exist (a refused one writes nothing).
- **E1** [A] A change made today to a past day lists under today and under that day.
- **E2** [A] T607: 29-day-old groups stay, 31-day-old ones go; a second prune changes nothing.
- **E3** [A] T607: the cut-off follows the clock — a day later the 29-day group is past 30 days and goes.
- **E4** [D] Log at 03:55; after 04:00 open „שינויים“ › „אתמול“ and „הסר“ it → it goes, and today's list is unchanged.
- **I1** [A] A-1: nested changes join the outer group; a revert is one transaction (no DataMutex).
- **I2** [D] Settings › Backup › Back up now, and while it runs undo a change from „שינויים“ → both finish; the backup
  holds the data either before or after the undo, never half.
- **R1** [A] After a restore the history starts empty with its info line; „רק מחיקות“ and an empty day read right.
- **R2** [A] v5 → v6: every real-shaped v5 row survives; the change journal is new and empty.
- **U1** [A+D] First look at „שינויים“: the Today / Yesterday / More days chips and the 30-day line; each row's button says what it does with the change named for TalkBack; this morning's breakfast among five changes is removed in one tap, the rest stay; en + he. Device: a stranger undoes this morning's breakfast without help. *(added 1.9.1 finish)*

## F63 — Meal tray (FR-H30…H33, ux §9, §13)
- **G1** [A] Four items via search and "+": the screen stays, the tray counts them, „סיום“ leaves with all saved,
  ≤ 9 taps.
- **G2** [A] A second "+" on the same row adds another portion and shows ×2.
- **G3** [A] Quick calories: line 2 offers Undo and „שמור לאוכל שלי“.
- **G4** [A] From Food: manual entry returns to Add food; „סיום“ returns to Food.
- **G5** [A] From Today: „סיום“ returns to Today.
- **B1** [A] (as I1) Back halfway: what was added is already saved.
- **M1** [D] One tray mixing a search "+", a „עכשיו בדרך כלל“ "+" and quick calories → three lines, one total, each
  removable with Undo.
- **E1** [A] A step with no Add food under it (opened from the sheet) returns to its origin.
- **E2** [D] 20 items in one tray, two of them 0 kcal, and a Claude import shared in mid-flow → the tray and the
  totals stay right; the import lands in its meal.
- **I1** [A] Back halfway: what was added is already saved, nothing is lost.
- **I2** [A] Process death mid-flow: the items are saved and the tray rebuilds from the database.
- **R1** [A] The tray's ✕ is a journaled delete: line 2 says so and its Undo brings it back.
- **R2** [A] Opening the flow again shows today's items for that meal (the tray is read from the database).
- **U1** [A] SC-H3: a 4-item meal from home — „+ הוסף“, four "+", „סיום“ = 6 taps (budget 9), back on home.

## F64 — Outside sources are journaled (FR-H47, A-5, A-10, A-20)
- **G1** [A] A-5: the source comes from the entry point (a widget drink → WIDGET, a notification check-in →
  NOTIFICATION).
- **G2** [A] A-20: a Health Connect sync run is one group with its source.
- **G3** [A] A-10: a notification's own Undo reverts the change that wrote the row; a pre-1.9 row keeps the old path.
- **B1** [A] The same notification action tapped twice → one drink, one group, source NOTIFICATION.
- **M1** [A] A drink from a notification and one in the app → two groups with their sources; each undoes on its own.
- **E1** [A] D-80: with the module off, a medication change is hidden from the bar.
- **I1** [A] A-4: every write path (receivers included) writes inside a change — no stray write reaches a journaled
  table.
- **R1** [A] A notification's change is undone from the app („שינויים“ › „הסר“) — the in-app one stays.
- **U1** [A] The first change that came from outside the app (a cup from a notification) reads „מהתראה“ / "From a notification" in „שינויים“; en + he. *(added 1.9.1 finish)*

## F65 — New home + navigation (FR-H01…H12, H60, SC-H3, SC-H4)
- **G1** [A] Home: hero + area cards; the Food card's summary and „+ הוסף“, the Water pill; a card tap opens its area.
- **G2** [A] FR-H10: the bar is Today · Food · Progress · More — no Claude or Diary tab.
- **G3** [A] SC-H3, each budget driven from home with real taps: usual 1, known food by search 2, 4 items ≤ 9 (6),
  a cup 1, a weigh-in 2, see today's food 1, undo the last change 1, undo an older one 2.
- **G4** [A] SC-H4: every job of 1.8 Today at ≤ its 1.8 taps + 1, driven from home (table below).
- **B1** [A] ux §10: OPEN_FEED opens More › Claude, and Back returns to More.
- **M1** [A] P13: the medication area exists only while the module is on; home's one medication card follows the
  switch.
- **E1** [A] A past day on home is a read-only summary: only Food's „+ הוסף“, which adds to that day.
- **E2** [A] FR-H04: home has no entry row, no delete and no row menu.
- **I1** [A] An area returns to where it was opened from; Back on a tab root goes to Today; Back on Today leaves.
- **I2** [D] Predictive back (gesture navigation) from each area shows where it goes; a process death inside an area
  reopens that area.
- **R1** [A] A-16: the "what moved" card shows once after an in-place update; „הבנתי“ ends it for good.
- **U1** [D] A stranger finds yesterday's lunch and today's water history without help.
- **U2** [A] FR-H60: „הראה לי“ walks the three tips, in his language.

## SC-H4 — every 1.8 Today job at ≤ its 1.8 taps + 1 (F65 G4)

Taps to finish the job (open a tool = the tap that opens it). 1.8 counts: `T608FoodAreaTest.Pin18` (measured on 1.8
Today, 08f228e) and the spec's function table, checked against 1.8 at eace9361 (`TodayScreen.kt`: avatar menu
:1290–1325, tile sheets :1795, `DetailSheets.kt` :105/:129). "Same" rows are the 1.8 composables, still on 1.9 home;
their own tests run on 1.9.

| Job | 1.8 path → taps | 1.9 path → taps | Test |
|---|---|---|---|
| See today's food | on home → 0 | Food card → 1 | `F65HomeBudgetTest` F65_G3 see what I ate |
| Usual food for the current meal | meal chip → 1 | next-step „כרגיל“ → 1 | `F65HomeBudgetTest` F65_G3 usual; `T611HomeTest` A-14 |
| Known food by search | +, search, + → 3 | Food card „+ הוסף“, + → 2 | `F65HomeBudgetTest` F65_G3 known food |
| 4-item meal | ~12 | „+ הוסף“, 4 × +, „סיום“ → 6 | `F65HomeBudgetTest` F63_U1 |
| Cup of water | tile + → 1 | Water pill „+<last>“ → 1 | `F65HomeBudgetTest` F65_G3 cup |
| Coffee cup / remove last drink | sheet → 1 / 2 | Water area → 2 / 3 | `T610WaterAreaTest` F65_G4 |
| Weigh-in | tile, „שקול“, save → 3 | „שקילה“, save → 2 | `F65HomeBudgetTest` F65_G3 weigh-in |
| Workout log | tile, „רשום אימון“ → 2 | „+ אימון“ → 1 | `F65HomeBudgetTest` F65_G4 workout |
| Delete an entry | ⋮, „מחק“ → 2 | Food card, ⋮, „מחק“ → 3 | `T608FoodAreaTest` F65_G4 delete |
| Edit an entry | row → 1 | Food card, row → 2 | `T608FoodAreaTest` F65_G4 edit |
| Move to another day/meal | ⋮, move, day, meal → 4 | Food card + the same → 5 | `T608FoodAreaTest` F65_G4 move |
| Copy to another day | 5 | Food card + the same → 6 | `T608FoodAreaTest` F65_G4 copy to tomorrow |
| Copy a past meal to today | ~5 | Food card, ‹, „העתק להיום“ → 3 | `T608FoodAreaTest` F65_G4 copy a past meal |
| Selection: delete a meal | hold, „מחק“ → 2 | Food card, hold, „מחק“ → 3 | `T608FoodAreaTest` F65_G4 selection |
| Same as yesterday | chip → 1 | Food card, chip → 2 | `T608FoodAreaTest` F65_G4 same as yesterday |
| Undo a skipped meal | line → 1 | Food card, line → 2 | `T608FoodAreaTest` F65_G4 skipped |
| Yesterday's food | ‹ → 1 | Food card, ‹ → 2 | `T608FoodAreaTest` F65_G4 yesterday |
| A photo waiting for details | row → 1 | Food card, row → 2 | `T608FoodAreaTest` F65_G4 photo waiting |
| „צלם לאחר כך“ | chip → 1 | Food card, chip → 2 | `T608FoodAreaTest` F65_G4 snap later |
| Undo the last change | snackbar → 1 (6 s) | bar „בטל“ → 1 (any time) | `F65HomeBudgetTest` F61_G3 |
| Get a deleted item back | avatar, „נמחקו לאחרונה“, restore → 3 | bar „שינויים“, „החזר“ → 2 | `F65HomeBudgetTest` F61_U2 |
| Undo an older change | not possible (deletes only) | bar „שינויים“, „הסר“ → 2 | `F65HomeBudgetTest` F62_G1 |
| Craving from 14:00 | chip → 1 | next-step → 1 | `T611HomeTest` F65_G4 FR-H03 |
| Next action „רשום/צלם <ארוחה>“ | 1 | next-step → 1 | `T611HomeTest` F65_G4 A-14 (×2) |
| Banners (reminders, sync, keys) | read 1 | status line → 2 | `T611HomeTest` F65_G4 ux 2_4 |
| Backup broken banner | inline | inline (same) | `T611HomeTest` F65_G4 P6 |
| Area cards (weight, movement, medication) | tile → 1 | card → 1 | `T611HomeTest` F65_G1; `D1104MedAreaCardTest` |
| Medication „נלקח“ | 1 (site chips 2) | pill → 1 (injection sheet 2) | `F47DoseCardTest` F47_G1; `D1104MedAreaCardTest` |
| Fasting start / end / edit | hero → 1 | hero → 1 (same) | `F09DailyComfortsTest` F09_G3, F09_U1 |
| Close the day | footer → 1 | footer → 1 (same) | `F41CloseDaySheetTest` F41_G1 |
| Consistency chip | 1 | 1 (same) | `F44ConsistencyTest` |
| Meal-move card | 1 | status sheet → 2 | `T418MealMoveTest` F27_G2 (answer, 1); status sheet `T611HomeTest` ux 2_4 |
| „אל תציע“ | long-press chip → 1 | Food chip / Add food → 2 | `T506UsualChipsTodayTest` T511; `T504AddFoodBankTest` A-10 |
| Quick calories „שמור לאוכל שלי“ | 1 | tray line → 1 | `T609AddFlowTest` F63_G3; `F37QuickSaveTest` F37_R1 |
| Settings, My foods (avatar menu) | 2 | ⚙ 1 / More, row 2 | `T612MoreTest` (every row one tap), `T612NavigationTest` ux 8 |
| Micro-exercise „done“ | 1 | Movement card, done → 2 | device: `ops/manual-tests.md` › QA pass 1.9.0, SC-H4 micro (the Movement area's tile is the 1.8 one) |
| Craving before 14:00 | +, „בא לי לנשנש“ → 2 | Food card, +, „בא לי לנשנש“ → 3 | `T608FoodAreaTest` F65_G4 craving |
| Past days list (1.8 Diary tab) | Diary tab → 1, a day → 2 | Food card, 📅, a day → 3 | `T416HistoryTest` owner 2026-12-05 SC-H4; `T608FoodAreaTest` ux 3_1 |
