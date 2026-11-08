# kalil-data — setup (owner action, ~5 min) + README template

`kalil-data` is a **separate private GitHub repo**. The Kalil app writes your log there and
Claude's hourly review writes messages back. It is never the code repo.

## 1. Create the repo
1. github.com → **New repository** → name `kalil-data`, **Private**, no template.
   You can leave it empty; the app makes the first commit.
2. Optional: add the README below as `README.md` (it explains the layout to any reader,
   human or AI).

## 2. Create a token for the app (only this repo)
1. github.com → Settings → Developer settings → **Fine-grained personal access tokens** →
   Generate new token.
2. Name `kalil-app`, expiry as long as you're comfortable with (e.g. 1 year).
   Put a reminder in your calendar to renew it.
3. **Repository access → Only select repositories → `kalil-data`.**
4. **Permissions → Repository permissions → Contents: Read and write.** Nothing else.
5. Generate and copy the token (`github_pat_…`).

## 3. Connect the app
Kalil → Settings → **Claude sync**:
- Data repo: `tomerar/kalil-data`
- GitHub token: paste it → **Save**. The token is stored encrypted on the phone and is never
  in any backup. You'll re-enter it after a reinstall.
- "Share meal photos with Claude" (on by default) lets Claude check portions and hidden oil.
- **Sync now** → "Last upload" shows a time within a minute. On GitHub you'll see
  `profile.json`, `state/now.json`, `days/…` and `snapshot/latest.json`.

On a new phone: onboarding → **Restore from GitHub (kalil-data)** with the same repo and
token brings everything back from `snapshot/latest.json` (and shared photos).

## 4. Start Claude's hourly review
Follow `ops/claude-scheduled-task.md`.

---

## README.md template (copy into the kalil-data repo)

```markdown
# kalil-data

Private data of the Kalil weight-loss app (owner: Tomer) and the memory/mailbox of his
Claude coach. Layout and rules: `specs/001-mvp-core/contracts/data-repo-layout.md` in
`tomerar/kalil`. Review instructions: `ops/claude-review-prompt.md` there.

| Path | Written by | What |
|---|---|---|
| `profile.json` | app | Profile, goals, calorie floor, meal windows, language |
| `state/now.json` | app | Today so far; refreshed at :50 each hour |
| `days/YYYY/MM/YYYY-MM-DD.json` | app | One file per logical day (meals with items + ids, water, weight…) |
| `photos/YYYY/MM/<entryId>.jpg` | app | Meal photos (if sharing is on) |
| `summaries/latest.md` | app | Deterministic 30-day overview |
| `snapshot/latest.json` | app | Full backup (restore source), daily |
| `replies/<messageId>.json` | app | Owner's reaction to each Claude message: reply, 👍/👎, outcome ACTED/IGNORED |
| `outbox/YYYY-MM-DD/<messageId>.json` | Claude | Messages; the app deletes folders older than 14 days |
| `review/last-run.json` | Claude | `{"time": ISO-8601, "messages": n, "seen": [...]}` |
| `memory/coach-notes.md` | Claude | Current focus (≤ 400 words, shown in the app) |
| `memory/insights.md`, `food-knowledge.md`, `decisions.md` | Claude | Long-term memory |

Rules: each side writes only its own paths. Times are ISO-8601 with offset
(Asia/Bangkok, +07:00). Nothing Claude proposes changes data until the owner taps Accept.
```
