# Tasks: Phase 12 — Full QA & Hardening (001-mvp-core) → v0.7.x "stable"

Runs **after Phase 11 (Polish)** in `tasks.md`, before any work on `002-design-refresh`.
Method: [`docs/qa-strategy.md`](../../docs/qa-strategy.md) · Cases:
[`qa-flows.md`](./qa-flows.md) · Risks: [`docs/risks.md`](../../docs/risks.md).
Every task uses skill **`kalil-qa`** (plus `kalil-task` for code changes).

- [x] T102 QA infrastructure: `FakeClock`, `FakeAiProvider` (scripted incl. 429/malformed/
  notFood), `FakeGitHub` server, `FakeHealthConnect`, `FakeAlarmScheduler`; flow-test base
  class; test naming `F##_<shape><n>_<what>` — `android/app/src/test/kotlin/app/kalil/qa/`
  — `FakeAiProvider` **retired by D-52 (T354)**: no AI provider in the app
- [x] T103 Persona fixtures generator (new user, steady 30 days, messy logger, fasting
  16:8, traveller, goal→maintenance), deterministic seed — `android/app/src/test/resources/fixtures/personas/`
- [x] T104 `ops/qa/coverage.md` matrix (F01–F13 × G/B/M/E/I/R) generated or maintained;
  mark existing tests that already cover cases
- [x] T105 Automate all `[A]` cases for F01–F03 (onboarding, restore, backup)
- [x] T106 Automate all `[A]` cases for F04–F05 (logging, photo/AI) — photo/AI part
  **retired by D-52**; F05 now covers the Claude share/clipboard import (T356)
- [x] T107 Automate all `[A]` cases for F06–F07 (reminders, Claude companion)
- [x] T108 Automate all `[A]` cases for F08–F11 (weight/target, fasting, workouts, coach)
- [x] T109 Automate all `[A]` cases for F12–F13 (settings/i18n/secrets grep, update &
  versionCode ordering)
- [x] T110 Preventive controls from `docs/risks.md` not yet implemented: token-expiry
  reminder (R02), AI error-rate counter (R03), reminder self-check (R04), startup
  integrity check (R05), backup-age banner (R06), photo retention + storage meter (R07),
  last-Claude-review warning (R10), log redaction + grep test (R12), APK size CI check (R16)
  — the AI error-rate counter (R03) is **retired by D-52** (no in-app AI)
- [x] T111 Device manual scripts for every `[D]` case → `ops/manual-tests.md` › "QA pass"
  (numbered by flow ID, ≤ 60 min total, grouped to minimise phone setup changes)
- [x] T112 Exploratory sessions (4 charters from qa-strategy §7) — run what is possible in
  emulator/Robolectric, write findings + new test ideas in the QA report
- [x] T113 Full regression run: all levels + screenshots (light/dark × en/he × 100/200%);
  fix every S1/S2 with regression tests (`ops/qa/bugs.md`)
- [x] T114 QA report `ops/qa/report-v0.7.x.md`: coverage %, bugs by severity, risks
  status, known S3/S4, owner test script link, recommendation (ship / don't ship)
- [x] T115 Release `v0.7.x` stable candidate via `kalil-release` (merge after green CI,
  owner tags after his QA pass). Update `docs/roadmap.md` status → 001 DONE.

✅ **Checkpoint Phase 12 (stable gate)**: coverage matrix 100% of listed cases (automated
or scripted), zero open S1/S2, risks R01–R19 each have prevention + detection in place or
an owner-approved exception. Only then may `002-design-refresh` start.
