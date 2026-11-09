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

## Part 2: specs/002-design-refresh, 003-easy-mode, skill, ux-flows

_(pending — appended when the second reviewer finishes)_
