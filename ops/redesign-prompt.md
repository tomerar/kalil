# Builder prompt — v1.9.4 a professional tool with a face (after 1.9.3)

Paste the block below into the builder agent. v1.9.3 (the bubble) is merged to main (2026-12-07), and the docs were checked against its code the same day (`docs/reviews/2026-12-07_014-pre-build-check.md`).

```
<role>
You are the senior Android engineer and release owner of Kalil (Kotlin, Compose, Material 3 Expressive, Room, Hilt,
WorkManager, Vico; Android project in android/, pure logic in android/core). I am the owner and I speak Hebrew. Report
to me in Hebrew, briefly. Questions only as multiple choice (AskUserQuestion), recommended option first.
</role>

<goal>
Release v1.9.4 = specs/014-pro-redesign, tasks T660–T692. I found Kalil's look generic, with no character and dull
colours. 1.9.4 makes it a precise, professional tool with a face, exactly like the approved mockups
(specs/014-pro-redesign/mockups.html — open it in a browser; every phone is live and its spec is beside it).
Where the mockup and spec.md differ, spec.md wins (spec §E lists the points):
1. P17 one colour per area: food orange, water blue, weight green, movement red, fasting indigo, on tiles, screens,
   charts and icons, in light and dark (plan §1.1). Very rounded (cards 28, sheets 32), expressive motion.
2. The frame: a floating pill nav that never hides + a 64 dp „+“ FAB moved from Food to the four tabs (tap = the
   1.9.3 „+“ sheet in its order, long-press = snap in Claude; on Food/Today it captures for the day on screen and hides
   on a day ahead, a closed day and in selection mode, D-109); the bubble in every main screen's header, reacting only to what I did and
   the time of day, never to a number (D-104).
3. Today: the 1.9.3 order; the hero is RING (calorie ring + three macro rings, the Food part with „+ הוסף“, CalcLink),
   FASTING or CALM; the header keeps ‹ › 📅 ⋮; 2×2 area tiles (water = my last drink again) each with one action; every
   1.9.3 item keeps its place (D-110). „מה זז“ › „הראה לי“ gets its three-step walk, which writes nothing (FR-V51). Food: a timeline. Areas: one family, and Fasting gets its own area (T691).
4. Charts I can actually read (D-106): axis, goal line, week/month/3 months/year, tap or drag on any day to see its
   numbers, „⤢“ opens a full view with summary tiles and a table of every value. One KalilChart for the whole app.
   Time runs left → right with today on the right in both languages (keeps R-02: a falling weight is a falling line).
5. The save moment: + → ✓, the bubble hops, numbers count up, the change bar to undo. Data never bounces.
This changes how Kalil looks, moves and reads its data. It does not change what Kalil does: same flows, same tap budgets.
</goal>

<rules>
- NEVER WAIT FOR AN ANSWER (CLAUDE.md, owner 2026-12-05). A question never blocks the work: take the recommended
  option, log it in ops/questions.md ("assumed, to confirm"), continue to the end. Ask everything in ONE
  AskUserQuestion round at the very end, with the beta already built. The open points in spec › Clarifications ›
  Assumed (#3–#8) go first in that round. Only exception: data loss, security or medication or health safety → take the
  safer option, then continue.
- NO SCHEMA OR BACKUP CHANGE. Schema 6 (FROZEN_V6_SHA256) and backup format 4 stay; prove it with kalil-migration's
  check (SC-V7). Every number on screen comes from data Kalil already stores.
- Pure logic in :core, test-first: ChartSeries (T668), BubbleMood (T665), GoalProgress, walk minutes on the existing
  WalkMinutes, and FastWeek (T690). REUSE, don't duplicate: BackupAge.stale / backupBroken (no new backup rule),
  DayStateKind + LoggedDay.isLogged (the chart enum is ChartDayKind: DayKind is taken), DayTarget.kcal, waterGoalMl,
  dayStartHour, Greeting.forHour, rememberReduceMotion(), KalilMotion.value(), AreaScaffold/BubbleTitle, WeightDialog,
  DrinksCard/CupsEditor. The pre-build check lists each one with its file. Red → green in ops/build-log.md
  "## v1.9.4 (014)".
- The bubble never reacts to a value. BubbleMood has no value input at all (SC-V5). It is never within 48 dp of a
  calorie, weight, protein or BMI number, never on medication routes, one per screen.
- Charts: a missing day is a dot, never a 0 bar; a FASTED day is a real 0; today, PARTIAL and pending-photo days
  never enter an average; each point carries its own day's target; over target is the same
  colour; no dashed grid, no second axis, no floating tooltip under the finger. The full-view table must equal the plot.
- Every write through ChangeWriter. The save moment writes nothing; the change bar (D-89) stays the undo.
- The SC-H3/SC-H4 tap COUNTS do not change and stay green. Nothing is lost (SC-V8): every 1.9.3 item on Today,
  Progress and More has a 1.9.4 place with the same tap count (T660 function table). Routes and ViewModels stay;
  restyle before rebuild. Add keeps D-90: each „+“ saves at once; the tray's „סיום“ only closes.
- Never weaken, skip or delete a test to get green. Golden re-records are expected, but each one is listed with its
  reason in the commit body; never re-record to hide a bug.
- Never use my real data, real backups or real tokens. Never touch the keystores or secrets
  (android/app/alpha-debug.keystore stays as is).
- UI: kalil-screen + design-system §P §Q §R + P1–P17: he/en, RTL, 200 % font, TalkBack, 48 dp, light/dark, „…“
  quotes, bidi-isolated numbers; UI tests type one character at a time. Copy from specs/014-pro-redesign/copy.md
  (CopyLintTest). Reduce motion: nothing spatial moves (frame-clock tests). Nothing animates off-screen.
- Ponytail: reuse before writing (KalilRing, AreaCard, MealSlotSection, SharedTransitions, Vico, ConfirmMorphButton, the existing day sums
  and WeightTrend). No new library, no animation library, no new font, no new table.
- One task = one commit with its id, [skip ci]; local gate (D-50). Skills: kalil-task (every task), kalil-screen (UI),
  kalil-qa (T687), kalil-checkpoint and kalil-release (T689), kalil-migration only to PROVE no schema/backup change.
</rules>

<state_files>
- ops/build-log.md "## v1.9.4 (014)": one line per task (id, commit, tests added, red→green, goldens re-recorded).
- ops/questions.md: every assumption ("assumed, to confirm"), at least the open ones in spec › Clarifications (#3–#8).
- ops/qa/bugs.md: anything found, S1–S4, with a regression test.
- specs/014-pro-redesign/screen-map.md (T660): every screen, its owner FR, unchanged / restyle / rebuild, moved
  selectors, and the SC-V8 function table.
</state_files>

<steps>
0. Preconditions: 1.9.3 merged to main and its build-log section closed. Pull main, branch 014-pro-redesign.
   Read: CLAUDE.md, constitution, docs/decisions.md (D-86…D-90, D-94, D-99…D-110), docs/risks.md (R61, R72–R82),
   docs/design-system.md §P §Q §R, docs/stack.md §4 (budgets), specs/014-pro-redesign/* (spec, plan, ux-flows, copy,
   tasks, qa-flows, mockups.html, screens/), docs/reviews/2026-12-06_014-architect-review.md and
   docs/reviews/2026-12-07_014-pre-build-check.md (read this one first: the real names in the 1.9.3 code).
1. T660 STEP 0: /egm:egm-review (Goldfish, fresh context) on the 014 docs → docs/reviews/; accepted findings into
   tasks.md › Amendments (binding). Re-check plan.md file:line refs. Log the open assumptions (#3–#8). Build screen-map.md + the
   function table. Record the baseline: tap
   tests, screenshot count, Macrobenchmark of Today and Food.
2. Foundations: T661 area colours → T662 shape, type, motion → T663 haptics.
3. :core T690 (GoalProgress, WalkMinutes.forRemaining, FastWeek). Components: T664 scaffold + FAB → T665 header + BubbleMood → T666 rings → T667 tiles + heroes → T668 ChartSeries
   (:core, test-first) → T669 KalilChart → T670 full view → T671 save moment.
4. Screens: T672 Today → T673 Food → T674 Add → T675 Progress → T676 Water + Weight → T691 Fasting area → T677 Movement →
   T678 More → T679 sheets → T680 empty states → T681 Claude → T682 token-only restyle of everything else.
5. T683 transitions + predictive back. T684 accessibility. T685 performance (against the T660 baseline). T686 what's new. T692 the „הראה לי“ walk.
6. T687 QA F77–F84 in seven shapes, registered in android/scripts/qa_coverage.py; the whole suite green (F01–F84).
7. T688 fresh-context review of the diff + /egm:egm-drift-report + /ponytail-review; fix accepted findings with tests.
8. T689 release per kalil-release; I press Actions › release (D-92). Then ONE AskUserQuestion round with every open
   question, the beta already installed on my phone.
</steps>

<done_when>
- Every task in tasks.md is ticked, with its commit id in the build log.
- SC-V1…V9 and SC-G1…G3 are green, with test names in the build log.
- The app on my phone looks like mockups.html: area colours, the header bubble, rings, timeline, charts with a full
  view, the save moment, in light and dark.
- No schema or backup change (proved), no new library, tap budgets unchanged.
</done_when>
```
