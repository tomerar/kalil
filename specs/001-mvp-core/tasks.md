# Tasks: Kalil MVP (001-mvp-core)

**Input**: [spec.md](./spec.md), [plan.md](./plan.md), [data-model.md](./data-model.md),
[research.md](./research.md), [contracts/](./contracts/)
**Constitution**: [.specify/memory/constitution.md](../../.specify/memory/constitution.md) v1.2.0

## Format

`- [ ] T### [P?] [Story?] Description — path`

- **[P]** = can run in parallel (different files, no dependency on unfinished tasks).
- **[USn]** = user story from spec.md. Setup/Foundational/Polish tasks have no story tag.
- Tests marked 🧪 are written **before** the implementation task that follows them and
  must fail first (Constitution VI).
- ✅ **Checkpoint** = stop, run the full verification, update `ops/build-log.md`,
  commit, push, ensure CI is green.
- All paths are relative to repo root. Android project root = `android/`.
- Task IDs T095–T101 were added later; they live in the phase where they appear (execute
  in document order, not numeric order).
- Skills: every task uses `kalil-task`; UI tasks also `kalil-screen`; schema/backup
  changes `kalil-migration`; ✅ checkpoints `kalil-checkpoint`; releases `kalil-release`.
- **After Phase 11 comes Phase 12 — Full QA & Hardening: [`tasks-qa.md`](./tasks-qa.md)
  (T102–T115, skill `kalil-qa`). 001 is not done until its stable gate is green.**
- Package root: `app.kalil` (core: `app.kalil.core`). applicationId `app.kalil`,
  debug suffix `.dev`.

---

## Phase 1 — Setup (project skeleton, CI, signing)

- [x] T001 Create Gradle project (Kotlin DSL, version catalog, latest stable AGP/Kotlin/
  Compose BOM verified at build time) with modules `:core` (JVM) and `:app` (Android) —
  `android/settings.gradle.kts`, `android/build.gradle.kts`, `android/gradle/libs.versions.toml`
- [x] T002 Add Gradle wrapper and `.gitignore` (build outputs, `local.properties`, `*.jks`,
  `*.keystore`, `keystore.properties`, `.idea/`) — `android/gradlew`, `.gitignore`
- [x] T003 [P] Configure `:core` as pure Kotlin JVM module with JUnit 5 + Truth; zero
  Android dependencies (fail build if any) — `android/core/build.gradle.kts`
- [x] T004 [P] Configure `:app`: minSdk 29, latest stable targetSdk/compileSdk, Compose +
  Material 3, Hilt, Room (KSP, `room.schemaLocation=android/app/schemas`), WorkManager,
  DataStore, kotlinx.serialization, OkHttp; `applicationIdSuffix ".dev"` for debug —
  `android/app/build.gradle.kts`
- [x] T005 Signing config reading from env vars `KALIL_KEYSTORE_B64`, `KALIL_KEYSTORE_PASSWORD`,
  `KALIL_KEY_ALIAS`, `KALIL_KEY_PASSWORD` (decoded to a temp file in CI); release *and*
  dev-channel builds use it; local builds without env fall back to debug signing with a
  loud warning — `android/app/build.gradle.kts`
- [x] T006 Versioning: `versionName` from `android/version.properties`
  (`MAJOR.MINOR.PATCH`); `versionCode = MAJOR*10000 + MINOR*100 + PATCH` for releases,
  and `(MAJOR*10000 + MINOR*100 + PATCH)*1000 + (GITHUB_RUN_NUMBER % 1000)` for dev builds
  (document in file) — `android/version.properties`, `android/app/build.gradle.kts`
  *Changed (D-24): `versionCode = base*1000 + n`, `base = MAJOR*10000 + MINOR*100 + PATCH`;
  dev `n = min(run, 998)`, release `n = 999`, beta `n = run`; a dev build after a tag counts
  as the next patch.*
