# Contract: Backup Format (v1)

Used by layers L2 (folder), L4 (GitHub `snapshot/latest.json`) and manual Export.
**Rule**: a newer app MUST restore every older `formatVersion`. Never remove or rename a
field — only add (optional) fields or bump `formatVersion` with a converter.

## File naming (L2 folder)

```text
<chosen folder>/
├── kalil-latest.json                 # always the newest
├── daily/kalil-2026-11-07.json       # last 14 kept
└── photos/2026/11/<uuid>.jpg         # optional toggle
```

## Envelope

```json
{
  "app": "kalil",
  "formatVersion": 1,
  "schemaVersion": 1,
  "appVersion": "0.1.0",
  "exportedAt": "2026-11-07T22:30:00+07:00",
  "deviceId": "uuid",
  "appId": "app.kalil.beta",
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
    "settings": { }
  }
}
```

- `settings` (optional): non-secret app preferences (AI on/off, model name, theme, true
  black, photos in folder backup; since 2026-11-08 also optional `claudeHourlyLimit` and
  `healthConnectSteps` — absent = the restoring phone keeps its value; since 1.2.0 also optional `dataRepo`, the
  Claude data repository name "owner/name" — not a secret, the GitHub token never travels). Secrets are never included.
- `appearance` (optional object, added by 002 T207): `{"theme": "KALIL|FOREST|OCEAN|SUNSET|MONO",
  "mode": "SYSTEM|LIGHT|DARK", "contrast": "SYSTEM|STANDARD|MEDIUM|HIGH", "reduceMotion": bool}`.
  Absent in older files → the restoring phone keeps its own; unknown names → defaults.
- `lifeModes`, `weeklyStories` (optional arrays, added by 002 T231 with DB schema v2): life mode
  periods and stored Weekly Stories (one live story per `weekStart` on merge). Absent in older
  files → nothing restored for them; `formatVersion` stays 1 (`schemaVersion` = 2).
- The last five table keys were added as **optional** in v1 by the builder (ops/questions.md
  P0-04); a reader treats every missing array as empty and a missing object as absent.
- `appId` (optional, 003 T317): the writing app (`app.kalil`, `app.kalil.beta`, `app.kalil.dev`) — the restore
  screen shows it, because beta and alpha can share one folder. Absent in older files → not shown.
- `checksum` = lowercase hex SHA-256 of the **canonical** JSON of `data`: compact, object
  keys sorted recursively, UTF-8. Pretty-printing or key order never breaks verification.
- Reader ignores unknown keys inside `data` (forward tolerance); a `formatVersion` newer
  than the app is refused with "update the app".

Each record = the table columns from `data-model.md`, camelCase, including tombstones
(`deletedAt`) so deletes propagate on merge.

## Write procedure (atomic)
1. Serialize → compute checksum → write to `kalil-latest.json.tmp`.
2. Re-read and verify checksum.
3. Rename over `kalil-latest.json` (or delete+rename where SAF lacks atomic rename).
4. Once per logical day also copy to `daily/`; prune > 14.

## Folder safety rules (builder, after US2 review)
- A backup written by a **newer** app (`formatVersion` > supported) is never overwritten; the
  app says "update Kalil".
- The first write into a folder this install has not written to before copies any existing
  backup to `kalil-previous-<yyyyMMdd-HHmmss>.json` (never pruned).
- Before a **Replace** restore over existing data, the current data is saved to
  `files/restore-safety/kalil-before-restore-<stamp>.json` (newest 5 kept).
- Restore skips items whose meal entry is missing (reported), instead of failing.

## Restore procedure
1. Validate envelope, `app == "kalil"`, checksum.
2. Convert `formatVersion` n → current with chained converters.
3. Choose **Replace** (wipe + insert) or **Merge** (per id, newer `updatedAt` wins,
   tombstone wins over older edit), in one DB transaction.
4. Reschedule reminders; ask the owner to re-enter secrets.

## Tests (required)
- Round trip: DB → export → wipe → import → DB equals original.
- Every historical fixture `fixtures/backup-v*.json` restores successfully.
- Corrupted checksum is rejected with a clear message; a fallback to the newest valid
  daily snapshot is offered.
