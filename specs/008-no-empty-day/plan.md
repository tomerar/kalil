# Plan: no day stays empty (008) → v1.7.0

**Spec**: [spec.md](./spec.md) · **Gaps**: [gaps.md](./gaps.md) · **Tasks**: [tasks.md](./tasks.md) ·
**QA**: [qa-flows.md](./qa-flows.md) · Paths below are under `android/`; `core/…` = `core/src/main/kotlin/app/kalil/core/…`,
`app/…` = `app/src/main/kotlin/app/kalil/…`.

## Summary
Six features on one data change. The data change comes first and alone (T541): two columns on `day_status`, one enum
constant (`FoodSource.ESTIMATE`) and one reminder type (`ReminderType.CLOSE_DAY`), schema 4, backup format 3. All
rules are pure `:core` objects written test-first (T540, T542, T544–T546); the screens and the alarm reuse what
exists (the meal row chips, the NextAction hero, the reminder planner, the review screen, the handoff).

## Technical context
- Kotlin, Compose, Room (schema 3 → 4), WorkManager/AlarmManager through `AlarmCoordinator` (D-54), kotlinx
  serialization (backup), `NotificationGate` (one gate). No new dependency, no new permission (the system camera via
  `TakePicture`, as `HandoffPhotoSource`), no new notification channel id (close-day uses `meals`).
- Reused: `PhotoStore`, `UsualNow` / `UsualNowSource`, `FoodRepository.log` (one writer, `LogRequest.day`),
  `ClaudeHandoff`, `ClaudeMealParser`, `ReviewProposalViewModel`, `MealPreselect`, `DeviceLocalStore`,
  `WorkoutStats.weekStart`, `LifeModeRules`.

## Constitution Check
| Principle | How 008 complies |
|---|---|
| I Data is sacred | Additive migration 3 → 4 (ADD COLUMN only) + `MigrationTest` with real-shaped rows; schema 4 JSON exported; backup format 3 with a 2 → 3 converter and fixture; v1/v2 keep restoring; 1.6's guard refuses format 3; pending photos are never swept or deleted by retention; Undo for every write. |
| II Deterministic core, AI at the edges | Rough sizes, day state, consistency, lapse lines, close-day planning are pure `:core`, test-first. Claude's round only proposes; every block is confirmed in the review before it is written. |
| III Local-first, zero cost | Everything works offline; the Claude round uses the owner's app and plan (D-52). |
| IV Health safety and kindness | No red, no "streak lost", no compensation advice; a big day never lowers the target; FR-E72 bans in `CopyLintTest`. The calorie floor is untouched. |
| V Low friction | Tap budgets in spec (1–2 taps); one evening notification, fewer than before (dinner absorbed). |
| VI Spec-driven, test-first | This spec + tasks; every rule test-first; migration and restore round trips tested. |
| VII Senior engineer | Reuse before writing (above); one writer per table; P11 merges (switch → close-day; three logged-day rules → one; streak → consistency). |

## Key designs

### 1. Data (D-72) — why two columns on `day_status`
| Option | Verdict |
|---|---|
| **A. No schema**: „לא אכלתי“ as a 0-kcal `food_entry` | Rejected. It would be read as food everywhere: `usualSince` (`app/data/dao/Daos.kt:205-213`) feeds usual-now, „כמו אתמול“ copies it, the TDEE heuristic counts it as a meal (`MIN_MEALS`), History and the export count it, Claude sees a meal. PARTIAL/FASTED can't be expressed in the Boolean `markedComplete`. DataStore/DeviceLocalStore are not backed up → lost on reinstall (owner requirement). |
| **B. New table** `day_mark(logicalDay, mealSlot?, kind)` | Rejected. The day's state would live in two tables (COMPLETE in `day_status`, PARTIAL/FASTED in `day_mark`) with precedence rules; a new backup array, a new natural key, a new merge path, a new DAO in History's single query. |
| **C. Two columns on `day_status`** | **Chosen.** The row already exists per day (unique `logicalDay`), is in every backup (`dayStatuses`), merges on the natural key `logicalDay` (`app/backup/BackupSerializer.kt:297-308`), is read by History's one query (`Daos.kt:138-155`) and the target (`app/target/WeeklyTarget.kt:159-172`). One day = one row = one LWW unit; Undo = restore the previous row. |

Columns (`V4_COLUMNS` in `KalilDatabaseFactory.kt`, documented in data-model.md › Schema v4):
- `day_status` `state` TEXT (nullable; `COMPLETE|PARTIAL|FASTED`);
- `day_status` `skippedSlots` TEXT NOT NULL DEFAULT '' (with `@ColumnInfo(defaultValue = "")`).