- [x] T007 [P] CI workflow for PRs and feature-branch pushes: JDK 17, Gradle cache,
  `./gradlew lint :core:test :app:testDebugUnitTest :app:assembleDebug` —
  `.github/workflows/ci.yml`
  *Changed: JDK 21 runtime, bytecode 17 (D-25); push only, no duplicate PR run (D-45); not
  run since Actions minutes ran out — the builder gates locally (D-50).*
- [x] T008 [P] Dev build workflow: on push to `main` → signed `assembleRelease` with
  versionName `X.Y.Z-dev.<run>`, upload APK as GitHub **pre-release** `dev-<run>`
  (keep last 10) — `.github/workflows/dev-build.yml`
  *Changed: publishes `alpha-N` pre-releases of `app.kalil.dev` with the fixed non-secret
  debug key (D-43); a beta channel `app.kalil.beta` is added in `beta-build.yml` (D-44);
  no uploaded artifact (D-45). Since D-50 the beta is built and published locally
  (`ops/local-release.md`).*
- [x] T009 [P] Release workflow: on tag `v*` → verify tag == `version.properties`,
  signed release APK `kalil-vX.Y.Z.apk`, GitHub Release with notes from commits since
  previous tag — `.github/workflows/release.yml`
- [x] T010 Create the release keystore **once** (keytool, RSA 4096, validity 30 years),
  store as GitHub Actions secrets via `gh secret set`, save the `.jks` + passwords to
  `~/kalil-signing/` (outside the repo) and record in `ops/build-log.md` that the owner
  MUST back it up. Never commit it. If `gh` cannot set secrets, write exact owner steps
  to `ops/questions.md` and continue (CI falls back to unsigned debug artifacts) —
  `ops/build-log.md` *(key generated in-session per owner, delivered as chat files; owner adds the 4 GitHub secrets — see questions T010)*
- [x] T011 [P] Base app shell (use skill `kalil-screen`): `KalilApplication` (Hilt),
  `MainActivity`, Navigation Compose with bottom bar per ux-flows §1 (Today, Diary,
  Progress, Claude) + Settings route from Today's avatar —
  `android/app/src/main/kotlin/app/kalil/ui/`
- [x] T012 [P] i18n foundation: `values/strings.xml` (English, default) +
  `values-iw/strings.xml` (Hebrew), `res/xml/locales_config.xml`, AppCompat per-app
  locale + in-app Language setting (English / עברית), pseudo-locales in debug, and
  `docs/copy-guidelines.md` (EN + HE voice rules from design-system §9) —
  `android/app/src/main/res/`, `docs/copy-guidelines.md`
- [x] T095 🧪 [P] String parity unit test (same keys, same placeholders/plurals in en and
  he) + lint `HardcodedText` as error — `android/app/src/test/kotlin/app/kalil/i18n/StringParityTest.kt`
- [x] T096 [P] Theme per design-system §3–§7: generate M3 light/dark schemes from seeds
  (Material Theme Builder output committed), `KalilColors` data-viz palette, Rubik
  bundled font + type scale, shapes, spacing tokens, motion specs —
  `android/app/src/main/kotlin/app/kalil/ui/theme/`, `android/app/src/main/res/font/`
- [x] T097 [P] Static analysis: ktlint + detekt configured, wired into CI —
  `android/build.gradle.kts`, `android/config/detekt.yml`
- [x] T098 [P] Screenshot testing infra (Roborazzi or Paparazzi): matrix light/dark ×
  en/he × 100%/200% font, wired into CI — `android/app/src/test/kotlin/app/kalil/screenshot/`
- [x] T099 Component library per design-system §8 (`KalilRing`, `TripleRings`,
  `MetricTile`, `NextActionCard`, `MealSlotSection`, `EntryRow`, `ProposalCard`,
  `ClaudeCard`, `FastingTimer`, `StreakChip`, `CaptureFab`, `EmptyState`) with previews
  and screenshot tests (`TrendChart` added in US5) — `android/app/src/main/kotlin/app/kalil/ui/components/`

✅ **Checkpoint P1**: CI green; `assembleDebug` APK installs and shows empty shell.

---

## Phase 2 — Foundational (blocks all stories)

