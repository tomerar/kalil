# 013 the Kalil bubble + about + safer calculations: Goldfish review (STEP 0, T640)

**Date:** 2026-12-06 · **Branch:** `013-bubble-brand` (HEAD 30df29c, `android/` = `main` 0ab3219 = the 1.9.2 tree) ·
**Reviewer:** fresh context (EGM Goldfish style, `skills/egm-review/SKILL.md` applied by hand; no sub-agent tool in
this session, so the five stages were run as one pass with the zoom-out, comprehension, critic and implementation-
readiness questions in turn). **Read:** `specs/013-bubble-brand/{spec,plan,tasks,qa-flows,copy}.md`,
`docs/nutrition-method.md`, `.specify/memory/constitution.md` (IV), `docs/decisions.md` D-79, D-80, D-91, D-99…D-102,
`docs/risks.md` R72…R76, `docs/design-system.md` §N/§P/§Q and Part B §8, `docs/brand/bubble/README.md`, the art in
`docs/brand/bubble/chatgpt/` (looked at every mood and companion, incl. `companions/16.png`), `ops/brand-prompt.md`,
and the code under `android/`. No code was changed. No Gradle run.

**Verdict:** the scope holds. **No Room schema change and no backup format change are needed** (confirmed below). Two
S1 findings: (1) `planStart = profile.createdAt` gives the owner the early-weeks freeze after a reinstall + Merge
restore, which is exactly the "my numbers" promise of SC-C1; (2) the safety-check offers cannot be "journaled and
revertible" — the profile is not a journaled table, adding it means a new persisted `Area` value, and a journal group
named „בדיקת בטיחות“ would record the health answer by inference. Eleven S2 findings are mostly placements that sit
within 48 dp of a number (SC-B3), code the plan thinks is new but exists (About, the contrast test), generated files
the plan would hand-edit, and copy on the calc page that is not true in every case.

| Severity | Count |
|---|---|
| S1 data / safety / privacy | 2 |
| S2 major (wrong behaviour, a broken promise, a test that cannot pass as written) | 11 |
| S3 minor (ambiguity, wrong reference, missing copy, hardening) | 15 |
| S4 nit | 8 |
| **Total** | **36** (all accepted → Amendments A-1…A-36; 5 candidate findings rejected, see the end) |

## Data safety check (no schema / backup change — confirmed)
- `AdaptiveInput.planStart`, `NotEnoughReason`, `BubbleKind`, `SafetyAnswer`, `SafetyOffer`: in-memory only, never
  persisted as enums.
- `target_history.reason` gets a new **text** code `EARLY_WEEKS;…` (data-model: `reason (text)`). It travels in the
  backup as an opaque string; no contract field changes; the data repo and the coach context do not export it
  (`DataRepoExporter`, `CoachContextLoader` read targets, not reasons). `ALGORITHM_VERSION` stays 1 (G13-28).
- The safety card's dismissal and "check done" flag: `DeviceLocalStore` (`data/local/DeviceLocalStore.kt:55`,
  `noBackupFilesDir`) — device-only, not a backup or schema change.
- Profile writes from accepted offers use the existing `ProfileRepository.save` (`data/repo/ProfileRepository.kt:24`
  keeps `createdAt`); maintenance uses the existing `WeeklyTarget.startMaintenance` row. No new table, column or worker.
- Theme: `KalilThemeName` (stored by name) is unchanged; only the KALIL colours change.

## Findings

