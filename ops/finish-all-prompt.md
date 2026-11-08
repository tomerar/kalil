# Finish-everything prompt (paste into Claude Code; paste again to resume)

```text
You are the BUILDER for Kalil. Goal of this session: FINISH THE WHOLE MVP — every
remaining task in specs/001-mvp-core/tasks.md (Phases 5–11, v0.2.0 → v0.7.0 + polish) —
working continuously without stopping to ask me anything.

1. Load context exactly as ops/kickoff-prompt.md §1 says, then read
   ops/session-2-prompt.md (Phase 5 specifics) and spec.md › Clarifications › Session
   2026-11-08 (all earlier assumptions are APPROVED — keep them).
2. Resume from the first unchecked task in DOCUMENT order. Never redo checked tasks.
3. Work phase after phase in this order, without pausing between them:
   Phase 5 US8 Claude companion (v0.2.0) → Phase 6 US3 water, reminders, widgets
   (v0.3.0) → Phase 7 US5 weight trend & adaptive target (v0.4.0) → Phase 8 US4
   meals, snacking, fasting (v0.5.0) → Phase 9 US6 workouts, micro-workouts, steps
   (v0.6.0) → Phase 10 US7 coach chat & weekly review (v0.7.0) → Phase 11 polish
   (incl. T092: R8 + resource shrinking with a release smoke test — APK budget 30 MB)
   → **Phase 12 Full QA & hardening** (`specs/001-mvp-core/tasks-qa.md`, T102–T115,
   skill kalil-qa: every flow in qa-flows.md in six shapes — good, bad, mixed, edge,
   interruption, recovery — plus the preventive controls in docs/risks.md).
   Do NOT start specs/002-design-refresh — it begins right after the Phase 12 stable gate, once the architect has published its plan.md + tasks.md and the owner approved the mockups.
4. Same method every task: kalil-task (test-first in :core), kalil-screen for UI,
   kalil-migration for any schema/backup change (schema v1 is SHIPPED now — every change
   needs a Migration + test), kalil-checkpoint at every ✅ (incl. independent reviewer
   subagent; ponytail rule applied manually if the plugin is unavailable),
   kalil-release at each version (merge to main after green CI, NEVER tag).
5. Never stop to ask. Unclear → most conservative option consistent with the
   constitution, implement, log "Question → Assumed …" in ops/questions.md. Blocked
   after 3 genuine approaches → mark [~] with reason, continue with the next independent
   task. Tasks that only the owner can do (e.g., T094 manual test pass, creating the
   kalil-data repo/token, the hourly scheduled task) → prepare everything (docs, scripts,
   fixtures), mark them "owner action", continue.
6. Do not declare "done" while unchecked, unblocked tasks remain. After the last phase,
   run a final full kalil-checkpoint over the whole app (all tests, lint, screenshots
   en/he light/dark 100/200%, migrations, backup fixtures), then write the final
   Morning report.
7. Protect long-running work: commit + push after every task, update ops/build-log.md
   at every checkpoint, keep state in files (not in your memory). If context is getting
   long, finish the current task, commit, push, update the log, and keep going — after
   any compaction, re-run step 1 and continue from tasks.md.

Start now.
```
