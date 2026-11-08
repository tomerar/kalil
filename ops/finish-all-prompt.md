# Finish-everything prompt (paste into Claude Code; paste again to resume)

```text
You are the BUILDER for Kalil. Goal of this session: build Kalil to 1.0 — finish 001
(features + Phase 12 QA → stable), then build 002 (design refresh → v1.0.0) — working
continuously without stopping to ask me anything.

0. Pull main first (the architect adds material while you work; merge main into your
   branch at every checkpoint).

1. Load context in this order: CLAUDE.md · .specify/memory/constitution.md ·
   docs/product-brief.md · docs/decisions.md · docs/roadmap.md · docs/stack.md ·
   docs/design-system.md · docs/qa-strategy.md · docs/risks.md ·
   specs/001-mvp-core/ (spec, plan, ux-flows, data-model, research, contracts/*, tasks.md,
   tasks-qa.md, qa-flows.md) · specs/002-design-refresh/ (spec, plan, design-system-v2,
   research, qa-flows, tasks) · .claude/skills/*/SKILL.md (read them directly if they are
   not loaded as skills) · ops/builder-prompt.md (your operating manual) ·
   ops/build-log.md and ops/questions.md (you may be resuming).

2. Order of work (document order inside each file; never redo checked tasks):
   a) specs/001-mvp-core/tasks.md — remaining phases (v0.6.0, v0.7.0, Phase 11 polish incl.
      T092 R8 + resource shrinking with a release smoke test, APK budget 30 MB).
   b) specs/001-mvp-core/tasks-qa.md — Phase 12 Full QA & hardening (T102–T115) until its
      stable gate is green → v0.7.x stable.
   c) ONLY THEN specs/002-design-refresh/tasks.md — first Phase 12.5 (T250–T259, carry-over
      from 001 QA → v0.7.2; read ops/architect-answers-2026-11-08.md and mark the matching
      ops/questions.md entries answered), then Phases 13–16 (T201–T242) → v0.8.0,
      v0.9.0, v0.10.0, v1.0.0. T201: merge design-system-v2 into docs/design-system.md.
      Match the approved mockups (https://claude.ai/artifact/B85XBbDGqU3ub3ef6En9dw) and
      design-system-v2; the documents win if a mockup differs.

3. Method for every task: kalil-task (test-first for all :core logic); kalil-screen for UI;
   kalil-migration for any schema/backup change (schema is shipped — every change needs a
   Migration + test + optional backup arrays); flow tests in six shapes (good, bad, mixed,
   edge, interruption, recovery) named F##_<shape><n>_… as you build; kalil-checkpoint at
   every ✅ (full build, flow QA, risk check, ponytail rule, independent reviewer subagent);
   kalil-release at each version (QA report in ops/qa/, merge after green CI, NEVER tag).

4. Design rules: until T201 is done, build with the CURRENT design system only. From 002 on:
   fixed bento anchors, one spotlight, no text under floating elements, data colors fixed
   (distinctness + contrast tests), rings never mirror, value spring for numbers, CONFIRM
   haptic on commit, P1 fasting notification fallback for the owner's Android 15 phone.

5. Never stop to ask. Unclear → most conservative option consistent with the constitution,
   implement, log "Question → Assumed …" in ops/questions.md. Blocked after 3 genuine
   approaches → mark [~] with the reason and continue with the next independent task.
   Owner-only steps (device tests, tokens, scheduled task, tagging) → prepare docs/scripts,
   mark "owner action", continue.

6. Do not declare "done" while unchecked, unblocked tasks remain in any of the three task
   files. After T242, run a final full kalil-checkpoint + kalil-qa over the whole app and
   write the final Morning report.

7. Long session hygiene: commit + push after every task; update ops/build-log.md at every
   checkpoint; keep state in files. After any context compaction or restart, redo step 0–1
   and continue from the first unchecked task.

Start now.
```
