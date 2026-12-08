---
name: kalil-checkpoint
description: Run the Kalil quality gate at every ✅ checkpoint in tasks.md — full build, all tests, lint, screenshot and i18n checks, ponytail review, build log update, push and CI confirmation.
---

# Kalil checkpoint gate

Run all steps; the checkpoint passes only if every step is green.

1. `git status` clean except intended changes; all tasks of the phase ticked or marked
   blocked with a reason.
2. Full build from `android/`:
   `./gradlew ktlintCheck detekt lint :core:test :app:testDebugUnitTest :app:assembleDebug`
   (plus screenshot tests once they exist: light/dark × LTR(en)/RTL(he) × 100%/200% font),
   then `./gradlew -p buildSrc test` — buildSrc is its own build (the bundled Claude-instructions
   generator and its golden test); `:buildSrc:test` is not a task of the main build.
3. **i18n gate**: string-parity test passes (every key in `values/` exists in `values-iw/`
   and vice versa, same placeholders); no hard-coded UI strings (lint `HardcodedText`,
   detekt rule); pseudo-locale (`en-XA`, `ar-XB`) debug build renders without clipping.
4. **Data-safety gate** (from Phase 3 on): backup round-trip + fixture restore tests pass;
   if the Room schema changed, a Migration + migration test exist and the schema JSON is
   committed.
5. **Ponytail review**: run `/ponytail-review` on the phase diff (if the plugin is
   installed). Apply only simplifications that keep constitution requirements; note
   the result in the build log.
5b. **Independent review**: spawn a fresh reviewer subagent with only the phase diff
   (`git diff <phase-start>..HEAD`), the phase's spec scenarios/FRs, the relevant
   contracts, `docs/design-system.md` (for UI) and the constitution. Ask it to find
   correctness bugs, spec mismatches, data-loss risks, i18n/RTL and accessibility gaps.
   Fix confirmed findings; log the rest with reasons.
5c. **Flow QA** (skill `kalil-qa`): for every flow in `specs/001-mvp-core/qa-flows.md`
   touched by this phase, make sure its good/bad/mixed/edge/interruption/recovery cases
   are covered (automated or scripted) and green; update `ops/qa/coverage.md`.
5d. **Risk check**: skim `docs/risks.md`; if the phase touches a risk, confirm its
   prevention + detection exist; add any new risk discovered.
5e. **Changed tests say why** (BUG-202): every rewritten test or changed existing assertion carries
   `on purpose: <reason>` in its commit body (per test file, not one line for the whole task). Check with
   `git log <phase-start>..HEAD -- '*Test.kt'`. History is never rewritten: a commit without the line fails the
   checkpoint until its reason is recorded in `ops/qa/bugs.md` (as BUG-202 did for T668/T675).
6. **Constitution re-check**: walk the table in `plan.md` › Constitution Check against
   the new code; note any violation in `ops/questions.md` and fix before continuing.
7. Update `ops/build-log.md` (status, timeline entry, anything the owner must do).
8. Push the feature branch; `gh run watch` until CI finishes; if red, fix and repeat.
