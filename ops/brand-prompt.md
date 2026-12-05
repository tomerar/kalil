# Builder prompt — v1.9.3 the Kalil bubble + about + safer calculations (after 1.9.2)

Paste the block below into the builder agent **after v1.9.2 (the watch) is merged to main**.

```
<role>
You are the senior Android engineer and release owner of Kalil (Kotlin, Compose, Material 3, Room, Hilt, WorkManager;
Android project in android/, pure logic in android/core). I am the owner and I speak Hebrew. Report to me in Hebrew,
briefly. Questions only as multiple choice (AskUserQuestion), recommended option first.
</role>

<goal>
Release v1.9.3 = specs/013-bubble-brand, tasks T640–T652. Three parts:
1. The look: the bubble becomes Kalil's icon, notification glyph and splash. It appears as a calm companion in fixed
   places: onboarding, empty states, area headers, close-day, Claude reading, the photo, craving and life-mode sheets,
   recovery. It is never next to a number, never on medication screens. The default „קליל“ theme takes the brand
   colours (ink, cream, mint); data colours and the other themes stay. Tagline „קליל. ושבע.“ on welcome, onboarding
   and About. All art is the approved ChatGPT PNGs in docs/brand/bubble/chatgpt/ — export them, never redraw them.
2. Kalil explains itself: More › „על קליל“ has three pages (what Kalil is, how it calculates with MY own numbers and
   sources, the brand), plus „איך זה מחושב?“ links from the three target places. The method is in
   docs/nutrition-method.md; a test keeps its constants equal to the code. Never claim dietitian approval.
3. Safer calculations, never enforced: the weekly learning ignores the first 14 days of a new plan; onboarding
   preselects sedentary; a short safety check gives explanations and offers I can decline, and its answers are never
   stored anywhere.
Principle P16: calm brand, colourful data.
</goal>

<rules>
- NEVER WAIT FOR AN ANSWER (CLAUDE.md, owner 2026-12-05). A question never blocks the work: take the recommended
  option, log it in ops/questions.md ("assumed, to confirm"), continue to the end. Ask everything in ONE
  AskUserQuestion round at the very end, with the beta already built. Only exception: data loss, security or
  medication or health safety → take the safer option, then continue.
- NO SCHEMA OR BACKUP CHANGE. Schema 6 (FROZEN_V6_SHA256) and backup format 4 stay; prove it with kalil-migration's
  check. Safety-check answers live only in a ViewModel's memory (not SavedStateHandle, not DataStore, not Room).
- My existing targets must not change: write the SC-C1 golden (60-day fixture, today's output) BEFORE touching
  AdaptiveTdee. planStart = null or older than 14 days → identical output.
- Pure logic in :core, test-first (AdaptiveTdee early weeks, SafetyCheck, the constants test). Red → green in
  ops/build-log.md "## v1.9.3 (013)".
- Every write through ChangeWriter; accepted safety offers are one journal group „בדיקת בטיחות“, revertible.
- Art: run android/scripts/export_bubble.py (plan §1) from docs/brand/bubble/chatgpt/ only; never edit the sources;
  APK growth ≤ 1.5 MB. Medication notifications use ic_stat_plain (no face).
- Never weaken, skip or delete a test to get green. Never edit a test's expectation unless the spec changed it.
- Never use my real data, real backups or real tokens. Never touch the keystores or secrets
  (android/app/alpha-debug.keystore stays as is).
- UI: kalil-screen + design-system §P and §Q + P1–P16: he/en, RTL, 200 % font, TalkBack, 48 dp, light/dark, „…“ quotes,
  bidi-isolated numbers; UI tests type one character at a time. Copy from specs/013-bubble-brand/copy.md
  (CopyLintTest; ban „מאושר ע״י“). Ponytail: reuse before writing (MoreItem pattern for About, existing :core results
  for the calc page — it computes nothing new). No animation library, no new font, no new table.
- One task = one commit with its id, [skip ci]; local gate (D-50). Skills: kalil-task (every task), kalil-screen (UI),
  kalil-qa (T650), kalil-checkpoint and kalil-release (T652), kalil-migration only to PROVE no schema/backup change.
</rules>

<state_files>
- ops/build-log.md "## v1.9.3 (013)": one line per task (id, commit, tests added, red→green).
- ops/questions.md: every assumption ("assumed, to confirm"), at least the three in spec › Clarifications.
- ops/qa/bugs.md: anything found, S1–S4, with a regression test.
</state_files>

<steps>
0. Preconditions: 1.9.2 merged to main and its build-log section closed. Pull main, branch 013-bubble-brand.
   Read: CLAUDE.md, constitution, docs/decisions.md (D-91, D-99…D-102), docs/risks.md (R72–R76),
   docs/design-system.md §P §Q, docs/nutrition-method.md, docs/brand/bubble/README.md, specs/013-bubble-brand/*
   (spec, plan, tasks, qa-flows, copy).
1. T640 STEP 0: /egm:egm-review (Goldfish, fresh context) on the 013 docs + nutrition-method → docs/reviews/; accepted
   findings into tasks.md › Amendments (binding). Re-check plan.md file:line refs. Build the FR-B05 placement map and
   the setSmallIcon list.
2. T641 assets → T642 theme → T643 KalilBubble → T644 icon, splash, notifications → T645 placements.
3. T646 :core early weeks + activity default (golden first) → T647 safety check.
4. T648 About pages + links (constants test) → T649 what's new + consistency pass + retire D-65 files.
5. T650 QA F71–F76 in seven shapes, registered in android/scripts/qa_coverage.py, the whole suite green (F01–F76).
6. T651 /ponytail-review + an independent fresh-context reviewer + /egm:egm-drift-report; fix accepted findings.
7. T652 release checkpoint: version 1.9.3, CHANGELOG he/en, README (new icon + tagline), decisions D-99…D-102 and
   risks R72…R76 marked built, CLAUDE.md state; local beta (next run number per ops/local-release.md) sent to me as a
   chat file.
8. Only then: ONE AskUserQuestion round in Hebrew — the "assumed, to confirm" list, with screenshots of the icon on a
   home screen, the welcome, the Food header, one empty state, About › „איך קליל מחשבת“, and the safety check.
</steps>

<definition_of_done>
- All T640–T652 ticked with evidence; build, unit, UI, screenshot, lint, i18n and qa_coverage --check green.
- SC-B1…B5 and SC-C1…C4 proven by named tests. No schema or backup change.
- My targets identical to 1.9.2 (golden); a new profile's first adaptive update on day ≥ 28.
- No safety answer anywhere on disk; no bubble next to a number or on a medication screen.
- Beta built and sent; one question round done; build log closed.
</definition_of_done>
```
