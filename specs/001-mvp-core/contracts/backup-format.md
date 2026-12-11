# Contract: Backup Format (v4)

Used by layers L2 (folder), L4 (GitHub `snapshot/latest.json`) and manual Export.
**Rule**: a newer app MUST restore every older `formatVersion`. Never remove or rename a
field — only add (optional) fields or bump `formatVersion` with a converter.

## Format versions (G1, D-56)
| `formatVersion` | Written by | Notes |
|---|---|---|
| 1 | ≤ 1.3.x | Still read by every later app (fixture `backup-v1.json`). |
| 2 | ≥ 1.4.0 (schema 3) | 1→2 converter only fills defaults for the new fields. |
| 3 | ≥ 1.7.0 (schema 4) | 008 FR-E44: `dayStatuses[]` carry `state` and `skippedSlots`; `foodEntries[].source` may be `ESTIMATE`; `reminderConfigs[].type` may be `CLOSE_DAY`. The 2→3 converter only fills `state: null`, `skippedSlots: ""` (a value the record has always wins). Fixture `backup-v3.json`. 1.6's guard refuses format 3 (it would drop the new fields and map `CLOSE_DAY` to its first enum). |
| 4 | ≥ 1.8.0 (schema 5) | 009 FR-RX50: the optional medication module — `medSettings` (object or null), `medications`, `medDoses`, `medSideEffects`, `medTasks` (arrays) — and `stepDays[].walkMinutes`. The 3→4 converter only fills the five keys empty and `walkMinutes: null` (a value the file has always wins). Fixture `backup-v4.json` (invented names only). 1.7's guard refuses format 4 (it would drop the module). |
| 5 | ≥ 1.9.7 (schema 7, `schemaVersion` 7) | 016 FR-MA121: `medications[]` + `ingredient` (`TIRZEPATIDE`·`SEMAGLUTIDE`·null), `doseMg`, `eveOn`, `eveMin`, `supplyPerPack`, `supplyCount`, `supplySetAt`; `medDoses[]` + `doseMg`; the module key `medHunger` (array, ids `hunger-<day>`). The 4→5 converter fills `eveOn: true`, `eveMin: 1200`, nulls and `medHunger: []` (a value the file has always wins). Fixture `backup-v5.json` (invented values). 1.9.6's guard refuses format 5. |

- An app refuses to restore **or overwrite** a file whose `formatVersion` (or `schemaVersion`) is newer than
  it supports ("update Kalil"). 1.3's existing guard therefore refuses 1.4 files, so an older app can never
  silently drop the new fields.

## File naming (L2 folder, G2)

```text
<chosen folder>/
├── kalil-<appId>-latest.json              # this app's newest (e.g. kalil-app.kalil.beta-latest.json)
├── daily/kalil-<appId>-2026-11-07.json    # this app's last 14 kept
├── kalil-previous-<appId>-<yyyyMMdd-HHmmss>.json  # copies of F before an overwrite, newest 10 per app
├── kalil-latest.json                      # legacy (≤ 1.3) — still read, never written by 1.4
├── daily/kalil-2026-11-07.json            # legacy daily — still read
├── restore-safety/kalil-before-restore-<stamp>.json  # copy of the data before a Replace restore, never pruned
└── photos/2026/11/<uuid>.jpg              # optional toggle
```

- Each app id writes only its own files and never touches another app's, so alpha (`app.kalil.dev`) and beta
  (`app.kalil.beta`) can share one folder forever. There is no cross-app refusal.
