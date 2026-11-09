# Contract: Backup Format (v2)

Used by layers L2 (folder), L4 (GitHub `snapshot/latest.json`) and manual Export.
**Rule**: a newer app MUST restore every older `formatVersion`. Never remove or rename a
field — only add (optional) fields or bump `formatVersion` with a converter.

## Format versions (G1, D-56)
| `formatVersion` | Written by | Notes |
|---|---|---|
| 1 | ≤ 1.3.x | Still read by every later app (fixture `backup-v1.json`). |
| 2 | ≥ 1.4.0 (schema 3) | 1→2 converter only fills defaults for the new fields. |

- An app refuses to restore **or overwrite** a file whose `formatVersion` (or `schemaVersion`) is newer than
  it supports ("update Kalil"). 1.3's existing guard therefore refuses 1.4 files, so an older app can never
  silently drop the new fields.

## File naming (L2 folder, G2)

```text
<chosen folder>/
├── kalil-<appId>-latest.json              # this app's newest (e.g. kalil-app.kalil.beta-latest.json)
├── daily/kalil-<appId>-2026-11-07.json    # this app's last 14 kept
├── kalil-previous-<yyyyMMdd-HHmmss>.json  # safety copies, newest 10 kept
├── kalil-latest.json                      # legacy (≤ 1.3) — still read, never written by 1.4
├── daily/kalil-2026-11-07.json            # legacy daily — still read
├── restore-safety/kalil-before-restore-<stamp>.json  # copy of the data before a Replace restore, never pruned
└── photos/2026/11/<uuid>.jpg              # optional toggle
```

- Each app id writes only its own files and never touches another app's, so alpha (`app.kalil.dev`) and beta
  (`app.kalil.beta`) can share one folder forever. There is no cross-app refusal.
- Restore lists every app's files (legacy names included) with appId, appVersion and exportedAt, and
  suggests the newest `exportedAt` across all sources (folder, GitHub, safety copies; DR-08).

## Envelope

```json
{
  "app": "kalil",
  "formatVersion": 2,
  "schemaVersion": 3,
  "appVersion": "1.4.0",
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
  (others → their documented default).

Each record = the table columns from `data-model.md`, camelCase, including tombstones
(`deletedAt`) so deletes propagate on merge. v2 records carry the schema-v3 columns; a v1 record gets
their defaults from the converter (null, `LEARNED`, `water`, `PLANNED`).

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
| F has no installId, **and** this is a real upgrade: no `installId` exists yet **and** a legacy (≤ 1.3) DataStore key is present (B6) | Adopt F as ours and stamp it, once. This is the normal 1.3 → 1.4 path. |
| Anything else (fresh install or reinstall that finds data) | Don't write. Show **one** blocking choice: **Restore** (Merge, the default) · **Replace with this phone** (copies F to `kalil-previous-<stamp>` first) · **Keep separate** (this install gets its own installId-suffixed files). The answer is persisted; no retries until he answers. |

- After any restore or adopt: `adoptedFromChecksum = checksum(F)`, and the push cursor (`lastPushed*`)
  resets.
- `lastUpdateTime > firstInstallTime` alone is **not** a real upgrade (it also matches later updates of a
  fresh 1.4 install). F28: fresh 1.4 install → Keep separate → update → still separate.

## Folder safety rules
- A backup written by a **newer** app (`formatVersion` or schema > supported) is never overwritten; the
  app says "update Kalil".
- Before Kalil writes over a file it did not write (Replace with this phone, first write into a folder), the
  existing file is copied to `kalil-previous-<yyyyMMdd-HHmmss>.json`; the **newest 10** are kept.
- Before a **Replace** restore over existing data, the current data is saved to
  `files/restore-safety/kalil-before-restore-<stamp>[-n].json`. It is also copied into the backup folder as
  `<folder>/restore-safety/<name>`, because an uninstall deletes the app's own files. Safety copies are
  **never pruned automatically** (trying copies one by one must not lose the oldest); the owner deletes
  them in Settings › Backups (`backup/RestoreService.kt`).
- Restore skips items whose meal entry is missing (reported), instead of failing.

## Restore procedure
1. Copy the source file to `files/restore-pending/` and work from that copy (resumes after process death, G7).
2. Validate envelope, `app == "kalil"`, checksum.
3. Convert `formatVersion` n → current with chained converters (1 → 2 fills defaults).
4. Choose **Replace** (wipe + insert) or **Merge** (per id, newer max(`updatedAt`, `deletedAt`) wins,
   tombstone wins over older edit), in one DB transaction.
5. Set `adoptedFromChecksum`, reset push cursors, reload the write-clock high-water mark; release
   `DataMutex`, then reschedule reminders (`AlarmCoordinator.recompute()`); ask the owner to re-enter secrets.

## Tests (required)
- Round trip: DB → export → wipe → import → DB equals original.
- Every historical fixture `fixtures/backup-v*.json` restores successfully (`backup-v1` → v2 with defaults).
- Unknown enum values (`FoodSource`, `drink`) restore as their defaults.
- Every row of the overwrite decision table, including the B6 case above.
- Corrupted checksum is rejected with a clear message; a fallback to the newest valid
  daily snapshot is offered.
