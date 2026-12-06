# Data model: change journal (011, schema 6)

Binding for T601–T603, T606 and T607. It extends [plan.md](./plan.md) §1–§3. The existing tables are not changed.

## Built as (1.9.1 finish, drift D191-04, 2026-12-06) — this wins over the 1.9.0 block below
- **Precondition, ROW:** as below, and a ROW that a **later, still-live** group TOUCHed with a real change (not only
  `updatedAt`) is "changed since" too (F1-05). A no-op revert (nothing would change) is refused (F1-34).
- **Precondition, DELTA:** in a library-only group (a My foods edit) a DELTA row whose definition fields (any column but
  `JournalTables.USE_FIELDS` and bookkeeping) changed since is refused as "changed since" (F1-15); a DELTA that only
  moved use counts still reverts as a clamped inverse.
- **`latestGroupOf`** reads only `role = 'ROW'` rows (F1-04), so a TOUCH or DELTA never makes a row "changed since".
- **`at` is monotonic:** `ChangeWriter` stamps `now`, or `newestAt + 1` when the newest group is ahead of `now`; if
  that newest group is more than `WAIT_MS` (60 days) ahead (a clock once set far forward), `now` is used (F1-38,
  F1-63).
- **Retention:** `JournalRetention.prune` deletes nothing while the clock is more than `WAIT_MS` past the newest change
  (F1-38), so "kept for 30 days" can be longer after a long break.
- **Sheet:** no action on a group that was ever reverted (F1-16); an original whose undo was redone shows neither a
  verb nor „בוטל ב-“ (ux §13.7).
- **Health Connect:** a day changed in Kalil after the record's `lastModifiedTime` is not re-imported, so an undone HC
  update stays undone (F1-29).
- **DAO (1.9.1):** the list below plus `newestAt()` and `after(groupId)` (the later groups for the F1-05 check).
- **Order (1.9.1, review 3 RX4):** the bar and „שינויים“ list groups by `at` (`ChangeGroups.newestFirst`; the DAO's
  `groups()` adds `_rowid_` only for equal `at`), while a notification's Undo finds a row's group by `_rowid_`
  (`latestGroupOf`, RR2). They agree because `at` is monotonic (above); only a group more than `WAIT_MS` ahead (a
  clock once set far forward) breaks it, and that group's `madeDay` is a later day, so today's bar never shows it.

## Built as (drift D11-17, 2026-12-04) — read this before the sections below
The amendments (A-2, A-3, A-24) and the build changed these points; where a section below differs, this wins.
- **Table:** two more columns, `madeDay TEXT NOT NULL` (the logical day the change was *made*, A-3) and `role TEXT NOT
  NULL` (`ROW` · `TOUCH` · `DELTA`, A-2); three indices `(logicalDay, at)`, `(groupId)`, `(madeDay, at)`.
  `MIGRATION_5_6` = 4 statements (`V6_TABLES` in `KalilDatabaseFactory.kt`: the CREATE TABLE and 3 CREATE INDEX).
- **Snapshots:** `beforeJson`/`afterJson` are SQLite column maps of the row (`JournalRecorder`, `Revert.kt`), not
  backup DTO JSON. `afterUpdatedAt` is informational.
- **Precondition (A-2):** a `ROW` revert needs the row's current **content** (every column but `updatedAt`) to equal
  `afterJson`; `updatedAt` is not compared. `day_status` is compared and reverted field-wise. `TOUCH` rows are never
  checked or reverted; `DELTA` (library use counts) reverts as an inverse.
- **Writer:** `ChangeWriter.change(hint) { … }` (a `ChangeHint` with area/kind/summary) runs one Room transaction;
  rows are recorded by per-connection TEMP triggers (`JournalRecorder`), not by `ChangeTx.put/tombstone`. The day
  lock (`DayLockGuard`, D-94) runs inside the same transaction before the rows are journaled.
- **DAO (as built):** `insertAll`, `group`, `groups()` (Flow) / `groupsNow()`, `dismiss`, `prune`, `clearAll`,
  `deleteMedGroups`, `latestGroupOf`, `createdBy`, `count`, `all`. Callers outside the journal package:
  `MedicationRepository`, `ReminderScheduler`, `MedActionReceiver` (notification Undo → `revert`).
- **Tables:** `meal_window` is journaled for the meal-move answer only (A-24). `ChangeSummary` also carries `day`,
  `toDay`, `kcalBefore`, `dayAction`, `revertsKind` and `medPart`.
- **Bar:** journal-only — the newest group made today and not dismissed (A-3); the in-memory `UndoEvent` is no longer
  part of it.

## 1. Table `change_journal`

