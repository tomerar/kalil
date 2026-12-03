# Kalil pre-launch review: migrations, backup/restore, performance (read-only)

Reviewed at: b54662e (main, clean tree). Static review only, no gradle runs. Paths are relative to `android/app/src/main/kotlin/app/kalil/` unless stated otherwise.

## Verdict
The migration chain and the backup/restore core are strong. They are additive-only and transactional, and the tests are unusually thorough. I found **no Critical issue**. The real risks are these:
- (a) What happens when SQLite reports the DB file as corrupt. This is a framework default and the app does not override it.
- (b) Whole-backup JSON encoding and parsing runs on the Main thread in Settings.
- (c) Photo mirroring costs O(N) SAF lookups on every backup.
- (d) The whole Today state pipeline runs on Main, driven by about 6 independent minute tickers.

---

## Part 1: Room migrations

### What I checked (all OK)
- `KalilDatabaseFactory.create` (data/KalilDatabaseFactory.kt:134-137) uses `Room.databaseBuilder(...).addMigrations(...).build()`. There is **no `fallbackToDestructiveMigration*`** anywhere in the repo. A grep over all `*.kt`/`*.kts` matches only a KDoc comment in KalilDatabase.kt:51. There is no `allowMainThreadQueries` in main code (tests only) and no `runBlocking` in main code (tests only).
- I compared each migration's SQL with the exported JSON:
  - 1→2: CREATE only.
  - 2→3: ADD COLUMN, nullable or NOT NULL DEFAULT, plus one index.
  - 3→4: ADD COLUMN.
  - 4→5: five CREATE TABLE plus three CREATE INDEX plus one nullable ADD COLUMN.
  For 4→5, I diffed every `createSql` and index in `schemas/.../5.json` against `V5_TABLES`. They are identical (column order, NOT NULL, DEFAULT '' and '[]', PKs, index names and columns). The only foreign key in the schema is `food_item.entryId → food_entry.id` (NO ACTION), and it already existed in v1. No migration rewrites data.
- `MigrationTest.kt` (app/src/test, Robolectric):
  - Runs `runMigrationsAndValidate(..., validateDroppedTables=true)` for every step and for the full v1→5 chain.
  - Opens the result with real Room (entity validation) and asserts row values, tombstones and new defaults for 1→2, 2→3, 3→4 and 4→5.
  - Checks that schemas 1..5 exist and that `ALL_MIGRATIONS` chains exactly 1→5.
- FROZEN hashes: I ran `sha256sum` on 3.json, 4.json and 5.json. All three match `FROZEN_V3/V4/V5_SHA256` in the test (7c0a7bae…, d234f33d…, 9e9af540…).
- Downgrade:
  - `DatabaseVersionGuard.isNewerThanApp` reads `user_version` read-only.
  - `KalilApplication.onCreate`, `MainActivity.onCreate` and `onStart` short-circuit, and `NewerDataScreen` offers Export.
  - Room itself has no downgrade fallback, so it would throw rather than wipe.
  - In practice, Android refuses an older-versionCode install (INSTALL_FAILED_VERSION_DOWNGRADE) unless the user runs `adb install -d`. Auto Backup does not restore a newer app's data without `restoreAnyVersion`. So this path is mostly for developers.

### M-1 — Medium: a corrupt `kalil.db` is silently **deleted** (framework default, not overridden). SUSPECTED
- **Evidence:**
  - `KalilDatabaseFactory.create` (KalilDatabaseFactory.kt:134-137) sets no `openHelperFactory` and no `Callback.onCorruption`. A grep for `onCorruption|DatabaseErrorHandler|openHelperFactory` in app/src/main finds nothing.
  - `SupportSQLiteOpenHelper.Callback.onCorruption`'s default implementation deletes the database file and its attached files. Room's open-helper callback does not override it.
  - `DatabaseVersionGuard.versionOnDisk` (DatabaseVersionGuard.kt:17-19) calls `SQLiteDatabase.openDatabase(path, null, OPEN_READONLY)` without an error handler. That means `DefaultDatabaseErrorHandler`, which also deletes the file when it detects corruption. This guard is the very first DB touch on every start, on the main thread.
- **User impact:**
  - After rare storage corruption (power loss, a bad flash block), all local history vanishes without any message.
  - The app then opens Today with an empty DB, because `onboardingDone` is still true in DataStore.
  - Mitigations already exist: R05 (`DataIntegrity.suspicious`) pauses automatic folder backups when counts collapse, and the folder keeps 14 daily files plus the `kalil-previous-*` copies. So data can be recovered, but only if the user understands what happened.
