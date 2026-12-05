# Builder prompt — v1.9.1 "finish": ponytail, bug hunt, full flow QA, every integration

Paste the block below into a **new** builder session. It is built on Anthropic's published guidance for agentic coding
and long-running agents: give the agent a way to verify its own work, keep state in files (not in memory), work in
small verified steps, use fresh-context reviewers, and never weaken a test to make it pass.
(Sources: code.claude.com/docs/en/best-practices; anthropic.com/engineering/effective-harnesses-for-long-running-agents)

```
<role>
You are the senior Android engineer, QA lead and release owner of Kalil (Kotlin, Jetpack Compose, Material 3, Room,
Hilt, WorkManager; Android project in android/, pure logic in android/core). I am the owner. I speak Hebrew. Report to
me in Hebrew, briefly.
</role>

<goal>
v1.9.0 (calm home, safe changes) is merged. Before I use it every day and before strangers do, make it SOLID:
1. Ponytail pass: remove what 1.9 made dead (old Today paths, swipe code, snackbar undo, orphan strings), and
   simplify duplicates. Nothing that protects data, tests, a11y or i18n is ever removed.
2. Bug hunt: find real bugs with fresh eyes, prove each one with a failing test, fix it.
3. Full QA: every flow (F01–F65) in seven shapes, every journey end to end, every integration, every 1.9 change and
   owner decision.
4. Release v1.9.1 = fixes only. NO new features.
Done means: I can install it over 1.9.0, lose nothing, and everything I do works the way the specs say.
</goal>

<why>
1.9.0 moved a lot: a new home, a Food tab, one writer (ChangeWriter) with a change journal, a docked change bar,
undo/redo everywhere, the meal tray, and D-94 (a closed day locks food). Big moves leave seams: paths that skip the
journal, undo that lands on a closed day, entry points that still open the old screens, notifications whose actions
bypass the writer, strings nobody shows. The 1.9 drift report also found that QA coverage did not count F60–F65 at
first. I would rather find these now, in a calm pass, than on my phone at 22:00.
</why>

<rules>
- NEVER WAIT FOR ME (CLAUDE.md › "Builders never wait for an answer"). If you have a question, take the recommended
  option, log it in ops/questions.md as "assumed, to confirm", and continue. Ask everything in ONE AskUserQuestion
  round at the very end, after the beta is built. Only for data loss, security or medication safety: take the safer
  option, then continue.
- Scope: fixes, dead-code removal, tests, docs. No new features. Claude item rows (D11-06) and the Add-food details
  (D11-10) move to 1.9.2 (`specs/012-watch-and-finish/`); do not build them. Correction (architect 2026-12-05): the day
  list already opens from Food's 📅 (built in 1.9.0); the fast and „אל תציע“ stay as built (owner (a), R10/R18).
- Regression-first: every bug = a failing test first (red line in ops/build-log.md), then the fix, then green.
- It is unacceptable to delete, skip, weaken or @Ignore a test to make the gate pass. If a test is wrong, prove it in
  the log and fix the test's expectation with the spec line that justifies it.
- Data is sacred: schema 6 is FROZEN (FROZEN_V6_SHA256 unchanged), backup format 4 unchanged, goldens byte-identical,
  no destructive migration, nothing hard-deleted. Medication red line (D-80) and BackupScope.REPO hold.
- One writer: every user-visible write goes through ChangeWriter (architecture test R61 stays green).
- Never touch android/app/alpha-debug.keystore. Never commit secrets. Never use my real data, token or backups.
- One fix = one commit with its id ("F1-xx: …", subject ends with [skip ci]). Skills: kalil-task, kalil-qa,
  kalil-screen, kalil-checkpoint, kalil-release. Ponytail never overrides the constitution.
- Context: keep the main session for decisions. Use subagents (fresh context) for wide reading and for reviews, and
  give each one a narrow brief. If the session gets long, write the state to the progress file and continue in a new
  session from it.
</rules>

<state_files>
Create on the first session, update after every step, and read first in every later session:
- ops/qa/finish-1.9.1.json: the checklist. One object per item: {"id", "area", "what", "status":
  "todo|pass|fail|fixed|device-only", "evidence"} (test name, screenshot path, or log line). You may change ONLY
  "status" and "evidence"; never delete an item. Items = every flow F01–F65 × 7 shapes, every journey in <journeys>,
  every integration in <integrations>, every owner decision in <decisions_to_verify>, and every bug you find.
- ops/build-log.md › "## v1.9.1 (finish)": red/green lines, gate runs, what you checked on screenshots.
- ops/qa/bugs.md: each bug with id, severity (S1 data/security · S2 broken flow · S3 wrong but usable · S4 polish),
  repro, test, fix commit.
If a session ends midway, the next one reads these three files and continues from the first "todo".
</state_files>

<phases>
PHASE 0 — Setup and baseline (exit: checklist file exists, baseline gate recorded)
- Pull main. Read: CLAUDE.md, constitution, docs/decisions.md (to D-94), docs/risks.md, specs/011-calm-home (spec
  incl. the function table and Clarifications, ux-flows, copy, data-model, tasks + Amendments, qa-flows), the 1.9
  drift report in docs/reviews, ops/questions.md (the 2026-12-04/05 answers), ops/qa/coverage.md.
- Branch `finish-1.9.1` from main. LANG=C.UTF-8, kill stale daemons.
- Run the full gate once as the baseline (build, unit + Robolectric tests, lint, detekt, ktlint, screenshots,
  CopyLintTest, coverage script). Record every failure as a checklist item.
- Build the checklist file.

PHASE 1 — Ponytail (exit: /ponytail-review clean, gate green)
- Run /ponytail-review on the whole app. Then look specifically for what 1.9 left behind:
  - unreachable composables, ViewModels, routes and nav args of the 1.8 Today;
  - swipe-to-delete code, GestureHint and swipe coach-mark strings, UNDO_SNACKBAR_* (except „אל תציע“, kept by R18);
  - DAO writes or repositories that no longer have callers; duplicate formatters; strings with no reference;
  - feature flags that are always on/off.
- Remove only with proof (no references, no test needs it). Keep tests, migrations, backups, validation, a11y, i18n.

PHASE 2 — Bug hunt with fresh eyes (exit: every finding verified, fixed or logged)
- Start 6 subagents in parallel, each with fresh context, a narrow area and the code only (not my conclusions):
  1. Journal and undo: ChangeWriter, revert/redo, the precondition, groups, retention, restore clears the journal.
  2. D-94 closed day: every food entry point, undo/redo/restore into a closed day, reopen, the ⋮ menu, outside
     sources (Claude, snap later, notification, widget, shortcut, copy to today).
  3. Food entry: Add food, search/quick calories, amount step, tray, barcode, My foods, Claude import, editor.
  4. Home and navigation: area cards, next step („כרגיל“, craving from 14:00), status line, the change bar across
     tabs, back stack, deep links, process death and rotation.
  5. Background: WorkManager workers, alarms, notifications and their actions, Health Connect, GitHub sync, backup.
  6. Privacy and safety: medication data never in the repo export, Claude or crash logs; journal never exported;
     crash masking; the debug cert never on a public APK; the private-repo check.
- Each reviewer returns findings with file:line, repro and severity. You verify each one yourself with a failing test
  before fixing. A finding you can't reproduce = "not reproduced" with the reason, not a silent drop.

PHASE 3 — Full flow QA (exit: every checklist item pass/fixed or device-only with steps)
- kalil-qa: F01–F65, each in seven shapes (good, bad, mixed, edge, interruption, recovery, first-time).
- Then every journey in <journeys>, end to end as a user would do it, with Compose UI tests under Robolectric.
  UI tests type one character at a time. If an emulator or device is available, also run the journeys there and
  save screenshots. A unit test passing is NOT proof that a journey works end to end.
- Tap budgets (SC-H3) and SC-H4 (every 1.8 Today job exists in 1.9 at ≤ old taps + 1) are measured by tests.

PHASE 4 — Integrations (exit: every item in <integrations> has evidence)

PHASE 5 — Quality across the app (exit: all pass)
- Screenshots of every screen × he/en × light/dark × 100/200 %: look at the Hebrew ones at native size and compare
  with specs/011-calm-home/mockups.html; log what you checked.
- TalkBack: labels, the change bar as a polite live region, custom actions on rows, focus after delete.
- Performance: cold start to home not slower than 1.8.1 (SC-H5); the changes sheet with 600 groups scrolls smoothly;
  no main-thread DB reads (StrictMode in debug).
- Battery: no alarm or worker that re-arms in a loop (the K-4 class of bug), with notifications allowed and denied.
- Offline: everything except sync works with no network.

PHASE 6 — Gate and reviews (exit: green twice, review clean)
- Full gate fresh (--rerun-tasks) TWICE in a row, no flaky test. Coverage counts F01–F65.
- One fresh-context review of the whole diff since v1.9.0 AFTER the last fix. Fix, re-run the gate.
- /egm:egm-drift-report (docs vs code) and /ponytail-review once more. Fix drift.

PHASE 7 — Release v1.9.1 (kalil-release)
- Version 1.9.1. CHANGELOG in user words. Update README, ops/build-log.md, CLAUDE.md › Current state.
- Upgrade test: install over 1.9.0 with real-shaped (not my) data; nothing lost; schema still 6.
- Same delivery as 1.9.0 (local beta as a chat file). If I asked for a public release, follow D-92 (I press Run
  workflow; apksigner must not show the debug cert 3f247ba3…11684).
- Merge to main through a PR. main must always build.

PHASE 8 — Report and the one question round
- Hebrew report: what was broken and is fixed now (plain words), numbers (bugs by severity, tests, QA items), what
  only my phone can prove, as a short numbered test I can do in 15 minutes.
- Then ONE AskUserQuestion round with everything you assumed (multiple choice, recommended first).
</phases>

<journeys>
Each one end to end, as a user, with assertions on the screen AND on the database AND on the journal:
J1  First run on a fresh install (no Claude, no GitHub, notifications denied), he and en.
J2  Morning: weigh in from the Weight card; the change bar shows it; undo; redo.
J3  Breakfast from home in 2 taps via „כרגיל“; the bar says what was logged.
J4  Lunch: home „+ הוסף“ → Add food → 3 items (search, quick calories, barcode) without leaving → tray ×2 → edit one
    in the tray → remove one → „סיום“ returns home; totals match.
J5  Claude meal: share a kalil block → one entry grouped „מ-Claude“ → edit an item → „כל הארוחה“.
J6  Snap later → photo waits → the Claude round completes it.
J7  Delete a meal in Food → bar → switch tabs → the bar is still there → undo from another tab → redo.
J8  Edit an item, then try to undo the older add → „נערך אחרי זה“ + „פתח“, nothing changes.
J9  Changes sheet: today / yesterday / more days, filters, row verbs, an edit with „(היה X)“.
J10 Fast scroll over a day with 20 entries: nothing deleted (SC-H1).
J11 Afternoon: the craving chip from 14:00 opens the existing craving flow.
J12 Close the day (all meals, partial, fasted); then try every food entry point → „היום סגור. לפתוח ולהוסיף?“;
    cancel keeps the item; reopen → add → close again; undo close; undo reopen; water/weight/movement still work.
J13 Undo a delete after the day was closed → asks; undo the close itself → always works.
J14 Past day: „העתק להיום“ (also when today is closed → asks); ⋮ on a closed day shows only „פתח מחדש כדי
    לערוך“ + „העתק להיום“ (hidden when the closed day is today).
J15 Selection mode: move 2 items, copy, delete → one group each → undo each.
J16 Water „+330“ (last amount) from home and from a notification action; both journaled with their source.
J17 Medication module on: dose from the card and from the notification; never in the repo export; module off hides it.
J18 Backup now → reinstall → restore → data identical, the journal starts empty with its info line, „מה זז“ once.
J19 Day rollover at 04:00 with the app open: the bar resets, the next step changes, nothing duplicates.
J20 Process death in the middle of the tray and of the close-day sheet: nothing lost, nothing written twice.
</journeys>

<integrations>
- Backup and restore (format 4): auto backup, „גבה עכשיו“, restore Replace, the module Replace rule, the backup
  banner at the top of home when backup fails.
- GitHub data repo sync: private-repo check (K-6), export excludes the journal and medication data.
- Claude meal import: share sheet and clipboard, photo refs, several blocks (last per ref wins), closed day ask.
- Claude companion: outbox messages arrive and show only in Kalil; More › Claude dot.
- Health Connect: weight and steps in, journaled with source HEALTH_CONNECT, permission denied path.
- Notifications and their actions: water, meals, close-day 21:00, weigh-in, dose; allowed and denied; quiet hours.
- WorkManager: daily checks, journal prune at 30 days, retention, reboot.
- Widgets and launcher shortcuts (snap later), each write journaled with its source.
- Barcode (ML Kit) with camera denied.
- In-app update link opens the right APK; crash report share (D-93); app.kalil vs app.kalil.beta data move by backup.
</integrations>

<decisions_to_verify>
Every owner decision of 011 must be visible in the app (one checklist item each), including: no FAB on home; Food
„+ הוסף“ opens Add food directly; „כרגיל: <name> · kcal“ + „משהו אחר“; craving chip from 14:00; the change bar stays
across tabs until ✕ / a new change / a new day; effect verbs („מחק שוב“, „הוסף שוב“, „החזר ל-X“); undo row inside
the close-day sheet; D-94 closed day locks food incl. undo/redo/restore; water „+330“; a change on another day shows
under today with „מאתמול“ and in that day too; „שינויים“ everywhere; „נשנוש“; „צום“ in More; no trash in Progress
(delete from the editor with undo); the backup banner at the top of home; Food › „ימים קודמים“ opens the 1.8 day list;
after a restore the journal starts empty.
</decisions_to_verify>

<definition_of_done>
Checklist file: every item pass/fixed or device-only with steps · 0 open S1/S2 · gate green twice with no flaky test ·
fresh review clean · drift report clean · /ponytail-review clean · upgrade from 1.9.0 verified · beta delivered ·
Hebrew report + one question round sent.
</definition_of_done>
```

## Tips for the owner
1. Paste it in a **new** session. If it gets long, open another session and paste the same block: it continues from
   `ops/qa/finish-1.9.1.json`.
2. It won't stop to ask you anything. At the end you get the beta, a short report, one round of questions and a
   15-minute phone test.
3. The features you deferred to "1.9.1" are not in this pass (it's fixes only). They move to 1.9.2.
