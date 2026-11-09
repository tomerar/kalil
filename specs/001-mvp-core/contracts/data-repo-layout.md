# Contract: GitHub Data Repo — Claude's Memory & Mailbox

A **separate** private repo (suggested `tomerar/kalil-data`), never the code repo.
The app authenticates with a fine-grained personal access token scoped to that single
repo (Contents read/write). Claude accesses it from the owner's Claude account (hourly
scheduled task + ad-hoc sessions).

## Layout

```text
kalil-data/
├── README.md                     # Explains layout to any AI/human reader
├── profile.json                  # Profile, goals, fasting config, meal windows, quietHours {start,end}, dailySummaryAt "HH:mm" (app)
├── state/now.json                # "Right now" snapshot: today so far, timers (app, ≤10 min old)
├── days/2026/11/2026-11-07.json  # One file per logical day (app)
├── photos/2026/11/<entryId>.jpg  # Legacy (D-52): meal photos, uploaded only if "Share photos with Claude" is on
├── summaries/
│   ├── weekly/2026-W45.md        # Weekly summary (app, deterministic)
│   └── latest.md                 # Rolling 30-day overview (app, deterministic)
├── snapshot/latest.json          # Full backup (backup-format.md) for restore (app)
├── replies/<messageId>.json      # Owner's replies/feedback to Claude messages (app)
├── outbox/                       # Written by Claude, consumed by app
│   └── 2026-11-07/<messageId>.json
├── review/last-run.json          # Claude run log: time, data seen, messages written (Claude)
└── memory/                       # Claude's long-term memory (Claude; app reads)
    ├── coach-notes.md            # Current focus/advice (≤ 400 words, shown in app)
    ├── insights.md               # Long-term patterns
    ├── food-knowledge.md         # Owner-specific foods, typical portions, oil habits
    └── decisions.md              # Agreed changes, with dates
```

## Ownership rules
| Path | Writer | Reader |
|---|---|---|
| `profile.json`, `state/`, `days/`, `photos/`, `summaries/latest.md`, `snapshot/`, `replies/` | App | Claude |
| `outbox/`, `review/`, `memory/` | Claude | App |

- **Weekly narrative (DD-08):** Claude no longer writes into `summaries/weekly/`. The narrative arrives as an
  outbox `SUMMARY` message with `dedupeKey` `weekly-story-<Monday yyyy-MM-dd>`; the app shows it as the Weekly
  Story's last card.
- **Photos are legacy (D-52):** meals are recognised in the owner's Claude app; Kalil sends no photo for
  analysis. `photos/` and `meals[].photo` exist only for entries that have a photo and only while the share
  toggle is on.

Each side never edits the other's paths. The app deletes `outbox/<date>/` folders older
than 14 days after importing them.

## Day file (`days/YYYY/MM/YYYY-MM-DD.json`)

```json
{
  "day": "2026-11-07",
  "targetKcal": 1950, "eatenKcal": 1820, "proteinG": 120,
  "meals": [{ "entryId": "uuid", "updatedAt": 1794100000000, "time": "13:05", "slot": "LUNCH", "kcal": 640,
              "source": "CLAUDE", "photo": null,
              "items": [{"id": "item-uuid", "name": "אורז", "qty": 1, "unit": "cup", "grams": 200, "kcal": 260}],
              "offSchedule": false, "checkIn": null, "claudeReviewed": false }],
  "fluidsMl": 2400, "waterMl": 1900, "waterGoalMl": 2500,
  "drinks": [{ "time": "08:10", "drink": "coffee_milk", "ml": 200 },
             { "time": "10:30", "drink": "water", "ml": 500 }],
  "fasting": { "mode": "INTERMITTENT", "window": "12:00-20:00", "status": "EATING" },
  "weightKg": 92.4, "trendKg": 92.9,
  "steps": 7400,
  "workout": { "planned": true, "done": true, "type": "RUN", "minutes": 35, "km": 5.2 },
  "microWorkouts": { "done": 2, "prompted": 3 },
  "complete": true
}
```

