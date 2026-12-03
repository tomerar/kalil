# 009 — Gaps: what 1.7.0 lacks for a user on weight-loss medication (audit, 2026-12-03)

Owner, 2026-12-03: an optional module for a user on a prescribed weight-loss medication (spec.md › Clarifications).
The evidence is in [research.md](./research.md). This audit checks what 1.7.0 has, what it lacks, and where the
module would **leak** private data if built naively. Paths under `android/`; `core/…` =
`core/src/main/kotlin/app/kalil/core/…`, `app/…` = `app/src/main/kotlin/app/kalil/…`.

## Inventory: what already exists and is reused

| # | Thing | Evidence | 009 use |
|---|---|---|---|
| X1 | Protein target 1.6 g/kg of goal weight (inside the 2025 advisory's 1.2–1.6 g/kg) | `core/target/TargetCalculator.kt:79-80`; `app/data/entity/ProfileEntities.kt:32` (`proteinTargetG`) | Unchanged; protein-first uses it (FR-RX20) |
| X2 | Calorie floor (default 1,500), never crossed by the target | `core/target/TargetCalculator.kt:56-60`; `core/target/DayTarget.kt:9-11`; Constitution IV | Unchanged; the low-intake line is measured against it (FR-RX23) |
| X3 | His own foods ranked for now, and the food bank with protein per food | `core/food/search/UsualNow.kt`; `app/food/UsualNowSource.kt`; `data/food-bank/` (D-66/D-67) | Protein-gap suggestions (FR-RX21) |
| X4 | Daily step totals from Health Connect (READ_STEPS only), cached in `step_day` | `app/movement/HealthConnectSteps.kt:32-58`; `AndroidManifest.xml:17-18`; `BodyEntities.kt:138-145` | Walking minutes by cadence (FR-RX40) — no new permission |
| X5 | Manual workouts incl. `WorkoutType.WALK` / `RUN` with `durationMin` (no start time) | `core/model/Enums.kt:20`; `BodyEntities.kt:97-106` | Counted in walking minutes (FR-RX41) |
| X6 | One alarm coordinator and one gate (quiet hours, life modes, snooze) | `core/notify/AlarmPlan.kt:20-50`; `core/notify/NotificationGate.kt:14-29, 82-130` | A new `MEDICATION` kind and channel (FR-RX14) |
| X7 | Additive migration pattern with a column list; schema 4 frozen | `app/data/KalilDatabaseFactory.kt:63-82`; `app/data/KalilDatabase.kt:114`; `MigrationTest.kt:396-404` (`FROZEN_V4_SHA256`) | `MIGRATION_4_5` (CREATE TABLE only) |
| X8 | Backup format converters (CURRENT 3) | `app/backup/BackupSerializer.kt:374-421`; `app/backup/BackupData.kt:32-60` | Format 4 (FR-RX50) |
| X9 | Settings hub with places; a deep-link enum | `app/ui/settings/SettingsScreen.kt:58-73` (`SettingsPlace`, `placeOf`) | A `MEDICATION` place shown only when on (FR-RX02) |
| X10 | Device-only store (noBackupFilesDir) for per-install keys | `app/data/local/DeviceLocalStore.kt` (D-63) | "Not now" dismissals for module cards |
| X11 | Share via FileProvider | `res/xml/file_paths.xml` | The summary PDF (FR-RX45) |
| X12 | Weight trend | `core/trend/WeightTrend.kt` | The summary's weight section (FR-RX44) |

## Gaps

| ID | Gap | Evidence | Cost to the user |
|---|---|---|---|
| G-1 | **No place for an optional module.** Every feature is always on; Settings has no "modules" concept; the hub lists fixed places. | `SettingsScreen.kt:58` | A medication feature would be visible to every user — Kalil stops being a normal weight-loss app (owner decision 1) |
| G-2 | **No medication data at all**: no medication, dose, site, side effect or medical task. | entities in `KalilDatabase.kt:52-63` | Doses live in a separate app or nowhere; the visit has no data |
| G-3 | **No dose reminder.** Reminder types are water/meal/weigh-in/workout/walk/close-day; every kind is dropped in Sick/Break. | `core/model/Enums.kt:26`; `NotificationGate.kt:82-90, 128` | A prescribed dose would be silenced by a life mode if built on the existing kinds |
| G-4 | **The full backup is pushed to the Claude data repo.** `export()` adds `snapshot/latest.json` (the whole `BackupData`) to every push with changes. | `sync/DataRepoExporter.kt:273-277`; `contracts/data-repo-layout.md:20` | New tables in `BackupData` would reach the repo and Claude **automatically** — the biggest leak (owner decision 3) |
| G-5 | **Android Auto Backup copies the whole database file** (only secrets, photos, crash, ledger excluded). | `res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml` | Medication tables go to the Google account backup unless split out (NC-3) |
| G-6 | **Lock-screen text.** Notifications don't set a visibility (only the fast's ongoing one, PUBLIC). | `habits/FastingOngoing.kt:158` | "Take <medication>" readable on a locked phone |
| G-7 | **Widgets show `TodayRules.nextAction`.** | `widget/WidgetData.kt:98` | A dose NextAction would sit on the home screen |
| G-8 | **No side-effect log and no "when to get help" information.** The only health-safety logic is Claude's R15 (intake under the floor 3 days → ALERT). | `ops/claude-review-prompt.md:96-97` | Red-flag symptoms get no pointer; Claude would be the wrong place for it (it must not see medication) |
| G-9 | **No low-intake reaction in the app.** Intake far below the floor is only noticed by Claude (R15), after 3 days. | `ops/claude-review-prompt.md:96` | Appetite suppression goes unremarked for days; protein drops with it |
| G-10 | **Protein is a number, not a next step.** Today shows protein vs target; nothing suggests what to eat when it's behind. | `ui/today/TodayViewModel.kt:113, 871` | The advisory's main lever (protein first) has no tool |
| G-11 | **Walking minutes don't exist.** Steps are a daily total; no minutes, no weekly goal. The step goal (8,000) is a daily count. | `HealthConnectSteps.kt:47-52`; `ProfileEntities.kt:34` | The advisory's 150 min/week can't be seen or approached gradually |
| G-12 | **No medical-tasks list** (blood tests, dietitian, follow-up, renewal) and no dated one-off reminder type. | `Reminders.kt:141` (`TYPES`) | Visits and renewals live outside the app |
| G-13 | **No shareable visit summary.** The weekly summary is Claude-facing and exported to the repo; nothing builds a doctor-facing page; no PDF code. | `coach/WeeklySummary.kt`; `DataRepoExporter.kt:259-267` | The visit doesn't use weeks of logged data |
| G-14 | **Diagnostics and crash reports are shareable** (D-46) and must never carry medication fields. | `ui/settings/Diagnostics.kt:66` (`report`); `diagnostics/CrashLog.kt` | A crash report sent for a bug would disclose medication use |
| G-15 | **The Claude review has no rule about medication.** The owner may mention it in a reply, a food note or a check-in note — all exported. | `ops/claude-review-prompt.md` (no rule); day files carry notes (`contracts/data-repo-layout.md:51`) | Claude might comment on a dose (owner decision 3/4) |

## G → FR map
G-1 → FR-RX01…RX08 (P13) · G-2 → FR-RX10…RX13, RX30, RX60 · G-3 → FR-RX14…RX17 · G-4 → FR-RX52 · G-5 → FR-RX53 (NC-3) ·
G-6 → FR-RX16 · G-7 → FR-RX07 · G-8 → FR-RX30…RX34 · G-9 → FR-RX23, RX24 · G-10 → FR-RX20…RX22 ·
G-11 → FR-RX40…RX43 (NC-2) · G-12 → FR-RX60…RX63 · G-13 → FR-RX44…RX47 · G-14 → FR-RX54 · G-15 → FR-RX55.
