# Feature spec: no day stays empty (008) → v1.7.0

**Status**: Approved with Amendments (owner approved the six items and the photo storage on 2026-12-02; Goldfish
review 2026-12-02 PASS with amendments, `docs/reviews/2026-12-02_008-goldfish.md` — **tasks.md › Amendments A-1…A-14
bind and win over this spec wherever they differ**) · **Created**: 2026-12-02 · **Release**: v1.7.0 ·
**Schema 3 → 4 (additive) · backup formatVersion 2 → 3**

**Inputs**:
- [research.md](./research.md): evidence (§1), leading apps (§2), code audit (§3), ranked recommendations (§4).
- [gaps.md](./gaps.md): N-1…N-15 with file:line evidence, and the N → FR map.

## Why
His problem is not *how* to log but *that* he logs: "אכלתי כבר ולא רשמתי… יש לי בעיות התמדה". The evidence says the
number of days with **any** entry, steady week to week, predicts loss; time spent and detail do not (Harvey 2019,
Patel 2020, Peterson 2014). Simplified logging kept 97 % of days logged vs 49 % with no loss of results (Patel 2022).
1.6.0 has no evening check, no honest "about this much", no "I didn't eat", no way to keep a photo for later, a
fragile streak that resets to 0, and three different rules for "a logged day" (gaps.md).

## Principle (adds to P1–P11)
**P12 Approximate beats empty.**
- Every gap in a day has a one-tap honest answer: *as usual*, *about this much* (light · regular · big), *I didn't
  eat*, or *a photo for later*.
- An unknown is never counted as zero: an open meal, a pending photo or a partial day never feeds the target maths.
- Consistency (days with something logged) is the measure shown; nothing resets to 0.
- A lapse gets a kind word and the next step, never a red number, a loss or a "make up for it" suggestion.

Goes into design-system §M with D-70.

## Scope
**In:** E1 close the day (evening sheet + notification), E2 snap now / detail later, E3 rough size, E4 yesterday is
still open, E5 consistency instead of the logging streak, E6 kind lapse copy, the day-state data change (schema 4,
backup format 3), tap budgets, he/en, a11y, QA flows F41–F45.

**Out (→ 1.8+):** sleep from Health Connect as craving context; waist measurements and progress photos; a proactive
snack nudge; a food home-screen widget; estimating macros (P/C/F) for rough sizes; recognition inside Kalil (D-52
stands); changing the fasting streak; any change to Claude's hourly review beyond the export fields (FR-E45).

## User stories
- **US-E1 (P1):** at 21:00 Kalil asks once whether to close the day. I see which meals have nothing and which photos
  wait, and answer each in one tap: as usual, about this much, or I didn't eat. Then the day is closed.
- **US-E2 (P1):** while eating I tap „צלם“ on the current meal, take a photo, and I'm done. In the evening I send all
  waiting photos to Claude in one round, or say „בערך“ for each.
- **US-E3 (P1):** „בערך: קלה · רגילה · כבדה“ uses *my* usual sizes for that meal, shown in kcal before I tap.
- **US-E4 (P2):** in the morning Today tells me yesterday's dinner is missing and lets me finish it in two taps; it
  still counts for yesterday.
- **US-E5 (P2):** instead of a streak that resets, I see how many days I logged this week, and the last 8 weeks.
- **US-E6 (P2):** after a missed or a big day Kalil says something kind and shows the next step.

## Functional requirements

### E1 Close the day (N-1, N-3, N-14)
- **FR-E01 — Open meals.** `CloseDay.open(day)` (pure `:core`) lists, for a logical day, every slot that has a meal
  window (`meal_window`, in window order) where:
  - the window has started (for today: `startMin ≤ now`, both counted from the 04:00 day start, so a 00:30 window
    starts at the end of the day; for an earlier day: always). The day start is one constant,
    `DayState.DAY_START_MIN` (04:00; no setting changes it today — T555 ruling on R10/D8-10);
  - there is no live entry in that slot (a pending photo **is** an entry: it is listed under photos, not as open);
  - the slot is not in the day's `skippedSlots`.
  - **SNACK** is listed only when he usually snacks: a SNACK entry on ≥ 3 of the 7 days before
    (NC-3 answered: (a) only when he usually snacks).
  - OTHER is never listed (it has no window).
- **FR-E02 — Pending photos.** The same call lists the day's live entries with `aiStatus` PENDING or FAILED and a
  `photoPath` (one job: "a photo that needs details", D-75), oldest first. A ≤ 1.2 PROPOSED photo is **not** one: it
  has proposed numbers and its own REVIEW badge (T555 ruling on D8-03). One predicate, `DayState.waitingPhoto` /
  `PHOTO_WAITING_SQL`, is used by every reader, writer and query.
