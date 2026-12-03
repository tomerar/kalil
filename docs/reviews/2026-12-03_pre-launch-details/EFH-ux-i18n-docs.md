# Kalil pre-launch review: UX (E), Hebrew/RTL/a11y (F), release and docs (H)

Read-only review of /home/user/kalil at 1.8.0, done 2026-12-03. Paths are relative to `android/app/src/main/` unless they start with the repo root.
Severity: Critical = data loss, security, or a crash on the main flow. High = the main flow is broken or confusing for many users. Medium = annoying. Low = polish.

## Proven problems, ordered by severity

### H-1 [High, PROVEN] "Update Kalil" opens a 1.1.0 build, 7 minor versions old, that cannot be installed
- Evidence: `kotlin/app/kalil/claude/ClaudeMeals.kt:68` `UPDATE_URL = "https://github.com/tomerar/kalil/releases/latest"`. `kotlin/app/kalil/ui/handoff/SystemHandoff.kt:110` `updateKalil()` uses the same URL.
- GitHub API, `repos/tomerar/kalil/releases/latest`: tag `beta-1.1.0.8`, published 2026-11-08. Releases stopped after D-50. Newer builds exist only on the `downloads` branch.
- The button appears in 3 places:
  - Restore › newer backup format: `ui/onboarding/RestoreScreen.kt:143`
  - Settings › Backup: `ui/settings/BackupSettings.kt:359`
  - Claude meal › newer block: `ui/claudemeal/ClaudeMealScreen.kt:386`
- Impact: a user told to update gets a 1.1.0 APK. Android refuses to install it over 1.8.0 (version downgrade). This dead end appears exactly when a restore is blocked.
- Fix: point both constants at `https://github.com/tomerar/kalil/raw/downloads/kalil-beta.apk`, or the `downloads` README. Alternatively publish real GitHub releases again and delete or retag the old "latest". Keep one constant, not two. Effort: S.

### H-2 [High, PROVEN] The private security-reporting link is a dead end, and builds are signed with a public key
- Evidence: `SECURITY.md` and `.github/ISSUE_TEMPLATE/config.yml` send reporters to `/security/advisories/new`.
- GitHub API, `repos/tomerar/kalil/private-vulnerability-reporting`: `{"enabled":false}`. Blank issues are disabled, so a reporter has no private channel at all.
- `SECURITY.md` "Known issue" states that `android/app/alpha-debug.keystore` is committed to the public repo (verified with `git ls-files`). Anyone can sign an APK that updates over Kalil and reads its data.
- Fix:
  - Enable private vulnerability reporting (repo Settings › Security). Effort: S.
  - Decide on the key migration before a public announcement. D-43 forbids changing the key, so the owner needs to decide.
  - Until then, README's Download section should carry the same warning SECURITY.md has (verify the SHA, never accept APKs from others).

### E-1 [High, PROVEN] The text copied into Claude is the owner's personal prompt
- Evidence:
  - `/home/user/kalil/android/app/build.gradle.kts:186-192` generates the "Snap in Claude" clipboard text from `/home/user/kalil/skills/kalil-meal/SKILL.md`.
  - The compact section (lines 5+) starts: "**Tomer** tracks food in his Android app Kalil (**Hebrew UI, Bangkok time**)".
  - It requires "One short **Hebrew** line", items `name` (Hebrew) required, Hebrew questions and notes, and Hebrew-only examples.
- Impact: every stranger who uses photo logging pastes the owner's first name and location into their own Claude. An English user gets Hebrew answers and Hebrew food names in their English diary, and Claude calls them Tomer. This is also a small privacy leak of owner details.
- Fix:
  - Make the compact section neutral: "The user tracks food in Kalil…", reply in the user's language, `name` in the user's language with `nameEn` optional.
  - Drop "Bangkok time".
  - Keep the owner-specific part only in the skill's description outside the compact block.
  - Add a buildSrc test that rejects "Tomer" and "Bangkok" in the generated asset.