- **Fix (S/M):**
  - Pass a custom `SupportSQLiteOpenHelper.Factory`/`Callback` (or a `DatabaseErrorHandler` in the guard) that **renames** `kalil.db*` to `kalil.db.corrupt-<ts>` instead of deleting it.
  - Record a "database was damaged" flag and route to the restore list (Settings › Backups) on the next start.
- **To confirm:** write garbage over `kalil.db` on a test device or in Robolectric, start the app, and check whether the file is gone.

### M-2 — Low: NewerDataScreen "Export" copies only `kalil.db`, not `-wal`. PROVEN (code)
- **Evidence:** in DatabaseVersionGuard.kt:25-28, `file.readBytes()` reads only the main file. Room uses WAL, so recently committed pages can still sit in `kalil.db-wal`. The read also runs on the main thread (onClick).
- **Impact:** the export the screen promises ("so nothing is lost") can be missing the newest data. This only applies to the downgrade case.
- **Fix (S):** export `kalil.db`, `-wal` and `-shm` (zip them, or copy all three). Alternatively, open the file read/write and `PRAGMA wal_checkpoint(FULL)` first. Do it on IO.

### M-3 — Low: on a downgraded install, receivers and workers still touch the DB. SUSPECTED
- **Evidence:** `AlarmTriggers`, `ReminderActionReceiver`, `MedActionReceiver`, `ClaudeActionReceiver`, the widgets and the WorkManager workers do not check `DatabaseVersionGuard`. Only Application, Activity and onStart do. Room throws `IllegalStateException` ("migration from 6 to 5 was required") on the first query.
- **Impact:** a background crash or failed work after `adb install -d`. Normal users cannot reach this path.
- **Fix (S):** check the guard in the base receiver and worker, or provide a Room DB that refuses early.

### M-4 — Low (info): `RestoreMarker` stores a row (id 4201) in Room's private `room_master_table`
- **Evidence:** backup/RestoreMarker.kt:23-27. This works today: Room reads and replaces only id 42. But it relies on Room internals. A future Room version that validates or recreates that table, for example a KMP driver change, could break restore resume (R3-02).
- **Fix:** keep it, but add a test that opens a DB that still holds a leftover marker row through the full migration chain. At the next schema bump (v6), move the marker to a real table.

---

## Part 2: Backup and restore

### What I checked (all OK)
- **Formats 1→4:**
  - `FormatConverters` has steps 1→2, 2→3 and 3→4, which fill defaults only. Values already in the file always win.
  - Frozen fixtures `src/test/resources/fixtures/backup-v1..v4.json` exist.
  - `BackupFixtureTest` restores every committed fixture and asserts exact values for v1 and v2. The generator refuses to overwrite a fixture.
  - `F46BackupFormat4Test` covers v1–v3 restoring with the module left untouched, v4 round-trips and byte stability, REPO/FULL-without-medSettings Replace keeping module rows, and unknown module enums.
- **Newer file:**
  - `checkFormat` refuses `formatVersion > CURRENT`, and `parse` also refuses `schemaVersion > KalilDatabase.VERSION`. Both raise `NEWER_FORMAT`, so new columns are never dropped silently.
  - The UI maps this to `BackupMessage.NEWER_FORMAT` / `ScanResult.NewerFormat`.
  - The folder writer never overwrites a newer-format file (`NewerFormatInFolderException`, `FolderOverwrite.UPDATE_KALIL`).
- **Corrupt or truncated file:**
  - Invalid JSON gives `INVALID_JSON`. A truncated or edited file gives `CHECKSUM_MISMATCH` (canonical SHA-256 over `data`). Decode errors give `INVALID_DATA`. Unknown enums fall back to defaults (`EnumTolerance`).
  - All of these are `BackupException`s and are caught in `BackupSettingsViewModel.pickedImport`, `RestoreService.choice`/`scanFolder`.
  - Tests: BackupRoundTripTest:93/100.
- **Transactional restore:**
  - `BackupSerializer.restore` runs the clear and the writes in one `db.withTransaction`. `RestoreService.replaceAtomically` puts the high-water check, the safety copy, the restore and `RestoreMarker` in that same transaction.
  - On failure everything rolls back. F02_I1 ("restore killed midway - transaction rolled back") and T449Fixes2 (`beforeReplace = { error("disk full") }`) prove it.
  - A restore cut short resumes from `files/restore-pending/` (G7). If the DB changed since, a Replace is held for the user, never applied blindly (NEW-01).
