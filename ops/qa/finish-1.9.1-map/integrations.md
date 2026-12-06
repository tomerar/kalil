# Integrations I01–I10 — coverage map (v1.9.1 finish)

Rigs: see `journeys.md` header. Extra fakes: `FakeGitHub` (`sync/FakeGitHub.kt`, MockWebServer, Git Data API subset),
`FakeHealthConnect` + `FakeAlarms` (`qa/QaKit.kt`), `BackupSeed.seed(db)`, `FlowTest` base (QaKit).

Key finding across I05/I06/I08: every journal-source assertion today (`F64OutsideSourcesTest`,
`T603ChangeWriterTest.F64_G1/F64_G2`) sets `withContext(ChangeSource(Source.X))` **in the test**. No test drives the
real entry point (`ReminderActionReceiver`, `MedActionReceiver`, `ClaudeActionReceiver`, `MovementAlarms`,
`FastingAlarms`, `Widgets.kt:95`, `WaterTileService`, `HealthConnectWeights.kt:77`) and then reads the journal source.
`JournalArchitectureTest.A-4 …` only proves writes go through the change-writing repositories, not which source.

## I01 — Backup and restore (format 4): auto backup, „גבה עכשיו“, restore Replace, the module Replace rule, the backup banner at the top of home — **covered** (banner position → D15)
- `F03BackupFlowTest.F03_G1 a change is backed up within the debounce - latest and daily copy written, 14 dailies kept` — auto backup.
- `F03BackupCardTest.F03_U1 protected - one line says so, two visible actions, the rest under More options` — Back up now on screen.
- `BackupServiceTest.writes a restorable backup and records success`.
- `F02RestoreFlowTest.F02_M1 replace over local data - safety copy saved first, backup restored, safety copy listed`; `F02_I1 restore killed midway - transaction rolled back, database unchanged, retry works`.
- `F46BackupFormat4Test.F46_R1 Replace and Merge round trips of a v4 backup keep every row, and a v4 export is byte-stable`; `F46_B3 A-1 a Replace from a REPO snapshot or a FULL file without medSettings keeps every module row`; `F46_E1 A-1 d a Replace with a FULL v4 file carrying the module makes the module tables equal the file`; `F46ModuleStateTest.F46_R4 reinstall plus a folder restore (Replace) brings the module back on with its data`.
- `F03BackupFlowTest.F03_B1 folder permission revoked - Today banner, app keeps working, re-pick clears the banner` (F1-40a repoints it to `TodayUiState.backupBroken`); `T611HomeTest.F65_G4 P6 backup-broken stays an inline banner on home, never in the sheet`.
- `T602JournalSchemaTest.T602 A-23 a restore empties the journal in the same transaction`.
Gap: "at the top of home" is not asserted (see D15). Device: `ops/manual-tests.md` v1.0.0 restore steps; J18 device steps.