| Column | Type | Null | Meaning | Rules |
|---|---|---|---|---|
| `id` | TEXT PK | no | Random UUID of the journal row | One row per touched data row |
| `groupId` | TEXT | no | One user action = one group | All rows of one `ChangeWriter.change {}` share it |
| `at` | INTEGER | no | Epoch ms (injected `Clock`) | Same value for all rows of a group |
| `logicalDay` | TEXT | no | ISO date of the **affected** day (day start 04:00 aware) | A copy to another day uses the **target** day; a move between days writes one group under the target day with `summary.fromDay` |
| `area` | TEXT | no | `FOOD` · `WATER` · `WEIGHT` · `MOVEMENT` · `DAY` · `MED` | Drives the filters and the 🕒 per area |
| `kind` | TEXT | no | `ADD` · `EDIT` · `MOVE` · `COPY` · `DELETE` · `DAY` · `REVERT` | `DAY` = day-state changes (close, reopen, skipped meal) |
| `source` | TEXT | no | `APP` · `NOTIFICATION` · `CLAUDE` · `HEALTH_CONNECT` · `WIDGET` · `SHORTCUT` | Shown as the second line in the sheet. 1.9 produces `APP`, `NOTIFICATION`, `WIDGET`, `HEALTH_CONNECT`; `CLAUDE`/`SHORTCUT` are kept (stored by name), unused (D11-14) |
| `tableName` | TEXT | no | The Room table of the row | Only tables in §3 |
| `rowId` | TEXT | no | That row's primary key | |
| `beforeJson` | TEXT | yes | The row before (backup DTO JSON) | null = the row did not exist |
| `afterJson` | TEXT | yes | The row after | Never null for user data (deletes are tombstones) |
| `afterUpdatedAt` | INTEGER | yes | `updatedAt` of the row after the write | The revert precondition |
| `summaryJson` | TEXT | no | The sentence's data, locale-free (§2) | Same on every row of a group; the UI reads the first row |
| `revertsGroupId` | TEXT | yes | Set on `REVERT` groups | Redo = a revert of this group |
| `dismissedAt` | INTEGER | yes | Set when the change bar's ✕ hides it (a tab switch doesn't) | Written on all rows of the group |

Indices: `(logicalDay, at)` and `(groupId)`. The SQL is in plan.md §1. `MIGRATION_5_6` contains only those 3
statements.

Kotlin: `ChangeJournalEntity` in `data/entity/ChangeJournalEntity.kt`, `ChangeJournalDao` in `data/dao/`, registered in
`KalilDatabase` (version 6). Enums are stored by `name` (existing converters).

## 2. `summaryJson` (`:core` `ChangeSummary`, kotlinx.serialization)

```kotlin
@Serializable data class ChangeSummary(
  val v: Int = 1,                   // summary schema version; unknown v → generic sentence
  val area: Area, val kind: Kind,
  val names: List<String> = emptyList(), // item / drink / medication names, user text as written
  val count: Int = 1,               // rows the user thinks of (items, drinks), not journal rows
  val kcal: Int? = null, val ml: Int? = null, val kg: Double? = null, val minutes: Int? = null,
  val slot: MealSlot? = null, val toSlot: MealSlot? = null,
  val fromDay: String? = null, val toDay: String? = null,
  val dayAction: DayAction? = null,  // CLOSE | REOPEN | SKIP_MEAL | UNSKIP_MEAL
  val revertsKind: Kind? = null,     // on REVERT groups: what was reverted
)
```
Rendering (`ui/changes/ChangeSentence.kt`, plurals and bidi isolation from copy.md) uses the first 2 names; with
more it adds "+N". Medication summaries hold only the medication's name. They never hold a dose (D-80 red line, the
sentence is "נרשם: <name>").

### Examples (one per kind)
| Action | Journal rows | summaryJson |
|---|---|---|
| Log yogurt to snack (search) | food_entry +1, food_item +1, library_food (useCount) +1 | `{"area":"FOOD","kind":"ADD","names":["יוגורט 3%"],"count":1,"kcal":150,"slot":"SNACK"}` |
| Claude import of a 4-item lunch | food_entry 1 + food_item 4 + library_food deltas | `{"area":"FOOD","kind":"ADD","names":["סלט","חזה עוף"],"count":4,"kcal":640,"slot":"LUNCH"}`, source `APP` (an in-app import, D11-14) |
| Edit amount 150 g → 200 g | food_item 1 (+ food_entry `updatedAt`) | `{"kind":"EDIT","names":["אורז"],"kcal":260}` |
| Move 2 items lunch → dinner | food_entry 1–2 | `{"kind":"MOVE","names":[…],"count":2,"slot":"LUNCH","toSlot":"DINNER"}` |
| Copy yesterday's breakfast to today | new rows | `{"kind":"COPY","count":3,"fromDay":"2026-12-02","toDay":"2026-12-03"}` |
| Delete a drink | water_entry 1 (tombstone) | `{"area":"WATER","kind":"DELETE","names":["מים"],"ml":250}` |
| Quick drink from a notification | water_entry 1 | `{"area":"WATER","kind":"ADD","ml":250}`, source `NOTIFICATION` |
| Weigh-in from Health Connect | weight_entry 1 | `{"area":"WEIGHT","kind":"ADD","kg":84.2}`, source `HEALTH_CONNECT` |
| Close the day | day_status 1 | `{"area":"DAY","kind":"DAY","dayAction":"CLOSE"}` |
| Dose „נלקח“ | med_dose 1 | `{"area":"MED","kind":"ADD","names":["<med name>"]}` |
| Undo of the yogurt delete | food_entry + food_item restored | `{"kind":"REVERT","revertsKind":"DELETE","names":["יוגורט 3%"],"kcal":150}` |