- **Medication module:** a Replace clears and writes the module tables only when `meta.carriesModule` is true. That requires format ≥ 4, scope ≠ repo and `medSettings` present. Older files, REPO/GitHub snapshots and files from an install that never enabled the module all leave the phone's module rows alone, as covered by F46_B3 and F46_E1. A Merge is last-writer-wins.
- **Folder writer:**
  - Writes `tmp`, re-reads and verifies it (bytes plus parse), deletes `latest`, renames.
  - `recoverTmp()` and restore both accept a valid `tmp`, so a crash between delete and rename is safe.
  - Retention is 14 daily files per app and 10 `kalil-previous-*` copies per app. Photos use tmp→rename, and a phone photo is deleted only after its folder copy exists.
- **Revoked folder permission:**
  - `SecurityException` and `IOException` map to `FOLDER_UNAVAILABLE`. Today's `backupBroken` banner also catches "no folder" and "no successful backup for 24 h" (R06, `BackupAge.stale`).
  - `DataIntegrity.suspicious` pauses automatic backups when data shrinks (R05).
- **New user:** the onboarding folder step is mandatory (`BackupFolderScreen` Continue has `enabled = folderChosen`). A new user therefore always has L2. If the folder is cleared later, Today shows the banner.
- **First launch:** onboarding Welcome is the restore screen. The folder step also offers "restore this" when the picked folder already holds a backup. After an Auto Backup restore with a lost SAF grant, the app routes to restore-first onboarding.

### P-2 (backup) — Medium: export, "Back up now" and Import do whole-backup JSON work on the **Main** thread. PROVEN (code path); magnitude SUSPECTED
- **Evidence:**
  - ui/settings/BackupSettingsViewModel.kt:393, `launchBusy` = `viewModelScope.launch` (Main).
  - `backUpNow()` (:184) → `BackupService.backUpToFolder` → `writeOrError`, where `serializer.export(data)` runs before `withContext(IO)` (BackupService.kt `writeOrError`).
  - `export(target)` (:~289): `backup.exportJson()` runs on Main.
  - `pickedImport` (:303-309): only the file read is on IO. `restore.parseFile(text)`, meaning the parse, the canonical re-serialisation for the checksum, EnumTolerance and the decode, runs on Main.
  - `RestoreService.parseFile` and `BackupSerializer.export`/`parse` have no `withContext`.
- **Impact:** for a heavy user (a year or more of meals, Claude messages and tombstones; the backup is several MB) these steps can take hundreds of ms to seconds on Main. Settings freezes, and an ANR is possible on low-end phones. The automatic worker path is not affected (it runs on Dispatchers.Default).
- **Fix (S):** wrap `export`/`parse` in `withContext(Dispatchers.Default)` inside `BackupSerializer`, or in `BackupService.exportJson` and `RestoreService.parseFile`.
- **To confirm:** seed a big persona (for example 365 × steady-30-days) and measure `parseFile` on Main with a StrictMode or `Trace` section.

### M-5 — Medium: the photo mirror does about 4 SAF directory listings **per photo on every backup**, and phone photos are kept forever by default. PROVEN (code); runtime SUSPECTED
- **Evidence:**
  - FolderBackupWriter.kt:57-59 runs `photos.forEach { if (!folder.exists(target)) … }` over **all** phone photos.
  - `SafBackupFolder.find` folds `DocumentFile.findFile` per path segment, and each call does a full `listFiles()` provider query (root, `photos`, year, month).
  - Defaults: `includePhotosInFolderBackup = true`, `photoKeepDays = null` (data/settings/SettingsStore.kt:26/152). A backup is scheduled within 15 min of any DB change.
- **Impact:**
  - Backups slow down and battery use grows as photos accumulate.
  - At thousands of photos a run could approach WorkManager's 10-minute limit. JSON `latest` is written before the photo loop, so the data is safe. But `commit()`/`recordBackupSuccess` would not run, so the "backup stale" banner would appear and the work would retry forever.
- **Fix (M):** list each month directory once per run (a Set of names) instead of calling `exists()` per photo, or keep a device-local "mirrored" index. Consider moving the photo mirror to the daily run only.

### M-6 — Low: R05 integrity counts ignore the medication tables. PROVEN (code)
- **Evidence:** in BackupService.kt:90-96, `countsOf` covers only food_entry, weight_entry, water_entry, library_food and workout_log.
- **Impact:** a bug or failed operation that empties the module tables would not pause the automatic backup, so `latest` is overwritten without the module data. The 14 daily files still hold it.
- **Fix (S):** add `medication` and `med_dose` counts. The baseline is stored per key, so this is forward-compatible.