- **FR-E03 — The sheet „לסגור את היום“** (today) / „לסגור את אתמול“ (yesterday) / „לסגור את <date>“ (earlier day). A
  bottom sheet with:
  1. a line: „חסר: צהריים, ערב · 2 תמונות ממתינות“ (nothing missing → „הכל רשום“);
  2. one row per open meal (FR-E05…E08);
  3. a „תמונות ממתינות“ section (FR-E26), when there are any;
  4. the footer (FR-E09).
  It scrolls at 200 %; every chip is ≥ 48 dp; TalkBack reads each row as „ארוחת צהריים, לא נרשם“ then its actions.
- **FR-E04 — Doors to the sheet (P8):** the close-day notification (tap or „לסגור את היום“); Today's footer row (it
  replaces the switch „רשמתי את כל מה שאכלתי היום“, FR-E09); the yesterday card (FR-E50); History › a day ›
  „לסגור את היום“ for an earlier day. One sheet, one ViewModel, parameter = the logical day.
- **FR-E05 — Row actions** (one FlowRow per open meal, in this order):
  1. the known meal (FR-E07), when there is one;
  2. three size chips „קלה · 320“ · „רגילה · 450“ · „כבדה · 640“ (E3; the kcal is always shown, P1) — two at the
     50 / 2,500 clamp (FR-E30, G8-17);
  3. „לא אכלתי“;
  4. a trailing „+“ (TalkBack „פרטים לארוחת צהריים“) that opens Add food for that meal and day (the full tools).
- **FR-E06 — Each action writes at once** and shows the 6 s Undo snackbar (P9: „נרשם: ארוחת צהריים · רגילה · בטל“,
  „סומן: לא אכלתי צהריים · בטל“). The row leaves the list; Undo brings it back. No confirm. *(Snackbar superseded by
  011 A-10 (1.9): the change bar says it and is the Undo; the snackbar strings went in 1.9.1, F1-40g.)*
- **FR-E07 — The known meal = the first row of Add food's section 1 for that slot and day** (P11: the same rule as
  Add food, 007 FR-M20): „כמו אתמול · 520“ when the day before has live, counted, non-estimate entries in that slot;
  else the top `UsualNow` pick of his own (`UsualPick.Food`, never a bank basic) for `Now(at = the window's middle on
  that day, slot)`, labelled „כמו בדרך כלל: חביתה וסלט · 420“, logged at its usual amount (006 rules). No pick → no
  chip. The name is bidi-isolated (D7-08).
- **FR-E08 — „לא אכלתי“** adds the slot to `day_status.skippedSlots` (FR-E40). A skipped slot:
  - is not "open" (no row, no reminder, no yesterday card);
  - shows on Today as a quiet line in the meal card: „לא אכלת · בטל“ (tap → Undo-able unskip);
  - is cleared automatically when an entry is later logged in that slot on that day (one writer, same transaction).
- **FR-E09 — Footer.**
  - Nothing open and no pending photos → one button **„סגור את היום“** → `state = COMPLETE` (FR-E40); the sheet
    closes with „היום סגור ✓ · בטל“.
  - Something still open or pending → **„סגור כחלקי“** → `state = PARTIAL`; text under it: „ימים חלקיים לא נכנסים
    לחישוב היעד“. Nothing else is asked.
  - The day has no entries at all → also the link **„לא אכלתי היום בכלל“** → every window slot skipped and
    `state = FASTED` (Undo restores the row as it was).
  - Today's footer row on Today: open → „לסגור את היום“ (opens the sheet); closed → „היום סגור ✓“ + „פתח מחדש“
    (`state = null`, skipped slots kept; Undo).
- **FR-E10 — The notification (channel `meals`, reused — no new channel id; design-system §10).** One per logical
  day, at the close-day time:
  - **Settings › Reminders › „סגירת היום“**: on/off (default on) and a time (default 21:00). Stored as a
    `reminder_config` row of the new `ReminderType.CLOSE_DAY` with a `Daily(atMin)` schedule (no schema change; backed
    up with the other reminder rows). Quiet hours are the shared ones.
  - The time falls inside quiet hours → it rings 30 min before quiet hours start (the `DailySummaryTime` rule).
  - Intensity (DR-02) does not change a once-a-day reminder (as weigh-in).
  - Re-checked when it fires (G17): posted only if `CloseDay.open(today)` or pending photos are non-empty and the day
    has no `state`. Life modes: dropped in Sick/Break (`RESTING_DROPS`), posted in Travel (one gentle check, not a
    meal-window nag).
  - Text: title „לסגור את היום?“; body „חסר: צהריים, ערב · תמונה אחת ממתינה“.
  - **Actions (Android shows 3):**
    - exactly one open meal and no pending photos → [the known meal (FR-E07), if any] · „בערך: רגילה“ · „לא אכלתי“;
      the answer replaces the notification with „נרשם · בטל“ for 10 min (the `answerMeal` pattern,
      `ReminderScheduler.kt:298-313`), Undo by row ids;
    - otherwise → „לסגור את היום“ (opens the sheet) · „לא אכלתי יותר“ (skips every open meal; photos stay pending;
      answer with Undo; shown only when a meal is open — with only photos waiting there is nothing to skip, T555 R5) ·
      „אחר כך“ (30 min, same logical day, `NotificationGate.snooze`).
  - It is cancelled when the day gets a `state` or nothing is open and pending any more (any writer triggers
    `AlarmCoordinator.recompute()`).
