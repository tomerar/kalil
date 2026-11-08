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

### micro_workout_log
`loggedAt, logicalDay, exerciseId, amount, status(DONE|SKIPPED)`

### step_day (cache from Health Connect)
`logicalDay (unique), steps`

### reminder_config
`type(WATER|MEAL|WEIGH_IN|WORKOUT|WALK), enabled, scheduleJson, quietStartMin,
quietEndMin`

### check_in
`loggedAt, reason(HUNGRY|BORED|STRESSED|TIRED|SOCIAL|CRAVING|OTHER), entryId?`

### day_status
`logicalDay (unique), markedComplete(bool)`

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
- Secrets (AI key, GitHub token): encrypted DataStore, never backed up.
- Photos: `files/photos/yyyy/MM/<uuid>.jpg` (≤ 300 KB). Included in L2 folder backups as
  a separate `photos/` directory (optional toggle), excluded from L3; uploaded to L4
  (`photos/`) only when "Share photos with Claude" is on.

## Schema v1 notes (builder, T019)
- Implemented as Room schema **version 1** (`android/app/schemas/app.kalil.data.KalilDatabase/1.json`).
- Enums are stored by constant name (TEXT); constants are append-only (`app.kalil.core.model`).
- `food_item.entryId` has a foreign key to `food_entry` without cascade (soft deletes).
- `step_day` and `day_status` have a unique index on `logicalDay` (rows are updated in place).
- `meal_window.daysMask`: bit 0 = Monday … bit 6 = Sunday (127 = every day).

## Migrations
- **1 → 2** (002 T231/T234, `MIGRATION_1_2`): CREATE `life_mode` and `weekly_story` (+ indexes).
  No v1 table or row is touched; `MigrationTest.v1_to_v2_everyRowSurvives…` proves it.
- Schema exported (`room.schemaLocation`) and committed. Every version bump adds a
  `Migration` + a `MigrationTestHelper` test. Destructive fallback is disabled.
