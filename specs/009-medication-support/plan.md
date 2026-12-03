# Plan: optional medication support (009) → v1.8.0

**Spec**: [spec.md](./spec.md) · **Gaps**: [gaps.md](./gaps.md) · **Research**: [research.md](./research.md) ·
**Tasks**: [tasks.md](./tasks.md) · **QA**: [qa-flows.md](./qa-flows.md) · Paths below are under `android/`;
`core/…` = `core/src/main/kotlin/app/kalil/core/…`, `app/…` = `app/src/main/kotlin/app/kalil/…`.

## Summary
One optional module on one data change. The data change comes first and alone (T561a–c): five new tables (schema 5,
CREATE TABLE only), backup format 4, and a **repo scope** for the snapshot so nothing of the module reaches the data
repo. The switch and P13 come next (T562), so every later screen is born hidden. All rules are pure `:core` objects
written test-first (T560, T563–T566); screens reuse what exists (Settings hub, Today bento card, the reminder
planner pattern, `UsualNowSource`, the food bank, `WeightTrend`, `HealthConnectSteps`, FileProvider).

## Technical context
- Kotlin, Compose, Room (schema 4 → 5), `AlarmCoordinator` + `NotificationGate` (D-54), kotlinx serialization
  (backup), Health Connect client (already a dependency), `android.graphics.pdf.PdfDocument` (platform).
- **No new dependency, no new permission** (walking minutes read steps with the existing READ_STEPS; the PDF is a
  platform API; sharing uses the existing FileProvider). **One new notification channel id: `medication`** (design-system
  §10 row; ids are fixed once created).
- Reused: `WriteClock`, `DeviceLocalStore` (card dismissals), `UsualNowSource` + bank (protein chips),
  `WeightTrend`, `LoggedDay`/`DayState` (summary eating section), `CloseDay` time (low-intake moment), `Consistency`
  week (Sunday–Saturday), `ReminderActionReceiver` answer + Undo pattern (`answerMeal`), `Redaction`.