## I02 — GitHub data repo sync: private-repo check (K-6), export excludes the journal and medication data — **covered (+ device)**
- `SyncServiceTest.T590 FR-L12 a private repo - the push checks it first and goes on`; `T590 FR-L12 a public repo - nothing is sent, the plain-words error`; `T590 A-18 404 - not found or the token can't see it, 401 - the token, network - retry, never public`.
- `T602JournalSchemaTest.T602 JournalNotExported - the backup file and the repo snapshot carry no journal`.
- `F46PrivacyTest.F46_G2 a database full of module rows - no module key or fixture word in any repo file`; `F46PrivacyTest.F46_G2 logging only a dose makes no new snapshot due`.
- `SyncServiceTest.F12_B1 secrets never appear in any pushed file, the backup snapshot included (R12)`.
Device (owner's real repo):
1. Settings › Claude › connect a repo that is **public** (a throwaway). [„המאגר ציבורי…“ error, nothing pushed — check
   the repo has no new commit]
2. Switch to the real private repo, „עדכן עכשיו“. [a commit appears; `days/` files have no `change_journal`, no
   `med*` keys]

## I03 — Claude meal import: share sheet and clipboard, photo refs, several blocks (last per ref wins), closed day ask — **covered (+ device)**
- `F20FirstRunAppTest.F05_G2 Share to Kalil - review, Confirm saves it once, the same share again says it's already there` — real ACTION_SEND into the Hilt app, DB once.
- `ClaudeClipboardViewModelTest.F05_G4 copied instead of shared - offered once, Import hands it to the review, no auto-save`; `ClaudeClipboardTest.F05_U1 Hebrew - the banner and its two buttons`.
- `F42ClaudeRoundTest.F42_G4 three photos - refs, then one review per photo, each Confirm completes its entry, no new meals`; `F42ClaudeRoundTest.F42_M1 a correction in the same share - the last block for that ref is the one reviewed`.
- `T612aOutsideFoodTest.F-D94 a Claude answer for a closed day - the review stays with its meal, Reopen and add saves it once`; `T612aOutsideFoodTest.F-D94 a Claude answer - Cancel keeps the review and writes nothing`.
Device: `ops/manual-tests.md` M-ROUND (several photos) and v1.3.0 (a real share from the Claude app).

## I04 — Claude companion: outbox messages arrive and show only in Kalil; More › Claude dot — **covered (+ device)**
- `F07ClaudeFlowTest.F07_G2 outbox message - imported on pull, notified at deliverAt, then shown as a card in the feed` (FakeGitHub → DB → notification → feed).
- `OutboxImporterTest.imports every valid fixture once, skips invalid, cleans old folders`.
- `ClaudeNotifierTest.SM-T-17 Claude - NOTIFIED is saved with the post, and posted once`; `ClaudeNotifierTest.010 FR-L52 the notification's tap carries the install token, so its opened write is trusted`.
- `T612MoreTest.the unread mark follows Claude's messages, the module follows its switch`; `T612MoreTest.every row is one 48 dp tap that opens its place, and Claude says it has news`; `T612NavigationTest.F65_B1 ux 10 OPEN_FEED opens More, then Claude - Back returns to More`.
"Only in Kalil" = messages are delivered by Kalil's own notification/feed; nothing in Kalil forwards them elsewhere —
no extra test needed. Device: v0.2.0 steps (a message written by the scheduled Claude review arrives once, tap opens
More › Claude, the dot clears).

## I05 — Health Connect: weight and steps in, journaled with source HEALTH_CONNECT, permission denied path — **partial + device-only**
Covered: `T603ChangeWriterTest.F64_G2 A-20 a Health Connect sync run is one group with its source` (source set by the test); `MovementRepositoryTest.F10_B1 Health Connect off or unavailable - no steps, nothing cached`; `F08WeighInAnswerTest.F12_U2 Health Connect declined - explained, with the permissions screen one tap away`; `F08WeighInAnswerTest.F12_U3 Health Connect needs an update - the update button, not a dead switch`; `ProgressViewModelTest` (an HC weigh-in in the trend).
Missing (automatable): `HealthConnectWeights` itself journaling with `Source.HEALTH_CONNECT` (`health/HealthConnectWeights.kt:77`) — fix plan F1-29 (an undone HC update re-imported) also needs this.
Test to write — `data/journal/F64OutsideSourcesTest` `I05 F64_G2 HealthConnectWeights writes one HEALTH_CONNECT group, and its Undo is not re-imported`: `HealthConnectWeights` calls `HealthConnectClient.getOrCreate(context)` directly (`health/HealthConnectWeights.kt:47`), so it cannot be faked today: add a one-line seam (a constructor `reader: suspend (Instant, Instant) -> List<WeightRecord>` defaulting to the client) — a test-only refactor the fix agent must approve — or keep the class device-only and test the extracted `import(records)` part. Assert journal group source HEALTH_CONNECT, area WEIGHT, one group per run; revert; run again with the same records → no new row (F1-29). Size: S–M.
Steps are not journaled by design (fix plan "Not bugs": steps not journaled, data-model).
Device-only (real Health Connect app):
1. Install Health Connect; in Kalil Settings › אימונים turn on steps and weight; grant both.
2. Add a weight of 84.0 in Health Connect (or the scale app); open Kalil. [Weight card shows 84.0; „שינויים“ lists
   „משקל: 84.0“ with „מ-Health Connect“]
3. In Health Connect revoke Kalil's weight permission; open Kalil › Settings. [plain explanation with „פתח הרשאות“,
   the switch does not silently stay on; no crash]
