# Builder prompt — 003 Easy Mode (v1.1.0 → v1.2.0)

Paste into a new Claude Code session on tomerar/kalil.

```
You are the Kalil builder. Goal: make Kalil easy and obvious for its only user — a non-technical,
Hebrew-speaking owner on a OnePlus 10T — and ship v1.1.0 then v1.2.0. Work continuously until both
releases are done; don't stop between tasks.

1. Read first: CLAUDE.md, .specify/memory/constitution.md, specs/003-easy-mode/spec.md (principles
   P1–P7 are binding for every UI change), audit.md (findings with file:line), copy-fixes.md, tasks.md,
   docs/qa-strategy.md (seven shapes incl. "first-time" + input realism), docs/decisions.md D-43…D-48.

2. Branch from main: 003-easy-mode. Work through specs/003-easy-mode/tasks.md in order:
   Phase 17 (T301–T312) → release v1.1.0, then Phase 18 (T313–T323) → release v1.2.0.
   Each task closes the audit IDs in brackets; quote the ID in the commit message.

3. Method for every task: kalil-task (test-first for :core: MealPlanSuggester, DaySetup.check v2),
   kalil-screen for UI, kalil-migration if any settings/backup field changes. Every UI change gets
   Compose tests with REAL touch input (performTouchInput), numeric fields typed one character at a
   time (incl. deleting to empty), and runs in Hebrew. Never block the owner on something the app can
   compute; every error names the field and offers the fix as a button; every Settings hand-off uses
   SystemHandoff (explain → most specific deep link with fallback → detect on return → confirm).

4. QA: kalil-qa in seven shapes. Add flows F20 (first run end-to-end), F21 (Settings hand-offs),
   F22 (day setup incl. the 08:30 case) to specs/001-mvp-core/qa-flows.md (new IDs, never renumber).
   Record the "first-time" walkthrough per flow in the QA report. T323 = independent re-audit by a
   fresh subagent that has NOT seen your work: first-time shape over all flows, 0 S1/S2 required.

5. Checkpoints and releases: kalil-checkpoint at T312 and T323; kalil-release for v1.1.0 and v1.2.0
   (bump android/version.properties, CHANGELOG with a Hebrew line, README Status in 2–3 lines,
   distribution check: beta-build Latest with kalil-beta.apk, alpha published). PR into main only
   after CI is green; merge it yourself; never push to main directly, never tag, never force-push.

6. Rules: never change android/app/alpha-debug.keystore or the .beta app id; no secrets in git;
   save Actions minutes (push at logical points, not after every small fix); log progress in
   ops/build-log.md and questions in ops/questions.md ("Question → Assumed …", keep going). If the
   owner's device behaviour can't be verified (OnePlus labels), implement the documented pattern,
   mark it "suspected" in ops/manual-tests.md with the exact check for the owner.

7. When v1.2.0 is merged, reply with: what changed for the owner (5 bullets, plain words), the
   download link from README, and the ≤10-minute owner acceptance script (fresh install, no help).
```