## Constitution Check
| Principle | How 009 complies |
|---|---|
| I Data is sacred | CREATE TABLE-only migration 4 → 5 + `MigrationTest` with real-shaped v4 rows; schema 5 exported; backup format 4 with a 3 → 4 converter and fixture; v1–v3 keep restoring; 1.7's guard refuses format 4; "off" never deletes (P13); delete is a separate two-step action writing tombstones; deterministic ids for dose and symptom rows so a merge never duplicates. |
| II Deterministic core, AI at the edges | Due times, site suggestion, adherence, walking minutes, the goal, low intake, protein gap and the summary are pure `:core`, test-first. **No AI** in the module and Claude never sees it. Kalil computes nothing about a dose (the dose is the user's text). |
| III Local-first, zero cost | Everything on the phone, offline; PDF on the device; no service. Module data leaves the phone only in Kalil's own backup (folder, manual export, Auto Backup per NC-3). |
| IV Health safety and kindness | The red line (FR-RX70/71, `CopyLintTest`); the floor, pace cap and targets untouched (FR-RX22); low-intake copy never praises; the care card is static, sourced, points to help, never diagnoses or instructs about the medication; no red, no "missed". |
| V Low friction | Budgets 1–3 taps (spec); one reminder + one follow-up per dose; the module is invisible to users who don't need it. |
| VI Spec-driven, test-first | This spec + tasks; every rule test-first; migration, restore round trips and export exclusion tested. |
| VII Senior engineer | Reuse before writing (above); one writer per table (`MedicationRepository`); P11 — walking minutes join Movement instead of a second movement tool (NC-2 (a)); P13 as a reusable `ModuleGate`. |

## Key designs

### 1. Data (D-81) — five tables, schema 5
| Option | Verdict |
|---|---|
| **A. Columns/rows in existing tables** (dose as a `food_entry`, symptoms as `check_in`) | Rejected. Every reader of those tables (export, usual-now, History, fasting, the target) would see medication; exclusion would be filters everywhere — one missed filter = a leak (R49). |
| **B. A separate database file** `kalil-med.db` | Kept only as NC-3 (b). A second Room database = a second migration chain, a second backup reader, no cross-table transaction with food. Only worth it if Auto Backup must not carry the data. |
| **C. New tables in the main database** | **Chosen** (NC-3 (a)). One migration chain, one backup, one `DataMutex`; the module's tables are named `med_*`/`medication` so a scope filter is one list (`MedTables.ALL`). |

Tables (Room entities in `app/data/entity/MedEntities.kt`, all `Versioned`: `id`, `createdAt`, `updatedAt`,
`deletedAt`; documented in `specs/001-mvp-core/data-model.md` › Schema v5):

| Table | Columns (besides Versioned) | Notes |
|---|---|---|
| `med_settings` | `enabled` INTEGER NOT NULL, `enabledAt` INTEGER, `introSeenAt` INTEGER, `lastSummaryTo` TEXT (the end day of the last shared summary, FR-RX44), `summaryOffers` TEXT NOT NULL DEFAULT '' (offers made: `week4`, `task:<id>`, FR-RX46), `offRangesJson` TEXT NOT NULL DEFAULT '[]' (A-10) | Singleton `id = "med"`. Absent row = off. (No `walkTargetMin`: NC-2 (a) keeps the goal in the WALK reminder row.) |
| `medication` | `name` TEXT NOT NULL, `form` TEXT NOT NULL, `schedule` TEXT NOT NULL, `weekday` INTEGER (ISO 1–7), `timeMin` INTEGER, `doseText` TEXT NOT NULL, `doseChangesJson` TEXT NOT NULL DEFAULT '[]', `instructions` TEXT, `leafletUrl` TEXT, `startDay` TEXT NOT NULL, `endedDay` TEXT, `sitesOff` TEXT NOT NULL DEFAULT '', `reminderOn` INTEGER NOT NULL, `notifSlot` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL | ≤ 5 live; `notifSlot` 0–4 = lowest free at creation (stable notification id). `doseChangesJson` = `[{fromDay, text}]`. |
| `med_dose` | `medicationId` TEXT NOT NULL, `logicalDay` TEXT NOT NULL, `dueAt` INTEGER, `takenAt` INTEGER, `status` TEXT (nullable: unknown → shown „לא ידוע“), `doseText` TEXT NOT NULL, `site` TEXT, `note` TEXT | Index (`medicationId`, `dueAt`). **Id for a scheduled answer = `dose-<medicationId>-<dueLocalDate>`** (A-2) → one row per due dose on every device, merge-safe (R52), stable across a zone change. Unscheduled logs get a UUID. |
| `med_side_effect` | `logicalDay` TEXT NOT NULL, `loggedAt` INTEGER NOT NULL, `symptom` TEXT NOT NULL, `severity` TEXT NOT NULL, `note` TEXT | Index `logicalDay`. Id `se-<day>-<SYMPTOM>` (one per symptom per day; merge keeps the newer row — the spec's "higher wins" is applied by the writer before writing); OTHER uses a UUID. |
| `med_task` | `kind` TEXT NOT NULL, `title` TEXT, `dueDay` TEXT, `remindDaysBefore` INTEGER, `remindAtMin` INTEGER, `repeatMonths` INTEGER, `doneAt` INTEGER, `note` TEXT | Index `dueDay`. |
| `step_day` (+ column) | `walkMinutes` INTEGER (nullable) | **Only with NC-2 (a)/(c).** An ADD COLUMN in the same migration. |

Enums (new `core/med/MedEnums.kt`, stored by name, appended last only): `MedForm {INJECTION, PILL, OTHER}`,
`MedSchedule {WEEKLY, DAILY, NONE}`, `DoseStatus {TAKEN, SKIPPED}`, `InjectionSite {ABDOMEN_R, ABDOMEN_L, THIGH_R,
THIGH_L, ARM_R, ARM_L}`, `Symptom {NAUSEA, CONSTIPATION, DIARRHEA, VOMITING, LOW_APPETITE, HEARTBURN, FATIGUE,
BLOATING, HEADACHE, DIZZINESS, STOMACH_PAIN, INJECTION_SITE, OTHER}`, `Severity {MILD, MODERATE, SEVERE}`,
`MedTaskKind {BLOOD_TEST, DIETITIAN, FOLLOW_UP, RENEWAL, OTHER}`.
`EnumTolerance` on restore: unknown `Symptom` → OTHER (note keeps the original name); unknown site → null; unknown
`DoseStatus` → null (never TAKEN — a wrong "taken" is unsafe); unknown `MedForm` → OTHER; unknown `MedSchedule` →
NONE (no reminder rather than a wrong one); unknown task kind → OTHER; unknown `Severity` → MODERATE.

### 2. Migration 4 → 5 and backup format 4 (T561a/b, skill `kalil-migration`)
1. `KalilDatabase.VERSION = 5`; the five entities and DAOs; `MIGRATION_4_5` = the CREATE TABLE / CREATE INDEX SQL
   copied from the exported `5.json` (the `MIGRATION_1_2` pattern), plus `V5_COLUMNS` (`step_day.walkMinutes`) when
   NC-2 ≠ (b). Added to `ALL_MIGRATIONS`.
2. `app/schemas/.../5.json` committed; `4.json` untouched; `FROZEN_V4_SHA256` stays green; `FROZEN_V5_SHA256` added at
   release (T575; D-58).
3. `MigrationTest` 4 → 5: real-shaped v4 rows (food incl. PENDING photos and ESTIMATE, day_status states, CLOSE_DAY
   reminder, tombstones, step_day) → every row and value equal; the new tables empty; identity hash validates.
4. `BackupData` gains `medSettings: MedSettingsEntity? = null`, `medications`, `medDoses`, `medSideEffects`,
   `medTasks` (default empty). `FormatConverters.CURRENT = 4`, `v3ToV4` fills them empty (existing values win).
   Fixture `backup-v4.json` (invented names: „תרופה לדוגמה“, dose „כפי שנרשם“). All fixtures v1–v4 restore.
5. **`BackupScope { FULL, REPO }`** on `BackupSerializer.snapshot/export`: REPO omits the five module fields (they are
   default-valued, so `encodeDefaults=false`-style omission or explicit nulling — the test asserts the keys are
   absent). `DataRepoExporter` calls `snapshot(BackupScope.REPO)`; folder, manual export and safety copies use FULL.
   `GitHubRestore` restores a REPO snapshot as today; module tables are untouched by it (Merge semantics for them:
   absent array = no change, even in Replace — a Replace from a REPO snapshot must not wipe module data; test).
6. Contracts in the same commits: `data-model.md` (Schema v5), `contracts/backup-format.md` (v4 row, the new keys, the
   REPO scope, the Replace rule above), `contracts/data-repo-layout.md` ("module data is never written; snapshot
   uses the repo scope").
7. `DatabaseVersionGuard`: a v5 database opened by 1.7 is refused (existing downgrade guard, test kept).

### 3. Pure `:core` (new package `core/med/`)
| Object | Job | Spec |
|---|---|---|
| `MedEnums`, `SitesOff` codec, `DoseChanges` codec | stored values | FR-RX10, RX11 |
| `ModuleGate.visible(entry, enabled)` + `ModuleEntry` enum (in `SiteRotation.kt`) | one list of every module entry point (hub place, Today card, notifications, summary offer, protein chips, protein first, low-intake line, fluids line, walking-in-module, What's new line); every app entry point asks it | FR-RX01, RX07 |
| `DoseSchedule.dues(med, from, to, zone)`, `.next(med, now)`, `.state(med, doses, now)` → `Due · Answered · Unmarked(until) · None` | due times (DST-safe, weekday/time or daily), the card state, the 4 h / next-due window | FR-RX12, RX14, RX15, RX18 |
| `SiteRotation.next(history, enabled)` | least recently used enabled site | FR-RX19 |
| adherence inside `VisitSummary.build` (no separate `Adherence` object) | taken/due counts, unmarked and skipped lists, off ranges (A-10; never a % score on screen) | FR-RX44 |
| `ProteinGap.suggest(...)` | when and which 3 chips | FR-RX21 |
| `LowIntake.of(...)`, `LowIntake.repeated(...)` | the line and the 3-of-7 line | FR-RX23, RX24 |
| `SideEffects.careCardDue(logs, new)`, `.fluidsLine(day)` | when the card opens itself; the water line | FR-RX34, RX25 |
| `WalkMinutes.ofDay(buckets, loggedMin)`, `WalkGoal.next(weeks, target)` | brisk minutes; the gradual goal | FR-RX40…RX42 |
| `MedTasks.reminderAt(task, quiet)`, `.repeat(task)` | reminder time; the next repeat | FR-RX61, RX62 |
| `VisitSummary.build(input)` → `VisitSummaryModel`; `VisitSummaryText.render(model, strings)` | the summary data; the plain text | FR-RX44, RX45 |
| changed: `NotificationKind.MEDICATION`, `AlarmChannel.MED_DOSE` (TTL 180), `AlarmChannel.MED_FOLLOW_UP` (TTL 120), `AlarmChannel.MED_TASK` (TTL 240); `NotificationGate`: MEDICATION is never in `RESTING_DROPS`/`TRAVEL_DROPS`; quiet hours bypassed for MED_DOSE/MED_FOLLOW_UP only (NC-7 (a)); `Redaction` gets a `names` parameter | | FR-RX14…RX17, RX54 |

### 4. App
| Area | Files | Change |
|---|---|---|
| Data | `app/data/entity/MedEntities.kt` (new), `app/data/dao/MedDaos.kt` (new), `KalilDatabase.kt`, `KalilDatabaseFactory.kt`, `app/med/MedicationRepository.kt` (new; one writer for all five tables, `WriteClock`; no `DataMutex` — like every repository, B5 lock order: a restore holds it) | tables, `MIGRATION_4_5`, writes with Undo tokens |
| Backup | `BackupData.kt`, `BackupSerializer.kt` (`BackupScope`, `v3ToV4`), `EnumTolerance.kt`, `RestoreService.kt` (the off-module result line, REPO-scope Replace rule), fixtures | format 4 |
| Export | `sync/DataRepoExporter.kt` (REPO scope), `contracts/data-repo-layout.md` | FR-RX52 |
| Gate | `app/med/ModuleState.kt` (a `StateFlow<Boolean>` from `med_settings`), used by Today, Settings, planners, ViewModels | FR-RX01…RX08 |
| Settings | `ui/settings/SettingsScreen.kt` (`SettingsPlace.MEDICATION`, `ModulesSection` under מתקדם), `ui/navigation/Routes.kt` (`SettingsSection.MEDICATION`) | FR-RX02, RX04, RX06 |
| Module screens | new `ui/med/`: `MedicationScreen.kt` + `MedicationViewModel.kt` (doses with the history edit sheet, sites, side effects, walking, tasks, summary entry), `MedicationPlace.kt` (the place, the intro, the care card sheet), `MedicationForm.kt`, `SideEffects.kt` (chips), `MedTasksSection.kt`, `ModulesSection.kt`, `VisitSummaryScreen.kt` (screen and its view model), `MedCardViewModel.kt`; `app/med/`: `SummarySource.kt`, `SummaryPdf.kt`, `MedCareSource.kt`, `SideEffectWrites.kt`, `MedPlans.kt` | M2, M4, M6, M8 |
| Today | `ui/today/MedicationCard.kt` (new), `TodayScreen.kt`/`TodayLayoutInputs.kt` (card slot, gated), protein order and `ProteinGapChips` on the protein card, the low-intake line, the fluids line on `WaterCard.kt` | FR-RX12, RX18, RX20, RX21, RX23, RX25 |
| Close-day | `ui/closeday/CloseDaySheet.kt` header line (gated) | FR-RX23 |
| Notifications | new `app/notify/MedAlarmPlanner.kt` (`AlarmPlanner`: MED_DOSE, MED_FOLLOW_UP, MED_TASK), `app/notify/MedActionReceiver.kt` (taken / later / done / tomorrow / undo); channel `medication` exists while the module is on and is deleted when off (A-5, `ModuleState`); `VISIBILITY_PRIVATE` + public version | FR-RX14…RX17, RX61 |
| Walking | `movement/HealthConnectSteps.kt` (minute buckets), `movement/MovementRepository.kt` (`walkMinutes` per day, the goal in the WALK reminder row JSON under NC-2 (a)), `ui/movement/` (bar), `ui/today/DetailSheets.kt` (steps detail) | FR-RX40…RX43 |
| Diagnostics | `ui/settings/Diagnostics.kt`, `diagnostics/CrashLog.kt` (redaction with the medication names) | FR-RX54 |
| Strings | `res/values/strings.xml`, `res/values-iw/strings.xml` (module strings in a `med_` prefix block), `CopyLintTest` (FR-RX71), `core/release/WhatsNew.kt` (no 009 line while off: What's new shows the module line only to users with it on, else nothing) | FR-RX70…RX72 |
| Docs | `docs/design-system.md` §O (P13, the card, chips, care card, summary page, the `medication` channel row in §10), `ops/claude-review-prompt.md` (FR-RX55), `ops/manual-tests.md` (M-WALK, M-PDF, M-DOSE) | FR-RX55 |

### 5. Notification ids and request codes (checked free in 1.7.0: nothing uses 8100–8399)
| Id / code | Use |
|---|---|
| `8100 + notifSlot` (8100–8104) | the dose reminder and its follow-up for that medication (the follow-up replaces it) |
| `8110 + notifSlot` (8110–8114) | the „נרשם · בטל“ answer for 10 min |
| `8150` with tag `med-task:<taskId>` | a medical-task reminder (one notification per task: the tag makes it unique; T575 R3) |
| request codes 8200–8299 | `MedActionReceiver` actions: 8200 + slot × 10 + action for doses, 8250 + action for tasks; a task's intents carry `kalil-med-task:<id>` as their data URI, so each task has its own PendingIntent |
| request codes 8300–8309 | open-the-card / open-the-screen content intents |
T563 greps the code for the ranges before using them (test `NotificationIdsTest`: no duplicate constant across files).

### 6. The dose alarm (fits D-54)
`MedAlarmPlanner : AlarmPlanner` returns at most one `ChannelInput` per channel (A-3): `MED_DOSE` = the earliest next
due across live medications with `reminderOn` and a schedule; `MED_FOLLOW_UP` = the earliest due + 2 h among unanswered
dues with no „אחר כך“ pending past it; `MED_TASK` = the earliest task reminder (`MedTasks.reminderAt`). The fire posts
every dose due at that minute plus a „אחר כך“ that came due, each under its own id, then re-plans. All inputs are empty while the module is off
(`ModuleState`). "Later" = the coordinator's snooze (30 min, ≤ 3 per due dose, counted in the alarm ledger). Reboot,
update, time-zone and clock changes re-plan through the coordinator as every planner (R51). A dose's catch-up after
the phone was off: posted if within TTL 180 min, else nothing (the card handles it).

### 7. Walking minutes (NC-2 (a))
`HealthConnectSteps.refresh()` adds one `aggregateGroupByDuration(setOf(StepsRecord.COUNT_TOTAL), range,
Duration.ofMinutes(1))` per day (today + yesterday) and passes the buckets to `WalkMinutes.ofDay`; the day's value is
saved on `step_day.walkMinutes` with the steps (one writer, `MovementRepository.saveSteps`). Costs: ≤ 2 × 1,440 buckets
per refresh, read only when steps are on and granted. If Health Connect returns no per-minute data (coarse sources),
the minutes are what cadence finds plus logged walks (FR-RX41); M-WALK compares with a timed 20-minute walk on the
owner's phone.

### 8. The summary
The summary view model (in `VisitSummaryScreen.kt`) with `SummarySource` reads the range once (weights, target history, day totals, day states, water, step_day,
workouts, module rows) → `VisitSummary.build` → the screen (Compose, same sections) and, on share, `VisitSummaryText`
or `SummaryPdf` (A4 595 × 842 pt, 48 pt margins, `StaticLayout` per section with `TextDirectionHeuristics` for RTL,
page breaks between sections when needed, page numbers „עמוד 1 מתוך 2“). Files in `cache/summary/` with a random name;
a start-of-app sweep in the `HandoffPhotos.sweep` pattern (`app/food/HandoffPhotos.kt:68`, everything older than
24 h) removes them; module off removes them at once.

## Phases → release
One phase (30), one release **v1.8.0**, order in tasks.md. Data first (T560–T561c), then the switch (T562) so every
screen after it is born hidden; rules before screens. The builder gates locally (D-50); the architect releases
(T575).
