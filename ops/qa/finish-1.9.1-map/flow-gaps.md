# Flow-shape gaps — 27 catalog cases to add (v1.9.1 finish)

Each case is written in the style of its catalog (`specs/001-mvp-core/qa-flows.md` F01–F13/F20,
`specs/002-design-refresh/qa-flows.md` F14–F19, `specs/011-calm-home/qa-flows.md` F60–F64). Shape letters:
G B M E I R U. The number is the next free one for that shape in that flow (all 27 shapes are empty, so all are 1,
except where noted). Paste the bullet under its flow; register it in `android/scripts/qa_coverage.py`.
"Proven by" = an existing test that already proves the case (rename/tag it with the new id); "Write" = the test to add.

| # | id | case | status |
|---|---|---|---|
| 1 | F01-M1 | Hebrew + folder with a backup + Start fresh + notifications denied | write (extends F01 rig) |
| 2 | F03-M1 | change made while the folder is revoked reaches the next backup | write |
| 3 | F04-R1 | a deleted food from days ago restored from „שינויים“ | partly proven; write |
| 4 | F08-U1 | first weigh-in: card, trend wording | write |
| 5 | F11-M1 | weekly summary vs close-day at 21:00 | proven |
| 6 | F11-R1 | summary saved before a crash still notifies once | proven |
| 7 | F11-U1 | first week: summary of the logged days only | write |
| 8 | F12-M1 | language switch while the bar shows a change | write |
| 9 | F12-I1 | process death right after a language switch | write |
| 10 | F12-R1 | restore brings language + appearance back | proven |
| 11 | F13-M1 | public app next to the beta, data moved by backup | proven |
| 12 | F13-I1 | update install interrupted | device |
| 13 | F13-R1 | 1.8 → 1.9 in place: data kept, journal empty, „מה זז“ once | proven |
| 14 | F13-U1 | first update: the link and What's new | proven + device |
| 15 | F14-U1 | first visit to Appearance | partly proven; write |
| 16 | F16-R1 | Confirm refused by a closed day, kept, saved once later | partly proven; write |
| 17 | F16-U1 | first tap on Food's „+“ | proven |
| 18 | F17-I1 | reboot during Sick | write |
| 19 | F17-U1 | first look at life modes | write |
| 20 | F18-R1 | missed Monday, story made once on the next start | write |
| 21 | F18-U1 | first story ever, short week | partly proven; write |
| 22 | F19-R1 | notifications back on mid-fast → ongoing notification returns | write |
| 23 | F19-U1 | first widget placed | device |
| 24 | F20-M1 | first run: no Claude, no GitHub, notifications denied | write (= J1 test) |
| 25 | F60-R1 | flings, then a process death: still 20, journal empty | write (XS) |
| 26 | F62-U1 | a stranger undoes an older change from „שינויים“ | write |
| 27 | F64-U1 | first notification change reads „מהתראה“ in „שינויים“ | write |

---

## F01 First launch & onboarding
- **M1** [A] Hebrew on Welcome, Start fresh, a folder that already holds a backup → "Restore this backup" is offered,
  he continues fresh, denies notifications → Today in Hebrew with the computed target and the reminders-off line; the
  folder's old backup is kept as `kalil-previous`, never overwritten.
  - Proven in parts: `F01OnboardingFlowTest.F01_G2 …`, `F01OnboardingFlowTest.F01_B3 …`, `BackupServiceTest.first backup into a folder that already has one keeps it as kalil-previous`.
  - Write: `F01OnboardingFlowTest` `F01_M1 …` — MainActivity rig, `iw` qualifier; seed the tree URI with a
    `kalil-latest.json` (as `F02RestoreFlowTest` does); deny POST_NOTIFICATIONS; type per character. Assert screen
    (Hebrew, status line), DB (profile, target), folder files (`kalil-previous.json` exists, bytes equal the seed). M.

## F03 Continuous backup
- **M1** [A] A meal is logged while the folder permission is revoked (banner on home) → re-pick the folder → the next
  backup holds that meal; nothing logged in between is lost and the banner clears.
  - Proven in parts: `F03BackupFlowTest.F03_B1 folder permission revoked - Today banner, app keeps working, re-pick clears the banner`.
  - Write: `F03BackupFlowTest` `F03_M1 …` — same setup as F03_B1; between revoke and re-pick `food.log("Soup")`;
    after re-pick run the worker; parse `kalil-latest.json` → contains Soup; `TodayUiState.backupBroken == false`. S.

