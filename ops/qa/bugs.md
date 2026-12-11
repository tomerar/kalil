# Bugs

Template: docs/qa-strategy.md §5. Newest first.

### BUG-212 An extra dose could be logged in a week whose dose was already recorded, with nothing said — S2 — status: verified (1.9.8)
Flow: F91 (the area's „רשום מנה נוספת“)  ·  Build: 1.9.6/1.9.7 (owner's History, 2026-12-11: two Thursday 10.12 entries)
Steps: mark this week's weekly dose, then open „רשום מנה נוספת“ and press „סיום“.
Expected: the sheet says this week's dose is already recorded.        Actual: a second TAKEN entry with no word.
Fix: the extra sheet of a weekly medication with a TAKEN mark in the last six days says „המנה של השבוע כבר נרשמה: <day>
<time>“ — the fact only (D-80), the log is still his. Evidence: T738ExtraEntryTest › BUG-212 (red first).

### BUG-211 An extra („נוספת“) dose entry could not be deleted from History — S2 — status: verified (1.9.8)
Flow: F93 (History)  ·  Build: 1.9.7-beta.121 / 1.9.8-beta.122 (owner: "יש מלא באגים למה זה פעמים ככה")
Steps: log an extra dose by mistake, open Tools › History, tap the „נוספת“ line.
Expected: a way to delete that entry.        Actual: only „שנה שעה“ — the duplicate stays in History, the level and the
supply count. Also: a deleted or restored dose would have said „הוסר:“ / „הוחזר:“ with an empty name.
Fix: „מחק את הרישום“ for an extra entry only (tombstone, journaled); the bar says „הרישום נמחק“, Undo „הרישום הוחזר“;
`removeExtraDose` refuses a scheduled dose. Evidence: T738ExtraEntryTest › BUG-211 ×2 (red first).