Enum constants (TEXT columns; no Room identity change; added **last**, Enums.kt rule):
- `FoodSource.ESTIMATE` (FR-E32); `EnumTolerance` default stays `TEXT` for unknown sources.
- `ReminderType.CLOSE_DAY` (FR-E10); `EnumTolerance`: an unknown `ReminderType` row is **dropped** on restore (a new
  rule, tested), never mapped to the first constant.

Merge caveat (accepted): LWW per day row means two devices editing the same day's skips at the same time keep the
newer row. Single owner, one phone at a time; alpha/beta never share a database (D-56).

### 2. Migration 3 → 4 (T541, skill `kalil-migration`)
1. `KalilDatabase.VERSION = 4`; entity `DayStatusEntity` gets `state: DayStateKind? = null`,
   `@ColumnInfo(defaultValue = "") skippedSlots: String = ""`.
2. `MIGRATION_3_4`: `V4_COLUMNS.forEach { ALTER TABLE ... ADD COLUMN ... }`; no index; no data rewrite (a v3 row
   with `markedComplete = 1` reads as COMPLETE by rule, FR-E40). Added to `ALL_MIGRATIONS`.
3. `app/schemas/app.kalil.data.KalilDatabase/4.json` committed; `3.json` untouched; `FROZEN_V3_SHA256` stays green;
   `FROZEN_V4_SHA256` added at the release (T555, D-58: frozen once a build leaves the branch).
4. `MigrationTest`: create v3 with real-shaped rows (food entries incl. PENDING/FAILED with photos, tombstones,
   `day_status` true/false/deleted, reminder rows) → migrate → every row and value equal, new columns at their
   defaults; open with Room validates the identity hash.
5. Backup: `FormatConverters.CURRENT = 3`, `v2ToV3` fills `state: null`, `skippedSlots: ""` in `dayStatuses`
   (existing values win); `backup-v3.json` fixture with ESTIMATE entries, a FASTED day, skips and a CLOSE_DAY
   reminder row; all fixtures restore; the export of a v3 DB is byte-stable on round trip.
6. `DatabaseVersionGuard`: a v4 DB opened by 1.6 is refused by the existing downgrade guard (R27) — test kept.
7. Contracts in the same commit: `specs/001-mvp-core/data-model.md` (Schema v4), `contracts/backup-format.md` (v3
   row in the format table, the new fields, the ReminderType rule), `contracts/data-repo-layout.md` (FR-E45).
8. Before the owner installs: the release notes say "a backup is made before the update" (existing pre-update backup
   rule, R24/R41).

### 3. Pure `:core` (new package `core/day/`)
| Object | Job | Spec |
|---|---|---|
| `DayStateKind` (`COMPLETE, PARTIAL, FASTED`), `SkippedSlots` (codec) | stored values | FR-E40 |
| `DayState.of(row, entries, windows, now)` | the one reading of a day: NONE/OPEN/COMPLETE/PARTIAL/FASTED, open slots, skipped, pending photos | FR-E41 |
| `LoggedDay.isLogged(...)`, `Consistency.week(...)`, `Consistency.bars(...)` | one logged-day rule; the chip; the 8 bars | FR-E60…E62 |
| `CloseDay.open(...)`, `CloseDay.notification(...)`, `CloseDay.fireMinute(...)`, `CloseDay.absorbs(...)` | open meals, actions, time vs quiet hours, meal-reminder absorption | FR-E01, E10, E11 |
| `RoughSize.sizes(...)` | p25/p50/p75 or the target split | FR-E30 |
| `LapseLine.of(...)` | which kind line, if any | FR-E70 |
| `ClaudeRound.text(...)`, `ClaudeRound.ref()` | the clipboard text, Kalil refs | FR-E27 |
| changed: `AdaptiveTdee.isComplete`, `DayIntake`, `DayTarget`, `DayHistory.mark`, `WeeklySummaryStats` (daysLogged input), `TodayRules.nextAction` (+ `NextAction.Yesterday`), `NotificationGate` (`CLOSE_DAY` kind, weekly spacing), `AlarmPlan` (`AlarmChannel.CLOSE_DAY`), `AiStatusTransitions` (sweep retired), `ClaudeMealParser.parseAll` (blocks per ref) | | FR-E42, E43, E60, E50, E10, E11, E22, E28 |
| retired: `LoggingStreak` (`core/today/TodayHeader.kt:25-56`) | | FR-E63 |

