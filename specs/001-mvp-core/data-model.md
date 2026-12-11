# Data Model — Kalil MVP

## Conventions (all tables)

| Column | Type | Notes |
|---|---|---|
| `id` | TEXT (UUID v4) | Primary key; stable across devices/restores |
| `createdAt` | INTEGER (epoch ms, UTC) | |
| `updatedAt` | INTEGER (epoch ms, UTC) | Bumped on every change; merge key |
| `deletedAt` | INTEGER? | Soft delete / tombstone; **kept forever** (A5, 2026-11-08) so an older backup can never resurrect a deleted record. The UI's "recoverable 30 days" window is a display rule only. |

Dates that represent a "logical day" are stored as `TEXT yyyy-MM-dd` computed with the
day-start hour at write time. Timestamps keep the original UTC offset in `tzOffsetMin`.

## Entities
Columns added in schema v3 (1.4.0) are listed under **Schema v3** below, not repeated here.

### profile (single row)
`sex, birthYear, heightCm, activityLevel(SEDENTARY|LIGHT|MODERATE|ACTIVE),
goalWeightKg, paceKgPerWeek, calorieFloorKcal(=1500), dayStartHour(=4),
mode(LOSS|MAINTENANCE), manualTargetKcal?` (overrides algorithm if set),
`proteinTargetG, waterGoalMl(=2500), stepGoal(=8000), language(en|he, default en),
notificationIntensity(CALM|NORMAL|INTENSE, default INTENSE)`

### food_entry
`loggedAt, tzOffsetMin, logicalDay, mealSlot(BREAKFAST|LUNCH|DINNER|SNACK|OTHER),
source(PHOTO|TEXT|LIBRARY|BARCODE|MANUAL), photoPath?, aiStatus(NONE|PENDING|
PROPOSED|CONFIRMED|FAILED), offSchedule(bool), note?`
→ 1..n `food_item`

A Claude import in 1.3 is saved as `source = TEXT`, `aiStatus = CONFIRMED`, with items of
`origin = AI`: the same values the old Gemini text path wrote (`ClaudeMealViewModel`,
`ReviewProposalViewModel`). So 1.3 Claude meals can be told apart from pre-D-52 Gemini text meals
only by date. From 1.4 new imports get `source = CLAUDE` (see v3 below; no backfill, B13). Since
D-52 nothing new becomes PENDING or PROPOSED; ≤ 1.2 PENDING rows became FAILED ("enter manually",
photo kept) on first start (`claude/RecognitionRetired.kt`).

### food_item
`entryId → food_entry.id, name, grams?, kcal, proteinG, carbsG, fatG,
origin(AI|LIBRARY|BARCODE|MANUAL), aiConfidence?(0..1), libraryFoodId?`
Invariant: `kcal ≥ 0`; warn if |kcal − (4P+4C+9F)| > 25%.

### library_food
`name, aliasesJson (JSON array), servingGrams?, kcalPerServing, proteinG, carbsG, fatG,
barcode?, isMeal(bool), componentsJson? (JSON of items), useCount, lastUsedAt?, favorite`

### water_entry
`loggedAt, tzOffsetMin, logicalDay, ml`

### weight_entry
`logicalDay (unique among non-deleted), kg, source(MANUAL|HEALTH_CONNECT)`

### target_history
`weekStart, estimatedTdee, targetKcal, completeDays, reason (text), algorithmVersion`

### meal_window
`name, mealSlot, startMin, endMin, daysMask`

### workout_plan
`daysMask, timeMin, type, minDurationMin`

### workout_log
`logicalDay, type(RUN|GYM|HOME|WALK|OTHER), durationMin, distanceM?, note?,
source(MANUAL|HEALTH_CONNECT)`

### micro_exercise
`name, amount, unit(REPS|SECONDS), enabled` (seed: push-ups 10, squats 20, plank 30 s,
lunges 10/leg, stairs 2 floors)
There is no floors unit: stairs is stored as `("@stairs", 2, REPS)`, where REPS = floors; the label
comes from the plural string `micro_stairs` ("2 floors of stairs"). Seed names start with `@` and are
translated at display (`movement/MovementRepository.kt`).