## F04 Log food
- **R1** [A] A food deleted by mistake three days ago (the bar has long moved on) → „שינויים“ › „עוד ימים“ › that day ›
  „החזר“ → back in its day and meal with its items; that day's total is back; today's is unchanged.
  - Proven in parts: `T606RecentlyDeletedRevertTest.F61_R1 T606 C-7 a 1_9 delete comes back as the revert of its group`; `F04LoggingFlowTest` M2 (Undo same id); `F65HomeBudgetTest.F61_U2 …` (today only).
  - Write: `ChangesSheetUiTest` `F04_R1 …` — log + delete on day −3 (`t.advance` back/forward or `day=`), `ChangesContent`
    → "More days" → the day → "Restore"; assert DB same entry id live, `observeDay(day-3)` kcal restored, today
    unchanged, one REVERT group. S.

## F08 Weight & adaptive target
- **U1** [A] First time, no weigh-in yet: the Weight card says there is no weigh-in and offers „שקילה“; after the first
  weigh-in the Weight area shows it and says the trend needs a few more weigh-ins (never a made-up trend), en + he.
  - Write: `ui/areas/T610AreasTest` `F08_U1 …` — empty TestDb; home card text (no number, "Weigh in"); weigh in 92.0 via
    `rig.vm.logWeight`; open the Weight area: row 92.0, trend line "needs more weigh-ins" wording (check `weight_*`
    strings), no slope number; DB one row; `iw` twin. S.

## F11 Coach & weekly review
- **M1** [A] The weekly summary is due Sunday 21:05 while the close-day question posts at 21:00 → both arrive; the
  summary waits until 21:30 (A-6), never two food notifications at once.
  - Proven by: `F41CloseDayNotificationTest.F41_E2 A-6 close-day posted at 21-00 - the weekly summary due 21-05 waits until 21-30` (add the `F11_M1` id to its name).
- **R1** [A] A weekly summary saved just before a crash still gets its notice after the restart — once.
  - Proven by: `WeeklySummaryTest.SM-T-17 a summary saved just before a crash still gets its notice - once` (add `F11_R1`).
- **U1** [A] First Sunday after install with only 3 days logged → the summary counts those 3 days (averages over logged
  days, "3 of 7 days logged"), kind wording, no number for days without data; en + he.
  - Proven in parts: `WeeklySummaryTest.a missed Sunday is caught up on Monday, and a week with nothing logged is skipped`; core `WeeklySummaryStatsTest`.
  - Write: `coach/WeeklySummaryTest` `F11_U1 …` — install date (profile createdAt) Thursday, log Thu–Sat, run Sunday
    21:00; assert the stored summary's day count 3 and averages over 3; render the Claude feed card (or Weekly
    Story B1 card) and assert the text. S.

## F12 Settings, language, appearance
- **M1** [A] Switch English → עברית while the change bar shows "Deleted: Toast" → the bar re-renders in Hebrew
  („נמחק: Toast …“) for the same change and its „בטל“ still brings Toast back.
  - Write: `ui/changes/ChangeBarUiTest` `F12_M1 …` — TodayRig; delete Toast; switch locale (as `AppShellRtlTest` does,
    `RuntimeEnvironment.setQualifiers("iw")` + recreate / `LocalConfiguration`); assert Hebrew sentence, same
    `rig.bar.state.value.group.groupId`; tap „בטל“ → DB live. S.
- **I1** [A] Process death right after switching the language in Settings → Kalil restarts in the chosen language;
  `profile.language` is saved and exported.
  - Write: `qa/F12SettingsFlowTest` `F12_I1 …` — Hilt app; Settings › Language › עברית; `activity.recreate()` /
    new activity scenario; assert Hebrew title „היום“, `profileDao().get().language == "he"`, DataRepoExporter profile
    language "he". S.
- **R1** [A] A backup restore brings back the language and the appearance; the app re-renders in them at once.
  - Proven by: `F02RestoreFlowTest.F02_R1 F02_U2 after restore - reminders rescheduled, language applied, keys asked again, tips on` + `F14ThemesFlowTest.F14_R1 restoring a backup restores the appearance` (tag both `F12_R1`).

## F13 Updates & signing
- **M1** [A] The public app (`app.kalil`) installed next to the beta finds the beta's backup in the shared folder and
  restores it; afterwards each app writes its own files (D-92 data move).
  - Proven by: `T580MoveToPublicAppTest.F57_R1 T580 A-17 a folder holding only the beta's latest file is found and restored by the public app` + `BackupServiceTest.F28_B2 SM-D-02 alpha and beta share one folder - each writes its own files, restore lists both`.