- **FR-E11 — Merge with the evening reminders (P11, D-74).**
  - While close-day is on, a MEAL reminder whose fire minute is at or after (close-day time − 60 min) is not armed:
    close-day covers that meal. With the defaults the dinner reminder (21:15) is absorbed; breakfast, lunch and snack
    reminders are unchanged. Turning close-day off brings it back.
  - The weekly summary notice (`WEEKLY_SUMMARY`, Sunday 21:00–22:00) is held by the gate until 30 min after a
    close-day post on the same evening, so two Kalil notifications never land together.
  - Claude's daily SUMMARY (22:00, D-38) stays separate: another job (a reflection Claude writes) and another source.
    The export (FR-E45) tells Claude which meals are skipped, so it stops asking about them.
- **FR-E12 — An earlier day** opened from History or the yesterday card uses the same sheet; entries are written with
  `LogRequest.day` (back-filled: usual-now counts them for frequency only, 006 A-8).

### E2 Snap now, detail later (N-5…N-8)
- **FR-E20 — Where (D-71, P11 job map).** "Keep a record of this meal now without describing it" is its own job
  (Claude's „צלם ב-Claude“ gives an estimate now; this gives a photo now). It lives where the meal is:
  - **visible way:** a leading chip **„צלם לאחר כך“** / "Snap for later" with the AddAPhoto icon (A-8: not the
    PhotoCamera of „צלם ב-Claude“) in the chip row of today's meal in state NOW or MISSED (before „כמו אתמול“ and the
    usual chips, `TodayScreen.kt` `mealChips`); the icon is not in the string (007 A-27);
  - **fast way:** a **dynamic** launcher shortcut „צלם ארוחה“ (long-press Kalil's icon), published at app start by
    `ui/closeday/SnapShortcut.kt` for the running package (A-7; no `shortcuts.xml`), meal by the clock (MealPreselect,
    007 A-11);
  - **with the handoff experiment on (D-64):** the preview after Kalil's own camera gets a second button
    „שמור לאחר כך“ (the same writer) next to „שלח ל-Claude“.
  - Unchanged: the FAB (tap = the "+" sheet, 8 rows; long-press = Claude, D-52), the split row, Add food.
  (NC-2 answered: (a) the meal chip + a launcher shortcut)
- **FR-E21 — Capture.** The system camera via `TakePicture` into `cache/capture/` (no CAMERA permission; the
  `HandoffPhotoSource` pattern: the raw path is saved state, a cancel leaves nothing), then `PhotoStore.keep` (≤ 300 KB,
  `files/photos/yyyy/MM/`). One writer `FoodRepository.snap(SnapRequest(entryId, photoPath, slot, day))` writes a
  `food_entry` with `source = PHOTO`, `aiStatus = PENDING`, no items, the photo, in one transaction; idempotent by
  `entryId` (SM-F-05). Snackbar: „נשמרה תמונה לארוחת צהריים · בטל“ (Undo = soft delete; the file stays, D-40).
  *(Snackbar superseded by 011 A-10 (1.9): the change bar says it; `snap_saved*` went in 1.9.1, F1-40g.)*
- **FR-E22 — PENDING means "a photo waiting for details" (D-75).**
  - The startup sweep (`RecognitionRetired.run`) no longer touches PENDING (the WorkManager cancel and the key removal
    stay); the restore sweep (`RestoreService.sweepAiStatus`) is removed. `AiStatusTransitions.sweep` is retired with
    its doc updated: PENDING → CONFIRMED (details given) or stays.
  - A ≤ 1.2 PENDING row from an old backup now reads the same way — a photo without details — which is what it is.
  - FAILED rows (≤ 1.2, swept by 1.3–1.6) are the same job: one badge, one list (FR-E02), one review screen.
  - The review screen shows PENDING like FAILED (the photo, „שלח ל-Claude“, „בערך“, „הזנה ידנית“, delete) — never
    the "waiting for analysis" spinner.
  - Badge (both states): „ממתין לפרטים“ / "Needs details" (replaces „ממתין לניתוח“ and „להזנה ידנית“).
- **FR-E23 — Retention.** Photo retention (`BackupService.removeOldPhotos`) never deletes the phone copy of a photo
  whose entry is live and PENDING/FAILED.
- **FR-E24 — Totals.** A pending photo counts **0 kcal** and is excluded from every total, ring, protein and
  target maths (`counts` is unchanged: NONE/CONFIRMED only). It is shown with its thumbnail, „תמונה · 13:10“, „—“ for
  kcal and the badge. Under the day's kcal, while any exist: „+ 2 תמונות ממתינות“ (tap → the sheet), so the total is
  never mistaken for complete (P1). The day counts as **logged** (FR-E60) but not complete (FR-E42).
- **FR-E25 — Reminders.** A pending photo already counts as "logged" for its meal reminder (`ReminderScheduler.facts`,
  QA C1-1, unchanged).
- **FR-E26 — Finishing.** The sheet's „תמונות ממתינות“ section shows each photo (thumbnail, meal, time) with its three
  size chips for its meal (E3; writes the estimate onto *that* entry, FR-E33) and a trailing ⋮ (open the review,
  move to another meal, delete). Above the list: **„שלח הכל ל-Claude (3)“**.
- **FR-E27 — The Claude round (D-77).** „שלח הכל ל-Claude“:
  1. gives every pending entry in the round a Kalil ref `photo-` + 6 fresh random [a-z0-9] (D-59 rules) in its
     existing `claudeRef` column (no schema change);
  2. copies the round text to the clipboard (the verified D-60 route): the bundled instructions when his Claude
     Project is not set up (`claudeProjectSetUp`), then one line per photo „1 · ארוחת צהריים · 13:10 · ref
     photo-k7q2xz“, then „ענה בבלוק kalil נפרד לכל תמונה, עם ה-ref שלה“;
  3. sends the photos: with **„שליחה מרובה“** on (Settings › מתקדם, an experiment, **OFF by default** until the owner's
     M-ROUND run says Claude accepts it) all photos in one `ACTION_SEND_MULTIPLE` (`EXTRA_STREAM` list, ClipData with
     every URI, the text as `EXTRA_TEXT`); otherwise one photo at a time (`ClaudeHandoff.send` with that photo's line),
     the sheet showing „שלח תמונה 2 מתוך 3“ after each return;
  4. records the loop events (D-63) `round_sent` with the photo count.
- **FR-E28 — Coming back.** Claude's answer is shared or pasted as today. Contract amendment (claude-meal-share.md,
  still `v` 1):
  - A share may hold several blocks. Blocks are grouped by `ref`; the **last block per ref wins** (a correction).
    Blocks whose ref matches a live PENDING/FAILED entry (any `photo-` ref Kalil issued) each complete **that** entry:
    a review queue „תמונה 1 מתוך 3“ with the photo at the top; Confirm writes Claude's items onto the entry,
    `aiStatus = CONFIRMED`, `source = CLAUDE`, `importedAt` set, the photo kept (Constitution II: nothing before
    Confirm).
  - Blocks with no matching ref follow the 1.6 rule unchanged (the last one is the meal).
  - A non-ref import (any route) whose meal and day hold exactly one pending photo offers, in the review, a checked
    box „זו התמונה מ-13:10 — השלם אותה“: on → completes that entry instead of adding a second meal.
  - `skills/kalil-meal/SKILL.md` (the single source of the bundled instructions, D-60) gets the rule "a message that
    lists refs → one block per photo with its ref"; the instructions header version changes.

### E3 Rough size (N-2)
- **FR-E30 — `RoughSize.sizes(slot, day, history, targetKcal)`** (pure `:core`, test-first) returns light / regular /
  big kcal for a slot:
  - history = for each of the 28 logical days before `day`: that slot's counted kcal (NONE/CONFIRMED entries,
    **excluding** `source = ESTIMATE`, excluding Sick/Break days), only days where the slot has ≥ 1 such entry;
  - **n ≥ 5 days** → light = p25, regular = p50, big = p75 (linear interpolation between closest ranks);
  - **n < 5** → from the day's target: regular = share × target with shares BREAKFAST 0.25 · LUNCH 0.35 · DINNER 0.30
    · SNACK 0.10 · OTHER 0.10; light = 0.7 × regular; big = 1.4 × regular;
  - each rounded to the nearest 10, clamped to 50…2500 (`NutritionValidator.MAX_KCAL_PER_ITEM`), and kept strictly
    increasing with ≥ 10 % steps (light ≤ 0.9 × regular, big ≥ 1.1 × regular, adjusted from regular outward). At
    the 50 / 2,500 clamp a chip that would equal regular is dropped (G8-17), so a row can show two size chips
    (T555 D8-11).
