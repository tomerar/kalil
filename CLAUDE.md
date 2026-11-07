# CLAUDE.md — Agent Instructions & Project Memory

## Project
Kalil: single-user Android weight-loss app for the repo owner (Tomer). Hebrew RTL UI.
Read `.specify/memory/constitution.md` before any change — it overrides everything else.

## Workflow (Spec-Driven Development, Spec Kit layout)
1. Feature work starts in `specs/###-feature-name/` (spec.md → plan.md → tasks.md).
2. Never write feature code that is not traced to a task in an approved `tasks.md`.
3. Unresolved questions are marked `[NEEDS CLARIFICATION: ...]` in specs — ask the owner,
   don't guess. Record answers in the spec under a `## Clarifications` section with date.
4. One branch per feature; PRs into `main`; `main` must always build an installable APK.

## Hard rules
- No data loss: never use destructive migrations; every schema change = Migration + test;
  backup format changes follow `specs/001-mvp-core/contracts/backup-format.md`.
- All calculations (targets, TDEE, trend, streaks, reminder rules) live in the pure-Kotlin
  `:core` module, written test-first. AI never produces numbers that are saved without
  owner confirmation.
- Never commit secrets (API keys, GitHub tokens, keystore). Signing material lives only
  in GitHub Actions secrets.
- No paid services as requirements.
- Supportive, non-judgmental copy (Constitution IV).

## Tech
Kotlin, Jetpack Compose, Material 3, Hilt, Room, WorkManager, DataStore+Tink,
kotlinx.serialization, OkHttp, ML Kit barcode, Health Connect, Vico.
Android project lives in `android/`.

## Current state (update this section as work progresses)
- 2026-11-07: Constitution v1.0.0, spec/plan/research/data-model/contracts for
  `001-mvp-core` drafted.
- 2026-11-07: Clarifications answered (see spec.md › Clarifications): running + gym +
  home, 3 workouts/week, plus micro-workouts during the day; device OnePlus 10T;
  Gemini free tier.
- 2026-11-07: Constitution 1.1.0. Added US8 Claude companion (hourly review 07–23 via
  scheduled task on owner's Max plan, messages via `kalil-data` outbox, delivered only in
  Kalil) → moved to v0.2.0. Added fasting (cut-off + intermittent). Review instructions:
  `ops/claude-review-prompt.md`.
- 2026-11-07: Notifications = core motivation tool: up to 6 Claude msgs/hour, habit
  reminders uncapped, intensity setting. `tasks.md` (T001–T094) written. Builder
  instructions: `ops/builder-prompt.md`. Next: builder session implements Phases 1–4
  (v0.1.0) overnight, progress in `ops/build-log.md`.

## Owner context (relevant to product decisions)
- Lost weight before with regular training + organized eating; tends to regain.
- Main struggles: consistency of tracking, snacking/cravings, motivation, basic habits,
  mindless eating.
- Will uninstall/reinstall often during development → data safety is critical.
- Communication: speaks Hebrew; **always ask him questions as multiple-choice**
  (AskUserQuestion), never as open text lists.
- Has Claude Max ($100). Wants Claude messages accurate, timely, well-structured, concise.
