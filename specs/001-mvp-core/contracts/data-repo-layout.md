# Contract: GitHub Data Repo — Claude's Memory

A **separate** private repo (suggested `tomerar/kalil-data`) — never the code repo.
The app authenticates with a fine-grained personal access token scoped to that single
repo (permission: Contents read/write). No photos are ever uploaded.

## Layout

```text
kalil-data/
├── README.md                    # Explains layout to any AI/human reader
├── profile.json                 # Current profile & goals (no secrets)
├── days/2026/11/2026-11-07.json # One file per logical day (written by app)
├── summaries/
│   ├── weekly/2026-W45.md       # Weekly summary: stats table + narrative (app)
│   └── latest.md                # Rolling 30-day overview (app, deterministic)
├── snapshot/latest.json         # Full backup (backup-format.md) for restore (app)
└── memory/                      # Written by Claude, read by the app
    ├── coach-notes.md           # Current advice / focus for the owner
    ├── insights.md              # Long-term patterns Claude has found
    └── decisions.md             # Agreed changes (e.g., "dinner window moved to 19:30")
```

## Day file (`days/.../YYYY-MM-DD.json`)

```json
{
  "day": "2026-11-07",
  "targetKcal": 1950,
  "eatenKcal": 1820,
  "proteinG": 120,
  "meals": [{ "time": "13:05", "slot": "LUNCH", "kcal": 640, "items": ["..."],
              "offSchedule": false, "checkIn": null }],
  "waterMl": 2250,
  "weightKg": 92.4,
  "trendKg": 92.9,
  "steps": 7400,
  "workout": { "planned": true, "done": true, "type": "gym", "minutes": 50 },
  "complete": true
}
```

## Ownership rules
- App writes: `profile.json`, `days/`, `summaries/`, `snapshot/`. Claude must not edit
  these (they are overwritten).
- Claude writes: `memory/*`. App only reads these.
- `memory/coach-notes.md` starts with a front-matter line `updated: YYYY-MM-DD` and
  should stay under ~400 words (it is injected into the in-app AI context).

## Sync schedule
- Push: daily at 23:30 (or next time online) + after weekly summary + manual "Sync now".
- Pull `memory/*`: on app start (≤ once/hour) and after push.
- Conflicts: app-owned paths → app wins; Claude-owned paths → repo wins.
