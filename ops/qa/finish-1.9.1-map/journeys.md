# Journeys J1–J20 — coverage map (v1.9.1 finish)

Read-only survey of `android/app/src/test` + `android/core/src/test` on 2026-12-05 (HEAD a9d2c15 plus the uncommitted
F1-01 test). "Covered" = a Compose/Robolectric test drives the screens AND asserts DB (and, for 1.9 changes, the
journal). Test names are the exact backtick names (grep them).

Rigs referred to below (all exist):
- **TodayRig** (`ui/today/TodayRig.kt`): real `TodayViewModel` on `TestDb`, `rig.Today()` / `rig.Food()` /
  `rig.TodayWithCloseDay()` each with the real `ChangeBarHost(rig.bar)` under them, `rig.closeVm`, `rig.newVm()` /
  `rig.restart()` (process death), `rig.live()`, `rig.log()`, `tap()`/`hold()` tap counter.
- **TestDb** = the FakeClock (`t.advance(ms)`, `t.moveTo(zone)`; Asia/Bangkok, Sat 2026-11-07 13:00). There is no
  separate `FakeClock` class (QaKit KDoc says so).
- **F65 home host** (`F65HomeBudgetTest.Place()`): HOME / FOOD / ADD (`testAddFood` + `AddFoodRoute`) / CHANGES
  (`ChangesContent` + `ChangesViewModel`) / WEIGH (`WeightDialog`) switching like the app's navigation.
- **T608 host** (`T608FoodAreaTest.show(Place)`): HOME ↔ FOOD on one `setContent`.
- **Hilt app rig** (`T612NavigationTest`): real `KalilApp(navController = nav)` in `HiltTestActivity`, `tab(label)`,
  `on(Route::class)`, `back()`; inject `KalilDatabase` with `@Inject lateinit var db` to seed/assert.
- **Hilt notification rig** (`F06RemindersFlowTest`): real `ReminderScheduler.fire()` → `notifications()` →
  `action.actionIntent.send()` → `ReminderActionReceiver`, injected `db`.
- **MainActivity rig** (`F01OnboardingFlowTest`): `createAndroidComposeRule<MainActivity>()` with
  `KalilApplication`, folder picker answered via `shadowOf(activity).receiveResult`.

Journal helper used in the designs: `db.changeJournalDao().all().groupBy { it.groupId }` → per group `kind`, `area`,
`source`, `revertsGroupId`.

---

## J1 — First run on a fresh install (no Claude, no GitHub, notifications denied), he and en — **partial (+ device)**
Covered pieces:
- `F01OnboardingFlowTest.F01_G1 fresh install - start fresh, folder, profile, goal, reminders - Today shows the computed target` — real MainActivity, onboarding to Today, target on screen (DB profile).
- `F01OnboardingFlowTest.F01_G2 choosing Hebrew on Welcome - onboarding is Hebrew and RTL, numbers stay LTR` — he path, screen only.
- `F01OnboardingFlowTest.F01_B3 notifications denied - onboarding continues, Settings shows reminders off with a fix` — denied path, screen.
- `AppShellTest.F01_U3 fresh install offers restore before anything else, GitHub under More ways` — no GitHub up front.
- `F20FirstRunAppTest.F20_U8 F20_G1 first time - Snap in Claude shows the 3 steps once, then Claude opens straight away`; `F20ClaudeSetupTest` (Claude not connected card).
- `F56NotificationsDeniedTest.F56_G1 SC-L3 POST_NOTIFICATIONS denied (API 33+) - no alarm storm, water is never armed` — alarms side.

Missing: one uninterrupted run combining all three conditions (no Claude installed, GitHub never touched, notifications
denied) that ends on the **1.9 home** (hero + area cards, no FAB, no Claude card in More, reminders-off status line) in
both languages; the F01 rig types with `performTextReplacement`, not one character at a time (1.0.1 lesson); nothing
asserts the DB after the run (one profile row, one target_history row, zero food/journal rows, `notifications`
reminder rows saved but not armed).

Test to write — `qa/F01OnboardingFlowTest` (MainActivity rig), parameterised en / `iw` qualifier:
1. Setup: `shadowOf(app).denyPermissions(POST_NOTIFICATIONS)`; Claude package not installed (default Robolectric PM);
   no secrets.
2. Steps: Welcome (pick language) → Start → folder (answer picker OK) → profile typed per character
   (`"1988".forEach { field.performTextInput("$it") }`) → goal → Day setup → notifications step: tap Allow, answer
   denied → Continue.
