---
name: kalil-qa
description: Run Kalil QA the professional way — test each user flow in seven shapes (good, bad, mixed, edge, interruption, recovery, first-time) plus i18n/a11y/theme/performance passes, track coverage, file bugs with regression tests, and write a QA report. Use for Phase 12 tasks, at every release checkpoint, and after any bug fix.
---

# Kalil QA

Sources of truth: `docs/qa-strategy.md` (method, severity, gates), `specs/001-mvp-core/qa-flows.md`
(case catalog F01–F13), `docs/risks.md` (prevention), `ops/qa/` (coverage, bugs, reports).

## For each flow under test
1. Read the flow's cases in `qa-flows.md` and the spec scenarios/FRs it cites.
2. **Design before coding**: list the seven shapes for the flow — Good, Bad, Mixed, Edge,
   Interruption, Recovery, **First-time** (would a non-technical Hebrew user know what to do on
   every screen? errors name field + fix; hand-offs explain → deep link → confirm; Easy Mode P1–P7).
   Input realism: real touches, numeric fields typed one character at a time, permissions denied
   twice. If the catalog misses an obvious case, add it (new ID, never
   renumber) and note it in the report.
3. **Automate `[A]` cases** at the lowest level that proves the behavior:
   `:core` unit → Robolectric integration → Compose flow test. Use the shared fakes
   (`FakeClock`, `FakeAiProvider`, `FakeGitHub`, `FakeHealthConnect`,
   `FakeAlarmScheduler`) and persona fixtures — never real network, never real owner data.
   Name tests `F05_B2_quota429KeepsEntryPending` so coverage is greppable.
4. **Assert outcomes, not implementation**: what the owner sees (text, numbers, state),
   what is stored (DB rows, backup file), what is sent (files in FakeGitHub), what is
   scheduled (alarms). For bad flows assert *safety*: nothing lost, nothing half-written,
   a kind message, a way forward.
5. **Cross-cutting passes** on the flow's screens: en + he (RTL, numbers LTR), light + dark,
   200% font, TalkBack labels present, reduce-motion, no jank budget violations.
6. **`[D]` cases** → add numbered, copy-pasteable steps to `ops/manual-tests.md` › QA pass,
   with the expected result for each step.
7. Update `ops/qa/coverage.md` (flow × shape → test names / script steps / status).

## When a test fails
- Reproduce with the smallest test; classify S1–S4 (data safety = S1).
- File in `ops/qa/bugs.md` (template in qa-strategy §5), fix via `kalil-task`, keep the
  failing test as the regression test, mark the bug fixed + verified.
- Never weaken an assertion to make it pass; if the spec is wrong, log it in
  `ops/questions.md` and follow the spec.

## Report (end of a QA pass)
Write `ops/qa/report-<version>.md`: scope, coverage % per flow and shape, bugs by severity
(open/fixed), risks R01–R19 status, exploratory findings, known issues for the changelog,
and a clear **ship / don't ship** recommendation against the release gate.