- Restore lists every app's files (legacy names included) with appId, appVersion and exportedAt, and
  suggests the newest `exportedAt` across all sources (folder, GitHub, safety copies; DR-08).
  - Settings › Backups › Restore from folder (T462): a read-only list of every backup in the chosen folder — each
    app's `latest`, `daily/`, `kalil-previous-*`, `restore-safety/` — and the phone's own safety copies, with app,
    date and record count, newest `exportedAt` first; the newest restorable one is pre-selected; a newer-format file
    is shown disabled; the same file content twice (today's daily = latest) is listed once. Choosing one goes through
    the usual Merge / Replace confirm and the overwrite decision table below. Listing writes nothing.

## Envelope

```json
{
  "app": "kalil",
  "formatVersion": 4,
  "schemaVersion": 5,
  "appVersion": "1.8.0",
  "exportedAt": "2026-11-07T22:30:00+07:00",
  "deviceId": "uuid",
  "appId": "app.kalil.beta",
  "installId": "uuid",
  "writeSeq": 1794100000123,
  "checksum": "sha256 of canonical JSON of `data`",
  "data": {
    "profile": { },
    "foodEntries": [ ],
    "foodItems": [ ],
    "libraryFoods": [ ],
    "waterEntries": [ ],
    "weightEntries": [ ],
    "targetHistory": [ ],
    "mealWindows": [ ],
    "workoutPlans": [ ],
    "workoutLogs": [ ],
    "stepDays": [ ],
    "reminderConfigs": [ ],
    "checkIns": [ ],
    "dayStatuses": [ ],
    "weeklySummaries": [ ],
    "coachNotes": [ ],
    "microExercises": [ ],
    "microWorkoutLogs": [ ],
    "fastingConfig": { },
    "fastLogs": [ ],
    "claudeMessages": [ ],
    "lifeModes": [ ],
    "weeklyStories": [ ],
    "settings": { },
    "appearance": { }
  }
}
```

- `settings` (optional, `PortableSettings`): non-secret app preferences (theme, true black, photos in
  folder backup; since 2026-11-08 also optional `claudeHourlyLimit` and `healthConnectSteps` — absent = the
  restoring phone keeps its value; since 1.2.0 also optional `dataRepo`, the Claude data repository name
  "owner/name" — not a secret, the GitHub token never travels). Secrets are never included.
  - `aiEnabled`, `geminiModel`: **deprecated** by D-52 — still written (older apps expect them), ignored on
    read.
  - New in v2 (1.4.0), all optional — absent = default:
    - `fastBreakKcal` (Int, default 20; 0 = strict): food/drinks at or under this many kcal don't break a
      fast (B9, D-57).
    - `cups` (array `[{id, name, drink, ml, order, hidden}]`): the drink cups; default water 250, water 500,
      coffee 200, tea 250 (G14).
    - `drinkOverrides` (object, drink code → `{kcal, proteinG, carbsG, fatG}` per 100 ml): the owner's
      changes to the drink catalog (G12).
    - `notificationIntensity` (String `CALM|NORMAL|INTENSE`, DR-02): how often reminders come (Settings ›
      Reminders); absent or unknown = the restoring phone keeps its own (default INTENSE). The older
      `profile.notificationIntensity` column is no longer read.
- `appearance` (optional object **inside `data`**, added by 002 T207; DD-07): `{"theme":
  "KALIL|FOREST|OCEAN|SUNSET|MONO", "mode": "SYSTEM|LIGHT|DARK", "contrast": "SYSTEM|STANDARD|MEDIUM|HIGH",
  "reduceMotion": bool}`. Absent in older files → the restoring phone keeps its own; unknown names → defaults.
- `lifeModes`, `weeklyStories` (optional arrays, added by 002 T231 with DB schema v2): life mode
  periods and stored Weekly Stories (one live story per `weekStart` on merge). Absent in older
  files → nothing restored for them (`schemaVersion` = 2, `formatVersion` 1).
- The last five table keys were added as **optional** in v1 by the builder (ops/questions.md
  P0-04); a reader treats every missing array as empty and a missing object as absent.
- `appId` (optional, 003 T317): the writing app (`app.kalil`, `app.kalil.beta`, `app.kalil.dev`) — the restore
  screen shows it, because beta and alpha can share one folder. Absent in older files → not shown.
- `installId` (optional, v2): the writing install's random id (G3). Absent = written by ≤ 1.3.
- `writeSeq` (optional, v2): the writer's write-clock high-water mark (max `updatedAt` it stamped, B1).
  Informational only; merge and restore never depend on it.
- `checksum` = lowercase hex SHA-256 of the **canonical** JSON of `data`: compact, object
  keys sorted recursively, UTF-8. Pretty-printing or key order never breaks verification.
- Reader ignores unknown keys inside `data` (forward tolerance); a `formatVersion` newer
  than the app is refused with "update the app".
- **Unknown enum values map to a default**, never fail the restore: `FoodSource` → `TEXT`, `drink` → `other`
  (others → their documented default). Two exceptions (v3, 008 A-10, FR-E44): an unknown `dayStatuses[].state`
  restores as `null` (no state — never COMPLETE, so the target never counts it), and a `reminderConfigs[]` row with
  an unknown `type` is **dropped** (a default would create a second WATER row). An unknown name inside
  `skippedSlots` is dropped when read.

- **Scope (v4, 009 FR-RX52, D-79):** a file is FULL (folder, manual export, safety copies) or REPO (the data repo's
  `snapshot/latest.json`). A REPO file has **none** of the module's keys inside `data` (five in v4; six since v5 with `medHunger`, 016 A-9) (removed before the
  checksum, so it verifies) and the envelope says `"scope": "repo"`; its `writeSeq` is the newest non-module stamp
  (A-6). FULL files have no `scope` key (absent = full).