### Core logic (test-first)
- [x] T013 🧪 [P] Tests for `LogicalDay` (day-start hour 04:00, tz offset, DST-free
  Asia/Bangkok + generic zone) — `android/core/src/test/kotlin/app/kalil/core/logicalday/LogicalDayTest.kt`
- [x] T014 [P] Implement `LogicalDay` — `android/core/src/main/kotlin/app/kalil/core/logicalday/LogicalDay.kt`
- [x] T015 🧪 [P] Tests for `Bmr`, `TargetCalculator` (Mifflin-St Jeor male, activity
  factors, deficit = min(pace, 1% bw, 1000), floor 1500, manual override still floored) —
  `android/core/src/test/kotlin/app/kalil/core/target/TargetCalculatorTest.kt`
- [x] T016 [P] Implement `Bmr`, `TargetCalculator` — `android/core/src/main/kotlin/app/kalil/core/target/`
- [x] T017 🧪 [P] Tests for `NutritionValidator` (per-item bounds, macro-kcal consistency
  ±25%, confidence flags) shared by Gemini and Claude proposals —
  `android/core/src/test/kotlin/app/kalil/core/food/NutritionValidatorTest.kt`
- [x] T018 [P] Implement `NutritionValidator` — `android/core/src/main/kotlin/app/kalil/core/food/NutritionValidator.kt`

### Data layer
- [x] T019 Room entities for **all** tables in data-model.md with common columns
  (`id` UUID, `createdAt`, `updatedAt`, `deletedAt`) — designing the full schema now
  avoids early migrations — `android/app/src/main/kotlin/app/kalil/data/entity/`
- [x] T020 DAOs (Flow-based reads, soft-delete aware) + `KalilDatabase` v1 with exported
  schema, `fallbackToDestructiveMigration` NOT used — `android/app/src/main/kotlin/app/kalil/data/`
- [x] T021 Repositories with `updatedAt` stamping and soft delete — `android/app/src/main/kotlin/app/kalil/data/repo/`
- [x] T022 🧪 Migration test harness (`MigrationTestHelper`) with a v1 schema smoke test,
  ready for future versions — `android/app/src/androidTest/kotlin/app/kalil/data/MigrationTest.kt` *(runs under Robolectric in `src/test`, P0-09)*
- [x] T023 [P] Encrypted secrets store (DataStore + Tink AEAD, Keystore master key):
  Gemini key, GitHub token — `android/app/src/main/kotlin/app/kalil/data/secrets/SecretStore.kt`
- [x] T024 [P] Settings/Profile DataStore wrapper + Hilt modules — `android/app/src/main/kotlin/app/kalil/di/`

✅ **Checkpoint P2**: `:core:test` green, Room compiles, migration harness runs in CI
(Robolectric or instrumented-emulator job; if emulator is unavailable in CI, run the
migration test under Robolectric).

---

## Phase 3 — US2: Data is never lost (P1) → part of v0.1.0

*(Before US1 so every later feature is protected from day one.)*

- [x] T025 🧪 [US2] Backup serializer round-trip test: DB → JSON (contract v1, checksum)
  → wipe → import → equal; corrupted checksum rejected —
  `android/app/src/test/kotlin/app/kalil/backup/BackupRoundTripTest.kt`
- [x] T026 🧪 [P] [US2] Merge tests in `:core` (`RecordMerger`: newer `updatedAt` wins,
  tombstone wins over older edit, unknown ids inserted) —
  `android/core/src/test/kotlin/app/kalil/core/backup/RecordMergerTest.kt`
- [x] T027 [P] [US2] Implement `RecordMerger` — `android/core/src/main/kotlin/app/kalil/core/backup/RecordMerger.kt`
- [x] T028 [US2] `BackupSerializer` + format converters registry (v1) per
  contracts/backup-format.md — `android/app/src/main/kotlin/app/kalil/backup/BackupSerializer.kt`
- [x] T029 [US2] `FolderBackupWriter` (SAF persisted URI, atomic tmp→verify→replace,
  daily copies, prune to 14, optional photos dir) — `android/app/src/main/kotlin/app/kalil/backup/FolderBackupWriter.kt`