- Effort: S–M. Hebrew parsing in the import must still accept both languages.

### E-2 [High, PROVEN] Claude is the default and only Today action for meals, with no "I don't use Claude" path (conflicts with P13 "optional by default")
- Evidence:
  - `ui/today/TodayScreen.kt:1561`: the next-action card for every meal state calls `onCapture(CaptureMethod.CLAUDE, slot)`. Its button is `action_snap` = "Snap in Claude".
  - The card texts all point to Claude:
    - `next_snap_first` "📷 Snap your first meal of the day in Claude"
    - `next_none` "…snap anything you eat in Claude and share it to Kalil"
  - The FAB's long-press and first row are Claude (`TodayScreen.kt:1078,1100-1107`).
  - The last onboarding step says "Claude recognizes food for you… There's nothing to set up" (`ClaudeGuide.kt:246-282`, strings 1382-1383). It never mentions search, barcode or manual entry.
  - `ClaudeApp.open` sends users without the Claude app to the Play Store (`ClaudeMeals.kt:73-77`).
  - No setting turns this off: the only reference is the label `settings_claude_food_status` = "With Claude", `SettingsScreen.kt:168`.
  - Meal notifications already adapt when Claude is not installed (`notify/ReminderScheduler.kt:408-413`, `reminder_meal_text_app`). Today does not.
- Impact: a new stranger with no Claude app or account gets, as the main suggestion on Today, a button that opens the Play Store for another company's app.
- Fix: if `ClaudeApp.installed()` is false, or after a new "I don't use Claude" choice on the onboarding step:
  - The next-action button opens Add food, with the text "Log breakfast".
  - The FAB's primary and first row become Add food.
  - The onboarding step presents Claude as one optional way, after "Search / barcode / quick calories".
  - Reuse the notification's rule (`SmartReminders.mealActions(..., claude)`).
- Effort: M.

### E-3 [High, PROVEN] A goal weight can be any value from 25 kg up; there is no BMI or height check, and the minimum age is 16
- Evidence: `ui/onboarding/SetupViewModel.kt:320` `check(GOAL, goal, TargetCalculator.MIN_WEIGHT_KG..MAX_WEIGHT_KG)`, with `MIN_WEIGHT_KG = 25.0` (`core/.../target/TargetCalculator.kt:69`). The only other rule is "goal below current" (line 323). `MIN_AGE = 16` (line 389). Nothing anywhere in `:core` or the app references BMI.
- Impact: a 170 cm user can set a 35 kg goal, and Kalil adapts targets toward it supportively. The 1,500 kcal floor (`TargetCalculator.kt:60`) limits intake, but nothing questions the goal. For a public weight-loss app this is an eating-disorder safety gap that a one-user app did not have.
- Fix:
  - In `:core`, test-first, add a goal-BMI check: below 18.5 is an inline, kind message ("This goal is below a healthy range for your height — talk to a doctor"). Then either block or require an explicit confirmation.
  - Consider 18+ with a note for teenagers.
- Effort: S–M. This needs an owner decision on block vs warn.

### E-4 [Medium, PROVEN] The Welcome screen's main button is "Restore", not "Start"
- Evidence: `ui/onboarding/RestoreScreen.kt:179-197`. The filled primary button is `onb_restore_folder` "Restore from backup folder". "Start fresh" is a TextButton below it. The body text is "Had Kalil before? Bring your history back first".
- Impact: nearly every public user is new. The obvious button opens a folder picker that finds nothing (`onb_not_found`). This was right for the reinstall-heavy owner.
- Fix: make "Start" the filled button and "I had Kalil before — restore" secondary, or ask one question with two equal choices. Effort: S.

