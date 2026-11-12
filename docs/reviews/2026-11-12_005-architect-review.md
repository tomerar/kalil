# 005 architect self-review, 2026-11-12

Scope: everything committed for 005 in 4d71117 and ce3a237 (spec package, evidence, decisions D-61…D-64, design-system §N,
risks R32–R34, roadmap, CLAUDE.md, builder prompt). Method: every factual claim re-checked against `main` @ cd59008
(code, strings, existing tests) and the screenshots zoomed to native resolution. Severity as in QA: S1 wrong and would
cause harm if built · S2 wrong or missing, would mislead the builder · S3 polish.

**Verdict before fixes: FAIL** (2 S1, 6 S2, 5 S3). All fixed in the commit that adds this file.

| ID | Sev | Finding | Evidence | Fix |
|---|---|---|---|---|
| AR-01 | S1 | **The "Hebrew bidi bugs" do not exist.** Zoomed, `„Kalil“` renders as the project convention dictates, and "ה-skill kalil-meal" renders like every other "ב-Claude" in the app (Hebrew prefix before a Latin word, correct per the Unicode bidi algorithm). "Claude עוד לא מותקן בטלפון." also renders correctly. G-01 and G-03 were wrong; G-02 is a jargon problem, not a direction problem. | Zoomed crops of `claude_project_setup_light_he` and `claude_steps_light_he`; Unicode bidi rules for neutrals between R and L | G-01/G-03 withdrawn; G-02 re-filed as jargon (S3); evidence image replaced (`g02-setup-jargon.png`) |
| AR-02 | S1 | **P11 / D-62 contradicted an approved principle.** Easy Mode **P7** (design-system §L, D-47) says "Hebrew quotes „…“; enforced by `CopyLintTest`", and `CopyLintTest` already exists. Building T476 as written would have rewritten 22 correct strings and broken an existing test and principle. | `docs/design-system.md:160`; `android/app/src/test/kotlin/app/kalil/i18n/CopyLintTest.kt:25,49` | P11 and §N removed; D-62 rewritten (no new rule, P7 stands); T476 withdrawn; T475 = extend the existing `CopyLintTest` |
| AR-03 | S2 | **T473 promised something Kalil cannot measure.** Kalil cannot count taps or see when an answer appears inside the Claude app. | Android app sandbox; no API | Kalil measures time and its own taps; Claude-side actions are counted by the owner in `M-LOOP`; event `answer_seen` → `answer_imported` |
| AR-04 | S2 | **Hub declutter ignored a recorded decision.** The Add-food hub's capture buttons are the "all the ways to log" screen for the craving sheet (re-audit C-08), so moving barcode/manual behind "עוד" would cost a tap on that path. | `TodayScreen.kt:437-441` (C-08 comment) | T477 reduced to the empty favorites block; R34 removed; FR-P08 rewritten |
| AR-05 | S2 | **Hebrew examples used "Kalil".** `CopyLintTest` forbids the Latin brand in Hebrew (P7: "קליל" everywhere). | `CopyLintTest.kt` forbidden list | Hebrew examples say "לקליל" |
| AR-06 | S2 | **Proposed copy was wrong for the data.** "עוד שבועיים של שקילות" is shown whenever there is *less* than two weeks of data, so "two more weeks" is false after day 1. | `ProgressScreen.kt:511` | "אחרי שבועיים של שקילות" |
| AR-07 | S2 | **Roadmap row mis-stated history.** 1.3 (Claude meal import) was 003 Phase 20 (D-52), not 004; 003's row still said "Approved, next". | `CLAUDE.md` current state 2026-11-09 | Rows corrected |
| AR-08 | S2 | **The freeze explanation was invented.** The real rule: one missed day per 7 days is bridged. | `core/.../today/TodayHeader.kt:31-32` | Copy example follows the rule |
| AR-09 | S3 | The action-budget table said "≈ 7–8" for handoff ON; counting the steps gives 8. | spec table | "≈ 8" |
| AR-10 | S3 | No plan.md, unlike the Spec Kit layout in CLAUDE.md. 004 also folded the plan into tasks + amendments. | `specs/004-logging-power/` | Stated in the spec header |
| AR-11 | S3 | The prompt's evidence list and "where the architect was wrong" section did not include AR-01…AR-08. | `ops/polish-flow-prompt.md` | Updated |
| AR-12 | S3 | CLAUDE.md and the roadmap still advertised "P11 (mixed-script text)" and "Hebrew bidi fixes + lint". | — | Updated |
| AR-13 | S3 | A builder reading the rationale blocks could take the code sketches as binding. | tasks.md | Kept the "illustrations, not code to paste" line and added "the code wins" to each sketch caption |

## What survived the review unchanged
- The photo handoff idea, its risks and its OFF default (D-64), the fallbacks and the privacy rules (R32, R33).
- Measuring the loop on the device (D-63), now scoped to what Kalil can see.
- The craving flow exists and is counted, not rebuilt (verified: snack sheet, `CravingTimer`, craving chip in the afternoon/evening, check-in reasons).
- G-06 (Today header without words), G-08/G-09 (Progress), G-10 (README) — confirmed on the screenshots and in the code.

## Lesson for the next spec
Read Hebrew screenshots at native resolution and check a "bug" against the project's own principles and tests before
calling it one. A Hebrew prefix before a Latin word ("ב-Claude" drawn as "Claude-ב") is correct, not a defect.