### M-7 — Low: restore safety copies are never pruned and are included in Auto Backup. SUSPECTED
- **Evidence:**
  - In RestoreService.kt:592-595, `files/restore-safety/kalil-before-restore-*.json` is "never removed automatically".
  - `res/xml/backup_rules.xml` and `data_extraction_rules.xml` exclude `restore-pending/`, `photos/` and `crash/`, but **not** `restore-safety/`.
- **Impact:** each Replace adds a full JSON copy. Android Auto Backup has a 25 MB per-app quota, and when app data exceeds it the backup **stops entirely, silently**. That would silently disable layer L3. The owner restores often, so this is more likely for him than for a typical user.
- **Fix (S):** exclude `restore-safety/` from Auto Backup (the folder also gets a copy), or cap it at the newest N copies plus a size limit.

### M-8 — Low: losing the SAF grant sends an existing user back through onboarding instead of showing the Today banner. PROVEN (code)
- **Evidence:**
  - In MainActivity.kt:114-118, `folderAccessOk()` clears `backupFolderUri` when the persisted grant is missing.
  - In ui/onboarding/OnboardingProgress.kt:60, `!folderAccessOk -> OnboardingProgress()` starts from Welcome even when `onboardingDone` is true and data exists.
  - This is intended for the Auto Backup restore case, but it also fires when a grant is dropped for other reasons, for example when the provider app is cleared or uninstalled.
- **Impact:** confusion ("did I lose everything?"). The flow skips Profile when a profile exists and defaults to Merge, so no data is lost.
- **Fix (S):** only route to onboarding when `onboardingDone` was set by Auto Backup (a device-local "this install finished onboarding" flag in `noBackupFilesDir` tells the two apart). Otherwise go to Today with the "Fix" banner.

### M-9 — Low: with a revoked grant, a folder scan can say "no backup" instead of "can't read folder". SUSPECTED
- **Evidence:** `SafBackupFolder.list`/`find` use `DocumentFile.listFiles()`. AndroidX `TreeDocumentFile.listFiles` catches provider exceptions and returns an empty array, so `FolderBackupWriter.scan` returns `Scan.None` → `ScanResult.NotFound` rather than `Unreadable`.
- **Impact:** a misleading message in restore and "check backup". The write path still fails correctly, because `createFile` returns null and the code throws IOException → `FOLDER_UNAVAILABLE`.
- **Fix (S):** in `SafBackupFolder`, check `root.canRead()` (and the persisted grant) before listing, and throw `SecurityException` when it fails.

### M-10 — Low: `preserveExisting` can throw an uncaught NPE. SUSPECTED (race)
- **Evidence:** FolderBackupWriter.kt:114, `folder.write(name, folder.read(source)!!)`. `writeOrError` catches only IOException, SecurityException and IllegalStateException.
- **Impact:** if a cloud provider drops the file between the two reads:
  - The worker fails without `recordBackupError`, so it shows only as "stale" after 24 h.
  - From Settings, "Back up now" or "Replace with this phone", the exception escapes `viewModelScope`, and the app crashes.
- **Fix (S):** `?: return false`.