- **Replace and the module (A-1):** a file *carries the module* when `formatVersion ≥ 4`, its scope is not `repo` and
  `data.medSettings` is an object (read from the raw file, before conversion). A Replace clears and writes the module tables (six since v5: + `med_hunger`) **only** when the file carries the module; otherwise (a ≤ v3 file, a REPO snapshot, a FULL file from a
  phone that never turned the module on) they stay exactly as they are. Merge is unchanged (absent rows are no-ops;
  `med_settings` is last-writer-wins). Live module rows count as data for the safety copy before a Replace.
- **Module enums (v4):** an unknown `symptom` restores as `OTHER` with the original name in the row's `note`; `form` →
  `OTHER`; `schedule` → `NONE` (no reminder rather than a wrong one); task `kind` → `OTHER`; `severity` → `MODERATE`;
  an unknown dose `status` or `site` → `null` (never `TAKEN`). v5: an unknown `ingredient` → `null` (no curve rather
  than a wrong model, D-120).

Each record = the table columns from `data-model.md`, camelCase, including tombstones
(`deletedAt`) so deletes propagate on merge. `foodItems[].unit` (data-model.md, schema v3 row `food_item.unit`) is a
unit code **or a named-portion name** of the linked food's `servingsJson` — any string, carried as is; a reader never
rejects or rewrites it, and shows `serving` when the name is not a code and not one of that food's portions (T464,
Goldfish 2026-11-11 #9). This is a documentation fix: no field, type or `formatVersion` change. v2 records carry the
schema-v3 columns; a v1 record gets their defaults from the converter (null, `LEARNED`, `water`, `PLANNED`).
v3 records carry the schema-v4 `day_status` columns `state` (`COMPLETE|PARTIAL|FASTED|null`) and `skippedSlots`
(sorted `MealSlot` names, comma-separated, `""` = none); a v1/v2 record gets `null` / `""`. Merge stays per day on
the natural key `logicalDay`: one row, so its state and skips win or lose together (newer `updatedAt` wins).

## Write procedure (atomic)
1. Serialize → compute checksum → write to `kalil-<appId>-latest.json.tmp`.
2. Re-read and verify checksum.
3. Rename over `kalil-<appId>-latest.json` (or delete+rename where SAF lacks atomic rename).
4. Once per logical day also copy to `daily/kalil-<appId>-<date>.json`; prune > 14.

No network or SAF I/O runs while `DataMutex` is held: the data is read in one read transaction, the lock is
released, then the file is written (G7).

## Overwrite decision table (same app id only — G3 as amended by B6, D-56)
`installId` (random), `deviceId` and `adoptedFromChecksum` live in `noBackupFilesDir` and are never
auto-backed-up (G4). Before writing, Kalil checks the folder file F for **its own app id**, in this order:

