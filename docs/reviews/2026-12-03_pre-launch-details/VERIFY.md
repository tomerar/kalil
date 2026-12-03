# Independent verification: Kalil pre-launch claims (2026-12-03)

This was a read-only check: no repo edits and no gradle. GitHub facts come from `gh api`. Paths are relative to /home/user/kalil/android unless they start with a repo-root file.

## 1. Public beta APK is signed with the committed key: CONFIRMED (checked in the real binary)
- app/build.gradle.kts:89-94 sets signingConfig "debug" to the file `alpha-debug.keystore` with store and key password "android" and alias androiddebugkey. The keystore is tracked in git (`git ls-files`).
- app/build.gradle.kts:123-128 shows that `channel == "beta"` gives `.beta` and always uses the "debug" signingConfig, even when release secrets exist. Lines 211-216 also let the beta build pass the debug-signed-release guard.
- ops/local-release.md:16 builds the beta with `KALIL_CHANNEL=beta`.
- Binary check: I extracted `kalil-beta.apk` from origin/downloads (README.txt says 1.8.0-beta.112, app.kalil.beta, 10800112). I exported the DER certificate from the committed keystore (SHA-256 3F:24:7B:...:16:84). That exact certificate appears inside the APK's v2 signing block at offset 20422396.
- The repo is public (`gh api repos/tomerar/kalil` gives visibility public). Anyone can sign an `app.kalil.beta` APK that Android accepts as an update and that keeps the app's data.

## 2. In-app update links point to releases/latest, which is beta-1.1.0.8: CONFIRMED
- `gh api .../releases/latest` returns `beta-1.1.0.8`, published 2026-11-08T16:50:14Z ("Kalil beta 1.1.0 (#8)"). No later non-prerelease release exists. Newer builds exist only on the `downloads` branch.
- The beta versionCode is `baseCode*1000+run` (build.gradle.kts:37-42). That gives 1.1.0 about 10100008, below 10800112, so Android refuses the downgrade.
- Hardcoded URLs: app/src/main/kotlin/app/kalil/claude/ClaudeMeals.kt:68 (`UPDATE_URL`, opened by `openUpdate` at :83) and ui/handoff/SystemHandoff.kt:109-111 (`updateKalil()`).
- Every UI trigger (3):
  - ui/claudemeal/ClaudeMealScreen.kt:384-387: ClaudeMealProblem.NEWER_VERSION, button "claude_update_kalil".
  - ui/settings/BackupSettings.kt:352-363: BackupErrorCode.NEWER_FORMAT_IN_FOLDER, button "action_update_kalil".
  - ui/onboarding/RestoreScreen.kt:136-147: RestorePhase.NewerFormat, button "action_update_kalil".
- Docs also send users there: ops/install-guide.md:15.

## 3. Water pace reminder re-arms about every second when notifications are blocked: CONFIRMED (one nuance on the interval)
Default state: water reminder enabled (notify/Reminders.kt:151-153). Pace defaults to on (Reminders.kt:35, and `decodePace` at :178-180 treats a missing value as true).

The loop, step by step:
- ReminderScheduler.paceInput, lines 128-133: `next = nextWaterNudge(...).coerceAtLeast(now + ARM_SOON_MS)`, with ARM_SOON_MS = 1_000L (line 621).
- core SmartReminders.today, lines 118-135: spacing (`lastReminderAt`, `remindersToday`, `notBefore`) comes only from `ledger.nudges(WATER)`.
- FluidPace.nextNudge, lines 72-76: the result is max(due, now, last+90 min, notBefore), and it returns null at 6 per day. Both limits depend on recorded nudges.
- ReminderScheduler.show, lines 239-242: the nudge is recorded only `if (posted && pace)`.
- AlarmCoordinator.post, line 408: returns false when `!canNotify(context)` (or when the gate decision is not Post), and records nothing.
- So nudges stay empty. While he is behind pace, nextNudge returns about now, the alarm is armed at now+1 s, and AlarmCoordinator.deliver calls `recompute()` again (lines 300-317).

