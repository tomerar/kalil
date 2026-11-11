# EGM drift report: 1.3.0 (main@9617661), 2026-11-09 (architect)

Method: EGM `egm-drift-report`, run by fresh-context reviewers. Only differences are listed. The 55 SM-*
findings are tracked separately in `state-machines-2026-11-09.md` and are not repeated here.

**Binding for the builder:** every S2/S3 item below is fixed in v1.4.0 under **T453**. Every DOC item is fixed in
the doc under **T410b / T453**.

Paths: A = `android/app/src/main/kotlin/app/kalil/`, C = `android/core/src/main/kotlin/app/kalil/core/`.

## Part 1: specs/001-mvp-core

### Code drift

**S2 (user-visible)**

- **DR-01 · Fasting and trend missing from Claude's files** (contract `data-repo-layout`)
  - The day file never fills `fasting`, `trendKg` or `meals[].checkIn`, and `fasting` is typed `String?` instead of `{mode, window, status}`.
  - `profile.json` has no fasting config, and `state/now.json` has no timers. Evidence: `A/sync/DataRepoExporter.kt:52-66, 87, 117, 338-366`.
  - Effect: Claude can't give fasting nudges, trend reviews or check-in patterns.
  - Fix: fill these fields, and add a contract test that every field is present.
- **DR-02 · Notification intensity setting missing** (FR-086)
  - There is no Calm/Normal/Intense setting, and nothing writes `notificationIntensity`. It is only read in `A/notify/ClaudeNotifier.kt:122`.
  - Fix: add the setting in Settings › Reminders, with a pure rule in `:core` that scales the water interval and micro-workouts per day. Route it through NotificationGate (G16).
