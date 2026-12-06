# Plan: calm home, safe changes (011) → v1.9.0

**Inputs:** [spec.md](./spec.md) (P14, FR-H01…H73), [gaps.md](./gaps.md), [tasks.md](./tasks.md),
[mockups.html](./mockups.html). This plan is the architect's proposal; STEP 0 may amend it.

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
  **1.9.1 (drift D191-04):** a later live TOUCH with a real change, or a changed My foods definition under a DELTA,
  makes a revert "changed since"; `latestGroupOf` is ROW-only; `at` is monotonic; prune waits — see data-model.md
  › Built as (1.9.1 finish).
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

## Constitution check
| Principle | How 011 complies |
|---|---|
| I Data is sacred | Nothing is ever hard-deleted by the journal: deletes stay tombstones (`deletedAt`), and revert writes a new state. Schema 6 is CREATE only, with a tested migration, and the backup format is unchanged. |
| II Deterministic core | Revert preconditions, grouping, summaries and tray totals live in `:core`, test-first. |
| III Local-first | The journal is device-only. No network. |
| IV Kindness | Change sentences are neutral („נמחק: יוגורט“), never "you made a mistake". |
| V Low friction | Tap budgets in the spec (SC-H3) and the function table (SC-H4). |
| VI Test-first | Property test reverse ∘ apply = identity; migration test; architecture test. |
| VII Reuse | ItemEditor (007), selection mode (004), RecentlyDeleted (DR-04), `DataMutex`, `UndoEvent`/`SideEffects`, the backup DTO serializers for snapshots. |
| P13 | Medication rows are journaled, but only shown when the module is on. The journal never leaves the phone (exporter, `BackupScope`, crash masking). |

## 1. Data: `change_journal` (schema 6)
```sql
CREATE TABLE change_journal (
  id TEXT NOT NULL PRIMARY KEY,          -- random UUID
  groupId TEXT NOT NULL,                 -- one user action = one group
  at INTEGER NOT NULL,                   -- epoch ms
  logicalDay TEXT NOT NULL,              -- ISO date, day-start aware (04:00)
  area TEXT NOT NULL,                    -- FOOD | WATER | WEIGHT | MOVEMENT | DAY | MED
  kind TEXT NOT NULL,                    -- ADD | EDIT | MOVE | COPY | DELETE | DAY | REVERT
  source TEXT NOT NULL,                  -- APP | NOTIFICATION | CLAUDE | HEALTH_CONNECT | WIDGET | SHORTCUT
  tableName TEXT NOT NULL,               -- e.g. food_entry
  rowId TEXT NOT NULL,
  beforeJson TEXT,                       -- null = the row did not exist
  afterJson TEXT,                        -- null = hard-absent (never used for user data: deletes are tombstones)
  afterUpdatedAt INTEGER,                -- precondition token
  summaryJson TEXT NOT NULL,             -- structured, locale-free: {name, kcal, ml, kg, slot, count…}
  revertsGroupId TEXT,                   -- set on REVERT groups
  dismissedAt INTEGER                    -- the change bar's ✕ (group level, written on all rows)
);
CREATE INDEX index_change_journal_logicalDay_at ON change_journal(logicalDay, at);
CREATE INDEX index_change_journal_groupId ON change_journal(groupId);
```
- One row per touched row. A group = all rows of one user action (e.g. a meal with 4 items + a library use-count
  delta + a day-state clear = 6 rows, 1 group, 1 sentence).
- Snapshots use the same kotlinx-serialization DTOs as the backup file (no second schema of the entities).
- `MIGRATION_5_6` = the CREATE TABLE + the index statements above (STEP 0 A-2/A-3 add `role`, `madeDay` and a
  `(madeDay, at)` index). Exported `6.json`, `FROZEN_V6_SHA256`. Schema 5 stays frozen.
- **Backup / repo:** `BackupData` gets no journal field. `DataRepoExporter` is unchanged (it never sees the table). Add
  a test that the exported JSON has no `change_journal`. Android Auto Backup carries the DB file, journal included,
  like every table.