### BUG-210 Undoing a mark said „הוסר שוב:“ with nothing after it — S3 — status: verified (1.9.8)
Flow: F91 / F60 (the change bar)  ·  Build: 1.9.7-beta.121 (owner's screenshot, 2026-12-11)
Steps: mark this week's dose in the area, then „בטל“ in the change bar.
Expected: a whole sentence.        Actual: „הוסר שוב:“ and an empty name (a dose has no name in the bar, D-80).
Fix: an undone dose says „הסימון בוטל“ / "Mark removed"; any undo with an empty subject says „בוצע שינוי“.
Evidence: T737SiteFixesTest › BUG-210 (red first).

### BUG-209 No visible way to fix a dose's site or see the doses over time from the area — S2 — status: verified (1.9.8)
Flow: F93, F96  ·  Build: 1.9.7-beta.121 (owner, 2026-12-11: "אין אפשרות לערוך ולראות את התרופות לאורך זמן")
Steps: in the area, look for the doses of past weeks and a way to correct a site.
Expected: one obvious way.        Actual: History lives in ⋮ › כלים; the header's clock is „שינויים“; a taken dose's
History button said „נלקח“, which did not read as "change".
Fix: the hero's site chip („האחרונה: …“ / „מקום מוצע: …“) opens Tools › History; a taken dose's button says „שנה שעה
או מקום“ („שנה שעה“ for a pill). Evidence: T737SiteFixesTest › BUG-209, BUG-207 BUG-209.

### BUG-208 One tap saved the suggested injection site without showing it — S1 (medication) — status: verified (1.9.8)
Flow: F91, F92  ·  Build: 1.9.7-beta.121 (owner, 2026-12-11: "סימנתי בטן ימין והוא רושם שמאל")
Steps: DUE → „סימנתי שלקחתי“ (or the notification's „נלקח“) after injecting a site other than the suggested one.
Expected: the site he used.        Actual: the rotation's suggested site (FR-MA43 as specced), never shown at the tap.
Fix (A-38): an injection's pill and row circle open the mark sheet with the suggested site selected (Done = 2nd tap);
the notification's button names the site („נלקח · בטן ימין“). Pills keep one tap.
Evidence: T737SiteFixesTest › BUG-208 ×2 (red first); F47/F92 action labels (changed on purpose).

### BUG-207 A History correction rewrote a dose's site and time — S1 (data) — status: verified (1.9.8)
Flow: F96 (History)  ·  Build: 1.9.7-beta.121 (found while tracing the owner's report)
Steps: Tools › History › a taken dose (belly right, 18:40) › „נלקח“ › „סיום“ without touching anything.
Expected: nothing changes.        Actual: the site became the rotation's next suggestion and the time the due time.
Cause: `sheetFor` built the sheet like a new mark (preselected DUE_DAY + the suggested site).
Fix: `MarkSheetUi.keepAt` / `keepSite`: a correction opens on its own time („יום ושעה אחרים“ filled) and site; no
„מוצע“ tag. Evidence: T737SiteFixesTest › BUG-207 ×2 (red first).

### BUG-206 A weigh-in dot at the bottom left of the weight YEAR chart — S3 — status: verified (1.9.6)
Flow: F81 (weight chart, YEAR)  ·  Build: 1.9.4–1.9.5 (seen 2026-12-09 on the T714 pair goldens)
Steps: Progress › Weight › Year (or any weight plot whose range has no weigh-in, or a pair QUARTER / YEAR).
Expected: dots only where he weighed in.        Actual: one weigh-in dot on the first day, at the axis minimum.
Cause: a Vico line series needs at least one entry, so `buildModel` put an empty series at the axis minimum as
"invisible" — but `PointProvider.single` drew its point (weigh-ins are left out on YEAR, so YEAR always showed it; the
today ring the same when today has no trend).
Fix: `EmptyHides` draws no point while its series is empty; `hasWeighInDots` / `hasTodayRing` decide both the model and
the flag. Evidence: T714PairTest › BUG-206 (the rules); goldens chart_weight_year_* (the dot gone, changed on purpose)
and chart_pair_quarter_*.

### BUG-205 Full :app runs on this Windows PC fail one DataStore write now and then (host) — S4 — status: verified (1.9.6)
Flow: — (test host)  ·  Build: 1.9.5 gate runs 2, 5 (2026-12-08)
Steps: the full `:app:testDebugUnitTest` (2974 tests) on the owner's Windows PC.
Expected: 0 failed.        Actual: 1–2 failed per run, a different test each time (F01_B1, F171 RX1, F1-19), all
`IOException: Unable to rename …settings.preferences_pb.tmp` inside DataStore's own write.
Cause: Windows cannot replace a file another process holds open; something on the host (AVG real-time scan or the
indexer) briefly opens the fresh file in the Robolectric temp folder. Each test has one Hilt `SettingsStore` (one
DataStore instance, `SettingsModule` @Singleton), so this is not the "multiple instances" case; Linux and the phone
replace an open file without error. The failing tests pass when re-run (4/4).
Not fixed here: the rename is inside androidx.datastore (no Robolectric shadow), and the owner's rule is to leave AVG as
it is. To confirm with the owner: exclude the Robolectric temp folder from AVG, or keep re-running the failed test.
Fix (1.9.6, 01cd5059 + 731d0667): the test setup only — `TestSettingsModule` (`@TestInstallIn` replacing
`SettingsModule`) gives every Hilt test an in-memory settings DataStore, so no Hilt test renames a file; tests of
persistence, encryption and migration keep their own file DataStore. T692 and T473 F33_E4 read the stored keys from
the injected store (changed on purpose). The app is unchanged. Verified: three full `:app` runs at 731d0667, each
2977/2977 green (11.1, 10.6, 10.8 min; runs 2–3 with `--rerun`, the cache bypassed). Gate run 1 at 01cd5059 found
the T473 file assertion (2975/2976), fixed in 731d0667.
Seen once more (2026-12-08, the T712 full run): F01_I1. The F01 flow tests run on the real `KalilApplication`
(`@Config(application = …)`), not the Hilt test module, so they keep the file DataStore; the re-run was green. To
watch at the T716 gate; if it repeats, F01 moves to the test module too.

### BUG-204 T462 R3-06 failed once on the full Windows run (test harness) — S4 — status: verified
Flow: F28 (shape: interruption)  ·  Build: 1.9.5 gate run 3 (2026-12-08)
Steps: the full :app run; R3-06 holds the first safety-copy list, a delete starts a second one.
Expected: the older refresh is cancelled.        Actual: `expected to be true` at the cancelled check, 1 of 2974.
Cause: the cancel reaches the held list on Dispatchers.IO (`safetyCopies` runs `withContext(IO)`); `waitForIdle` waits
for Main only, so the flag could still be unset. The app code is right (the job is cancelled before the newer launch).
Fix: the test waits for the flag (`eventually`, 10 s, then fails) while the newer list is still held, so it still proves
the older refresh cannot land after the newer one. Evidence: T462RestoreListTest › R3-06 green in the gate runs after it.

### BUG-203 At 200 % in Hebrew the weight readout split a number from its unit — S4 — status: verified
Flow: F81 (shape: edge — 200 %)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Weight area at 200 %, he.
Expected: Number and unit on one line.        Actual: „… • −1.6“ / „ק״ג ב-30 יום“ (questions #66).
Fix: the weight readout keeps each part whole — a no-break space (U+00A0) between the last weigh-in and its unit and inside the change („−1.6 ק״ג ב-30 יום“); at large text (≥ `STACK_FONT_SCALE`) one part per line, else the „·“ goes with the part after it („·“ + a no-break space), so it never dangles at a line end. Evidence: ChartReadoutFixesTest › BUG-203 he 200 percent - number and unit on one line, no line ends with the separator red → green; goldens area_weight_*_200pct, chart_full_weight_*_200pct, chart_weight_month_large_light_*_200pct.
### BUG-202 Rewritten tests without an „on purpose“ line in the commit body — S4 (process) — status: verified
Flow: — (process)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: T668/T675 rewrote ChartRangeTest and ProgressTabsTest.
Expected: Every rewritten test says why in its commit.        Actual: No line (acceptance #28).
Fix: history stays; the reasons are recorded here. `ChartRangeTest` (2e110d96, T668): the 1.9.3 `ChartRange` (2W/1M/3M/All) and `windowed` were replaced by `:core` `ChartSeries` (FR-G04, plan §3.1) — the range cases became week / month / quarter on `weightPoints`, and „a range longer than the data is unchanged“ became „the days before the data are empty, the data keeps its days“ (FR-G04: a missing day is a gap, never shifted); the chips' label moved from „2W“ to „3 months“. `ProgressTabsTest` (194eff6a, T675): the tabs Weight · Target · Workouts · Insights became the topics Calories · Weight · Steps · Protein (D-107); the Target and Workouts taps left this test because D-110 moved them (the Calories full view, „עוד“ › „אימונים“), asserted in T675ProgressTest (P10–P12). The rule „every rewritten test or changed assertion carries `on purpose: <reason>` in its commit body“ is now in `.claude/skills/kalil-checkpoint/SKILL.md` (5e) and `kalil-task/SKILL.md` (step 7). Evidence: the two commits read (`git show 2e110d96 194eff6a`); process only, no test.
### BUG-201 50 :app tests failed on Windows (test harness) — S4 (test harness) — status: verified
Flow: — (process: the local gate)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: `:app:testDebugUnitTest` on the Windows PC.
Expected: Green as on Linux.        Actual: Path separators, the FileProvider root, file locks, MigrationTest's DB name, bash, the host zone (acceptance #27).
Fix: test harness only, no app code and no assertion loosened. (1) Source-scan rules compared `relativeTo(root).path` (`\` on Windows) → `invariantSeparatorsPath` (10 tests, incl. T647's `/ui/safety/` filter, NoCaloriesOverTest, T662). (2) FileProvider: the cause is not an 8.3 temp path (a probe printed Robolectric's cacheDir already canonical, `C:\Users\tomer\AppData\Local\Temp\robolectric-…\cache`) but androidx `FileProvider$SimplePathStrategy.belongsToRoot`, which tests `rootPath + '/'` (bytecode: `bipush 47`) against a canonical `\` path, so no file ever matches a root on Windows. A project-wide Robolectric shadow (`WindowsFileProviderPaths`, `robolectric.properties` `shadows=`) calls the library unchanged where the separator is `/` and, on Windows, runs the same algorithm on `/` paths against the roots the library parsed from `file_paths.xml` (unchanged). (3) File locks: Robolectric NATIVE graphics' `BitmapFactory.decodeFile` keeps the file open on Windows (probe: decodeFile → `delete()` false; `decodeStream(FileInputStream)` → true); `WindowsNativeBitmapFactory` (on HandoffPhotosTest and F42SnapNowTest) decodes through a closed stream on Windows only. The app closes its streams; F42ClaudeRound, F119, F70Recovery were FileProvider failures (2). (4) MigrationTest: Room's `SupportSQLiteDriver.open` compares names after the last `/`; the helper now gets the DB's absolute path as its name (same file; Room still opens `migration-test.db`). (5) F130: `python3` is the Windows Store stub (exit 9009; the script is Python, not bash) → the first working of `python3` / `python` / `py -3`, `Assume` only if none. (6) ShellScreenshotTest: the default zone is UTC (the goldens' 07:20 = 1_762_500_000_000 in UTC), restored after. (7) T593: the install token is cached per JVM while its file is per test's data dir → `forgetForTest()` in `@Before` (class-order dependent). Evidence: full `:app:testDebugUnitTest` on Windows 2973 run, 0 failed, 1 skipped (BackupFixtureTest, as on Linux) — was 2960 run, 51 failed; `verifyRoborazziDebug --tests *ShellScreenshotTest` green; goldens none.
### BUG-200 „היום“ touched „117“ in the O-2 golden — S4 — status: verified
Flow: F81 (shape: edge)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Golden `chart_weight_o2_*`.
Expected: A gap between the x label and the axis labels.        Actual: They touch (acceptance #26).
Fix: `KalilChart`'s value-axis labels get a 4 dp start margin (`VALUE_LABEL_GAP`), so the x label at today („היום“ / "Today") keeps a visible gap from the lowest value label (was 2.3 dp); the chart is LTR in both languages (R-02), checked in en and he. Evidence: ChartReadoutFixesTest › BUG-200 he / en - a gap between today's x label and the lowest value label red (7 / 10 px) → green; goldens chart_*, area_weight_*, area_movement_*, progress_* (80 PNGs, the plot 4 dp narrower).
### BUG-199 The hero card's 244 dp minimum left empty space — S4 — status: deferred (owner)
Flow: F77 (shape: good)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Today with two meals.
Expected: The hero fits its content.        Actual: Empty space under the content (acceptance #25).
Fix: not changed — needs the owner (questions 1.9.5 #7). Measured at 100 % (NATIVE text, 411 dp, the min height set to 0): the Water card's top is at 644 dp with the rings hero, 730 dp with the fasting split hero, 590 dp with the calm hero. The 244 dp minimum is the fasting hero's own height; it is what keeps the cards under the hero in place when the hero switches between rings and a fast (002 US-D3 #2, `F15BentoTodayTest › F15_G2`, starting from no fasting at all), so any smaller minimum moves the cards by up to 86 dp and fails F15_G2. Evidence: the measurement above; goldens none.
### BUG-198 The Today header used three rows — S4 — status: verified
Flow: F77 / ux (shape: good)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Today, 100 % font.
Expected: Two rows as in the mockup.        Actual: The gear alone on a third row (acceptance #24).
Fix: Today's ‹ date › 📅 ⚙ row moved from `ScreenHeader`'s `subtitle` (beside the bubble, too narrow) to its full-width `below` slot, so at 100 % the header is two rows: bubble · greeting · ⋮, then ‹ date › 📅 ⚙ (the date keeps the subtitle's 13 sp, `SUBTITLE_SP` now internal). Same controls, same one tap each, 48 dp touch targets; at ≥ 150 % the FlowRow still wraps. Evidence: BUG198TodayHeaderTest › BUG-198 en / he 100 percent - the gear sits on the date row red (gear 144 px lower) → green, › BUG-198 200 percent - every header control stays 48 dp green; goldens home_*, today_* 100 % variants (90 PNGs).
### BUG-197 Two first-run cards stacked after a restore — S4 — status: verified
Flow: F01 / F78 (shape: first-time)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Restore a backup → Today.
Expected: One first-run card at a time.        Actual: Two stacked (acceptance #23).
Fix: a finished restore starts the first-Today tips (`RestoreViewModel` → `setCoachMark(0)`) and, for data from before 1.9, „מה זז“; Today now shows one: „מה זז“ waits while the tips run (`coachMark != null`), and the safety card waits for both (it already waited for „מה זז“) — the order of the list (tips first; questions 1.9.5 #5). Evidence: BUG197OneFirstRunCardTest › BUG-197 after a restore the first-Today tip shows alone, then What moved red → green; goldens none.
### BUG-196 The change bar's label became „בוצע שינוי“ after a configuration change — S4 — status: verified
Flow: F64 (shape: interruption — dark mode / font change)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: A change → switch dark mode.
Expected: The same specific label.        Actual: The generic „בוצע שינוי“ (acceptance #22).
Fix: the real cause is the change, not the recreation: „צלם לאחר כך“ journals a meal entry with no items (`FoodRepository.snap`), so its summary has no names and no kcal, and `ChangeSentence` fell back to the generic „בוצע שינוי“ for it — on the first draw too; the acceptance saw it after a dark-mode switch because the snap-later photo was the last change. `ChangeSentence` now names a FOOD add / delete / move / undo with no names and no kcal „תמונה“ / "photo" (`change_photo`, en + iw; an entry-only edit keeps the general sentence). Evidence: ChangeSentenceTest › BUG-196 en / he - a snap-later photo reads as a photo, its undo too (the summary built by `SummaryOf.rows` from the snap's one food_entry row) red („A change was made“ / „בוצע שינוי“) → green („Added: photo“, „Removed again: photo“ / „נוסף: תמונה“, „הוסר שוב: תמונה“); BUG196BarAfterRecreateTest stays as the recreation guard; goldens none.
### BUG-195 The change bar said „1500 מ״ל“ while the pill said „+1,500“ — S4 — status: verified
Flow: F82 (shape: good)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Water pill „+1,500“.
Expected: The same grouped number.        Actual: „1500 מ״ל“ (acceptance #21).
Fix: `ChangeSentence.amount` writes a drink's ml with the locale's integer grouping (ICU `NumberFormat.getIntegerInstance`, as `formatNumber` on the pill), still bidi-isolated; the bar and „שינויים“ share it. Evidence: ChangeSentenceTest › BUG-195 en / he - a water amount is grouped as on the pill red → green; goldens none.
### BUG-194 T666 called assertNoSpatialFrames with an empty action — S4 — status: verified
Flow: SC-V3 (process)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: T666's test.
Expected: The assert runs over a real interaction.        Actual: It proves nothing (acceptance #20).
Fix: T666's reduce-motion test now changes the day's value (a log: 820 → 450 left) inside `assertNoSpatialFrames`, then logs again and reads the ring frame by frame: every frame shows the old value or the new one, never one in between, and the last is the new one (fill and count). Evidence: T666RingClusterTest › F84_G1 SC-V3 reduce motion - the ring and its number snap, nothing spatial moves — red with the reduce-motion snap broken for a change (`RingCluster`: `if (still && !seen)`, temporary) („fill 0.773“ between 0.769 and 0.872) → green with the guard back; goldens none.
### BUG-193 SC-V8 tap counts asserted on some screen-map rows only — S4 — status: verified
Flow: SC-V8 (process)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: `screen-map.md` rows.
Expected: Every row's tap count asserted.        Actual: Some rows only (acceptance #19).
Fix: `ScreenMapLedgerTest` parses `screen-map.md` §3 (111 rows) and names, for every row, the test that reaches its 1.9.4 place at its tap count and asserts the outcome; it fails when a row has no test or a named test is renamed or gone. No row is device-only. The rows no test tapped get `BUG193ScreenMapTapsTest`: T6/T11 life mode (chip 1, ⋮ › „מצב חיים“ 2), T31 „Back to today“, T32 the spotlight's three actions, P8 „Switch to maintenance“, P15 the week's summary under Calories, M1–M12 every More tile and row, W9 the Water header's ‹ ›. Evidence: ScreenMapLedgerTest red on a wrong test name (T26) → green; BUG193ScreenMapTapsTest ×6 green (behaviour already right); goldens none.
### BUG-192 A Health Connect weigh-in got the device's current zone, not its own — S4 — status: verified
Flow: F08 / F66 (shape: edge — travel)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: A scale weigh-in recorded at +03:00, read at +02:00 near the day start.
Expected: The day of the record's own zone.        Actual: The day of the current zone (acceptance #18, F4).
Fix: `HealthConnectWeights.dayOf` files a weigh-in on the logical day of its own `WeightRecord.zoneOffset` (the profile's day start), else the device's zone as before. `FastWeek` left as is: a fast stores no offset (`FastLogEntity`), so there is no record zone to use without a schema change. The stored row's offset still comes from the import time (`WeightRepository.logDays`; the day is what matters). Evidence: BUG192WeighInZoneTest › BUG-192 a weigh-in at 03-30 in its own zone belongs to the day before, whatever the device zone red → green.
### BUG-191 Rotating the phone ended the walk — S4 — status: verified
Flow: F78 (shape: interruption)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: „הראה לי“ → rotate.
Expected: The walk continues.        Actual: The walk ends silently (acceptance #17, H-6).
Fix: the frame's walk is `rememberSaveable` with `WalkState.Saver` (the step only, still memory/saved-state, nothing written); a walk started from „מה זז“ is remembered by Today in a saveable flag, so its end marks the card done after a rotation too (was the unsaved `onEnd` callback). Evidence: BUG191WalkRotationTest › BUG-191 the walk stays on step 2 after a rotation (StateRestorationTester), BUG191WalkRotationAppTest › BUG-191 a recreate on step 2 keeps the walk, and its end still marks What moved done red → green; T692WalkTest, T692WalkWritesNothingAppTest, T613WhatMovedTest green unchanged; goldens none.
### BUG-190 A Water full-view row pushed another Water screen — S4 — status: verified
Flow: F82 (shape: mixed)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Water › ⤢ › a row → Back.
Expected: Back returns to the full view.        Actual: Another Water screen on the stack (acceptance #16, H-5).
Fix: a Water full-view row pops back to the Water area under it (`openWaterFromFull`: `popBackStack<WaterDest>(inclusive = false)`, else navigate as before), the `editInFood` pattern; the row's day is already the shown day (BUG-169). Evidence: BUG190WaterFullRowTest › BUG-190 a Water full-view row returns to the one Water area red (3 Water screens) → green; goldens none.
### BUG-189 A bucket's „N מתוך M“ counted today in M but never in N — S4 — status: verified
Flow: F81 (shape: edge)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: The current week's bucket.
Expected: M and N count the same days.        Actual: M includes today, N leaves it out (acceptance #15, H-2).
Fix: `ChartSeries.bucketed` counts M (`totalDays`) over the bucket's days before today, as N (`loggedDays`) does (today is never counted). Evidence: ChartSeriesTest › BUG-189 a bucket's M counts the days N can - today is in neither red → green; goldens none.
Review fix R2 (2026-12-08): a bucket with no counted day yet (YEAR on the 1st of a month) read „0 מתוך 0“ — `readoutText` now reads `readout_today_partial` when `totalDays == 0`. Evidence: ChartReadoutFixesTest › BUG-189 a bucket with no counted day yet reads Today so far, never 0 of 0.
### BUG-188 „1 ימים“ in a bucket readout — S4 — status: verified
Flow: F81 (shape: edge)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: A bucket with one logged day.
Expected: „יום אחד“ / "1 day".        Actual: „1 ימים“ — `readout_bucket` is not a plurals resource (acceptance #14, R5-2).
Fix: `readout_bucket` is a `<plurals>` resource on M in en (one/other) and he (one „יום אחד“, two „יומיים“, other „%2$d ימים“); `KalilChart.readoutText` reads it with `pluralStringResource`. Evidence: ChartReadoutFixesTest › BUG-188 en - a bucket of one day says 1 day, not 1 days, and › BUG-188 he - יום אחד, יומיים and N ימים - never 1 ימים red → green; goldens none.
### BUG-187 SC-V6 had no test that each area shows its name; SC-V4 had no numbers — S3 — status: verified
Flow: SC-V4, SC-V6 (process)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: The SC map in `ops/qa/report-1.9.4.md`.
Expected: Each SC asserted, or a device item with numbers.        Actual: SC-V6 untested, SC-V4 unmeasured (acceptance #13).
Fix: SC-V6 — `BUG187AreaNamesTest`: every area screen's heading (Food, Water, Weight, Movement, Fasting, My medication) and every home tile's sentence (Water, Weight, Movement, Fasting) name the area, in en and he. SC-V4 can't be measured without a device: `ops/manual-tests.md` › Performance 1.9.4 now has a table of the numbers to record (frame P50/P90/P99, janky and frozen frames for Today and Food, startup, Today render, log → UI, APK size) and the SC map in `ops/qa/report-1.9.4.md` says it is still to measure. Evidence: BUG187AreaNamesTest ×4 green (behaviour already right); goldens none.
### BUG-186 „ימים עם רישום“: newest on the left in Hebrew, pre-history zeros, labels broken at 200 % — S3 — status: verified
Flow: F81 / R-02 (shape: edge — RTL, 200 %)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Progress › „ימים עם רישום“, he, 200 %.
Expected: Today on the right (as the chart above), only weeks since the first log, each label on one line.        Actual: Newest-left, 0 bars before the first log, „25/1 / 0“ (acceptance #12).
Fix: (a) `ConsistencyBars` lays its row out LTR (R-02, as the chart above): this week on the right in he and en; (b) `:core` `Consistency.bars` leaves out weeks that end before the first data day (G8-20: profile creation or first log; questions 1.9.5 #4); (c) each date and paused label is one line (`maxLines = 1`, no soft wrap), and above 115 % font every other date is shown, counted back from this week, spreading over its neighbour. Evidence: ConsistencyTest › BUG-186 the bars start at the week of the first data day red → green; BUG186ConsistencyBarsTest › BUG-186 he - the newest week is on the right too (R-02), › en / he 200 percent - each label stays on one line red → green; goldens components_consistency_{light,dark}_he_100pct, components_consistency_{light,dark}_{en,he}_200pct.
### BUG-185 The „הראה לי“ walk's first step: card under the status bar, anchor off screen, two cards — S3 — status: verified
Flow: F78 / FR-V51 (shape: first-time)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: What's new › „הראה לי“ on a long Today.
Expected: Step 1 highlights the Food part on screen; one card, below the status bar.        Actual: Nothing highlighted, the card under the status bar, two „1 מתוך 3“ cards (acceptance #11).
Fix: `walkAnchor` brings the step's anchor into view (`BringIntoViewRequester`, `WalkState.anchorOf(step)`) — on a long Today the list scrolls the Food part on screen, so its hole is drawn; the walk card is kept inside `WindowInsets.safeDrawing` (top and bottom) plus the 16 dp gutter; Today's first-Today tips (`CoachMark`, the other „1 מתוך 3“ card) wait while the walk shows. Evidence: BUG185WalkStepOneTest › BUG-185 step 1 brings the whole Food part on screen, above the bottom stack (anchor 0 px → whole), › BUG-185 the walk card stays below the status bar (48 → ≥ 120 px), › BUG-185 one walk card - the first-Today tip waits while the walk shows red → green; T692WalkTest, T692WalkWritesNothingAppTest, T613WhatMovedTest green unchanged; goldens none (home_walk_* verified unchanged).
### BUG-184 Progress' logged-days bars and the Steps area did not move at the day start — S3 — status: verified
Flow: F81 / BUG-167 class (shape: edge — the 04:00 crossing)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Keep Progress / Steps open across the day start.
Expected: Both move to the new day.        Actual: They keep the old day until a DB change (acceptance #10, F3).
Fix: Progress' `consistency` observes `clock.todays()` (was a one-shot `flow { emit(clock.today()) }`) and `MovementViewModel.state` combines `clock.todays()` and takes its today from it (was read only when a table changed), as BUG-167's `state`. Evidence: BUG184DayStartTest › BUG-184 Progress' logged-days bars move to the new week at the day start with no database change, and › BUG-184 the Steps area's today moves at the day start with no database change red → green.
### BUG-183 A meal reminder left in the shade logged into the next day — S3 — status: verified
Flow: F10 (shape: interruption)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Meal reminder on day D, tapped after the 04:00 day start.
Expected: Logs on D, or the reminder is gone.        Actual: Logs on the new day (acceptance #9, F2).
Fix: the meal reminder's „כמו אתמול“ / favorite actions carry the logical day they were posted for (`EXTRA_DAY`); `ReminderActionReceiver` writes nothing for a reminder from another day and takes it away (one posted before 1.9.5 has no day: today, as before). Evidence: T418MealReminderActionsTest › BUG-183 a meal reminder from an earlier day writes nothing when tapped after the day start, and leaves red → green.
### BUG-182 A crafted close-day intent crashed Kalil — S3 — status: verified
Flow: F42 / FR-L52 (shape: bad — a foreign intent)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: `am start … -a app.kalil.CLOSE_DAY --es day x`.
Expected: Ignored or today; no crash.        Actual: DateTimeParseException, FATAL (acceptance #8, F1; confirmed on the emulator).
Fix: the close-day sheet's day is kept only when `CloseDayPlanner.requestedDay` finds Kalil's own token (`InternalIntents`, now stamped on the question's tap, FR-L52/A-21) and a real date (`validDay`); the saved-state restore goes through `validDay` too. A foreign or malformed intent just opens Kalil, no sheet. Evidence: F41CloseDayNotificationTest › F41_B4 BUG-182 FR-L52 a foreign or malformed close-day intent opens no sheet - only Kalil's own day is kept red → green.
### BUG-181 The weight chart was blank with „—“ when the last weigh-in was older than the range — S3 — status: verified
Flow: F81 / FR-G02 (shape: edge)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Last weigh-in 10 days ago → Weight › week.
Expected: The trend that is known (the last one) is shown.        Actual: An empty chart and „—“ (acceptance #7, H-4).
Fix: `:core` `ChartSeries.lastTrend` gives the last trend before the range (day, kg, days ago) when no day of the range has one; `KalilChart` (Progress and the full view, weight only) shows it on open as „מגמה אחרונה 81.0 ק״ג · לפני 10 ימים“ / "Last trend … · 10 days ago" instead of „—“. Nothing is plotted for those days (no invented weigh-ins). Evidence: ChartSeriesTest › BUG-181 the last trend before the range when no day in it has one - never when one does red (unresolved) → green; ChartReadoutFixesTest › BUG-181 en / he green; goldens none.
### BUG-180 Restoring a deleted Claude meal could count it twice — S3 — status: verified
Flow: F37 / R9, A-20 (shape: mixed)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Delete a Claude meal → share the same answer again → Recently deleted › restore.
Expected: One live copy (the clash is caught).        Actual: Two live copies (acceptance #6, W-2).
Fix: Recently deleted checks `FoodRepository.liveTwin` (the row's Claude fingerprint held by another live meal, `liveByFingerprint`, any age like the journal's `liveClash`) before both restore paths; a clash restores nothing and says „כבר הוספת את הארוחה הזו“ (`claude_problem_already`, reused). Evidence: T606RecentlyDeletedRevertTest › BUG-180 a deleted Claude meal whose answer was shared again is not restored as a second live copy red → green.
### BUG-179 The tray's „בטל“ did nothing after a tray edit — S3 — status: verified
Flow: F84 / P9 (shape: mixed)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Add an item → edit it from the tray → „בטל“.
Expected: The item is undone, or a message says why not.        Actual: Nothing happens, no message (acceptance #5, W-1).
Fix: `AddFlow.undoLast` reads the `RevertResult`: when an add's group can't revert (edited since), its entries are deleted instead (`food.softDeleteMany`, a journaled delete, itself revertible from the change bar), inside the same day-lock-aware undo. Evidence: F137DayLockPolishTest › BUG-179 the tray's Undo after a tray edit takes the item away - never a silent no-op red → green.
Review fix R4 (2026-12-08): the delete fallback ran on any non-`Reverted` result, so a journal-missing revert (e.g. after a restore) soft-deleted a restored meal — it now runs only on `RevertResult.Changed`. Evidence: F137DayLockPolishTest › BUG-179 (the `Changed` path) stays green; no dedicated `Missing` test.
### BUG-178 The recovery screen's one-tap restore could pick another app's backup — S3 — status: verified
Flow: F70 (shape: mixed — a shared folder)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: A shared backup folder holds a newer `app.kalil.beta` file → recovery screen.
Expected: This install's own newest file is preselected.        Actual: The other app's newer file (acceptance #4, BH-2).
Fix: `RestoreList.Entry` carries the envelope `appId`/`installId`; `RestoreList.preselect` takes this app's id and installId and picks from this install's files, else this app's, else (none ours) all as before; `CorruptRecovery.latest()` passes them (Settings' list unchanged). Evidence: RestoreListTest › BUG-178 this app's own backup is pre-selected over another app's newer one, others only when none is ours red → green.
Review fix R1 (2026-12-08): a fresh install whose only own file was a safety copy got its near-empty pre-restore copy preselected over the app's regular backup — `preselect` now applies the owner tiers inside REGULAR first, copies only when no regular backup exists. Evidence: RestoreListTest › BUG-178 a regular backup of this app beats this install's own safety copy.
### BUG-177 „התחל מחדש“ kept the GitHub link: the empty phone overwrote the snapshot — S3 — status: verified
Flow: F70 (shape: recovery)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: A damaged database → „התחל מחדש“ → onboarding → the next due push.
Expected: No push until he links the data repo again.        Actual: A near-empty `snapshot/latest.json` over the good one (acceptance #3, BH-1).
Fix: `CorruptRecovery.startOver()` unadopts the data repo (`DeviceLocalStore.unadoptAll()`; repo and key kept) and clears the push cursors, so the next push asks Restore/Replace (SM-D-05) instead of writing. Evidence: F70CorruptDatabaseTest › BUG-177 start over unadopts the data repo - the empty phone never pushes over GitHub's snapshot red → green.
### BUG-176 „אחרי שבוע אראה ממוצע“ with a month of history — S2 — status: verified
Flow: F81 / FR-G02 (shape: edge — a gap in the last 7 days)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: A month of history, 2.12 unlogged → Progress › Calories (or Steps, Protein) › week.
Expected: The week's average.        Actual: The first-week line and „—“; the opposite on 3 months/year: a 3-day-old install gets an average (acceptance #2, H-1).
Fix: `ChartSeries.firstWeek(days, today)` reads the stored history (the first day with data up to today), not the range's points; `KalilChart` takes `firstWeek` from every caller (`fullFirstWeek` in Progress / the full view, the area screens). Evidence: ChartSeriesTest „BUG-176 …“ (gap at today−6, 3 days on a year, planned days) and T675ProgressTest „BUG-176 …“ green; the two FR-V41 tests moved to the new signature on purpose.
### BUG-175 The „+“ off Today/Food used the day Today/Food was showing, not today — S2 — status: verified
Flow: F77 / A-18 (shape: mixed — another day selected)  ·  Build: 1.9.4 (acceptance 2026-12-08)
Steps: Today on 7.12 → Progress › „+“ › „בא לי לנשנש“.
Expected: „נשארו“ = today's 1,370; snack ideas, the break-fast check, the D-94 ask and Fasting's lifted flag read today.        Actual: „נשארו 965 קק״ל היום“ (7.12's figure); the closed-today ask skipped when another day is shown (acceptance #1, H-3).
Fix: the activity-scoped `TodayViewModel` behind the frame's „+“ (Progress, More), the Fasting area and Add's snap-later is made by one helper `frameTodayViewModel()` and pinned to today (`TodayViewModel.pinToToday`: the shown day ignores `SelectedDay`); Today and Food keep the day they show. Evidence: BUG175FrameTodayTest „BUG-175 F77_G3 …“ red (timed out on 6.11) → green.
### BUG-174 The weight chart could not be read with sparse weigh-ins and a 3 kg jump — S2 — status: verified
Flow: F81 / FR-G02, FR-G04 (shape: edge — sparse weigh-ins, an unconfirmed jump)  ·  Build: 1.9.3 (owner screenshots 2026-12-08, acceptance O-2), checked on 1.9.4
Steps: Weigh-ins 117.0 (8.11), 120.0 (5.12, from the scale — 3 kg off the trend, so waiting for his OK) and 117.5 (8.12 = today) → Weight / Progress chart, week and month.
Expected: every weigh-in a visible dot (the 120.0 too), at least 3 value labels covering the trend and the weigh-ins, nothing clipped, the readout says the trend and the last weigh-in, a tap on 5.12 shows 120.0 with that day's trend, the full view's table lists all three.        Actual: weigh-ins at 35 % alpha; an unconfirmed weigh-in left out of the chart altogether; `ChartSeries.ticks` allowed 2 ticks; the readout on open named only the trend and its change.
Fix: weigh-ins are solid accent 6 dp dots in a 1.5 dp card-coloured ring (YEAR still without them); `ProgressViewModel.build` gives the chart every stored weigh-in — an unconfirmed outlier at its logged value — while the trend still leaves it out until he confirms it (question #63); `ChartSeries.ticks` never returns fewer than `MIN_TICKS` = 3 (a smaller request is refused); the readout on open adds „שקילה אחרונה 117.5 ק״ג“ (`readout_last_weighin`, he + en). On this fixture the trend today is 117.36 → „117.4“. Evidence: ChartTicksO2Test „O-2 ticks never fall below 3 …“ red → green (+ two property tests); O2WeightChartTest (values; readout + tap on 5.12 in week and month, en + he; the table, en + he) 5/5 red → green; ProgressViewModelTest's outlier line changed on purpose (O-2); goldens `chart_weight_o2_{week,month}_*` (light/dark, en/he).
### BUG-173 Words squeezed beside a long button: one word per line — S2 — status: verified
Flow: F60 / F78 (shape: edge — an earlier closed day, four meals, 100 % font)  ·  Build: 1.9.3 (owner screenshots 2026-12-08, acceptance O-1), still in 1.9.4
Steps: Today › ‹ once to a closed day with four meals.
Expected: the per-meal line and the past-day card's words read in whole lines.        Actual: `Row(body.weight(1f), button)` measured the button first; beside „היום סגור ✓ · פתח מחדש“ and „הוסף ארוחה ליום הזה“ the words got what was left — one word per line („ארוחת / בוקר / • 550 …“). The cards stacked only at font scale ≥ 1.5. The same squeeze broke Food's „Breakfas/t“ beside „Copy to today“.
Fix: one `WordsAndAction` layout (no library): the button stays beside the words only while they keep ≥ 60 % of the width, else it goes under them, at the end. Used by `HeroFoodPart`, `NextActionCard`, `AreaCard`, the meal header (`MealSlotSection`), its not-logged line and the change rows (`ChangesSheet`); the ≥ 150 % paths are unchanged. Evidence: O1WordsBesideButtonTest (360 dp and 411 dp, en + he: every words slot ≥ 60 % of its row, no line of the Food part or the past-day card holds a single word) 4/4 red → green; goldens `today_past_closed{,_360}_*` and the re-recorded Today/Food/components goldens.
### BUG-172 T692's walk test opened the 1.9.4 What's new over the walk after the version bump — S4 (test harness) — status: verified
Flow: F78 U1 / SC-V9 (shape: first-time — an updated install)  ·  Build: 1.9.4 T689 (the full gate after `PATCH=4`)
Steps: `T692WalkWritesNothingAppTest` seeds `whats_new_seen` = the literal "1.9.3" → versionName is now 1.9.4 = `whats_new_version`.
Expected: an updated install that already closed this version's notes; only the walk's card shows.        Actual: What's new 1.9.4 opened too (`WhatsNew.shouldShow`, correct), so „הבנתי“ / "Got it" matched two nodes.
Fix: the test seeds `whats_new_seen` from `R.string.whats_new_version` (version-independent); no app change. Evidence: the T689 gate red („expected 1 node, found 2: Got it“) → green.
### BUG-171 Add's tray grew by animation under reduce motion — S3 — status: verified
Flow: F84 G1 / SC-V3 (shape: edge — reduce motion)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) L7, since 1.9.0
Steps: Reduce motion on → Add food with one item in the tray → a second line comes („הוסר…“ / „נוסף…“).
Expected: the tray takes its new size at once.        Actual: `animateContentSize` grew it over frames (SpatialFrames: TRAY moved).
Fix: `MealTray` skips `animateContentSize` under `rememberReduceMotion()`. Evidence: T683TransitionsTest „BUG-171 …“ red (the tray moved) → green.
### BUG-170 The full view's goal line on 3 months / a year was the last bucket's average target — S3 — status: verified
Flow: F81 E2 / FR-G03 (shape: mixed — a target that changed)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) L6
Steps: The target moves to 1,850 today; the week's earlier days were 1,950 → Calories full view on „3 חודשים“ or „שנה“.
Expected: the goal line reads today's target, 1,850.        Actual: the last bucket's average of its days' targets (≈1,936).
Fix: `fullGoal` reads the bucket's own days (`ChartPoint.days`, BUG-161), the last with a target. Evidence: T670ChartFullTest „BUG-170 …“ red on QUARTER and YEAR → green on all four ranges.
### BUG-169 A full-view row opened Food on today, then slid to the tapped day — S3 — status: verified
Flow: F81 G4 (shape: interruption — the screen ahead of a read)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) L5
Steps: Calories full view → tap a day row.
Expected: Food opens on that day.        Actual: `openDay` set the day after a suspended read of „today“ while the screen navigated at once; Food showed today first and `rememberDayShift` slid.
Fix: `ChartFullViewModel.openDay` sets the day synchronously from the data's logical day (the read stays only as a fallback before the data loads). Evidence: ChartFullOpenDayTest „BUG-169 …“ red (no pick when the call returned) → green.
### BUG-168 A chart's selection jumped to another date when the window moved by a day — S3 — status: verified
Flow: F81 / FR-G05 (shape: interruption — a new day)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) L4
Steps: Select a day on a chart → the logical day changes (same point count).
Expected: the selection clears (FR-G05).        Actual: the same index stayed selected and named a different date.
Fix: the selection's saved key adds the window's first day. Evidence: T669KalilChartTest „BUG-168 …“ red (still „· 4.12“) → green. The card → full view selection hand-off (FR-G07 "and selection") is question #60.
### BUG-167 Progress and the full view kept yesterday as TODAY across the day start — S3 — status: verified
Flow: F81 E3 (shape: interruption — the day start while open)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) L3
Steps: Progress or a full view on screen at 04:00 (the profile's day start).
Expected: the new day is TODAY; yesterday counts.        Actual: „today“ was read once per topic (full view) or only when weights/profile/targets emitted (Progress).
Fix: `DayClock.todays()` (`dayTicks`: re-read each minute, emit on change) is combined into both view models. Evidence: DayTicksTest „BUG-167 …“ red (read once) → green; the view models' wiring read in review.
### BUG-166 The fasting tile's „עד HH:MM“ was a minute off for part of every minute — S4 — status: verified
Flow: F78 / A-17 (shape: edge — two clocks)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) L2
Steps: Today with an eating window; Today's minute ticker and the header clock fire at different seconds.
Expected: „עד 20:00“ all the time.        Actual: „עד 20:01“ for the seconds between the two ticks.
Fix: `TodayUiState.fastAtMinute` (the minute the fast was read at) is the tile's base; the header clock only when it is missing. Evidence: T667AreaTileTest „BUG-166 …“ red („Until 20:01“) → green.
### BUG-165 A protein day of quick calories only plotted as a counted 0 — S3 — status: verified
Flow: F81 / A-32 (shape: bad — unknown data)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) L1
Steps: Log only quick calories (kcal, no macros) on a day → Progress › Protein.
Expected: the day's protein is unknown: no bar, not in the average or „ימים ביעד החלבון“.        Actual: a 0 bar, counted, pulling the average down.
Fix: `:core` `DayInput.protein(grams, target, missing)`: no known protein and some unknown items → no value (EMPTY). A real 0 (items with carbs or fat, no protein) stays 0. Evidence: ChartSeriesTest „BUG-165 …“ red with the old mapping (LOGGED 0) → green.
### BUG-164 Two bubbles at once: the header's under a sheet that has its own — S2 — status: verified
Flow: F77 / FR-V12 "one bubble per screen" (shape: mixed — a sheet over a tab)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) M4, new in 1.9.4 (D-104 header bubbles)
Steps: Today → close the day with every meal logged (or the craving wait with the coach row).
Expected: one bubble: the sheet's CLOSED (or CRAVING).        Actual: the header's bubble still showed through the 45 % scrim — two bubbles.
Fix: `KalilSheet` marks its content (`LocalInSheet`); a bubble there claims the frame's `SheetBubbles`; every other bubble keeps its place empty while a claim is open. Evidence: T645BubblePlacementTest „BUG-164 …“ ×3 at 100 % and 200 % (frame + Today + sheet) red (FOOD + CLOSED) → green; FOOD returns when the sheet closes; a sheet with no bubble leaves the header's.
### BUG-163 Weight on 3 months / a year repeated month labels on arbitrary days — S3 — status: verified
Flow: F81 / FR-G02 (shape: edge — 365 daily points)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) M3
Steps: Weight area or full view → „שנה“ (or „3 חודשים“).
Expected: a label on the 1st of every 2nd month (3 months: the first day of every 3rd week), where the bars put theirs.        Actual: a label every 2nd (3rd) day, each its month's name — „ינו׳ ינו׳ פבר׳…“.
Fix: `dailyLabelIndices` gives a daily series on QUARTER / YEAR its label days; the bottom axis uses them. Evidence: T669KalilChartTest „BUG-163 …“ ×2 red → green.
### BUG-162 Every saved value re-grew the whole chart from the base — S3 — status: verified
Flow: F80 / FR-G08 (shape: good — a save on an area)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) M2
Steps: Water area → tap a cup (or steps sync, or a meal logged while Progress shows).
Expected: the other bars stay; only the changed one moves.        Actual: all bars collapsed to the base and grew again (the grow was keyed on the point list).
Fix: the grow is keyed on topic and range only. Evidence: T669KalilChartTest „BUG-162 …“ red (frame 1: the first bar gone) → green over 600 ms of frames.
### BUG-161 The full view's tiles counted weeks or months as days — S2 — status: verified
Flow: F81 / FR-G07, SC-G1 (shape: mixed — uneven weeks)  ·  Build: 1.9.4 T688 (review 2026-12-08_194-fresh-review.md) M1
Steps: Calories full view → „3 חודשים“ with 60 logged days.
Expected: „ימים קרובים ליעד“ = N מתוך 60 (days); „ממוצע ליום“ = the mean over the logged days.        Actual: „… מתוך 13“ (weeks), and the mean of the weekly means (a 1-day week weighed as much as a 7-day week).
Fix: a bucket keeps its own day points (`ChartPoint.days`); `ChartSeries.summary` reads days. The table's expanded rows read the same list (the app's `bucketDays` removed). ChartSeriesTest „G1 the summary of buckets…“ asserted `daysCounted == 13` — changed ON PURPOSE (SC-G1/FR-G07) to 90 days. Evidence: ChartSeriesTest „BUG-161 …“ ×2 red → green.
### BUG-160 T628 F68_G1 read the stored day before ✕ had written it — S4 (test harness) — status: verified
Flow: F68 G1 (shape: interruption — the screen ahead of the disk)  ·  Build: 1.9.4 T687 (since 1.9.2)
Steps: `T628SleepLineTest` „F68_G1 a 5_10 night …“ — T687 full run 3 (1 in 2895 failed).
Expected: after ✕ the device-local file says the day.        Actual: „expected 2026-11-07, but was null“ (line 115):
`HealthConnectSleep.dismiss` sets the hidden day in memory (the line goes at once), then writes the file on
`Dispatchers.IO`; the test read the file as soon as the line was gone. This is the real T628 full-run flake that
BUG-158 (the leaked scopes) did not explain. As built the app is right: the screen first, the one-line write after.
Fix: the test waits (`eventually`, 10 s) for the stored day, then asserts it as before. Evidence: full run 3 red at
line 115 → T628 green under load and in the two full runs after the fix.
### BUG-159 T627's privacy check read a random id as the night's 310 minutes — S4 (test harness) — status: verified
Flow: F68 R2 / SC-W3 (shape: edge — random data)  ·  Build: 1.9.4 T687 (since 1.9.2)
Steps: `T627SleepPrivacyTest` „F68_R2 SCW3_backup …“ — T687 full run 1 (1 in 2894 failed).
Expected: the backup holds no trace of the 5:10 night.        Actual: „backup has 310“ — the check matched `310`
anywhere not next to a digit, so a random entry id (UUID, e.g. „…-4a310b…“) set it off; which ids a run makes is
chance, hence one red run in many.
Fix: `assertNoSleep` takes UUIDs and 16+-character hex fingerprints out before it looks; a bare 310 anywhere else (a
number, a quoted value, „310 min“, next to a short hex word) still fails. Evidence: new `T627SleepPrivacyTest` „BUG-159
the check ignores 310 inside a random id and still finds the night everywhere else“ red without the filter („ids has
310“) → green; the four probes still fail the check; full run 2 green.
### BUG-158 T628's DataStore ran on GlobalScope and its view models were never stopped — S4 (test harness) — status: verified
Flow: F68 (shape: interruption — teardown)  ·  Build: 1.9.4 T687 (since 1.9.2)
Steps: `T628SleepLineTest` in a full run (it failed once under full-run load in T683–T686, green alone).
Expected: a test ends what it starts.        Actual: `sleep()` opened its DataStore on `GlobalScope` (never cancelled,
one per test) and the `SleepLineViewModel`s (a tick waiting for 14:00) were left running into the rest of the fork —
the leak shape of BUG-155/156. Not reproduced in 5 rounds under CPU load; T628's own red run came later (BUG-160).
Fix: a test-owned `CoroutineScope(IO + SupervisorJob())` cancelled in `@After`, the view models registered and stopped
(`stopViewModels`) before the database closes. Evidence: T628 green in the T687 stress rounds and both full runs; no
assertion changed.
### BUG-157 T629 FR-W52 checked the label gone before Food re-read the meal — S4 (test harness) — status: verified
Flow: F69 / FR-W52 (shape: interruption — the screen one emission behind the database)  ·  Build: 1.9.4 T687 (since
1.9.2)
Steps: `T629FoodItemRowsTest` „FR-W52 the item editor's Delete …“ under load (T687 stress run b, round 1).
Expected: after the database holds one item, the screen shows a plain meal row.        Actual: `until { items == [Hummus] }`
waited on Room, then `assertDoesNotExist` ran at once — Food's flow had not re-emitted, the „From Claude · 13:00“ label
was still on screen (line 237).
Fix: wait for the label to go (`waitUntilDoesNotExist`, 10 s) — the same assertion, synchronised to the screen.
Evidence: stress b round 1 red (line 237) → green in the three later rounds under load.
### BUG-156 Four tests reset Main before their rig's view models stopped — S4 (test harness) — status: verified
Flow: F65 / QA-23 family (shape: interruption — teardown under load)  ·  Build: 1.9.4 T687 (since 1.9.0)
Steps: `R3OneUndoSurfaceTest` (also `F120RerunResultTest`, `F125LabelClosedDayTest`, `F124bMacroCapTest`) in a run
with the other rig classes.
Expected: each test ends its own work before it resets `Dispatchers.Main`.        Actual: `@After` called
`resetMain()` first and `rig.close()` second; the rig's view models were still running on Main → „Dispatchers.Main is
used concurrently with setting it“ in two R3 tests, and the next test's `setUp` failed on the same race.
Fix: `rig.close()` (which stops the view models, QA-23 `stopViewModels`) before `resetMain()` in all four. Evidence:
the T687 rig run (all 48 `TodayRig` classes + the 7 flaky ones) red (2 × R3) → green; no assertion changed. The
same order was fixed in six view-model tests that stop theirs after `resetMain` (T671SaveMomentFlow, F110, ChangeBarVM,
ChangesVM, T647SafetyCheck, T647SafetyPrivacy).
### BUG-155 The clipboard banner tests left a Room read running past the database's close — S4 (test harness) — status: verified
Flow: F05 G4 / B2 (shape: interruption — teardown under load)  ·  Build: 1.9.4 T687 (since 1.3.0)
Steps: `ClaudeClipboardViewModelTest` then any `runTest`-based test in the same fork (Compose rules included), with the
CPU busy (T687 stress run: 3 busy cores).
Expected: a test's view models end before its database closes.        Actual: `vm.check()` launches `pending()`
(`FoodRepository.importedEntry` on Room's thread); F05_B2 / E1 only `Thread.sleep(300)` after it, so under load the
read was still running when `@After` closed the database → „connection pool has been closed“; kotlinx-coroutines kept
the exception and failed the **next** class's test with `UncaughtExceptionsBeforeTest` — T608 F65_G4 in stress round
2 (its stack is the clipboard view model's), and the T608 J15 / F05 full-run failures logged in T683–T686.
Fix: the test registers each view model and DataStore scope it makes and ends them in `@After` (`stopViewModels`,
`scope.cancel()`) before `resetMain()` and `t.close()`. Evidence: stress round 2 red (T608 F65_G4, stack above) →
the T687 stress rounds green; no assertion changed, no timeout raised.
### BUG-154 A tap on a home card still moving was lost (T647 A-32 / F75_E3, LoggingFlowTest F04_G1) — S4 (test harness) — status: verified
Flow: F75 / F04 (shape: interruption — data arriving during a tap)  ·  Build: 1.9.4 T687 (A-32 since 1.9.3)
Steps: T647 under load (stress round 1): home opens, the safety card shows → `performClick()` on it.
Expected: the check opens.        Actual: „Does any of these apply to you?“ never came (10 s, line 139); the same lost
tap as A-32's ✕ (T686 note). Home's cards arrive in several emissions from Room and DataStore on other threads, which
`waitForIdle` does not wait for: a line landing above the card between the click's down and up moves it past the touch
slop and Compose cancels the click. Add food's lists (F04_G1) arrive the same way.
Fix: `clickWhenStill()` (`ui/Eventually.kt`): one click once the node kept the same bounds for 3 polls in a row;
used by T647's taps and `TodayRig.tap()` (every rig tap-count test — selectors and counts unchanged, still one click).
F04_G1 under load showed the row could leave composition after the scroll (bounds null): `scrollAndClickWhenStill`
scrolls and clicks in one loop; a try that did not click scrolls again. Evidence: stress round 1 red (T647 F75_E3 at
line 139), stress b round 2 red (F04_G1, the row gone) → green in three more rounds under load and both full runs.
### BUG-153 The hero ring cut „kcal over the target“ at 200 % — S2 (a11y) — status: verified
Flow: F78 E6 / FR-V02 (shape: edge — 200 % text, a big over)  ·  Build: 1.9.4 T687 (since T666)
Steps: font 200 % → Today with 9,999 kcal eaten (8,049 over), English or Hebrew, light or dark.
Expected: the number and its words fit in the ring, nothing cut.        Actual: the caption's second line („the
target“ / „ליעד“) was clipped: the hero number was measured first and took the height (its sp line height kept
growing with the font: 82 dp at 200 %), leaving the caption 21 dp for two lines.
Fix: `KalilRing` measures the hero's number after the caption too (weighted, as BUG-147 did for the small rings), and
the hero number's line height follows its capped size (em). Evidence: `T687TodayQaTest` „F78_E6 BUG-153 …“ en + he
red („kcal over the target is taller than its box: 134 > 62 px“; picture checked) → green; 200 % hero goldens
re-recorded.
### BUG-152 The quick exercise's button read only „+1“ to TalkBack — S2 (a11y) — status: verified
Flow: F78 / design-system §Accessibility (shape: edge — TalkBack)  ·  Build: 1.9.4 T684 (since 1.0)
Steps: Today with the micro-workout spotlight → TalkBack on its button.
Expected: a name that says what the button does (WCAG 4.1.2).        Actual: „+1, button“, away from its title.
Fix: `SpotlightTile(actionDescription)`; the micro tile passes „תרגיל קצר, בוצע“ / "Quick exercise, Done" (existing
`a11y_pair`, `micro_title`, `micro_done`; no new copy). Evidence: `T684AccessibilityTest` „BUG-152 …“ red → green.
### BUG-151 Progress's month labels ran into each other in Hebrew at 200 % („17.1024.1031.10“) — S2 (a11y) — status: verified
Flow: F79 / FR-G02 (shape: edge — 200 % text, Hebrew)  ·  Build: 1.9.4 T675 (found in T684, golden
`progress_light_he_200pct`)
Steps: Hebrew, font 200 % → Progress › Weight, month range.
Expected: labels thin out so none overlap (English at 200 % shows „24.10 · Today“).        Actual: four dates in one run.
Cause: Vico's aligned placer thins the labels only when the widest label is wider than their spacing; at 200 % in
Hebrew the month's 7-day spacing (211.7 px) was a hair wider than „17.10“ (211 px), so the dates were drawn edge to
edge with no gap (English measured 212 px against 202 px and thinned to every 14 days).
Fix: `KalilChart`'s placer measures every label and asks for an 8 dp gap between neighbours (`LABEL_GAP`). Evidence:
canvas text (no semantics); the placer's inputs were logged in the golden run (max 211 / spacing 211.7 → [1, 8, 15,
22, 29]) and the goldens re-recorded: `progress_light_he_200pct` and the other 200 % charts; looked at.
### BUG-150 The chart's selected range differed from the others by a 1.1:1 tint only — S2 (a11y) — status: verified
Flow: F79 / FR-G03 (shape: edge — low vision)  ·  Build: 1.9.4 T669
Steps: any chart (Progress, an area, the full view) → the Week / Month / 3 months / Year buttons, light.
Expected: the chosen range stands out by 3:1 (WCAG 1.4.11), like Progress's topics (ink pill).
Actual: `#D5E7DD` on the card — 1.2:1 — and the check icon removed (`icon = {}`); dark was 2:1 on the page.
Fix: the selected segment uses `primary` / `onPrimary` (ink in light, mint in dark), as `TopicSelector`.
Evidence: `T684AccessibilityTest` „BUG-150 … light“ red (1.23) → green; dark green; chart goldens re-recorded.
### BUG-149 The water glass's words were 2:1 on the wave in dark, 3.3:1 in light — S2 (a11y) — status: verified
Flow: F80 / FR-V01 SC-V2 (shape: edge — contrast)  ·  Build: 1.9.4 T676
Steps: Water area, dark → „L of 2.5“ under the litres, over the wave.
Expected: text ≥ 4.5:1, the 60 sp litres ≥ 3:1, on whatever is behind them.
Actual: dark — `onSurface` on the light accent `#5AA6F0` = 2.0:1 (the litres' lower half too); light — ink on
`#1D6FC2` = 3.3:1.
Fix: the water is the area's `button` role and the words on it its `onButton` (FR-V01: a filled area with words on it);
the words are drawn twice, the second copy clipped to the wave (`WaterWave(onWave)`), so above the water they stay
`onSurface`. Evidence: `T684AccessibilityTest` „BUG-149 … dark“ red (2.00) and „… light“ red (3.34) → green; goldens
`area_water_*` re-recorded.
### BUG-148 More's „My medication“ tile broke the word at 200 % („medicatio / n“) — S2 (a11y) — status: verified
Flow: F82 / P5 (shape: edge — 200 % text)  ·  Build: 1.9.4 T678
Steps: English, font 200 % → More (two tiles per row).
Expected: whole words.        Actual: „My / medicatio / n“.
Fix: `WholeWordText` — a label that steps down (never below 12 sp) until no word breaks; More's tile labels use it.
Two tiles per row stay (T678's 200 % test). Evidence: `A11ySweepTest.more` (new word-break check) red → green.
### BUG-147 Small rings cut their numbers at 200 % („13:1(“, „820 k(“, „Steps“) and the fast's times broke („End / s“) — S2 (a11y) — status: verified
Flow: F78 / F80 / P5 (shape: edge — 200 % text)  ·  Build: 1.9.4 (the split hero since 1.2; the steps ring T677)
Steps: Today with a fast running, or the Movement area, font 200 %.
Expected: every number whole inside its ring; „Started – / Ends –“ as words.
Actual: a non-hero `KalilRing` drew its number with no shrink and a 44 sp fixed line height, and its unit with an
uncapped 12 sp floor (24 sp at 200 %): the fasting timer showed „13:1(“, the kcal ring „820 k(“, the steps ring cut
„Steps“; `FastingTimer`'s two times in a squeezed row broke „Ends“.
Fix: the non-hero number autosizes (as the hero's) with an em line height and takes what the caption leaves; the unit's
floor is 12 sp capped like the ring's other text; the two times are a `FlowRow` (whole items).
Evidence: `A11ySweepTest.todayFasting` / `.movement` (new cut check, en + he) red → green; goldens re-recorded.
### BUG-146 Settings › Movement cut „30 min“ at 200 % — S3 (a11y) — status: verified
Flow: F09 / P5 (shape: edge — 200 % text)  ·  Build: since 1.0 (found by the T684 sweep)
Steps: Settings › Workouts and quick exercises → a planned workout, font 200 %.
Expected: „30 min“ readable beside − and +.        Actual: the time button, the text and three icon buttons share one
row; the text got 22 dp and was cut („30 דק׳“ broke in Hebrew).
Fix: from 150 % the time button takes its own line. Evidence: `A11ySweepTest.movementSettings` red → green.
### BUG-145 F20 F05_G1 fails when Food shows the empty-day page („Snap a meal“) — S4 (test vs T680) — status: verified (T687)
Flow: F05 / F83 (shape: first-time)  ·  Build: 1.9.4 T680 (found in the T683 gate; fails the same on T682 `8e44f790`)
Steps: `F20FirstRunAppTest.F05_G1` — a fresh app, the Food tab, „+“ (Log something).
Expected (test): no "Snap a meal" anywhere (1.3 removed the in-app photo AI).        Actual: Food's empty-day page
(T680, FR-V41) shows its action `empty_snap` "Snap a meal" = the D-71 snap-for-later capture (A-24/A-34), so the
assertion meets a legitimate button. The page shows by the real clock's band, so the test passes or fails by the hour.
Not changed in T683/T685: the assertion is a 1.3 rule, and changing it needs the coordinator's ruling (T687 QA): either
scope it to the logging sheet or rename the page's action. The app is not wrong.
Ruling (T687): the case's intent is the 1.3 rule (D-52: Gemini removed) that the **logging sheet** has no in-app photo
or text AI („Snap a meal“ was the old Gemini camera, „Write what you ate“ its text box). The empty page's „צלם ארוחה“ is
FR-V41/T680's spec'd D-71 photo-for-later capture (A-24/A-34; no AI), a different action — the app is right. Fix
(harness): the class runs on a fixed clock (`@UninstallModules(TimeModule)`, Bangkok 2026-12-08, 13:00 by default) and
F05_G1 runs once per band (08:00 morning, 13:00 noon, 22:00 evening). The check "no Snap a meal" now skips only nodes
inside `EMPTY_DAY_TAG` and still covers the sheet and the rest of the screen; a new assertion proves the empty page's
button is there in the morning/noon bands (count 1) and not in the evening (count 0), so the narrowing is never vacuous.
Evidence: `F20FirstRunAppTest` F05_G1 morning / noon / evening green; the morning and noon cases count 1 empty-page
„Snap a meal“, which the old unscoped `assertDoesNotExist` failed on (red at 08:00–21:00 on the real clock). Question #58.
### BUG-144 Predictive back shrank the screen to 70 % — under reduce motion too — and the full view shrank instead of leaving — S2 — status: verified
Flow: F84 / FR-V50, SC-V3 (shape: edge — reduce motion; interruption — the back gesture)  ·  Build: 1.9.4 T683
Steps: Reduce motion on (or the system's animations off) → open an area or the full chart view → start the back
gesture from the edge and hold it halfway.
Expected: with reduce motion nothing spatial moves; the full view slides toward the end side (FR-V50).
Actual: Navigation's default predictive transitions (`predictivePopExitTransition` = `scaleOut(0.7)`) took over during
the gesture, ignoring Kalil's pop transitions: the screen scaled down to 70 % even under reduce motion, and the full
view shrank instead of sliding out.
Fix: the NavHost passes `predictivePopEnterTransition` / `predictivePopExitTransition` (`KalilNavTransitions.navPopEnter`
/ `navPredictivePopExit`): the same pop transitions, a fade under reduce motion, and for the full view a linear slide
toward the end side (a seek maps the gesture onto the spec's time; a spring would be gone by halfway). Evidence:
`T683TransitionsTest` „SC-V3 reduce motion - tile to area, back and predictive back move nothing“ red (area_list,
fast_clock … moved: the 0.7 scale) → green; „BUG-144 predictive back on the full view slides it toward the end side“
red (left 0 → off-screen at once with the spring) → green.
### BUG-143 The bubble-distance check counted off-screen text at the screen's corner — S4 (test harness) — status: verified
Flow: F72 / FR-V12 (shape: edge — 200 % text)  ·  Build: 1.9.4 T675
Steps: `T645BubblePlacementTest` row 19 at font 2 on the T675 Progress (the Weight topic's summary tiles stack, the
last tiles below the list's fold).
Expected: only text on screen is measured against the 48 dp rule.        Actual: a tile clipped out of the list reports
an empty rect at (0, 0), so „-0.4 kg“ read as 23 dp from the header bubble and the test failed.
Fix: the check skips nodes with empty bounds (not drawn). Evidence: `T645BubblePlacementTest` „row 19 D-104 Progress
with a trend“ [font 2] red („-0.4 kg is within 48 dp“, gap 67.9 px) → green; the app is unchanged.
### BUG-142 A later meal's card cut the rail's dot while selecting — S4 — status: verified
Flow: F39 / FR-V21 (shape: edge — selection mode)  ·  Build: 1.9.4 T673 (golden review of `today_selection_*`)
Steps: Food at lunchtime; long-press a breakfast row (selection mode).
Expected: each meal on the timeline keeps its time, a whole dot and its line; nothing opens Add while selecting.
Actual: selection hides the later card's „+“, so the one-row card was 38 dp — the rail's 12 dp dot was cut at its
bottom — and a tap on the card still opened Add.
Fix: a later card is at least 56 dp (`MealTimeline` `LATER_MIN`), and its tap is off while selecting. Evidence:
`T673FoodTimelineTest` „BUG-142 while selecting …“ red (card height < 56) → green; goldens `today_selection_*`.
### BUG-141 The chart's Hebrew day label read „יום יום ב׳“ — S3 — status: verified
Flow: F81 / FR-G05, FR-G07 (shape: i18n — Hebrew)  ·  Build: 1.9.4 T670 (golden review of the full view)
Steps: Hebrew; select a day on the chart, or open the full view's table.
Expected: copy.md `readout_day` „יום %1$s · %2$s“ → „יום ב׳ · 7.12“.
Actual: %1$s got the short weekday name, which in Hebrew is already „יום ב׳“, so the label doubled the word.
Fix: `readoutWeekday` gives Hebrew the day's letter (narrow name), other languages the short name. Evidence:
`T670ChartFullTest` „BUG-141 Hebrew - a day row reads one day word“ red („but was: יום יום ב׳ · 7.12“) → green; goldens
`chart_full_*_he_*`.


### BUG-140 The chart's value axis rounded a 0.25 step („90.2“ for 90.25, „90.8“ for 90.75) — S3 — status: verified
Flow: F81 / FR-G01 (shape: edge — a narrow weight range)  ·  Build: 1.9.4 T670 (golden review of the full view)
Steps: a weight range of under 1 kg (trend 90.0 → 90.7); `ChartSeries.ticks` picks a 0.25 step.
Expected: every axis label is its tick (90, 90.25, 90.5, 90.75).
Actual: the label used 1 decimal for any step ≥ 0.1, so 90.25 drew as „90.2“ and 90.75 as „90.8“.
Fix: `axisNumber` uses as many decimals as the step needs (0–2). Evidence: `T669KalilChartTest` „BUG-140 axis labels
show every tick exactly“ red („but was [90, 90.2, 90.5, 90.8]“) → green; goldens `chart_full_weight_*`.

### BUG-139 At 200 % the chart's „3 months“ range button was cut („3 חודשי…“) — S3 — status: verified
Flow: F81 / FR-G01, P5 (shape: edge — 200 % text)  ·  Build: 1.9.4 T669 (golden review + full-suite gate)
Steps: Progress › Weight at 200 % text; the four range buttons Week · Month · 3 months · Year in one row.
Expected: every label whole (P5), no text under 12 sp (FR-V02).
Actual: the 4th of the width left „months“ no room; with a 12 sp auto-size floor it still overflowed.
Fix: from 150 % text the range buttons stand in two rows of two (`RangeRow`, the shared `STACK_FONT_SCALE`); a label
may wrap between words. Evidence: `F12SettingsFlowTest` „F12_E1 Progress at 200 percent font …“ en + he red on the
T669 draft („"3 months" is clipped at 200 %“) → green; goldens `chart_*_large_*`, `progress_*_200pct`.

### BUG-138 The new chart rounded Vico's x with `roundToInt` (NaN would crash) — S4 — status: verified
Flow: F81 / FR-G01 (shape: edge — non-finite input)  ·  Build: 1.9.4 T669 (full-suite gate)
Steps: KalilChart maps Vico's x (marker targets, axis labels, column provider) to a day index.
Expected: no shown or drawn number goes through a bare `roundToInt` in `ui` (BUG-102 RR3); a NaN x gives no day.
Actual: three `x.roundToInt()` calls in `KalilChart.kt` — a NaN or infinite x would throw instead of selecting nothing.
Fix: `Double.plotIndex()` (finite → the nearest index, else null) at the three places. Evidence:
`F169NonFiniteShownTest` „BUG-102 RR3 …“ red on the T669 draft → green.

### BUG-137 A home tile's caption broke inside a word beside its pill („8,0/00“, „Tren/d“) — S3 — status: verified
Flow: F78 / FR-V20 (shape: edge — narrow tile)  ·  Build: 1.9.4 T667 (golden review, `components_tiles_*`)
Steps: Today, the 2×2 tiles (Movement „of 8,000“ + „+ Workout“, Weight „Trend 92.6“ + „Weigh in“).
Expected: the caption keeps whole words; the pill moves under it when both do not fit.
Actual: the caption shared the row with a 48 dp pill and wrapped mid-word in the space left; a first FlowRow fix then
clipped the wrapped pill, because a 2×2 row takes its height from intrinsics and FlowRow under-reported its height.
Fix: `AreaTile`'s caption/pill row is one small layout (`CaptionPillPolicy`): one line while both fit whole, else the
pill under the caption at the end, with intrinsics by the same rule. Evidence: `T667AreaTileTest` „BUG-137 … never
breaks inside a word“ red on the 1st layout („of 8,000“ broke at 7) → green; „A-17 eating …“ checks the pill is whole
inside its tile (red with FlowRow: the 48 dp pill drawn 36 dp high at the tile's edge) → green.

### BUG-136 At 200 % the hero ring showed „kcal“ — „left“ fell out of the ring — S2 — status: verified
Flow: F78 / FR-V20 (shape: edge — 200 % font)  ·  Build: 1.9.4 T666 (golden review, `today_lunch_*_200pct`)
Steps: font size 200 %, Today.  Expected: „820 / kcal left“ whole inside the ring (FR-V02: captions ≥ 12 sp).
Actual: the caption's 12 sp floor was applied after the font scale (12 × 2 on screen, past the ring's 1.3× cap) and
bodyMedium's fixed 20 sp line height stayed 20 × 2, so „kcal left“ wrapped and its second line was cut off.
Fix: `KalilRing` floors the caption at 12 sp as seen at his font size within the ring's cap (`MIN_TEXT_SP * cap`), and
the caption's line height follows its size. Evidence: `T666RingClusterTest` 200 % (native graphics) „kcal left“ had
visual overflow → none; the FR-V02 source check asserts the floor.

### BUG-135 A widget cold start ran out its 3 s Snap wait while the rings counted up — S3 — status: verified
Flow: F37 / V1-01 (shape: interruption — widget or reminder cold start without window focus)  ·  Build: 1.9.4 T666
Steps: start Snap from the widget (Kalil has no window focus yet, so the clipboard is hidden).  Expected: nothing is
decided before focus.  Actual: the new rings' fill and count-up ran in the unfocused window and took frame time out of
the 3 s wait, so „Not now — open Claude“ could show before focus (1 of 2 runs alone; full run red).
Fix: an unfocused window shows the rings' value at once (as under reduce motion); the motion plays only where he can
see it. Evidence: `T460SnapAppTest` V1-01 red in the T666 full record run and 1 of 2 alone → green 3 of 3 and full run.

### BUG-134 The new rings filled under the cold-start blink, and the blink was never seen — S3 — status: verified
Flow: F71 G4 (shape: first-time — launcher cold start)  ·  Build: 1.9.4 T666 (full record run)
Steps: onboarded app, start Kalil from the launcher.  Expected: the bubble blinks once over Today, then Today's rings
fill in front of him (A-14, FR-V20).  Actual: the ring cluster's fill and count-up ran under the blink's ink, so he never
saw them fill, and the frames they kept busy ran the whole blink before Today was first idle (no blink observed).
Fix: `RingCluster` and its macro rings wait at 0 while `LocalColdStartBlinking` is true and fill once the blink is over.
Evidence: `T644ColdStartAppTest` F71_G4 red on the T666 draft (no blink within 10 s; green on the T665 tree) → green.

### BUG-133 At 200 % the selected tab's name wrapped one letter per line — S2 — status: verified
Flow: F77 E1 (shape: edge — 200 % font)  ·  Build: 1.9.4 T664 (golden review, `change_bar_docked_*_200pct`)
Steps: font size 200 %, any tab.  Expected: the floating pill shows the selected tab's name on one line, whole; the
others icon-only (§P).  Actual: the pill shared the row with the 64 dp „+“, the selected tab got about 60 dp and „אוכל“
wrapped into four one-letter lines (the pill grew tall).
Fix: at font scale ≥ 1.5 the „+“ sits above the pill (end side) and the pill takes the whole width; only the selected
tab takes the spare width; tab names never wrap (`maxLines = 1`, `softWrap = false`). Evidence:
`F77FrameTest` „F77_E1 BUG-133 … en / he“ (native graphics, every tab selected in turn) red on the T664 draft → green.

### BUG-132 Two privacy tests matched the wall clock and an object hash — S4 (test harness) — status: verified
Flow: F68 SC-W3, F49 G2 (shape: edge — timing)  ·  Build: 1.9.3 T652 (gate after the version bump, step C)
Steps: run `T627SleepPrivacyTest` at 05:10 UTC, and `F49ProteinLowIntakeTest` F49_G2 when the semantics config's hash
holds "900".  Expected: green (no sleep length in the crash report; no number in the low-intake line).  Actual: red —
the crash report's own `time: 2026-12-07T05:10:21…` line contains "5:10", and `SemanticsConfiguration@9007300` contains
"900". Both passed in step A of the same gate; the app is unchanged (nothing leaked).
Fix: the T627 check allows the report's own wall-clock `time:` line (still checks every other line for 5:10, 310 and
sleep words); F49_G2 checks the line's shown text and content description instead of the config's `toString`. Evidence:
red in gate step C at 05:10 UTC (both failures logged) → green (8/8, 15/15) and in the full gate.

### BUG-131 The cream bubble vanished on cream (no outline) — S3 — status: verified
Flow: F72 (shape: edge — light theme)  ·  Build: 1.9.3 T651 B (design review DS-2)
Steps: any bubble on a light surface (welcome, About, Water).  Expected: the brand README's 1 dp ink outline at 12 %.
Actual: none — the bubble edge was 1.12:1 against cream.
Fix: `KalilBubble` draws the picture's silhouette in ink, 1 dp around, composited once at 12 %, on light surfaces only.
Regression: T651ReviewFixesTest „BUG-131 …“ red → green.

### BUG-130 „איך קליל מחשב“ lost its place after process death — S4 — status: verified
Flow: F76 (shape: interruption — process death)  ·  Build: 1.9.3 T651 B (QA report 1.9.3 note)
Steps: open the calc page, scroll to BMI, the system kills the app, come back.  Expected: the same place, with numbers.
Actual: the intro drew alone first, and the restored scroll position was clamped to it (top of the page).
Fix: the calc page draws nothing until its numbers are read. Regression: T648AboutTest „BUG-130 …“ red → green.

### BUG-129 „בהמשך היום“ was under AA contrast — S3 — status: verified
Flow: F37 (shape: edge — light theme)  ·  Build: 1.9.3 T651 B (design review DS-9)
Steps: Food on an empty day, light.  Expected: ≥ 4.5:1.  Actual: onSurfaceVariant at 70 % = 3.8:1 on cream.
Fix: full onSurfaceVariant. Regression: T651ReviewFixesTest „BUG-129 …“ red (3.81) → green.

### BUG-128 The FAB covered „לסגור את היום“ on an empty day — S3 — status: verified
Flow: F41 (shape: first-time — nothing logged)  ·  Build: 1.9.3 T651 B (design review DS-3)
Steps: Food, today, nothing logged.  Expected: the close-day button fully visible.  Actual: its end under the FAB.
Fix: `DayFooter(fabLane)` — the footer's end padding is the FAB's lane (96 dp) in Food. Regression: OcclusionTest
„BUG-128 …“ en/he red → green.

### BUG-127 Hebrew number ranges read backwards — S2 — status: verified
Flow: F37/F74 (shape: edge — Hebrew)  ·  Build: 1.9.3 T651 B (design review DS-1)
Steps: Claude feed connected and empty; onboarding activity.  Expected: „07:00–23:00“, „3–5“.  Actual: „23:00–07:00“
(the night hours), „5–3“.
Fix: both ranges in LRI…PDI in values-iw (copy.md first). Regression: CopyLintTest „BUG-127 …“ (every digit–digit
range in values-iw must sit in an isolate) red → green.

### BUG-126 The calc page rounded the pace to one decimal — S4 — status: verified
Flow: F76 (shape: mixed — pace 0.75)  ·  Build: 1.9.3 T651 B (ponytail PT-1)
Steps: pace 0.75 in Settings › „היעד שלי“, open „איך קליל מחשב“.  Expected: „0.75“.  Actual: „0.8“.
Fix: one `formatPace` (two decimals) for About, Setup and the safety check. Regression: T648AboutTest „BUG-126 …“
red → green.

### BUG-125 The window background still had the 1.9.2 colours — S4 — status: verified
Flow: F71 (shape: edge — warm start, Android 10–11)  ·  Build: 1.9.3 T651 (fresh review R-14, ponytail PT-7)
Steps: start Kalil warm, or on Android 10–11.  Expected: cream (night by night) from the first frame.  Actual: a
green-white #F5FBF5 (#0F1512) frame, then cream #F4EFE3 (night #0B1714).
Fix: `kalil_window_background` = BrandCream / BrandNight. Regression: T644ColdStartBlinkTest „BUG-125 PT-7 …“ red → green.

### BUG-124 The cold-start blink ran on Android 10–11 and over a What's New dialog — S3 — status: verified
Flow: F71 (shape: edge — API 29–30; interruption — first start after an update)  ·  Build: 1.9.3 T651 (fresh review R-7)
Steps: launcher cold start on Android 10/11 (no platform splash), or the first start after an update.  Expected: no
dark flash; What's New after the blink.  Actual: light window → ink → blink → light app; the dialog's window sat on the
ink; Today could show for a frame before the overlay; dark status-bar icons over the ink.
Fix: `ColdStartBlink.isLauncherColdStart` only on API 31+ (no ink, no blink below); What's New behind
`AfterColdStartBlink`; the ink stays until the appearance is read; bar icons light over the ink (`SystemBarIcons`).
Regression: T644ColdStartBlinkTest „BUG-124 …“ ×2 and EdgeToEdgeInsetsTest „BUG-123 …“ red → green.

### BUG-123 Status-bar icons ignored the in-app Light/Dark choice — S3 — status: verified
Flow: F14 (shape: edge — app Dark on a light system)  ·  Build: 1.9.3 T651 (fresh review R-12)
Steps: Settings › Appearance = Dark while the phone is light.  Expected: light icons on the dark app.  Actual: dark
icons (edge-to-edge followed the system theme only).
Fix: `SystemBarIcons(dark, overInk)` in `MainActivity.AppContent`. Regression: EdgeToEdgeInsetsTest „BUG-123 …“ red → green.

### BUG-122 Safety answers could stay in the Recents snapshot — S3 (privacy) — status: verified
Flow: F75 (shape: interruption — Home while a box is ticked)  ·  Build: 1.9.3 T651 (fresh review R-9)
Steps: tick „בהריון…“ → Home.  Expected: no picture of the answer kept by the system.  Actual: no `FLAG_SECURE`, so the
task snapshot (on disk) showed it.
Fix: `SecureWindow()` in `SafetyCheckScreen` (set while shown, cleared after). Regression: EdgeToEdgeInsetsTest
„BUG-122 …“ ×2 red → green.

### BUG-121 The keyboard covered the focused field on scrolling forms — S3 — status: verified
Flow: F01 / F04 (shape: edge — 200 % text, edge-to-edge)  ·  Build: 1.9.3 T651 (fresh review R-10)
Steps: setup goal step at 200 %, tap the manual target or the last field.  Expected: the field scrolls above the
keyboard.  Actual: with edge-to-edge the window no longer shrinks, so the end of the form stayed under the keyboard.
Fix: `imePadding()` before `verticalScroll` (after consuming the Scaffold padding) on setup, „היום שלי“, restore,
manual entry, my-food edit, barcode, Settings places and the Claude message detail. Regression: EdgeToEdgeInsetsTest
„BUG-121 …“ red → green (a 500 dp keyboard; „Continue“ scrolls clear).

### BUG-120 The recovery screens drew under the system bars — S3 — status: verified
Flow: F70 (shape: edge — 200 %, 3-button navigation)  ·  Build: 1.9.3 T651 (fresh review R-4)
Steps: the damaged-data or newer-data screen.  Expected: inside the bars.  Actual: the bubble under the status bar, the
last action under the navigation bar.
Fix: `safeDrawingPadding()` on both. Regression: EdgeToEdgeInsetsTest „BUG-120 …“ red → green.

### BUG-119 Every screen with its own top bar added the status bar twice — S3 — status: verified
Flow: all (shape: edge — real devices; goldens have no insets)  ·  Build: 1.9.3 T651 (fresh review R-3)
Steps: open About, Settings › the safety check, More, … on a phone.  Expected: the top bar right under the status
bar.  Actual: an empty status-bar-high band above it, and the navigation bar added again at the bottom.
Fix: the NavHost frame consumes the root Scaffold's padding (`Modifier.navHostFrame`); About's list takes it as
`contentPadding`. Regression: EdgeToEdgeInsetsTest „BUG-119 …“ ×3 red → green (40 dp status bar, 48 dp nav bar).

### BUG-118 The About wordmark heading was an empty TalkBack node — S4 — status: verified
Flow: F76 (shape: a11y)  ·  Build: 1.9.3 T651 (fresh review R-14)
Fix: `semantics(mergeDescendants = true) { heading() }`. Regression: T648AboutTest „BUG-118 …“ red → green.

### BUG-117 „איך קליל מחשב“ told existing users the early-weeks rule applied to them — S4 — status: verified
Flow: F76 (shape: mixed — a plan from before 1.9.3)  ·  Build: 1.9.3 T651 (fresh review R-11)
Fix: `CalcExplainUi.newPlan` (= `PlanStart.of` not null); the line shows only for a new plan. Regression: T648AboutTest
„BUG-117 …“ red → green.

### BUG-116 A database error while applying or undoing a safety offer crashed — S3 — status: verified
Flow: F75 (shape: recovery)  ·  Build: 1.9.3 T651 (fresh review R-14)
Steps: accept an offer, the write fails.  Expected: a calm line, buttons work.  Actual: a crash through
`viewModelScope`, `busy` stuck.
Fix: one guarded write per apply/undo → `failed` + `safety_failed` (copy.md §4); nothing logged (SC-C4). Regression:
T647SafetyCheckTest „BUG-116 …“ ×2, T647SafetyUiTest „BUG-116 …“ red → green.

### BUG-115 Onboarding Back to the goal and „סיום“ undid an accepted safety offer — S3 — status: verified
Flow: F75 (shape: interruption — Back)  ·  Build: 1.9.3 T651 (fresh review R-6)
Steps: onboarding, pace 0.75 → safety check: breastfeeding, accept (0.5) → „היום שלי“ → Back → Back → „סיום“.
Expected: 0.5 kept.  Actual: the goal step still showed 0.75 and wrote it back (same for a manual target turned off).
Fix: `SetupViewModel` follows the stored profile (pace, floor, manual target) in onboarding too. Regression:
T647SafetyCheckTest „BUG-115 …“ ×2 red → green.

### BUG-114 A safety offer's toString named the answer — S4 (privacy) — status: verified
Flow: F75 (shape: bad — a log line built from state)  ·  Build: 1.9.3 T651 (fresh review R-14, A-12 parity)
Fix: every `SafetyOffer` prints „SafetyOffer(hidden)“. Regression: `:core` SafetyCheckTest „BUG-114 …“ red → green.

### BUG-113 The pregnancy offer kept a manual deficit target — S2 (health safety) — status: verified
Flow: F75 (shape: mixed — a manual target)  ·  Build: 1.9.3 T651 (fresh review R-2)
Steps: a manual 1,600 target → safety check: pregnant → accept „עבור/י לשמירה“.  Expected: no deficit.  Actual: „נשמר“,
maintenance mode — and Today still 1,600 (a manual target always wins).
Fix: `ToMaintenance` also turns the manual target off (`ProfileSnapshot.manualTargetKcal`, `SafetyApplier`), shown in
before → after (`safety_manual_off`); „בטל“ restores it. Regression: `:core` SafetyCheckTest „BUG-113 …“,
T647SafetyCheckTest „BUG-113 …“, T647SafetyUiTest „BUG-113 …“ red → green.

### BUG-112 Health Connect back-dated weigh-ins shortened a new plan's early weeks — S2 — status: verified
Flow: F74 (shape: mixed — weight import on)  ·  Build: 1.9.3 T651 (fresh review R-1)
Steps: a new profile turns on „ייבוא משקל“; 30 days of past readings are imported.  Expected: the first update on
day 28.  Actual: day 0 = the earliest imported day (before the cutoff) → treated as an existing plan → updates from day
14.
Fix: `PlanStart.of` uses the day each weigh-in was **written** (`createdAt`; restored rows keep theirs, A-1 holds).
Regression: EarlyWeeksWeeklyTargetTest „BUG-112 …“ red → green; SC-C1 goldens unchanged.

### BUG-111 F01 onboarding tests clicked a clipped „המשך“ on „היום שלי“ and stalled — S4 (test harness) — status: verified
Flow: F01 (shape: first-time, interruption — timing)  ·  Build: 1.9.3 T646 (full gate)
Steps: F01 journeys tap „המשך“ right after „היום שלי“ appears. The step still loads its meal list from the database, so
its column grows after the button was scrolled into view; the click then went to a clipped 0×0 node (bounds logged) and
the reminders step never came. Surfaced when 013 FR-C02 changed the default activity (timing only; with LIGHT 5/5 green,
with SEDENTARY 3 of 6 runs red). A person sees the button move down a moment later; nothing is lost.
Fix: F01OnboardingFlowTest `tap` scrolls until the node is really on screen, then clicks. Evidence: red 3/6 runs
(J1 F01_M1, J1 F20_M1, F01_B3, F01_E2 timing out on „Reminders that actually arrive“) → green 8/8 runs.

### BUG-110 „דרכים נוספות“ revealed GitHub restore below the fold on a small screen — S3 — status: verified
Flow: F01 (shape: first-time, edge — small screen)  ·  Build: 1.9.3 T645 (full gate)
Steps: a 320×470 dp screen (or a short phone at large text) → Welcome (now WELCOME bubble + „קליל“ + tagline) → scroll
to „דרכים נוספות“ → tap.  Expected: „שחזר מ-GitHub (kalil-data)“ is shown.  Actual: it appeared under the fold — the tap
seemed to do nothing until the person scrolled again.
Fix: the revealed button brings itself into view (`BringIntoViewRequester`, RestoreScreen `Choices`). Regression:
WelcomeMoreWaysTest „A-08 …“ red (scrolls to the button, taps, the GitHub row not displayed) → green; guard
„BUG-110 More ways at 200 percent text …“ (411 dp, 200 %).

### BUG-109 A partial night read early locked in a false "short night" line until 14:00 — S3 — status: verified
Flow: F68 (shape: interruption — the watch syncs late)  ·  Build: 1.9.2 T627 (fresh review R-2, T634)
Steps: sleep switch on; at 05:10 Kalil opens while the watch has synced only 23:00–02:30; the rest syncs at 05:30.
Expected: the night is read again and the full 7 h replaces the 3:30 (no line).  Actual: once any night ≥ 60 min was
known for today, A-16 stopped reading for the day, so home said „ישנת 3:30 שעות…“ until 14:00.
Fix: `:core` `SleepLine.readAgain` — a known night under 6 h is read again every 30 min until 14:00; a full night stops
(A-33). Regression tests: T627SleepReadTest „R-2 a partial night read early is replaced by the full night later…“ and
the A-16 timing test (red → green), SleepLineTest R-2 ×3.

### BUG-108 A photo waiting for review, selected together with an item row, stayed behind on Move — S3 — status: verified
Flow: F69 (shape: mixed)  ·  Build: 1.9.2 T629 (ponytail review PT-4, T634)
Steps: Food › select a „צלם לאחר כך“ photo row and one item row of a Claude meal › Move to dinner.
Expected: both move.  Actual: a mixed selection went to `FoodRepository.moveParts`, which skipped a part with no items,
so the photo stayed in lunch (a selection of whole meals only went through `move()` and worked).
Fix: `moveParts` takes a part naming no items as its whole meal, even with none yet (as `deleteParts` does); `move()`
delegates to it and Today's selection always uses the parts path (one writer path). Regression test:
T629EntryPartsTest „BUG-108 PT-4 a waiting photo selected with an item row - both move…“ (red → green).

### BUG-107 A share test of the corrupt copy left FileProvider's cached roots behind — the next crash-report share failed — S4 — status: verified
Flow: F70 (shape: recovery; test isolation)  ·  Build: 1.9.2 T631 (caught by the T632 full gate)
Steps: full unit run — `F70CorruptDatabaseTest` (share via the FileProvider) runs before `T593PrivateStorageTest`.
Expected: each test resolves its own `files/` roots.  Actual: FileProvider's static `sCache` kept the F70 test's
data dir, so T593's `CrashLog.shareIntent` threw "Failed to find configured root". Test-only: the app has one data dir.
Fix: `F70CorruptDatabaseTest` clears the cache before and after each test (`clearFileProviderCache`, as F15PolishTest).
Regression test: T593PrivateStorageTest after F70CorruptDatabaseTest in one run (red → green).

### BUG-106 The Hebrew TalkBack sentence of a one-minute watch workout could crash its formatter — S3 — status: verified
Flow: F66 (shape: edge, a11y)  ·  Build: 1.9.2 T625 (caught by the T626 full gate)
Steps: a watch workout edited to 1 minute, TalkBack on its row in Hebrew.
Expected: „ריצה, 1 דקה, 5.1 ק״מ, מהשעון“.  Actual: the `one` item said „דקה אחת“ without `%2$d`, so its arguments
were not consecutive; `StringParityTest.everyFormattedStringFormatsWithDummyArguments` failed.
Fix: both `workout_watch_a11y*` Hebrew `one` items keep `%2$d` („%2$d דקה“). Regression test: StringParityTest (red → green).

### BUG-105 The same item read 306 kcal on the review and the planned snacks, 307 in the tray — S4 — status: verified
Flow: F05 review, F37 add food, F61 tray, craving card (shape: edge)  ·  Build: 1.9.1 finish (fresh review 3 RX3)
Steps: an item of 306.6 kcal (a scaled portion) on the review screen, its Confirm total or a planned snack.
Expected: one number everywhere.  Actual: these four display sites truncated (`toInt()`) while the tray and Food round
(`roundKcal()`, F1-69).
Fix: `ReviewProposalScreen`'s item row, `ReviewUiState.totalKcal` (Confirm / Claude's update), `HabitCards`' planned
snack and `TodayViewModel.plannedKcal` use `roundKcal()` — display only, no saved value changes.
Regression test ReviewProposalViewModelTest „RX3 the review's total reads as the tray rounds it …“.

### BUG-104 After a rotation with a step open, a tab switch no longer ended Add food's step — S3 — status: verified
Flow: F37 add food, F61 tray (shape: interruption)  ·  Build: 1.9.1 finish (fresh review 3 RX1)
Steps: Food › „+“ › Add food → My foods → rotate (or dark mode / language: no `configChanges`, the activity is
recreated) → a notification switches tab (open progress) → a meal logged on Today → back to Food → Add food.
Expected: an empty tray.  Actual: the meal was in the tray (BUG-103 again) — F1-70's listener sat on the old
NavHostController; the recreated activity has a new one, and with a step on top Add food is not composed, so nothing
watched it.
Fix: one app-level watch in KalilApp — a `DisposableEffect(navController)` with an `OnDestinationChangedListener`
(public API, set up again on every new controller) that marks `AddFlowSteps.left()` once the Add food entry it saw is
off the back stack (looked up by destination id); `AddFlow` keeps the mark it opened its step at. The per-step
listener (`whenLeft`), `holds`, the route's dispose check and its `inBackStack`/`watchSteps` parameters are gone.
Regression test F171TrayStepRecreateTest (MainActivity, `ActivityScenario.recreate()` with My foods on top);
F170TrayStepTabSwitchTest (2) still green.

### BUG-103 After a tab switch with a step open, a meal logged elsewhere came back in Add food's tray — S3 — status: verified
Flow: F37 add food, F61 tray (shape: interruption)  ·  Build: 1.9.1 finish (fresh review 2 RR1)
Steps: Food › „+ הוסף“ (lunch) → My foods → a notification switches tab (`popUpToToday(save = true)`, e.g. open progress)
→ the usual lunch logged on Today → back to Food (its stack comes back) → Add food.
Expected: an empty tray (that lunch is not the flow's).  Actual: the lunch was in the tray — F1-57's step flag was cleared
only when Add food's own screen left composition off the stack, but with a step on top it had already left (still on
the stack), so the flag stayed on.
Fix: the flow's first step registers an `OnDestinationChangedListener` (`whenLeft`) that closes the steps on the first
destination change where Add food's entry is no longer on the stack (`holds(entry)`), then removes itself; the
dispose check stays.
Regression tests F170TrayStepTabSwitchTest (2, route level through KalilApp: no tab switch → in the tray; tab switch →
not).

### BUG-102 A damaged row's NaN calories crashed the screens that show them, and its delete — S3 — status: verified
Flow: F37–F40 add food, F64 „נמחקו לאחרונה“, My foods (shape: bad)  ·  Build: 1.9.1 finish (fresh review 2 RR3)
Steps: a damaged row (SQLite keeps ±∞; +∞ and −∞ add up to NaN — not reachable through Kalil's writers) → the meal
tray, Recently deleted, My foods, Add food's rows, Claude's progress rows… or delete that meal.
Expected: the screen opens and the number reads 0 (as home since BUG-094); the delete goes through.  Actual: ~16 ui
sites (and the tray line, and the journal summary of the delete in :core) rounded with `roundToInt()`, which throws on
NaN — the screen crashed; the delete failed inside ChangeWriter.
Fix: one `:core` `roundKcal()` (app.kalil.core.food; not finite → 0, half up, clamps beyond Int) for every shown kcal
(and grams/protein) in ui/, `MealTray.summary` and `SummaryOf`'s kcal; TodayViewModel's two private helpers merged
into it (its usual chips and drink rows now round half up like the tray, BUG-075); HomeCards' meal kcal is already an
Int. The F1-60 KDoc and F160's test KDoc corrected.
Regression tests KcalRoundingTest (3), SummaryOfTest „BUG-102 …“, F169NonFiniteShownTest (3: the tray, Recently
deleted, no bare `roundToInt()` left in ui/ outside three bounded inputs).

### BUG-101 A time-out inside the :50 state run broke the state-push chain — S4 — status: verified
Flow: F07 Claude companion, data-repo sync schedule (shape: interruption)  ·  Build: 1.9.1 finish (fresh review 2 RR4)
Steps: the :50 state run → something inside it throws a CancellationException (a time-out) while WorkManager never
stopped the worker.
Expected: the run ends and the next :50 run is armed.  Actual: any CancellationException counted as a stop, so the
next run was never armed (no state push until the app re-armed it).
Fix: `SyncWorker` re-arms unless `isStopped` (the catch that cleared `final` is gone; a retry still adds no run) —
F1-67; and a state run's error that is not a stop ends as success (F1-14's rule), since WorkManager fails the next run
chained after a failed one — F1-68. A push or pull run's error fails as before.
Regression test F114StatePushChainTest „RR4 …“ (now also expects the run SUCCEEDED).

### BUG-100 A notification's Undo could revert an older change after the clock was set far ahead once — S3 — status: verified
Flow: F64 „שינויים“, F61 change bar, notification Undo (shape: edge)  ·  Build: 1.9.1 finish (fresh review 2 RR2)
Steps: a water drink → the phone's clock set a year ahead → the drink deleted → the clock set right → the drink restored
→ a notification's Undo for that row.
Expected: the restore (the last change written) is reverted.  Actual: `latestGroupOf` / `createdBy` ordered by `at`
first, so the far-future delete won (BUG-097 dates a change after a > 60-day jump at the time now).
Fix: both queries order by insertion (`_rowid_ DESC`); query-only, schema 6 unchanged.
Regression test F138JournalClockTest „BUG-100 RR2 …“.

### BUG-099 The English weigh-in warning still said "a typo" — S4 — status: verified
Flow: F08 weight (shape: bad)  ·  Build: 1.9.1 finish (drift D191-12)
Steps: a weigh-in more than 2 kg from the trend, in English (the dialog, and the reminder's reply notification).
Expected: the same meaning as the Hebrew BUG-088 reworded („אולי ספרה התחלפה בהקלדה“, „לתקן את המספר“).
Actual: "a typo, or a real change" / "fix a typo".
Fix: en "maybe two digits swapped while typing, or a real change" / "save it, or fix the number."
Regression test CopyLintTest „BUG-099 D191-12 …“.

### BUG-098 Barcode with no usable camera: an unguarded camera launch, and a dead "Reading…" screen — S3 — status: fixed (device check I09)
Flow: F40 barcode, I09 (shape: bad)  ·  Build: 1.9.1 finish (drift D191-08)
Steps: Google's scanner fails (camera denied) → the photo way launches the camera app → none installed, or it
refuses / is cancelled.
Expected (manual-tests I09): no crash; a plain message with the ways forward.  Actual: `camera.launch` inside the
scanner's failure listener was unguarded (ActivityNotFoundException → crash); a refused or cancelled camera left the
screen on „Reading the barcode…“ with nothing to tap.
Fix: `launchPhotoScan` guards the launch (the temp file goes); a failed launch or a photo not taken shows
`barcode_camera_off` „המצלמה לא נפתחה, או שלא צולמה תמונה. אפשר לסרוק שוב, או לחזור ולהוסיף את האוכל בדרך אחרת.“ with
„סרוק שוב“ (new phase CAMERA_OFF); I09's expected result now quotes it.
Regression tests F164BarcodeNoCameraTest „BUG-098 …“ (3: the guard, en, he).

### BUG-097 One clock set far ahead dated every later change in the future — S3 — status: verified
Flow: F64 „שינויים“, F61 change bar (shape: edge)  ·  Build: 1.9.1 finish (fresh review R7)
Steps: the phone's clock set a year ahead once (a change made then) → the clock set right again → new changes.
Expected: new changes dated now.  Actual: F1-38's `at = maxOf(now, newestAt)` gave each the far-future time (and a
change made at the same millisecond as the newest tied with it).
Fix: `ChangeWriter.changeAt` — a newest group more than `JournalRetention.WAIT_MS` (60 days) ahead is not trusted (the
time now); otherwise newest + 1 ms when the clock reads at or before it.
Regression tests F138JournalClockTest „BUG-097 R7 …“ (2).

### BUG-096 A fasted, closed day no longer suggested a life mode — S4 — status: verified
Flow: F41 close the day, F15 life modes (shape: edge)  ·  Build: 1.9.1 finish (fresh review R6, drift D191-10)
Steps: a day closed as fasted with no food, a life mode suggested (e.g. a sick day) → home's next-step card.
Expected: the suggestion (it asks for no meal; F1-45 meant to hide only meal asks).  Actual: None — F1-45 dropped the
meal action before the life-mode check.
Fix: `TodayRules.nextAction(dayClosed)` keeps `SuggestLifeMode`. R6's "keep the fast-ending prompt" was not taken: home
has no fast-ending card, and both fasting heads-ups („…— זמן טוב למה שתכננת.“) invite eating, which a closed day locks
— they stay hidden (questions #11).
Regression test TodayRulesTest „BUG-096 R6 D191-10 …“; BUG-078's test now expects the suggestion (its other checks
unchanged).

### BUG-095 The widget's "not saved" notice promised a tap that opens the day with the drink — S3 — status: verified
Flow: F57 widget / tile on a closed day (shape: recovery)  ·  Build: 1.9.1 finish (fresh review R5, drift D191-03)
Steps: a calorie cup from the widget or the tile on a closed day → the notice → tap it (also after a process death).
Expected: the notice says what the tap does.  Actual: „…הקש כדי לפתוח את היום ולהוסיף אותו.“ / "Tap to open the day and
add it" — the tap is the plain open intent (no drink carried); the ask exists only while the process keeps it in
memory.
Fix: copy en + iw „…הקש כדי לפתוח את קליל, ושם תוכל לפתוח את היום ולהוסיף אותו שוב.“ / "Tap to open Kalil, then reopen
the day and add it again."; 011 spec (D-94 bullet) and copy.md describe the notice.
Regression test F121OutsideOnClosedDayTest „BUG-095 R5 …“.

### BUG-094 Home never loaded on a day whose calories add up to NaN — S3 — status: verified
Flow: F65 home budget (shape: bad)  ·  Build: 1.9.1 finish (fresh review R4)
Steps: a damaged row (SQLite keeps ±∞; +∞ and −∞ add up to NaN — not reachable through Kalil's writers, which validate
every number) → open home.
Expected: home opens (the sum reads 0, as `toInt()` did before 1.9.1).  Actual: BUG-075's `roundToInt()` throws on NaN —
the state never leaves loading.
Fix: TodayViewModel's three BUG-075 sites round through `roundKcal()` (NaN → 0, otherwise `roundToInt()`, half up as the
tray). The file's `roundToIntSafe` was not reused: it rounds half to even (306.5 → 306), unlike BUG-075.
Regression test F160NonFiniteKcalTest „BUG-094 R4 …“.

### BUG-093 Each retry of the :50 state run added another run to its chain — S3 — status: verified
Flow: F07 Claude sync (shape: interruption)  ·  Build: 1.9.1 finish (fresh review R3)
Steps: sync set up, the network down at :50 → the STATE run asks WorkManager to retry (up to 5 times).
Expected: one waiting :50 run (the retried one).  Actual: `SyncWorker`'s `finally` appended a new STATE run
(APPEND_OR_REPLACE) on every attempt, retries and cancellations included — the chain grew and its runs drifted off :50.
Fix: the next :50 run is chained only on a final outcome (success, or a state run's failure turned success); a retry or
a cancellation chains nothing; an error still re-arms.
Regression test F114StatePushChainTest „BUG-093 R3 a state run that will retry adds no second run to the chain“.

### BUG-092 A 1.8.x / 1.9.0 medication notification's Undo silently did nothing — S3 (medication) — status: verified
Flow: F48 dose notification, F51 medical tasks (shape: recovery)  ·  Build: 1.9.1 finish (fresh review R2)
Steps: a dose (or task „בוצע“) answered from a notification posted by 1.8.x / 1.9.0 (no change group in its intent) →
update to 1.9.1 → tap its „בטל“.
Expected: the answer is taken back (the old inverse, as before 1.9.1).  Actual: nothing changed — the receiver builds
`MedUndo.Rows(doses = mapOf(id to null))` without stamps (`written = {}`), so F1-17's check `stamps() != written`
always reported "changed since".
Fix: an unsealed token (no stamps) skips the F1-17 check and takes the old inverse; every token the repository makes
is sealed (PT-09 makes that one constructor).
Regression tests F117MedUndoPreconditionTest „BUG-092 R2 …“ (dose and task).

### BUG-091 Add food's tray took a meal logged on another tab — S2 — status: verified
Flow: F63 meal tray (shape: interruption)  ·  Build: 1.9.1 finish (fresh review R1)
Steps: Food › „+ הוסף“ (lunch) → the Today tab (the flow's view model stays, saved with the Food tab) → a usual chip
or a snap's review logs lunch → back on Food.
Expected: the tray lists only what this flow added.  Actual: it listed the other tab's lunch, line 2 said „נוסף“, and its
✕ deleted a meal this flow never added (any Undo offer on the shared bus reached `AddFlow.fromStep`; the tray scoped by
meal only, not by day).
Fix: `AddFlow` takes a step's log only while a step this flow opened is open (`stepOpened` from the route's method /
My foods / manual callbacks; `stepsClosed` when the entry leaves the back stack) and only on the flow's day. The meal
is not compared: a step's picker may move it, and F1-23 already scopes the tray by meal.
Regression tests F113StepAddsReachTrayTest „BUG-091 R1 …“ (3; F1-13's own test now opens its step first, as the route
does).

### BUG-090 Notifications turned back on mid-fast: the ongoing fasting notification stays away until the window opens — S3 — status: verified
Flow: F19 lock screen notifications (shape: recovery)  ·  Build: 1.9.1 finish (flow gap F19-R1)
Steps: a fast is running with POST_NOTIFICATIONS denied (or notifications off) → he turns them on in the system
settings → back in Kalil.
Expected (002 US-D6, catalog F19 R1): the ongoing notification comes back with the right remaining time.
Actual: `MainActivity.onResume` re-armed FAST_ONGOING only for its next phase edge (`FastingOngoing.nextWake`) — no
notification until the eating window opened (up to ~16 h on 16:8).
Fix: `AlarmCoordinator.recompute` tells the planners whose channels' access changed (`onNotifyAccessChanged`, outside
the lock, never on the process's first recompute); `FastingAlarms` updates the ongoing notification at once.
Regression test F19FastingLiveTest „F19_R1 notifications back on mid-fast …“ (BUG-090).

### BUG-089 Add food has no „צלם לאחר כך“ chip — S4 — status: verified (T674, 2026-12-07; fixed in 1.9.4)
Flow: T609 add flow, ux §13.1, mockup 5 (shapes: good)  ·  Build: 1.9.1 finish (Phase 5 review P5-08)
Steps: Food → „+ הוסף“ (Add food).
Expected (ux §13.1, mockup 5): a „צלם לאחר כך“ chip at the top of Add food.
Actual: no chip here (Food's meals, home and the launcher shortcut have it); with it the barcode-in-field and
„סרוק עוד“ details of D11-10 are not built either.
Fix: none in 1.9.1 — deferred with D11-10 to 1.9.2 (owner); `ops/questions.md` › v1.9.1 finish #7.
Re-check (T660, 1.9.3 code at `5b493ff`): **still open.** 1.9.2 built D11-10 as FR-W60…W63 (tray item editor, the scan
icon in the search field, „סרוק עוד“, the 2 s tint) — the chip was not among them, and no 1.9.2/1.9.3 task or test
covers it. Evidence: `add/AddFoodScreen.kt` ~:308–319 draws the Claude split row (`CaptureMethod.CLAUDE` / `PASTE`) and
the manual link only; `R.string.snap_later` / `snap_later_cd` are used only by `food/FoodMeals.kt` ~:370 (Food's meal
cards); `CaptureMethod` has no snap-later member; no test under `android/app/src/test` looks for „Snap for later“ in
Add (only `T608FoodAreaTest` and `F42SnapNowTest`, both on Food / the shortcut). 014 Amendment A-9 makes Add's „צלם“
tile the Claude camera, so 1.9.4 does not close it as planned; the fix waits on `ops/questions.md` › v1.9.4 #5 (then a
failing test first (Add food shows „צלם לאחר כך“ before typing,
one tap writes the pending photo for the flow's meal)).
Fix (T674, A-37): Add food's ways row ends with a „צלם לאחר כך“ chip (`snap_later`, TalkBack `snap_later_cd` with the
meal's name; `ADD_SNAP_LATER_TAG`) — the same D-71 capture as Food's now card (`rememberSnapNow(TodayViewModel::snapNow)`
in `AddFoodDest`), only in today's flow (another day's Add has none). Regression test: T674AddSheetTest „A-37 BUG-089
Add has the Snap for later chip …“ (red on the 1.9.3 code: no node; green) + „A-37 another day's flow has no Snap for
later“. Status: verified.

### BUG-088 „טעות הקלדה“ in the weigh-in warning and its notification — S4 — status: verified
Flow: F04 weigh-in (unusual value), Constitution IV copy (shapes: first-time)  ·  Build: 1.9.1 finish (Phase 5 review
P5-12)
Steps: Hebrew → log a weight more than 2 kg from the trend (in the app, or from the weigh-in notification).
Expected: calm, non-judging copy — 011's list bans „אופס“, „טעות“, „בטעות“, „שים לב“.
Actual: weight_unusual „… — טעות הקלדה, או שינוי אמיתי …“ and weigh_unusual_text „… או לתקן טעות הקלדה.“ — the T613
lint checked only 011's key prefixes.
Fix: CopyLintTest „BUG-088 P5-12 no oops, mistake or careful in any Hebrew string“ checks every values-iw key (a word
with a one-letter prefix counts; „ישים לב“ = "will notice" doesn't) — red before on exactly these two keys. Copy:
„… — אולי ספרה התחלפה בהקלדה, או שינוי אמיתי (ארוחה מלוחה, טיסה)? שמור אם זה נכון.“ and „לחץ כדי לבדוק בקליל —
לשמור, או לתקן את המספר.“ (English unchanged: "a typo … fix a typo"). No doc quoted them; goldens unchanged.

### BUG-087 The hero ring: „1,130 / 1,950 kcal“ touching the stroke at 200 %; the over-target caption ~8 sp — S4 — status: verified
Flow: F65 home hero, US-D over target, 200 % pass (shapes: edge)  ·  Build: 1.9.1 finish (Phase 5 review P5-10)
Steps: home at 200 % text; home on a day over target at 100 %.
Expected: the fraction stays inside the ring with a margin; „over target — tomorrow we keep going“ reads at body size.
Actual: at 200 % the fraction's ends touched the stroke where the ring curves in; over target the two-line caption
auto-shrank to ~8 sp to fit „over target — tomorrow we keep going“ + the fraction in two lines.
Fix: KalilRing's hero caption may take three lines (it wraps before it shrinks) and keeps an 8 dp margin more at
≥ 1.5× text; other rings unchanged. Verified by goldens (the ring's text is under clearAndSetSemantics — TalkBack reads
one sentence — so no text-layout test reaches it): today_over_*_100pct and the 200 % home goldens re-recorded.

### BUG-086 Food's list end under the FAB (P5-09) — S4 — status: not reproduced (guard test added)
Flow: T608 Food area, FR-H05 FAB (shapes: edge)  ·  Build: 1.9.1 finish (Phase 5 review P5-09)
Steps: Food → scroll to the end (100 % and 200 % text).
Expected: the last control („סגור את היום“) sits above the FAB.
Actual: not reproduced. The reviewer read the LazyColumn's `contentPadding(bottom = 16.dp)` (FoodDayScreen.kt:257),
but the FAB shows exactly when the day footer does (`!ahead && !locked`), and the footer carries `bottom = 96.dp`
(DayFooter); a selection's bars pad the list themselves.
Fix: none; guard test P509FoodFabClearanceTest (100 % and 200 %: scrolled to the end, „Close the day“'s bottom ≤ the
FAB's top) — mutation-checked: with the footer's 96 dp cut to 16 dp the 200 % case fails.

### BUG-085 A signed kg in Hebrew could read „0.4- ק״ג“ — S3 — status: fixed (device check in manual-tests)
Flow: F04 weight/progress, home Weight card, weekly review, he pass (shapes: edge)  ·  Build: 1.9.1 finish (Phase 5
review P5-06)
Steps: Hebrew → Progress › „משקל“ (7-day change), home's Weight card, the weekly review.
Expected: the minus stays left of the number: „-0.4 ק״ג“.
Actual: the reviewer read „0.4- ק״ג“ in progress_light_he_200pct. The value relied on one LRI…PDI isolate only; a
renderer without isolate support resolves the sign by the RTL paragraph (UAX #9 N1/N2) and moves it after the digits.
(The Robolectric golden itself draws „-0.4“ left of the digits; a device check is listed.)
Fix: `signedRun`/`signedLtr` (Format.kt): an LRM before the sign, inside the isolate — even without isolates the
digits and the sign resolve to L (W7). Used by `signedKg` (Progress tiles, Story), home's Weight card trend and the
weekly review trend. Regression test SignedKgRtlTest „BUG-085 P5-06 a signed kg in Hebrew …“ (exact string
„⁦‎-0.4⁩ ק״ג“) — red before, green after; N-11's assertion now names the LRM form. Goldens unchanged.

### BUG-084 „שינויים“ at 200 % text: a row's sentence six lines beside its button; screens without goldens — S3 — status: verified
Flow: F62 changes sheet, F61 bar docked, T610 Weight area, DR-04 Recently deleted, 200 % pass (shapes: edge)  ·  Build:
1.9.1 finish (Phase 5 review P5-07)
Steps: font size 200 %, Hebrew → open „שינויים“ with an edited meal.
Expected: „עודכן: Rice · 260 קק״ל (היה 180)“ reads in a line or two; its „החזר ל-180 קק״ל“ stays a 48 dp button.
Actual: the button sat beside the sentence and squeezed it to six lines. The sheet, the Weight area, Recently deleted
and the bar docked above the tabs had no goldens, so nothing would have caught it.
Fix: at ≥ 1.5× text a row stacks — time + sentence full width, its button under it at the end; the filter chips are a
FlowRow (they fitted, now they can wrap). New goldens: changes_sheet (8), changes_sheet_deleted (4, light),
recently_deleted (8), area_weight (8), change_bar_docked (8; the app's bottomBar: bar, then the tabs, over Food and its
FAB). The Weight area golden showed the weigh-in days in English under Hebrew (the JVM default locale lags the
captureMatrix qualifier; on a device AppCompat moves it) — WeighInRow now formats with Kalil's configuration locale like
formatDay. Regression test P507ChangesLargeTextTest „BUG-084 P5-07 at 200 percent Hebrew a row's sentence …“ — red
before (6 lines), green after.

### BUG-083 The history calendar's legend at 200 % text: „Planned“ a letter per line — S3 — status: verified
Flow: T416 history calendar (Food's 📅), 200 % pass (shapes: edge)  ·  Build: 1.9.1 finish (Phase 5 review P5-05)
Steps: font size 200 % → Food → 📅.
Expected: the legend's three words wrap as whole words.
Actual: one Row held „Complete day“, „Some logging“ and „Planned“; the last got a letter per line (7 lines).
Fix: the legend is a FlowRow (8 dp between lines); 100 % unchanged. Regression test P5LargeTextLayoutTest „BUG-083
P5-05 the calendar legend wraps whole words at 200 percent“ — red before (7 lines), green after.

### BUG-082 „שינויים“: TalkBack read a bare „הסר“ / „החזר“ / „פתח“ on each row — S4 — status: verified
Flow: F62 changes sheet, Q02 TalkBack pass (shapes: first-time)  ·  Build: 1.9.1 finish (Phase 5 review P5-11)
Steps: TalkBack on → open „שינויים“ → swipe to a row's button.
Expected: the button says what it acts on (P8: every action named).
Actual: „Remove“, „Restore“, „Back to 180 kcal“, „Open“ — with five rows, five identical „Remove“ buttons.
Fix: each row button's content description is „<label> — <the row's sentence>“ (new string changes_row_action_cd in
both languages); the visible label is unchanged. Regression test ChangesSheetUiTest „BUG-082 P5-11 each row's Remove
names its subject for TalkBack …“ — red before, green after. Goldens unchanged.

### BUG-081 Food's rows at 200 % text: names a word per line, „520kcal“, a 4–5-line not-logged line — S3 — status: verified
Flow: F63/T608 Food area, 200 % pass (shapes: edge)  ·  Build: 1.9.1 finish (Phase 5 review P5-03)
Steps: font size 200 % → Food.
Expected: an item's name reads in a line or two; „520 kcal“ keeps its space; „Not logged — …“ reads as a sentence.
Actual: the 48 dp icon tile and the kcal column beside the name squeezed it to a word per line; the unit sat 2 dp from
the number; the not-logged line shared its row with „Snap in Claude“ and took 4–5 lines.
Fix: EntryRow at ≥ 1.5× text drops the plain icon tile (a real photo stays) and puts the kcal under the name with
4 dp before the unit; MealSlotSection puts the not-logged button under its line; 100 % unchanged. Regression test
P5LargeTextLayoutTest „BUG-081 P5-03 Food's rows keep their words at 200 percent …“ — red before (name 3 lines; the
line alone red too), green after.

### BUG-080 Home's area cards at 200 % text: „Movem/ent“, a pill squeezing the title — S3 — status: verified
Flow: F65 home area cards (FR-H02), D-94 closed pill, 200 % pass (shapes: edge)  ·  Build: 1.9.1 finish (Phase 5 review
P5-02)
Steps: font size 200 % → home → look at the area cards (worst on a closed day: „Day closed ✓ · Reopen“).
Expected: the card's title and summary read as words; the pill stays a 48 dp button.
Actual: the one-line pill had no width cap and took most of the row; the title broke mid-word („Movem/ent“).
Fix: AreaCard stacks at ≥ 1.5× text (STACK_FONT_SCALE, as Bento/Progress): text full width, the pill under it at the
end (it may wrap); 100 % unchanged. Regression test P5LargeTextLayoutTest „BUG-080 P5-02 an area card's text keeps the
card's width …“ — red before (164 dp of 411), green after. New goldens home_closed_*_200pct.

### BUG-079 Home's header at 200 % text: „Good afternoo/n“ and a three-line week chip — S3 — status: verified
Flow: F65 home, cross-cutting 200 % pass (shapes: edge)  ·  Build: 1.9.1 finish (Phase 5 review P5-01)
Steps: font size 200 % → open home.
Expected: the greeting reads whole words; „This week: 3 of 3“ on one line.
Actual: the greeting and the chips shared the narrow column between ‹ › and rings ⚙ avatar: the greeting broke mid-word
over three lines, the week chip took three lines.
Fix: at ≥ 1.5× text (STACK_FONT_SCALE) the greeting gets its own full-width row (LineBreak.Heading) and the day chips
(„Tomorrow · planned“, the week chip) and the life-mode chip a full-width row under the header; 100 % unchanged.
Regression test P5LargeTextLayoutTest „BUG-079 P5-01 home's greeting keeps one line at 200 percent“ — red before (3
lines), green after. 200 % goldens of home re-recorded.

### BUG-078 A closed day's home still asked „Log Lunch“ — S3 — status: verified
Flow: F41/F44 close the day, F65 home next step, D-94 (shapes: edge)  ·  Build: 1.9.1 finish (Phase 5 review P5-04)
Steps: close today (any state) while a meal window is open or missed → look at home's next-step card.
Expected: a closed day's food is locked (D-94), so the card asks for no meal; water (open, D-94) or a Claude note may
still show; „פתח מחדש“ brings the meal ask back.
Actual: „Lunch — log it when you're ready · Log Lunch“: `TodayRules.nextAction` had no notion of a closed day.
Fix: `nextAction(…, dayClosed)` skips the meal asks (first meal, now, missed, life-mode offer) and the fast/cut-off
heads-up; TodayViewModel passes `dayClosed = state != null`. Regression tests TodayRulesTest „BUG-078 P5-04 a closed
day (D-94) asks for no meal …“ (:core, red before) and F41CloseDaySheetTest „BUG-078 P5-04 D-94 a closed day - home's
next step asks for no meal, Reopen brings it back“ (red before: SnapFirstMeal). Goldens home_closed_*_100pct
re-recorded (their sample had the meal ask).

### BUG-077 A copy into another day read „Copied 2 items to 8.11 · from 8.11“ — S4 — status: verified
Flow: F24 selection, F61/F62 changes, J15 (shapes: mixed)  ·  Build: 1.9.1 finish (Phase 3a journey J15)
Steps: Food → hold a meal, pick another → Copy → Tomorrow on, Today off → Same meal → the bar / „שינויים“.
Expected: the sentence names the target day once: „Copied 2 items to 8.11“.
Actual: „… to 8.11 · from 8.11“ — a copy's rows only know the day they landed on (`day` = `toDay`), and the
"another day" words (D11-02) were added on top.
Fix: `ChangeSentence.of` adds no day words to a copy whose summary day is its target day (the sentence already names
it); its Undo still says „· from 8.11“. Regression test ChangeSentenceTest „BUG-077 a copy into another day names it
once …“ — red before, green after.

### BUG-076 A move from ⋮ or selection read „Moved  to Dinner“ — no names, no count — S3 — status: verified
Flow: F24 selection, T404 ⋮ Move, F61 bar, F62 changes, J15 (shapes: good, mixed)  ·  Build: 1.9.1 finish (Phase 3a
journey J15)
Steps: Food → hold Apple, tap Bread → Move → Dinner → read the bar and „שינויים“.
Expected: „Moved 2 items to Dinner“ (one item: „Moved Apple to Dinner“), like data-model §2.
Actual: „Moved  to Dinner“ (two spaces): a move writes the meals as ROW and their items as TOUCH (only `updatedAt`),
and `SummaryOf.food` named a group only from ROW items — none, so no names and a count of 1.
Fix: a MOVE with no changed items is named and counted from its touched items. Regression tests SummaryOfTest
„BUG-076 a move of two meals names their items …“ (:core, red before) and T608FoodAreaTest „J15 …“ („Moved 2 items to
Dinner“). Groups journaled before the fix keep their stored sentence.

### BUG-075 Home and Food showed one calorie less than the meal tray (307 vs 308) — S4 — status: verified
Flow: F63 meal tray, F65 home budget, J4 lunch from three sources (shapes: mixed)  ·  Build: 1.9.1 finish (Phase 3a
journey J4)
Steps: Add food for lunch → two searched foods + quick calories + a barcode product whose kcal ends in .5 (307.5 in all)
→ „סיום“ → look at home's Food card and Food's day total.
Expected: one number everywhere — the tray, the edit sheet and History round (308).
Actual: the tray said „308 kcal“, home and Food „307“: Today cut the fraction (`toInt`) while the tray rounded.
Fix: TodayViewModel rounds (`roundToInt`) the day's eaten total, the meal totals and each row, like `MealTray.summary`.
Regression test F65HomeBudgetTest „J4 F63_U1 BUG-075 lunch - search x2, quick kcal, a barcode …“ — red before
(home 307), green after; screenshot goldens unchanged.

### BUG-074 The change bar kept yesterday's sentence on screen with Kalil left open across 04:00 — S4 — status: verified
Flow: F61 change bar, J19 day rollover (shapes: edge, interruption)  ·  Build: 1.9.1 finish (Phase 3a journey J19)
Steps: home open in the evening → log a snack (the bar: „נוסף: …“) → leave the screen on, Kalil in front, past 04:00.
Expected: a new logical day hides the bar (ux §6.3 „new logical day ──▶ HIDDEN“), like a ✕.
Actual: home moved to the new day (its minute tick), but the bar still read yesterday's „נוסף: …“ with „בטל“ and
„שינויים (1)“ until the next change, a tap or a resume — nothing re-read the day. F1-10 had made its Undo safe (it
hides instead of reverting yesterday's change), not gone.
Fix: while the bar's host is resumed it ticks once a minute (`ChangeBarViewModel.dayTicks`, off the main thread) and
calls `refreshDay()`; the day flow only emits when the day really changed. Regression test F65HomeBudgetTest „J19
BUG-074 04-00 with home open …“ — red before (the bar's „Biscuit“ stayed 10 s after the day moved), green after.

### BUG-073 Day-lock polish: a silent „פתח והוסף“, a lost „בטל“ line, a question without its day — S3 — status: verified
Flow: F63 meal tray, T612a closed day (D-94) (shapes: interruption, recovery, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunts
H2-8, H2-9)
Steps: (a) a closed day → „צלם ארוחה“ → the question → leave that screen (back) → „פתח והוסף“; (b) Add food → "+" a
food → close the day (another surface) → tray line 2 „בטל“ → „ביטול“; (c) Claude or a notification adds to Friday
(closed) while he is on Saturday.
Expected: (a) the day opens and he hears that nothing was added; (b) line 2 and its „בטל“ stay until the undo lands
(after „פתח והוסף“); (c) the question says which day.
Actual: (a) the day reopened and nothing happened, without a word; (b) line 2 was gone at the tap — „ביטול“ lost the
undo; (c) „היום סגור. לפתוח ולהוסיף?“ — reads as „today is closed“.
Fix: a keyed in-app ask with no screen showing fails into the „didn't save“ line; „בטל“ keeps line 2 until the revert
ran (one revert per double tap; a closed day asks through `instead`, line 2 goes when it lands); the question is
„<weekday · d.M> סגור. לפתוח אותו ולהוסיף?“. Not a bug: a queued ask stays until answered, however old (D-94: never lost,
never saved silently) — named by day now; one whose day was reopened meanwhile writes once and journals no second
reopen (test d). DayLockAsks KDoc no longer claims a write's ask "holds only data". Regression test
F137DayLockPolishTest — red before, green after.

### BUG-072 Home polish: dialogs closed on rotation, tip 2 pointed at „this card“, a stale History opened today — S4 — status: verified
Flow: F60 home, F65 navigation, T416 History (shapes: interruption, first-time, edge)  ·  Build: 1.9.0 (finish-1.9.1
hunts H4-9, H4-10, H4-13)
Steps: (a) home → tap the rings (or a weigh-in, the weight dialog, the break-fast question) → rotate; (b) the first
tips → tip 2; (c) Food 📅 › the day list open past 04:00 → tap yesterday.
Expected: (a) the dialog stays; (b) the tip says where the card is (tips show in place, no arrows); (c) yesterday opens.
Actual: (a) the dialog closed; (b) „This card always shows…“ — the tip is itself a card, and „always“ isn't so on
other days; (c) home showed today.
Fix: those dialogs are saveable; tip 2 reads „The card below shows…“ / „הכרטיס למטה מראה…“; History picks against the
clock's day now. Regression test F136HomePolishTest — red before, green after.

### BUG-071 Food entry polish: field vs results after a process death, a lost Undo line, "1,200" as 1.2, a double „מחק“ — S4 — status: verified
Flow: F63 Add food, F04 manual, F05 edit sheet (shapes: interruption, recovery, bad, edge)  ·  Build: 1.9.0 (finish-1.9.1
hunts H3-4, H3-6, H3-10)
Steps: (a) Add food → "+" a food → type "Ric" → the phone kills Kalil → back; (b) quick calories → tray „שמור לאוכל
שלי“ → Cancel; (c) English, manual entry, calories "1,200"; (d) edit a meal → tap „מחק“ twice quickly.
Expected: (a) the field shows what the results are for; (b) line 2 and its Undo stay until the food is saved;
(c) 1,200 kcal; (d) one delete, one Undo.
Actual: (a) an empty field over "Ric" results; (b) line 2 was gone as the dialog opened; (c) 1.2 kcal was saved;
(d) two Undo offers for one delete.
Fix: the log counter survives with the query; line 2 clears on Save; a comma in the thousands shape groups thousands
in every food field ("12,5" is still 12.5); the delete runs once. Regression test F135FoodEntryPolishTest — red before,
green after.

### BUG-070 Gradle built the public app signed with the debug key when asked — S4 — status: verified
Flow: release path D-92 (shapes: bad)  ·  Build: 1.9.0 (finish-1.9.1 hunt H6-3)
Steps: `KALIL_CHANNEL=release ./gradlew :app:assembleRelease -Pkalil.allowDebugSignedRelease=true`, or the signing
secrets set to the committed alpha keystore.
Expected (D-92, defense in depth): app.kalil is never built with the public debug key (release.yml's apksigner step
is the last line; Gradle is the first).
Actual: the build went ahead; only release.yml's check would have stopped the publish.
Fix: `preReleaseBuild` reads the cert it will sign with and refuses the debug cert for `KALIL_CHANNEL=release`; beta
and the local smoke release are unchanged. Regression test F139SigningGuardTest (buildSrc) — red before, green after.

### BUG-069 A clock set far ahead let the daily prune wipe the change journal; a clock set back misordered it — S4 — status: verified
Flow: F62 „שינויים“ retention (shapes: edge, interruption)  ·  Build: 1.9.0 (finish-1.9.1 hunts H5-5, H1-11)
Steps: a few changes → the phone's clock jumps a year ahead (or is set back two hours, then a change).
Expected (FR-H45, P14): the 30-day window keeps his changes; the newest change is the one he just made.
Actual: the next daily prune deleted every group; after a clock set back, the new change sorted behind the older
one (the bar and a notification's Undo picked the older).
Fix: `at` never goes behind the newest group; the prune waits while the clock is more than 60 days past the newest
change. Regression test F138JournalClockTest — red before, green after.

### BUG-068 An undo that changed nothing reported „undone“ — S4 — status: verified
Flow: F61 „שינויים“ undo (shapes: mixed, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-8)
Steps: close-the-day › skip lunch → unskip lunch → „שינויים“ › undo the skip.
Expected (FR-H41): the change is no longer as it left it → „נערך אחרי זה“, nothing written.
Actual: the undo „succeeded“ with nothing journaled (only a new stamp); the skip kept its „בטל“, which did the same
again.
Fix: a revert that leaves every row as it was rolls back and answers „changed since“. Regression test
F134NoOpUndoTest — red before, green after.

### BUG-067 Undoing the close of a day with no earlier row wrote TEXT 'false' into `markedComplete` — S4 — status: verified
Flow: F61 „שינויים“ undo × F41 close the day (shapes: recovery, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-6)
Steps: a day with no day row → close it → „שינויים“ › undo.
Expected: the day row back to „no state“, `markedComplete` the INTEGER 0 (schema 6).
Actual: the column held the TEXT 'false' (Room read it as false; SQL `markedComplete = 0` would miss it).
Fix: the revert writes a JSON boolean as 1/0. Regression test F133DayStatusRevertTypeTest — red before, green after.

### BUG-066 After a process death the next "+" in Add food was dropped; a double „סיום“ landed on Today — S3 — status: verified
Flow: F63 Add food stays open (shapes: interruption, recovery, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunts H3-7, H3-8)
Steps: Add food → "+" Apple → the process is killed before the next id was saved → back in → "+" Rice. Or: Add food
from Food → tap ✕ „סיום“ twice quickly.
Expected: Rice is logged and in the tray; „סיום“ returns to Food once.
Actual: Rice met Apple's id („already saved“) — nothing logged, no tray line, no message; the second „סיום“ popped
Food as well and landed on Today.
Fix: an „already saved“ "+" gets a new id and is written; „סיום“ / Back act only while Add food is in front.
Regression tests F132AlreadySavedNextTapTest, F132DoubleDoneTest — red before, green after.

### BUG-065 The restore safety copies counted toward the Auto Backup quota — S3 — status: verified
Flow: F03 backup / restore × Android Auto Backup (shapes: edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H6-4)
Steps: a few Replace restores (each keeps `files/restore-safety/kalil-before-restore-….json`, a full backup).
Expected (010 A-25, S-3): the copies stay on the phone and in the backup folder, outside Auto Backup.
Actual: they were in the cloud backup and device transfer; past 25 MB Android stops the app's cloud backup silently.
Fix: `restore-safety/` excluded in both rule files. (Pruning to the newest 3: not done — the contract keeps every
copy; ops/questions.md.) Regression test F131RestoreSafetyAutoBackupTest — red before, green after.

### BUG-064 The retired `publish_release.py` still published a beta as Latest — S3 — status: verified
Flow: release path D-92 (shapes: bad)  ·  Build: 1.9.0 (finish-1.9.1 hunt H6-2)
Steps: `python3 android/scripts/publish_release.py --version … --run … --sha …` with a token.
Expected (D-92): only Actions › release publishes `app.kalil`; the old local path refuses.
Actual: the script called the API and would create `beta-…` with `make_latest: true`, taking Latest from the signed
public app.
Fix: the script refuses (exit 3, „retired (D-92)“), no network call. Regression test F130PublishScriptRetiredTest —
red before, green after.

### BUG-063 Undoing a Health Connect weight update came back on the next sync — S3 — status: verified
Flow: F09 Health Connect weights × F61 „שינויים“ undo (shapes: recovery)  ·  Build: 1.9.0 (finish-1.9.1 hunt H5-3)
Steps: the scale writes 80.0, then 79.5 the same day (Kalil's sync updates the day) → „שינויים“ › undo that sync.
Expected (P14): the day stays 80.0; only a newer weigh-in changes it again.
Actual: the next sync read the same 79.5 record and wrote it again; the Undo did not hold.
Fix: a day whose row changed in Kalil after Health Connect last changed the record is left as it is. Regression test
F129HealthUpdateUndoTest — red before, green after.

### BUG-062 A micro-workout's Done / Skip from the notification was not once per firing — S3 — status: verified
Flow: F10 micro-workouts from the notification (shapes: interruption, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H5-2)
Steps: a micro prompt → tap „בוצע“ twice quickly (or the system delivers the broadcast again; or „בוצע“ then „דלג“).
Expected: one row for that prompt (as water's +250, NEW-13).
Actual: each tap wrote a row — two „בוצע“, or a „בוצע“ and a „דלג“; the tally counted twice.
Fix: each prompt carries its firing id; the row id is derived from it and written only when absent. Regression test
F128MicroOncePerFiringTest — red before, green after.

### BUG-061 On a closed earlier day, home's „Add a meal to this day“ skipped the closed-day question — S3 — status: verified
Flow: F04 past days × D-94 closed day (shapes: bad, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H4-6)
Steps: home ‹ to yesterday (closed) → „הוסף ארוחה ליום הזה“.
Expected (ux §2.3, D-94): the same „היום סגור. לפתוח ולהוסיף?“ as the Food card's „+ הוסף“.
Actual: manual entry opened straight away; its Save then met the lock.
Fix: the past-day card opens manual entry for that day through home's gated capture (asks first on a closed day).
Regression test F127PastDayCardAskTest — red before, green after.

### BUG-060 Two quick taps on a home area card or ⚙ opened the screen twice — S3 — status: verified
Flow: F60 home area cards, F65 navigation (shapes: interruption, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H4-4)
Steps: home → tap the Water card (or ⚙) twice quickly.
Expected: the area opens once; one Back returns home.
Actual: the screen was pushed twice; the first Back showed the same screen again.
Fix: home opens a screen only while it is in front (`ifFront`, RESUMED) — the second tap during the transition opens
nothing. Regression test F126DoubleTapNavTest — red before, green after.

### BUG-059 Create from the label on a closed day: a second Save clashed with its own product — S3 — status: verified
Flow: T413 create from the label × D-94 closed day (shapes: bad, recovery)  ·  Build: 1.9.0 (finish-1.9.1 hunt H3-9)
Steps: close today → scan a miss → „צור מהתווית“ → fill → Save → „היום סגור. לפתוח ולהוסיף?“ › „לא עכשיו“ → open the
day → Save again.
Expected: the product he just saved is logged once; no second row.
Actual: „השם כבר קיים“ for the product this form had saved; „שמור כחדש“ made „Bar (2)“.
Fix: the form keeps the saved row's id (saved state); a second Save updates and logs that row. Regression test
F125LabelClosedDayTest — red before, green after.

### BUG-058 One item could go far above the per-item caps (amount step, barcode, manual macros) — S3 — status: verified
Flow: F04 manual, T407 amount step, F40 barcode (shapes: bad, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H3-5)
Steps: My foods / Add food › a 700 kcal food › 40 servings › Log; or a scanned product 500 kcal/100 g › 2000 g ›
Log; or manual entry › protein 5000 › Save.
Expected (FR-L53, NutritionValidator): one item ≤ 2,500 kcal and ≤ 1,000 g of each macro; the field says the limit.
Actual: 28,000 kcal / 10,000 kcal items were logged; 5,000 g of protein was saved.
Fix: the amount step and the barcode refuse an amount above the caps (Log off, „Calories for this food, between 0 and
2,500“); manual macros are checked against 1,000 g („Protein, carbs and fat: up to 1,000 g each“). Regression test
F124ItemCapTest — red before, green after.
F1-24b (Batch D): the meal's edit sheet and My foods' parts (meal / recipe) follow the same 1,000 g rule and message.
Regression test F124bMacroCapTest — red before, green after.

### BUG-057 Changing the meal mid-flow left the tray on the first meal — S3 — status: verified
Flow: F63 Add food stays open, the meal tray (shapes: mixed, edge)  ·  Build: 1.9.0
(finish-1.9.1 hunt H3-3)
Steps: Add food „לצהריים“ → "+" Apple → change the meal picker to „לארוחת ערב“ → "+" Rice.
Expected (ux §13.1 „changing it re-scopes the flow“, §13.4): the tray speaks for dinner — „ערב: נוסף 1 · 130“, its
items, its ✓/×N marks and „בערב עכשיו 130“; the lunch add stays saved and is back when lunch is picked again.
Actual: the tray kept the lunch items and ✓ marks, then counted both meals under the newest one's name
(„ערב: נוספו 2 · 182“).
Fix: `AddFlow` takes the picked meal and shows only its entries (line, items, marks, total); line 2 for another meal's
change waits for that meal. Regression test F123TraySlotScopeTest — red before, green after.

### BUG-056 The evening check's actions after 04:00 acted on the new day; „כמו אתמול“ copied the wrong day — S3 — status: verified
Flow: F41 close the day notification, F35 repeat yesterday (shapes: edge, interruption)  ·  Build: 1.9.0
(finish-1.9.1 hunt H2-7, H5-4)
Steps: 21:00 „לסגור את היום?“ → tap „לא אכלתי“ / „בערך: רגילה“ / the known meal the next morning. Or: Add food open
over 04:00 → „כמו אתמול“.
Expected: the evening's question answers the evening's day; „כמו אתמול“ copies what it showed onto the day it showed.
Actual: the actions read the day at the tap — the new day (nothing open yet, so nothing happened, or the wrong day was
marked); „כמו אתמול“ copied the day before yesterday onto yesterday.
Fix: each close-day action carries `EXTRA_DAY` (the notification's day; `CloseDayPlanner.handle`); „כמו אתמול“ reads
the row again at the tap and copies nothing when the day changed. Regression tests F122CloseDayActionDayTest,
F122RepeatYesterdayDayTest — red before, green after.

### BUG-055 Claude's Accept from the notification / a calorie cup from the widget on a closed day left only an in-memory question — S3 — status: verified
Flow: F07 Claude notification, T414e widget/tile cup × D-94 closed day (shapes: interruption, recovery)  ·  Build: 1.9.0
(finish-1.9.1 hunt H2-6)
Steps: close the day → a Claude correction's „אשר“ on the notification; or a „קפה עם חלב“ cup on the widget / tile.
Expected: nothing written, and a question that outlives the process (the notification keeps its question, D-94).
Actual: Accept cancelled the notification before the write was refused — the question lived only in memory (gone
with the process); the widget/tile cup showed nothing at all.
Fix: Accept keeps the notification when the day is closed (`acceptFromNotification`); the widget/tile cup posts
„היום סגור, אז המשקה לא נשמר. הקש כדי לפתוח את היום ולהוסיף אותו.“ (opens Kalil, `ReminderScheduler.drinkNotSaved`).
Regression test F121OutsideOnClosedDayTest — red before, green after.

### BUG-054 After „פתח והוסף“ the edit sheet, manual form, label form and move/copy never learned the save — S3 — status: verified
Flow: D-94 closed day × F05 edit, F04 manual, T413 label form, T404 move/copy (shapes: bad, recovery)  ·  Build: 1.9.0
(finish-1.9.1 hunt H2-5)
Steps: a closed day → edit a meal and Save (or manual entry › Save, create from the label › Save, copy a meal onto it)
→ „היום סגור. לפתוח ולהוסיף?“ › „פתח והוסף“.
Expected: the save lands and the screen closes with its Undo (or shows „the meal changed“).
Actual: the writer's plain re-run saved, but the screen never knew — it stayed open as if nothing was saved, no Undo
was offered, and a second Save met its own write („the meal changed“, a second entry or a name clash).
Fix: each catches DayClosedException and asks with its own continuation (`DayLockAsks.instead`), as Add food and the
review do. Regression test F120RerunResultTest — red before, green after.

### BUG-053 A rotation dropped the „היום סגור“ question asked in the app — S3 — status: verified
Flow: D-94 closed day × F42 „צלם ארוחה“ / Add food (shapes: interruption)  ·  Build: 1.9.0 (finish-1.9.1 hunt H2-4)
Steps: close today → „צלם ארוחה“ (or a food capture on the closed day) → „היום סגור. לפתוח ולהוסיף?“ → rotate.
Expected: the question stays; „פתח והוסף“ reopens the day and opens the camera / the screen.
Actual: the question vanished (the in-app ask held the old screen's navigation and was dropped with it); he had to
tap again.
Fix: in-app asks are keyed by what was tapped (`DayLockViewModel.ask(day, kind, key)`); the screen showing binds the
kind (`rememberDayLockAsk`, `rememberDayCapture`) and runs it once answered; keyed asks survive `dropInApp`.
Regression test F119DayLockAskRotationTest — red before, green after.

### BUG-052 The Claude round did not start on a day closed as partial — S3 — status: verified
Flow: F42 Claude round × D-94 closed day (shapes: edge, mixed)  ·  Build: 1.9.0 (finish-1.9.1 hunt H2-3)
Steps: „צלם לאחר כך“ at lunch → close the day („חלקי“) → yesterday card / close-day sheet › „שלח ל-Claude“.
Expected: the round starts (its refs are bookkeeping, 011 review R16); only Claude's answer, when confirmed, asks
„היום סגור“. Actual: writing the round's `claudeRef` stamps counted as food on a closed day — the round failed and a
„היום סגור. לפתוח ולהוסיף?“ question appeared for a stamp.
Fix: `DayLock.lockedDay` skips TOUCH rows (bookkeeping only). Regression test F118RoundOnClosedDayTest — red before,
green after.

### BUG-051 The medication snackbar's „בטל“ erased a later edit — S3 — status: verified
Flow: F47 dose log, F46 medication edit (shapes: mixed, interruption)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-9)
Steps: Today's medication card › „נלקח“ (snackbar with „בטל“) → edit the dose (a note, the time) → „בטל“ on the
snackbar still showing. Or: edit a medication → edit it again → „בטל“ of the first.
Expected: P9 + FR-H41 — an Undo puts back only its own write; a row changed since is kept.
Actual: the Undo put the old rows back unconditionally — the dose (with his note) became a tombstone; the second
medication edit was overwritten by the first one's „before“.
Fix: `MedUndo.Rows.written` keeps each row's stamp as the write left it; `MedicationRepository.undo` writes nothing
when a row changed since. Regression test F117MedUndoPreconditionTest — red before, green after.

### BUG-050 „שינויים“ offered a verb that could not work after undo → redo — S3 — status: verified
Flow: F64 „שינויים“ (shapes: mixed, recovery)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-7)
Steps: log a meal → „בטל“ → „הוסף שוב“ → „בטל“ → open „שינויים“ (or: delete a meal → „בטל“ → „מחק שוב“).
Expected: one working verb for the change (ux §13.7).
Actual: an older link of the chain also offered its verb; it compared the meal's `deletedAt` stamp that the later
links had rewritten, so the tap said „נערך אחרי זה“ and wrote nothing.
Fix: `ChangeGroups.sheet` — a group that was reverted at all carries no verb; the chain's newest link does.
Regression test F116SheetChainActionTest — red before, green after.

### BUG-049 Undo of a My foods edit edited again since „worked“ but changed nothing — S3 — status: verified
Flow: F25 My foods × F64 „שינויים“ (shapes: mixed, recovery)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-4)
Steps: My foods › rename „אורז“ → „אורז מלא“ → rename again → „שינויים“ › the first rename › „בטל“.
Expected: „נערך אחרי זה“ (FR-H41: reversed only while unchanged since); nothing written.
Actual: library rows (DELTA) were never refused: the revert wrote only a new stamp, was journaled as a REVERT and the
sheet showed the first rename as undone while the name stayed.
Fix: `Revert.plan` — a group of library rows only (a My foods edit) needs every definition field it changed to be
as it left it (use counts and the remembered amount stay an inverse, a log's side effect unchanged). Regression tests
F115DeltaPreconditionTest (:core), F115MyFoodsUndoTest — red before, green after.

### BUG-048 The hourly :50 state push cancelled itself — S2 — status: verified
Flow: F07 Claude companion sync (shapes: good, recovery)  ·  Build: 1.9.0 (finish-1.9.1 hunt H5-1)
Steps: Claude sync set up → wait for :50.
Expected: `state/now.json` is pushed (and pulled after) every hour at :50; the next :50 run waits.
Actual: the run re-armed the next one first with REPLACE on its own unique name, which cancelled and deleted the
running run — the hourly state never reached the data repo (Claude's hourly review read a stale state).
Fix: the next :50 run is chained after this one (APPEND_OR_REPLACE, in a `finally`); a STATE run out of retries
ends SUCCEEDED so the chain lives. Regression test F114StatePushChainTest — red before, green after.

### BUG-047 Items saved on a step of Add food never reached the meal tray — S2 — status: verified
Flow: F63 add flow + meal tray (shapes: good, mixed)  ·  Build: 1.9.0 (finish-1.9.1 hunt H3-2)
Steps: Add food › My foods (or manual entry, barcode, create from the label, a review) › save → back in Add food.
Expected: the item is in the tray („צהריים: 1 פריט · …“ with „בטל“) — ux §9. Actual: saved, but the tray did not
show it (only the search's own "+" logs were counted), so the tray's count and total were short.
Fix: Add food takes the logs its steps offer while the flow is open into the tray (`AddFlow.fromStep`, never twice).
Regression test F113StepAddsReachTrayTest — red before, green after.

### BUG-046 My foods and „צור מהתווית“ logged onto today from an earlier day's Add food — S2 — status: verified
Flow: F25 My foods, F06 barcode miss, T408 earlier day (shapes: mixed, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H3-1)
Steps: Today › ‹ (an earlier day) › Add food › My foods › a food › Log; or › barcode › not found › create from the label
› Save.
Expected: the food lands on the earlier day (T408: every way of logging keeps the day). Actual: it landed on today.
Fix: `MyFoodsDest` and `MyFoodEditDest` carry `day`; Add food / the barcode miss pass it; both view models log with it.
Regression test F112MyFoodsOnPastDayTest — red before, green after.

### BUG-045 Right after onboarding the tabs stacked on each other — S2 — status: verified
Flow: F01 first launch → F60 tabs (shapes: first-time, mixed)  ·  Build: 1.9.0 (finish-1.9.1 hunt H4-3)
Steps: finish onboarding → Today → tap Food → Progress → Back.
Expected: one tab over Today; Back from any tab → Today. Actual: Food, Progress… piled up (Back walked through every
tab), because the tabs popped up to the graph's start — the onboarding route, no longer on the stack.
Fix: tab switches and jumps to Today pop up to Today itself (`popUpToToday`). Regression test
F111TabsAfterOnboardingTest — red before, green after.

### BUG-044 The change bar showed and undid yesterday's change after 04:00 — S2 — status: verified
Flow: F61 change bar (shapes: edge, interruption)  ·  Build: 1.9.0 (finish-1.9.1 hunt H4-2)
Steps: log a meal in the evening → keep Kalil open past the day start (04:00) → tap „בטל“; or log something new.
Expected: a new logical day hides the bar (ux §6.3); today's first change shows; yesterday is never undone from it.
Actual: the bar's day was read only when the app came back to the foreground — „בטל“ deleted yesterday's meal, and the
new change stayed hidden behind yesterday's.
Fix: `ChangeBarViewModel` reads the day from the clock on each update; `act` hides a group made on another day
instead of reverting it. Regression test F110ChangeBarDayBoundaryTest — red before, green after.

### BUG-043 A widget / shortcut / evening-check tap was ignored after a rotation (and the weight tap on Today) — S2 — status: verified
Flow: F08 weigh-in widget, F41 evening check, F42 „צלם ארוחה“ shortcut (shapes: interruption, edge)  ·  Build: 1.9.0
(finish-1.9.1 hunt H4-1)
Steps: tap the evening check (sheet opens) → close it → rotate the phone (or switch language/theme) → tap it again.
Also: Today showing → tap the weight widget.
Expected: each tap opens its sheet/dialog/camera once. Actual: after the recreate nothing opened (MainActivity's counters
restarted at 0, Today's saved "handled" value was higher); the weight tap on Today showed nothing (the navigate to
Today replaced its entry and the dialog flag was lost).
Fix: MainActivity saves the three counters; KalilApp handles each new value once (`OnNewRequest`, saved) and does not
navigate when Today is already showing. Regression test F109RequestCountersTest — red before, green after.

### BUG-042 An Undo racing a restore wrote old rows over the restored data — S3 — status: verified
Flow: F02 restore × F62 Undo (shapes: interruption, mixed)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-5)
Steps: tap Undo (bar or notification) while a Replace restore is committing.
Expected: the restore wins — data as in the backup, the journal empty; no question or Undo from before it stays.
Actual: the revert read its group before the restore and applied it after (stale rows over the restored data, a REVERT
journaled for a group the restore removed); pending „היום סגור“ asks and the app-wide Undo offer survived the restore.
Fix: `ChangeWriter.revert` reads the group inside its transaction (missing → nothing written); `RestoreService` clears
`DayLockAsks` and `UndoEvents` when a restore completes. Regression test F108RevertDuringRestoreTest — red before,
green after.

### BUG-041 „פתח והוסף“ could crash the app when the waiting write failed — S2 — status: verified
Flow: D-94 closed day ask (shapes: bad, interruption)  ·  Build: 1.9.0 (finish-1.9.1 hunt H2-5b)
Steps: a write waits for a closed day → meanwhile its row is gone (or the save is refused) → „פתח והוסף“.
Expected: nothing half-written, a kind line, the app keeps running. Actual: the exception from the re-run was uncaught
in `viewModelScope` — Kalil crashed.
Fix: `DayLockViewModel.openAndAdd` catches it (the writer already rolled back), the day stays open, the next ask shows,
and the snackbar says „היום נפתח מחדש, אבל זה לא נשמר. אפשר להוסיף שוב.“. Regression test F107DayLockRerunFailsTest —
red before, green after.

### BUG-040 The photo review froze after Confirm on a closed day — S2 — status: verified
Flow: F42 pending review + D-94 closed day (shapes: bad, recovery)  ·  Build: 1.9.0 (finish-1.9.1 hunt H2-2)
Steps: a photo waiting for details on today → close the day → the review › Confirm → „ביטול“ (or „פתח והוסף“).
Expected: „ביטול“ → the review works again; „פתח והוסף“ → saved and the review closes.
Actual: `saving` stayed true (no finally) — the screen was dead after „ביטול“, and after „פתח והוסף“ the writer's plain
re-run saved the meal but the review never reached `done`.
Fix: `confirm` asks with this screen's own continuation (`DayLockAsks.instead`) and resets `saving` in `finally`.
Regression test F106ReviewClosedDayTest — red before, green after.

### BUG-039 Undo of a meal add went through after an item was added to the meal — S2 — status: verified
Flow: F62 change journal Undo (shapes: mixed, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-2)
Steps: log a meal (E + I1) → add I2 to it → „שינויים“ › undo the meal add.
Expected: „נערך אחרי זה“ (the meal changed since) — nothing written. Actual: E and I1 tombstoned, I2 left live under a
deleted meal; the revert compared only the rows the group itself touched (E's content had not changed, only its stamp).
Fix (:core, test-first): `Revert.plan(group, current, later)` — a row the group wrote that a later group still in effect
TOUCHed (with a real change of its own) counts as changed since; a later group that was undone, a bookkeeping-only one
(R16) and the newest group never block. Regression tests F105RevertTouchedSinceTest (core),
F105UndoAfterItemAddedTest (app) — red before, green after.

### BUG-038 „נמחקו לאחרונה“ restore reverted a group that only touched the meal — S2 — status: verified
Flow: F61 recently deleted / F64 notification Undo (shapes: mixed, recovery)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-1)
Steps: log a meal (E + I1) → add I2 to it → „הסר“ the meal add in „שינויים“ → „נמחקו לאחרונה“ › restore E.
Expected: E, I1, I2 live again. Actual: the restore reverted the item-add group (E was only TOUCHed there) — I2 was
removed, E stayed deleted, and the screen said "restored".
Fix: `ChangeJournalDao.latestGroupOf` only returns groups where that row's role is ROW. Regression test
F104LatestRowGroupTest — red before, green after.

### BUG-037 Undo forced through after the journal refused it (edited since / fingerprint clash) — S2 — status: verified
Flow: F62 change journal Undo (shapes: mixed, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H1-3)
Steps: log a meal → edit it → Undo the log; or delete a Claude meal → share the same answer again → Undo the delete.
Expected: „נערך אחרי זה“ — nothing written. Actual: the refused revert (`Changed`) fell back to the 1.8 per-event inverse,
which deleted the edited meal / revived the old Claude meal beside its re-import (double calories).
Fix: `FoodRepository.undo` — legacy only when the event has no group or the group is `Missing`; `Changed` → false.
Regression test F103UndoRefusedTest — red before, green after.

### BUG-036 „שמור לאחר כך“ / „צלם לאחר כך“ on a closed day lost the photo on „ביטול“ — S1 — status: verified
Flow: F42 snap later + D-94 closed day (shapes: interruption, recovery)  ·  Build: 1.9.0 (finish-1.9.1 hunt H2-1)
Steps: close today → Snap › preview › „שמור לאחר כך“ (or a „צלם לאחר כך“ shot landing on the closed day) → „ביטול“.
Expected: nothing written and the photo stays where it came from; „פתח והוסף“ saves it once.
Actual: the photo was moved into files/photos (and the capture copy deleted) before the write; the write met the closed
day, the preview had already closed, and „ביטול“ left an unreachable photo for retention to delete.
Fix: `FoodRepository.snapPhoto` — copy in, write, only then delete the capture file; on a closed day the copy goes and the
ask re-runs from the capture file; the preview closes only once saved. Regression test F102SnapClosedDayTest — red
before, green after.

### BUG-035 A crafted backup's photo path could read or write any app file — S1 — status: verified
Flow: F02 restore / F07 sync (shapes: bad, edge)  ·  Build: 1.9.0 (finish-1.9.1 hunt H6-1)
Steps: restore a backup / GitHub snapshot with an entry `photoPath = "../databases/<db>"`, photo sharing on, next push.
Expected: only photos under files/photos are ever read, written or uploaded; the meal is kept.
Actual: the path was used as is — the push uploaded the file it named (the Room DB, medication tables included), the
GitHub photo restore wrote repo bytes to it, and a malformed `logicalDay` crashed the photo step after the restore.
Fix: `PhotoStore.isSafePath` at parse (a bad path → null, the row kept) + `PhotoStore.resolve` (canonical, inside
files/photos) at every use; malformed days skipped. Regression test F101PhotoPathTraversalTest — red before, green after.

### BUG-034 The weigh-in reminder never rang when he wakes after 07:30 — S2 — status: verified
Flow: F31 (shapes: good G3, edge E2)  ·  Build: 1.4.3-beta.107 (owner's phone, 2026-11-30)
Steps: My day with a wake-up after 07:30 (quiet hours end e.g. 08:00), the weigh-in time never changed → Settings ›
Reminders. Expected: a weigh-in reminder after he wakes. Actual: the shipped 07:30 sat inside quiet hours, so no alarm
was ever armed, and Settings showed the red „השעה הזו בתוך שעות השקט…“.
Fix (owner decision 2026-11-30): `ReminderRules.effectiveWeighIn` (:core) — the untouched default inside quiet hours
rings at quiet end + 15 min; a time he chose stays and still warns. Used by the scheduler and Settings. Regression tests
T496WeighInWakeTest (core, F31_G3/E2) and T496WeighInWakeAppTest (alarm at 08:15, Settings) — red before, green after.

### BUG-033 Settings › Reminders: the access cards were drawn over the controls — S2 — status: verified
Flow: F06 settings (shape: good, layout)  ·  Build: 1.4.3-beta.107 (owner's phone, 2026-11-30)
Steps: Settings › תזכורות. Expected: „כמה תזכורות“, the switches, then „שהתזכורות יגיעו“ with the „התראות“ / „סוללה“
cards below. Actual: the cards and their title were painted on top of the segmented row and the switches.
Cause: `ReminderSettingsSection` emitted three siblings into Settings' `Anchor`, a `Box`. The screenshot test rendered
only `ReminderSettingsContent`, so it never saw it.
Fix: one `Column` root (`ReminderSettingsPlace`) and `SettingsAnchor` is a `Column`. Regression test
T495ReminderSettingsLayoutTest (en + he, the real SettingsScreen, bounds) — red before (card top 88 dp < intensity row
bottom 178 dp), green after; screenshot `settings_reminders_place_dark_{en,he}_100pct`.

### BUG-032 Today: the streak explanation closed after a process death — S4 — status: verified
Flow: F31 (shape: recovery, R1)  ·  Build: 1.4.2-dev (T478, found by the T481 QA pass)
Steps: Today › tap the streak chip ("12 ימים") → the explanation is open → the system kills Kalil in the background →
return. Expected: the explanation is still open (it survives rotation, F31 I1). Actual: it closed — the open state was
remembered inside the chip's condition, and after a process death Today first shows its loading state (no streak yet),
so the saved value was dropped before the chip came back. Nothing lost; a calm reset.
Fix: the `rememberSaveable` open state moved above the chip's condition in `TodayScreen`; regression test
T478StreakRingsWordsTest.F31_R1 process death with the freeze explanation open and the hint seen (red before the fix:
"could not find any node … 'One day a week without logging'"; green after).

### BUG-031 Hebrew: the Claude correction diff arrow points backwards ("היה 820 → עכשיו 570") — S3 — status: verified
Flow: F05 (shape: first-time, U3 · RTL)  ·  Build: 1.4.0-dev (Phase 22, found by the T417 screenshot pass)
Steps: Hebrew → import a Claude meal → correct it in Claude and share again → the review's one-line diff.
Expected: the arrow leads from "was" (right) to "now" (left), like every other Hebrew string ("←").
Actual: "→" — a neutral character bidi does not mirror, so in RTL it points from "now" back to "was".
Evidence: `android/app/src/test/screenshots/claude_meal_update_*_he_*.png` (new goldens, T417).
Fix: `claude_update_diff` / `claude_update_diff_day` in values-iw use "←"; regression test
T420bClaudeImportUiTest.F05_U3 … Hebrew RTL at 200 percent (asserts the exact Hebrew line) + the new screenshot
ClaudeScreenshotTest.claudeMealUpdate (8 variants, light/dark × en/he × 100/200 %).

### BUG-030 My foods: an empty filter said only "Nothing in this list yet" — S3 — status: verified
Flow: F25 (shape: first-time, U1)  ·  Build: 1.4.0-dev (Phase 22)
Steps: Hebrew → My foods with one food of his own → tap מועדפים / ארוחות / מתכונים / בארכיון.
Expected (F25 U1, P5): an empty state that explains how to add to that list.        Actual: "עוד אין כלום ברשימה
הזו." for every filter — no way forward.
Fix: one line per filter (star a food; New → Meal or Save as meal on Today; New → Recipe; archive from ⋮), the
generic line only for a search with no match; regression test F25MyFoodsQaTest.F25_U1 … (failed before the fix).

### BUG-029 My food form: a refused macro was not marked on its field — S4 — status: verified
Flow: F25 (shape: bad, B1)  ·  Build: 1.4.0-dev (Phase 22)
Steps: New → Food from a label → Protein "1..2" (a typo) → Save.
Expected (F25 B1): the field is marked, nothing is written.        Actual: the message under the form appeared and
nothing was written, but no field was red (only a calories problem marked fields).
Fix: the macro fields are marked on FormProblem.MACROS when their own text is not a number ≥ 0
(MyFoodEditScreen.macroOk); regression test F25MyFoodsQaTest.F25_B1 a broken macro … (failed before the fix).

### BUG-028 Drinks "−" removed the 23:00 drink instead of the one at 00:30 — S3 — status: verified
Flow: F26 (shape: edge, E1)  ·  Build: 1.4.0-dev (Phase 22)
Steps: water at 23:00, a latte at 00:30 (same logical day, it ends at 04:00) → Drinks → "−".
Expected: the newest drink (the top of the timeline) and its linked calories go, with Undo.
Actual: the 23:00 water went — "last" was chosen by minute of day (00:30 = 30 < 23:00 = 1380); the latte and
its 100 kcal stayed. Undo restored it, so nothing was lost.
Fix: `TodayViewModel.removeLastDrink` takes the last row (rows are ordered by time); regression test
T414DrinksTodayTest.F26_E1 … (failed before the fix).

### BUG-027 Edit sheet: a change made the moment the meal shows can be wiped by the load — S4 — status: verified
Flow: F23 (shape: bad, B3)  ·  Build: 1.4.0-dev (Phase 21, found by the T409 full gate under load)
Steps: open the sheet; type into it as soon as the meal appears; Save at once.
Expected: the impossible amount is marked.        Actual (1 in a full-suite run): `invalid` came back empty.
Cause: `load()` showed the form in one state change and reset the flags (invalid, conflict) in a second one; where the
load resumes off the main thread (the unit tests' Unconfined dispatcher) a save in between was undone. On the phone the
load resumes on the main thread, so this is a latent race, not seen by the owner.
Fix: the form, its flags and the empty meal's new-item form are set in one `updateAndGet` (T409 checkpoint commit);
regression test EditEntryViewModelTest.F23_B3 T403 P3 … (the one that flaked) + F05_R1 … (new item set atomically).

### BUG-026 Hebrew at 200 %: the macro field labels in an item card are cut ("פחמי…") — S4 — status: open (backlog)
Flow: F23 (shape: first-time, 200 % font)  ·  Build: 1.4.0-dev (Phase 21)
Steps: Hebrew, font 200 % → Today › an old waiting photo › "הזן ידנית" (or Add › Manual).
Expected: every label readable.        Actual: three macro fields share one row; "פחמימות" ends in "…" (the label is
one line with an ellipsis by design since 1.0; the field still works and TalkBack reads the full name).
Evidence: `android/app/src/test/screenshots/edit_entry_empty_dark_he_200pct.png`, `manual_entry_light_he_200pct.png`.
Fix: none yet — backlog (S4, cosmetic, pre-existing in manual entry). Candidate: macros on two rows above 1.3× font.

### BUG-025 An empty meal's edit sheet offered ×½ / ×2 and "+ Add another item" — S4 — status: verified
Flow: F23 (shape: first-time)  ·  Build: 1.4.0-dev (Phase 21, found in the T409 screenshot pass)
Steps: an old waiting photo → "Enter manually".
Expected: only what makes sense for a meal with nothing in it.        Actual: ×½ / ×2 (nothing to scale) and
"another" before any item existed.
Fix: the scale chips show only when the meal has items; the button says "+ Add item" until one exists. Evidence:
screenshot goldens `edit_entry_empty_*` (T409 checkpoint commit).

### BUG-024 "Enter manually" on an old waiting photo opens an edit sheet that can't add an item — S2 — status: verified
Flow: F05 (shape: recovery, R1) / F23 (good, G4)  ·  Build: 1.4.0-dev (Phase 21, T403 replaced the old Edit entry form)
Steps: 1. A photo still waiting from ≤ 1.2 (no items, PENDING). 2. Today › the "Waiting for analysis" row › "Enter
manually". 3. Try to type what you ate.
Expected (F05 R1): the meal is filled in by hand and confirmed.        Actual: the sheet opened with no items and had
no way to add one — a dead end; the waiting photo could only be deleted.
Evidence: LoggingFlowTest.F05_R1 (restored end to end) failed before the fix: no "Food" field on the sheet.
Fix: commit b65059f — the edit sheet gets "+ Add item" (name, amount, kcal, macros optional; manual entry's
`itemProblem` / NutritionValidator rules; the card is manual entry's `ManualItemCard`); a meal with no items opens on
it; a typed item is saved with the meal (the AI status becomes CONFIRMED, one Undo puts it back to waiting); the
half-typed item survives process death. Regression tests: LoggingFlowTest.F05_R1 …, EditEntryViewModelTest.F05_R1 …,
F23_B3 …, F23_G4 …, F23_I1 … (BUG-024), F23EditDeleteFlowTest.F23_G4 ….

### BUG-023 After the phone's clock is set back, workouts, life modes, Claude replies and setup edits never reach GitHub — S2 — status: verified
Flow: F28 (shape: good, G2)  ·  Build: 1.4.0-dev (Phase 20.5)
Steps: 1. Log something; sync. 2. Set the phone's clock back 2 h. 3. Log a workout (or change the life mode, answer a
Claude question, edit meal times in My day). 4. Sync.
Expected (B1): every edit gets a write stamp newer than anything stored, so "updatedAt > cursor" pushes it.
Actual: food, water and weight used the WriteClock, but MovementRepository, LifeModeRepository, ClaudeActions,
WeeklyStories, the pulled coach note, Day setup and the profile setup still stamped `clock.nowMillis()` (the
architecture test's "legacy" list). Their edits were 2 h "older" than the push cursor: the snapshot and the reply
files never carried them, so Claude didn't see the workout or the answer (the data stayed on the phone and in the
folder backup).
Evidence: F28DataRobustnessTest.F28_G2 … (snapshot without "Run after the jump").
Fix: every one of those writers stamps with the WriteClock (Hilt's singleton; by hand `WriteClock.forDatabase`, which
reads the database's high-water mark at each stamp); the architecture test's legacy list is now empty. Commit "T448c"
+ regression test F28_G2.

### BUG-022 Manual save retried after a process death counts the new favorite twice — S4 — status: verified
Flow: F28 (shape: interruption, I1)  ·  Build: 1.4.0-dev (Phase 20.5)
Steps: 1. Add › Manual, one item, "Save as favorite" on, Save. 2. The process dies before the screen shows "Saved".
3. The system brings the form back; Save again.
Expected: one meal, one favorite counted once.        Actual: one meal (the saved id is reused), but the favorite's
use count went to 2 — it ranks above foods he really eats more often.
Evidence: F28FoodRobustnessTest.F28_I1 Manual - killed after Save wrote the meal … (useCount expected 1, was 2).
Fix: a save whose log was AlreadySaved (a retry) saves the favorite only if the first save died before it did
(ManualEntryViewModel.persist). Commit "T448b" + regression test F28_I1 Manual.

### BUG-021 Review reopened after a process death confirms the meal again and learns every item twice — S3 — status: verified
Flow: F28 (shape: interruption, I1)  ·  Build: 1.4.0-dev (Phase 20.5)
Steps: 1. A meal waiting for review (≤ 1.2 photo proposal) → Review → אשר. 2. The process dies before the screen
leaves. 3. The back stack brings the review back on the confirmed meal → אשר again.
Expected: no second write — the meal is already confirmed.        Actual: the items were rewritten with new ids and
each one was learned again (library use counts +1 twice); its Undo would go back to the first confirmation.
Evidence: F28FoodRobustnessTest.F28_I1 Review - killed after Confirm wrote … (item ids replaced).
Fix: a review that opens on a CONFIRMED meal is done (ReviewProposalViewModel); the screen returns to Today.
Commit "T448b" + regression test F28_I1 Review.

### BUG-020 Restore during the first push after "Use this phone's data" – restored data never reaches GitHub — S2 — status: verified
Flow: F28 (shape: mixed, M1)  ·  Build: 1.4.0-dev (Phase 20.5)
Steps: 1. Settings › Claude sync › GitHub already has data → "Use this phone's data" (push cursors cleared).
2. While that first push uploads, restore a backup with Replace. 3. Let the next sync run.
Expected: the restore's cursor reset wins (G7); the next push sends every restored record.
Actual: the push's compare-and-set compared the cursor value only — null before, null after the restore's reset —
so it "won", moved the cursor past the pre-restore data, and the restored (older-stamped) rows and the snapshot were
never pushed: GitHub kept the old phone's data and a later GitHub restore would bring it back.
Evidence: F28DataRobustnessTest.F28_M1 restore during the first push after Use this phone's data …
(expected pushCursor null, was 1794031200001).
Fix: DeviceLocalStore counts cursor resets (`pushEpoch`); SyncService passes the count read with the export to
`advancePushCursor`, which refuses when either changed. Commit "T448a" + regression test F28_M1 (both variants).

### BUG-019 200% font: meal-window time split mid-number; workout name squeezed — S3 — status: verified
Flow: F04/F10 (a11y pass)  ·  Build: 0.7.0
Actual: "08:00–0 / 9:30" on Today (he, 200%); Hebrew workout name squeezed by the numbers.
Fix: name + time / name + numbers in a FlowRow (wrap as whole units) + re-recorded screenshots.

### BUG-018 Workout "Later" into quiet hours was dropped — S3 — status: verified
Flow: F10 (edge)  ·  Steps: Later at 22:15, quiet from 22:30.  Expected: moved to the end of quiet hours.
Fix: MovementAlarms.armIn follows ReminderRules.snoozeUntil + regression test F06QuietEdgesTest.F10_E2.

### BUG-017 Token reminder said the threshold, not the real days left — S3 — status: verified
Flow: F07 (bad)  ·  Fix: real days left in the text + regression test F06QuietEdgesTest.F07_B5.

### BUG-016 Daily self-checks notified inside quiet hours — S3 — status: verified
Flow: F06 (edge)  ·  Actual: the daily worker ran at install time (e.g. 23:45) and notified.
Fix: worker anchored to ≈ 10:00 and does nothing inside quiet hours (nothing marked sent) + regression
test F06QuietEdgesTest.F06_E2.

### BUG-015 GitHub token rejected — no Today banner — S2 — status: verified
Flow: F07 (bad, risk R02)  ·  Expected: Today says sync stopped and how to fix.  Actual: only Settings.
Fix: Today NoticeBanner "GitHub didn't accept the sync token…" + regression test
SettingsAndTodayRegressionTest.F07_B3.

### BUG-014 Language switch in Settings didn't update the profile — S2 — status: verified
Flow: F12 (good)  ·  Actual: UI switched, profile.language (backup, AI prompts) stayed old.
Fix: LanguageViewModel saves profile.language + regression test SettingsAndTodayRegressionTest.F12_G1.

### BUG-013 Stale Claude correction applied over the owner's newer edit — S2 — status: verified
Flow: F07 (mixed)  ·  Steps: Claude proposes a fix → owner edits the meal → taps Accept on the old
notification.  Expected: not applied silently.  Actual: overwritten / double counted.
Fix: Accept returns STALE when the meal changed after the message (feed asks the owner to review)
+ regression tests F07StaleCorrectionTest.F07_M1, F07ConcurrentEditTest.F07_M4.

### BUG-012 Edit form overwrote a correction accepted while it was open — S2 — status: verified
Flow: F07 (mixed)  ·  Steps: open Edit on lunch → accept Claude's "add oil" from the notification → Save.
Expected: oil kept.  Actual: oil silently removed.
Fix: the form remembers a content version; on Save after a change it reloads the latest meal and shows
"This meal changed meanwhile" + regression test F07ConcurrentEditTest.F07_M3.

### BUG-011 Restored fasting plan not armed until the next app start — S3 — status: verified
Flow: F02 (recovery)  ·  Fix: RestoreService emits restoredEvents; the app re-arms reminders, fasting,
movement and Claude alarms at once + regression test F02RestoreRearmTest.F02_R3.

### BUG-010 Lunch snapped offline (AI pending) still got "did you eat lunch?" — S3 — status: verified
Flow: F06 (mixed)  ·  Fix: pending entries count as logged in ReminderScheduler.facts + regression test
F06PendingMealReminderTest.F06_M3.

### BUG-009 After a restore the language isn't applied and keys aren't asked for — S2 — status: verified
Flow: F02 (shape: recovery)  ·  Build: 0.7.0
Steps: Restore a backup whose profile is Hebrew.        Expected: Hebrew at once; asked to re-enter keys.
Actual: stays English; only a passive "No Gemini key yet" in Settings.
Fix: RestoreService applies the profile language and sets a "add your keys again" notice on Today
+ regression test F02RestoreFlowTest.F02_R1 ….

### BUG-008 Onboarding accepts a weight-loss goal above today's weight — S3 — status: verified
Flow: F01 (shape: bad)  ·  Steps: weight 92, goal 95 → Start.  Expected: inline "Please check this number".
Actual: saved with no deficit. Fix: goal must be below today's weight + regression test F01_B2 ….

### BUG-007 System Back during onboarding loses the profile values — S3 — status: verified
Flow: F01 (shape: recovery)  ·  Steps: profile → system Back to the folder step / Welcome → forward.
Expected: values kept.  Actual: empty; Back on the goal step skipped the profile step.
Fix: Setup screen state scoped to the activity + BackHandler on the goal step + regression test F01_R1 ….

### BUG-006 Onboarding entries lost on process death — S2 — status: verified
Flow: F01 (shape: interruption)  ·  Steps: profile + goal → process killed → back.
Expected: goal step with the values.  Actual: profile step, all fields empty.
Fix: SetupViewModel mirrors the form into the SavedStateHandle + regression test F01_I1 ….

### BUG-005 Deleted rows are never purged after 30 days — S4 — status: open (deliberate)
Flow: F04 (shape: mixed)  ·  Build: 0.7.0
Steps: 1. Delete an entry. 2. Wait 30+ days.
Expected (data-model.md): tombstones purged after 30 days.        Actual: kept forever.
Decision: kept as is — a tombstone is what stops an older backup (merge restore) from bringing a
deleted meal back; purging it trades a little storage for a data-correctness risk. Logged in
`ops/questions.md` for the architect.

### BUG-004 AI item whose kcal and macros disagree is not highlighted on review — S3 — status: verified
Flow: F05 (shape: bad)  ·  Build: 0.7.0
Steps: Gemini returns "Dressing" 300 kcal with macros = 22 kcal, confidence 0.8 → review.
Expected (contracts/ai-food-analysis.md): kept, marked low confidence.        Actual: not highlighted.
Fix: AnalysisService stores a confidence just under the highlight threshold for MACRO_MISMATCH items
+ regression test F05PhotoAiFlowTest.F05_B5 … (BUG-004).

### BUG-003 Manual entry has no kcal/macro mismatch warning — S3 — status: verified
Flow: F04 (shape: bad)  ·  Build: 0.7.0
Steps: Manual entry → 500 kcal, P 10, C 10, F 0 → Save.        Expected: a warning, saving allowed.
Actual: saved silently.
Fix: NutritionValidator.macroMismatch (:core) + gentle warning under the item + regression tests
NutritionValidatorTest.F04_B2 …, F04LoggingFlowTest.F04_B2 … (BUG-003).

### BUG-002 Manual entry form lost on process death — S3 — status: verified
Flow: F04 (shape: interruption)  ·  Build: 0.7.0
Steps: Type an item in Manual entry → the system kills the app in the background → return.
Expected: the form is kept.        Actual: empty form.
Fix: the form is mirrored into the SavedStateHandle + regression test F04LoggingFlowTest.F04_I1 … (BUG-002).

### BUG-001 Weigh-in field has no accessible name — S3 — status: verified
Flow: F08 (shape: bad, a11y)  ·  Build: 0.4.0
Steps: 1. Today › Weight tile (or Progress › Log weight). 2. TalkBack on the number field.
Expected: "Weight, kg, edit box".        Actual: an unnamed edit box (only the dialog title said "Weight today").
Evidence: F08WeightFlowTest.F08_B2_typoJumpAsksBeforeSaving could not find the field by its name.
Fix: label "Weight" on the field + regression tests F08_B2_* (F08WeightFlowTest).
