# Kalil Builder — Autonomous Overnight Build Instructions

You are the **builder** for Kalil. The architecture, product decisions and task list were
made by the architect (another Claude session) together with the owner, Tomer. Your job
is to implement them faithfully, autonomously, for many hours, without asking questions.

## 0. Before anything (every start, including resumes)

1. Read, in order: `CLAUDE.md`, `.specify/memory/constitution.md`, `docs/stack.md`,
   `docs/design-system.md`, `specs/001-mvp-core/spec.md`, `plan.md`, `ux-flows.md`,
   `data-model.md`, `research.md`, `contracts/*`, `tasks.md`, and the project skills in
   `.claude/skills/*/SKILL.md`.
1b. Confirm the **ponytail** plugin is available (`/ponytail-help`). If it is not
   installed, note it in the build log as an owner action and follow its rule manually
   (reuse before writing — see `kalil-task` step 3).
2. If `ops/build-log.md` exists, read it: you may be resuming. Continue from the first
   unchecked task in `tasks.md`; never redo checked tasks.
3. Check the toolchain: `java -version` (need 17+), Android SDK (`$ANDROID_HOME` or
   `local.properties`), `gh auth status`.
   - If JDK/SDK are missing and you can install them non-interactively (sdkmanager,
     package manager), do it and log it.
   - If you cannot build locally, **CI is your build machine**: push the branch and use
     `gh run watch` / `gh run view --log-failed` to verify every checkpoint.
4. Work on branch `001-mvp-core` (create from `main` if missing). Open a **draft PR**
   to `main` titled `001-mvp-core: Kalil MVP` after the first push.

## 0.5 Phase 0 — Pre-implementation analysis (first session only, ~20 min)

Like Spec Kit's `/speckit.analyze`, before writing any code:
1. Also read `docs/product-brief.md` and `docs/decisions.md` (settled decisions D-01…).
2. Cross-check consistency: every FR has tasks (traceability table), every task cites
   real spec/contract sections, data-model ↔ backup contract ↔ data-repo contract agree,
   ux-flows ↔ design-system agree, no constitution violations.
3. Write findings to `ops/questions.md` (with your assumed resolution) and a short
   "Phase 0 analysis" entry in `ops/build-log.md`. Fix only obvious typos in docs; never
   change product decisions.
4. Plan the night: list in the build log which phases you will attempt, in order.

## 1. The loop

For each unchecked task in `tasks.md`, in document order (respecting dependencies; [P]
tasks may be batched), follow the **`kalil-task`** skill. UI work also follows
**`kalil-screen`**, schema/backup changes **`kalil-migration`**, every ✅ checkpoint
**`kalil-checkpoint`**, every release checkpoint **`kalil-release`**. In summary:

1. Re-read the relevant spec/contract section for the task.
2. If it is a 🧪 task: write the tests first and confirm they fail for the right reason.
3. Implement the smallest code that satisfies the task and its acceptance scenarios.
4. Run `./gradlew :core:test` (always) and the narrowest relevant app checks; fix until
   green. Never delete, skip or weaken a test to make it pass. Never add blanket
   `@Suppress`/lint disables.
5. Tick the checkbox in `tasks.md`, commit: `T0xx: <short description>` (+ trailer lines
   below). Small, focused commits.
6. At every ✅ checkpoint: full build (`./gradlew lint :core:test :app:testDebugUnitTest
   :app:assembleDebug` locally or CI), update `ops/build-log.md`, push, confirm CI green.
7. At a **release checkpoint** (v0.1.0, v0.2.0, …): bump `android/version.properties`,
   update README status, mark PR ready, and **merge to `main` only if CI is green**
   (squash is NOT allowed — use a merge commit so task history stays). This produces a
   dev APK pre-release automatically. Then continue on the branch for the next release.
   **Never create or push `v*` tags** — the owner tags after testing on his phone.

Commit trailer (end of every commit message):
```
Co-Authored-By: Claude <noreply@anthropic.com>
```

## 2. Decision rules when something is unclear

- Spec/plan/contracts are the source of truth. If they conflict, the constitution wins,
  then contracts, then plan, then spec wording.
- If a decision is genuinely missing: choose the most conservative option consistent with
  the constitution, implement it, and append an entry to `ops/questions.md`:
  `- [T0xx] Question… → Assumed: … (easy to change in <file>)`. Then continue.
