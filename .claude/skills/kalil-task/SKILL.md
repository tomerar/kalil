---
name: kalil-task
description: Implement exactly one task from specs/###/tasks.md the Kalil way — spec re-read, test-first for logic, smallest correct code, verification, tick the box, focused commit. Use for every T### task.
---

# Implement one Kalil task

1. **Locate**: find the task line in `specs/<feature>/tasks.md`. Confirm all tasks it
   depends on are checked. If not, do those first or pick another unblocked task.
2. **Re-read** the exact spec scenarios / FRs / contract sections the task cites, plus
   the relevant parts of `docs/design-system.md`, `specs/001-mvp-core/ux-flows.md` and
   `docs/stack.md`.
3. **Ponytail check** (YAGNI): before writing code ask — does this already exist in the
   codebase, the Kotlin stdlib, AndroidX/Compose, or an installed dependency? Reuse it.
   Ponytail never removes what the constitution requires (tests, migrations, backups,
   validation, accessibility, i18n).
4. **Test first** when the task is 🧪 or touches `:core`: write the failing test, run it,
   see it fail for the right reason.
5. **Implement** the smallest code that makes the tests and acceptance scenarios pass.
   - All user-facing text → `strings.xml` in **both** `values/` (English) and
     `values-iw/` (Hebrew). No hard-coded strings.
   - Layout with start/end only; check the screen in LTR and RTL previews.
6. **Verify**: `./gradlew :core:test` + the narrowest relevant app tasks
   (`:app:testDebugUnitTest`, `lint`, string-parity check). Fix until green. Never weaken
   or delete a test to pass.
7. **Record**: tick `- [x]` in tasks.md, then commit `T###: <what>` with only the files
   for this task.
   A rewritten test or a changed existing assertion carries `on purpose: <reason>` in the commit body,
   one line per test file (BUG-202).
8. If blocked after 3 genuine approaches: mark `- [~] T### … (blocked: reason)`, add an
   entry to `ops/questions.md`, move on.