- [x] T030 [US2] `BackupWorker` (debounced 15 min after DB change via unique work +
  daily periodic) — `android/app/src/main/kotlin/app/kalil/work/BackupWorker.kt`
- [x] T031 [US2] Auto Backup rules: include DB + prefs, exclude secrets and photos
  (`dataExtractionRules` + `fullBackupContent`) — `android/app/src/main/res/xml/`
- [x] T032 [US2] Restore-first onboarding: on empty DB show "Restore from folder" /
  "Restore from GitHub" (enabled in v0.2) / "Start fresh"; Replace vs Merge choice —
  `android/app/src/main/kotlin/app/kalil/ui/onboarding/RestoreScreen.kt`
- [x] T033 [US2] Manual Export/Import (share sheet / file picker) + Settings "Backups"
  section with last success time per layer and a red banner on Today when the folder
  layer is broken — `android/app/src/main/kotlin/app/kalil/ui/settings/BackupSettings.kt`
- [x] T034 [US2] Fixture `fixtures/backup-v1.json` committed + test that restores it —
  `android/app/src/test/resources/fixtures/backup-v1.json`

✅ **Checkpoint US2**: round-trip + fixture tests green; manual test plan written in
`ops/manual-tests.md` (uninstall/reinstall procedure).

---

## Phase 4 — US1: Log food fast and see my day (P1) → v0.1.0

- [x] T035 [US1] Onboarding profile screens (sex, birth year, height, weight, activity,
  goal, pace, optional manual target) → `TargetCalculator` — `android/app/src/main/kotlin/app/kalil/ui/onboarding/`
- [x] T036 [US1] Today screen: kcal eaten/remaining ring, protein bar, list of today's
  entries by meal slot, placeholders for water/steps/workout — `android/app/src/main/kotlin/app/kalil/ui/today/`
- [x] T037 [P] [US1] Add Food hub: Recents, Favorites, search library, buttons Photo /
  Barcode / Text / Manual — `android/app/src/main/kotlin/app/kalil/ui/add/AddFoodScreen.kt`
- [x] T038 [P] [US1] Manual entry + edit/delete entry (soft delete, undo snackbar) —
  `android/app/src/main/kotlin/app/kalil/ui/add/ManualEntryScreen.kt`
- [x] T039 [US1] Library: save meal as favorite, re-log in ≤ 2 taps, use counts —
  `android/app/src/main/kotlin/app/kalil/food/LibraryRepository.kt`
- [x] T040 [P] [US1] Photo capture (system camera `TakePicture`) + compression to ≤ 300 KB,
  1024 px long side, stored under `files/photos/yyyy/MM/` — `android/app/src/main/kotlin/app/kalil/food/PhotoStore.kt`
- [x] T041 🧪 [US1] Tests for Gemini response parsing + validation using recorded JSON
  fixtures (valid, malformed, notFood, absurd kcal) —
  `android/app/src/test/kotlin/app/kalil/ai/GeminiParsingTest.kt` — **retired by D-52 (T354)**
- [x] T042 [US1] `AiProvider` interface + `GeminiProvider` (REST via OkHttp, structured
  JSON output, model name from settings, prompt per contracts/ai-food-analysis.md incl.
  library hints) — `android/app/src/main/kotlin/app/kalil/ai/` — **retired by D-52 (T354)**
- [x] T043 [US1] `AiRateLimiter` (4/min, 60/day) in `:core` with tests —
  `android/core/src/main/kotlin/app/kalil/core/ai/AiRateLimiter.kt` — **retired by D-52 (T354)**
- [x] T044 [US1] Photo/Text analysis flow: PENDING entry → `AnalyzeWorker` (network
  constraint, backoff on 429) → PROPOSED → review screen (items editable, hidden-fat
  question adds items) → CONFIRMED; corrections saved to library —
  `android/app/src/main/kotlin/app/kalil/ui/add/ReviewProposalScreen.kt`,
  `android/app/src/main/kotlin/app/kalil/work/AnalyzeWorker.kt` — **retired by D-52 (T354)**;
  the review screen and the hidden-fat question remain for Claude imports
