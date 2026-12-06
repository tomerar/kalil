# Decisions D01–D23 — coverage map (v1.9.1 finish)

Bar: a decision is "covered" when a Compose/semantics assertion shows the behaviour on screen (plus DB/journal where
the decision is about data). Rigs: see `journeys.md` header.

| id | status | proof / gap |
|---|---|---|
| D01 | partial | home scan has no FAB check |
| D02 | partial | routing proven below the screen only |
| D03 | covered | |
| D04 | partial | 14:00 edge only in core + sample UI |
| D05 | partial | VM only; no tab switching |
| D06 | partial | only „מחק שוב“ on screen |
| D07 | partial | VM only |
| D08 | partial | data + restore UI; bar undo/redo on a closed day not on screen |
| D09 | partial | pill tested with 250, never with a last amount ≠ default |
| D10 | partial | VM + sentence unit; no rendered row |
| D11 | covered | |
| D12 | covered | |
| D13 | covered | |
| D14 | covered | |
| D15 | partial | inline banner proven, "top of home" not |
| D16 | covered | |
| D17 | partial | data + VM flag; the line never rendered |
| D18 | covered | |
| D19 | partial | data only (+ restore UI) |
| D20 | partial | edit → bar and the snackbar of „אל תציע“ not asserted |
| D21 | partial | data only |
| D22 | partial | data + routing unit |
| D23 | missing | |

---

## D01 — No FAB on home — **partial**
Proof today: `T611HomeTest.F60_U1 F65_E2 FR-H04 home has no entry row, no delete and no row menu - a semantics scan` (TodayRig, real VM, scans all semantics nodes — but does not look for the FAB); `T611HomeTest.F65_G4 A-14 no usual - Log Lunch opens Add food, and Snap in Claude only when Claude is installed`; KalilApp comment "home has no FAB" (`ui/KalilApp.kt` capture()). The FAB is `CaptureFab` → `KalilFabMenu` (`ui/food/FoodSelection.kt:122`), cd "Log something".
Test: add to the semantics scan (XS): `assertThat(texts.filter { it == "Log something" }).isEmpty()` and, as a
counter-check in the same test, `rig.Food()` shows exactly one "Log something". Also in `T612NavigationTest` (S): on
TodayRoute `onAllNodesWithContentDescription("Log something").assertCountEquals(0)`; tab("Food") → count 1.

## D02 — Food „+ הוסף“ opens Add food directly — **partial**
Proof today: `FoodMeals.kt:142` sends `CaptureMethod.FAVORITE` → `KalilApp.capture` `else -> AddFoodDest`;
`T609AddFlowNavTest.F63_G4 from Food - manual entry returns to Add food, Done returns to Food` navigates by code
(`navigate(AddFoodDest)`), not by tapping; `F65HomeBudgetTest.F65_G3 SC-H3 a known food by search from home - Food card + Add, then its plus = 2 taps` (home's card, not Food's).
Test — `T612NavigationTest` (Hilt app rig) `D02 Food's + on a meal opens Add food for that meal - no sheet`: tab("Food");
tap cd "Add to Lunch"; `on(AddFoodDest::class)`; `nav.currentBackStackEntry.toRoute<AddFoodDest>().slot == "LUNCH"`;
`onAllNodesWithText("I want a snack").assertCountEquals(0)` (no sheet in between). Size: S.

## D03 — „כרגיל: <name> · kcal“ + „משהו אחר“ — **covered**
- `T611HomeTest.F65_G4 A-14 a meal is due with his usual - one tap logs it, Something else opens Add food for that meal` — chip cd "Log Cooked white rice, 234 calories", "Something else" → Add food for LUNCH.
- `F65HomeBudgetTest.F65_G3 SC-H3 usual food for the current meal from home - 1 tap on the next-step card` — real VM, text "Usual:", DB row in LUNCH.
Optional XS: Hebrew twin asserting „כרגיל: … · … קק״ל“ and „משהו אחר“ (strings `next_usual` exist).