### 4. App
| Area | Files | Change |
|---|---|---|
| Data | `app/data/entity/BodyEntities.kt`, `KalilDatabase.kt`, `KalilDatabaseFactory.kt`, `app/data/dao/Daos.kt`, `app/data/repo/BodyRepositories.kt` (`DayStatusRepository`), `app/data/repo/FoodRepository.kt` | columns; `observeDayTotals` returns `state`/`skippedSlots`/pending count; a `observeLoggedDays` per FR-E60; `DayStatusRepository.setState/skip/unskip/reopen`; `FoodRepository.snap`, `logEstimate`, `estimatePending`, `completePending`; an entry in a skipped slot unskips it in the same transaction |
| Sweep | `app/claude/RecognitionRetired.kt`, `app/backup/RestoreService.kt`, `app/ui/add/ReviewProposalViewModel.kt` + `ReviewProposalScreen.kt` | PENDING kept; review "needs details" phase with sizes |
| Backup | `app/backup/BackupSerializer.kt` (`FormatConverters`), `EnumTolerance.kt`, `BackupService.kt` (retention skips pending), fixtures | format 3 |
| Close-day | new `app/ui/closeday/CloseDaySheet.kt` + `CloseDayViewModel.kt`; new `app/notify/CloseDayPlanner.kt` (an `AlarmPlanner`, channel `CLOSE_DAY`, actions via `ReminderActionReceiver`); `app/notify/ReminderScheduler.kt` (meal absorption); `app/notify/Reminders.kt` (`ReminderType.CLOSE_DAY` default `Daily(21:00)`, in `TYPES`); Settings › Reminders row | FR-E01…E12 |
| Snap now | `app/ui/today/TodayScreen.kt` (`mealChips`, the „צלם לאחר כך“ chip), new `app/ui/closeday/SnapNow.kt` (camera launcher + saved state), new `app/ui/closeday/SnapShortcut.kt` (dynamic shortcut published in `KalilApplication`, A-7; no `shortcuts.xml`), `app/ui/claudemeal/SnapHandoff.kt` (preview button) | FR-E20, E21 |
| Claude round | `app/claude/ClaudeHandoff.kt` (`buildMultiple`), `app/ui/closeday/ClaudeRoundRow.kt` (`ClaudeRoundViewModel`, the round), `app/ui/claudemeal/ClaudeMealViewModel.kt` (queue, completion, the one-pending checkbox), Settings › מתקדם switch „שליחה מרובה“, `skills/kalil-meal/SKILL.md`, `specs/001-mvp-core/contracts/claude-meal-share.md` | FR-E27, E28 |
| Today | `TodayViewModel.kt`, `TodayScreen.kt` (footer row, consistency chip, pending line under the total, skipped line, NextAction.Yesterday, lapse line) | FR-E09, E24, E50, E61, E70 |
| Progress | `app/ui/progress/ProgressScreen.kt` (Insights first card), `ProgressViewModel.kt` | FR-E62 |
| Weekly / coach | `app/coach/CoachContextLoader.kt`, `app/coach/WeeklySummary.kt` | daysLogged by FR-E60 |
| Export | `app/sync/DataRepoExporter.kt` | FR-E45 |
| Strings | `res/values/strings.xml`, `res/values-iw/strings.xml`, `core/release/WhatsNew.kt` | FR-E71, E80; retire streak strings |

### 5. Close-day alarm (fits D-54)
`CloseDayPlanner : AlarmPlanner` returns one `ChannelInput(CLOSE_DAY, Due.At(next fire), conditionHolds)`: the next
fire = `CloseDay.fireMinute(setting, quiet)` today if not passed, else tomorrow; `conditionHolds` = open meals or
pending photos and no `state` (re-checked at fire, G17). Catch-up TTL 120 min (R30). "Later" and "mute today" use the
coordinator's existing snooze/mute. `ReminderScheduler.inputs` skips the MEAL fire when `CloseDay.absorbs(fire,
setting)`. The weekly spacing is a `NotificationGate` rule: `WEEKLY_SUMMARY` decided < 30 min after a `CLOSE_DAY`
post on the same logical day → `HoldUntil(post + 30 min)` (the gate gets the last close-day post time in its state).

### 6. Snap-now flow
Chip tap → `SnapNow` launcher (`TakePicture`, `cache/capture/<id>.jpg`, raw path in `rememberSaveable`) → OK →
`PhotoStore.keep` off the main thread → `FoodRepository.snap` (entry id created before the camera opens, kept in saved
state → a process death never logs twice) → snackbar with Undo. Cancel or a failed decode → nothing written, a kind
line („התמונה לא נשמרה — אפשר לנסות שוב“). The launcher shortcut opens `MainActivity` with an extra that runs the
same launcher on Today.

## Phases → release
One phase (29), one release **v1.7.0**, order in tasks.md. Data first (T540–T543) so nothing is built on unsaved state.
The builder gates locally (D-50); the architect releases (T555).