- [x] T045 [P] [US1] Barcode: ML Kit scanner + Open Food Facts lookup + amount picker +
  manual add for unknown products — `android/app/src/main/kotlin/app/kalil/food/barcode/`
- [x] T046 [US1] Settings: Gemini API key entry (encrypted), model name, test-connection
  button, "AI off" toggle — `android/app/src/main/kotlin/app/kalil/ui/settings/AiSettings.kt`
  — **retired by D-52 (T354)**
- [x] T047 [US1] Compose UI tests: log favorite in ≤ 2 taps; offline photo stays pending
  and manual entry works — `android/app/src/test/kotlin/app/kalil/ui/LoggingFlowTest.kt`
  (Robolectric, D-25; the "photo stays pending" case is retired by D-52)

✅ **Checkpoint v0.1.0**: all tests green; set `version.properties` to `0.1.0`; update
README status; open/refresh PR; when CI is green merge to `main` (dev APK is produced).
**Do not create the `v0.1.0` tag** — the owner tags after testing on his phone.

---

## Phase 5 — US8: Claude companion (P1) → v0.2.0

- [x] T048 [US8] GitHub sync client (Git Data API: blobs → tree → commit → ref, one commit
  per batch; retries; ETag-aware pulls) — `android/app/src/main/kotlin/app/kalil/sync/GitHubClient.kt`
- [x] T049 [US8] Exporters for app-owned paths: `profile.json`, `state/now.json`, `days/`,
  `photos/` (opt-in), `summaries/latest.md`, `snapshot/latest.json`, `replies/` (incl.
  per-message outcome acted/ignored + timestamps, FR-086) —
  `android/app/src/main/kotlin/app/kalil/sync/DataRepoExporter.kt`
- [x] T050 [US8] `SyncWorker`: push debounced ≤ 10 min 07:00–23:00, `state/now.json` at :50,
  pull every 15 min + on app open; Settings: repo name, token, "share photos with
  Claude", last push/pull/Claude-run times — `android/app/src/main/kotlin/app/kalil/work/SyncWorker.kt`
- [x] T051 [US8] Restore from GitHub (`snapshot/latest.json`) enabled in onboarding —
  `android/app/src/main/kotlin/app/kalil/ui/onboarding/RestoreScreen.kt`
- [x] T052 🧪 [P] [US8] `MessageDeliveryPolicy` tests (deliverAt, expiresAt, quiet hours,
  hourly limit default 6 with overflow bundled and SUMMARY exempt, intensity setting,
  dedupeKey 24 h, bundling within 5 min, acted/ignored outcome tracking) —
  `android/core/src/test/kotlin/app/kalil/core/messages/MessageDeliveryPolicyTest.kt`
- [x] T053 [P] [US8] Implement `MessageDeliveryPolicy` — `android/core/src/main/kotlin/app/kalil/core/messages/`
- [x] T054 [US8] Outbox importer (parse/validate message JSON, store `claude_message`,
  delete imported dated folders > 14 days) — `android/app/src/main/kotlin/app/kalil/sync/OutboxImporter.kt`
- [x] T055 [US8] Notification scheduler for messages (exact alarms at deliverAt via policy;
  channels: Claude-normal, Claude-summary) + actions Accept/Dismiss —
  `android/app/src/main/kotlin/app/kalil/notify/ClaudeNotifier.kt`
- [x] T056 [US8] Claude Feed screen: cards (`diff`, `progress`, `table`, `checklist`),
  quick replies, thumbs up/down, proposal Accept/Edit/Dismiss through `NutritionValidator`
  — `android/app/src/main/kotlin/app/kalil/ui/claude/`
- [x] T057 [US8] Create the data repo bootstrap doc + `README.md` template for
  `kalil-data` (layout explanation for any reader) — `ops/kalil-data-README.md`