4. Walk 200 steps, wait for the sync. [the Movement area shows steps; nothing in „שינויים“ for steps]

## I06 — Notifications and their actions: water, meals, close-day 21:00, weigh-in, dose; allowed and denied; quiet hours — **partial**
Covered (DB / posting, real receivers in the Hilt notification rig or Robolectric shadows):
- Water: `F06RemindersFlowTest.F06_G1 …`, `F28_I6 (B7) the notification Undo reverses exactly that water entry, even twice, with nothing in memory`, `NEW-13 the same +250 tap delivered twice saves 250 ml once - the next reminder's tap saves again`; `T414eDrinkNotificationTest.F27_G1 T414e the water reminder offers his two usual cups - a latte tap saves 250 ml and its calories once`.
- Meals: `T418MealReminderActionsTest.F27_G3 T418 B7 double tap on Same as yesterday copies yesterday's lunch once - tap budget 1`, `R6 the Saved Undo reverts the change it made - his later move stays, the meal is never deleted`; `F39NotificationUsualTest.F39_M2 his usual lunch food is the one-tap log, not his starred favorite`; `F06RemindersFlowTest.F06_M2 meal logged on time - no reminder, unlogged - one reminder at window end + 45 min`.
- Close day: `F41CloseDayNotificationTest.F41_G1 21-00 lunch and dinner open - the question, its three actions, the sheet's close takes it away`, `F41_G2 B7 known meal and About regular - once per firing, Undo by ids`, `F41_B2 the day was closed at 20-40 - nothing at 21-00`, `F41_E1 close-day at 23-00 with quiet hours from 22-30 rings at 22-00`.
- Weigh-in: `F08WeighInAnswerTest.F08_G2 typed 92,4 kg in the notification - saved, and it says so`; `T496WeighInWakeAppTest`.
- Dose: `F47DoseReminderTest.F47_G1 F47_R1 a weekly dose - armed, posts private with Taken and Later, the site, Undo`, `A-4 a 23_00 dose rings inside quiet hours, the 01_00 follow-up does not, never a third`.
- Denied: `F56NotificationsDeniedTest.F56_G1 …` (both API checks), `F56_B1 A-5 only the water channel turned off - water is not armed, meals still are`, `F56_M1 A-6 denied - no water alarm, granted and back in the app - water is armed again`; `F06RemindersFlowTest.F06_B2 notifications off - the reminder is skipped without a crash, not re-armed until they are back`.
- Quiet hours: `F06RemindersFlowTest.F06_E1 SM-T-03 quiet hours - a reminder at 22 30 is not shown, a snooze at 22 15 lapses with its day`; `F06QuietEdgesTest`.
Missing:
1. Journal `source == NOTIFICATION` from a real action intent (water, meal usual, close-day "About regular", dose Taken). → add one assertion line to `F06_G1`, `T418 … double tap …`, `F41_G2 B7 …`, `F47_G1 …` (XS each).
2. A meal / close-day action on a **closed day** (D23) — none. See `decisions.md` D23.
3. Close-day action uses the firing day, not the tap-time day (fix plan F1-22): `F41CloseDayNotificationTest`
   `I06 F1-22 an About regular tapped after 04-00 writes on the day the question was for`: fire at 21:00, `t.advance` to
   04:10 next day, send the action → DB entry on the earlier day (or nothing + kept ask, per the fix), journal group
   source NOTIFICATION. Size: S.