## D04 — Craving chip from 14:00 — **partial**
Proof: core `TodayRulesTest.003 T319 the craving chip shows in the afternoon and evening, through the night until 04-00`; `T611HomeTest.F65_G4 FR-H03 from 14_00 with no meal due - I want a snack opens the craving flow` (sample state `cravingChip = true`); `F09DailyComfortsTest.F09_U2 afternoon - I want a snack in the Snack section opens the snack flow`.
Test: J11 test (`T611HomeTest`, TodayRig at 13:59 → 14:00, real VM). Size: S.

## D05 — The change bar stays across tabs until ✕ / a new change / a new day — **partial**
Proof: `ChangeBarViewModelTest.T605 close hides it for good, a new change shows again`; `ChangeBarViewModelTest.T605 a new logical day hides it`; `ChangeBarViewModelTest.F61_I1 T605 no timeout - a minute later, and after process death, the same bar`; `F60NoSwipeDeleteTest.F60_M1 scrolling while the change bar shows a change deletes nothing - the bar keeps its sentence`. All VM or single screen.
Test: J7 test in `T612NavigationTest` (tabs Food → Progress → More → Today keep one bar), plus in the same class
`D05 ✕ on one tab hides the bar on every tab until the next change` (S).

## D06 — Effect verbs („מחק שוב“, „הוסף שוב“, „החזר ל-X“) — **partial**
Proof: `ChangeBarUiTest.F61_G1 T605 delete - the bar says what, Undo brings it back, Delete again removes it` (Compose, "Delete again", DB); `ChangeBarViewModelTest.T605 Undo, then the effect verb, then Undo again - each is the bar's own action` (VM, `BarAction.Redo(Kind.DELETE)`); `ChangeSentenceTest.T605 an undo names its effect, a redo reads as the change`; `ChangeBarScreenshotTest.undone`.
Missing on screen: "Add again" (`change_redo_add`, after undoing an add), "Change again" (`change_redo_edit`), and the
sheet's "Back to X" (`changes_row_restore_value`); Hebrew „הוסף שוב“ / „החזר ל-…“.
Test — `ui/changes/ChangeBarUiTest` `D06 each undo shows its effect verb - Add again, Change again, and Back to X in Changes` (+ `iw` twin): log → Undo → "Add again" → tap → DB live; edit kcal → Undo → "Change again"; water 330 edited to 500 → `ChangesContent` row "Back to 330 ml" → tap → DB 330, REVERT group. Size: S.

## D07 — Undo row inside the close-day sheet; the bar shows the same change once — **partial**
Proof: `R3OneUndoSurfaceTest.R3 closing the day from the sheet gives the bar the change once - its sheet Undo reverts the group` (VM flows, journal REVERT); `F41CloseDaySheetTest.F41_G1 F43_U1 SC-E8 1 the footer opens the sheet - each row in 2 taps, close the day, Today says so, Undo`.
Missing: Compose — with the sheet open over `rig.TodayWithCloseDay()` (which also hosts `ChangeBarHost`), after a skip
the sheet's own Undo row is visible and the bar does not show a second Undo for the same group (or shows it once, after
the sheet closes, per spec).
Test — `closeday/F41CloseDaySheetTest` `D07 a skip in the sheet - its Undo row in the sheet, the same change once on the bar`: open sheet; tap "Didn't eat" on breakfast; assert `onAllNodesWithText("Undo")` count == 1 while the sheet is open (or the bar sentence `Breakfast marked as not eaten` count 1 overall); tap sheet Undo → DB skip gone, journal REVERT of that group; close sheet → bar shows the revert once. Size: S.

