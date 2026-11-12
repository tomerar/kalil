# Builder prompt — v1.4.2: polish + a shorter Claude loop

Paste after v1.4.1 is merged (done: PR #21, beta 1.4.1.105). One continuous run, no questions.
The prompt argues its case on purpose: the builder should know *why* each item exists, check the evidence, and push back
with proof where the architect is wrong.

```
Pull main. v1.4.1 is merged. Next is ONE release, v1.4.2, specified in specs/005-polish-flow/. Run the whole plan
without stopping and without asking me anything; log every assumption in ops/questions.md. If something can only be
verified on my phone, finish everything you can test, write the manual protocol, and go on.

WHY THIS RELEASE (read this first)
I want to lose weight, and my main enemy is consistency: I log food by photo through Claude, and that loop is the thing
I repeat several times a day. Today a meal costs about 9–10 actions (my estimate, not measured), and half of them happen
in the Claude app where Kalil cannot help. 1.4.1 also shipped two visibly broken Hebrew strings on the very screen that
sets up the shortcut. 1.4.2 does three things: (1) take overhead out of the loop and MEASURE it, (2) make Hebrew text
correct and keep it correct with a lint, (3) polish three screens a first-time user finds confusing. Nothing else.

LOOK AT THE EVIDENCE BEFORE YOU PLAN (open the PNGs with Read)
- specs/005-polish-flow/evidence/g01-g02-setup-bidi.png   — 1.4.1 setup screen: mirrored quotes around "Kalil" and
  "ה-skill kalil-meal" reading backwards. This shipped although the screenshot test existed. Nobody read it for mixed script.
- .../g04-claude-steps-text.png — the three-step guide: the whole loop spelled out in words, every step an action I do per meal.
- .../g06-today-header.png       — a ring, a snowflake, a flame and "12" with no words.
- .../g07-add-food-hub.png       — five capture buttons that repeat the "+" sheet; the real content is below the fold.
- .../g08-g09-progress.png       — cards that wrap to 3–4 lines; two plain-text links nobody recognises as buttons.
Then read specs/005-polish-flow/gaps.md (G-01…G-11 with file:line), spec.md (goal, action budgets, FR-P01…P10),
tasks.md (T470–T482 + "Rationale and examples": a before → after and a test sketch for every task), qa-flows.md (F30–F32),
research.md (what the leading apps count, what Android lets us send, what is unverified), D-61…D-64, design-system §N (P11),
risks R32–R34. Also read every file in docs/reviews/.

WHERE THE ARCHITECT HAS ALREADY BEEN WRONG (so check, don't trust)
- I first called the "+" button covering a card a bug. It is not: the list has bottom padding 112dp. Withdrawn.
- I first proposed a new craving button. One exists ("בא לי לנשנש", two taps). Replaced by a counter (T473).
- Counts were corrected after checking the code (22 lines with „…“, five hub buttons, not seven).
STEP 0 is therefore a real check: run /egm:egm-review on spec.md + tasks.md (fresh-context Goldfish) AND verify every
file:line and claim in gaps.md against main. Put corrections and review findings in an "## Amendments" block at the end of
tasks.md; amendments are binding. If you can prove a task is wrong, redesign it with evidence — don't silently skip it.

WHY THE ORDER
T470 spike first: it is the part nobody knows works (does Claude's receiver open a NEW chat with the image AND the text?).
It ships OFF (D-64) and the 1.4.1 route stays one tap away, so a failure costs me nothing; if it works, I save ~4 actions
per meal. Then T471–T473 (photo, states, measurement), T475–T476 (bidi: fix two strings, then the lint that finds the
rest), T478–T479 (small UI), T477 last among UI because it touches the most tap budgets, T474 optional, then docs, QA, release.

WHY THE RULES
- Schema 3 stays FROZEN (D-58): no Migration, no column, FROZEN_V3_SHA256 green, new DataStore keys device-only and never in
  PortableSettings, backup goldens byte-identical. A data-loss bug would cost far more than this release gives.
- Regression-first: every fix has a test that FAILS on 1.4.1 first. Log the test name, the red line and the green line in
  ops/build-log.md. This is what made 1.4.0 stable; do it again.
- P11 (design-system §N): any Hebrew string with a Latin word, a unit or quotes is checked by CopyLint AND by reading its
  screenshot. For the touched screens, write down in the build log what you checked (word order, side of the quotes).
- Pure logic in :core, test-first. kalil-task for every task, kalil-screen for UI, kalil-qa at the end. he/en, 200 % font,
  TalkBack labels. Supportive plain copy. No new network calls. A photo leaves the phone ONLY on my tap on "שלח ל-Claude",
  lives in cache only and is swept after 24 h.
- One task = one commit with the task id. No code that is not traced to a task. Do NOT touch the alpha debug key (D-43).
  No secrets in the repo.

ORDER
T470 → T471 → T472 → T473 → T475 → T476 → T478 → T479 → T477 → T474 (optional; skip and log if unreliable) → T480 → T481 → T482.

QUALITY GATE (kalil-checkpoint)
- Full build, all tests, lint, detekt, screenshots, CopyLint, i18n (he/en), accessibility — fresh, --rerun-tasks. The 1.4.1
  regression suite and F28 stay green.
- Re-read every Hebrew screenshot of the touched screens (setup dialog, Today header, Add-food hub, Progress).
- One fresh-context review (EGM or state-machine re-review) AFTER the last fix round; fix findings; re-run the gate.
- /egm:egm-drift-report (docs vs code), /ponytail-review. Kill stale Java/Gradle processes first.
- Bump to 1.4.2, CHANGELOG, README status + Latest link (README "How to log food" must match D-60), ops/build-log.md.
  Local release per ops/local-release.md (D-50); publish the APK on the `downloads` branch.

DONE MEANS
SC-P1…SC-P5 in spec.md. In particular: CopyLint 0 findings; schema untouched; handoff OFF = exactly 1.4.1; a measured
action count and time for the loop (T473) reported for handoff OFF (harness) and ready to be filled for ON on my phone.

FINAL REPORT
What changed; test counts; the measured numbers; every claim in gaps.md you corrected; what is unverified on a real phone
(the four unknowns in research.md §Unverified); my actions: run M-HANDOFF, answer the unknowns in ops/questions.md, decide
whether the handoff may default to ON in 1.4.3.
```
