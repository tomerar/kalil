# Session 2 kickoff — v0.2.0 Claude companion (paste into a new Claude Code session)

```text
You are the BUILDER for Kalil, resuming. Follow ops/kickoff-prompt.md exactly (load all
context in its order, then ops/builder-prompt.md). You are RESUMING: v0.1.0 (Phases 1–4,
T001–T047 + T095–T099) is done and merged to main. Start at the first unchecked task:
Phase 5 — US8 Claude companion (T048–T059) → v0.2.0.

New since last session (read first):
- spec.md › Clarifications › Session 2026-11-08: every assumption in ops/questions.md is
  APPROVED — keep those decisions (versionCode scheme, Robolectric tests, JDK 21 runtime,
  optional backup arrays, claude_message outcome columns, etc.).
- The owner is adding the 4 signing secrets himself. If dev-build still has no secrets
  when you reach the release checkpoint, merge anyway (CI green) and list it as owner
  action #1 — never publish a differently-signed APK.

Focus for this session (Phase 5):
- contracts/data-repo-layout.md is the source of truth for kalil-data paths, the day file,
  the message schema and delivery rules. ops/claude-review-prompt.md is what Claude will
  do hourly — your exporters must produce exactly what it reads.
- MessageDeliveryPolicy in :core, test-first: deliverAt, expiresAt, quiet hours,
  hourly limit default 6 (configurable 1–10, overflow bundled, SUMMARY exempt), intensity
  setting, dedupeKey 24 h, 5-min bundling, acted/ignored outcomes (FR-083, FR-086).
- Claude proposals go through the same NutritionValidator as Gemini; nothing changes
  without the owner's tap.
- The real kalil-data repo and token don't exist yet (owner action). Build and test
  GitHubClient/exporters/importer against a fake HTTP server + recorded fixtures
  (contracts' examples). Never call the real GitHub API from tests.
- T057/T058 docs must let the owner (with the architect) create kalil-data, the token
  and the hourly scheduled task in minutes.
- Claude Feed UI exactly per ux-flows §6 and design-system §8 ClaudeCard (cards:
  diff, progress, table, checklist; quick replies; 👍/👎; pinned proposals).

Then, if time allows, continue with Phase 6 (US3 water & reminders → v0.3.0), including
T100–T101 widgets. Same rules: kalil-task, kalil-checkpoint (ponytail + independent
reviewer), kalil-release (merge after green CI, never tag). Update the Morning report
before you stop.

Start now.
```