- **FR-E31 — Labels:** „קלה · 320“ · „רגילה · 450“ · „כבדה · 640“ / "Light · 320" · "Regular · 450" · "Big · 640".
  TalkBack: „ארוחה רגילה, 450 קלוריות, רשום“.
- **FR-E32 — The entry:** `source = ESTIMATE` (new `FoodSource` constant, appended last), `aiStatus = NONE`, one item
  named „ארוחת צהריים · רגילה (בערך)“ / "Lunch · regular (estimate)" in the app language at write time, kcal = the
  size, P/C/F = 0, `origin = MANUAL`, `learn = false`, no library link. It counts in totals and in the target maths
  (an estimate is his best number; FR-E42 decides the day).
- **FR-E33 — On a pending photo** a size chip turns *that* entry into the estimate (items as FR-E32, `source =
  ESTIMATE`, `aiStatus = CONFIRMED`, photo kept); Undo restores PENDING.
- **FR-E34 — Never learned, never suggested:** an ESTIMATE entry never creates or uses a library row, never appears in
  usual-now (filtered in `UsualNowSource`, defensive), is skipped by „כמו אתמול“ (a slot with only estimates offers no
  chip), and never feeds `RoughSize` itself.
- **FR-E35 — Editing an estimate** in the edit sheet: changing its kcal keeps it an estimate; adding or replacing items
  makes it a normal manual entry (`source = MANUAL`). Badge for an estimate: „בערך“ / "Estimate".