| Case | What Kalil does |
|---|---|
| F's formatVersion or schema is newer than ours | Never write. Banner: "update Kalil". |
| No F | Write. |
| F.installId == ours, or checksum(F) == adoptedFromChecksum | Write. |
| F has no installId, **and** this is a real upgrade: no `installId` exists yet **and** a legacy (≤ 1.3) DataStore key is present **and** the app was updated in place (`lastUpdateTime > firstInstallTime`, B6 as narrowed; D4-15) | Adopt F as ours and stamp it, once. This is the normal 1.3 → 1.4 path. |
| Anything else (fresh install or reinstall that finds data) | Don't write. Show **one** blocking choice: **Restore** (Merge, the default) · **Replace with this phone** (copies F to `kalil-previous-<stamp>` first) · **Keep separate** (this install gets its own installId-suffixed files). The answer is persisted; no retries until he answers. |

- After an adopt, or a restore **of F itself** (the restored file's checksum is F's): `adoptedFromChecksum =
  checksum(F)`. After any other restore (another app's file, a daily file, an import, GitHub, a safety copy)
  nothing is adopted and the first write into the folder copies F to `kalil-previous-…` first, or asks (row
  above) when F is another install's (T449 NEW-02). Every restore and adopt resets the push cursor
  (`lastPushed*`) and bumps the device-local restore count, so a backup that read its snapshot before a
  restore never commits its success or counts after it (it is made again from the restored data, NEW-03).
- `lastUpdateTime > firstInstallTime` alone is **not** a real upgrade (it also matches later updates of a
  fresh 1.4 install), and a legacy key alone isn't either (Android backup can bring 1.3 DataStore keys onto a fresh
  install): all three conditions are needed, checked once when the install's `installId` is first created
  (`DeviceLocalStore`, `realUpgrade`). F28: fresh 1.4 install → Keep separate → update → still separate.

## Folder safety rules
- A backup written by a **newer** app (`formatVersion` or schema > supported) is never overwritten; the
  app says "update Kalil".
- Before Kalil writes over a file it did not write (Replace with this phone, first write into a folder, the first
  write after a restore from another file), the existing file is copied to
  `kalil-previous-<appId>-<yyyyMMdd-HHmmss>.json` (Keep separate: `kalil-previous-<appId>-<installId8>-…`). Each app
  keeps its own **newest 10** and never prunes another app's copies; the older name
  `kalil-previous-<yyyyMMdd-HHmmss>.json` (≤ 1.3) is left in place and pruned only among itself. A copy is made **once per
  (folder, checksum(F))**: a retry after a failed first write never copies the same file again (T449 NEW-12).
- Before a **Replace** restore over existing data, the current data is saved to
  `files/restore-safety/kalil-before-restore-<stamp>[-n].json`. It is also copied into the backup folder as
  `<folder>/restore-safety/<name>`, because an uninstall deletes the app's own files. Safety copies are
  **never pruned automatically** (trying copies one by one must not lose the oldest); the owner deletes
  them in Settings › Backups (`backup/RestoreService.kt`).