### E-5 [Medium, PROVEN] The Claude companion (GitHub sync) setup leads nowhere for a stranger
- Evidence:
  - `sync_intro` (values/strings.xml:257): "Kalil shares your log with a private GitHub repo that **your hourly Claude review** reads."
  - The wizard (strings 1327-1332, 1438-1439) creates the repo and token but never explains how to create that hourly review: a scheduled task using `ops/claude-review-prompt.md`, which needs a paid Claude plan with Claude Code.
  - The app strings, README and CONTRIBUTING contain no "scheduled task" or review-prompt instructions; README only says "optional GitHub sync for the Claude companion".
  - The wizard's example "for example **tomer**/kalil-data" (strings.xml:1332, iw:1346) is owner-specific.
- Impact: a user who finishes the wizard uploads their whole log (and photos, see H-4) and never gets a message. The feed then reports "Claude hasn't sent an update for 3 hours" (`feed_review_late`).
- Fix: either hide the companion behind a clearly experimental flag for 1.x, or add a docs page with a link from the wizard covering the review task, plan requirements and cost. Change the example to `yourname/kalil-data`. Effort: S (hide/label) or M (docs).

### F-1 [Medium, PROVEN] Hebrew addresses only men, although the app knows the user's sex
- Evidence: `/home/user/kalil/docs/copy-guidelines.md:23` "Masculine second person (the owner): צלם, שתה, סמן". There are 136+ masculine imperatives in `res/values-iw/strings.xml` and 0 feminine forms. `Sex { MALE, FEMALE }` is collected in setup (`core/.../TargetCalculator.kt:7`).
- Impact: roughly half of Hebrew users, and most users of weight-loss apps, are addressed in the wrong grammatical gender throughout. Many Israeli users notice this as off-putting.
- Fix, short term: rewrite the most frequent screens (onboarding, Today, the + sheet, notifications) in gender-neutral Hebrew (infinitive or plural forms: "לצלם", "צלמו"), and update the copy guideline.
- Fix, longer term: Android 14 `GrammaticalInflectionManager` with `values-iw-feminine`, driven by the profile sex or a separate setting.
- Effort: M–L.

### H-3 [Medium, PROVEN] PRIVACY.md omits two outbound data flows
- (a) Meal photos are uploaded to the GitHub repo, and this is on by default. `data/settings/SettingsStore.kt:124` `sharePhotosWithClaude: Boolean = true`; `sync/DataRepoExporter.kt:254` `if (s.sharePhotosWithClaude) files += photoFiles(...)`. The PRIVACY table says only "A copy of your logs, targets and settings". The claim is FALSE by omission.
- (b) Google ML Kit / Play services code scanner (`/home/user/kalil/android/app/build.gradle.kts:280-281`). Google's ML Kit terms say these libraries may send API usage and diagnostics to Google. PRIVACY.md says "no analytics" and lists Open Food Facts as the only barcode recipient. This one is SUSPECTED: confirm against Google's ML Kit data disclosure and with a network capture during a scan.
- Fix:
  - Add a "Meal photos (if 'Share meal photos with Claude' is on — default on)" row.
  - Consider making the default off for new installs.
  - Add a "Barcode scanner (Google Play services)" row.
- Effort: S.

### H-4 [Low, PROVEN] SECURITY.md overstates the lock-screen privacy
- Evidence: SECURITY.md says "Notifications with personal details are hidden on the lock screen". Only the medication notifications set `VISIBILITY_PRIVATE` (`notify/MedActionReceiver.kt:250`, `notify/MedAlarmPlanner.kt:299`, `med/ModuleState.kt:99`). Claude messages and summaries, which can contain weight and calories, use the default visibility.
- Fix: scope the sentence to medication, or set the companion and summary channels to `VISIBILITY_PRIVATE` with a public version. Effort: S.