Day-file fields added in 1.4.0 (004), all additive:
- `meals[].items[].qty`, `unit` (`piece` `g` `ml` `cup` `tbsp` `slice` `serving`): the amount as logged
  (null when unknown); a drink item may also carry `drink` and `ml`.
- `meals[].source`: also `CLAUDE` (meals imported from the `kalil-meal` skill since 1.4; 1.3 imports stay `TEXT`).
- `fluidsMl`: every drink of the day (each counts 100 % toward the fluid goal); `waterMl`: plain water
  (`drink` = `water`) only; `waterGoalMl` is the daily fluid goal (compare it with `fluidsMl`).
- `drinks[]`: the drinks diary in time order, `{time, drink, ml}`; `drink` is a code from
  `claude-meal-share.md` (unknown → `other`). A caloric drink's kcal is also in `meals` as its linked food
  entry — never add the two.

## Message file (`outbox/YYYY-MM-DD/<messageId>.json`)

```json
{
  "id": "2026-11-07T14:02-lunch-oil",
  "type": "CORRECTION",
  "priority": "NORMAL",
  "title": "תיקון לארוחת הצהריים",
  "bodyMd": "נראה שהאורז מוקפץ בשמן. הוספתי ~1 כף שמן.",
  "card": { "kind": "diff", "rows": [["ארוחת צהריים", "640", "760"]] },
  "deliverAt": "2026-11-07T14:05:00+07:00",
  "expiresAt": "2026-11-08T04:00:00+07:00",
  "dedupeKey": "correction:entry-uuid",
  "proposedChange": {
    "op": "ADD_ITEM", "entryId": "uuid",
    "item": { "name": "שמן (הערכה)", "grams": 14, "kcal": 120, "proteinG": 0, "carbsG": 0, "fatG": 14 }
  },
  "basedOn": { "entryId": "uuid", "entryUpdatedAt": 1794100000000 },
  "actions": ["ACCEPT", "EDIT", "DISMISS"],
  "quickReplies": ["בלי שמן", "יותר שמן"]
}
```

- `type`: NUDGE (timely suggestion), ALERT (needs attention), CORRECTION (proposed data
  change), SUMMARY (daily/weekly), INSIGHT (pattern), QUESTION (Claude asks the owner).
- `proposedChange.op`: ADD_ITEM (`entryId` + `item`) | UPDATE_ITEM (`entryId`, `itemId` from
  the day file, `item` with the new values) | UPDATE_LIBRARY_FOOD (`item`, matched by name) — validated by the
  app with the same sanity bounds as AI analysis; nothing applied without owner tap.
- `basedOn` (optional, added 2026-11-08, A3): the `updatedAt` of the entry Claude read (from
  the day file). The app treats a proposal as stale iff the entry's current `updatedAt`
  differs; without `basedOn` it falls back to the time-window rule.
- `card.kind`: `diff` | `progress` (label, value, goal) | `table` | `checklist` — rendered
  natively, so summaries are scannable.

## Delivery rules (enforced by the app, deterministic)
1. Not before `deliverAt`; drop after `expiresAt`.
2. Quiet hours: hold until quiet hours end (unless `ALERT` + `HIGH`… still held; nothing
   wakes the owner at night).
3. Hourly limit: max 6 Claude notifications per hour (configurable 1–10, no daily cap);
   overflow in the same hour → bundled into one notification. The daily SUMMARY is sent at
   22:00 (or 30 min before quiet hours start, if earlier) and is always pushed. Habit
   reminders are not counted.
4. Same `dedupeKey` within 24 h → keep newest only.
5. Bundle: if ≥ 2 messages become due within 5 min, show one grouped notification.

## Sync schedule
- App push: debounced ≤ 10 min after any change (07:00–23:00), plus `state/now.json` at
  :50 each hour so Claude's run at :00 sees fresh state. Photos (legacy) uploaded with their entry.
- App pull: every 15 min when online, on app open, and right after each push.
- Claude run: hourly at :00, 07:00–23:00 (scheduled task), instructions from
  `ops/claude-review-prompt.md` in the code repo.
