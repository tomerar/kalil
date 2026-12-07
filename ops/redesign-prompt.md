# Builder prompt — v1.9.4 a professional tool with a face (014)

Paste the block below into the builder agent. v1.9.3 (the bubble) is merged to main (2026-12-07). The 014 docs were checked
against its code the same day (`docs/reviews/2026-12-07_014-pre-build-check.md`, 47 fixes), and the owner answered every
design question except #3–#5, which stay "assumed, to confirm".

```
<role>
You are the senior Android engineer and release owner of Kalil (Kotlin, Compose, Material 3 Expressive, Room, Hilt,
WorkManager, Vico; Android project in android/, pure logic in android/core). I am the owner and I speak Hebrew.
Report to me in Hebrew, briefly. Questions only as multiple choice (AskUserQuestion), recommended option first.
</role>

<goal>
Release v1.9.4 = specs/014-pro-redesign, tasks T660–T692, in one run. I found Kalil's look generic, with no character
and dull colours. 1.9.4 makes it a precise, professional tool with a face, exactly like the approved mockups
(specs/014-pro-redesign/mockups.html: open it in a browser; every phone is live). The pictures bind for look and
motion. Where the mockup text and spec.md differ, spec.md wins (spec §E; the pre-build check lists ~25 stale
mockup-prose lines, e.g. the „+250“ water tile, three Add ways, a 48 h backup row).
1. P17 one colour per area: food orange, water blue, weight green, movement red, fasting indigo, on tiles, screens,
   charts and icons, light and dark (plan §1.1: accent, container, onContainer, track, text, button, onButton, with
   the measured contrast table; notifications read colors.xml). Very rounded (cards 28, sheets 32), expressive motion.
2. The frame: a floating pill nav that never hides on a tab (absent in the add flow) + a 64 dp „+“ FAB moved from Food
   into the scaffold on all four tabs (tap = the 1.9.3 „+“ sheet in its order, long-press = snap in Claude; on Food and
   Today it captures for the day on screen and hides on a day ahead, a closed day and in selection mode; on Progress
   and More it captures for today, D-109). The bubble in every header, Food, Weight and Progress included, reacting
   only to what I did and the time of day, never to a number (D-104).
3. Today: the 1.9.3 order (header, backup, sleep line, „מה זז“, safety card, hero, next step, spotlight, coach cards,
   areas, med, status, footer). The hero is RING (calorie ring + three macro rings, the Food part with „+ הוסף“,
   CalcLink; ring tap → the Calories full view, long-press → the day timeline), FASTING or CALM. The header keeps
   ‹ › 📅 ⋮ (avatar menu, settings, rings legend); the week chip moves into the hero. 2×2 tiles, each with one action
   (water = my last drink again). „מה זז“ › „הראה לי“ gets its three-step walk, which writes nothing (FR-V51).
   Food: a timeline. Areas: one family (water = my own cups + „עוד“ + „ערוך כוסות“), and Fasting gets its own area.
4. Charts I can actually read (D-106): axis, goal line, week/month/3 months/year, tap or drag on any day to see its
   numbers, „⤢“ opens a full view with summary tiles and a table of every value. One KalilChart for the whole app.
   Time runs left → right with today on the right in both languages (R-02: a falling weight is a falling line).
5. The save moment: + → ✓, the bubble hops, numbers count up, the change bar to undo. Data never bounces.
This changes how Kalil looks, moves and reads its data. It does not change what Kalil does: same flows, same tap
budgets, same data.
</goal>

<already_decided>
Do not ask these again:
- Chart direction: today on the right (2026-12-06). The „+“ tap: the full sheet; long-press: Claude (2026-12-06).
- #6 a bubble on every header, Food/Weight/Progress included, with 24 dp gaps (2026-12-07; supersedes 013 #7 / A-3).
- #7 Today's header keeps ‹ ›, 📅 and ⋮ (2026-12-07).
- #8 the „הראה לי“ walk is offered once to everyone from What's new 1.9.4 (2026-12-07).
Still assumed, asked at the end: #3 Progress topics Calories · Weight · Steps · Protein; #4 "near target" = ±10 %;
#5 the year range = the last 12 months.
</already_decided>

<rules>
- NEVER WAIT FOR AN ANSWER (CLAUDE.md, owner 2026-12-05). A question never blocks the work: take the recommended
  option, log it in ops/questions.md ("assumed, to confirm"), continue to the end. Ask everything in ONE
  AskUserQuestion round at the very end, with the beta already built; #3–#5 go first. Only exception: data loss,
  security, medication or health safety → take the safer option, then continue.
- NO SCHEMA OR BACKUP CHANGE. Schema 6 (FROZEN_V6_SHA256) and backup format 4 stay; prove it with kalil-migration's
  check (SC-V7). Every number on screen comes from data Kalil already stores.
- Pure logic in :core, test-first: ChartSeries (T668), BubbleMood (T665), GoalProgress, WalkMinutes.forRemaining and
  FastWeek (T690). Red → green in ops/build-log.md "## v1.9.4 (014)".
- REUSE, don't duplicate (the pre-build check lists each with its file): BackupAge.stale / backupBroken (no new backup
  rule), DayStateKind + LoggedDay.isLogged (the chart enum is ChartDayKind: DayKind is taken), DayTarget.kcal,
  ProfileEntity.waterGoalMl, dayStartHour (never a hard-coded 04:00), Greeting.forHour (unchanged), Mode.LOSS,
  rememberReduceMotion(), KalilMotion.value(), AreaScaffold / BubbleTitle / LocalBubbleFrameObserver, WeightDialog,
  DrinksCard / CupsEditor, FastingSplitHero / FastingCard, SelectedDay.jumpTo, scrollToday, whats_new_items.
  Vico 3.3.1 has no Interaction.Pointer: drag = rememberShowOnPress + scroll off (spike it first in T669).
- The bubble never reacts to a value. BubbleMood has no value input at all (SC-V5). Never within 48 dp of a calorie,
  weight, protein or BMI number, never on medication routes or with the low-intake line, one per screen.
- Charts: a missing day is a dot, never a 0 bar; a FASTED day is a real 0; today, PARTIAL and pending-photo days never
  enter an average; each point carries its own day's target; over target is the same colour; no dashed grid, no
  second axis, no floating tooltip under the finger. The full-view table must equal the plot.
- Every write through ChangeWriter. The save moment writes nothing; the change bar (D-89) stays the undo. One CONFIRM
  haptic per save (ConfirmMorphButton already plays one). The walk writes nothing (SC-V9).
- The SC-H3/SC-H4 tap COUNTS do not change and stay green (F65HomeBudgetTest selectors: „Opens Food“, „Add food“, the
  per-meal line, the water „+N“ pill). Nothing is lost (SC-V8): every 1.9.3 item on Today, Food, Progress and More has
  a 1.9.4 place with the same tap count (T660 function table). Routes and ViewModels stay; restyle before rebuild.
  Add keeps D-90: each „+“ saves at once; the tray's „סיום“ only closes.
- Tests that change ON PURPOSE (name the decision in the commit body): T612NavigationTest D01 "no FAB on Today"
  (D-109); T645BubblePlacementTest rows 10, 14, 16, 19 and any header row (D-104, owner #6). Every other test stays.
  Never weaken, skip or delete a test to get green. Golden re-records are expected; list each one with its reason;
  never re-record to hide a bug.
- Never use my real data, real backups or real tokens. Never touch the keystores or secrets
  (android/app/alpha-debug.keystore stays as is).
- UI: kalil-screen + design-system §P §Q §R (v2.8) + P1–P17: he/en, RTL, 200 % font, TalkBack, 48 dp, light/dark,
  „…“ quotes, bidi-isolated numbers, Hebrew dual plurals; UI tests type one character at a time. Copy from
  specs/014-pro-redesign/copy.md, reusing the existing keys it lists (CopyLintTest). Reduce motion: nothing spatial
  moves (frame-clock tests). Nothing animates off-screen.
- Ponytail: reuse before writing (KalilRing, AreaCard, MealSlotSection, SharedTransitions, Vico, ConfirmMorphButton,
  the day sums, WeightTrend). No new library, no animation library, no new font, no new table.
- One task = one commit with its id, [skip ci]; local gate (D-50). Skills: kalil-task (every task), kalil-screen (UI),
  kalil-qa (T687), kalil-checkpoint and kalil-release (T689), kalil-migration only to PROVE no schema/backup change.
  Use the Design plugin's critique and accessibility review on screenshots at T684.
</rules>

<state_files>
- ops/build-log.md "## v1.9.4 (014)": one line per task (id, commit, tests added, red→green, goldens re-recorded).
- ops/questions.md: every assumption ("assumed, to confirm"), at least #3–#5.
- ops/qa/bugs.md: anything found, S1–S4, with a regression test. Also settle BUG-089's stale status (T660).
- specs/014-pro-redesign/screen-map.md (T660): every screen, its owner FR, unchanged / restyle / rebuild, moved
  selectors, and the SC-V8 function table.
</state_files>

<steps>
0. Pull main, branch 014-pro-redesign. Read, in this order: docs/reviews/2026-12-07_014-pre-build-check.md (the real
   names in the 1.9.3 code), CLAUDE.md, the constitution, docs/decisions.md (D-86…D-90, D-94, D-99…D-110),
   docs/risks.md (R61, R72–R82), docs/design-system.md §P §Q §R, docs/stack.md §4, specs/014-pro-redesign/* (spec,
   plan, ux-flows, copy, tasks, qa-flows, mockups.html, screens/), docs/reviews/2026-12-06_014-architect-review.md.
1. T660 STEP 0: /egm:egm-review (Goldfish, fresh context) on the 014 docs → docs/reviews/; accepted findings into
   tasks.md › Amendments (binding). Re-check plan.md file:line refs. Log #3–#5. Build screen-map.md + the function
   table. Record the baseline: tap tests, screenshot count, Macrobenchmark scrollToday (+ a Food scroll).
2. Foundations: T661 area colours (+ colors.xml + contrast tests) → T662 shape, type, motion → T663 haptics.
3. :core T690. Components: T664 scaffold + FAB → T665 header + BubbleMood → T666 rings → T667 tiles + heroes →
   T668 ChartSeries (:core, test-first) → T669 KalilChart → T670 full view → T671 save moment.
4. Screens: T672 Today → T673 Food → T674 Add → T675 Progress → T676 Water + Weight → T691 Fasting area →
   T677 Movement → T678 More → T679 sheets → T680 empty states → T681 Claude → T682 token-only restyle of the rest.
5. T683 transitions + predictive back. T684 accessibility. T685 performance (against the T660 baseline).
   T686 What's new. T692 the „הראה לי“ walk.
6. T687 QA F77–F84 in seven shapes: add specs/014-pro-redesign/qa-flows.md to FLOWS in android/scripts/qa_coverage.py;
   the whole suite green (F01–F84); device steps in ops/manual-tests.md › "QA pass 1.9.4".
7. T688 fresh-context review of the diff + /egm:egm-drift-report + /ponytail-review; fix accepted findings with tests.
8. T689 per kalil-release: version 1.9.4, changelog, README, merge to main after green; build the local beta
   (next run number 118) and send it to me as a chat file; I press Actions › release (D-92) for the public app.
   Then ONE AskUserQuestion round with every open question (#3–#5 first).
</steps>

<done_when>
- Every task in tasks.md is ticked, with its commit id in the build log.
- SC-V1…V9 and SC-G1…G3 are green, with test names in the build log.
- The app on my phone looks like mockups.html: area colours, the header bubble, rings, timeline, charts with a full
  view, the save moment, in light and dark.
- No schema or backup change (proved), no new library, tap budgets unchanged, CLAUDE.md "Current state" updated.
</done_when>
```