- **I1** [D] The update install is interrupted (cancel at the installer, or the battery dies mid-install) → the old
  version still opens with all data; installing again succeeds over it.
  - Device: 1. Download a newer `kalil.apk`; start the install and press Cancel. 2. Open Kalil. [old version, all
    data] 3. Install again to the end. [new version, same data, What's new once]
- **R1** [A] After an in-place update from 1.8 (schema 5) the data is all there, the change journal starts empty and
  „מה זז“ shows once; „הבנתי“ ends it for good.
  - Proven by: `F13UpdateFlowTest.F13_G1 data survives an update - the on-disk database reopens with every row (no destructive fallback)`, `MigrationTest` (F62_R2 v5→v6), `T613WhatMovedTest.F65_R1 A-16 an in-place update with 1_8 data shows it once - Got it ends it for good`.
- **U1** [A+D] First update: Settings › About › Update opens the public Latest release page; after installing, What's
  new lists this version's items in his language, once.
  - Proven (A) by: `T581UpdateLinkTest.F57_G2 T581 the update link is the Latest release page of the public repo` + core `WhatsNewTest.shown once after an update, not on a fresh install, before setup, or with old notes`.
  - Device: tap Update → browser shows Latest with `kalil.apk` + SHA-256; install; What's new in Hebrew once.

## F14 Themes, contrast, reduce motion
- **U1** [A] First visit to Settings › Appearance: each theme swatch has its name for TalkBack, the current one reads
  as selected, and contrast / reduce motion say in words what they change; en + he, 200 %.
  - Proven in parts: `AppearanceTest.F12_G2 tapping a theme swatch picks it - selection is announced`.
  - Write: `ui/settings/AppearanceTest` `F14_U1 …` — semantics: every swatch has a non-empty cd with the theme name,
    exactly one `isSelected()`, the two switches have a description line; `iw` + `fontScale = 2f` twin. XS.

## F16 Capture continuity & motion
- **R1** [A] Confirm on a Claude review for a closed day → „ביטול“ in the ask keeps the review open with its items;
  „פתח והוסף“ later saves it once with exactly one CONFIRM haptic.
  - Proven in parts: `T612aOutsideFoodTest.F-D94 a Claude answer - Cancel keeps the review and writes nothing`, `F16CaptureMotionTest.F16_G2 Confirm plays exactly one CONFIRM at commit`.
  - Write: `qa/F16CaptureMotionTest` `F16_R1 …` — reuse the haptics recorder of F16_G2 with the T612aOutsideFood setup;
    assert after Cancel: review still shown, DB 0, haptics 0; after open-and-add: DB 1, haptics [CONFIRM]. S.
- **U1** [A] First tap on Food's „+“ (Log something): every row says in words what it does, Snap in Claude first, Paste
  next; TalkBack offers "Snap in Claude" as the long-press action.
  - Proven by: `F16CaptureMotionTest.F16_G1 one tap on the main button lists every way to log, labelled (003 FR-E09)` + `F39ClaudeSplitRowTest.F39_U1 TalkBack reads two buttons, Snap at the start in RTL, each at least 48 dp`.

## F17 Life modes
- **I1** [A] A reboot while Sick: the re-armed alarms still follow Sick (water only, no meal nag, the close-day question
  rests); after the planned end Normal comes back with every alarm.
  - Proven in parts: `F17LifeModesTest.F17_G1 Sick - water reminders only, no meal nag, nothing ongoing for the fast, calm Today`, `F41CloseDayNotificationTest.F41_B3 Sick rests from it, Travel still gets it`, `F06RemindersFlowTest.F06_I1 reboot - every enabled reminder is armed again`.
  - Write: `qa/F17LifeModesTest` `F17_I1 …` — start Sick; send `ACTION_BOOT_COMPLETED` to the boot receiver (as
    `F06RemindersFlowTest.assertReArmedAfter`); `FakeAlarms.keys()` has WATER, no MEAL / CLOSE_DAY. S.
- **U1** [A] First look at life modes (avatar menu): each mode says in one line what changes (reminders, targets, the
  week count), Normal is marked current, in his language.
  - Write: `qa/F17LifeModesTest` (or `LifeModeScreenshotTest` neighbour) `F17_U1 …` — render the life-mode sheet;
    assert four rows with their description strings, Normal `isSelected`; `iw` twin. XS.

## F18 Weekly Story
- **R1** [A] The phone was off on Monday morning → on the next start the story for the week just ended is built once
  (five stored cards), never twice, and the status line offers it.
  - Write: `qa/F18WeeklyStoryTest` `F18_R1 …` — TestDb at Tue 10:00 with last week's persona data; run the story
    builder twice (two starts); assert one stored story with 5 cards; T611 status line text "Your week's story is
    ready". S.
- **U1** [A] The first story ever (a short first week): the cards say it is the first week, the rough-week copy is
  kind, TalkBack reads each card as one node; en + he.
  - Proven in parts: `F18WeeklyStoryTest.F18_B1 a week with under 3 logged days - the rough-week variant, kind copy, one small step`, `F18_E2 no auto-advance - the first card stays, each card is one readable node`.
  - Write: `F18WeeklyStoryTest` `F18_U1 …` — install on Thursday, 2 days logged; assert the first-week wording and
    no week-over-week comparison ("vs last week" absent). XS.

## F19 Lock screen, widgets, notifications
- **R1** [A] Notifications were off when the fast started; he turns them back on mid-fast and returns to Kalil → the
  ongoing fasting notification comes back with the right remaining time (no second fast, no burst).
  - Write: `qa/F19FastingLiveTest` `F19_R1 …` — start fast with POST_NOTIFICATIONS denied (nothing posted); grant;
    trigger the resume path (`FastingAlarms` refresh as `F56_M1` does for water); assert one ongoing notification,
    chronometer base = fast end; `fastDao` one open fast. S.
- **U1** [D] First time adding a widget: the picker preview and the first render show today's numbers (never a blank
  "loading"), and a tap opens Kalil on home.
  - Device: 1. Long-press the home screen › Widgets › Kalil › add the checklist widget. [today's meals, water and
    weigh-in at once] 2. Tap it. [Kalil opens on home] 3. Repeat in Hebrew and dark theme. [RTL, readable]

