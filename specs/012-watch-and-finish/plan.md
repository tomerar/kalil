# Plan: the watch fills in, plus the 1.9 leftovers (012) → v1.9.2

Paths are under `android/app/src/main/kotlin/app/kalil/` unless they start with `android/` or `specs/`.

## Constitution check
- I No data loss: no schema change (stays 6, `FROZEN_V6_SHA256` untouched), backup format stays 4; imports are
  insert-if-absent; the corruption handler moves, never deletes (FR-W70). Passes.
- II Pure logic in `:core`, test-first: `WatchWorkouts` (type map, filters, dedupe, overlap), `SleepNight`,
  `SleepLine` (show / not). Passes.
- IV Supportive copy: the sleep line is a statement, no grade; no calories-burned "earned" framing (D-97). Passes.
- P8–P15: two ways to connect (Settings + Movement link), tap budgets in the spec, optional by default (P13), the
  watch never decides (P15). Passes.
- Ponytail: no new table, worker, enum value, screen (the recovery screen reuses NewerDataScreen), chart or setting
  beyond the two switches.

## 1. No schema change — why it is enough
`WorkoutLogEntity` already has `distanceM` and `source: MeasureSource { MANUAL, HEALTH_CONNECT }`
(`data/entity/BodyEntities.kt:96`). Dedupe needs a stable key → the primary key itself: `id = "hc-" + metadata.id`.
Insert-if-absent (`@Insert(onConflict = IGNORE)` or an explicit exists-check inside the `ChangeWriter` transaction)
covers re-import, edits and tombstones in one rule *(A-10: built as the explicit exists-check only)*. Sleep is not stored (FR-W33) → no table.