Guards I looked for, none of which stop the loop:
- No canNotify check in `inputs`, `paceInput`, `stillWanted`, `fire`, or in `dispatching` (AlarmCoordinator.kt:268-290).
- The ledger `fired` record only dedups the same due time.
- AlarmPlan.plan (core notify/AlarmPlan.kt:152-171) has no minimum gap and accepts any `Due.At > now`.
- `canNotify` checks only app-level notifications and POST_NOTIFICATIONS. If just the water channel is disabled, `notify()` still runs and the post returns true, so the nudge is recorded and there is no loop.
- The only brakes are AFTER_DRINK_MIN (30 min after a logged drink) and the pace window ending (sleep).

Nuance on "about 1 s": exact alarms are granted (USE_EXACT_ALARM in the manifest, setExactAndAllowWhileIdle at AlarmCoordinator.kt:232). However, Android's AlarmManager enforces a minimum time-in-future of about 5 s for apps, and in Doze the allow-while-idle alarms are throttled. In practice that means about every 5 s while the phone is awake, and slower in idle, all day while he is behind. Each wake does DB reads and a full recompute.

A HoldUntil or Drop gate result (quiet hours, life mode) would also make `post` return false. This may cause the same loop at the edge of the window; I did not trace that fully.

## 4. Bundled Claude instructions contain owner-specific text and force Hebrew: CONFIRMED
- ../skills/kalil-meal/SKILL.md:9 says "Tomer tracks food in his Android app **Kalil** (Hebrew UI, Bangkok time)". Line 18 asks for "One short Hebrew line", line 48 requires `name` (Hebrew), and lines 53, 99 and 116 are also Hebrew-only.
- That line sits inside `<!-- compact:start -->` (lines 6-56). The generator strips only the frontmatter (buildSrc/src/main/kotlin/ClaudeInstructions.kt:24-33).
- The task is wired for every variant at app/build.gradle.kts:186-194, producing the asset kalil-instructions.txt.
- The golden expected output buildSrc/src/test/resources/kalil-instructions.golden.txt:5 contains the Tomer/Bangkok line, and its lines 14, 44, 49, 64 and 81 are the Hebrew rules.

## 5. GitHub sync never checks that the repo is private: CONFIRMED
- sync/GitHubClient.kt uses only `/repos/$repo/contents`, `/git/ref`, blobs and similar endpoints (lines 60-208). It never calls GET /repos/{repo} and never reads `private` or `visibility`.
- grep finds no "private" or "visibility" anywhere in app/kalil/sync/.
- PRIVACY.md:15 says the sync copy goes to "A private GitHub repository you create and own". The in-app string sync_intro (values/strings.xml:257) says "a private GitHub repo".

## 6. The 1,500 kcal floor is fixed and cannot be changed in the app: CONFIRMED
- core target/TargetCalculator.kt:60 has DEFAULT_FLOOR_KCAL = 1500.
- data/entity/ProfileEntities.kt:28 has `calorieFloorKcal: Int = 1500`.
- No code writes calorieFloorKcal: grep finds only reads in TodayViewModel, WeeklyTarget, CurrentTarget and DataRepoExporter. No settings string exists for it. Only a backup restore could carry another value.
- The constitution (.specify/memory/constitution.md:49-50) says "Only the owner can change it, with a warning", and no such control exists.
- TargetCalculator.compute:98-112 sets `target = max(raw, floor)`.
- Worked example (Mifflin-St Jeor, sedentary 1.2): a woman aged 60, 150 cm, 50 kg has BMR about 977 and TDEE about 1172. Her target would be 1500, which is about 330 kcal above maintenance while in weight-loss mode. The app shows target_reason_floor "Kept at the safe minimum (estimated use X kcal)".