- **FR-E36 — Where sizes appear:** the close-day rows, the pending photo rows, the close-day notification's
  „בערך: רגילה“, and the review screen of a pending photo. Not in Add food (P11: Add food is for real foods; the
  quick-calories row already takes a typed number).

### Day states and the target (N-4, N-15) — data change (D-72)
- **FR-E40 — Data (schema 4, additive):** `day_status` gains
  - `state` TEXT nullable — `COMPLETE | PARTIAL | FASTED`; null = no state (a row written by ≤ 1.6, or reopened);
  - `skippedSlots` TEXT NOT NULL DEFAULT '' — the skipped `MealSlot` names, sorted, comma-separated (codec in `:core`
    `SkippedSlots`: unknown names are dropped on read, never fail).
  - `markedComplete` stays and is kept in sync by the one writer: `true` ⇔ `state ∈ {COMPLETE, FASTED}`. A ≤ 1.6 row
    with `markedComplete = true` and `state = null` reads as COMPLETE.
  - One writer: `DayStatusRepository` (`setState`, `skip`, `unskip`, `reopen`), `WriteClock` stamps, inside the food
    write transaction when an entry clears a skip (FR-E08).
- **FR-E41 — `DayState.of(row, entries)`** (pure `:core`) is the one reading of a day used by Today, History, the
  sheet, the target and the export: `NONE · OPEN · COMPLETE · PARTIAL · FASTED`, plus `skipped`, `pendingPhotos`.
- **FR-E42 — Target maths (`AdaptiveTdee.isComplete`, `DayTarget.isComplete`):** in this order —
  1. a day with a live pending photo → **not complete** (unknown intake);
  2. `PARTIAL` → **not complete**, even when ≥ 2 meals and ≥ 60 % (regression: complete in 1.6.0);
  3. `FASTED` → complete with its counted kcal (usually 0) — **counted as 0**, never skipped;
  4. `COMPLETE` → complete (as `markedComplete` today);
  5. otherwise the 1.6 heuristic, unchanged.
  A day with nothing logged and no state stays out (unknown ≠ 0, unchanged, `WeeklyTarget.kt:165`).
  `DayIntake` gains `state` and `pendingPhotos`; `WeeklyTarget.intake` fills them.
- **FR-E43 — History:** the calendar dot uses FR-E42 (COMPLETE filled, LOGGED hollow); a FASTED day shows a hollow dot
  with „צום“ in its TalkBack text; a PARTIAL day shows LOGGED.
- **FR-E44 — Backup format 3** (contracts/backup-format.md): `dayStatuses[]` records carry `state` and `skippedSlots`;
  `foodEntries[].source` may be `ESTIMATE`; `reminderConfigs[].type` may be `CLOSE_DAY`. Converter 2 → 3 fills
  `state: null`, `skippedSlots: ""` (a value the record has always wins). Fixture `backup-v3.json`; v1 and v2 keep
  restoring. 1.6's guard refuses format 3 (it would drop the new fields and map `CLOSE_DAY` to its first enum).
  `EnumTolerance` gets `ReminderType → none` handling: an unknown reminder type row is **skipped**, never mapped to
  WATER (a duplicate water row).
- **FR-E45 — Export to the data repo** (contracts/data-repo-layout.md): each day file adds `state`
  (`complete|partial|fasted|null`), `skippedMeals` (slot names) and `photosAwaitingDetails` (count); `complete` keeps
  its meaning (FR-E42). `ops/claude-review-prompt.md`: don't ask about skipped meals; after the close-day time, don't
  nudge about meals (close-day owns the evening).

### E4 Yesterday is still open (N-9)
- **FR-E50 — The morning card** is the Today hero (`NextAction`, `TodayRules.nextAction`) — one place for "what to do
  now", no new card: `NextAction.Yesterday(open, photos)` comes **after** a fast event and **before** any meal action,
  only on today (`dayOffset = 0`) from the day start until 12:00 local, when yesterday has open meals or pending photos
  and no `state`. Not in a life mode (Travel, Sick, Break: `mealNudges` is off — T555 D8-09). Text: „אתמול חסרים: ערב“ (+ „· 2 תמונות“); action „להשלים“ → the sheet for yesterday. ⋮ „לא עכשיו“
  hides it for that day (device-only key, `DeviceLocalStore`).
- **FR-E51 — Counts:** anything finished for yesterday counts for yesterday (consistency, target, History) — the
  entry's logical day is yesterday's (`LogRequest.day`).