## 2. Health Connect
- Manifest: add `android.permission.health.READ_EXERCISE`, `READ_DISTANCE`, `READ_SLEEP`,
  `READ_HEALTH_DATA_IN_BACKGROUND`. The permissions-rationale activity text (already registered, manifest line ~72)
  names exercise and sleep and says nothing leaves the phone except as today (workouts in the user's own backup/repo).
- New `health/HealthConnectWorkouts.kt` next to `HealthConnectWeights` (same shape: `permissions`, `available()`,
  `needsUpdate()`, `granted()`, `importIfEnabled(days = 7)`). Reads `ExerciseSessionRecord` in the window; for RUN/WALK
  aggregates `DistanceRecord.DISTANCE_TOTAL` over each session's time range. Hands plain values to `:core`
  `WatchWorkouts.plan(...)`, then writes the result through `ChangeWriter` (`Source.HEALTH_CONNECT`, one group).
  `runCatching` around every call; a failure logs (masked, D-93) and imports nothing.
- New `health/HealthConnectSleep.kt`: `lastNight(day)` reads `SleepSessionRecord` ending in the FR-W31 window and calls
  `:core` `SleepNight.of(...)`. Stores the two `DeviceLocalStore` values only. *(Built: the night in memory only; on
  disk only the dismissed day — questions #8, drift D12-06.)*
- Call sites: `KalilApplication` (foreground, next to line ~100 `healthWeights.importIfEnabled()`), `HealthSettings`
  (switch on), the Movement area's ViewModel `init`, `MovementAlarms.workout()` and `nudge()` before deciding
  "already done today" (`withTimeoutOrNull(5_000)`). *(A-7: the foreground call is `MainActivity.onStart`, throttled
  to 10 min; A-22: the reminder import runs in `MovementAlarms.post()` for WORKOUT, WORKOUT_LATER and NUDGE.)*
- Settings flags: two booleans in `SettingsStore` (`healthConnectWorkouts`, `healthConnectSleep`), default false,
  plus `watchLinkDismissed` in `DeviceLocalStore`. Settings are already in the backup (check the settings backup
  contract: if `SettingsStore` fields are serialized into backup format 4 with defaults, a new field with a default is
  backward compatible — confirm with the `kalil-migration` skill and a fixture round-trip; if not, keep the flags
  device-only). *(A-14: device-only — not in `PortableSettings`; backup format 4 and its fixtures unchanged.)*

## 3. `:core` (test-first)
```kotlin
object WatchWorkouts {
    data class Session(val id: String, val startMs: Long, val endMs: Long, val exerciseType: Int,
                       val pausedMs: Long, val distanceM: Int?, val title: String?)
    data class Existing(val id: String, val logicalDay: String, val type: WorkoutType, val manual: Boolean, val live: Boolean)
    fun typeOf(exerciseType: Int): WorkoutType
    fun plan(sessions: List<Session>, existing: List<Existing>, dayOf: (Long) -> String): List<Planned>
}
object SleepNight { fun of(sessions: List<Interval>, awake: List<Interval>, day: LocalDate, zone: ZoneId): Int? }
object SleepLine { fun show(minutes: Int?, day: LocalDate, today: LocalDate, nowMinute: Int, dismissedDay: LocalDate?): Boolean }
```
`:core` does not depend on the Health Connect library: the app maps HC constants to the `Int` values; the table test
uses the documented constant values.

## 4. Food item rows (D11-06)
A view change in the Food area: `FoodAreaUiState` rows become `ItemRow(entryId, itemIndex, …)` with an optional
`GroupLabel(entryId, source, time)`. Selection keys are `(entryId, itemIndex)`. `ChangeWriter` gains no new kind:
item delete = the existing entry EDIT (or entry DELETE when it was the last item); item move = DELETE-item + ADD-entry
in one group (revert restores both). *(A-9: built keyed by `FoodItemEntity.id`, never an index; an item move is
`FoodRepository.moveParts` — the items keep their ids in one new entry, one MOVE group whose revert re-joins them.)* Reuse `ItemEditor` (007 shared editor) and the 011 group-label token. New
screenshots for Food (he/en, light/dark, 200 %) replace the entry-row goldens; the owner sees them in the final round.

## 5. Add-flow details (D11-10)
`AddFoodScreen` / the tray composable: item tap → `ItemEditor` sheet; trailing icon in the search `TextField`;
„סרוק עוד“ as the tray's first line with a 10 s timer (T634 D12-07: the timer only — another tray action leaves it;
R-9: with TalkBack on it never times out); the return highlight reuses the 011 `highlight` motion token, keyed by the
flow's entry ids (A-11, not the journal group).

## 6. Corrupt database (A-25)
Room builder → `.openHelperFactory(SafeOpenHelperFactory(FrameworkSQLiteOpenHelperFactory()))` whose callback wraps
Room's callback and overrides `onCorruption(db)`: copy `kalil.db`, `-wal`, `-shm` to `files/corrupt/<ts>/` (copy,
fsync, size check), then let the open continue on a fresh file **only after** writing the marker
`files/corrupt/PENDING`. `MainActivity` checks the marker before the nav graph → `CorruptDataScreen` (NewerDataScreen's
layout and share code, new copy). „שחזר מהגיבוי האחרון“ = the existing restore path with the folder's newest backup;
success clears the marker. `DatabaseVersionGuard`'s no-op error handler (T593) stays. `backup_rules.xml` and
`data_extraction_rules.xml` exclude `restore-safety/` and `corrupt/`; the writer of `restore-safety/` prunes to 3 *(A-1: nothing
is pruned — every copy is kept)*.
`FolderBackupWriter.preserveExisting`: read `source` into a local once.

## 7. Performance
Foreground import: ≤ 300 ms off the main thread on the reference device for 7 days of sessions; never delays the first
frame (launched after it, like weights). Sleep read ≤ 150 ms, once a day.

## 8. Order (one task = one commit)
STEP 0 → `:core` (T621, T622) → workouts (T623–T626) → sleep (T627–T628) → item rows (T629) → add-flow (T630) →
A-25 (T631–T632) → QA (T633) → reviews (T634) → release (T635).