- **DR-03 · Coach notes never shown** (US7 #4)
  - `memory/coach-notes.md` is pulled but no screen shows it.
  - Fix: a "Claude's current focus" card at the top of the Claude feed.
- **DR-04 · No way to recover deleted items** (FR-008, "recoverable 30 days")
  - The only recovery is the Undo snackbar.
  - Fix: a "Recently deleted" list (Settings and the Diary menu) showing the last 30 days of tombstones, with Restore. It goes through G20 Undo semantics (new updatedAt). This fits P9.
- **DR-05 · No fast history and no fasting streak** (FR-034, US4 #6)
  - There is no per-fast history (planned vs actual), and `StreakChip` is unused.
  - Fix: a fast history list and a fasting streak. Broken early fasts never count against it (D-57). Do it with T430/T445.

**S3 (latent)**

- **DR-06 · Walk reminder ignores pace** (FR-020)
  - The walk reminder fires at a fixed time with no "on track" rule, and the decision is made in `:app` (`A/movement/MovementAlarms.kt:169-179`).
  - Fix: add `stepsOnTrack(now, goal, window)` to `C/reminders/ReminderRules`, test-first.
- **DR-07 · No notice when exact alarms are denied.** Add a notice with a fix button (API 31–32; together with SM-T-16).
- **DR-08 · Restore doesn't suggest the newest source.** It should suggest the newest `exportedAt` across sources (folder per app id, GitHub, safety copies); include this in G2's restore list.
- **DR-09 · Calculations outside `:core`.**
  - The target resolution in `A/domain/CurrentTarget.kt:12` moves to `:core`.
  - The day file `complete` flag uses `markedComplete` only (`DataRepoExporter.kt:363-365`). Export `AdaptiveTdee.isComplete` instead, so Claude and the algorithm agree.
- **DR-10 · Clock bypasses.** These calls replace the injected `DayClock` and become logical-day aware:
  - `A/ui/progress/ProgressViewModel.kt:80` (`LocalDate.now()`)
  - `A/ui/claudemeal/ClaudeFoodViewModel.kt:38`
  - `A/ui/today/TodayScreen.kt:122`
  - `A/ui/settings/BackupSettings.kt:69`
- **DR-11 · Coach memory files never read.**
  - `memory/insights.md` and `decisions.md` are never read, although the contract says the app reads them.
  - Fix: narrow the contract to coach-notes and food-knowledge, the files the app actually uses.
- **DR-12 · Cleanup.**
  - Delete `android/app/src/test/resources/fixtures/gemini/*` (no test uses it).
  - Delete the stale "hard purge after 30 days" comment in `A/data/entity/FoodEntities.kt:34`, which contradicts D-40.
  - Do this together with SM-F-17.

### Doc drift (code is right, doc is stale)

- **DD-01 · spec.md**
  - Bring it in line with D-52: Gemini, the in-app coach, and pending photo analysis.
  - The adaptive target is clamped only downward (`C/target/AdaptiveTdee.kt:85`, tested). The doc must say "−150 per week, no upward clamp beyond pace".
  - Update Status and the Release Mapping.
- **DD-02 · data-model.md**
  - The AI key and photos-for-analysis are gone.
  - Movement settings live in `reminder_config.scheduleJson` of the WORKOUT/WALK rows; document that.
- **DD-03 · plan.md**
  - §3 AI layer (D-52).
  - Source tree (`habits/InsightStats.kt`; tests under `src/test`, Robolectric).
  - JDK 21 (D-25) and versionCode `base*1000+n` (D-24).
  - Alpha, beta and local release channels (D-43, D-44, D-50).
  - L4 photos.
- **DD-04 · tasks.md**
  - Mark T041–T044, T046 and T089 "retired by D-52 (T354)".
  - T006–T008 (D-24, D-25, D-43…D-45, D-50).
  - T047's path is `src/test/.../LoggingFlowTest.kt`.
  - T090 runs at 21:00 (D-38).
- **DD-05 · tasks-qa.md** — mark T102 `FakeAiProvider`, T106 photo/AI and T110 R03 retired.
- **DD-06 · qa-flows.md** — the header should list 7 shapes, including U (first-time, D-48).
- **DD-07 · backup-format.md**
  - Mark the AI settings deprecated (still written, ignored).
  - `appearance` lives inside `data`.
  - Fold in G1–G4 / G29.
- **DD-08 · data-repo-layout.md** — the weekly narrative now arrives as an outbox message (`weekly-story-<Monday>`); photos are legacy.
- **DD-09 · claude-meal-share.md**
  - Mark which behaviour is 1.3 and which is 1.4.
  - Move the Validation table in from `ai-food-analysis.md`.
  - Mark `ai-food-analysis.md` as superseded.
- **DD-10 · Other stale docs** — `quickstart.md` §3 (Gemini key), `research.md` D4, and the Gemini flow and AI settings in `ux-flows.md`.

QA coverage: no drift. All 195 cases in qa-flows have a matching test ID (checked by script).

## Part 2: specs/002-design-refresh, 003-easy-mode, the skill and ux-flows

### Code drift

**S2 (user-visible)**

- **DR-20 · `ClaudeMealParserTest` is red on main** — fix it first in T453.
  - The test asserts 5 ```kalil blocks ("template + 4 examples", `android/core/src/test/kotlin/app/kalil/core/claude/ClaudeMealParserTest.kt:21`). Since the latte example (66ab225), SKILL.md has 6.
  - Fix: derive the expected count from the file (≥ 6), and assert the drink example's fields.
  - Note: skill version c changed the example refs to `ex-…` and the latte `drink` to `coffee_milk`.
- **DR-21 · A correction becomes a second meal.**
  - The 1.3 parser ignores `ref`, and the fingerprint covers the whole object, so a corrected block counts as new and is logged twice. The test "a corrected one is new" locks this behaviour in.
  - Fixed by T420b (G10). Update that test to the G10 rules.
  - Until 1.4 ships, the skill README tells the owner to delete the first meal.
- **DR-22 · Drinks from Claude don't count as fluids.**
  - `drink` and `ml` are dropped. "כוס מים" from Claude becomes a 0-kcal *food* entry.
  - Fixed by T420b + T414b (G13): a pure-water item creates a water_entry only, with no food entry.

**S3 (latent)**

- **DR-23 · Hidden fat is ignored or double-counted.**
  - `hiddenFatLikely` is parsed but never used, so the hidden-fat chips start at NONE.
  - Claude already includes the oil it assumed (for example "הנחתי כף שמן"), so adding a chip double-counts it.
  - Fix: when the flag is true, show "השמן כבר כלול בהערכה" and don't preselect any chip.
- **DR-24 · Import validation gaps.**
  - Missing `confidence` → treat as LOW and flag it. Today `Confidence.of(null)` returns HIGH.
  - `unit` → validate against the contract list; unknown units are shown as `serving`, not "pieces".
  - `NutritionValidator.flags()` → add the `P+C+F>0` guard, so 2-kcal black coffee isn't flagged.
- **DR-25 · Claude tab shown while half set up (P6).** It shows only when the token is valid and at least one review has synced. Otherwise Settings shows a setup card.
- **DR-26 · Dead "פתח את Claude" button (P3/P4).** If neither Claude nor the Play Store opens, show a plain message.
- **DR-27 · Gemini leftovers.**
  - Remove the export heading "## Coach (Gemini)" (`core/coach/WeeklySummaryStats.kt:66`).
  - Remove `DEFAULT_GEMINI_MODEL` and `GEMINI_MODEL`; the backup fields stay, deprecated (SM-F-17).
  - Remove the stale comments.
  - Remove the 12 unused strings (`ring_log`, `ring_move`, `action_set_up_now`, `action_try_again`, `story_title`, `live_kitchen_text`, `backup_last_success`, …).
- **DR-28 · Today has no Claude preview.** The "latest Claude note" spotlight is never set, and `Spotlight.ClaudeNote -> Unit` renders nothing. Fill and render it (ux-flows §2.6).
- **DR-29 · Haptics.** These are defined but never played. Wire them:
  - `LONG_PRESS`: FAB, ring long-press, and selection mode (T405).
  - `GESTURE_END`: swipe-delete and sheet settle.
  - `CLOCK_TICK`: time pickers and fasting edit.
- **DR-30 · Value spring and numbers.**
  - The water tile fill should animate with the value spring.
  - Hero and tile numbers should animate.
  - Replace the ad-hoc `tween(900)` and `keyframes` with KalilMotion specs.
  - Add compact numbers ("8 אלף" / "8k", design-system §G).
- **DR-31 · Detail sheets missing for tiles** (US-D3 #4; T215 is ticked).
  - Tiles should open a "today + 7-day sparkline" sheet: water, weight, steps, workouts and micro.
  - Implement it with T414c (drinks timeline) and the shared sheet pattern.
  - **Fixed in v1.4.1 (T461):** water (T414c) plus weight, steps, workouts and quick exercises open a "today + 7 days"
    sheet (`:core` `WeekSeries`, shared `ui/components/WeekSparkline`); each sheet's action keeps the 1.4.0 tile tap.
- **DR-32 · Header.**
  - Add a time-of-day greeting.
  - Use `StreakChip`: logging streak, plus the fasting streak from DR-05.
- **DR-33 · Fasting hero.**
  - Build the split hero (timer + ring) with editable start and end times (US-D6). Today it reuses `FastingCard`, and `FastingTimer` is preview-only.
  - Live Update segments per preset (bonus feature, API 36).
- **DR-34 · Shipping and polish.**
  - Ship the Baseline Profile (`baseline-prof.txt`, FR-D12).
  - Add the shared element from the Claude card to its detail (US-D5 #1).
  - Remove the true-black toggle (002 clarification).
- **DR-35 · ux-flows leftovers.**
  - Show the 2-second highlight after a log (`KalilMotion.HIGHLIGHT_MILLIS`, defined but unused).
  - Add pull-to-refresh sync on the Claude feed.
  - Add a notification-intensity step in onboarding (with DR-02).
  - Make Progress tabs segmented.

### Doc drift (fix in T410b / T453)

- **DD-20** Contract `claude-meal-share.md` and SKILL.md:
  - Add the `ex-` rule and a non-`ex-` correction fixture in the tests.
  - Banner copy = the app's "העתקת ארוחה מ-Claude — להוסיף אותה?".
  - Mark what 1.3 does and what comes in 1.4.
- **DD-21** 003: Phase 19 and 19b are `[x]` for code that D-52 removed. Mark them "removed by D-52".
  - Add a superseded banner to `gemini-review.md`.
  - spec FR-E08/E09/E10, US-E1/E4 and SC-E1.
  - copy-fixes #18–26 and #30.
  - Tick T357 (released) and move the owner's check to T455.
- **DD-22** 002:
  - spec US-D4, US-D5 "FAB → Review", SC-D2.
  - qa-flows F16 G1/B1 text.
  - Wrong file paths in tasks.md and plan.md: `habits/FastingOngoing.kt`, `BackupSettings.kt`, `KalilSchemes.kt`, `Shape.kt`.
- **DD-23** design-system Part A §L: P5 "long-press = camera" and P6 "photo key".
- **DD-24** ux-flows:
  - §1 tabs (Diary hidden, Claude conditional).
  - §3 capture is now FR-E09 + Share/Paste.
  - §4 is now the day switcher.
  - §10 Settings IA.
  - §11 widget = Snap in Claude.
  - §12 no "AI pending".
- **DD-25** README: local releases (D-50), not GitHub Actions; with T454.

## Part 3: builder EGM run (T451, 2026-11-10)

Fresh-context `egm-drift-report` over 001, 002, 003, contracts, design-system and the skill, against the 1.3.0 code.
Only items **not** already listed above. Details and evidence are in
[2026-11-10_DRIFT_REPORT_builder.md](./2026-11-10_DRIFT_REPORT_builder.md). The architect's items above win on any
conflict.

- **Code drift:**
  - S3: DR-B01 (Claude meals get the "AI" badge), DR-B02, DR-B03, DR-B09, DR-B10.
  - S4: DR-B04 to DR-B08, DR-B11.
- **Doc drift:**
  - S3: DD-B05, DD-B06, DD-B09.
  - S4: DD-B01 to DD-B04, DD-B07, DD-B08, DD-B10, DD-B11.
- **Counts:** S1 0 · S2 0 · S3 8 · S4 14. All of it is fixed under T453 (code) or in the doc (doc drift).


## Doc drift status (T453)

- DD-01 ✓ (doc) `001/spec.md`: D-52 status banner and notes (US1, US7, FR-002…006, FR-060…063, edge cases, SC-001, Assumptions); cut −150/week with no upward clamp; Release Mapping "what shipped".
- DD-02 ✓ (doc, already in T410b) `001/data-model.md`.
- DD-03 ✓ (doc) `001/plan.md`: §3 superseded by D-52, source tree, JDK 21 / bytecode 17, versionCode `base*1000+n`, alpha/beta/local channels, L4 photos.
- DD-04 ✓ (doc) `001/tasks.md`: T041–T044, T046, T089 retired by D-52 (T354); T006–T008 notes; T047 path; T090 21:00.
- DD-05 ✓ (doc) `001/tasks-qa.md`: T102 `FakeAiProvider`, T106 photo/AI and T110 R03 retired.
- DD-06 ✓ (doc) `001/qa-flows.md` header: seven shapes incl. U = first-time (D-48).
- DD-07 ✓ (doc, already in T410b) `backup-format.md`.
- DD-08 ✓ (doc, already in T410b) `data-repo-layout.md`.
- DD-09 ✓ (doc, already in T410b) `claude-meal-share.md`, `ai-food-analysis.md`.
- DD-10 ✓ (doc) `quickstart.md` §3, `research.md` D4, `ux-flows.md` (capture flow, §9 onboarding, §10 Settings, §12).
- DD-20 ✓ (doc, already in T410b) contract and SKILL.md.
- DD-21 ✓ (doc) `003`: Phase 19/19b "removed by D-52", superseded banner on `gemini-review.md`, FR-E08/E09/E10, US-E1/E4, SC-E1, copy-fixes #18–26 and #30 marked ⊘, T357 note (owner check → T455).
- DD-22 ✓ (doc) `002`: spec US-D4/US-D5/SC-D2, qa-flows F16 G1/B1, real paths in tasks.md and plan.md (`habits/FastingOngoing.kt`, `BackupSettings.kt`, `KalilSchemes.kt`, `Shape.kt`).
- DD-23 ✓ (doc, already in T410b) `design-system.md` Part A §L.
- DD-24 ✓ (doc) `ux-flows.md` §1 tabs, §3 capture, §4 day switcher, §10 Settings, §11 widget, §12 no "AI pending".
- DD-25 ✓ (doc) `README.md` › Releases: local releases (D-50, `ops/local-release.md`); version rows up to 1.4.
- DD-B01 ✓ (doc) `data-model.md` › micro_exercise: stairs = REPS = floors; also the 1.3 Claude-import mapping (TEXT/CONFIRMED/AI) under food_entry.
- DD-B02 ✓ (doc) `backup-format.md` › Folder safety rules: restore-safety copies never pruned, mirrored to `<folder>/restore-safety/`.
- DD-B03 — skipped here: `data-repo-layout.md` is done by another agent.
- DD-B04 ✓ (doc) `claude-meal-share.md` `slot`/`time` rows (hint → window → SNACK; 15-min skew / yesterday); SKILL.md rows updated to match.
- DD-B05, DD-B06, DD-B07 ✓ (skill, already in T453 batch 5) SKILL.md: item limits, 0.4, 25 %.
- DD-B08 ✓ (doc) `002/spec.md` Key Entities LifeMode: startDay / plannedEndDay / endedDay.
- DD-B09 ✓ (doc) `design-system.md` §A, `design-system-v2.md` §A, 002 FR-D04: the four exempt pairs, the 7.5 floor and the "never in one chart" rule.
- DD-B10 ✓ (doc) `design-system.md` §I real names (and `design-system-v2.md` pointer); Part B §8 `TrendChart` = `WeightChart` in `ProgressScreen.kt`.
- DD-B11 ✓ (doc) `design-system.md` Part B §3: "Use wallpaper colors" removed.