### G13-01 · S1 · `planStart = createdAt` freezes the owner's target after a reinstall + Merge restore
- **Where:** spec FR-C01 ("`planStart` is the logical day of the profile's `createdAt` … the owner's profile is older
  than 14 days, so for him nothing changes"); plan §4 ("a restored profile keeps its original `createdAt`"); R75; SC-C1.
- **Problem:** The owner reinstalls often (CLAUDE.md). A reinstall that onboards first and restores afterwards writes a
  **new** profile row (`SetupViewModel.kt:410-411`, `createdAt = now`). Merge restore is per id, newer `updatedAt` wins
  (`contracts/backup-format.md:229`); the profile id is the singleton `"profile"` (`ProfileEntities.kt:18`), so the
  fresh row wins and `createdAt` becomes the reinstall day. From then on `weekly` drops the first 14 days and returns
  `NotEnoughData` until day 28: his target stops learning for up to four weeks. Replace restore is fine (the backed-up
  entity is inserted whole, `BackupSerializer.kt:329`).
- **Fix:** `planStart` = the earliest of: the logical day of `profile.createdAt`, the earliest live `weight_entry`
  `logicalDay`, and the earliest live `target_history.weekStart`. A new user has none older than the profile, so the
  rule is unchanged for them; anyone with real history keeps learning. Tests: (a) new profile → day 27/28 as SC-C2;
  (b) profile `createdAt` = today but weights from 60 days ago (the Merge case) → identical to `planStart = null`;
  (c) Replace restore. R75's prevention line is updated.

### G13-02 · S1 · Safety offers cannot go through the change journal, and a journaled label would store the answer
- **Where:** spec FR-C03 ("The offer goes through ChangeWriter and is journaled and revertible"); plan §4 ("one
  `ChangeWriter` group, `Source.USER`, label „בדיקת בטיחות“, revertible from „שינויים“"); copy `safety_journal`;
  F75 G1/M1/R1; T647.
- **Problem:**
  1. The profile is not a journaled table: `JournalTables.ALL` (`core/journal/JournalTables.kt:32-47`) has food, water,
     weight, workouts, day state, fasts, check-ins, medication and meal windows only; `Area` is
     `{FOOD, WATER, WEIGHT, MOVEMENT, DAY, MED}` and is **stored by name** (`core/journal/Journal.kt:5-10`). Journaling
     the profile means a new persisted enum value, new summary sentences and a revert hook — out of scope (no new enum
     value, ponytail).
  2. `Source.USER` does not exist (`Source { APP, NOTIFICATION, CLAUDE, HEALTH_CONNECT, WIDGET, SHORTCUT }`, `:18`).
  3. `ChangeHint` has no free label (`data/journal/ChangeWriter.kt:39-46`).
  4. Privacy: a 30-day journal group "Safety check: protein 130 → 75 g" says "kidney disease"; "Safety check: mode →
     maintain" says "pregnant". SC-C4 would pass its grep and still store the answer by inference.
- **Fix:** An accepted offer is applied with the **existing** writers: pace/floor/protein through `ProfileRepository.save`
  (as Settings › „היעד שלי“ saves today), maintenance through the Progress path (`ProgressViewModel.kt:115-116`:
  `profiles.save(mode = MAINTENANCE)` + `weekly.startMaintenance()`). Before applying, the screen shows before → after.
  After applying, the result screen offers „בטל“, which restores the before-snapshot held in the ViewModel's memory
  (profile row; for maintenance also the `target_history` row `startMaintenance` wrote: restore its previous content,
  or tombstone it if it was new). Nothing is labelled „בדיקת בטיחות“ anywhere; the key `safety_journal` is dropped.
  Changes stay editable in Settings › „היעד שלי“. F75 R1 = "„בטל“ on the result screen restores the profile and the
  target row"; F75 M1 = "one combined apply, one undo".

### G13-03 · S2 · Area-header bubbles on Food, Weight and Progress sit within 48 dp of numbers
- **Where:** FR-B05 row "Area screen header (Food, Water, Weight, Movement, Progress, Fasting, …) SMALL"; SC-B3.
- **Problem:** Food: `FoodTopBar` is followed by `DayHeader`, which shows „היום · 1,030 קק״ל“, 12 dp below
  (`ui/food/FoodDayScreen.kt:270-271`, `:452`). Weight: the trend chart (kg) is the first item, 8 dp under the bar
  (`ui/areas/AreaScreens.kt:171`). Progress: the weight tab starts with the chart and the summary
  (`ui/progress/ProgressScreen.kt:209-211`). Each violates SC-B3.
- **Fix:** No header bubble on Food, Weight or Progress. Header SMALL stays on Water (its `DayHeader` has
  `withKcal = false`), Movement (steps are not a banned number), Settings › „גיבוי“, Settings › „אימונים“ (the Health
  section lives there, G13-20) and Settings › „היום שלי“ (fasting). **One-per-screen rule:** when an empty-state bubble
  shows, the header bubble hides. Empty states: Weight with no weigh-ins → WEIGHT LARGE; Progress insights with nothing
  yet → PROGRESS LARGE; Food day with no entries → FOOD **MEDIUM** as a list item after the meals with 48 dp padding
  above and below (keeps `HEADER_ITEMS`, stays ≥ 48 dp from `DayHeader` and `DayTotals`). See `placement-map.md`.

### G13-04 · S2 · Onboarding: the profile and goal steps are full of numbers
- **Where:** FR-B05 "Onboarding steps (first run): WELCOME → MORNING → NICE_JOB on the last step, LARGE".
- **Problem:** The PROFILE route is `SetupScreen` (step 0: height, weight, birth year; step 1: goal, pace, target
  preview kcal, BMI ask) (`ui/onboarding/SetupScreen.kt:100`). A bubble there is next to weight/calorie/BMI.
- **Fix:** Welcome (`RestoreScreen`, `OnboardingStep.WELCOME`) → WELCOME LARGE (+ wordmark and tagline, FR-B07); Day
  step → MORNING LARGE; Photo step (the last, `ClaudeFoodStep`) → NICE_JOB LARGE; Folder, Profile/Goal, Reminders and
  the safety step → none.

### G13-05 · S2 · The onboarding safety step has no profile to offer changes to, and the setup draft persists state
- **Where:** FR-C03 "once, in onboarding before the target screen"; plan §4 ("in-memory state only, never in
  `SavedStateHandle`").
- **Problem:** Before the goal step there is no profile row, so "offer Maintenance / protein 0.8 g/kg" has nothing to
  apply to; `SetupUiState` has no `mode` or protein field. `SetupViewModel` writes a `SetupDraft` into
  `SavedStateHandle` (`ui/onboarding/SetupViewModel.kt:105-119`, `:142`): a safety step inside `SetupViewModel` would
  invite adding the answers to the draft. `SetupRoute` is also reused for Settings › „היעד שלי“ (`SettingsScreen.kt:382-395`).
- **Fix:** The onboarding safety step runs **right after the profile is saved**: `OnboardingSetupRoute`'s `onDone`
  goes to the safety step, then to `OnboardingDayRoute`. It applies offers to the saved profile with the same applier
  as Settings and the home card (one code path). Its own `SafetyCheckViewModel` without `SavedStateHandle`; no
  `rememberSaveable`, no navigation argument and no `Bundle` holds an answer (process death restarts the check). Never
  shown when `SetupRoute` runs in editing mode. Finishing it (any answer) writes only `safetyCheckDone = true` to
  `DeviceLocalStore`, which also suppresses the existing-user card. Logged as a question (#5).

### G13-06 · S2 · More › About already exists and carries things that must not be lost
- **Where:** plan §3 ("`MoreScreen.kt` gets a new `MoreItem.ABOUT`").
- **Problem:** `MoreItem.ABOUT` exists (`ui/more/MoreScreen.kt:71`, label `more_about` :94); `MoreRoute` opens an
  `AlertDialog` with `AboutSection()` (:150-160), which holds the version, „מה חדש“, the private crash-report share
  (D-93), the food-bank data credits (MoH/USDA attribution, 006 A-22) and the Snap-loop diagnostics
  (`ui/settings/WhatsNew.kt:115-137`). `AboutSection()` is also used in Settings (`SettingsScreen.kt:481`).
- **Fix:** Reuse the row (label → `about_row` „על קליל“). Replace the dialog with a destination `AboutDest(section: String? = null)`
  (`KalilApp.kt:891` today: `ABOUT -> Unit`). Page 1 „מה זה קליל“ ends with the existing `AboutSection()` content
  unchanged. Settings keeps `AboutSection()` as it is.

### G13-07 · S2 · "Your data stays on your phone" is not true when Claude sync is on
- **Where:** FR-I01 page 1; copy `about_what_body`.
- **Problem:** With the Claude companion / data repo switched on, day data leaves the phone (`sync/DataRepoExporter.kt`;
  medication data never does, D-79). An absolute claim on the page that explains Kalil is a broken promise.
- **Fix:** he: „…בלי פרסומות, בלי חשבון — הנתונים שלך נשארים בטלפון ובגיבוי שלך, ויוצאים מהם רק אם חיברת את Claude בעצמך.…“
  en: "…No ads, no account — your data stays on your phone and in your own backup, and leaves only if you connect
  Claude yourself.…" (A-7 has the full strings).

### G13-08 · S2 · `EARLY_WEEKS` has three readers and a stored code; its condition is undefined
- **Where:** FR-C01; plan §4 ("`NotEnoughData(..., reason = EARLY_WEEKS)`").
- **Problem:** `NotEnoughData` is read by `Reason.notEnough` (stored in `target_history.reason`,
  `target/WeeklyTarget.kt:209-211`), the weekly notification (`target/WeeklyTargetWorker.kt:70-77`) and Progress's
  `reasonText` (`ui/progress/ProgressScreen.kt:622-644`, which prints an unknown code raw). "Under `MIN_HISTORY_DAYS`
  because of the skip" also does not say what happens when weigh-ins are missing in week 3.
- **Fix:** `reason = EARLY_WEEKS` iff the result is `NotEnoughData`, `planStart != null` and
  `today < planStart + EARLY_SKIP_DAYS + MIN_HISTORY_DAYS` (day 28). It takes precedence over `NO_WEIGH_INS`. Stored code
  `EARLY_WEEKS;weighins=…;complete=…;required=…;history=…` (same keys). Notification text and Progress line use a new
  key `reason_early_weeks` = the text of `calc_early`. Default `DATA` keeps every other caller unchanged.

### G13-09 · S2 · The theme files are generated, KALIL has six schemes, and the contrast test exists
- **Where:** plan §3 Theme ("`Color.kt` gets `BrandInk`…", "A new `ThemeContrastTest`"); FR-B06 ("light and dark").
- **Problem:** `ui/theme/Color.kt:1` and `ui/theme/KalilSchemes.kt:1` say "GENERATED by android/tools/gen-colors.mjs —
  do not edit by hand". KALIL has STANDARD/MEDIUM/HIGH contrast × light/dark (`KalilSchemes.kt:14-19`). The AA test
  exists: `ThemeQualityTest` "F14_G3 30 schemes – text pairs reach AA" (`app/src/test/.../ui/theme/ThemeQualityTest.kt:25`),
  plus the data-colour tests (:46, :57, :74).
- **Fix:** Put the brand overrides (primary/onPrimary/surface/containers) for all six KALIL schemes in
  `tools/gen-colors.mjs` and regenerate both files; brand tokens `BrandInk/BrandCream/BrandMint/BrandNight` are emitted by
  the generator. Extend `ThemeQualityTest` (add "mint never text on cream" and the brand pairs); no new test class.
  MEDIUM/HIGH keep their stronger pairs (they must not drop below their STANDARD contrast). `KalilDataColors.kt` is not
  touched.

### G13-10 · S2 · Parts of „איך קליל מחשבת“ are not always true
- **Where:** copy §2 `calc_floor`, `calc_weekly`, `calc_protein`, `calc_deficit`; FR-I01 page 2; `docs/nutrition-method.md` §1.4, §2.
- **Problem:**
  - `calc_floor` "never goes below {floor}": with D-91, when floor ≥ maintenance the target **is** maintenance, below
    the floor (`SafeTarget.of`, `core/target/SafeTarget.kt:24-29`).
  - `calc_weekly` "at most 150 a week": the clamp gives way when it would make the deficit bigger than the safe pace
    (`AdaptiveTdee.kt:96`, reason `PACE`), so the target can rise by more.
  - `calc_protein` "1.6 g per kg of goal weight": the stored `proteinTargetG` is set once at onboarding
    (`SetupViewModel.kt:420`), is not recomputed when the goal changes, and the kidney offer changes it.
  - `calc_deficit`: after the floor/maintenance the real deficit is `TargetResult.deficitKcal`, not the pace deficit.
  - After a weekly update the maintenance in effect is the learned estimate (`CurrentTarget.kt:30-31`), not the formula.
  - Sick/Travel/Break days never teach the learning (`WeeklyTarget.kt:190-193`), not said anywhere.
- **Fix:** New copy (A-10): `calc_at_maintenance` (floor ≥ maintenance), `calc_weekly` reworded ("usually at most 150 …
  faster only to keep the pace safe"), `calc_protein_set` (stored ≠ the 1.6 rule → "your protein target is {protein} g
  a day; the starting rule is 1.6 g per kg of goal weight"), `calc_learned` ("after learning from you: about {estimate}
  a day keeps your weight stable"), `calc_rest_days`. Values: BMR and formula maintenance from
  `CurrentTarget.initial` with the latest weight; deficit = `TargetResult.deficitKcal`; target = `CurrentTarget.kcal`;
  learned estimate = latest live `target_history.estimatedTdee`. The page computes nothing new.

### G13-11 · S2 · The pregnancy offer is one-way
- **Where:** FR-C03 Pregnant → Maintenance; F75 G1/R1.
- **Problem:** Nothing in the app sets `Mode.LOSS` again: Settings › „היעד שלי“ saves without touching `mode`
  (`SetupViewModel.kt:399-409`), and only Progress's goal-reached card sets MAINTENANCE (`ProgressViewModel.kt:115`).
  Once accepted, the only way back is the undo of G13-02.
- **Fix:** In 1.9.3 the result screen's „בטל“ (G13-02) is the way back, and the pregnancy explanation says the choice
  can be changed later by running „בדיקת בטיחות“ again and choosing "none of these", which offers „חזרה לירידה במשקל“
  only when the profile is in MAINTENANCE and the goal is below the trend. That is one more `SafetyOffer`
  (`BackToLoss`), reusing the same applier. Logged as a question (#6).

### G13-12 · S2 · SC-C4 checks four places; answers can leak through more
- **Where:** SC-C4, F75 S1, tasks T647.
- **Problem:** Answers can also survive in a `rememberSaveable` bundle, a navigation argument, any ViewModel's
  `SavedStateHandle`, a log line, the change journal, the coach context, the data-repo export, the widget data, or a
  crash report built from state (`toString()` of a data class).
- **Fix:** The S1 test runs every path (each answer, combinations, decline, accept, process death via Robolectric
  `recreate()`) and then searches for every `SafetyAnswer` name and every answer label (he + en) in: all Room tables
  (incl. `change_journal`), the DataStore files, the `DeviceLocalStore` directory, the saved-instance `Bundle`, the backup
  JSON, the data-repo export, the coach context JSON and the crash log. `SafetyAnswer` and the UI state override
  `toString()` to a fixed text without answers.

### G13-13 · S2 · Celebrations draw over Today's numbers; one of them is a weight event
- **Where:** FR-B05 "Existing „יפה מאוד“ moments (milestones, week done) → NICE_JOB MEDIUM".
- **Problem:** The only such moment is `Celebration` (`ui/components/Celebration.kt:35`), an overlay drawn at the top of
  Today (`TodayScreen.kt:348`) over the hero ring and its kcal. `Milestone.NEW_LOW` is "your trend just hit its lowest"
  — a face reacting to a weight number is what D-100 forbids. "Week done" has no other screen (the Weekly Story is full
  of numbers).
- **Fix:** No bubble on celebrations. NICE_JOB is used on the last onboarding step only (and the brand row, G13-22).

### G13-14 · S3 · The splash has no SplashScreen setup today; the blink needs limits
- **Where:** plan §3 Splash ("`themes.xml` keeps the `Theme.SplashScreen` setup"); FR-B03.
- **Problem:** `res/values/themes.xml:4` is `Theme.Kalil` (AppCompat) with `windowBackground` only; there is no
  `core-splashscreen` dependency; `minSdk = 29` (`app/build.gradle.kts:79`).
- **Fix:** Add `res/values-v31/themes.xml` with `android:windowSplashScreenBackground` = ink (no new library; API 29–30
  keep `windowBackground`). The blink overlay shows only on a cold start from the launcher (`ACTION_MAIN` +
  `CATEGORY_LAUNCHER`), never from a notification, shortcut, tile, widget or deep link (so never on a medication
  start); it lasts ≤ 500 ms in total, never consumes touches, and is skipped under reduce-motion and during onboarding
  (the Welcome already shows WELCOME).

### G13-15 · S3 · "Settings › יעדים" does not exist
- **Where:** FR-C03 ("Settings › יעדים › „בדיקת בטיחות“"), FR-I02 ("Settings › target"), plan §3 Links.
- **Problem:** The place is Settings › „היעד שלי“ (`SettingsPlace.GOAL`, `hub_goal_title`), which renders `SetupRoute` in
  editing mode (`SettingsScreen.kt:382-395`) — no row list exists there.
- **Fix:** In editing mode only, the goal step shows two text buttons (48 dp) under the target preview: „איך זה מחושב?“
  and „בדיקת בטיחות“. No new screen pattern.

### G13-16 · S3 · The close-day sheet shows kcal chips
- **Where:** FR-B05 "Close-day confirmation sheet → CLOSED MEDIUM".
- **Problem:** Each open meal row has size chips „קלה · 320“ (`ui/closeday/CloseDaySheet.kt:314-335`).
- **Fix:** CLOSED MEDIUM at the title's start side only while the sheet has no open-meal rows and no pending photos (the
  "all logged" state, `close_day_all_logged`).

### G13-17 · S3 · The craving sheet shows kcal under its title
- **Where:** FR-B05 "Craving flow → CRAVING MEDIUM".
- **Problem:** `SnackSheet` puts „נשארו {kcal}“ right under the title and snack rows with kcal
  (`ui/today/HabitCards.kt:241-262`).
- **Fix:** CRAVING MEDIUM only in the 10-minute wait state, beside the countdown, and only when no kcal text is within
  48 dp (the SC-B3 test covers "planned snacks + coach row" and "no snacks").

### G13-18 · S3 · There is no "Claude import while it reads" moment
- **Where:** FR-B05 "Claude import while it reads → THINKING MEDIUM".
- **Problem:** The import parses the shared text at once; `ClaudeMealScreen` shows the result with kcal
  (`ui/claudemeal/ClaudeMealScreen.kt:128`). Adding a "reading" state adds a step.
- **Fix:** THINKING LARGE goes to the Claude feed's empty state (`ui/claude/ClaudeFeedScreen.kt:293`,
  `feed_empty_title`); the import's problem screen (`ClaudeMealScreen.kt:336`, no numbers) shows OOPS MEDIUM.

### G13-19 · S3 · Food search with no result: no bubble
- **Where:** FR-B05 empty states "food search with no result → THINKING".
- **Problem:** The keyboard is open, the quick-calories row shows kcal for a number query, the meal tray shows kcal, and
  a LARGE bubble pushes the "not found" routes down (P10 tap budgets) (`ui/add/AddFoodScreen.kt:395-430`).
- **Fix:** None there. THINKING is placed per G13-18.

### G13-20 · S3 · Fasting and "בריאות ושעון" are not screens
- **Where:** FR-B05 header list.
- **Problem:** More › „צום“ opens Settings › „היום שלי“ (`KalilApp.kt:879-886`); there is no fasting area. The Health
  section lives inside Settings › „אימונים“ (`placeOf`, `SettingsScreen.kt:78-85`).
- **Fix:** FASTING SMALL on the Settings › „היום שלי“ place title; WATCH SMALL on the Settings › „אימונים“ place title.

### G13-21 · S3 · Life modes: where "the mode's card" is, and the BREAK art
- **Where:** FR-B05 "Life modes: sick day / break → SICK_DAY / BREAK MEDIUM, in the mode's card".
- **Problem:** The card is Today's CALM hero (`TodayScreen.kt:1381-1389`, `SpotlightTile` with the `SelfImprovement`
  icon), shown for Sick and Break (targets hidden, no numbers); Travel keeps the normal hero. Today is otherwise
  bubble-free. `companions/30.png` is a suitcase, which reads as Travel.
- **Fix:** SICK_DAY / BREAK MEDIUM replace the CALM hero's icon — the only Today placement — and hide while Today shows
  the medication card (P13) or when a number is within 48 dp. BREAK uses `moods/draft_12.png` (SLEEPY, calm); the suitcase
  is not exported. Travel: none. Logged as a question (#8).

### G13-22 · S3 · The brand page's mood row breaks "one per screen"
- **Where:** FR-I01 page 3 ("the bubble's moods in a row"), P16, design-system §Q.
- **Problem:** Two rules disagree.
- **Fix:** „על המותג“ is the one written exception: a static row (no float, no pulse) of the eight moods, decorative,
  no numbers on the page. §Q gets the exception line (T649).

### G13-23 · S3 · The Constants table names constants that do not exist or are private
- **Where:** `docs/nutrition-method.md` › Constants; plan §4 ("path via a Gradle test resource copy").
- **Problem:** The Mifflin factors are `private` in `object Bmr` (`core/target/TargetCalculator.kt:20-25`), not
  `TargetCalculator.KG…`; `PROTEIN_G_PER_KG` (:74) and `KEEP`/`NEW` (`AdaptiveTdee.kt:84-85`) are private. Rows with two
  values (`1000–3000`, `0.7 / 0.3`, the activity factors, `0.5 / 1800`) need a parse rule.
- **Fix:** `where` = `Bmr.KG`, `Bmr.CM`, `Bmr.AGE`, `Bmr.MALE`, `Bmr.FEMALE`; those and `PROTEIN_G_PER_KG`, `KEEP`,
  `NEW` become `internal`. Multi-value cells split on `–` or ` / ` in the order of the `where` list (`ActivityLevel` in
  enum order; `SafetyCheck.BF_MAX_PACE`, `SafetyCheck.BF_MIN_FLOOR`). The test reads the file through a system property,
  as `kalil.bankCsv` does (`core/build.gradle.kts:25-31`, 006 A-17), with `inputs.file`.

### G13-24 · S3 · `docs/nutrition-method.md` contradicts itself and the code in small places
- **Problem:** §1.4 "the target is never below the floor" vs §1.5/D-91; §1.4 the floor default applies to new
  profiles only (older ones may hold 1,500, `ProfileEntities.kt:28`); §2 "at most 150" vs the PACE exception; §2 omits that
  Sick/Travel/Break days are excluded; §4 protein is the stored value.
- **Fix:** Edit those lines (done with A-24 in T648, before the constants test is written).

### G13-25 · S3 · The dietitian-claim ban must catch the spellings
- **Where:** R74 ("CopyLintTest bans „מאושר ע״י“").
- **Fix:** Ban (he + en, case-insensitive, in strings, copy.md and the What's new array): `מאושר ע״י`, `מאושר ע"י`,
  `מאושר ע'י`, `מאושר על ידי`, `באישור דיאטנ`, `approved by`, `dietitian-approved`, `dietitian approved`,
  `endorsed by`. It must not flag `calc_disclaimer` ("talk to a doctor or dietitian"). Lifted only when the Review in
  `docs/nutrition-method.md` is signed.

### G13-26 · S3 · „על המותג“ says the bubble disappears when numbers are on screen
- **Where:** copy `about_brand_body`.
- **Problem:** Water and Movement show numbers and a header bubble; the rule is "never next to a number".
- **Fix:** he „…היא שמחה איתך, אף פעם לא כועסת, ולא יושבת ליד מספרים.“ en "…happy with you, never angry, and never
  sits next to a number."

### G13-27 · S3 · The setSmallIcon list and the medication glyph test
- **Where:** plan §3 Notifications; F71 E2; FR-B02.
- **Problem:** 21 `setSmallIcon` calls in 11 files (not only `notify/*.kt`); medication uses four of them, two in
  public versions (`notify/MedActionReceiver.kt:277,281`, `notify/MedAlarmPlanner.kt:291,295`). The quick-settings tile
  uses `android:icon="@drawable/ic_stat_kalil"` (`AndroidManifest.xml:183`). No widget glyph exists; no large icon is set
  except the Claude meal photo (`ClaudeNotifier.kt:210`).
- **Fix:** List in `placement-map.md` §3. F71 E2 asserts the small icon of the main **and** the public notification of
  every medication builder is `ic_stat_plain`, and that no other builder uses it. "Widget glyph" and "large icon" are no-ops.

### G13-28 · S3 · SC-C1 must also pin the stored rows
- **Where:** SC-C1, tasks rules ("SC-C1 golden first").
- **Fix:** Two goldens before T646 touches code: the `:core` one (60-day fixture → `AdaptiveResult` list) and an app
  one (`WeeklyTarget.runIfDue` over the same fixture → the `target_history` rows: target, estimate, reason text,
  `algorithmVersion`). `ALGORITHM_VERSION` stays 1 (`WeeklyTarget.kt:196`). Both replay with `planStart` null, 400 days
  ago, and the G13-01 Merge case.

### G13-29 · S4 · REMINDERS art is not placed
- **Fix:** Export only placed kinds (REMINDERS and the suitcase stay in `docs/`), saving APK size (SC-B5).

### G13-30 · S4 · Kalil's grammatical gender
- **Problem:** „איך קליל מחשבת“ (feminine) vs „הוא מסביר איך הוא מחשב“, „קליל מתחיל“, „קליל יתקן“ (masculine).
- **Fix:** Masculine everywhere: „איך קליל מחשב“. Logged as a question (#9).

### G13-31 · S4 · Asset facts for the export script
- **Fix:** The moods are 1254² (not 1024²); companions and icons 1024². Delete `res/drawable/ic_stat_kalil.xml` when the
  per-density WebPs land. `ic_stat_plain` is derived in the script by filling the face holes (alpha flood fill from
  outside), never by editing a source. Besides the script's own 1.5 MB budget, T652 measures the beta APK against
  1.9.2-beta.116 (21,236,196 bytes).

### G13-32 · S4 · The existing-user card after a reinstall
- **Fix:** `DeviceLocalStore` is device-only, so after a reinstall the card shows once more. Accepted as is (one ✕).

### G13-33 · S4 · Sedentary default and the edit path
- **Fix:** Editing loads the stored level (`SetupViewModel.kt:205`, `:234`); a test pins "editing a LIGHT profile keeps
  LIGHT" next to the default test.

### G13-34 · S4 · "Day 28"
- **Fix:** Day 0 = `planStart`. `weekly(today = planStart + 27)` → `EARLY_WEEKS`; `+ 28` with full data → `Updated`.
  In the app the first update is the first weekly run on or after day 28 (`runIfDue` is weekly).

### G13-35 · S4 · Design-system §8 says empty states have no illustration
- **Fix:** `EmptyState` gets an optional `bubble: BubbleKind? = null` (reuse, no new component); design-system Part B §8
  points to §Q (T649).

### G13-36 · S4 · No bubble on the safety-check screens
- **Fix:** Health screens stay plain (P13 spirit), like medication screens.

## Rejected candidate findings
- **R-a: the sedentary default changes existing profiles.** Rejected: editing loads the stored level (G13-33).
- **R-b: `EARLY_WEEKS` needs a schema change.** Rejected: `target_history.reason` is text.
- **R-c: Replace restore resets `createdAt`.** Rejected: the whole entity is restored (`BackupSerializer.kt:329`);
  only Merge after onboarding loses it (G13-01).
- **R-d: companion 14 (THINKING) looks sceptical.** Rejected: owner-approved art, used only on the empty Claude feed.
- **R-e: the OOPS mood (draft_06) looks sad.** Rejected: it is a surprised "o", not sad or angry.

## Plan references checked against the code
See `specs/013-bubble-brand/plan.md` (each fixed line says "re-checked T640") and `placement-map.md`.