### Owner-specific or public-launch notes (not defects)
- The folder step is mandatory: a new public user cannot finish onboarding without picking a folder. This is good for data safety but adds friction. Decide consciously.
- Medication data goes to Android Auto Backup (Google account) by decision NC-3 (a) / FR-RX53. Make sure PRIVACY.md and the in-app module intro say this, not just "never leaves the phone" (CLAUDE.md's 1.8.0 note says "Medication data never leaves the phone").

---

## Part 3: Performance and stability (static)

### What I checked (all OK)
- No `runBlocking`, `allowMainThreadQueries` or `GlobalScope` in main code.
- Every DAO function is `suspend` or returns `Flow`, so there is no synchronous DB call on Main.
- Today uses `collectAsStateWithLifecycle`, a `LazyColumn` with stable `key`s and `WhileSubscribed(5s)`.
- No static Context or Activity references.
- Kotlin 2.4 means strong skipping is on by default, so the `List` fields in `TodayUiState` do not defeat skipping.
- R8 is enabled for release and beta. `profileinstaller` and a baseline profile are present.

### P-1 — Medium: the whole Today state pipeline runs on Main, recomputed by ~6 independent minute tickers. PROVEN (code); cost SUSPECTED
- **Evidence:**
  - ui/today/TodayViewModel.kt:317-323: `now` is a **cold** `flow { while(true) { emit; delay(60_000) } }`. It is collected separately by `viewed` (:578), `latestNote` (:619), `consistency` (`now.map`), `habits.observeLife(now.map…)` (:670), `morningSource.observe(now)` and `mealMove` (:736). Each collector runs its own ticker at its own phase.
  - `state` (:662-729) is `combine(...).stateIn(viewModelScope)` with no `flowOn`. A grep for `flowOn` in ui/today found none.
  - So every recompute runs on Main.immediate: `build(...)`, `weightWeek(allWeights)` over **all** weights, `FastHistory.streak` and `fastHistory` over all fast logs, and `latestNote`'s `markdownLite` over the newest note while mapping **all** Claude messages (`claudeMessages.observeAll()`, unbounded).
  - That happens up to ~6 times a minute, plus on every DB invalidation.
- **Impact:** frame drops on Today as history grows (weights, fasts, and Claude messages at up to 6 per hour for the owner). The cost is small for new users.
- **Fix (S):**
  - `shareIn` a single `now` ticker in the VM, or in a singleton clock.
  - Add `.flowOn(Dispatchers.Default)` before `stateIn` on `state`.
  - Bound `observeAll()` for Claude messages (unread/latest only) and for weights (the last 8 days for `weightWeek`).

### P-3 — Low: main-thread disk I/O on every start and resume
- **Evidence:**
  - `DatabaseVersionGuard.isNewerThanApp` opens SQLite read-only **3 times** per cold start: KalilApplication.kt:69, MainActivity onCreate and onStart (:124, :183). onStart also runs on every foreground.
  - `MedNames.attach` does a synchronous file read in `Application.onCreate`.
  - `AlarmLedger(appContext).read()` does a SharedPreferences load in the Today `LifecycleResumeEffect` (TodayScreen.kt:~430).
- **Impact:** a few ms each. StrictMode would flag them. The cost is minor, but it is on the cold-start budget (<1.5 s).
- **Fix (S):** cache the guard result in a process-wide `lazy`, and move the ledger read to IO.

### P-4 — Low (info): Application.onCreate does a lot of eager work
- **What runs:** about 20 injected singletons, eight `createChannels` calls, `SnapShortcut.publish` (ShortcutManager IPC), three `Worker.schedule` calls, `widgetData.start`, `medModule.start`, and five long-lived collectors.
- Most of it is async (`appScope`), but channel creation, the shortcut publish and WorkManager initialisation are synchronous IPC.
- This is not proven slow. Measure with `scripts/perf.sh` / the Macrobenchmark below before changing anything.

### Benchmark module
- `android/benchmark/.../KalilBenchmarks.kt` has two tests:
  - `startupToToday`: COLD start, `StartupTimingMetric`, 10 iterations, `CompilationMode.Partial`.
  - `scrollToday`: `FrameTimingMetric` while flinging down and up.
- It also has `BaselineProfileGenerator`. The target is the `benchmark` build type (`app.kalil.benchmark`, R8, debug-signed).
- These run **on the owner's device only**, not in CI. No results are recorded in the repo (ops/manual-tests.md only states targets).
- `app/src/main/baseline-prof.txt` is a hand-written 52-line set of package wildcards, last touched 2026-11-09. It was never regenerated from the generator.
- Startup and scroll are measured. Nothing measures the backup or restore paths, or Today with a year of data.

---

## Summary table
| ID | Sev | Title | Status | Effort |
|---|---|---|---|---|
| M-1 | Medium | Corrupt DB deleted silently (default onCorruption, also in the guard's open) | SUSPECTED | S/M |
| P-2 | Medium | Export, Back up now and Import encode or parse the whole backup on Main | PROVEN path | S |
| M-5 | Medium | Photo mirror: ~4 SAF listings per photo per backup; photos kept forever by default | PROVEN code | M |
| P-1 | Medium | Today state combine on Main; ~6 cold minute tickers; unbounded observeAll | PROVEN code | S |
| M-6 | Low | R05 integrity counts skip medication tables | PROVEN | S |
| M-7 | Low | restore-safety/ never pruned and inside Auto Backup (25 MB quota) | SUSPECTED | S |
| M-8 | Low | Lost SAF grant sends an existing user to onboarding Welcome | PROVEN | S |
| M-2 | Low | NewerDataScreen export omits -wal | PROVEN | S |
| M-9 | Low | Revoked grant reported as "no backup" | SUSPECTED | S |
| M-10 | Low | `read(source)!!` NPE can crash "Back up now" | SUSPECTED | S |
| M-3 | Low | Receivers and workers ignore the downgrade guard | SUSPECTED | S |
| M-4 | Low | RestoreMarker relies on room_master_table internals | info | S |
| P-3 | Low | Main-thread disk I/O at start and resume | PROVEN | S |
| P-4 | Low | Heavy Application.onCreate (unmeasured) | info | — |