- [x] T058 [US8] Scheduled-task setup doc: exact prompt to paste in Claude for the hourly
  task (cron `0 7-23 * * *`, Asia/Bangkok) that loads `ops/claude-review-prompt.md` —
  `ops/claude-scheduled-task.md`
- [x] T059 [US8] Sample outbox fixtures for every message type + UI preview tests —
  `android/app/src/test/resources/fixtures/outbox/`

✅ **Checkpoint v0.2.0** (same release procedure, no tag).

---

## Phase 6 — US3: Water & reminders (P1) → v0.3.0

- [x] T060 🧪 [P] [US3] `ReminderRules` tests (skip water if goal met, meal reminder only if
  window passed +45 min with nothing logged, weigh-in only if none today, quiet hours) —
  `android/core/src/test/kotlin/app/kalil/core/reminders/ReminderRulesTest.kt`
- [x] T061 [P] [US3] Implement `ReminderRules` — `android/core/src/main/kotlin/app/kalil/core/reminders/`
- [x] T062 [US3] Water tracking UI on Today (+250/+500/custom, undo) — `android/app/src/main/kotlin/app/kalil/ui/today/WaterCard.kt`
- [x] T063 [US3] Alarm scheduler (exact with inexact fallback), boot + package-replaced
  receivers, notification actions writing water directly — `android/app/src/main/kotlin/app/kalil/notify/`
- [x] T064 [US3] Reminder settings screen (per type, schedule, quiet hours, snooze) —
  `android/app/src/main/kotlin/app/kalil/ui/settings/ReminderSettings.kt`
- [x] T065 [US3] Battery-optimization onboarding step (OnePlus/OxygenOS guidance) +
  "reminder reliability" check (scheduled vs fired log) — `android/app/src/main/kotlin/app/kalil/ui/onboarding/BatteryStep.kt`
- [x] T066 [US3] Notification permission (Android 13+) flow — same folder
- [x] T100 [US3] Home-screen widgets (Jetpack Glance): 4×2 (kcal left + water +250 +
  camera) and 2×1 (water) per ux-flows §11 — `android/app/src/main/kotlin/app/kalil/widget/`
- [x] T101 [P] [US3] Quick-settings tile "+250 ml" — `android/app/src/main/kotlin/app/kalil/widget/WaterTileService.kt`

✅ **Checkpoint v0.3.0**

---

## Phase 7 — US5: Weight trend & adaptive target (P2) → v0.4.0

- [x] T067 🧪 [P] [US5] `WeightTrend` tests (interpolation, EWMA α=0.1, outlier confirm >2 kg) —
  `android/core/src/test/kotlin/app/kalil/core/trend/WeightTrendTest.kt`
- [x] T068 [P] [US5] Implement `WeightTrend`
- [x] T069 🧪 [P] [US5] `AdaptiveTdee` tests with 21-day fixtures (complete-day rule,
  ≥10/14 requirement, 0.7/0.3 smoothing, ±150 clamp, floor/pace re-applied, maintenance
  mode, regain alert >1.5 kg for 7 days) — `android/core/src/test/kotlin/app/kalil/core/target/AdaptiveTdeeTest.kt`
- [x] T070 [P] [US5] Implement `AdaptiveTdee`
- [x] T071 [US5] Weight logging + Progress screen (Vico chart: points + trend, 7/30-day
  change, target history with reasons) — `android/app/src/main/kotlin/app/kalil/ui/progress/`
- [x] T072 [US5] `WeeklyTargetWorker` (Sunday) writing `target_history` + notification
- [x] T073 [P] [US5] Health Connect weight import (optional) — `android/app/src/main/kotlin/app/kalil/health/`
- [x] T074 [US5] "Mark day complete" toggle on Today

✅ **Checkpoint v0.4.0**

---

## Phase 8 — US4: Organized eating, snacking, fasting (P2) → v0.5.0

- [x] T075 🧪 [P] [US4] Tests: meal-window classification, fasting state machine
  (CUTOFF/INTERMITTENT, presets, break-early), floor-safety auto-disable (FR-035),
  insight stats — `android/core/src/test/kotlin/app/kalil/core/habits/`