### F-2 [Low, PROVEN] Dates and times assume the owner's region
- Charts use `DateTimeFormatter.ofPattern("d/M", locale)` in `ui/progress/ProgressScreen.kt:391`, `ui/components/ConsistencyBars.kt:39` and `ui/movement/MovementCharts.kt:137`, so US users read 3/12 as March 12.
- There are 26 hard-coded `"HH:mm"` / `%02d:%02d` with no `is24HourFormat` use, for example `notify/MedActionReceiver.kt:237`.
- Week starts are mixed: the target and workout weeks are Sunday (`target/WeeklyTarget.kt:45`, `core/.../WorkoutStats.kt:29`), the weekly story is Monday (`core/.../WeeklyStoryBuilder.kt:63`), and only the history calendar follows the locale (`DayHistory.kt:96`).
- Units are metric only (kg/cm; no lbs/ft anywhere).
- Fix: use `DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)` or skeleton `"Md"` via `android.text.format.DateFormat.getBestDateTimePattern`, and `DateFormat.getTimeFormat`. State "metric only" in the README. Effort: S–M.

### H-5 [Low, PROVEN] Internal IDs and owner-only wording in public-facing text
- CHANGELOG headings carry internal IDs: "(009, D-78…D-85)", "(008, D-70…D-77)", "kalil-data repo".
- The `downloads/README.txt` users are sent to for the SHA says "Built: from main edf83b0 (PR #28), local release (D-50)".
- Open Food Facts User-Agent `"Kalil/0.1 (Android; personal food diary)"` (`food/barcode/OpenFoodFacts.kt:57`): the version is stale, there is no contact, and "personal" is wrong now.
- No user-visible spec IDs were found in `strings.xml`. The grep for D-/FR-/T###/P1x/NC-/SM- in both string files was clean.
- Effort: S.

### F-3 [Low, PROVEN] Small i18n leftovers
- `ui/today/WaterCard.kt:467,472` uses `Text("↑")` / `Text("↓")`. The content descriptions are set; the arrows are fine in RTL.
- Several labels are built with `"·"` concatenation instead of a format string (`ui/today/FastingHero.kt:167`, `ui/today/TodayScreen.kt:2178`, `ui/today/WaterCard.kt:457`), so translators cannot reorder them. In RTL, a Latin food name next to a number can reorder.
- The OnePlus card title is "Two more steps on OnePlus" but also shows on OPPO and realme (`ui/onboarding/BatteryStep.kt:168`). Samsung and Xiaomi get no equivalent help.
- Effort: S.

## Checked and fine (proven from code or repo)
- **Owner strings.** Nothing personal in `res/values*` besides E-5's example. No "his/he/Tomer" in English UI strings. `tomerar/kalil-data` appears only in a @Preview (`ui/settings/ClaudeSyncSettings.kt:330`).
- **Onboarding without permissions** (`ui/onboarding/BatteryStep.kt`):
  - Notifications denied: after the second "no", the app routes to system settings (`notificationAction`).
  - Every system screen launch is wrapped (`SystemIntents`).
  - "Skip — reminders might not arrive" always exists and states the cost.
  - Access is re-checked on resume.
- **No Health Connect**: optional, Play Store fallback (`SystemHandoff.kt:88`).
- **Backup folder step is mandatory** (Constitution I). It explains where to tap, scrolls at 200% font, and shows the chosen folder by name.
- **Restore flow**: a damaged, unreadable or newer backup each has a calm message plus actions. Merge vs replace keeps the old data aside. GitHub restore is behind "More ways" and has a Back button.
- **i18n parity**: 1,692 vs 1,689 keys; the 3 differences are `translatable=false`. All 55 Hebrew plurals include `two`. Lint treats `HardcodedText`, `MissingTranslation` and `RtlHardcoded` as errors (`/home/user/kalil/android/app/build.gradle.kts:182`).
- **Accessibility**:
  - No IconButton with a null content description found.
  - No clickable smaller than 48 dp found; chips use `minimumInteractiveComponentSize`.
  - Only 3 fixed heights in the UI (decorative).
  - Rotation is allowed (no `screenOrientation`); `supportsRtl=true`.