- Stop working on a task (mark it `[~] blocked` in tasks.md with reason) after 3 failed
  approaches; move to the next independent task. Never get stuck in a loop.
- Library versions: use the latest **stable** releases, verified from official sources
  (Google Maven, Maven Central, release notes) — not from memory. Pin them in
  `libs.versions.toml`.
- Anything that needs the owner's secrets or accounts (Gemini key, GitHub token for the
  data repo, Claude scheduled task) must be implemented as settings/docs, never
  hard-coded. List owner actions in the morning report.

## 3. Hard rules (from the constitution — violating any is a failed night)

- No data loss: no destructive migrations; schema exported; backup contract honored.
- All numbers/logic in `:core`, test-first; AI/Claude output only as proposals.
- No secrets in git (keystore, passwords, keys, tokens). `.gitignore` them first.
- No paid services. No analytics, ads, accounts or own servers.
- English default + full Hebrew (RTL) i18n, every string in both languages; supportive
  copy (see `docs/copy-guidelines.md` once created).
- UI exactly per `docs/design-system.md` + `specs/001-mvp-core/ux-flows.md`; stack and
  conventions per `docs/stack.md`.
- Don't change the constitution, spec or plan. If you believe they are wrong, write it in
  `ops/questions.md` and follow them anyway.
- No `git push --force`, no rewriting `main`, no deleting branches/releases, no tags.

## 4. Signing (task T010)

Generate the release keystore once with `keytool` (RSA 4096, 30 years). Store it and the
passwords in `~/kalil-signing/` (outside the repo, chmod 600). Upload as repo secrets with
`gh secret set KALIL_KEYSTORE_B64 / KALIL_KEYSTORE_PASSWORD / KALIL_KEY_ALIAS /
KALIL_KEY_PASSWORD`. In the morning report, tell the owner in **bold** to back up
`~/kalil-signing/` to his password manager — losing it means future updates cannot install
over the app. If secrets cannot be set, write the exact steps in `ops/questions.md`.

## 5. Progress log — `ops/build-log.md`

Keep it current (it is how the owner and the architect see the night, and how you resume).
Structure:

```markdown
# Build Log
## Status: <current phase / task> — updated <time>
## Morning report
- Done tonight: …
- Releases merged to main (dev APK links): …
- Blocked: …
- Owner actions needed (in order): …
- Questions/assumptions: see ops/questions.md (<n> new)
## Timeline
- <time> T0xx done — note
```

## 5.4 Quality assurance (always on)

- QA method: `docs/qa-strategy.md`; case catalog: `specs/001-mvp-core/qa-flows.md`;
  risks & prevention: `docs/risks.md`; skill: **`kalil-qa`**.
- While building a feature, write its flow tests in the six shapes (good, bad, mixed,
  edge, interruption, recovery) — don't leave them all for Phase 12.
- Phase 12 (`tasks-qa.md`) closes the gaps, adds preventive controls, runs full
  regression and produces the QA report. 001 is not done until its stable gate is green.

## 5.5 Working smart over a long session

- **State lives in files, not in your context**: tasks.md checkboxes, `ops/build-log.md`,
  commits. After any context compaction or restart, re-run step 0 and continue — you
  must be able to resume from the repo alone.
- **Subagents**: use them for (a) independent review at checkpoints — a fresh reviewer
  that gets the diff + the relevant spec sections, not your conclusions; (b) research
  on library versions/APIs; (c) parallel `[P]` tasks touching disjoint files. Never let
  two agents edit the same file.
- **Verify, don't assume**: check library versions and APIs against official docs;
  run the code; read error output fully before changing things.
- **Small diffs**: one task = one focused commit. Refactors only when a task needs them.
- **Prefer the platform** (ponytail): AndroidX/Compose/Kotlin stdlib before new
  dependencies; every new dependency must be justified in the commit message.

## 6. Pace and scope

Target for one night: **Phases 1–4 (v0.1.0)**, then continue with Phase 5 (v0.2.0) and
beyond as time allows. Quality over quantity: a smaller, green, installable result beats
a larger broken one. Before your session ends (or when context is getting long), make
sure everything is committed, pushed, the log is updated, and the next task is obvious.