Device: F56 E3/I1/U1, M-DOSE, v0.3.0 (water from the lock screen).

## I07 — WorkManager: daily checks, journal prune at 30 days, retention, reboot — **covered (+ device for a real reboot)**
- `JournalPruneTest.T607 the daily worker prunes the journal`; `F62_E2 T607 31-day-old groups go, 29-day-old ones stay, and a second run changes nothing`; `F62_E3 T607 the cut-off follows the clock - a day later the 29-day group is 30 days and a bit, and goes`.
- Retention: `BackupServiceTest.R07 old photos leave the phone only after a backup copied them, never the meals`; `BackupServiceTest.F42_E2 retention keep-days 1 keeps a 3-day-old pending photo, and drops it once it is finished`.
- Daily checks: core `DailyChecksTest`; `F06RemindersFlowTest` E2 (self-checks never notify in quiet hours — in catalog F06 E2).
- Reboot: `F06RemindersFlowTest.F06_I1 reboot - every enabled reminder is armed again`; `F41CloseDayNotificationTest.F41_I2 a reboot at 20-50 re-arms 21-00`; `F47DoseReminderTest.F47_I1 a reboot at 17_50 re-arms 18_00, phone off over the dose - one catch-up, never two`; `MovementRepositoryTest.F10_I1 after a reboot every enabled movement alarm is armed again`; `F28TimeRobustnessTest.F28_U1 reboot at the eating window's close with two concurrent syncs - one alarm per kind, no burst`.
- Scheduling: `BackupSchedulerTest.daily backup is scheduled once`, `SyncSchedulerCoveredTest.SM-D-15 …` (F1-14 SyncWorker self-cancel needs its own regression — owned by the fix).
Gap (fix plan F1-38): prune/journal `at` on the wall clock with the clock far ahead — the fix adds its test.
Device-only (real reboot):
1. Set a water reminder in 10 minutes and the close-day question at the next round time; restart the phone; do not open Kalil.
   [both notifications arrive on time]
2. Settings › Developer options (or `adb shell cmd jobscheduler run`) to run Kalil's daily work; open „שינויים“ › „עוד ימים“. [nothing older than 30 days]

## I08 — Widgets and launcher shortcuts (snap later), each write journaled with its source — **partial + device**
Covered: `WidgetDataTest.F19_E2 checklist and text widgets - logged meals, weigh-in and the next action`; `T414eDrinkNotificationTest.T414e a cup from the widget is logged like any drink and its Undo id needs nothing in memory`; `F42SnapNowTest.F42_G2 A-7 the launcher shortcut targets the running package and Today, the meal by the clock`; `T603ChangeWriterTest.F64_G1 A-5 the source comes from the entry point's context` (WIDGET context set by the test).
Missing: a write through `Widgets.kt` (the cup action) and `WaterTileService` that asserts journal `source == WIDGET`.
The launcher shortcut opens Kalil's in-app snap (source APP by design — fix plan "Not bugs": `Source.SHORTCUT` unused,
FR-H47); confirm with the owner that „מקיצור דרך“ is not expected (`ops/questions.md`).
Test to write — `notify/T414eDrinkNotificationTest` (it already logs a widget cup): add `I08 a widget cup is one WIDGET group, undone from the app`: run the same widget action as the existing test; call `AddWaterAction().onAction(ctx, glanceId, parameters)` (`widget/Widgets.kt:89`; needs the Hilt `widgetEntryPoint`, so run it in a `@HiltAndroidTest` like `F06RemindersFlowTest`); assert journal newest group area WATER (and FOOD for a caloric cup in the same group), source WIDGET; `food.revertGroup(id)` → both rows gone. Size: XS. Plus `WaterTileService` onClick under Robolectric (`Robolectric.setupService(WaterTileService::class.java).onClick()`) → source WIDGET. Size: S.
Device:
1. Add the Kalil water widget and the checklist widget to the home screen; tap the widget cup.
   [the widget updates; in Kalil „שינויים“ shows the drink „מהווידג׳ט“; „הסר“ removes it]