## F20 First run end-to-end
- **M1** [A] First run with Claude not installed, GitHub skipped and notifications denied → More has no Claude row, Snap in
  Claude (Food „+“) opens the Play Store page, and home's status line says reminders are off with Fix → nothing is a
  dead end.
  - Proven in parts: `F20ClaudeSetupTest` (U3), `F20FirstRunAppTest.F20_E1 a notification's fix opens the exact Settings section, not the top of Settings`, `F01OnboardingFlowTest.F01_B3 …`.
  - Write: the J1 test (`F01OnboardingFlowTest`) covers it — name it `F20_M1 J1 …`. M.

## F60 Scroll never deletes
(The 011 matrix has "n/a" for Recovery; this case makes it concrete.)
- **R1** [A] After the 20-entry fling session the process dies → Food reopens with the same 20 entries, „שינויים“ has
  nothing new and no bar shows.
  - Write: `ui/today/F60NoSwipeDeleteTest` `F60_R1 …` — after the F60_G1 steps, `rig.restart()` (new VM on the same
    DB) and a new `ChangeBarViewModel`; assert `rig.live().size == 20`, `changeJournalDao().count()` same as before the
    flings, bar state null. XS.

## F62 Undo an older change
(The matrix has "—" for First-time.)
- **U1** [A+D] First time: from the bar he opens „שינויים“, sees Today / Yesterday / More days and the 30-day line,
  finds this morning's breakfast add among five changes and removes it in 2 taps; each row's button says what it does
  („הסר“ / „החזר“), en + he.
  - Proven in parts: `F65HomeBudgetTest.F62_G1 F61_U2 F65_G3 SC-H3 five changes - the 2nd is undone from the bar's Changes in 2 taps, only it`.
  - Write: `ChangesSheetUiTest` `F62_U1 …` (with the J9 setup) — semantics: the day chips, "Changes are kept for 30
    days", each row's button text and a cd naming the change; `iw` twin. Device: a stranger, "undo this morning's
    breakfast" without help in under a minute. S.

## F64 Outside sources are journaled
(The matrix has "—" for First-time.)
- **U1** [A] The first change that came from outside the app (a +250 from a notification) reads in „שינויים“ with where
  it came from („מהתראה“ / "From a notification"), so he knows he did it from the lock screen.
  - Write: `ChangesSheetUiTest` `F64_U1 …` — `withContext(ChangeSource(Source.NOTIFICATION)) { water.add(250) }` (or the
    real receiver in `F06RemindersFlowTest`), render `ChangesContent`; assert "From a notification" next to the row;
    `iw` twin „מהתראה“ (check `values-iw` `change_source_notification`). XS. Today no test renders any
    `change_source_*` string.