- Restore skips items whose meal entry is missing (reported), instead of failing.
- **Damaged database (1.9.2, 012 FR-W70…W72, T631/T632).** Kalil never deletes a database SQLite reports as corrupt:
  `kalil.db` and its `-wal`/`-shm`/`-journal` are copied (synced, size-checked) to `files/corrupt/<yyyyMMdd-HHmmss>[-n]/`,
  the marker `files/corrupt/PENDING` is written, and only then are the originals removed. Copies are never pruned (A-1)
  and, like `restore-safety/`, are excluded from Auto Backup and device transfer. While the marker exists, no backup
  is written to the folder; the recovery screen restores (Replace) the newest backup whose `exportedAt` is at or before
  the damage, then clears the marker. The file format is unchanged. While marked, a backup attempt returns
  `INTEGRITY_PAUSED` (no new code in 1.9.2), never shown while the recovery screen is up (T634, drift D12-11).
  A notification or widget action (a water cup) may still write into the fresh, empty database while the recovery
  screen is up; the Replace restore keeps such rows in its safety copy first, never in the restored data (T634,
  fresh review R-13; questions #16).
- A Replace restore makes the backup the truth: a watch session deleted on the phone in the last 7 days but alive in
  the backup comes back (012 A-29, F66 R4).

## Restore procedure
1. Copy the source file to `files/restore-pending/` and work from that copy (resumes after process death, G7).
   The job carries an id (it only ever clears its own copy; one job runs at a time, so a restore from the UI
   waits for the startup resume) and the database's write high-water mark when it was saved (T449 NEW-01,
   NEW-11). `restore-pending/` is excluded from Auto Backup and device transfer. So is `restore-safety/` (1.9.1,
   F1-31, `backup_rules.xml` / `data_extraction_rules.xml`; drift D191-05): a safety copy stays on this phone and is
   never pruned (questions 2026-12-05 #4, assumed: keep every copy — 010 A-25's "keep the newest 3" is not built).
   - At the next start the job resumes only over the same data: a Merge always resumes; a Replace resumes only
     if the high-water mark is unchanged, with a safety copy first. If anything was written since, the current
     data is copied to `restore-safety/` and the job waits for the owner (Today banner → Settings › Backups:
     **Finish the restore** — a fresh safety copy, then the Replace — or **Keep my current data**, which drops
     the job). It is never applied by itself.
   - A failure the owner was shown (including the 30 s lock timeout from the restore screen) drops the job, so it
     is never applied later behind his back.
2. Validate envelope, `app == "kalil"`, checksum.
   - **Validation on restore (1.9.1, F1-01, drift D191-06; reader rule only, the format stays 4):** a meal's
     `photoPath` must match `^photos/\d{4}/\d{2}/[A-Za-z0-9-]+\.jpg$` (`PhotoStore.isSafePath`); a path that
     doesn't is dropped at parse and the meal is kept with no photo. Every later use resolves the canonical path
     inside the photos folder (`PhotoStore.resolve`). A GitHub snapshot day whose `logicalDay` is malformed is
     skipped for photos (`GitHubRestore`, the repo export); its data is restored as usual.
3. Convert `formatVersion` n → current with chained converters (1 → 2, 2 → 3 and 3 → 4 fill defaults).
4. Choose **Replace** (wipe + insert) or **Merge** (per id, newer max(`updatedAt`, `deletedAt`) wins,
   tombstone wins over older edit), in one DB transaction.
5. Set `adoptedFromChecksum` (only for F itself, see above), reset push cursors, bump the restore count, reload
   the write-clock high-water mark; release
   `DataMutex`, then reschedule reminders (`AlarmCoordinator.recompute()`); ask the owner to re-enter secrets.

## Tests (required)
- Round trip: DB → export → wipe → import → DB equals original.
- Every historical fixture `fixtures/backup-v*.json` restores successfully (`backup-v1` → v2 → v3, `backup-v2` → v3
  with defaults).
- Unknown enum values (`FoodSource`, `drink`) restore as their defaults; an unknown day state as null; a row with
  an unknown reminder type is dropped (`F45BackupFormat3Test`).
- A v3 export restored (Replace) and exported again is byte-identical (`F45BackupFormat3Test › F45_R1`).
- v4 (009, `F46BackupFormat4Test`): v1–v3 fixtures restore with the module untouched; `backup-v4.json` restores every
  module row; a v4 export is byte-stable; a REPO file has no module key and verifies; a Replace from a REPO snapshot,
  a ≤ v3 file or a FULL file without `medSettings` keeps every module row, a FULL file with it makes the tables equal
  the file (A-1); unknown module enums restore safely; a phone with only module rows keeps a safety copy
  (`RestoreServiceTest › F46_B3`).
- Every row of the overwrite decision table, including the B6 case above.
- Corrupted checksum is rejected with a clear message; a fallback to the newest valid
  daily snapshot is offered.
