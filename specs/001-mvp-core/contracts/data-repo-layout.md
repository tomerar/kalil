# Contract: GitHub Data Repo — Claude's Memory & Mailbox

A **separate** private repo (suggested `tomerar/kalil-data`), never the code repo.
The app authenticates with a fine-grained personal access token scoped to that single
repo (Contents read/write). Claude accesses it from the owner's Claude account (hourly
scheduled task + ad-hoc sessions).

## Layout

```text
kalil-data/
├── README.md                     # Explains layout to any AI/human reader
├── profile.json                  # Profile, goals, fasting config, meal windows, quietHours {start,end}, dailySummaryAt "HH:mm", closeDayAt "HH:mm" (1.7.0; absent = off) (app)
├── state/now.json                # "Right now" snapshot: today so far, timers (app, ≤10 min old)
├── days/2026/11/2026-11-07.json  # One file per logical day (app)
├── photos/2026/11/<entryId>.jpg  # Legacy (D-52): meal photos, uploaded only if "Share photos with Claude" is on (path rule below)
├── summaries/
│   ├── weekly/2026-W45.md        # Weekly summary (app, deterministic)
│   └── latest.md                 # Rolling 30-day overview (app, deterministic)
├── snapshot/latest.json          # Backup (backup-format.md, scope "repo": no medication module) for restore (app)
├── replies/<messageId>.json      # Owner's replies/feedback to Claude messages (app)
├── outbox/                       # Written by Claude, consumed by app
│   └── 2026-11-07/<messageId>.json
├── review/last-run.json          # Claude run log: time, data seen, messages written (Claude)
└── memory/                       # Claude's long-term memory (Claude writes; the app reads only the two marked)
    ├── coach-notes.md            # Current focus/advice (≤ 400 words) — app reads, shown in app
    ├── food-knowledge.md         # Owner-specific foods, typical portions, oil habits — app reads
    └── …                         # Any other file (e.g. insights.md, decisions.md) is Claude-only; the app never reads it
```

**Memory files the app reads (DR-11):** only `memory/coach-notes.md` (pulled by SyncService, shown in the app)
and `memory/food-knowledge.md` (cached by FoodKnowledge). Claude may keep any other notes under `memory/`
for itself; nothing in the app depends on them.

**Photo paths (1.9.1, F1-01, drift D191-06):** a `photoPath` read back on restore must match
`^photos/\d{4}/\d{2}/[A-Za-z0-9-]+\.jpg$`; a bad path is dropped and the meal kept, and a day file whose
`logicalDay` is malformed is skipped for photos (backup-format.md › Restore procedure, step 2).

## Ownership rules
| Path | Writer | Reader |
|---|---|---|
| `profile.json`, `state/`, `days/`, `photos/`, `summaries/latest.md`, `snapshot/`, `replies/` | App | Claude |
| `outbox/`, `review/`, `memory/` | Claude | App (`memory/`: only `coach-notes.md`, `food-knowledge.md`) |

- **Weekly narrative (DD-08):** Claude no longer writes into `summaries/weekly/`. The narrative arrives as an
  outbox `SUMMARY` message with `dedupeKey` `weekly-story-<Monday yyyy-MM-dd>`; the app shows it as the Weekly
  Story's last card.
- **Photos are legacy (D-52):** meals are recognised in the owner's Claude app; Kalil sends no photo for
  analysis. `photos/` and `meals[].photo` exist only for entries that have a photo and only while the share
  toggle is on.

- **The medication module never reaches this repo (009, FR-RX52…RX54, A-6, D-79):** no file here carries a
  medication, dose, side effect, medical task or module setting — not the day files, `profile.json`, `state/`,
  `summaries/`, the weekly files nor `snapshot/latest.json`. The snapshot is a backup with `"scope": "repo"` (its
  `data` has no module keys; `backup-format.md` › Scope), built from REPO data only, so a module-only write (a dose)
  never makes a new snapshot due. A Replace restore from it keeps the phone's module tables (A-1). The Claude review
  therefore never sees the module. Pinned by `F46PrivacyTest`.

Each side never edits the other's paths. The app deletes `outbox/<date>/` folders older
than 14 days after importing them.

## Day file (`days/YYYY/MM/YYYY-MM-DD.json`)

```json
{
  "day": "2026-11-07",
  "targetKcal": 1950, "eatenKcal": 1820, "proteinG": 120,
  "meals": [{ "entryId": "uuid", "updatedAt": 1794100000000, "time": "13:05", "slot": "LUNCH", "kcal": 640,
              "source": "CLAUDE", "photo": null,
              "items": [{"id": "item-uuid", "name": "אורז", "qty": 1, "unit": "cup", "grams": 200, "ml": null,
                         "kcal": 260}],
              "offSchedule": false, "checkIn": null, "claudeReviewed": false, "aiStatus": "NONE" }],
  "fluidsMl": 2400, "waterMl": 1900, "waterGoalMl": 2500,
  "drinks": [{ "time": "08:10", "drink": "coffee_milk", "ml": 200 },
             { "time": "10:30", "drink": "water", "ml": 500 }],
  "fasting": { "mode": "INTERMITTENT", "window": "12:00-20:00", "status": "EATING" },
  "weightKg": 92.4, "trendKg": 92.9,
  "steps": 7400,
  "workout": { "planned": true, "done": true, "type": "RUN", "minutes": 35, "km": 5.2 },
  "microWorkouts": { "done": 2, "prompted": 3 },
  "complete": true,
  "state": "complete", "skippedMeals": ["SNACK"], "photosAwaitingDetails": 0
}
```