### micro_workout_log
`loggedAt, logicalDay, exerciseId, amount, status(DONE|SKIPPED)`

### step_day (cache from Health Connect)
`logicalDay (unique), steps`

### reminder_config
`type(WATER|MEAL|WEIGH_IN|WORKOUT|WALK|CLOSE_DAY), enabled, scheduleJson, quietStartMin,
quietEndMin` — movement settings live here, with no table of their own (DD-02): the WORKOUT row
(`enabled` = workout reminders; `scheduleJson` `{nudge, micro, microPerDay, microStartMin, microEndMin}`)
and the WALK row (`enabled` = walk reminder; `scheduleJson` `{atMin}`), see `MovementRepository`. The WATER row's
`scheduleJson` is `{everyMin, startMin, endMin, pace?}` — `pace` (004 T418, absent = true) = nudge only when behind
pace instead of the fixed interval (no schema change).

### check_in
`loggedAt, reason(HUNGRY|BORED|STRESSED|TIRED|SOCIAL|CRAVING|OTHER), entryId?`

### day_status
`logicalDay (unique), markedComplete(bool)` + v4 `state`, `skippedSlots` (see **Schema v4**)

### fasting_config (single row)
`mode(OFF|CUTOFF|INTERMITTENT), cutoffMin?, windowStartMin?, windowEndMin?, preset?`

### fast_log
`startAt, plannedEndAt, actualEndAt?, status(ACTIVE|COMPLETED|BROKEN_EARLY)`

### claude_message
`remoteId (unique), type(NUDGE|ALERT|CORRECTION|SUMMARY|INSIGHT|QUESTION),
priority(LOW|NORMAL|HIGH), title, bodyMd, cardJson?, deliverAt, expiresAt?, dedupeKey,
proposedChangeJson?, actionsJson, quickRepliesJson, state(NEW|NOTIFIED|READ|ACCEPTED|DISMISSED|EXPIRED),
feedback?(UP|DOWN), replyText?, notifiedAt?, actedAt?, outcome?(ACTED|IGNORED)` (outcome columns: FR-086)

### weekly_summary
`weekStart, statsJson (deterministic), narrative?, generatedAt`

### coach_note
`source(CLAUDE_REPO|IN_APP), content (markdown), fetchedAt, repoSha?`

### life_mode (v2 — 002 FR-D09)
`mode(NORMAL|SICK|TRAVEL|BREAK), startDay, plannedEndDay?, endedDay?, note?` — logical days
(yyyy-MM-dd). A mode started mid-day covers that whole day; `endedDay` is Normal again;
`plannedEndDay` is the last planned day (inclusive). At most one open period (no `endedDay`).

### weekly_story (v2 — 002 FR-D10)
`weekStart (Monday), cardsJson (WeeklyStory, deterministic), narrative?, viewedAt?` — one live row per week.

