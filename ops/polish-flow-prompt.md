# Builder prompt — v1.4.2: polish + a shorter Claude loop

Paste after v1.4.1 is merged (done: PR #21, beta 1.4.1.105). One continuous run, no questions.

```
Pull main. v1.4.1 is merged. Next is ONE release, v1.4.2, specified in specs/005-polish-flow/.
Run the whole plan without stopping and without asking me anything. Log every assumption in ops/questions.md.
If a task cannot be verified without my phone, finish everything you can test, write the manual protocol, and go on.

READ FIRST
- CLAUDE.md (incl. the 005 lines), .specify/memory/constitution.md
- docs/decisions.md D-01…D-64. New: D-61 scope, D-62 mixed-script copy rule, D-63 local loop measurement,
  D-64 photo handoff is an experiment, OFF by default. D-58: schema 3 is FROZEN.
- specs/005-polish-flow/: spec.md (goal, action budgets, US-P1…P7, FR-P01…P10, SC-P1…P5), research.md,
  gaps.md (G-01…G-11 with file:line evidence, and the "checked and not defects" list), tasks.md (T470–T482),
  qa-flows.md (F30–F32).
- docs/design-system.md Part A incl. new §N (P11), docs/risks.md R32–R34, ops/local-release.md.
- Every file in docs/reviews/ (drift reports and reviews added by the architect).

STEP 0 — EGM BEFORE CODE
Run /egm:egm-review on specs/005-polish-flow/spec.md + tasks.md (fresh-context Goldfish). Apply every finding as an
"## Amendments" block in tasks.md (and spec.md where needed); the amendments are binding. Verify the code claims in
gaps.md against main (file:line) and correct any that are wrong before building. Do not skip this step.

RULES
- Branch from main; one PR into main. Never write code that is not traced to a task in tasks.md.
- Schema 3 stays frozen: no Migration, no column, FROZEN_V3_SHA256 green, new DataStore keys device-only and never in
  PortableSettings, backup goldens byte-identical.
- Pure logic in :core, test-first. Regression-first: every fix has a test that fails on 1.4.1 first; log test name,
  the red line and the green line in ops/build-log.md.
- Use kalil-task for every task, kalil-screen for UI, kalil-qa at the end. i18n he/en, 200 % font, TalkBack labels.
- Supportive, plain copy. No new network calls. Photos leave the phone only on the user's tap on "שלח ל-Claude".
- Do NOT touch the alpha debug key (D-43). No secrets in the repo.

ORDER
T470 spike (ClaudeHandoff + flag, default OFF, tests, M-HANDOFF protocol) → T471 photo take/pick + 24 h cleanup →
T472 Snap states → T473 loop stats + craving_open counter → T475 the two bidi fixes → T476 CopyLint + full sweep →
T478 rings/streak words → T479 Progress "More" + card copy → T477 Add-food hub (write the before/after tap table first) →
T474 direct-share target (optional; skip and log if unreliable) → T480 docs (README How-to-log, install guide,
skill README, risks, design-system) → T481 QA F30–F32 in the seven shapes → T482 release.

QUALITY GATE (kalil-checkpoint)
- Full build, all tests, lint, detekt, screenshots, CopyLint, i18n (he/en) and accessibility checks green, fresh with
  --rerun-tasks. 1.4.1 regression suite and F28 stay green.
- Re-read every Hebrew screenshot of the touched screens (setup dialog, Today header, Add-food hub, Progress) and write
  down in the build log what you checked for mixed-script text (P11).
- Run one fresh-context review (EGM or state-machine re-review) AFTER the last fix round; fix findings; re-run the gate.
- /egm:egm-drift-report (docs vs code) and /ponytail-review.
- Kill stale Java/Gradle processes first. Bump to 1.4.2, CHANGELOG, README status and Latest link, ops/build-log.md.
  Local release per ops/local-release.md (D-50); publish the APK on the `downloads` branch.

FINAL REPORT
What changed; test counts; the measured action count with handoff OFF (T473 on the test harness where possible);
what is unverified on a real phone (the four unknowns in research.md §Unverified); the owner's actions:
run M-HANDOFF, answer the unknowns in ops/questions.md, decide whether the handoff may default to ON in 1.4.3.
```