3. Assert screen: home shows the hero, cards Food/Water/Weight; `onAllNodesWithContentDescription("Log something")`
   count 0; the status line "Reminders can't reach you…" (he: its Hebrew); More has no Claude row
   (`moreTag(MoreItem.CLAUDE)` absent). Assert DB: `profileDao` 1 row with the typed values, `targetHistoryDao` 1 row,
   `foodEntryDao().all()` empty, `changeJournalDao().count()` == 0 (onboarding writes are not user changes on a fresh
   install — check against T613 A-16 rule), `FakeAlarms.keys()` has no WATER key. Size: M.

Device steps (F57 U1 already lists the English run; add the Hebrew + denied variant):
1. Uninstall Kalil; install `kalil.apk`; on the phone, Claude app not installed.
2. Welcome → עברית → „התחל“ → choose a new empty folder → fill profile → goal → day setup.
3. On the notifications step tap „אפשר“ and deny in the system dialog; finish.
[home in Hebrew RTL, numbers LTR; the status line says reminders are off with „תקן“ that opens the system page; no
GitHub or Claude question appeared; no crash; Settings › גיבוי shows a first backup within a few minutes]

## J2 — Morning: weigh in from the Weight card; the bar shows it; undo; redo — **partial**
Covered pieces:
- `F65HomeBudgetTest.F65_G3 SC-H3 a weigh-in from home - Weigh in, type, Save = 2 taps` — home → dialog, typed per character, DB weight row (runs at `w320dp-h470dp-mdpi` because the AlertDialog does not settle at 411 dp — Robolectric limit, see KDoc).
- `ChangeBarViewModelTest.F61_I2 T605 the bar shows after each kind in each area` — VM: a WEIGHT group shows.
- `ChangeSentenceTest.T605 English - one sentence per kind` — "Weight: 84.2 kg" sentence.
- `T604DeleteFromEditorTest.A-27 a weigh-in is deleted from its editor - one journaled group, and Undo brings it back`.

Missing: after the weigh-in from the card the bar's sentence on screen ("Weight: 81.4 kg"), tapping „בטל“ removes
the row (soft delete) as a REVERT group, then the effect verb ("Remove again"/„הוסף שוב“ — `BarAction.Redo(Kind.ADD)`
→ `change_redo_add` "Add again") brings it back as a REVERT of the REVERT.

Test to write — extend the F65 host (`F65HomeBudgetTest`, same `@Config(qualifiers = "w320dp-h470dp-mdpi")`):
`J2 weigh in from the Weight card - bar names it, Undo removes it, Add again brings it back`.
Steps: `app()`; scrollTo("Weigh in"); tap; type "81.4" per char; Save; wait for text "Weight: 81.4 kg"; tap "Undo";
wait for "Add again"; tap it.
Assert: screen sentence each step; DB `weightEntryDao().all()` live rows for today = 1 → 0 → 1 (same id, `deletedAt`
null again); journal: 3 groups — ADD(area WEIGHT, source APP), REVERT(revertsGroupId = add), REVERT(revertsGroupId =
first revert); `rig.taps` == 4. Size: S.

## J3 — Breakfast from home in 2 taps via „כרגיל“; the bar says what was logged — **partial**
Covered: `F65HomeBudgetTest.F65_G3 SC-H3 usual food for the current meal from home - 1 tap on the next-step card` (TodayRig, real usual-now, DB slot LUNCH, 1 tap); `T611HomeTest.F65_G4 A-14 a meal is due with his usual - one tap logs it, Something else opens Add food for that meal` (sample state, screen only); `T506UsualChipsTodayTest.F35_G3 SC-B3 a Today chip logs its usual amount into the current meal in 1 tap, Undo works`.
Missing: breakfast time (all current tests are 13:00 lunch), the bar's "Added: <name> · <kcal>" after the tap, and
the journal group (FOOD ADD, source APP, one group). "2 taps" in the checklist vs the test's 1 tap: the usual is 1 tap
(SC-H3); the journey's 2 = the tap + reading the bar — keep budget ≤ 2.
Test to write — `F65HomeBudgetTest` `J3 breakfast usual from home at 08-00 - one tap, the bar names it`:
Setup: `TodayRig(…)` with `TestDb(Instant.parse("2026-11-07T01:00:00Z"))` (08:00 Bangkok) — TodayRig takes a dir only,
so add an optional `start: Instant` param to TodayRig (one line) or `rig.t.advance(-5h)` before `app()`; seed 3
past breakfasts of "Oatmeal" on days −1…−3 via `rig.log(…, day=…)` so usual-now offers it; `rig.withUsualNow = true`.
Steps: wait "Usual: Oatmeal"; tap it.
Assert: `rig.live().single().entry.mealSlot == BREAKFAST`; text "Added: Oatmeal · … kcal" on the bar; journal: the newest
group kind ADD, area FOOD, source APP, exactly one new group; `rig.taps <= 2`. Size: S.

