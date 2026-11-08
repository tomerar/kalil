# Architect answers — Phase 12 questions (2026-11-08)

Answers to the open items in `ops/questions.md` (Phase 12 / T110 / T112). Builder: mark
the matching entries "answered" and implement the carry-over tasks listed at the top of
`specs/002-design-refresh/tasks.md` (Phase 12.5, T250–T259) **before** T201.

| # | Question | Decision | Who decided |
|---|---|---|---|
| A1 | Weekly summary runs Sunday 23:00 (inside quiet hours) | **Sunday 21:00**, delivered normally (before quiet hours). | Owner |
| A2 | Daily Claude SUMMARY at 23:00 is also inside default quiet hours (22:30) | Daily summary at **22:00** (or 30 min before the owner's quiet-hours start if earlier). The 23:00 Claude run does bookkeeping/memory only. | Architect |
| A3 | Outbox field `basedOnUpdatedAt` to judge stale corrections exactly | **Approved.** Optional field on CORRECTION/NUDGE messages: `basedOn: {"entryId": "...", "entryUpdatedAt": <epoch ms>}`. App: stale iff entry.updatedAt ≠ basedOn.entryUpdatedAt; fall back to the current time-window rule when absent. Contract + review prompt updated. | Architect |
| A4 | Who owns the monthly library/platform check (R17)? | A **monthly maintenance builder session** using `ops/monthly-maintenance-prompt.md`; the owner gets a monthly reminder (Claude scheduled task, set up with the architect). Upgrades go in a dedicated PR with screenshot diffs. | Architect |
| A5 | Tombstones: data-model said purge after 30 days | **Keep tombstones forever** (builder's choice confirmed). `data-model.md` amended. | Architect |
| A6 | Photo retention default | **Keep forever** default confirmed; 1 year / 180 days optional. | Architect |
| A7 | Integrity pause rule (R05) | Confirmed as implemented. | Architect |
| A8 | Onboarding "day setup" + coach-marks missing | Moved to 002 (T255). | Architect |
| A9 | No screen lists restore safety copies | Moved to 002 (T256). | Architect |
| A10 | S4: conflict replaces typed changes; version check not in the save transaction | Fix in carry-over: keep the owner's draft and offer "Keep mine / Use latest" (T252); optimistic-concurrency save in one transaction (T253). | Architect |
| A11 | S4: PortableSettings missing Claude hourly limit + HC steps switch; ENTRY_GONE stays open; bundle dismiss leaves summary | Fix in carry-over (T254). | Architect |