## Not in the database
- Secrets (GitHub token): encrypted DataStore, never backed up. The AI key is gone (D-52: Kalil calls
  no AI; recognition runs in the owner's Claude app).
- Photos: `files/photos/yyyy/MM/<uuid>.jpg` (≤ 300 KB), kept as the meal's picture only — photos are no
  longer sent for analysis (D-52), so `aiStatus` PENDING/PROPOSED/FAILED appear only on legacy rows.
  Included in L2 folder backups as a separate `photos/` directory (optional toggle), excluded from L3;
  uploaded to L4 (`photos/`, legacy) only when "Share photos with Claude" is on. A photo file is deleted
  only when no live entry references it (copies share it, G19).
- Device-local state (G4, `noBackupFilesDir`, never auto-backed-up or restored): installId, deviceId,
  adoptedFromChecksum, adopted folder, push cursors, lastBackupCounts, the alarm ledger.

## Schema v1 notes (builder, T019)
- Implemented as Room schema **version 1** (`android/app/schemas/app.kalil.data.KalilDatabase/1.json`).
- Enums are stored by constant name (TEXT); constants are append-only (`app.kalil.core.model`).
- `food_item.entryId` has a foreign key to `food_entry` without cascade (soft deletes).
- `step_day` and `day_status` have a unique index on `logicalDay` (rows are updated in place).
- `meal_window.daysMask`: bit 0 = Monday … bit 6 = Sunday (127 = every day).

## Schema v3 (004, v1.4.0 — G5, D-58)
Additive only: `ALTER TABLE … ADD COLUMN` for each row below (`V3_COLUMNS` in `KalilDatabaseFactory.kt`)
plus one index. Every `DEFAULT` has a matching `@ColumnInfo(defaultValue = …)`.

| Table | Column | Meaning |
|---|---|---|
| `food_entry` | `claudeRef` TEXT? | Claude's meal `ref` from the `kalil` block (never an `ex-` example ref); a correction with the same ref updates this entry (G10). |
| `food_entry` | `claudeFingerprint` TEXT? + **non-unique** index `index_food_entry_claudeFingerprint` | Fingerprint of the imported block; duplicate check = same fingerprint, not deleted, created in the last 24 h (G9). |
| `food_entry` | `copiedFromId` TEXT? | Source entry of a copy / duplicate / "כמו אתמול" (G19); such entries never teach meal times (G14). |
| `food_entry` | `importedAt` INTEGER? | When a Claude meal was imported; edited after import ⇔ `updatedAt > importedAt` (G10). |
| `food_item` | `qty` REAL? | Count as logged ("4"). |
| `food_item` | `unit` TEXT? | A code — `piece` · `g` · `ml` · `cup` · `tbsp` · `slice` · `serving` — **or a named-portion name** of the linked food's `servingsJson` (e.g. `פרוסה דקה`; T464). Shown as itself while it is a code or still one of that food's portions; otherwise (no `libraryFoodId`, or the portion was renamed/removed) shown as `serving`, grams kept as the kcal source. Documentation only: no type, field or `formatVersion` change. |
| `food_item` | `ml` REAL? | A drink item's volume; linked to its `water_entry` (G13). |
| `library_food` | `basis` TEXT? | `per100g` (values per 100 g, servingGrams = 100) · `perServing` (values per servingGrams) · null = legacy (per servingGrams). |
| `library_food` | `servingsJson` TEXT? | Named portions `[{"name","grams"}]`. |
| `library_food` | `archivedAt` INTEGER? | Hidden from recents, search and My foods; past entries keep their values; an "archived" filter restores it. `deletedAt` stays the tombstone (G23). |
| `library_food` | `totalGrams` REAL? | A recipe's total cooked weight; recipe ⇔ `isMeal && totalGrams != null`, values are for the whole recipe, a share = grams / totalGrams (G23). |
| `library_food` | `origin` TEXT NOT NULL DEFAULT `'LEARNED'` | `LEARNED` (from logging) · `OWNER` (created in My foods; filter "שלי"). |
| `library_food` | `lastQty` REAL?, `lastGrams` REAL? | The last amount used, for quick-log; updated in the log transaction (G23). |
| `water_entry` | `drink` TEXT NOT NULL DEFAULT `'water'` | Drink code: `water` `sparkling` `tea` `coffee` `coffee_milk` `milk` `juice` `soda` `diet_soda` `beer` `other` (unknown → `other`, G12). Every drink counts 100 % toward the fluid goal. |
| `water_entry` | `foodEntryId` TEXT? | The food entry this caloric drink created (drink side owns it, G13). |
| `water_entry` | `foodItemId` TEXT? | The Claude food item this drink came from (item side owns it, G13). |
| `fast_log` | `kind` TEXT NOT NULL DEFAULT `'PLANNED'` | `PLANNED` (by the fasting window) · `EARLY` (by "Start fast"); D-55, G15. |
| `weekly_summary` | `noticePostedAt` INTEGER? | When its notification was posted (post first, then mark; idempotent, SM-T-17). |

- `food_entry.source` gains `CLAUDE` (append-only enum, no column change). Meals imported by 1.3 stay
  `TEXT` with no ref; there is no backfill (B13).
- Push cursor: no column. Every repository write stamps `updatedAt = max(now, hwm + 1, row.updatedAt + 1)`
  (the DB write clock, B1), so "updatedAt > lastPushed" survives clock jumps.

## Schema v4 (008, v1.7.0 — D-72, FR-E40)
Additive only: `ALTER TABLE … ADD COLUMN` for each row below (`V4_COLUMNS` in `KalilDatabaseFactory.kt`); no
index, no data rewrite. Every `DEFAULT` has a matching `@ColumnInfo(defaultValue = …)`.

| Table | Column | Meaning |
|---|---|---|
| `day_status` | `state` TEXT? | How the day was closed: `COMPLETE` · `PARTIAL` · `FASTED`; null = no state (a ≤ 1.6 row, or reopened). A row with `markedComplete = 1` and `state = null` reads as `COMPLETE` (`DayState.of`). An unknown name from a later Kalil restores as null (A-10). |
| `day_status` | `skippedSlots` TEXT NOT NULL DEFAULT `''` | The meals he marked „לא אכלתי“: `MealSlot` names, sorted, comma-separated (`SkippedSlots` codec; unknown names dropped on read). A skip under a live entry is not effective (A-4). |

- `markedComplete` stays and is kept in sync by the one writer (`DayStatusRepository`): `true` ⇔ `state ∈
  {COMPLETE, FASTED}`.
- Append-only enum constants (no column change): `food_entry.source` gains `ESTIMATE` (a rough size, never learned
  or suggested, FR-E32); `reminder_config.type` gains `CLOSE_DAY` (`scheduleJson` `{atMin}`, default 21:00, FR-E10).

## Schema v5 (009, v1.8.0 — D-81, FR-RX50)
Additive only: five CREATE TABLE (+ indexes) for the optional medication module (`V5_TABLES`, SQL copied from
`5.json`) and one nullable ADD COLUMN (`V5_COLUMNS`); no data rewrite. All five tables are `Versioned` (`id`,
`createdAt`, `updatedAt`, `deletedAt`), written only by `MedicationRepository`, listed in `MedTables.ALL`, and **never
exported to the data repo** (backup scope REPO, FR-RX52). Enums are stored by name, appended last only.

| Table | Columns (besides Versioned) | Notes |
|---|---|---|
| `med_settings` | `enabled` INTEGER NOT NULL, `enabledAt` INTEGER?, `introSeenAt` INTEGER?, `lastSummaryTo` TEXT?, `summaryOffers` TEXT NOT NULL DEFAULT `''`, `offRangesJson` TEXT NOT NULL DEFAULT `'[]'` | Singleton `id = "med"`; absent row = the module is off (FR-RX01, RX08). `offRangesJson` = `[{from, to}]` epoch millis, the stretches it was off (A-10). |
| `medication` | `name` TEXT, `form` (`INJECTION`·`PILL`·`OTHER`), `schedule` (`WEEKLY`·`DAILY`·`NONE`), `weekday` INTEGER? (ISO 1–7), `timeMin` INTEGER?, `doseText` TEXT, `doseChangesJson` TEXT NOT NULL DEFAULT `'[]'`, `instructions` TEXT?, `leafletUrl` TEXT?, `startDay` TEXT, `endedDay` TEXT?, `sitesOff` TEXT NOT NULL DEFAULT `''`, `reminderOn` INTEGER, `notifSlot` INTEGER, `sortOrder` INTEGER | ≤ 5 live; `notifSlot` 0–4 (stable notification id); `doseText` is the user's own words, never parsed (FR-RX70). |
| `med_dose` | `medicationId` TEXT, `logicalDay` TEXT, `dueAt` INTEGER?, `takenAt` INTEGER?, `status` TEXT? (`TAKEN`·`SKIPPED`; null = unknown), `doseText` TEXT, `site` TEXT?, `note` TEXT? | Index (`medicationId`, `dueAt`). A scheduled answer's id = `dose-<medicationId>-<dueLocalDate>` (A-2), an extra log a UUID. |
| `med_side_effect` | `logicalDay` TEXT, `loggedAt` INTEGER, `symptom` TEXT, `severity` TEXT (`MILD`·`MODERATE`·`SEVERE`), `note` TEXT? | Index `logicalDay`. Id `se-<day>-<SYMPTOM>`; OTHER a UUID. |
| `med_task` | `kind` TEXT (`BLOOD_TEST`·`DIETITIAN`·`FOLLOW_UP`·`RENEWAL`·`OTHER`), `title` TEXT?, `dueDay` TEXT?, `remindDaysBefore` INTEGER?, `remindAtMin` INTEGER?, `repeatMonths` INTEGER?, `doneAt` INTEGER?, `note` TEXT? | Index `dueDay`. |
| `step_day` (+ column) | `walkMinutes` INTEGER? | Brisk walking minutes (≥ 100 steps/min, max'ed with logged WALK/RUN minutes; NC-2 (a), a general feature); null = not computed. |

## Schema v7 (016, v1.9.7 — FR-MA120, D-120, D-126)
Additive only (`MIGRATION_6_7`: `V7_COLUMNS` + `V7_TABLES`, SQL equal to `7.json`); no data rewrite, nothing parsed.

| Table | New columns | Notes |
|---|---|---|
| `medication` | `ingredient` TEXT? (`TIRZEPATIDE`·`SEMAGLUTIDE`; null = other / not sure), `doseMg` REAL?, `eveOn` INTEGER NOT NULL DEFAULT 1, `eveMin` INTEGER NOT NULL DEFAULT 1200, `supplyPerPack` INTEGER?, `supplyCount` INTEGER?, `supplySetAt` INTEGER? | `ingredient` and `doseMg` exist only for the estimate chart (D-120); doses left are derived (`Supply.left`), never a running number. |
| `med_dose` | `doseMg` REAL? | The mg in effect for the due's date when marked (A-17). |
| `med_hunger` (new) | `logicalDay` TEXT, `value` INTEGER (0–10) | Index `logicalDay`; id `hunger-<yyyy-MM-dd>`, one per day (D-126). Module data: `MedTables.ALL`, never in the data repo. |

## Migrations
- **1 → 2** (002 T231/T234, `MIGRATION_1_2`): CREATE `life_mode` and `weekly_story` (+ indexes).
  No v1 table or row is touched; `MigrationTest.v1_to_v2_everyRowSurvives…` proves it.
- **2 → 3** (004 T410, `MIGRATION_2_3`): the v3 columns above + the fingerprint index. No row is rewritten;
  existing rows get the defaults (null, `LEARNED`, `water`, `PLANNED`).
- **3 → 4** (008 T541a, `MIGRATION_3_4`): the v4 `day_status` columns above. No row is rewritten; existing rows get
  `state = null`, `skippedSlots = ''`. `MigrationTest › F45_E1` proves it on real-shaped v3 rows; schema 3 stays
  frozen (`FROZEN_V3_SHA256`).
- **4 → 5** (009 T561a, `MIGRATION_4_5`): the v5 tables and indexes above + `step_day.walkMinutes`. No row is
  rewritten; the module tables start empty (the module is off). `MigrationTest › F46_R2` proves it on real-shaped v4
  rows; schema 4 stays frozen (`FROZEN_V4_SHA256`).
- **5 → 6** (011 T602, `MIGRATION_5_6`): the device-only `change_journal`. Schema 5 frozen (`FROZEN_V5_SHA256`).
- **6 → 7** (016 T721, `MIGRATION_6_7`): the v7 columns and `med_hunger` above. No row is rewritten; existing
  medications get `eveOn = 1`, `eveMin = 1200` and nulls. `MigrationTest › F97_G1` proves it on module data (2
  medications, 10 doses, a symptom, a task); schema 6 stays frozen (`FROZEN_V6_SHA256`), 7 frozen at
  `FROZEN_V7_SHA256`.
- **Freeze rule (D-58):** there is no "one migration per release" rule. Once any build with schema N leaves
  the branch (alpha, beta or a chat APK), schema N is frozen; a column found missing later is an N → N+1
  migration, never an edit to N (a changed released schema = Room identity mismatch = data unreachable).
  A test fails if a released `schemas/…/N.json` changes. No APK with schema 3 leaves the branch before
  T419 (B3).
- **Downgrade (G6):** a database opened by an older app is caught at open → "this data needs a newer
  Kalil" + Export, never a crash loop.
- Schema exported (`room.schemaLocation`) and committed. Every version bump adds a
  `Migration` + a `MigrationTestHelper` test. Destructive fallback is disabled.