## J4 — Lunch: home „+ הוסף“ → Add food → 3 items (search, quick calories, barcode) → tray ×2 → edit one → remove one → „סיום“ home; totals match — **partial**
Covered pieces:
- `F65HomeBudgetTest.F63_U1 F65_G3 SC-H3 a 4-item meal from home - + Add, four plus, Done = 6 taps (budget 9), back home` — home → Add food → 4 by search → Done → home, 4 rows in LUNCH.
- `T609AddFlowTest.F63_G2 a second plus on the same row adds another portion and shows x2`.
- `T609AddFlowTest.F63_G3 quick calories - line 2 offers Undo and Save to My foods`.
- `T609AddFlowTest.F63_R1 tray remove is a journaled delete - line 2 says so and its Undo brings it back`.
- `T609AddFlowNavTest.F63_G4 from Food - manual entry returns to Add food, Done returns to Food` (nav only; barcode → back to Add).
- `F40BarcodeTest.F40_G1 a barcode found in Open Food Facts - its source line, Log saves the product and the entry` (barcode VM alone).
Missing: (a) a barcode item landing **in the same tray** (fix plan F1-13 "items saved on a step never reach the tray" —
this test is its regression); (b) "edit one in the tray": `TrayActions` has only onDone/onRemove/onUndo/onSaveQuick —
**there is no tray edit affordance** in the product; either the journey means "edit via Food after Done" or it is a
product gap → log in `ops/questions.md`; (c) totals check: tray total == home Food card kcal == sum of DB items.
Test to write — `ui/add/T609AddFlowTest` (its `vm(handle)` + `AddFoodRoute` host) plus a barcode step:
`J4 lunch - search, quick calories and a barcode in one tray, x2, remove one, Done - totals match`.
Setup: saveFoods("Rice" 130); MockWebServer OFF fixture as in `F40BarcodeTest` (`OpenFoodFacts(client, server.url)`),
BarcodeViewModel with `SavedStateHandle(mapOf("slot" to "LUNCH"))` sharing `rig.food`/`library`.
Steps: search "Rice" per char → its "+" twice (×2); clear, type "350" → `add-quick`; open barcode step (navigate like
`onMethod(BARCODE)`), feed the code, Log; back to Add food; expand the tray; ✕ on the quick-calories line; Done.
Assert: tray "Lunch: 2 added · …" then after ✕ the line-2 sentence; DB `rig.live()` LUNCH items = Rice ×2 (one entry
or two entries — whichever the ×2 rule writes) + barcode product, no 350 kcal item; journal: ADD groups for each "+"
and the barcode log, one DELETE group for ✕ (source APP); home Food card cd "Lunch <sum>" equals the DB sum. Size: M.

## J5 — Claude meal: share a kalil block → one entry grouped „מ-Claude“ → edit an item → „כל הארוחה“ — **partial**
Covered pieces:
- `T420bClaudeImportUiTest.F05_G5 T420b P10 F05 import is 1 tap and a correction updates in 1 tap - no duplicate` — review UI → DB one entry.
- `T420bClaudeImportUiTest.T420b C-13 DR-B01 Today shows the Claude badge and Claude's count, and the edit sheet edits it` — Food shows `EntryBadge.CLAUDE`, item amount edited per char, DB qty/kcal/grams.
- `F20FirstRunAppTest.F05_G2 Share to Kalil - review, Confirm saves it once, the same share again says it's already there` — real ACTION_SEND into the Hilt app.
- `EditT419FixesTest.FT-04 the half and double chips are labelled Whole meal` / `FT-04 Hebrew at 200 percent - כל הארוחה next to the chips` — chips on a non-Claude meal, screen only.
Missing: the „כל הארוחה“ chip (×½ / ×2) applied to a **multi-item Claude meal** with a DB check that every item
scaled and the entry stays CLAUDE (source, ref, fingerprint kept); journal groups for the import (ADD, source APP per
D11-14) and the edit (EDIT, one group for the whole-meal scale).
Test to write — `ui/claudemeal/T420bClaudeImportUiTest` (`rig` + `review(...)` helpers):
`J5 a shared two-item Claude meal - one Claude row, an item edit, then Whole meal x2 scales both`.
Steps: `review(SkillFixtures.answer(<two-item fixture>))`; tap "Confirm · N kcal"; show `rig.Food(onOpenEntry=…)` +
`EditEntrySheet`; assert badge CLAUDE on one row; tap the first item, change amount per char, IME done; tap "×2" next to
"Whole meal:".
Assert: DB one live entry, source CLAUDE, `claudeRef` unchanged, item1 qty edited then doubled, item2 doubled, kcal
sum doubled; journal: ADD (import), EDIT (item), EDIT (whole meal) — 3 groups, none REVERT. Size: S–M.

