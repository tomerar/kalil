# Tasks: launch readiness (010) → v1.8.1

**Input:** [spec.md](./spec.md) (FR-L01…L56), [qa-flows.md](./qa-flows.md), the review
`docs/reviews/2026-12-03_pre-launch-review.md` (K-ids) and its details folder.
**Before T580:**
- The owner answers NC-1…NC-6 (spec › Clarifications, multiple choice, via AskUserQuestion); the answers are
  recorded with the date.
- **STEP 0:** a Goldfish review of spec + tasks, and re-verify every K-id's file:line on current `main` (the review
  was made at b54662e). Findings go into `## Amendments`, which is binding.

**Rules**
- **Schema 5 stays frozen** (`FROZEN_V5_SHA256` green); no backup format change; the backup goldens are
  byte-identical.
- **Regression-first:** each fix starts with a test that fails on 1.8.0 (red line, then green, logged in
  `ops/build-log.md` under "## v1.8.1 (010)").
- **The red line (D-80):** no code parses, compares or suggests a dose. The medication changes are about *when*, never
  *how much*.
- Never touch `alpha-debug.keystore` (D-43), and never commit or print a release key. The owner creates the key
  (`ops/create-signing-key.sh`) and adds the secrets himself.
- One task = one commit with the id; `[skip ci]` subjects; local gate (D-50).

**Order (most harm first, cheapest first within a tier):**
T580 → T581 → T582 → T583 → T584 → T585 → T586 → T587 → T588 → T589 → T590 → T591 → T592 → T593 → T594 → T595 → T596.

- [ ] **T580 (FR-L01, K-1, NC-1)** Public channel with a private key.
  - Build config: the `release` channel (`app.kalil`) signed by secrets only, as today. Remove every public link to
    `app.kalil.beta`.
  - Write `ops/install-guide.md` § "Moving from beta to Kalil" (backup → install → restore), and test that path with
    a fixture.
  - The owner creates the key and the secrets; the builder verifies with `apksigner` that the cert ≠ the debug cert
    (SC-L1).
- [ ] **T581 (FR-L02, K-3)** One `UPDATE_URL` constant used by `ClaudeMeals` and `SystemIntents.updateKalil`, pointing
  to the public download. Unit test on the constant. Clean up the GitHub releases (REST, with the owner's OK: list
  first, then act).
- [ ] **T582 (FR-L10, K-5)** Generic bundled Claude instructions, the golden updated, and a build test that bans
  owner text. Keep the owner's personal prompt outside the repo (tell him where to paste it).
- [ ] **T583 (FR-L30, K-4)** Don't arm reminders when notifications can't show, plus a 60 s minimum gap; a fake-clock
  test (SC-L3).
- [ ] **T584 (FR-L40, FR-L41, K-2, K-12, NC-4)** Dose times before the day start, and med „אחר כך“ across 04:00.
  `:core` tests first (weekly Thu 01:30, daily 02:00, DST in Asia/Jerusalem and America/New_York).
- [ ] **T585 (FR-L42, FR-L43, K-9, K-16)** "Already took today's dose?" on save; „רשום מנה שלקחתי“ when the history
  is empty; a time choice on the Due line and the extra dose. UI tests in Hebrew, per keystroke.
- [ ] **T586 (FR-L44, K-10)** Schedule timeline in `doseChangesJson` (check 1.8.0 tolerance first: write the test
  that a 1.8.0 parser reads the new JSON); `VisitSummary` uses the plan in force per day.
- [ ] **T587 (FR-L45, FR-L46, K-14, K-15)** Idempotent `taskDone` + notification cancel; the med copy fixes.
- [ ] **T588 (FR-L20, FR-L22, K-7, K-19, NC-2)** The floor setting with a warning, the new default, target ≤ TDEE,
  and the adaptive TDEE window and clamp. `:core` test-first with the review's arithmetic examples (SC-L5).
- [ ] **T589 (FR-L21, K-8, NC-3)** BMI check on the goal (setup + My goal) and the age note.
- [ ] **T590 (FR-L12, K-6)** Private-repo check before sync; fake-server tests for public, private, 404 and 403.
- [ ] **T591 (FR-L11, FR-L50, K-26, K-18, NC-5)** Sync copy, PRIVACY.md, photo upload default for new installs
  (stored only for new installs, so the owner's setting is untouched).
- [ ] **T592 (FR-L31, FR-L32, K-13, K-27)** Clear future "fired at" on time change; detect the disabled medication
  channel.
- [ ] **T593 (FR-L51, FR-L52, K-20, K-28, K-34)** Private crash/DB-copy storage via FileProvider + WAL checkpoint; the
  `MainActivity` internal-action token.
- [ ] **T594 (FR-L53, FR-L54, K-21, K-29…K-32)** Input caps, the scheme allow-list, decimal comma, import size and
  formatVersion guard, backup work off the main thread.
- [ ] **T595 (FR-L03, FR-L55, FR-L56, K-17, K-38, K-39, K-40, K-42, NC-6)** Docs and repo hygiene; the Gemini leftovers;
  the flaky test; the security reporting channel (owner action); the personal-docs decision applied.
- [ ] **T596** Checkpoint + release 1.8.1: full gate twice (SC-L6), QA F53–F57, a fresh-context review after the last
  fix round, the EGM drift report, CHANGELOG (user words only), README, the public APK + SHA, Latest marked.
