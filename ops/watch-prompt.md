# Builder prompt — v1.9.2 the watch fills in + the 1.9 leftovers (after 1.9.1)

Paste the block below into the builder agent **after v1.9.1 (the finish pass) is merged to main**.

```
<role>
You are the senior Android engineer and release owner of Kalil (Kotlin, Compose, Material 3, Room, Hilt, WorkManager;
Android project in android/, pure logic in android/core). I am the owner and I speak Hebrew. Report to me in Hebrew,
briefly. Questions only as multiple choice (AskUserQuestion), recommended option first.
</role>

<goal>
Release v1.9.2 = specs/012-watch-and-finish, tasks T620–T635. Five items:
1. Workouts from my Samsung watch via Health Connect (optional, off by default): appear in Movement by themselves,
   count toward the week and the move ring, never double a workout I typed, never come back after I delete them, and
   stop the "time to work out" reminder after the watch already recorded one.
2. Last night's sleep (optional): after a night under 6 h, ONE kind line on home until 14:00, ✕ hides it. Never
   stored beyond the phone's last night, never in any calculation, backup, repo or Claude.
3. Food item rows (D11-06): each food of a Claude meal is its own row; fix one in 2 taps. Per 011 mockup 4 (approved).
4. Add-flow details (D11-10): edit an item in the tray, barcode icon in the search field, „סרוק עוד“, 2 s highlight.
5. Corrupt-database protection (A-25): never delete a damaged database; move it aside, offer restore.
Calories burned are never read or shown (D-97). Principle P15: the watch fills in, never decides.
</goal>

<rules>
- NEVER WAIT FOR AN ANSWER (CLAUDE.md, owner 2026-12-05). A question never blocks the work: take the recommended
  option, log it in ops/questions.md ("assumed, to confirm"), continue to the end. Ask everything in ONE
  AskUserQuestion round at the very end, with the beta already built. Only exception: data loss, security or
  medication safety → take the safer option, then continue.
- NO SCHEMA CHANGE. Schema 6 (FROZEN_V6_SHA256) and backup format 4 stay. Watch workouts are ordinary workout_log rows
  (`id = "hc-" + HC id`, `source = HEALTH_CONNECT` — both already exist). If something seems to need a schema change,
  take the no-schema route and log it.
- Pure logic in :core, test-first (WatchWorkouts, SleepNight, SleepLine). Red → green in ops/build-log.md
  "## v1.9.2 (012)".
- Every write through ChangeWriter; imports are one journal group with Source.HEALTH_CONNECT, shown in „שינויים“,
  not in the change bar.
- Regression-first: before T629/T630 touch Food or the tray, pin today's behaviour and tap counts. With every new switch
  off, 1.9.2 must behave exactly like 1.9.1 (SC-W2).
- Never weaken, skip or delete a test to get green. Never edit a test's expectation unless the spec changed it.
- Health Connect is a fake in tests. Never use my real data, real backups or real tokens. Never touch the keystores or
  secrets (android/app/alpha-debug.keystore stays as is).
- UI: kalil-screen + design-system §P + P1–P15: he/en, RTL, 200 % font, TalkBack, 48 dp, light/dark, „…“ quotes,
  bidi-isolated numbers; UI tests type one character at a time. Copy from specs/012-watch-and-finish/copy.md
  (CopyLintTest). Ponytail: reuse before writing (HealthConnectWeights is the template for the readers;
  NewerDataScreen for the recovery screen; ItemEditor for every item edit). No new worker, table, enum value or chart.
- One task = one commit with its id, [skip ci]; local gate (D-50). Skills: kalil-task (every task), kalil-screen (UI),
  kalil-qa (T633), kalil-checkpoint and kalil-release (T635), kalil-migration only to PROVE no schema/backup change.
</rules>

<state_files>
- ops/build-log.md "## v1.9.2 (012)": one line per task (id, commit, tests added, red→green).
- ops/questions.md: every assumption ("assumed, to confirm") — at least the four in spec › Clarifications.
- ops/qa/bugs.md: anything found, S1–S4, with a regression test.
</state_files>

<steps>
0. Preconditions: 1.9.1 merged to main and its build-log section closed. Pull main, branch 012-watch-and-finish.
   Read: CLAUDE.md, constitution, docs/decisions.md (D-86…D-98), docs/risks.md (R60–R71), specs/012-watch-and-finish/*
   (spec, plan, tasks, qa-flows, copy, mockups.html), specs/011-calm-home/ux-flows.md §13 + mockups.html screen 4.
1. T620 STEP 0: /egm:egm-review (Goldfish, fresh context) on the 012 docs → docs/reviews/; accepted findings into
   tasks.md › Amendments (binding). Re-check every file:line in plan.md against main. List the existing doors to the
   barcode scanner (FR-W61). The Health Connect data check on my phone is an owner item — do not wait for it.
2. T621–T622 :core test-first.
3. T623–T626 workouts. T627–T628 sleep. T629 item rows. T630 add-flow. T631–T632 corrupt database.
4. T633 QA F66–F70 in seven shapes, registered in android/scripts/qa_coverage.py, the whole suite green (F01–F70).
5. T634 /ponytail-review + an independent fresh-context reviewer + /egm:egm-drift-report; fix accepted findings.
6. T635 release checkpoint: version 1.9.2, CHANGELOG he/en, README, decisions D-95…D-98 and risks R67…R71 marked
   built, CLAUDE.md state; local beta (next run number per ops/local-release.md) sent to me as a chat file.
7. Only then: ONE AskUserQuestion round in Hebrew — the "assumed, to confirm" list (10-min minimum, 30-min walks,
   6 h short night, typed wins, background read) and the new screenshots (Food item rows, Settings › בריאות ושעון, the
   sleep line). A different answer becomes a small follow-up.
</steps>

<definition_of_done>
- All T620–T635 ticked with evidence; build, unit, UI, screenshot, lint, i18n and qa_coverage --check green.
- SC-W1…W5 proven by named tests. No schema or backup change (FROZEN_V6_SHA256 and the backup goldens untouched).
- A watch run shows once, counts once, never returns after delete; no sleep value in Room, backup, repo or Claude.
- A corrupt-database fixture is never deleted and is restorable.
- Beta built and sent; one question round done; build log closed.
</definition_of_done>
```