## D08 — D-94 closed day locks food incl. undo/redo/restore — **partial**
Proof: `T612aDayLockTest.every closed state locks a new log - nothing written, nothing journaled, the write waits as an ask`; `T612aDayLockTest.edit, delete, move and copy touching a closed day are refused`; `T612aDayLockTest.undo of the close and undo of the reopen both work, and an undo of food on a closed day asks`; `D1103RevertLockTest.a redo of an add on a day closed since asks`; `T606RecentlyDeletedRevertTest.D11-03 a restore into a closed day asks - no failure message - and open-and-add restores it once`; UI: `T612aDayLockUiTest.F-D94 the Food area of a closed day - the locked line, no per-meal add, no FAB - one tap reopens`, `F-D94 the dialog - …` (2).
Missing: undo / redo from the **bar** on a closed day shows the ask dialog on screen. Test = J13 test (`ChangeBarUiTest`) + a redo variant (`D08 the bar's Add again on a day closed since asks`). Size: S.

## D09 — Water „+330“ — **partial**
Proof: `T414DrinksTodayTest.F26_G1 T414a L7 P10 FT-06 tile logs his cup in 1 tap - the same drink again logs at once with Undo` (home pill "Log again: Water", 250); `T414DrinksTodayTest.F26_G1 T414a cups - a coffee cup, + last and the minus each take 1 tap in the sheet, minus has Undo` ("+ last" = coffee 200 in the area); `F65HomeBudgetTest.F65_G3 SC-H3 a cup of water from home - 1 tap on the Water card pill`.
Missing: the home pill label and write follow a **330** last amount. Test = J16 test 1 (`F65HomeBudgetTest`, XS), Hebrew
twin asserting „+330“ visible text.

## D10 — A change on another day shows under today with „מאתמול“ and in that day too — **partial**
Proof: `ChangesViewModelTest.F62_E1 T606 C1 a change to a past day lists today and on that day` (VM rows); `ChangeSentenceTest.F61_E1 D11-02 English - another day is named, today's own change is not`; `ChangeSentenceTest.D11-02 Hebrew - מאתמול, a short date, and closing yesterday is not היום נסגר`.
Test — `ui/changes/ChangesSheetUiTest` `D10 a change to yesterday reads from yesterday under Today, and plain under Yesterday` (+ `iw`): log "Old soup" `day = yesterday`; render `ChangesContent`; assert text contains "from yesterday" (he „מאתמול“) under the Today list; tap "Yesterday" chip → the same row without the suffix. Also on the bar: `ChangeBarUiTest` assert "Added: Old soup … from yesterday". Size: S.

## D11 — „שינויים“ everywhere — **covered**
- `T608FoodAreaTest.ux 3_1 the top bar has Changes and Past days` (Food).
- `T610AreasTest.T610 Weight area - a weigh-in opens its editor, Delete is journaled, Changes is one tap`; `T610AreasTest.T610 Movement area - Changes and + Workout`; `T610WaterAreaTest.T610 the Water area's Changes is one tap, pre-filtered to its day`; `T610AreasHiltTest.F65_M1 module on - the medication area shows the 009 place with Changes`.
- `T612MoreTest.Hebrew RTL at 200 percent - every row reachable, in plain Hebrew` (row „שינויים“); `F65HomeBudgetTest.F62_G1 …` (bar "Changes (n)").
Optional XS: a `CopyLintTest` rule that `values-iw` has no „היסטוריית שינויים“/„שינויים אחרונים“ variants.

## D12 — „נשנוש“ — **covered**
`slot_snack` = „נשנוש“ (`values-iw/strings.xml:204`); on screen in `F39MealPickerTest` (Hebrew picker), `ChangeSentenceTest.T605 Hebrew - masculine, plurals, names and amounts isolated`, `F15PolishTest`.

## D13 — „צום“ in More — **covered**
`T612MoreTest.ux 8 order - without Claude and the module, Claude and Medication stay out` (FASTING after MOVEMENT); `T612MoreTest.Hebrew RTL at 200 percent - every row reachable, in plain Hebrew` (row „צום“).

## D14 — No trash in Progress (delete from the editor with undo) — **covered**
`NoSwipeDeleteTest.A-27 no one-tap trash icon on a data row` (source rule over `ui`); `T604DeleteFromEditorTest.A-27 a weigh-in is deleted from its editor - one journaled group, and Undo brings it back`; `T604DeleteFromEditorTest.A-27 a workout is deleted from its editor - one journaled group, and Undo brings it back`; `T604DeleteFromEditorTest.A-27 the weigh-ins sheet opens this editor with its delete`.