2. Long-press the Kalil icon › „צלם לאחר כך“; take a photo. [Kalil opens on the current meal; the photo waits as
   „ממתין לפרטים“; the bar names it]
3. Pull down Quick Settings › the Kalil water tile. [a drink logged; journaled „מהווידג׳ט“]

## I09 — Barcode (ML Kit) with camera denied — **device-only** (automated parts exist)
Kalil declares no CAMERA permission (`HandoffPhotosTest.T471 F30_E7 A-21 the merged manifest has no CAMERA permission - TakePicture would throw`): the live scanner is Google's code scanner (`GmsBarcodeScanning`, its own UI/permission) and the photo fallback is `ActivityResultContracts.TakePicture` (the system camera app). "Camera denied" therefore happens in Play services' scanner / the camera app, outside Robolectric.
Automated parts: `F04LoggingFlowTest.F04_G5 live scanner - a known code goes straight to the product, an empty read says so`; `F40BarcodeTest.F40_B1 not found - three ways - manual entry carries the barcode, saved with 30 g, a rescan finds it`; `F40BarcodeTest.F40_B2 A-3 offline - message, Retry, three ways and the 1_5_0 form, which saves with the barcode`; `F42SnapNowTest.F42_B1 a cancelled camera writes nothing, an unreadable file writes nothing and says so kindly` (cancel path of TakePicture).
Device steps:
1. Settings › Apps › Google Play services › Permissions › Camera → Don't allow (and for the camera app the same).
2. Kalil › Food › „+ הוסף“ › „סרוק ברקוד“. [no crash; „המצלמה לא נפתחה, או שלא צולמה תמונה. אפשר לסרוק שוב, או
   לחזור ולהוסיף את האוכל בדרך אחרת.“ with „סרוק שוב“; Back returns to Add food and its other ways; nothing written]
3. „סרוק שוב“ — the photo way starts by itself when Google's scanner fails, and the camera app refuses. [back in Kalil
   with the same message; the tray unchanged] (F1-64)
4. Allow the camera again, scan a known product. [the product opens, Log adds it to the tray]

## I10 — In-app update link opens the right APK; crash report share (D-93); app.kalil vs app.kalil.beta data move by backup — **covered (+ device)**
- `T581UpdateLinkTest.F57_G2 T581 the update link is the Latest release page of the public repo`; `T581 the Claude screen and the backup and restore screens use the same constant`.
- `T593PrivateStorageTest.FR-L51 A-24 a crash report is kept privately, copied to the backup folder, and shared by content URI`; `A-24 without a backup folder the report is still kept, newest first, at most five`; `FR-L52 A-21 only Kalil's own intents carry the install's token`; `CrashLogTest.SM-D-18 a report cut off while writing is never shared as a complete one`.
- `T580MoveToPublicAppTest.F57_R1 T580 A-17 a folder holding only the beta's latest file is found and restored by the public app`; `BackupServiceTest.F28_B2 SM-D-02 alpha and beta share one folder - each writes its own files, restore lists both`.
Device:
1. In app.kalil.beta tap Settings › אודות › „עדכון“. [the browser opens the public repo's Latest release, `kalil.apk`
   with its SHA-256]
2. Install `kalil.apk` (app.kalil) next to the beta; Welcome › restore › the same folder. [it finds the beta's backup,
   says which Kalil wrote it, restores; both apps then keep separate files]
3. Force a crash report (Settings › Advanced › diagnostics, or the debug crash) › share. [a share sheet with one
   file from Kalil's private storage; the text has no medication names]
