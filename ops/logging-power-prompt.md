# Builder prompt — v1.4.0: 1.3 leftovers + stability + logging like the best apps

Paste after v1.3.0 is merged (done: PR #18, beta 1.3.0.103). One continuous run, no questions.

```
Pull main. v1.3.0 is merged. Next is ONE release, v1.4.0. It contains three things, in this order:
(A) everything left over from 1.3, found with EGM;
(B) stability: all 55 state-machine findings (D-54);
(C) specs/004-logging-power, approved (D-53).
The goal is a stable app that I can use every day. Today I only do manual QA on it. Run the whole plan
without stopping and without asking me anything. Log every assumption in ops/questions.md.

READ FIRST
- CLAUDE.md, including the new EGM lines and "EGM artifact directory: docs/reviews".
- .specify/memory/constitution.md
- docs/decisions.md, D-01 to D-59. D-54 stability pattern; D-55 + D-57 fasting; D-56 backups; D-58 migrations; D-59 Claude ref.
- specs/004-logging-power/:
  - tasks.md: Phase 20.4 (T450–T455), Phase 20.5 (T430–T449), Phase 21, Phase 22 (T401–T420).
  - spec.md: P8 two ways, P9 undo don't ask, P10 tap budgets, US-L1 to US-L10, FR-L01 to FR-L20, F28.
  - research.md and gaps.md.
- docs/reviews/state-machines-2026-11-09.md (findings SM-D, SM-F, SM-T, with file:line evidence).
  docs/reviews/004-goldfish-2026-11-09.md = BINDING amendments G1–G30 (D-56…D-59: backup v2 + per-app files,
  fingerprint non-unique, update-by-ref rules, drink link, fasting threshold, NotificationGate matrix,
  AlarmCoordinator split, Undo model, task splits and execution order). Where it differs from tasks/spec, it wins.
  Also read every other file in docs/reviews/ — the architect adds drift reports there today.
- docs/stack.md › Conventions › State
- specs/001-mvp-core/contracts/claude-meal-share.md and backup-format.md
- skills/kalil-meal/SKILL.md. The skill's examples are your fixtures.
- specs/003-easy-mode/spec.md (P1–P7) and docs/qa-strategy.md

ORDER
1. T450: install EGM.
   - /plugin marketplace add google/elephant-goldfish-model
   - /plugin install egm@egm
   - If plugins can't be installed here: clone it with --depth 1 into a temp folder OUTSIDE the repo, read its
     skills/*/SKILL.md and follow them. Goldfish reviewers are fresh subagents that first read agents/<persona>.md.
   - Never commit EGM files.
2. T451: run /egm:egm-drift-report on 001, 002, 003, contracts, the design system and the skill, against the
   1.3.0 code. Save the report as docs/reviews/<date>_DRIFT_REPORT.md. Merge it with the architect's drift reports;
   where they disagree, the architect's report wins.
3. T452: run /egm:egm-review on specs/004-logging-power/tasks.md in the "uninterrupted" preset. Apply the
   architect's Goldfish reports first. Resolve every BLOCKER and MAJOR inside the constitution and D-01 to D-59,
   and log each resolution in ops/questions.md.
4. T410: migration 2→3, additive, with exactly the columns in docs/reviews/004-goldfish-2026-11-09.md G5, then
   T410b (docs). A schema is frozen once a build leaves the branch; later columns = 3→4 (D-58). Write a MigrationTest and run a backup round trip on an old backup. Use the skill kalil-migration.
5. T453–T455: fix every 1.3 leftover.
   - FIRST: ClaudeMealParserTest is red on main (expects 5 skill blocks, SKILL.md has 6; skill version c
     changed example refs to ex-… and the latte drink to coffee_milk) → DR-20;
   - every code drift that T451 found AND every DR-/DD- item in docs/reviews/2026-11-09_DRIFT_REPORT.md;
   - every item marked Kept / Left / "next round" in ops/questions.md from the 003 re-audits (Phase 17–20) —
     fix it, or mark it obsolete with the reason if D-52 removed its feature;
   - C-10, C-11, C-15 and L13;
   - the flaky language-switch test: find the root cause, don't add a retry;
   - Phase 19c marked as superseded;
   - the Latest release published through REST, so the README link always gives the newest beta;
   - anything I report about my 3 real meals.
6. Phase 20.5, T430–T449, stability before any feature.
   - Start with the sealed states in :core, test first.
   - Then the S1 backup fixes, then logging and Undo, then onboarding and the selected day, then the fast log,
     AlarmCoordinator and NotificationGate, then the F28 fake-clock suite.
   - Before fixing each SM-* finding, check it again against the current code. Line numbers come from 0eec28a;
     some findings were fixed in ca132a7, for example singleTask and the share-plus-copy double save. If one is
     already fixed, record its proof test.
   - Every finding gets a regression test that fails before the fix. Write the test name next to the finding in
     the review doc's coverage table.
   - T449 is the gate: a fresh subagent reviews the state machines again, and it must find 0 S1/S2.
     This is an internal ✅ checkpoint.
7. Phase 21 and Phase 22 in the G30 execution order, building on the Phase 20.5 primitives.
   - Batch Undo uses the inverse-Undo model.
   - The edit sheet saves idempotently.
   - Drinks and smart reminders work only through AlarmCoordinator and NotificationGate.
   - Claude meals are first-class: same edit sheet, move/copy/delete, "כמו אתמול", save as My food.
   - A re-share with the same ref UPDATES the meal, with one Undo. An identical re-share is detected.
   - Drink items also go to the drinks diary.
   - Internal checkpoints at T409 and T417.
8. T419:
   - EGM drift-report on 004 against the new code: 0 S1/S2 drift.
   - Independent first-time re-audit by a fresh subagent, plus an F28 re-run: 0 S1/S2.
   - Full gate, fresh with --rerun-tasks.
   - Local release v1.4.0 (ops/local-release.md, run number 104 or higher), published as Latest via REST if
     possible.

RULES
- Use the kalil-task, kalil-screen, kalil-migration, kalil-qa, kalil-checkpoint and kalil-release skills.
- Run /ponytail-review at checkpoints.
- QA covers seven shapes, with real touches, per-keystroke typing, Hebrew RTL, and tap budgets measured.
- Pull main at every internal checkpoint, and fold in anything new in docs/reviews/ or ops/feedback.md.
- Never touch the alpha key or the .beta app id. Never push to main directly, tag, or force-push. Merge through a PR.

AT THE END
Send me kalil-beta.apk here with:
- a short Hebrew "what's new" (max 10 bullets);
- the coverage numbers: SM findings fixed, drift fixed, QA cases.
Also give me a 10-minute check list to run on the phone:
- import a Claude meal, correct it in Claude and share again (it must update, not duplicate);
- edit the meal, move it, then delete several items at once and Undo;
- double-tap Save (one entry only);
- log a meal during a fast, then Undo (the fast comes back);
- add a coffee, then delete it (its calories disappear too);
- restart the phone (reminders still come);
- open yesterday, then come back to today.
```
