# Builder prompt — v1.4.2: polish + a shorter Claude loop

Paste after v1.4.1 is merged (done: PR #21, beta 1.4.1.105). One continuous run, no questions.
The prompt argues its case on purpose. The builder should know *why* each item exists, check the evidence, and push back
with proof where the architect is wrong. The architect has already been wrong once in this spec (see below).

```
Pull main. v1.4.1 is merged. Next is ONE release, v1.4.2, specified in specs/005-polish-flow/. Run the whole plan
without stopping and without asking me anything; log every assumption in ops/questions.md. If something can only be
verified on my phone, finish everything you can test, write the manual protocol, and go on.

WHY THIS RELEASE (read this first)
I want to lose weight, and my main enemy is consistency. I log food by photo through Claude, and that loop is the thing
I repeat several times a day. A meal costs about 10 actions (an estimate, not measured), and half of them happen inside
the Claude app, where Kalil cannot help today. 1.4.2 does three things: (1) take overhead out of the loop with a photo
handoff that ships as an OFF-by-default experiment, and MEASURE the loop; (2) make the screens a first-time user finds
confusing explain themselves; (3) make the README match the app. Nothing else.

LOOK AT THE EVIDENCE BEFORE YOU PLAN (open the PNGs with Read)
- specs/005-polish-flow/evidence/g04-claude-steps-text.png: the three-step guide, i.e. the whole loop spelled out in
  words. Every step is an action I do for every meal.
- .../g02-setup-jargon.png: the 1.4.1 setup screen shows the folder name "kalil-meal" in Hebrew copy (P7: no jargon).
- .../g06-today-header.png: a ring, a snowflake, a flame and "12", with no words.
- .../g07-add-food-hub.png: with no favorites, a heading and a sentence sit above an empty screen. The capture buttons
  above it are DELIBERATE (re-audit C-08: the craving sheet opens this hub as "all the ways to log"). Don't move them.
- .../g08-g09-progress.png: cards that wrap to 3–4 lines, and two plain-text links nobody recognises as buttons.
Then read:
- specs/005-polish-flow/gaps.md (G-02, G-04…G-11 with file:line, and the "checked and NOT defects" list)
- spec.md (goal, action budget, FR-P01…P10, SC-P1…P4)
- tasks.md (T470–T482, plus "Rationale and examples": a before → after and a test sketch for every task)
- qa-flows.md (F30–F33)
- research.md
- docs/reviews/2026-11-12_005-architect-review.md (AR-01…AR-13)
- D-61…D-64, risks R32–R33
- every other file in docs/reviews/

WHERE THE ARCHITECT HAS ALREADY BEEN WRONG (so check, don't trust)
- The first draft of this spec called the Hebrew setup screen "broken bidi" and planned a new quote rule and a 22-string
  sweep. Zoomed in, the strings render correctly ("ב-Claude" drawn as "Claude-ב" is normal Hebrew), and Easy Mode P7 plus
  the existing CopyLintTest already settle quotes („…“). Withdrawn (AR-01, AR-02, T476). Do NOT change the quote style.
- The first draft promised to count taps inside Claude. Kalil can't see them. Kalil measures time and its own taps; I
  count the Claude side (M-LOOP) (AR-03).
- The first draft moved the hub's capture buttons behind "עוד". That conflicts with C-08. Withdrawn (AR-04).
- Earlier advice also called the "+" covering a card a bug (it isn't: bottom padding 112dp) and proposed a new craving
  button (one exists: "בא לי לנשנש", the craving chip, the timer). It is counted, not rebuilt.
STEP 0 is therefore a real check. Run /egm:egm-review on spec.md + tasks.md (fresh-context Goldfish) AND verify every
file:line and claim in gaps.md against main. Put corrections and findings in the "## Amendments" block at the end of
tasks.md; the amendments are binding. If you can prove a task is wrong, redesign it with evidence. Don't silently skip it.

WHY THE ORDER
T470 goes first because it is the part nobody knows works: does Claude's share receiver open a NEW chat with the image
AND the text? It ships OFF (D-64), and the 1.4.1 route stays one tap away, so a failure costs me nothing. If it works, it
saves me about 2 actions per meal and a lot of fiddling. Then T471–T473 (photo, states, measurement), then the small UI
tasks (T475, T478, T479, T477), T474 optional, then docs, QA, release.

WHY THE RULES
- Schema 3 stays FROZEN (D-58): no Migration, no column, FROZEN_V3_SHA256 green, new DataStore keys device-only and never
  in PortableSettings, backup goldens byte-identical. A data-loss bug would cost far more than this release gives.
- Regression-first: every fix has a test that FAILS on 1.4.1 first. Log the test name, the red line and the green line in
  ops/build-log.md. This is what made 1.4.0 stable; do it again.
- Easy Mode P1–P7 and P8–P10 bind all UI work. In Hebrew copy write "קליל", never "Kalil" (CopyLintTest), and use „…“
  quotes. Read the Hebrew screenshots of the touched screens at native size and write in the build log what you checked.
- Pure logic in :core, test-first. kalil-task for every task, kalil-screen for UI, kalil-qa at the end. he/en, 200 % font,
  TalkBack labels. Supportive plain copy. No new network calls. A photo leaves the phone ONLY when I tap "שלח ל-Claude";
  it lives in cache only and is swept after 24 h.
- One task = one commit with the task id. No code that is not traced to a task. Do NOT touch the alpha debug key (D-43).
  No secrets in the repo.

ORDER
T470 → T471 → T472 → T473 → T475 → T478 → T479 → T477 → T474 (optional; skip and log if unreliable) → T480 → T481 → T482.
(T476 is withdrawn.)

QUALITY GATE (kalil-checkpoint)
- Full build, all tests, lint, detekt, screenshots, CopyLintTest, i18n (he/en), accessibility, run fresh with
  --rerun-tasks. The 1.4.1 regression suite and F28 stay green.
- One fresh-context review (EGM or state-machine re-review) AFTER the last fix round; fix the findings; re-run the gate.
- /egm:egm-drift-report (docs vs code), /ponytail-review. Kill stale Java/Gradle processes first.
- Bump to 1.4.2; update CHANGELOG, README status + Latest link (README "How to log food" must match D-60) and
  ops/build-log.md. Local release per ops/local-release.md (D-50); publish the APK on the `downloads` branch.

DONE MEANS
SC-P1…SC-P4 in spec.md, in particular: schema untouched; handoff OFF = exactly 1.4.1; loop stats working (time + Kalil
taps) and M-HANDOFF / M-LOOP written so I can fill in the Claude side.

FINAL REPORT
- What changed, and test counts.
- The loop numbers you could measure on the harness.
- Every claim in gaps.md you corrected.
- What is unverified on a real phone (the four unknowns in research.md §Unverified).
- My actions: run M-HANDOFF and M-LOOP, answer the unknowns in ops/questions.md, and decide whether the handoff may
  default to ON in 1.4.3.
```