## D15 — The backup banner at the top of home — **partial**
Proof: `T611HomeTest.F65_G4 P6 backup-broken stays an inline banner on home, never in the sheet` (`scrollTo("Backup paused")` — it exists and is not in the status sheet); `F03BackupFlowTest.F03_B1 folder permission revoked - Today banner, app keeps working, re-pick clears the banner` (F1-40a moves it to `TodayUiState.backupBroken`).
Missing: "at the top": the banner is the first content node, above the hero, visible without scrolling.
Test — `T611HomeTest` `D15 a broken backup is the first thing on home - above the hero, no scrolling`:
`home(TodaySamples.lunchtime.copy(backupBroken = true))`; `onNodeWithText("Backup paused", substring=true).assertIsDisplayed()` with no scroll; its `boundsInRoot.top` < the hero node's top (`NEXT_STEP_TAG` / hero tag). Size: XS.

## D16 — Food › „ימים קודמים“ opens the 1.8 day list — **covered**
`T416HistoryTest.owner 2026-12-05 SC-H4 Food's Past days shows the 1_8 day list under its title, a tap opens the day`; `T608FoodAreaTest.ux 3_1 the top bar has Changes and Past days`.

## D17 — After a restore the journal starts empty — **partial**
Proof: `T602JournalSchemaTest.T602 A-23 a restore empties the journal in the same transaction` (DB); `T602JournalSchemaTest.T602 A-23 a module-only restore removes only the medication groups`; `ChangesViewModelTest.F62_R1 T606 deleted only, the empty day, and the info line after a restore` (VM flag only).
Missing: the info line rendered. Test — `ChangesSheetUiTest` `D17 after a restore the sheet is empty with its line` (+ `iw`): `local.markJournalReset(now)`; restore-equivalent (empty journal); `ChangesContent` shows "The restore replaced your data — changes from before it aren't listed here" and "No changes on this day". Size: XS. (End-to-end: J18 test.)

## D18 — D11-08 closed-day ⋮ = „פתח מחדש כדי לערוך“ + „העתק להיום“ only (hidden on today) — **covered**
`D1108ClosedDayRowMenuTest.today closed - the row menu offers only Reopen to edit, and it reopens the day`; `D1108ClosedDayRowMenuTest.a closed past day - Reopen to edit and Copy to today, and the copy lands in today's same meal`; `D1108ClosedDayRowMenuTest.a tap on a closed day's row opens the short menu, never the editor`; `D1108ClosedDayRowMenuTest.Hebrew - the menu speaks his language`.

## D19 — D11-03 a revert is blocked only if the day stays closed; undoing the close always passes — **partial**
Proof: `D1103RevertLockTest.undo of the close passes, also a close that logged estimated food in the same group`; `D1103RevertLockTest.undo of an add on a day closed since asks too - the day stays closed`; `D1103RevertLockTest.undo of a delete made before the day was closed asks, writes nothing, and runs once after open-and-add`; UI only for Recently deleted (`T606RecentlyDeletedRevertTest.D11-03 …`).
Test: J13 test (bar/Changes on screen: the close's undo never shows the dialog; the delete's does). Size: S.