- **Retention:** `DailyChecksWorker` deletes groups whose `at` is older than 30 days (the Recently-deleted window,
  DR-04; tombstones themselves are kept forever, D-40).

## 2. One writer: `ChangeWriter`
```kotlin
class ChangeWriter(db, mutex: DataMutex, clock, dayStart) {
  suspend fun <T> change(area: Area, kind: Kind, source: Source, block: suspend ChangeTx.() -> T): T
}
interface ChangeTx {          // used inside block
  suspend fun <E : Journaled> put(table: JournaledTable<E>, new: E)   // insert or update; snapshots before/after
  suspend fun <E : Journaled> tombstone(table: JournaledTable<E>, id: String)
  fun summary(s: ChangeSummary)                                      // the sentence's data
}
```
- `change()` = `withContext(NonCancellable) { db.withTransaction { … } }`, never `DataMutex` (STEP 0 A-1). It reads `before` for each touched row, runs the block
  and writes the journal rows in the **same** transaction (a crash leaves either both or neither).
- **Inventory (G-5), all routed through `ChangeWriter` in T603:**
  - `FoodRepository` (log, edit, move, copy, delete, bulk)
  - `TodaySaves` / `TodayEntries`
  - `ClaudeMeals` import and `OutboxImporter`
  - `MealQuickLog` and `QuickDrink` (notifications)
  - `ReminderActionReceiver` (weigh-in reply)
  - `HealthConnectWeights`
  - `MovementRepository`
  - `HabitsRepository` (day state, fasting writes that are user-visible)
  - `MedicationRepository` + `MedActionReceiver` + `SideEffectWrites`
  - `LibraryRepository` deltas made as a side effect of a log
  - Widgets
- **Architecture test (R61):** a test scans `app/src/main` and fails if a DAO `@Insert/@Update/@Upsert/@Delete` or a
  write `@Query` is called outside `data/` + `ChangeWriter` + `backup/RestoreService` (restore replaces everything
  and resets the journal) + the migration code.
- `UndoEvent` stays as the in-memory signal for the UI ("something just changed → show the bar"), but its data now
  comes from the journal group, and **Undo calls `revert(groupId)`**. The old `SideEffects` reversal code becomes
  the journal's generic reversal; the per-kind special cases (fasting recompute, day-state restore) run as
  **after-revert hooks** that recompute derived state from saved state (the D-54 pattern).

## 3. Revert and redo (`:core` `Revert`)
- `canRevert(group, currentRows)`: for every row in the group, `current.updatedAt == afterUpdatedAt` (or the row is
  absent and `after` was null). Otherwise `Changed(rowIds)`.
- `revert(group)`: in one `ChangeWriter.change(kind = REVERT, source = APP)`, write each row's `before` (a null
  `before` = tombstone the row), then run the hooks. The new group has `revertsGroupId = group.id`.
- **Redo** = `revert(revertGroup)`. The UI names it by effect („מחק שוב“, „הוסף שוב“; ux-flows §13.7). There is no separate redo stack, so redo is never
  lost by a new change (research-home-undo, risk "redo lost").
- **Changed since:** the sheet row shows „השתנה מאז“; tapping opens the item in its editor (FR-H41).
- Property test: random sequences of the 7 kinds on a fake DB, plus revert in random order where allowed. Invariants:
  revert ∘ apply = identity on the touched rows; the totals equal a recompute from the rows; no row is ever
  hard-deleted.

## 4. UI architecture
- **Navigation (H2):** `TopLevelDestination` = TODAY, FOOD, PROGRESS, MORE.
  - New routes: `FoodRoute(day)`, `WaterRoute(day)`, `WeightRoute`, `MovementRoute(day)`, `MedRoute` (gated),
    `ChangesSheet(day)`, `MoreRoute`.
  - `DiaryRoute`'s calendar becomes a sheet launched from `FoodRoute`. **Built as (1.9.1, F1-40e, drift D191-14):**
    `DiaryRoute` and `nav_diary` are gone; past days are `PastDaysRoute`, a full-screen Dialog titled `food_calendar`
    „ימים קודמים“, opened by Food's 📅.
  - `ClaudeRoute` stays a destination reached from More and from the Food FAB long-press.
  - Predictive back: Navigation Compose ≥ 2.8, `enableOnBackInvokedCallback="true"` (check the manifest).