## J6 — Snap later → photo waits → the Claude round completes it — **covered** (journal line missing, optional)
- `F42SnapNowTest.F42_G1 1 tap on lunch - a PENDING photo entry, the dash, the line under the total, totals unchanged` — UI 1 tap, DB PENDING PHOTO entry, totals unchanged.
- `F42ClaudeRoundTest.F42_G4 three photos - refs, then one review per photo, each Confirm completes its entry, no new meals` — round reviews, each Confirm completes the same entry id (DB), no new meals.
- `F42ClaudeRoundTest.F42_R4 Undo of a completed photo - pending again, no import marks`.
- `F42SnapNowDataTest.F42_R3 Undo after a snap - the entry is a tombstone, the photo path kept (D-40)`.
Optional strengthening (XS): in F42_G4 assert one journal group per Confirm (kind EDIT/ADD on the same entry id).

## J7 — Delete a meal in Food → bar → switch tabs → bar still there → undo from another tab → redo — **partial**
Covered pieces:
- `ChangeBarUiTest.F61_G1 T605 delete - the bar says what, Undo brings it back, Delete again removes it` — Compose bar UI, DB.
- `T608FoodAreaTest.F65_G4 SC-H4 delete from home - Food card, more, Delete = 3 taps (1_8 Today 2)` — delete in Food.
- `ChangeBarViewModelTest.F61_I1 T605 no timeout - a minute later, and after process death, the same bar`.
Missing: the bar surviving **real tab navigation** in `KalilApp` (one host, FR-H… F61_I2 says "KalilApp hosts it
once" but no test drives tabs) and an Undo tapped on a different tab.
Test to write — `ui/more/T612NavigationTest` (Hilt app rig):
`J7 F61_I2 a delete on Food keeps its bar on Progress and More - Undo there, then Delete again`.
Setup: inject `KalilDatabase`, seed a profile (as `BackupSeed.seed(db)` does in F06) and log "Soup" LUNCH via
`FoodRepository(db, dayClock)`.
Steps: tab("Food"); row ⋮ "More options" → "Delete"; wait "Deleted: Soup"; tab("Progress") → bar text still there;
tab("More") → tap "Undo"; wait "Delete again"; tab("Today"); tap "Delete again".
Assert: on each tab the same sentence node exists once (`onAllNodesWithText("Deleted: Soup", substring=true)` count
1); DB entry `deletedAt` null after Undo, non-null after Delete again; journal: DELETE, REVERT(→delete),
REVERT(→revert) groups; no second bar. Depends on F1-11 (tab popUpTo after onboarding) only if started from
onboarding — start with `startInOnboarding = false`. Size: M.

## J8 — Edit an item, then undo the older add → „נערך אחרי זה“ + „פתח“, nothing changes — **partial**
Covered: `ChangesSheetUiTest.F62_B1 T606 a changed-since row offers Open, which opens that row` (Compose, sheet: Open shown, journal count unchanged, opens the row key); `ChangeBarViewModelTest.F61_B1 T605 a row edited after the change - the bar says so and writes nothing` (VM, journal count unchanged); `T603ChangeWriterTest.F62_B1 FR-H41 a group whose rows changed since is not reverted - nothing is written`.
Missing: the same on the **bar** in Compose after a real edit made through the edit sheet (the tests use a widget
delete as "the change since"); "Open" on the bar opens the editor.
Test to write — `ui/changes/ChangeBarUiTest`: `J8 an add edited in its sheet - the add's Undo in Changes says edited after this and Open opens it`.
Use TodayRig: `rig.log("Bagel")`; open `EditEntrySheet` from `rig.Food(onOpenEntry)`, change amount per char, Save; open
`ChangesContent`; tap "Remove" on the add row.
Assert: text "Bagel was edited after this, so it can’t be undone here"; "Open" → `onOpenRow` gets
`RowKey(FOOD_ENTRY, id)`; DB entry unchanged (kcal from the edit); `changeJournalDao().count()` unchanged. Size: S.

## J9 — Changes sheet: today / yesterday / more days, filters, row verbs, an edit with „(היה X)“ — **partial**
Covered: `ChangesViewModelTest.F62_E1 T606 C1 a change to a past day lists today and on that day`; `ChangesViewModelTest.F62_R1 T606 deleted only, the empty day, and the info line after a restore` (VM: deleted-only filter, empty day, info line); `ChangesViewModelTest.F62_M1 …`; `ChangeSentenceTest.T605 English - one sentence per kind` ("Changed: Rice · 260 kcal (was 180)"); `F65HomeBudgetTest.F62_G1 …` and `F61_U2 …` (Compose: Remove / Restore taps).
Missing: a Compose test of the sheet's day chips ("Today" / "Yesterday" / "More days"), the "Deleted only" filter chip,
each row verb on screen ("Remove", "Restore", "Back to X" = `changes_row_restore_value`), and an edit row showing
"(was X)" — in en and he.
Test to write — `ui/changes/ChangesSheetUiTest`: `J9 the sheet - day chips, Deleted only, Remove Restore Back-to and the (was) line` (+ a `@Config(qualifiers="iw-…")` twin).
Setup (TestDb + ChangeWriter as in the class): yesterday (`day=` −1) log "Old soup"; today log "Toast", log "Rice" then
edit Rice kcal 180→260 (`food.update…` inside the writer), delete "Toast", log water 330 then edit to 500 (gives "Back
to 330 ml").
Steps/asserts: today list shows "Changed: Rice · 260 kcal (was 180)" + "Remove"/"Restore"/"Back to 330 ml"; tap
"Yesterday" → only "Old soup" row; tap "More days" → day list; tap "Deleted only" → only the Toast row; tap "Restore"
→ DB Toast live, journal REVERT group; tap "Back to 330 ml" → DB water ml 330. he: „עודכן: … (היה 180)“, „רק מחיקות“.
Size: M.

## J10 — Fast scroll over a day with 20 entries: nothing deleted (SC-H1) — **covered**
- `F60NoSwipeDeleteTest.F60_G1 SC-H1 a day of 20 entries flung up and down - nothing deleted, nothing journaled, no Undo` — Food UI flings; DB 20 live; journal 0; no Undo.
- `F60NoSwipeDeleteTest.F60_B1 SC-H1 diagonal flings at 30, 45 and 60 degrees over every row - nothing deleted or journaled`.
- `F60NoSwipeDeleteTest.F60_E1 …`, `F60_E2 …`, `T608FoodAreaTest.F60_E3 FR-H21 F60 on Food - sideways drags and flings over rows change no day and delete nothing`, `NoSwipeDeleteTest.F60_E4 FR-H51 no swipe-to-dismiss anywhere in ui`.
Device: `ops/manual-tests.md` › QA pass 1.9.0 F60 E5 (TalkBack), F60 I1 (call).

## J11 — Afternoon: the craving chip from 14:00 opens the existing craving flow — **partial**
Covered: `T611HomeTest.F65_G4 FR-H03 from 14_00 with no meal due - I want a snack opens the craving flow` (sample state with `cravingChip = true`, callback count); `F09DailyComfortsTest.F09_U2 afternoon - I want a snack in the Snack section opens the snack flow`; core `TodayRulesTest.003 T319 the craving chip shows in the afternoon and evening, through the night until 04-00`.
Missing: the chip computed by the real VM at the clock edge on the 1.9 home (13:59 absent, 14:00 present) and the tap
reaching the craving sheet (CaptureMethod.SNACK) — no DB write expected.
Test to write — `ui/today/T611HomeTest` with TodayRig: `J11 the craving chip appears at 14-00 on home and opens the craving sheet`.
Setup: TodayRig at 13:59 (`rig.t.advance(59*60_000)` from 13:00 is 13:59), log lunch so no meal is due
(`rig.log("Soup", 400.0, LUNCH)`); `rig.Today(onCapture = { m, _ -> captured += m })`.
Steps/asserts: "I want a snack" absent; `rig.t.advance(60_000)`; `rig.vm.refresh…` (resume) → present; tap →
`captured == [SNACK]` (or the craving callback); `foodEntryDao` unchanged, journal count unchanged. Size: S.

## J12 — Close the day (all, partial, fasted); every food entry point asks; cancel keeps the item; reopen → add → close again; undo close; undo reopen; water/weight/movement still work — **partial**
Covered pieces:
- `F41CloseDaySheetTest.F41_G1 F43_U1 SC-E8 1 the footer opens the sheet - each row in 2 taps, close the day, Today says so, Undo` (UI, DB state).
- `F41CloseDaySheetTest.F41_B4 F41_R1 A-5 no food today - I didn't eat at all - two taps, FASTED, every window skipped, Undo`.
- `F41CloseDaySheetTest.F41_R1 Reopen on Today - no state, the skips kept, Undo of Reopen closes it again`.
- `T612aDayLockUiTest.F-D94 every food capture of a closed day asks first - water, weight and movement never do` (routing unit via `dayCapture`, no screens).
- `T612aDayLockUiTest.F-D94 the dialog - Reopen and add reopens the day as its own change, then writes the same item once` (Compose dialog, DB, journal 3 groups).
- `T612aDayLockUiTest.F-D94 the dialog - Cancel writes nothing and keeps the day closed`.
- `T612aOutsideFoodTest.F-D94 a Claude answer - Cancel keeps the review and writes nothing` ("cancel keeps the item").
- `T612aDayLockTest.undo of the close and undo of the reopen both work, and an undo of food on a closed day asks` (data).
- `T612aDayLockTest.water, weight and movement stay open on a closed day` (data).
Missing: one screen-driven chain on the Food area: close PARTIAL from the sheet → Food's "+"/usual chip/„כמו אתמול“
each raise the ask (real VM, not `dayCapture`) → Cancel keeps the day closed and nothing written → „פתח והוסף“ →
item written once → close again → bar Undo of the close → bar Undo of the reopen; water "+" from the Water card works
while closed. Journal assertions on each step.
Test to write — new `ui/daylock/J12CloseDayJourneyTest` on TodayRig (`rig.TodayWithCloseDay(food = true)` +
`DayLockDialogHost(DayLockViewModel(rig.food.changes.dayLockAsks, rig.days))` + `ChangeBarHost`).
Steps: log breakfast; open sheet from the footer; tap "Close the day" (partial → PARTIAL); tap usual chip on Food →
ask shown → Cancel; tap lunch "+"-equivalent `onCapture(FAVORITE, LUNCH)` → ask → "Reopen and add" → pending add runs
(use `rig.log` within the pending) ; close again; bar "Undo" (close) ; bar "Undo" again (now the reopen's revert … ) ;
Water card "Log again".
Assert per step: `rig.days.get(today)?.state` PARTIAL / null / PARTIAL; `rig.live()` sizes 1→1→2; journal kinds
sequence [ADD, DAY(close), DAY(reopen), ADD, DAY(close), REVERT, REVERT, WATER ADD]; the water row written while closed.
Size: L (split into two tests if it gets long: "asks + cancel + open-and-add" and "close/undo/reopen/undo").

## J13 — Undo a delete after the day was closed → asks; undo the close itself → always works — **partial**
Covered: `D1103RevertLockTest.undo of a delete made before the day was closed asks, writes nothing, and runs once after open-and-add`; `D1103RevertLockTest.undo of the close passes, also a close that logged estimated food in the same group`; `T606RecentlyDeletedRevertTest.D11-03 a restore into a closed day asks - no failure message - and open-and-add restores it once` (UI-ish VM). All data/VM.
Missing: the ask raised from the **bar / Changes sheet** on screen.
Test to write — `ui/changes/ChangeBarUiTest` + TodayRig: `J13 D11-03 the bar's Undo of a delete on a closed day asks, the close's Undo never does`.
Steps: log Toast; delete it (bar "Deleted: Toast"); close the day via `rig.days.setState(today, COMPLETE)` (a newer
change: the delete is now in „שינויים“); open `ChangesContent`, tap "Restore" on the delete → `DayLockDialogHost` shows
„This day is closed. Reopen it and add?“; Cancel → DB Toast still deleted, journal count unchanged; tap "Remove"/undo on
the close row → no dialog, state null, one REVERT group.
Size: S–M.

## J14 — Past day: „העתק להיום“ (also when today is closed → asks); ⋮ on a closed day shows only „פתח מחדש כדי לערוך“ + „העתק להיום“ (hidden on today) — **covered**
- `D1108ClosedDayRowMenuTest.today closed - the row menu offers only Reopen to edit, and it reopens the day`.
- `D1108ClosedDayRowMenuTest.a closed past day - Reopen to edit and Copy to today, and the copy lands in today's same meal` (UI + DB).
- `D1108ClosedDayRowMenuTest.a tap on a closed day's row opens the short menu, never the editor`.
- `T608FoodAreaTest.ux 13_6 on a past day - Copy to today copies the meal into today's same meal in one tap`.
- `T612aOutsideFoodTest.F-D94 a snap-later photo, a same-as-yesterday copy and a copy to today wait for the reopen` (today closed → asks).
Optional XS: journal assertion (COPY group, source APP) in the D1108 copy test.

## J15 — Selection mode: move 2 items, copy, delete → one group each → undo each — **partial**
Covered: `T405SelectionModeTest.F24_R1 T405 L10 select three items, delete, one Undo restores all three`; `T405SelectionModeTest.F24_G1 F24_R1 T405 L4 move the selection to Dinner - one Undo puts both back`; `T608FoodAreaTest.F61_M1 three deleted in selection mode - one group, one sentence, one Undo brings all three back` (journal: one group); `F24MoveCopyFlowTest.F24_G1 P10 one item to Dinner by selection - hold, Move, Dinner = 3 actions, one Undo puts it back`.
Missing: copy by selection; one journal group each for move and copy; the Undo of each from the bar/Changes (the
T405 undos use the old UndoEvent path).
Test to write — `ui/food/T608FoodAreaTest` (show(FOOD)): `J15 selection - move 2, copy 2, delete 2 - one group each, each undone from Changes`.
Steps: log A,B in LUNCH, C in DINNER; hold A, tap B → Move → Dinner; hold A,B → Copy → tomorrow Lunch; hold C → Delete;
open Changes (bar "Changes (n)") → "Remove"/"Restore" each of the three rows (newest first).
Assert: journal groups: MOVE (2 rows), COPY (2 new rows on tomorrow), DELETE (1) — exactly one group per action; after
each revert DB returns (slots back to LUNCH, tomorrow's copies deleted, C live); three REVERT groups. Size: M.

## J16 — Water „+330“ (last amount) from home and from a notification action; both journaled with their source — **partial**
Covered: `T414DrinksTodayTest.F26_G1 T414a L7 P10 FT-06 tile logs his cup in 1 tap - the same drink again logs at once with Undo` (home pill "Log again: Water", DB); `F65HomeBudgetTest.F65_G3 SC-H3 a cup of water from home - 1 tap on the Water card pill`; `F06RemindersFlowTest.F06_G1 water reminder - +250 from the notification is saved without opening the app` (real receiver, DB); `F64OutsideSourcesTest.F64_M1 F64_R1 a drink from a notification and one in the app - each undoes on its own, from the app` (journal sources, but the NOTIFICATION context is set by the test, not by the receiver).
Missing: (a) the pill reflecting the **last amount** (330, not the 250 default) — tests only use 250 / coffee 200;
(b) a receiver-driven write asserting the journal group `source == NOTIFICATION` (proves `ReminderActionReceiver`
wraps `ChangeSource`); (c) the notification action amount is "+250 ml" — check spec whether the notification should
offer the last amount (330) too; if yes it's a gap.
Tests to write:
1. `F65HomeBudgetTest` `J16 home pill repeats the last amount - +330, source APP`: log water 330 via
   `rig.food.logDrink(DrinkRequest("water", 330, …))`; `app()`; assert cd "Log again: Water · 330 ml"; tap; DB two
   330 rows; newest journal group area WATER, source APP. Size: XS.
2. `qa/F06RemindersFlowTest` `J16 F64_G1 the notification +250 is journaled with source NOTIFICATION`: copy of F06_G1;
   after `awaitTrue`, `db.changeJournalDao().all()` newest group area WATER, kind ADD, source NOTIFICATION; then the
   notification Undo → REVERT group (A-10). Size: XS.

## J17 — Medication module on: dose from the card and from the notification; never in the repo export; module off hides it — **covered**
- `D1104MedAreaCardTest.a tablet - one card, one Taken pill, one tap - Undo only in the change bar` (home card UI, DB dose, bar).
- `F47DoseCardTest.F47_G1 budget 2 - Taken opens the site sheet with the suggestion, the line with Next, Undo in the bar`.
- `F47DoseReminderTest.F47_G1 F47_R1 a weekly dose - armed, posts private with Taken and Later, the site, Undo` (notification Taken → DB).
- `F46PrivacyTest.F46_G2 a database full of module rows - no module key or fixture word in any repo file`; `F46BackupFormat4Test.F46_G2 a REPO file has none of the module keys, says scope repo, and its checksum covers the stripped data`.
- `F47DoseCardTest.F46_B1 module off - no card on Today even with medication rows (P13)`; `T610AreasHiltTest.F65_M1 P13 module off - the medication area shows nothing and leaves at once`; `F46ModuleSwitchTest.F46_R3 the hub shows the place while on, and off from the menu hides it with Undo`; `ChangeBarViewModelTest.F64_E1 T605 D-80 a medication change hides while the module is off`.
Optional XS: in F47_G1 assert the dose's journal group source NOTIFICATION (`MedActionReceiver`). Device: M-DOSE.

## J18 — Backup now → reinstall → restore → data identical, journal empty with its info line, „מה זז“ once — **partial (+ device)**
Covered: `BackupRoundTripTest.round trip - export, wipe, import (replace) gives an identical database`; `F02RestoreFlowTest.F02_M1 replace over local data - safety copy saved first, backup restored, safety copy listed`; `T602JournalSchemaTest.T602 A-23 a restore empties the journal in the same transaction`; `T602JournalSchemaTest.T602 JournalNotExported - the backup file and the repo snapshot carry no journal`; `ChangesViewModelTest.F62_R1 T606 deleted only, the empty day, and the info line after a restore` (VM flag `afterRestore`); `T613WhatMovedTest.A-16 a restore of older data on a fresh install shows it`; `T613WhatMovedTest.F65_R1 A-16 an in-place update with 1_8 data shows it once - Got it ends it for good`; `F03BackupCardTest` (Back up now button).
Missing: one chain: data + journal → "Back up now" → wipe (fresh DB = reinstall) → restore Replace → DB equal, journal
0, the Changes sheet renders `changes_after_restore` on screen, home shows „מה זז“ once and not after "Got it".
Test to write — `qa/F02RestoreFlowTest` (its folder/restore rig): `J18 back up now, fresh install, restore - same data, empty journal with its line, what moved once`.
Assert: `BackupSeed` tables equal (reuse the round-trip comparator), `changeJournalDao().count()==0`, Compose
`ChangesContent` shows "The restore replaced your data — changes from before it aren't listed here", home shows the
what-moved card, after "Got it" + `rig.restart()` it does not. Size: M.
Device steps:
1. Log a meal, a water and a weigh-in; Settings › גיבוי › „גבה עכשיו“ [the card says it was just backed up].
2. Uninstall Kalil; install the same APK; Welcome → restore from the same folder → Replace.
3. Open Food, Water, Weight [everything from step 1 is there].
4. Open „שינויים“ [empty list with the line „השחזור החליף את הנתונים…“].
5. Home [„מה זז“ card once; „הבנתי“; close and reopen Kalil → gone].

## J19 — Day rollover at 04:00 with the app open: the bar resets, the next step changes, nothing duplicates — **partial**
Covered: `ChangeBarViewModelTest.T605 a new logical day hides it` (VM, explicit `refreshDay()`); `TodaySelectedDayTest.F28_E5 SM-F-12 a past day shown at 03-30 is not shifted by the 04-00 rollover - Today shows today`; `F04LoggingFlowTest.F04_E1 food at 03 59 counts to the previous day, at 04 00 to the new day`; `AlarmCoordinatorTest.SM-T-14 widgets refresh at meal-window edges and at the 04 00 rollover`.
Missing: Compose with the app open across 04:00 — the bar disappears without user action, the next-step card
switches from yesterday's evening step to breakfast, and nothing re-fires (no duplicate usual log, close-day estimates
not re-written). Fix plan F1-10 (bar `today` stale across 04:00) needs this as its regression.
Test to write — `F65HomeBudgetTest` (or T611HomeTest with TodayRig): `J19 04-00 with home open - the bar leaves, the next step is breakfast, nothing written twice`.
Setup: TodayRig at 03:50 (advance from 13:00 by 14h50m); log a snack (bar shows "Added: …").
Steps: `rig.t.advance(15 * 60_000)`; trigger what the app does at the rollover (the `ON_RESUME`/minute tick the VM
uses — `rig.vm.refresh()` / `rig.bar.refreshDay()` as KalilApp wires it).
Assert: bar sentence gone; next-step text "Log Breakfast"/"Usual: …"; `foodEntryDao().all()` count unchanged; journal
count unchanged; `rig.live("2026-11-08")` empty. Size: S.

## J20 — Process death in the middle of the tray and of the close-day sheet: nothing lost, nothing written twice — **partial (mostly covered)**
Covered: `T609AddFlowTest.F63_I2 F63_R2 process death mid-flow - the items are saved and the tray rebuilds from the database` (DB 2 rows after a new VM); `T609AddFlowTest.F63_I1 F63_B1 Back halfway - what was added is already saved, nothing is lost`; `F41CloseDaySheetTest.F41_I1 F43_I1 rotation and process death keep the sheet, its day and the fasted confirm` (DB one entry after restore); `F28FoodRobustnessTest.F28_I1 Barcode - killed after the log was written - the reopened screen logs it once`.
Missing: journal count unchanged across the process death, and finishing the work after it (Done on the rebuilt tray
writes nothing new; closing the day with the new close VM writes one DAY group, the estimate not doubled).
Test to write — add to the two existing tests (XS each): after the restore, tap Done / Close the day; assert
`changeJournalDao().all().groupBy{groupId}` grew by exactly 0 (tray) / 1 DAY group (sheet), `rig.live()` unchanged.