Day-file field meanings (DR-01, DR-09, DD-B03):
- `meals[].aiStatus`: `NONE` | `PENDING` | `PROPOSED` | `CONFIRMED` | `FAILED`. Only `NONE` and `CONFIRMED` meals
  count in `eatenKcal`/`proteinG`; the others are legacy photo entries (D-52) still waiting for the owner.
- `meals[].checkIn`: the reason the owner gave for an off-schedule meal (`HUNGRY` `BORED` `STRESSED` `TIRED`
  `SOCIAL` `CRAVING` `OTHER`), or null.
- `fasting`: null when no fasting plan is set; else `{mode, window, status}`. `mode` is `INTERMITTENT` or `CUTOFF`;
  `window` is the eating window `"HH:mm-HH:mm"` (a cut-off: from the logical-day start to the cut-off). `status`
  on today's file is the live phase — `EATING` / `FASTING` (intermittent), `OPEN` / `KITCHEN_CLOSED` (cut-off);
  on a past day it is how the fast that started that day went — `ACTIVE`, `COMPLETED`, `BROKEN_EARLY`, or
  `NONE`. The plan is today's plan (no plan history is kept).
- `trendKg`: the smoothed weight trend on that day (same series as Progress, 1 decimal), carried forward after
  the last weigh-in; null before the first one.
- `complete`: the same rule the adaptive target uses (`:core` `DayTarget.isComplete` = `AdaptiveTdee.isComplete`):
  the owner marked the day complete, or ≥ 2 counted meals and ≥ 60 % of `targetKcal`.

Day-file fields added in 1.7.0 (008 FR-E45), all additive:
- `state`: how the owner closed the day — `complete` · `partial` (some meals unknown; never counted by the target)
  · `fasted` (he didn't eat that day; counted at its kcal, usually 0) — or null (not closed). `complete` keeps its
  meaning (the target's rule, FR-E42): a `partial` day or a day with photos awaiting details is never `complete`.
- `skippedMeals`: the meals he marked „לא אכלתי“ (slot names) — don't ask about them.
- `photosAwaitingDetails`: photos he snapped to finish later (`meals[]` with `aiStatus` `PENDING`/`FAILED` and a
  photo; a ≤ 1.2 `PROPOSED` photo is not one); they count 0 kcal until finished, so `eatenKcal` is low on such a day — never a sign he under-ate.
- `meals[].source` may be `ESTIMATE`: his own rough size („בערך: קלה/רגילה/כבדה“ — his usual sizes for that meal),
  not a measured meal. It counts in `eatenKcal`; don't question its items or ask for details.

Day-file fields added in 1.4.0 (004), all additive:
- `meals[].items[].qty`, `unit` (`piece` `g` `ml` `cup` `tbsp` `slice` `serving`): the amount as logged
  (null when unknown); a drink item may also carry `drink` and `ml`.
- `meals[].source`: also `CLAUDE` (meals imported from the `kalil-meal` skill since 1.4; 1.3 imports stay `TEXT`).
- `fluidsMl`: every drink of the day (each counts 100 % toward the fluid goal); `waterMl`: plain water
  (`drink` = `water`) only; `waterGoalMl` is the daily fluid goal (compare it with `fluidsMl`).
- `drinks[]`: the drinks diary in time order, `{time, drink, ml}`; `drink` is a code from
  `claude-meal-share.md` (unknown → `other`). A caloric drink's kcal is also in `meals` as its linked food
  entry — never add the two.

## Right now (`state/now.json`)

```json
{
  "generatedAt": "2026-11-07T13:00:00+07:00", "day": "2026-11-07", "time": "13:00",
  "targetKcal": 1950, "eatenKcal": 640, "remainingKcal": 1310,
  "proteinG": 42, "proteinTargetG": 140,
  "fluidsMl": 900, "waterMl": 700, "waterGoalMl": 2500,
  "mealsLogged": 2, "photosAwaitingManualEntry": 0, "lastMealAt": "2026-11-07T12:40:00+07:00",
  "timers": {
    "fast": { "start": "2026-11-06T20:00:00+07:00", "plannedEnd": "2026-11-07T12:00:00+07:00" },
    "cravingWaitEndsAt": "2026-11-07T13:08:00+07:00"
  }
}
```

- All times are ISO-8601 with the owner's offset; `day` is the logical day, `time` the local "HH:mm".
- `fluidsMl` / `waterMl` / `waterGoalMl` mean the same as in the day file; `eatenKcal`, `proteinG` and
  `mealsLogged` count only `NONE`/`CONFIRMED` meals.
- `photosAwaitingManualEntry` (DR-B04, replaces `pendingPhotos`): today's photo entries in `PENDING` or `FAILED` —
  since 1.7.0 photos he snapped to finish later (nothing analyses them, D-52). Normal, not rare; don't remind him
  before the close-day time (`profile.json` `closeDayAt`) — the app's evening check asks him.
- `timers.fast`: the fast running now (`start`, `plannedEnd`), or null. `timers.cravingWaitEndsAt`: the end of a
  running craving "wait 10 minutes", or null.

`profile.json` also carries `fasting`: `{ "mode": "INTERMITTENT", "window": "12:00-20:00", "preset": "16:8" }`
(`mode` `OFF` → `window` null; `preset` null when the window was set by hand).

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