- **FR-E52 — Two quiet days:** `SuggestLifeMode` (2 days with nothing, 002 US-D8) keeps its place and gets the kind
  line of FR-E71; the yesterday card is not shown on top of it.

### E5 Consistency instead of the streak (N-10…N-12, D-73)
- **FR-E60 — One "logged day" rule** (`LoggedDay` in `:core`), used everywhere a day is "logged": the Today chip, the
  Progress bars, `WeeklyStats.daysLogged` (weekly summary, Weekly Story) and History's LOGGED dot. A logical day is
  logged when it has **any** of:
  - a live food entry with `loggedAt ≤ now` (any `aiStatus`, so a pending photo counts; a planned entry ahead counts
    once its time has come);
  - a `state` (COMPLETE, PARTIAL, FASTED) or a non-empty `skippedSlots`.
  Water alone does not count. Averages (avg kcal, on-target days) keep using counted entries only.
- **FR-E61 — Today header:** the logging `StreakChip` is replaced, in the same place and with the same conditions
  (today only, hidden in Sick/Break), by a consistency chip „השבוע: 3 מתוך 3“ / "This week: 3 of 3":
  - week = Sunday–Saturday (`WorkoutStats.weekStart`, the weekly summary's week);
  - denominator = the week's days before today, plus today once it is logged; Sick/Break days are left out;
  - numerator = logged days among them;
  - on the week's first day before anything is logged (denominator 0): „שבוע שעבר: 6/7“;
  - tap → a sheet: what counts as a logged day, the 8-week bars (FR-E62), and „גם „לא אכלתי“ ו„בערך“ נחשבים“.
  (NC-1 answered: „השבוע: 3 מתוך 3“)
- **FR-E62 — Progress › Insights, first card „ימים עם רישום“:** 8 bars (this week and the 7 before), each 0–7
  logged days with its number; this week drawn as in progress; paused days marked; one neutral data colour, no
  thresholds, no red (dataviz rules); TalkBack lists the eight numbers.
- **FR-E63 — Retired:** `LoggingStreak` (`core/today/TodayHeader.kt:25-56`), the logging streak strings
  (`streak_days*`, `streak_freeze_cd`, `streak_info_*`) and `observeLoggedDays`' counted-only query. The fasting
  streak (`FastingHero`, `FastHistory.streak`) is a different job and stays. `StreakChip` stays for it.

### E6 Kind lapse copy (N-13)
- **FR-E70 — `LapseLine.of(yesterday, daysSinceLogged, target)`** (pure `:core`): at most one line on today's Today,
  morning to 12:00, in the yesterday card (FR-E50) or, when that card isn't due, as a dismissible one-line card under
  the header (once per day, device-only key):
  - **missed** (yesterday not logged, FR-E60, and not paused) → FR-E71 line A;
  - **back after ≥ 2 missed days** → line B (shown once, on the first day something is logged again);
  - **big day** (yesterday counted kcal ≥ 125 % of yesterday's target, state not PARTIAL, no pending photos) → line C;
  - nothing in Sick/Break/Travel days for big days.
- **FR-E71 — Strings** (he / en):
  - A: „אתמול לא נרשם — זה בסדר. יום אחד הוא רק נתון. אפשר להשלים בקצרה, או פשוט להמשיך מהארוחה הבאה.“ / "Nothing
    logged yesterday — that's okay. One day is just data. Fill it in roughly, or just carry on from your next meal."
  - B: „טוב שחזרת. לא צריך להשלים הכל — מספיק לרשום את הארוחה הבאה.“ / "Good to have you back. No need to fill in
    everything — just log your next meal."
  - C: „אתמול היה יום גדול. יום אחד לא משנה את המגמה — היום הוא יום רגיל.“ / "Yesterday was a big day. One day
    doesn't change the trend — today is a normal day."
  - Close: „היום סגור ✓“ / "Day closed ✓"; partial: „נסגר כחלקי — לא נכנס לחישוב היעד“ / "Closed as partial — it
    won't be used for your target". *(Superseded by 011 A-10 (1.9): the change bar says it; `snack_day_*` went in
    1.9.1, F1-40g.)*
- **FR-E72 — Never:** red, „רצף“ + loss words („נשבר“, „איבדת“, „מתחיל מחדש“) / "streak lost", "start over",
  "broke"; compensation advice („תאכל פחות היום“, "make up for it"); the target never drops after a big day (the
  weekly update is the only mover, plan.md §2). `CopyLintTest` bans the listed phrases in he and en.

### Names (P7)
- **FR-E80:** „לסגור את היום“ (action) · „היום סגור“ (state) · „סגור כחלקי“ · „לא אכלתי“ · „כמו בדרך כלל“ ·
  „בערך“ with „קלה / רגילה / כבדה“ · „צלם“ (snap now; never „צלם ב-Claude“, which stays Claude's) · „ממתין לפרטים“ ·
  „תמונות ממתינות“ · „שלח הכל ל-Claude“ · „ימים עם רישום“. en: "Close the day" · "Day closed" · "Close as partial" ·
  "I didn't eat" · "As usual" · "About" with "Light / Regular / Big" · "Snap" · "Needs details" · "Waiting photos" ·
  "Send all to Claude" · "Days logged".

## Tap budgets (P10; counted from Today or the notification; typing and the system camera not counted)

| Action | 1.6.0 | 1.7.0 |
|---|---|---|
| Keep a photo of the meal now | not possible (Claude only) | **1** (meal chip „צלם“) + the camera |
| One missing meal „as usual“ / „בערך: רגילה“ / „לא אכלתי“ from the notification (one meal open) | not possible | **1** |
| The rest of the day „לא אכלתי יותר“ from the notification | not possible | **1** |
| A missing meal from the sheet (known meal / a size / didn't eat) | 3+ (+ › search › row) | **2** (footer or notification › chip) |
| A pending photo „בערך“ | not possible | **2** (sheet › size chip) |
| Send every pending photo to Claude | 2 per photo | **2** (sheet › „שלח הכל ל-Claude“; one at a time: +1 per photo) |
| Close the day when everything is answered | 1 (switch) | **1** more in the sheet |
| Yesterday's missing dinner in the morning | 4+ (‹ › + › …) | **2** (card › chip) |

## Success criteria
- **SC-E1 (outcome, owner — not a release gate):** logged days per week (FR-E60). Baseline: the 8 weeks before he
  installs 1.7.0 (the Progress bars show them). Aim: ≥ 6/7 days in ≥ 3 of the 4 weeks after (Patel 2020's
  "consistent tracker"). Reviewed by the architect at 1.8 planning.
- **SC-E2:** every 1.7.0 budget above is met in UI tests at 100 % and 200 %, he and en.
- **SC-E3:** `MigrationTest` 3 → 4 with real-shaped v3 rows (incl. tombstones and `markedComplete` days) keeps every
  row and value; `FROZEN_V3_SHA256` stays green; `FROZEN_V4_SHA256` is set at release; fixtures v1, v2, v3 restore;
  a v3 round trip is byte-stable.
- **SC-E4:** `AdaptiveTdeeTest`: PARTIAL and pending days excluded, FASTED counted at 0, unknown days skipped; the
  PARTIAL regression is red on 1.6.0.
- **SC-E5:** fake-clock suite: with default settings, from 19:00 to quiet hours at most **one** food notification per
  evening (close-day; the dinner reminder absorbed), and the Sunday weekly notice ≥ 30 min after it.
- **SC-E6:** a PENDING photo survives an app restart and a backup restore as PENDING (regression red on 1.6.0), and its
  file survives retention.
- **SC-E7:** a first-time audit (D-48 shape) of the sheet, the notification, the snap chip and the consistency chip
  finds 0 S1/S2; `CopyLintTest` green with the FR-E72 bans.
- **SC-E8:** every row of the function table has a test or a `[D]` step that proves it.

## Risks (docs/risks.md)
- **R41** migration 3 → 4 on the owner's data · **R42** pending photos pile up and the totals read low · **R43**
  estimates skew the adaptive target · **R44** evening notification fatigue · **R45** a Claude round completes the
  wrong photo · **R46** the consistency chip reads as a score / pressure · **R47** losing the streak feels like a loss ·
  **R48** more snaps grow photo storage (R07).

## Decisions (docs/decisions.md)
- **D-70:** 008 scope and P12 (approximate beats empty); one release v1.7.0.
- **D-71:** snap-now placement (the current meal's chip + a launcher shortcut; FAB and the "+" sheet unchanged).
- **D-72:** day states = two columns on `day_status` (schema 4), not a new table and not a no-schema hack; backup
  format 3.
- **D-73:** one logged-day rule; consistency replaces the logging streak (the fasting streak stays).
- **D-74:** close-day absorbs the evening meal reminders; the weekly notice waits 30 min; Claude's SUMMARY stays.
- **D-75:** PENDING = a photo waiting for details; the startup/restore sweep is retired; 0 kcal until finished.
- **D-76:** rough sizes = his p25/p50/p75 per slot over 28 days (≥ 5 days), else the target split; estimates are never
  learned or suggested.
- **D-77:** the Claude round: Kalil-issued `photo-` refs, several blocks per share (last per ref wins), clipboard text
  first, `ACTION_SEND_MULTIPLE` an experiment OFF until M-ROUND.

## Function table
SC-E8: every 1.6.0 function 008 touches, where it lives in 1.7.0, and its proof. Test names are `class › test` with the
flow id; `[D]` steps go to `ops/manual-tests.md` › QA pass 1.7.0.
*Test class names corrected to the real classes at T554 (2026-12-02); the rows and the cases are unchanged.*

| # | 1.6.0 function | 1.7.0 place | Proved by |
|---|---|---|---|
| 1 | Today footer switch „רשמתי את כל מה שאכלתי היום“ | footer row „לסגור את היום“ → the sheet; closed → „היום סגור ✓ · פתח מחדש“ | `F41CloseDaySheetTest › F41_G1`, `F41_R1` |
| 2 | `markedComplete` counted by the target | `state` COMPLETE/FASTED (kept in sync) | `AdaptiveTdeeTest › F45_G2…`; `F45DayStatusDataTest › F45_G1` |
| 3 | Dinner meal reminder 21:15 | absorbed by close-day while it is on; back when off | `F41CloseDayNotificationTest › F41_M1`, `F41_M2` |
| 4 | Breakfast / lunch / snack reminders | unchanged | `F41CloseDayNotificationTest › F41_M1` |
| 5 | Meal reminder actions (כמו אתמול · log X · Claude · Later) | unchanged | `T418MealReminderActionsTest` |
| 6 | Weekly summary notice Sunday 21:00 | ≥ 30 min after close-day | `F41CloseDayNotificationTest › F41_E2` |
| 7 | Claude daily SUMMARY 22:00 | unchanged; export adds day state | `F45DayStatusDataTest › F45_E3` |
| 8 | Review screen FAILED: photo + „שלח ל-Claude“ | the "needs details" review for PENDING and FAILED | `F42PendingReviewTest › F42_G3` |
| 9 | Badges „ממתין לניתוח“ / „להזנה ידנית“ | one badge „ממתין לפרטים“ | `F42PendingReviewTest › F42_U1`; `CopyLintTest › F45_U1` |
| 10 | Startup and restore sweep PENDING → FAILED | retired | `RecognitionRetiredTest › F42_R1`; `RestoreServiceTest › F42_R2` |
| 11 | Photo retention | skips pending photos | `BackupServiceTest › F42_E2` |
| 12 | Claude import: last block wins | per ref; photo refs complete their entries | `ClaudeRoundTest › F42_M1…`; `F42ClaudeRoundTest › F42_G4`, `F42_B2` |
| 13 | Snap in Claude / Paste / FAB long-press | unchanged | `F39ClaudeSplitRowTest › F39_G1`; `ComponentBehaviorTest` |
| 14 | Handoff preview (experiment) | + „שמור לאחר כך“ | `F42SnapNowTest › F42_M2` |
| 15 | Logging streak chip + info sheet | consistency chip + sheet | `F44ConsistencyTest › F44_G1`, `F44_U1` |
| 16 | Fasting streak chip | unchanged | `FastingHeroTest` |
| 17 | Weekly summary „days logged“ | the one rule (FR-E60) | `WeeklySummaryStatsTest › F44_M1` |
| 18 | History dots | FR-E42/E43 | `DayHistoryTest › F45_M2` |
| 19 | NextAction (fast · meal · water · Claude · life mode) | + Yesterday before meals until 12:00 | `YesterdayCardTest › F44_G3…`; `F44MorningTest › F44_G3` |
| 20 | Usual-now, „כמו אתמול“ | unchanged; estimates excluded | `F43EstimateWritesTest › F43_B2`; `F41CloseDaySheetTest › F43_B3` |
| 21 | Quick calories | unchanged (sizes are not in Add food) | `F37AddFoodBudgetTest › F37_G2` |
| 22 | Backup v1/v2 restore | unchanged + v3 | `F45BackupFormat3Test › F45_G3`, `F45_R1` |
| 23 | A real evening and morning | — | `[D] F41 U2`, `[D] F44 U2` |

## Clarifications
- **2026-12-02 — owner (multiple choice):**
  - **Q-1:** all six items go into 1.7.0 (close the day, snap now / detail later, rough size, yesterday is still
    open, consistency, kind lapse copy).
  - **Q-2:** photos are stored in Kalil and backed up — the existing `PhotoStore` and folder-backup behaviour (R07,
    photos in the folder by default, retention as set).
- **2026-12-02 — architect (within the brief):** the data option (D-72), the streak decision (D-73), the evening merge
  (D-74), the camera placement (D-71, pending NC-2), PENDING semantics (D-75), the Claude round (D-77).

Answered by the owner 2026-12-02 (multiple choice; all recommended options):
- **NC-1** → (a) „השבוע: 3 מתוך 3“ (days so far).
- **NC-2** → (a) the meal chip („צלם לאחר כך“, A-8) + a dynamic launcher shortcut (A-7).
- **NC-3** → (a) snack in the close-day list only when he usually snacks (≥ 3 of the last 7 days).
- **NC-4** → keep line C (A-13 wording, at most once per 7 days).
- Build approved: "כן, עד הסוף" — build, gate, review, merge and APK in one run, local builds (`[skip ci]`).

Original questions (kept for the record):
- **NC-1** FR-E61 chip wording — (a) „השבוע: 3 מתוך 3“ (recommended) · (b) „3/7 ימים השבוע“.
- **NC-2** FR-E20 snap-now place — (a) meal chip + launcher shortcut (recommended) · (b) also a "+" sheet row · (c)
  FAB long-press.
- **NC-3** FR-E01 snack in the close-day list — (a) only when he usually snacks (recommended) · (b) always · (c) never.