- **Offline**: barcode lookup says "No connection… Retry, or fill in the values below"; sync says "No internet right now. We'll try again on our own." Both say what happened and what to do.
- **Tap counts from Today** (estimates from code; P10 budgets are enforced by UI tests):

  | Action | Taps |
  |---|---|
  | See today | 0 (start screen) |
  | Add water | 1 (water card "+250", or the next-action card) |
  | Log a known food | 1 (usual-now chip on Today, with Undo); or 3 via + › Add food › row "+" |
  | Log weight | 1 to open (Today weight anchor `TodayScreen.kt:1745`), then type and Save, about 2 taps |
  | Log a new meal without Claude | about 5 (+ › Add food › type › row › amount › save); hindered by E-2's Claude-first defaults |

  Daily actions are not hidden in ⋮. The Today ⋮ holds Settings, Life mode, Coach, Recently deleted and My foods; My foods is also reachable from Add food.
- **Docs and release**:
  - README download link → `downloads/kalil-beta.apk`. Its SHA-256 `41f7f370…b16d` matches `downloads/README.txt` (verified by downloading and hashing).
  - The "Android 10+" claim matches `minSdk = 29`.
  - The 3 issue-template YAML files parse, use valid form keys, and their labels `bug`/`enhancement` exist. Blank issues are disabled.
  - CONTRIBUTING's links (`.specify/memory/constitution.md`, docs) exist.
- **PRIVACY.md claims verified true**:
  - No Kalil server or analytics SDK in the dependencies (no Firebase, Crashlytics or Sentry); ML Kit is the caveat in H-3.
  - Health Connect is read-only for weight and steps (manifest: `READ_WEIGHT`, `READ_STEPS` only).
  - Medication data is excluded from the repo: `backup/BackupData.kt:73-81` `forScope(REPO)` and `sync/DataRepoExporter.kt:274-282`.
  - Android backup includes the database and excludes secrets, photos and crash files (`res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml`).
  - Cleartext traffic is disabled.
- **CHANGELOG claims verified true**:
  - Medication support is off by default (`med/ModuleState.kt:38`, `enabled == true`).
  - Medication notifications are private on the lock screen.
  - Repo export excludes the module.
  - Close-the-day runs at 21:00 (`notify/Reminders.kt:148`).
  - The day starts at 04:00 (`core/.../day/DayState.kt:64-67`).
  - "This week: X of Y" (`consistency_this_week`).
  - Launcher shortcut for snap-later (`ui/closeday/SnapShortcut.kt`).
  - The quick-calories row "Log N kcal" in Add food (`ui/add/AddFoodScreen.kt:296-307`).
  - Not verified: "late meal reminders fold into close-day" and the 1–2500 bound.

## Summary
12 proven findings, 1 suspected sub-point (ML Kit telemetry, H-3b). No Critical crash or data-loss path was found in these areas.

**High**
- H-1: in-app "Update Kalil" opens the stale 1.1.0 GitHub release, which cannot be installed.
- H-2: private vulnerability reporting is disabled, and the signing key is public.
- E-1: the instructions copied into every user's Claude say "Tomer… Hebrew UI, Bangkok time" and force Hebrew.
- E-2: Today's main meal action is always "Snap in Claude", and users without Claude are sent to the Play Store, against P13.
- E-3: no BMI or height check on the goal weight (25 kg minimum), and the minimum age is 16.

**Medium**
- E-4: the Welcome screen's primary button is Restore.
- E-5: companion sync can be set up but has no review side for strangers; the example uses "tomer/kalil-data".
- F-1: Hebrew copy is masculine-only.
- H-3: PRIVACY.md omits the default-on photo upload to GitHub, and probably ML Kit telemetry.

**Low**
- H-4: SECURITY.md overstates lock-screen privacy.
- F-2: d/M and 24-hour formats and week starts are hard-coded; metric only.
- H-5: internal D-/PR IDs in the CHANGELOG and downloads README; stale Open Food Facts User-Agent.
- F-3: small concatenation and OnePlus-copy leftovers.

The i18n/a11y engineering (string parity, plurals, lint gates, 48 dp targets, content descriptions, RTL) and the permission-denied paths are solid.