- **Scaffold:** one app-level `Scaffold` owns the bottom bar, the FAB (on FOOD only, FR-H05) and a `ChangeBarHost`
  slot directly above the bar. The bar's state comes from a `ChangeBarViewModel` (activity-scoped) that collects
  `journalDao.latestUndismissedGroup()` together with the in-memory `UndoEvent`, so the bar survives process death
  (FR-H46).
  - Hidden when the shown group is dismissed (✕), made before the current logical day, or replaced by a newer one.
    A tab switch never dismisses it (owner, round 4).
- **Home (H1):** `TodayScreen` shrinks to hero + area cards + status line + footer.
  - Its `TodayUiState` drops the meal lists and keeps per-area summaries (cheaper recomposition; it also fixes
    pre-launch K-22 by moving the computation off the main thread, `flowOn(Default)`, and sharing one minute ticker).
  - Area card = one composable `AreaCard(title, summary, quickAction, onOpen)`.
- **Food area (H3):** a new `FoodDayScreen`, which reuses the `Meal` section composables moved out of
  `TodayScreen.kt` (about 600 lines move, not rewrite), `EntryRow` without the swipe, and the ItemEditor sheet.
- **Meal tray (H4):** `AddFlowViewModel` scoped to the add-flow nav graph holds `{slot, day, addedGroupIds}`. Each
  save is a normal journaled log, and the tray reads the totals from the DB. „סיום“ pops the add graph. The 10
  `popBackStack(TodayRoute)` call sites become `popBackStack(addGraphStart, inclusive = true)` only on „סיום“; a
  single-item save keeps the user in the graph.
- **Changes sheet (H5):** a `ModalBottomSheet` with a day selector (30 days); rows from
  `journalDao.groupsForDay(day)`; filter „רק מחיקות“. Sentences are rendered from `summaryJson` with plurals and
  bidi isolation.

## 5. Copy (en / iw), first list (final copy in T613)
| Key | en | iw |
|---|---|---|
| change_deleted | Deleted: %1$s · %2$s | נמחק: %1$s · %2$s |
| change_added | Added: %1$s · %2$s | נוסף: %1$s · %2$s |
| change_edited | Changed: %1$s | עודכן: %1$s |
| change_moved | Moved %1$s to %2$s | %1$s הועבר ל%2$s |
| change_reverted | Restored: %1$s | הוחזר: %1$s |
| change_undo | Undo | בטל |
| change_redo_* | (see copy.md) | מחק שוב / הוסף שוב |
| change_all | Changes (%1$d) | שינויים (%1$d) |
| change_changed_since | Changed since. Open to edit | השתנה מאז — פתח לעריכה |
| change_source_notification | from a notification | מהתראה |
| change_source_claude | from Claude | מ-Claude |
| tray_line | %1$s: %2$d items · %3$s | %1$s: %2$d פריטים · %3$s (plural) |
| tray_done | Done | סיום |

## 6. Performance budget
- One extra insert per touched row per action (< 1 ms on Room). The journal is pruned daily, so at most about 30 days ×
  ~60 rows.
- Home recomposes only area summaries, and the minute ticker is shared. The goal is to beat 1.8 cold start (SC-H5).

## 7. Migration of behaviour (no surprises)
- The first launch on 1.9 shows the H7 card once (a `DeviceLocalStore` flag).
- Old deep links (`TodayRoute` with an edit request) are mapped to `FoodRoute(day)` + an editor request.
- The Recently deleted screen keeps working (More › „נמחקו לאחרונה“), and its restore goes through `revert` when a
  journal group exists, otherwise through the old path (deletes older than 1.9).