- [x] T076 [P] [US4] Implement meal windows, `FastingStateMachine`, `InsightStats`
- [x] T077 [US4] Meal windows settings + off-schedule check-in sheet
- [x] T078 [US4] "I want to snack" flow (remaining kcal, planned snacks, 10-min timer)
- [x] T079 [US4] Fasting settings + live timer card on Today + window notifications +
  "Break the fast now?" confirm
- [x] T080 [US4] Insights screen (deterministic stats, ≥ 7 days)

✅ **Checkpoint v0.5.0**

---

## Phase 9 — US6: Workouts, micro-workouts, steps (P2) → v0.6.0

- [x] T081 🧪 [P] [US6] Tests: weekly adherence, week streaks, micro-workout prompt
  scheduling within window — `android/core/src/test/kotlin/app/kalil/core/habits/WorkoutStatsTest.kt`
- [x] T082 [P] [US6] Implement workout stats + micro-workout scheduler rules
- [x] T083 [US6] Workout plan settings (default 3/week, types Run/Gym/Home/Walk/Other)
- [x] T084 [US6] Workout logging (run: distance + duration → pace) + workout reminders +
  evening nudge
- [x] T085 [US6] Micro-workouts: exercise list (seeded), prompts with Done/Later/Skip
  notification actions, daily tally on Today
- [x] T086 [US6] Health Connect steps (permission flow, daily cache, step goal, walk reminder)

✅ **Checkpoint v0.6.0**

---

## Phase 10 — US7: In-app coach chat & weekly review (P3) → v0.7.0

- [x] T087 🧪 [P] [US7] `CoachContextBuilder` tests (deterministic, ≤ 2k tokens budget,
  includes coach-notes + food-knowledge) — `android/core/src/test/kotlin/app/kalil/core/coach/`
- [x] T088 [P] [US7] Implement `CoachContextBuilder`
- [x] T089 [US7] Coach chat screen via `AiProvider.chat` (cannot modify data; suggestions
  only) — **retired by D-52 (T354/T355)**: no in-app chat; the Claude tab is the coach
- [x] T090 [US7] `WeeklySummaryWorker` (Sunday 21:00, D-38): deterministic stats + optional AI
  narrative; push to `summaries/weekly/` — `app/kalil/coach/WeeklySummary.kt`; since D-52 the
  narrative is Claude's `weekly-story-<Monday>` outbox message

✅ **Checkpoint v0.7.0**

---

## Phase 11 — Polish (cross-cutting)

- [x] T091 [P] Accessibility & RTL pass (TalkBack labels, number formatting, mirrored icons)
- [x] T092 [P] Performance: cold start < 1.5 s, Today < 300 ms (Macrobenchmark optional)
- [x] T093 [P] In-app "What's new" from release notes; Settings shows version
- [~] T094 Full manual test pass per `ops/manual-tests.md`, incl. 20× uninstall/reinstall
  (SC-002) — owner-run · **owner action** (scripts ready: `ops/manual-tests.md`, `android/scripts/perf.sh`)

## Dependencies

- Phase 1 → Phase 2 → everything else.
- US2 before US1 (data safety first). US8 depends on US1 (data to review) and US2
  (snapshot format). US3–US7 depend only on Phase 2 + US1, and are otherwise independent.
- Within a phase: 🧪 test task before its implementation task; [P] tasks may run in
  parallel.

## Traceability (FR → tasks)

| FR | Tasks |
|---|---|
| FR-001–008 | T035–T047 |
| FR-010–015 | T005, T010, T025–T034 |
| FR-020–024 | T060–T066 |
| FR-030–035 | T075–T080 |
| FR-040–045 | T015–T016, T067–T074 |
| FR-050–055 | T081–T086 |
| FR-060–063 | T042–T043, T046, T087–T090 |
| FR-064–065 | T048–T051 |
| FR-070–072 | T011–T012, T033, T091, T095–T099 |
| FR-020 (widgets/tile) | T100–T101 |
| FR-080–086 | T048–T059 |