## D20 — D11-05: My foods delete/edit/quick save → bar; „אל תציע“ keeps its snackbar (R18) — **partial**
Proof: `D1105MyFoodsBarTest.archive - the bar offers the Undo and it puts the food back`; `restore - the bar's Undo archives it back under its own name`; `quick save to My foods - no Saved snackbar, the bar's Undo removes the food`; `T506UsualChipsTodayTest.T506 A-10 the TalkBack action dismisses a chip, Undo brings it back` (calls `vm.undoUsualDismiss()` directly).
Missing: (a) My food **edit** → bar sentence + bar Undo restores the old values (DELTA group; fix plan F1-15 touches
DELTA reverts); (b) „אל תציע“ shows the snackbar "Won't be suggested" with its Undo and the bar does **not** change.
Tests — `ui/library/D1105MyFoodsBarTest` `edit - the bar's Undo puts the old calories back` (S); `T506UsualChipsTodayTest`
`D20 R18 Don't suggest answers with its snackbar, never the bar` — `rig.Today(snackbar = host)`; long-press chip →
"Don't suggest"; assert `onNodeWithText("Won't be suggested")` exists, bar sentence unchanged
(`rig.bar.state.value` same groupId as before), `changeJournalDao().count()` unchanged; tap the snackbar "Undo" → chip
back (XS).

## D21 — R4: undo of a deleted weigh-in on a re-weighed day is refused — **partial**
Proof: `T603ChangeWriterTest.R4 Undo of a weigh-in's delete on a day weighed again refuses - one live weigh-in per day` (data); `T606RecentlyDeletedRevertTest.R4 restoring a deleted weigh-in on a day weighed again keeps one live weigh-in` (VM).
Test — `ui/areas/T610AreasTest` `D21 R4 in the Weight area - undo of a deleted weigh-in after a new one says so, one weigh-in stays`: log 82.0; delete from its editor (bar "Deleted"); weigh 81.6; open Changes → "Restore" on the delete → the changed-since sentence / refusal text on screen; DB one live weight today (81.6); journal count unchanged. Size: S.

## D22 — A drink with calories locks like food; plain water stays open — **partial**
Proof: `T612aDayLockTest.owner 2026-12-04 - a drink with calories locks like food, asks, and opening adds it once` (data); `T612aDayLockTest.water, weight and movement stay open on a closed day` (data); `T612aDayLockUiTest.F-D94 every food capture of a closed day asks first - water, weight and movement never do` (routing function only).
Test — `ui/areas/T610WaterAreaTest` `D22 on a closed day - a water cup logs at once, a latte cup asks first`: close today (`rig.days.setState(today, COMPLETE)`); render the Water area + `DayLockDialogHost`; tap "Log Water · 250 ml" → DB +1 water, no dialog; tap "Log Latte · 250 ml" → dialog „This day is closed. Reopen it and add?“; Cancel → no new water/food row, journal unchanged; again → "Reopen and add" → 1 drink + its food item, journal: DAY reopen + ADD. Size: S.

## D23 — A notification meal action on a closed day writes nothing; the ask waits for Kalil — **missing**
Nothing drives a meal / close-day / caloric-cup notification action on a closed day (grep "closed" in `notify/`,
`F06*`, `widget/`: none). Fix plan F1-21 ("Claude accept from the notification / widget caloric cup on a closed day: the
ask lives only in memory") and F1-22 are related.
Test — `notify/T418MealReminderActionsTest` (Robolectric receiver rig) `D23 a meal action on a closed day writes nothing and leaves the ask for Kalil`:
Setup: yesterday's lunch logged (for "Same as yesterday"); today closed `DayStatusRepository.setState(today, COMPLETE)`; fire the lunch reminder.
Steps: send the "Same as yesterday" action intent; then send "Log favorite"; then (in `T414eDrinkNotificationTest`) the latte cup action.
Assert: `foodEntryDao` live count for today unchanged; `changeJournalDao().count()` unchanged; the pending ask persisted
(where the fix stores it — `dayLockAsks`/DeviceLocalStore) so a new `DayLockViewModel` built after "process death" shows
„This day is closed. Reopen it and add?“; the notification turns into the "open Kalil to add" text (per the fix), never
"✓ Saved". Then "Reopen and add" in Kalil writes the copy once. Size: M. Device: close the day, wait for the 13:00
lunch reminder (or fire it from Settings › reminders test), tap „כמו אתמול“. [nothing saved; the notification says to
open Kalil; in Kalil the question „היום סגור. לפתוח ולהוסיף?“ waits; „פתח והוסף“ adds it once]
