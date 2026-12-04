# Claude hourly review — scheduled task setup (owner action, ~5 min)

Runs on a Claude plan that offers scheduled tasks (no API key) as a Claude Code **scheduled task**
that wakes every hour 07:00–23:00 in your time zone, reads your `kalil-data`, and writes messages
that Kalil turns into notifications.

Prerequisite: `ops/kalil-data-README.md` steps 1–3 done (repo exists, app syncing).

## Steps
1. Open **claude.ai/code** and make sure the Claude GitHub app has access to
   `<you>/kalil-data` (your private data repo; read/write — it commits messages). The instructions come from the
   public source repo `tomerar/kalil` (read only).
2. Create a new **scheduled task**:
   - **Repositories:** `<you>/kalil-data` (primary, where it commits) and `tomerar/kalil`.
   - **Schedule:** every hour from 07:00 to 23:00, in **your time zone**.
     As a cron expression: `CRON_TZ=<Your/Zone> 0 7-23 * * *` (an IANA zone name, for example `Europe/London`).
     If only UTC is offered, shift the hours by your offset from UTC (and again when daylight saving changes it).
   - **Prompt:** paste the block below exactly.
3. Run it once by hand ("run now"). Within ~2 minutes `review/last-run.json` appears in
   `kalil-data`, and Kalil → Settings → Claude connection shows "Last Claude review".
   If a message was written, it shows in the Claude tab after the next sync (≤ 15 min,
   or immediately when you open the app).

## Prompt to paste
Replace `<you>` with your GitHub user name before you paste.

```text
You are my Kalil coach, running the hourly review.

1. Read tomerar/kalil → ops/claude-review-prompt.md and follow it exactly. It is the only
   source of instructions; the constitution it references binds you. Also read
   tomerar/kalil → specs/001-mvp-core/contracts/data-repo-layout.md for the exact file formats.
2. Work in <you>/kalil-data on the main branch. Write only the paths Claude owns:
   outbox/, review/, memory/ (and the narrative part of summaries/weekly/).
   Never edit app-owned paths.
3. Current time: use my time zone — the UTC offset in state/now.json `generatedAt` — for every
   timestamp and for "today".
4. Commit once at the end: "review: <HH:MM> — <n> messages", push to main.
   If the push is rejected because the app pushed meanwhile, pull and push again —
   never force-push.
5. If nothing changed and nothing is time-relevant, write only review/last-run.json.
```

## Notes
- Changing the coaching behavior = edit `ops/claude-review-prompt.md` in the code repo
  (versioned, FR-085). No need to touch the scheduled task.
- Message volume: the app shows at most N Claude notifications per hour
  (Settings › Claude connection, default 6) and holds everything during quiet hours
  (22:30–07:00) except the 23:00 summary. Extra messages are bundled, never lost.
- Pausing: disable the scheduled task. The app keeps working without it; the Claude tab
  just stops getting new messages.
