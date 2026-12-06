# 012 the watch fills in + the 1.9 leftovers: Goldfish review (STEP 0, T620)

**Date:** 2026-12-06 · **Branch:** `012-watch-and-finish` · **Reviewer:** fresh context (EGM Goldfish style), no prior
session memory. **Read:** `specs/012-watch-and-finish/{spec,plan,tasks,qa-flows,copy}.md` + `mockups.html`,
`.specify/memory/constitution.md`, `docs/decisions.md` D-86…D-99, `docs/risks.md` R60…R71,
`specs/011-calm-home/ux-flows.md` §13, `ops/questions.md` (1.9.1 #4 and the 012 list), and the code under `android/`.
No code was changed. No Gradle run.

**Verdict:** the scope holds: no Room schema change and no backup format change are needed. The no-schema route is
the `hc-<id>` primary key with insert-if-absent, `createdAt` = session start (G12-08), device-only sleep in
`DeviceLocalStore`, and flags kept out of `PortableSettings` (G12-14). There are two S1 findings, both in the
corrupt-database part (C). One conflicts with the owner's 2026-12-06 answer. The other is a data-loss path that comes
after the move-aside. There are 7 S2 findings, mostly about references to code that does not exist (a workout editor,
a "foreground" hook, item indexes).

| Severity | Count |
|---|---|
| S1 data / safety | 2 |
| S2 major (wrong behaviour, a test that cannot be written, a broken promise) | 7 |
| S3 minor (ambiguity, missing copy, hardening) | 15 |
| S4 nit | 8 |
| **Total** | **32** (all accepted → Amendments A-1…A-32; 3 candidate findings rejected, see the end) |

## Findings

### G12-01 · S1 · Restore-safety and corrupt copies must never be pruned automatically
- **Where:** spec FR-W70 ("the newest 3 such folders are kept"), FR-W72 ("keeps only its newest 3 copies"); plan §6
  ("the writer of `restore-safety/` prunes to 3"); tasks T631 ("newest 3"), T632 ("prune to 3"); qa-flows F70 E1
  ("4th corruption → oldest copy pruned"), F70 R2 ("`restore-safety/` keeps 3").
- **Problem:** On 2026-12-06 (`ops/questions.md`, 1.9.1 #4) the owner answered (a): keep every safety copy. The backup
  contract (Folder safety rules) and `RestoreService.keepSafetySnapshot` (`RestoreService.kt:607-611`: "Never removed
  automatically") say the same. A damaged database copy may be the only copy of his data. With no backup folder,
  the phone's copy is the only one.
- **Fix:** No automatic pruning of `files/restore-safety/`, `<folder>/restore-safety/` or `files/corrupt/`. Both stay
  excluded from Auto Backup and device transfer. The owner deletes safety copies in Settings › Backups, as today.
  Corrupt copies are kept until a later release adds a delete action. F70 E1 becomes "4th corruption → 4 folders,
  none deleted". F70 R2 becomes "every copy kept". `ops/questions.md` 012 #5 already records this assumption.

### G12-02 · S1 · After the move-aside, the same process carries on with an empty database
- **Where:** plan §6 ("let the open continue on a fresh file… `MainActivity` checks the marker before the nav graph");
  spec FR-W70/W71; T631.
- **Problem:** Room opens the database lazily. Corruption is usually found by a startup writer in
  `KalilApplication.onCreate` (`KalilApplication.kt:79-110`: restore resume, backup scheduler, sync, HC weight import,
  alarms), often after `MainActivity.onCreate` has already chosen the normal UI (`MainActivity.kt:151-157` only checks
  `isNewerThanApp`). In that process Room creates a fresh, empty schema 6, and then:
  1. the app shows an empty Today, where he can type into the empty database;
  2. writers run against it: the HC imports (new in 012), sync, and the folder backup. `DataIntegrity.suspicious`
     (`BackupService.kt:135`, `:338`) blocks most automatic backups, but it is a heuristic and not a rule for this case;
  3. "restore the latest backup" can pick a backup written after the corruption.
- **Fix (binding):**
  - **(a)** One `CorruptionState` holds the marker `files/corrupt/PENDING` and an in-memory flag that `onCorruption`
    sets.
  - **(b)** `KalilApplication.onCreate` returns early when the marker exists, the same way it does for newer data, so
    no startup writer runs.
  - **(c)** `MainActivity` observes `CorruptionState` and switches to `CorruptDataScreen` at once when it turns on
    mid-session. It does not wait for the next start.
  - **(d)** While the marker exists, the backup write path (`BackupService` / `FolderBackupWriter.write`), sync push,
    data-repo export and the HC imports refuse to run. This is a hard guard with tests, not only a UI gate.
  - **(e)** „שחזר מהגיבוי האחרון“ preselects the newest backup whose `exportedAt` is at or before the corruption
    timestamp. Newer ones are listed but not preselected.
  - **(f)** The marker is cleared only by a successful restore or by a confirmed „התחל מחדש“.
  - **Optional, recommended:** `DatabaseVersionGuard.versionOnDisk` (`DatabaseVersionGuard.kt:14-20`) already opens
    the file read-only at start, with the keep-file handler. When that open fails with a corruption exception, set
    `CorruptionState` before Room opens. The file move itself still runs off the main thread (R71).

### G12-03 · S2 · Two different rules decide when the recovery screen shows
- **Where:** spec FR-W71 ("a folder newer than the last good open"), plan §6 (marker `files/corrupt/PENDING`).
- **Problem:** The spec and the plan give two triggers. "Last good open" is not stored anywhere today.
- **Fix:** Use the marker only (plan §6). It is written after the verified copy and before the original is deleted,
  and it is cleared per G12-02 (f). Update FR-W71's wording to match.

### G12-04 · S2 · The recovery screen's share cannot reuse NewerDataScreen's export
- **Where:** FR-W71 („שתף עותק לבדיקה“, "reusing NewerDataScreen's … D-93 FileProvider share"); plan §6.
- **Problem:** `NewerDataScreen` shares `DatabaseVersionGuard.exportCopy` (`NewerDataScreen.kt:50-58`), which
  checkpoints and copies the current `kalil.db`. After the move, that file is the new empty one or is missing. The
  FileProvider (`res/xml/file_paths.xml`) also exposes only `capture/`, `summary/` and `files/crash/`, not `corrupt/`.
- **Fix:** Share `files/corrupt/<ts>/kalil.db` with `CrashLog.shareIntent` (`CrashLog.kt:82`), one URI per share.
  If `-wal` is non-empty, share the db and the wal as a zip written in `files/corrupt/<ts>/`. Add
  `<files-path name="corrupt" path="corrupt/" />` to `file_paths.xml`. Never call `exportCopy` from this screen. The
  share is user-initiated only (D-93). The copy may hold medication data, as the newer-data copy does.

### G12-05 · S2 · F70 cannot be tested as written
- **Where:** T631 ("Fixture: a truncated/garbled `kalil.db` → the file is in `files/corrupt/`…"), F70 G1, F70 I1
  ("Kill during the move").
- **Problem:** The project has no `androidTest` source set (`android/app/src` = benchmark, debug, main, test). Under
  Robolectric, a garbled file may not reach `SupportSQLiteOpenHelper.Callback.onCorruption` the way the framework
  does. A unit test cannot "kill" a process.
- **Fix:** Put the logic in a pure `CorruptMover` (copy db + `-wal` + `-shm` + `-journal`, fsync, size check, write
  the marker, then delete the originals). Test it as a JVM unit test with fault injection between each step. This
  is F70 I1: "an exception after the copy / before the delete leaves the original in place". Test the
  `SafeOpenHelperFactory` callback by calling `onCorruption` directly on a Robolectric-opened database. Add one
  Robolectric attempt with a garbled fixture. If it does not trigger the callback, record that in the test and add a
  [D] step in `ops/manual-tests.md` › "QA pass 1.9.2" (garble the file with `run-as` on a debug build).

### G12-06 · S2 · There is no workout editor to reuse
- **Where:** spec FR-W12 ("Its editor is the ordinary workout editor (type, minutes, distance, delete)"), P15 "can edit
  or delete"; T623 ("edit then re-import (edit kept)"); T625 ("editor unchanged"); F66 R2.
- **Problem:** A workout row opens a read-only `AlertDialog` with „סגור“ and „מחק“ (`WorkoutsCard.kt:86-146`). No
  function edits a workout: `MovementRepository` has `logWorkout`, `deleteWorkout` and restore, but no update. F66 R2
  ("edit an imported workout to 40 min") has no UI path.
- **Fix:** In T625, add an edit path that reuses the log dialog `WorkoutDialog` (`WorkoutDialog.kt:35`), prefilled,
  and a new `MovementRepository.updateWorkout(id, type, durationMin, distanceM)` that writes through `ChangeWriter`.
  The edit keeps `id`, `source` and `createdAt`; the journal shows it as an edit. The row dialog gets „ערוך“ next to
  „מחק“ (copy in A-21). This applies to typed and imported workouts alike (P11: one editor). The tap budget for
  deleting stays at 2.

### G12-07 · S2 · Kalil has no "comes to the foreground" hook
- **Where:** spec FR-W03 (a), FR-W32 ("Read on foreground only"); plan §2 ("`KalilApplication` (foreground, next to
  line ~100…)"); SC-W1 ("within one app open").
- **Problem:** `KalilApplication.kt:98-101` runs once per process start. That includes background starts by an alarm
  or a worker, when Health Connect refuses reads without the background permission. When he goes back to a warm
  Kalil after a run, nothing imports, so SC-W1 fails. Sleep's "once a day after 05:00" has no foreground trigger at
  all.
- **Fix:** Start both reads from `MainActivity.onStart` (`MainActivity.kt:210-215`, next to `syncScheduler.pullNow()`),
  and skip them when newer data or corruption is present. Throttle workouts to one run per 10 min (in memory). Sleep
  follows G12-16. The weight import stays where it is (no behaviour change, SC-W2).

### G12-08 · S2 · A workout can still count twice or come back after a delete
- **Where:** FR-W04 (an id-only check), FR-W09 (overlap only among the sessions of one run); plan §3
  (`Existing` has no time).
- **Problem:**
  1. Two apps write the same run. App A syncs first, its session is imported as `hc-A`, then app B's longer copy
     arrives. In the next run the cluster's "longer" member is B, and `hc-B` is absent, so it is imported too. That is
     a double count (R68).
  2. Samsung Health re-exports its data after a reinstall or a sync reset, under new HC ids. A run he deleted in Kalil
     (tombstone `hc-old`) returns as `hc-new`. This breaks US-W3 / R69.
  `workout_log` stores no start time, so `:core` cannot see either case.
- **Fix (no schema change):**
  - **(a)** An imported row's `createdAt` = the session's start (ms). This also gives the mockup's „היום 07:10“.
  - **(b)** `WatchWorkouts.Existing` gains `startMs` (`createdAt`) and `source`.
  - **(c)** In `plan()`, if any member of an overlap cluster already has a row (`hc-<id>`, live or tombstoned), the
    cluster imports nothing more.
  - **(d)** A session is also skipped when a HEALTH_CONNECT row of any state exists on the same logical day, with the
    same type and `|createdAt − start| ≤ 5 min`.
  - **Tests in T621:** cases "late second app", "re-issued id after a delete", and "re-issued id of a live row".

### G12-09 · S2 · Item rows keyed by index, and a split writer that already exists
- **Where:** plan §4 (`ItemRow(entryId, itemIndex…)`, "Selection keys are `(entryId, itemIndex)`", "item delete = the
  existing entry EDIT… item move = DELETE-item + ADD-entry"); T629; FR-W52.
- **Problem:** Items are rows of their own with stable ids (`food_item`, `FoodItemEntity`, `FoodEntities.kt:55`). An
  index shifts while selection mode is open: after another item is deleted or moved, or after a Claude correction
  (G10) rewrites the items. A stale selection can then delete or move the wrong food. Moving one item out of a meal
  is already built and tested: `FoodRepository.moveItem(entryId, itemId, target)` (`FoodRepository.kt:964-990`, G11 /
  T420b). It already clears `claudeRef`, `claudeFingerprint` and `importedAt`, and keeps the item id, so a linked
  drink (`water_entry.foodItemId`, `FoodDrinkStep.kt:255-271`) follows the move.
- **Fix:** Key rows and the selection by `FoodItemEntity.id`. Item move reuses `moveItem`, extended to a list of item
  ids, so several items of one entry that go to the same target form one new entry. A single item delete uses the
  existing item-remove path (EditEntryViewModel `removeItem`, through `ChangeWriter`). Deleting the last live item
  deletes the entry. The plan's "DELETE-item + ADD-entry" wording is replaced. Revert re-joins the items through the
  journal as today (FR-W52); the existing T420b drink test runs again.

### G12-10 · S3 · Imports can run at the same time
- **Where:** FR-W03 (four triggers), plan §2.
- **Problem:** `onStart`, Movement's `init`, an alarm and the switch can start imports in parallel. Two runs can plan
  from the same snapshot.
- **Fix:** Use one `Mutex` in `HealthConnectWorkouts`, and re-check each id inside the `ChangeWriter` transaction
  (an explicit exists-check, not `@Insert(IGNORE)`, so the cluster rule of G12-08 runs in the same transaction).
  A run that writes nothing makes no journal group.

### G12-11 · S3 · The 2 s return highlight is a single-entry token
- **Where:** plan §5 ("reuses the 011 `highlight` motion token, keyed by the journal group of the add session");
  FR-W63.
- **Problem:** The token is `Modifier.highlighted(on)` (DR-35, `FoodMeals.kt:417-425`), driven by one
  `highlightEntryId: String?` (`FoodMeals.kt:69,196`; `FoodDayScreen.kt:153,221`). Each "+" in the add flow is its own
  journal group (ux §13.2), so no single "journal group of the add session" exists.
- **Fix:** Pass `highlightIds: Set<String>`, the live entry ids from the flow's `MealTray.Add` list
  (`core/food/MealTray.kt:9`). With item rows, every item of those entries is highlighted. Clear after 2 s. With
  reduce motion, use a static tint for 2 s, no fade.

### G12-12 · S3 · A partial grant would switch everything off
- **Where:** FR-W01 ("`READ_EXERCISE` + `READ_DISTANCE` (+ `READ_HEALTH_DATA_IN_BACKGROUND`, optional…)"), FR-W30;
  plan §2.
- **Problem:** The pattern `HealthSettingsViewModel.onPermissionResult` (`HealthSettings.kt:53-58`) uses
  `containsAll(permissions)`. If he leaves the optional background or distance toggle off in Health Connect's dialog,
  the switch stays off. Also, a flag restored on by Auto Backup without a grant shows "on" while nothing works.
- **Fix:**
  - The only required permission is `READ_EXERCISE`. `READ_DISTANCE` and `READ_HEALTH_DATA_IN_BACKGROUND` are
    optional: without distance, `distanceM` is null; without background, FR-W14 posts as today.
  - Check background support with `HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND` (connect-client
    1.1.0, `libs.versions.toml:20`).
  - The status line reads `granted()`. When the flag is on but the grant is missing, it shows the denied line with
    "open Health Connect".
  - Never request `READ_EXERCISE_ROUTES` (location) or any `*_CALORIES_BURNED`. A manifest test enforces this
    (FR-W13).

### G12-13 · S3 · The "rationale activity text" does not exist
- **Where:** plan §2 ("The permissions-rationale activity text (already registered, manifest line ~72) names exercise
  and sleep").
- **Problem:** `.HealthPermissionsRationale` (`AndroidManifest.xml:66-78`) is an alias of `MainActivity`.
  `MainActivity.handle` does not handle `androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE` or
  `android.intent.action.VIEW_PERMISSION_USAGE`, so Kalil opens to home and there is no text to update.
- **Fix:** In T623, route both actions in `MainActivity.handle` to Settings › `SettingsSection.HEALTH`
  (`Routes.kt:52`). That section ends with `hc_rationale_extra` (mockup 1). The action is not state-changing, so the
  D-93 token is not needed. Add a test of the intent routing. Manifest: add `health.READ_EXERCISE`, `READ_DISTANCE`,
  `READ_SLEEP`, `READ_HEALTH_DATA_IN_BACKGROUND` next to lines 17-18. The `<queries>` entry for HC (line 29) already
  exists.

### G12-14 · S3 · The new switches stay out of the backup file
- **Where:** plan §2 ("Settings are already in the backup (check…)").
- **Problem:** Backups carry only the explicit `PortableSettings` (`SettingsStore.kt:19-41`, `portable()` at `:514`).
  `healthConnectWeight` is not in it. Health Connect grants never travel with a backup.
- **Fix:** Keep `healthConnectWorkouts` and `healthConnectSleep` in `SettingsStore` only, not in `PortableSettings`.
  Backup format 4 and its fixtures stay as they are, and no `kalil-migration` step is needed. `watchLinkDismissed`
  and the sleep values go to `DeviceLocalStore` (`noBackupFilesDir`, `DeviceLocalStore.kt:55`).

### G12-15 · S3 · Sleep privacy: crash reports and logs are not covered by a test
- **Where:** FR-W33, SC-W3, T627 (tests only the backup JSON, the repo export and the coach context).
- **Problem:** FR-W33 also promises "never in crash reports". `KLog` lines go into crash reports (`CrashLog`), and
  nothing stops a debug line with the minutes.
- **Fix:**
  - `HealthConnectSleep` logs only the exception class, never the minutes or times.
  - T627 adds a `CrashLog` test: a report written after a stored night has no `sleep` key and no minutes value.
  - The Diagnostics share and the widgets never read the sleep keys.
  - The SC-W3 tests also scan the data-repo day files for the substring "sleep".
  - "Never in Room" is proven by `FROZEN_V6_SHA256` staying unchanged.

### G12-16 · S3 · When sleep is read is ambiguous, and Samsung syncs late
- **Where:** FR-W32 ("at most once per logical day after 05:00 until a night is found (then not again that day)").
- **Problem:** "At most once per day" and "until found" contradict each other. A 05:30 open before the watch has
  synced would lose the day.
- **Fix:** On each foreground after 05:00, read (at most once per 30 min) until a night is found for that day, then
  stop for the day. "Not found" is not stored.

### G12-17 · S3 · The type mapping names types Health Connect does not have
- **Where:** FR-W06 ("calisthenics with weights", "CrossFit-like"; calisthenics in both GYM and HOME).
- **Fix:** Use explicit constants:
  - RUN ← `RUNNING`, `RUNNING_TREADMILL`
  - WALK ← `WALKING`, `HIKING`
  - GYM ← `STRENGTH_TRAINING`, `WEIGHTLIFTING`, `HIGH_INTENSITY_INTERVAL_TRAINING`
  - HOME ← `YOGA`, `PILATES`, `STRETCHING`, `CALISTHENICS`
  - OTHER ← everything else and unknown values

  `:core` copies the int values. An app-side test asserts that each copy equals
  `ExerciseSessionRecord.EXERCISE_TYPE_*`, so the copies cannot drift.

### G12-18 · S3 · Very long sessions and the row's time
- **Where:** FR-W05; `MovementRepository.kt:210,552` (`require(durationMin in 1..600)`).
- **Fix:** `WatchWorkouts` skips sessions over 600 min, which are watches left recording. That is consistent with
  FR-W07's filters. `createdAt` = session start (G12-08). The row shows the start time where the mockup does
  (Movement row: date and time).

### G12-19 · S3 · The tap budgets do not add up
- **Where:** SC-W5 / F69 G1 ("2 taps": row → change amount → save); spec tap table "Edit an item in the tray: 1 to
  open", while the tray is collapsed by default (`MealTray.kt:61-131`, ux §13.4).
- **Fix:** The T629 regression pin measures today's path ("fix one item of a 4-item Claude meal") with the SC-H3 tap
  counter. The new path must be at least one tap shorter and at most 3 taps including save. Write the measured
  numbers into SC-W5. The tray budget is 1 tap from the expanded tray (2 from collapsed).

### G12-20 · S3 · No rule says what the group label shows
- **Where:** FR-W50 („מ-Claude · 13:06“, „כמו אתמול · 08:10“); copy `entry_group_label`.
- **Problem:** „כמו אתמול“ is not a `FoodSource` (`Enums.kt:12`). It is `copiedFromId != null`. Multi-item entries
  also come from manual entry, a My-foods meal and a review.
- **Fix:** Label order:
  1. CLAUDE / `claudeRef` → „מ-Claude“
  2. `copiedFromId` → „הועתק“ (a "repeat yesterday" copy shows „כמו אתמול“ only if it can be told apart from other
     copies without new data; otherwise „הועתק“)
  3. LIBRARY meal → its name
  4. otherwise → the time only

  Strings go in copy (G12-21).

### G12-21 · S3 · copy.md is missing strings (he + en)
- **Where:** copy.md.
- **Missing:**
  - (1) denied lines for workouts and for sleep (the existing `health_denied` names weight only);
  - (2) generic HC-unavailable and needs-update lines (the existing `health_unavailable` / `health_needs_update` say
    "weight");
  - (3) a11y label for the ✕ on „לחבר את השעון“ („הסתר“ / "Hide");
  - (4) a TalkBack variant without distance, plus minutes as `<plurals>`;
  - (5) the confirm and cancel buttons of „התחל מחדש“ („כן, להתחיל מחדש“ / „ביטול“);
  - (6) group-label source names (G12-20);
  - (7) „ערוך“ on the workout dialog (G12-06);
  - (8) the copy-flavoured revert sentences for items (reuse below).
- **Reuse instead of new keys:**
  - The section title is the existing `settings_health` („צעדים ומשקל מאפליקציות אחרות“), retitled to „בריאות ושעון“ /
    "Health & watch" (steps live in Movement settings), instead of a new `health_title`.
  - The bar sentences reuse `change_deleted`, `change_moved` and `change_moved_many` (strings.xml:1970-1980) instead
    of the new `bar_item_deleted` / `bar_items_moved`.
  - `editor_whole_entry` becomes `<plurals>` (iw: one / two / other).

### G12-22 · S3 · Where the reminder-time import goes
- **Where:** plan §2 ("`MovementAlarms.workout()` and `nudge()` before deciding").
- **Fix:** Run the import in `MovementAlarms.post()` (`MovementAlarms.kt:148-160`) for WORKOUT, WORKOUT_LATER and
  NUDGE, before `workout()` / `nudge()`, inside `withTimeoutOrNull(5_000)` and `runCatching`. Never run it in
  `inputs()`: a planner recompute must not call Health Connect. `workout_log` is already in
  `AlarmCoordinator.TABLES`, so a foreground import re-arms by itself.

### G12-23 · S3 · „התחל מחדש“ and Constitution I
- **Where:** FR-W71.
- **Problem:** Constitution I requires a first launch to offer a restore before showing an empty state. After "start
  over", the daily backups (`KEEP_DAILY = 14`, `FolderBackupWriter.kt:225`) would roll the good files out after 14
  days if the integrity guard were confirmed.
- **Fix:** „התחל מחדש“ leads to the normal first-run path, which offers a restore (RestoreScreen). It never confirms
  `DataIntegrity` by itself; the existing "fewer rows than the last backup" question stays. F70 R1 also checks that
  the restore offer appears.

### G12-24 · S3 · The other direction of "typed wins" is not pinned
- **Where:** FR-W08, F66.
- **Problem:** (a) The watch run is imported first, then he types the same run, and both count. (b) He deletes a typed
  run, and the next run imports the skipped watch session if it is still within 7 days.
- **Fix:** Keep the behaviour (ponytail: no new UI) and pin it with F66 M3 (a: both count, he deletes one) and F66 R3
  (b: the watch fills in). Add to `ops/questions.md` 012 as "assumed, to confirm".

### G12-25 · S4 · The decisions and risks already exist
- **Where:** spec "to add to docs/risks.md / decisions.md"; T635.
- **Fix:** D-95…D-98 and R67…R71 are already in the docs ("planned"). T635 changes their status to shipped (1.9.2)
  and adds no new rows.

### G12-26 · S4 · Device test data
- **Where:** qa-flows header ("Health Connect's own 'add test data'").
- **Fix:** Use Health Connect Toolbox, or a second test app, on a test account. The owner's real data is never used.

### G12-27 · S4 · The restore-safety exclusion is already shipped
- **Where:** FR-W72, T632.
- **Fix:** `backup_rules.xml:17` and `data_extraction_rules.xml:19,28` already exclude `restore-safety/` (1.9.1 F1-31).
  T632 adds only `corrupt/` to both files and an XML test for both paths.

### G12-28 · S4 · The FR-W73 race is real
- **Where:** `FolderBackupWriter.preserveExisting` (`FolderBackupWriter.kt:107-117`).
- **Problem:** `folder.read(path)` inside `firstOrNull` is followed by a second `folder.read(source)!!`. If the file
  changes or disappears in between, a different file is copied or an NPE is thrown.
- **Fix:** Read the bytes once, inspect them, and write those same bytes. The test makes the second read return null.

### G12-29 · S4 · A Replace restore drops tombstones
- **Where:** FR-W04.
- **Fix:** Document in F66 (R4) that after a Replace restore, deleted watch sessions from the last 7 days can come
  back (the backup is the truth). G12-08 (d) covers re-issued ids, not restores. No code.

### G12-30 · S4 · Faking Health Connect needs a seam
- **Where:** tasks rules ("an interface over the client"); `HealthConnectWeights` calls `HealthConnectClient`
  statics directly.
- **Fix:** Add a small `HealthReader` interface (`sdkStatus`, `granted`, `sessions`, `distance`, `sleep`) for the two
  new readers, with a fake in tests. `HealthConnectWeights` is not touched (SC-W2).

### G12-31 · S4 · FR-W61's condition is met
- **Fix:** Food's "+" sheet keeps a scanner door (see the door list below), so Add food's „ברקוד“ method button may go
  once the field icon exists. Two doors remain (P8).

### G12-32 · S4 · Tray tap on a multi-item entry
- **Where:** FR-W60.
- **Fix:** A tray row for a single-item entry opens `ItemEditor`. A row for a multi-item entry (Claude review, a
  My-foods meal) opens the entry editor. Both return to the tray.

## Rejected candidate findings
- **R-a: imported walks double-count walking minutes.** Rejected. `MovementRepository.walkMinutes` takes the max of
  cadence minutes and logged WALK+RUN minutes per day, not the sum (`MovementRepository.kt:401-410`).
- **R-b: distance from two apps is double-counted.** Rejected. `aggregate(DISTANCE_TOTAL)` is deduplicated by
  Health Connect's data-source priority.
- **R-c: reverting the import group hard-deletes rows, so the next run re-imports them.** Rejected. A revert of an
  insert writes a tombstone (`ChangeWriter.apply`, `write.tombstone` → `deletedAt`, `ChangeWriter.kt:283-300`), so
  the `hc-` row stays and insert-if-absent holds. F66 adds no case.

## Plan references checked against the code
| Plan ref | Exists? | Actual location |
|---|---|---|
| `WorkoutLogEntity` with `distanceM`, `source` — `data/entity/BodyEntities.kt:96` | ✅ | `data/entity/BodyEntities.kt:96` (`distanceM` :102, `source` :104) |
| `MeasureSource { MANUAL, HEALTH_CONNECT }` (in BodyEntities) | ⚠️ different file | `core/.../core/model/Enums.kt:18` |
| `WorkoutType` five values (RUN, GYM, HOME, WALK, OTHER) | ✅ | `core/.../core/model/Enums.kt:20` |
| Rationale activity "manifest line ~72" | ⚠️ alias exists, **no rationale text/handler** | `AndroidManifest.xml:66-78` (action at :72); `MainActivity.handle` ignores it (G12-13) |
| HC permissions in manifest | ✅ weight/steps only | `AndroidManifest.xml:17-18`; `<queries>` HC :29 |
| `HealthConnectWeights` shape (`permissions`, `available()`, `needsUpdate()`, `granted()`, `importIfEnabled(days)`) | ✅ (default 30 days) | `health/HealthConnectWeights.kt:30-77` |
| `HealthConnectSteps` (spec "Why") | ✅ other package | `movement/HealthConnectSteps.kt:25` |
| `KalilApplication` "foreground, line ~100 `healthWeights.importIfEnabled()`" | ⚠️ line right, **not a foreground hook** | `KalilApplication.kt:98-101` (process start); foreground = `MainActivity.onStart` :210 (G12-07) |
| `HealthSettings` (switch on) | ✅ section, not a screen | `ui/settings/HealthSettings.kt` (VM :37, `onPermissionResult` :53, `HealthSettingsSection` :81, `HealthSettingsContent` :112); anchor `SettingsScreen.kt:442`; title key `settings_health` |
| Movement area ViewModel `init` | ✅ | `ui/movement/MovementViewModel.kt:107` |
| `MovementAlarms.workout()` / `nudge()` | ✅ private | `movement/MovementAlarms.kt:162`, `:178`; dispatcher `post()` :148 (G12-22) |
| `SettingsStore` (two new booleans; "settings are already in the backup") | ⚠️ only `PortableSettings` travels | `data/settings/SettingsStore.kt` (`healthConnectWeight` :136, `PortableSettings` :19, `portable()` :514) |
| `DeviceLocalStore` | ✅ (`noBackupFilesDir`) | `data/local/DeviceLocalStore.kt:55` |
| `ChangeWriter`, `Source.HEALTH_CONNECT`, one group per run | ✅ | `data/journal/ChangeWriter.kt:74`, `ChangeSource` :52; `core/journal/Journal.kt:18`; pattern `HealthConnectWeights.kt:82` |
| „מ-Health Connect“ label | ✅ | `change_source_hc` (en strings.xml:2016, iw :2057) |
| `WorkoutStats.moveRing` | ✅ | `core/.../habits/WorkoutStats.kt:46` |
| Claude `workoutsThisWeek` | ✅ | `coach/CoachContextLoader.kt:85`; `core/coach/CoachContext.kt:27` |
| Repo export of workouts | ✅ | `sync/DataRepoExporter.kt:408` (`workoutOn`) |
| R61 architecture test | ✅ | `app/src/test/.../data/journal/JournalArchitectureTest.kt` |
| `FoodAreaUiState` | ❌ **does not exist** | Food renders `TodayUiState` (`ui/today/TodayViewModel.kt:112`) in `ui/food/FoodDayScreen.kt:200` |
| `ItemRow(entryId, itemIndex)` / selection by index | ❌ wrong key | items have ids: `FoodItemEntity` `data/entity/FoodEntities.kt:55` (G12-09) |
| "011 group-label token" | ❌ not built | deferred D11-06; strings `entry_group_label`/`editor_whole_entry` not in strings.xml |
| `ItemEditor` (007 shared editor) | ✅ | `ui/components/ItemEditor.kt:64` |
| item move = "DELETE-item + ADD-entry" | ⚠️ already built differently | `data/repo/FoodRepository.kt:964` `moveItem` (G11/T420b) |
| `AddFoodScreen` / tray composable | ✅ | `ui/add/AddFoodScreen.kt` (search field :245, „ברקוד“ method :297); `ui/add/MealTray.kt:61`; `core/food/MealTray.kt:7` |
| 011 `highlight` motion token "keyed by the journal group" | ⚠️ single-entry modifier | `ui/food/FoodMeals.kt:417` `Modifier.highlighted`, `highlightEntryId` :69/:196, `FoodDayScreen.kt:153,221` (G12-11) |
| Room builder → `.openHelperFactory(...)` | ✅ builder; no factory yet | `data/KalilDatabaseFactory.kt:158-160` |
| `MainActivity` marker check before nav graph | ⚠️ only newer-data check | `MainActivity.kt:151-157` (G12-02) |
| `NewerDataScreen` layout + share | ✅ share reads current db | `ui/NewerDataScreen.kt:35`, share :50-58 (G12-04) |
| `DatabaseVersionGuard` no-op error handler (T593) | ✅ | `data/DatabaseVersionGuard.kt:54` (`KEEP_FILE`) |
| `backup_rules.xml` / `data_extraction_rules.xml` exclude `restore-safety/` | ✅ **already done** | `res/xml/backup_rules.xml:17`; `data_extraction_rules.xml:19,28` (G12-27); `corrupt/` missing |
| "the writer of `restore-safety/` prunes to 3" | ❌ conflicts with the owner | writers `RestoreService.kt:611` (phone, "never removed automatically") and `:598` (folder) (G12-01) |
| `FolderBackupWriter.preserveExisting` | ✅ race confirmed | `backup/FolderBackupWriter.kt:107-117` |
| FileProvider share of corrupt copies | ❌ path missing | `res/xml/file_paths.xml` (crash/, capture/, summary/ only) |
| `qa_coverage.py` FLOWS | ✅ | `android/scripts/qa_coverage.py:14` |
| `DayLockGuard` (closed day = food only) | ✅ | `data/journal/DayLockGuard.kt` |
| connect-client version for background reads | ✅ 1.1.0 | `android/gradle/libs.versions.toml:20` |

## FR-W61: every way into the barcode scanner today
All doors end at one handler: `ui/KalilApp.kt:952-956` (`CaptureMethod.BARCODE`). When the scan is not started from
Add food, that handler first opens Add food underneath, then `BarcodeDest` (`ui/navigation/Routes.kt:104`), which is
rendered at `KalilApp.kt:617-633`.

| # | What the user taps | Code |
|---|---|---|
| 1 | **Add food › the method row „ברקוד“** (the QR icon button under the Claude split row, before typing). Add food is reached from Food's meal „+ הוסף“, home's Food card, the close-the-day sheet's "+", and the "+" sheet's other rows. | `ui/add/AddFoodScreen.kt:297-299` (`onMethod(CaptureMethod.BARCODE, state.slot)`) |
| 2 | **Food › "+" FAB (tap) › sheet „מה להוסיף?“ › „ברקוד“.** Long-press on the FAB is the camera; this is a tap. | FAB `ui/food/FoodDayScreen.kt:317` → `ui/food/FoodSelection.kt:123-135` (`CaptureFab`, items = `captureActions`) → `ui/today/TodayScreen.kt:747-749`; sheet rows `ui/components/CaptureFab.kt:64-100` |
| 2a | The same "+" sheet on an earlier day logs straight onto that day (`PAST_DAY_ON_DAY`). This is a routing rule, not a separate door. | `ui/food/FoodSelection.kt:205-221` |
| 3 | Inside the scanner: „סרוק שוב“ after "not found" or an error. This re-scans; it is not a way in. | `ui/add/BarcodeScreen.kt:189-191`, `:233-236` |

Home has no FAB (KalilApp comment at the WATER/WEIGHT branch), and no widget, tile or launcher shortcut opens the
scanner. **Conclusion:** after 012, door 1 moves into the search field (FR-W61) and door 2 stays, so the „ברקוד“
method button can be removed (G12-31). The new „סרוק עוד“ (FR-W62) adds a third way back in after a scan.