## 3. Journaled tables (T603 inventory)
`food_entry`, `food_item`, `library_food` (only deltas made as a side effect of a log or a user edit in My foods),
`water_entry`, `weight_entry`, `workout_log`, `micro_workout_log`, `day_status`, `fast_log`, `check_in`, `med_dose`,
`med_side_effect`, `med_task`.

**Not journaled** (settings or derived data, recomputed or owned elsewhere): `profile`, `reminder_config`,
`meal_window`, `fasting_config`, `life_mode`, `target_history`, `weekly_story`, `weekly_summary`, `coach_note`,
`claude_message`, `step_day`, `workout_plan`, `micro_exercise`, `medication`, `med_settings`. A STEP 0 finding may
move a table between the lists; the rule is "would the owner ask *what happened to it*?".

## 4. Grouping rules
1. One call to `ChangeWriter.change {}` = one group. Callers never open two for one user action.
2. Bulk actions (selection mode delete/move/copy, „כמו אתמול“, a Claude import, closing a day with N skipped meals)
   = **one** group.
3. Each "+" in the meal tray is its own group (each one can be undone alone). „סיום“ writes nothing.
4. A revert = one new group with `kind = REVERT`, `revertsGroupId = <reverted group>`.
5. Derived recomputes (totals, fasting state, the D-54 day-state recompute) happen in after-write and after-revert
   hooks and are **not** journaled.

## 5. Revert precondition
For each row of the group: `current.updatedAt == afterUpdatedAt`; a row absent now with `afterJson == null` also
passes. Otherwise `Changed(rowIds)`, and nothing is written (all or nothing). The revert writes `beforeJson` back with
a **new** `updatedAt` (so a later redo has a precondition). A null `beforeJson` = tombstone the row (`deletedAt = now`).
It is never a hard delete.

## 6. Retention, backup, privacy
- `DailyChecksWorker` deletes groups whose `at` < now − 30 days, in one statement per day (the Recently-deleted window, DR-04).
  Tombstones themselves are kept forever (D-40).
- **Not** in `BackupData` and **not** in `DataRepoExporter`. Tests assert that the backup JSON and the repo export have
  no journal key. The backup format stays 4.
- Restore (`RestoreService`) deletes all journal rows in the same transaction and writes one info flag
  (`DeviceLocalStore.journalResetAt`) for the sheet's "restore replaced the data" line.
- Android Auto Backup copies the DB file with the journal like any table (D-88).
- Journal JSON and sentences are never logged (`KLog`); `Redaction`/`MedNames` already cover names in crash text. The
  user-shared DB copy (D-93) includes the journal like every table (STEP 0 A-21).
- With the medication module off, `MED` groups are hidden in the sheet and the bar but kept. „מחק את נתוני הליווי“
  also deletes `MED` journal rows.

## 7. DAO (minimum)
```kotlin
@Insert suspend fun insertAll(rows: List<ChangeJournalEntity>)
@Query("SELECT * FROM change_journal WHERE groupId = :g") suspend fun group(g: String): List<ChangeJournalEntity>
@Query("""SELECT * FROM change_journal WHERE logicalDay = :day ORDER BY at DESC""")
fun forDay(day: String): Flow<List<ChangeJournalEntity>>            // grouped in the repository
@Query("""SELECT * FROM change_journal WHERE logicalDay = :day AND dismissedAt IS NULL
          ORDER BY at DESC LIMIT 1""") fun latestUndismissed(day: String): Flow<ChangeJournalEntity?>
@Query("UPDATE change_journal SET dismissedAt = :t WHERE groupId = :g") suspend fun dismiss(g: String, t: Long)
@Query("DELETE FROM change_journal WHERE at < :cutoff") suspend fun prune(cutoff: Long): Int
@Query("DELETE FROM change_journal") suspend fun clearAll()          // restore only
```
The architecture test allows these calls only from `ChangeWriter`, `ChangeJournalRepository`, `DailyChecksWorker` and
`RestoreService`.

## 8. Tests that pin this file
- `Migration5To6Test`: data in all schema-5 tables survives; the table and indices exist; `FROZEN_V5_SHA256` is
  unchanged; `FROZEN_V6_SHA256` is set.
- `ChangeSummarySerializationTest`: round trip; unknown `v` → generic sentence; unknown fields ignored.
- `RevertPropertyTest` (`:core`): plan.md §3 invariants, 1,000 random sequences, fixed seed.
- `JournalNotExportedTest`: backup JSON + repo export contain no journal.
- `JournalPruneTest`: 31-day-old groups go, 29-day-old stay, with a fake clock.