## 7. A medication dose taken before the medication was added cannot be logged as that day's dose: PARTLY
What is right:
- The module screen offers only "extra dose" (ui/med/MedicationScreen.kt:157-172 and 202-256). MedicationViewModel.kt:198-199 calls `logExtra(id, clock.nowMillis(), site)`, so it is logged as now, with no time choice.
- Today's "נלקח" (MedicationCard.kt:233, `onAnswer(dose, TAKEN, null, …)`) leads to MedicationRepository.answer:354, where `takenAt ?: now` records now.
- The time choice exists only in UnmarkedLine. DoseSchedule.state:143-145 keeps "Due" until due+4h (UNMARKED_AFTER_MIN, line 64), and the Unmarked state starts after that.

What overstates it, because there are mitigations:
- The add form has a StartDay picker (MedicationForm.kt:80, 124, 213). An earlier start makes a past due show up as Unmarked, with the time choice, inside its window.
- Dose history has an edit sheet (MedicationScreen.kt:131 and 295-350, `DoseEditSheet`). It can change takenAt (that day or the day before) for any recorded dose, including one marked "נלקח" now.

Still true: an "extra" dose edited to the right time keeps its extra id, so it never answers that day's scheduled due.

## 8. Dose times between 00:00 and the 04:00 day start: CONFIRMED
- DoseSchedule.isDueDate:71-81 matches the weekday against the logical date. atClock:91-95 moves any time before dayStartHour to `date.plusDays(1)`. So weekly Thursday 01:30 fires on calendar Friday 01:30.
- The UI calls it "Thursday" or "today": MedicationCard.nextWord/dayWord:381-393 use `next.date`, the logical day.
- Daily 02:00: on logical day D after 04:00, todayDue is at D+1 02:00 and `now < at+4h`, so the card shows Due (state:142-149, MedCard.kt:59). "נלקח" then answers tonight's due with the morning time.
- MedAlarmPlanner.kt:82-88 skips any due whose id is already answered ("An answer made early … skips that due"), so tonight's 02:00 alarm never rings.
- The 02:00 dose that just passed (logical D-1) is never asked about in the morning, because `current` is non-null and wins.

## 9. Changing a schedule rewrites past history in the visit summary: CONFIRMED
- MedicationRepository.applyDraft:310-324 overwrites schedule, weekday and timeMin in place. Only the dose text has a timeline (doseTimeline:302-308), and there is no schedule history.
- core med/VisitSummary.kt:196-213 rebuilds dues for the whole range from the current `med.plan`.
- Result after changing Monday to Thursday: past Monday "taken" rows no longer match a due id, so they are listed as EXTRA (lines 209-211). Past Thursdays since startDay show as UNMARKED. The `taken/due` counts (lines 214-224) and the schedule/weekday/time line reflect only the new plan.

## 10. Goal weight accepts any value from 25 kg, with no BMI or height check: CONFIRMED
- ui/onboarding/SetupViewModel.kt:318-323 checks only GOAL in MIN_WEIGHT_KG..MAX_WEIGHT_KG (25..350, TargetCalculator.kt:69-70) and goal < current weight.
- No BMI or height-relative check exists anywhere: grep -i bmi finds nothing in core or app.
- Settings › My goal reuses the same steps (SetupViewModel.kt:161-162).
- Mitigations that remain: the 1,500 floor and the 1%/week cap still apply.

## 11. Private vulnerability reporting is disabled, but the docs send reporters there: CONFIRMED
- `gh api repos/tomerar/kalil/private-vulnerability-reporting` returns {"enabled":false}.
- SECURITY.md:4-6 links /security/advisories/new, and .github/ISSUE_TEMPLATE/config.yml has the same link with `blank_issues_enabled: false`.
- Both files are on the default branch on GitHub.
- The repo is public, so with blank issues disabled, the only listed security path leads to a disabled feature.
