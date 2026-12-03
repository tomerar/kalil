# Tasks: optional medication support (009) → v1.8.0

**Input**: [spec.md](./spec.md) (FR-RX01…RX73, P13), [plan.md](./plan.md), [gaps.md](./gaps.md) (G-1…G-15),
[research.md](./research.md), [qa-flows.md](./qa-flows.md). **Before STEP 0:** the owner answers NC-1…NC-8 (spec ›
Clarifications, multiple choice); the answers are recorded there with the date and this file's task text is adjusted
where an answer is not the recommended option. **STEP 0** (before T560): an EGM Goldfish review of spec + plan + tasks
(`/egm:egm-review`, artifacts in `docs/reviews/`); the accepted findings go into the `## Amendments` block at the end
of this file, which is **binding** and wins over the spec.

**Rules**
- **Schema 4 → 5, additive only** (D-58, D-81): CREATE TABLE / CREATE INDEX, plus one ADD COLUMN (`step_day.walkMinutes`)
  only under NC-2 (a)/(c). Schema 4 stays frozen (`FROZEN_V4_SHA256` green). Schema 5 is frozen once a build with it
  leaves the branch: any later change = 5 → 6.
- **Data first, then the switch:** T560 → T561c land before T562; T562 (P13 gate) lands before any module screen. No
  module UI exists that isn't behind `ModuleGate` (every `ModuleEntry` asks `ModuleGate.visible`; T575 D9-01).
- **Privacy first:** the exporter exclusion (T561b/c) is tested before any module row can be written by the UI.
  Fixtures, tests, screenshots and logs use invented names only („תרופה לדוגמה“ / "Example medication", dose
  „כפי שנרשם“) — never anything personal (spec › Privacy note).
- **The red line (FR-RX70/71):** no `:core` or app function parses, compares or derives anything from the dose text;
  no copy advises about a dose or approves exercise. Reviewers check every string.
- Pure logic lives in `:core`, **test-first** (red line, then green, both in `ops/build-log.md` under
  "## v1.8.0 (009)"). **Module-off regression-first**: before a shared screen changes, a test pins its 1.7.0
  behaviour with the module off (SC-RX1).
- UI follows P1–P13 and `kalil-screen`: he/en, 200 %, TalkBack, 48 dp, „…“ quotes, bidi-isolated names (D7-08).
  `CopyLintTest` stays green.
- One task, one commit, with the task id in the message; subjects end with `[skip ci]`. Gates run locally (D-50).

**Order:** T560 → T561a → T561b → T561c → T562 → T563 → T564 → T565 → T566 → T567 → T568 → T569 → T570 → T571 → T572 →
T573 → T574 → T575.

## Phase 30 — v1.8.0

### A. Data first
- [x] **T560 [S1] `:core` module model (FR-RX10, RX11, RX13, RX18, RX19, RX01, RX07).** Test-first, package `core/med/`.
  - `MedEnums` (plan §1), `SitesOff` and `DoseChanges` codecs (unknown names dropped on read, never fail).
  - `DoseSchedule.dues/next/state`: weekly (ISO weekday + minute) and daily; logical day from 04:00; DST spring/fall
    (no lost or doubled due); state `Due` from 00:00 of the logical day, `Unmarked(until)` from due + 4 h to the next
    due (weekly) or the day's end (daily), `Answered` with a TAKEN/SKIPPED row for that due, `None` for NONE schedules
    and ended medications; the deterministic dose id `dose-<medicationId>-<dueLocalDate>` (A-2).
  - `SiteRotation.next` (least recently used enabled site, fixed tie order).
  - `ModuleGate` + `ModuleEntry` (every entry point listed once).
  - Tests: every state; a dose answered on the next day; a weekday change mid-week; an ended medication; all sites
    off but one; DST weeks; the gate hides every entry when off.
- [x] **T561 [S1] Schema 5, backup format 4, privacy scope — three tasks, three commits (skill `kalil-migration`;
  FR-RX50…RX54, plan §1–§2).**
  - [x] **T561a** schema 5: `MedEntities.kt`, `MedDaos.kt`, `VERSION = 5`, `MIGRATION_4_5` (CREATE SQL from `5.json`)
    + `V5_COLUMNS` (NC-2), `ALL_MIGRATIONS`, exported `5.json`, `MigrationTest` 4 → 5 with real-shaped v4 rows (every
    row and value equal, new tables empty, identity hash), `FROZEN_V4_SHA256` still green, `data-model.md` (Schema v5).
  - [x] **T561b** backup format 4 + scope: `BackupData` fields, `FormatConverters.CURRENT = 4` + `v3ToV4`,
    `EnumTolerance` per plan §1 (unknown `DoseStatus` → null, never TAKEN), fixture `backup-v4.json` (invented names),
    v1–v4 restore, Merge/Replace round trips, byte-stable v4 export, **`BackupScope.REPO`** (module keys absent) and
    the rule "a Replace from a REPO snapshot never wipes module tables"; `contracts/backup-format.md` (v4, scope).
  - [x] **T561c** writers and exclusion: `MedicationRepository` (one writer for the five tables, no `DataMutex` — B5
    lock order, like every repository; `WriteClock`, Undo tokens, idempotent by id, the "higher severity wins" write, ≤ 5 live medications, `notifSlot`);
    `DataRepoExporter` uses REPO scope; **`F46PrivacyTest`**: a DB full of module rows → no module key or fixture name
    in any repo file (days, profile, state, summaries, weekly, snapshot); `Redaction` with names + diagnostics/crash
    report free of module fields (FR-RX54); `contracts/data-repo-layout.md`.
- [x] **T562 [S1] The switch and P13 (FR-RX01…RX08, RX51).**
  - `ModuleState` (`med_settings`, absent = off); Settings › מתקדם › „מודולים נוספים“ (`ModulesSection`) with the
    row and switch (name per NC-1); `SettingsPlace.MEDICATION` and `SettingsSection.MEDICATION` only while on.
  - First time on: the intro statement + the medication form or „דלג בינתיים“ (form lands in T567; until then the
    place shows the intro and an empty state).
  - Off: snackbar with Undo, every alarm cancelled through `AlarmCoordinator.recompute()`, `cache/summary/` cleared;
    on again: everything back, no "unmarked" asks for doses due while off (FR-RX05).
  - Delete medication data (two-step, tombstones, module off).
  - Restore: the off-module result line; the GitHub restore line (module on only).
  - Tests (module-off regression first): the hidden-entry-point list (SC-RX1); a fresh install and a 1.7 upgrade are
    off; off → on restores every row; a Replace/Merge with module data into an off phone; reinstall + folder restore
    brings it back on.

### B. Pure rules and the alarm
- [x] **T563 [S1] Dose and task reminders (FR-RX14…RX17, RX61, plan §5–§6).** Test-first for the gate rules.
  - `NotificationKind.MEDICATION`, `AlarmChannel.MED_DOSE/MED_FOLLOW_UP/MED_TASK`; `NotificationGate`: MEDICATION never
    dropped by life modes; quiet hours bypassed for dose and follow-up only (NC-7 (a)); intensity ignored.
  - `MedAlarmPlanner` + `MedActionReceiver` (taken → the dose row with the suggested site; later ≤ 3; not now; done;
    tomorrow; the 10-min Undo answer by row id); channel `medication` follows the module state (A-5); `VISIBILITY_PRIVATE` +
    public version; ids per plan §5 + `NotificationIdsTest`.
  - Tests (fake clock): weekly and daily fire in Normal/Sick/Travel/Break and in quiet hours; one follow-up at +2 h,
    never a third; nothing after „נלקח“ (from the card, the notification or another device via restore); reboot and
    the 1.7 → 1.8 update re-arm; phone off past TTL → no post; module off → nothing armed; a task reminder inside
    quiet hours moves to quiet end.
- [x] **T564 [S2] Walking minutes and the gradual goal (FR-RX40…RX43, NC-2).** Test-first.
  - `WalkMinutes.ofDay` (≥ 100 steps per minute bucket; max with logged WALK+RUN minutes), `WalkGoal.next` (start =
    2-week average rounded to 10, 60…target; +15 after a met week; never lowered by Kalil).
  - `HealthConnectSteps.refresh` minute buckets; `step_day.walkMinutes` via `MovementRepository.saveSteps` (NC-2 (a));
    the goal setting (target 30–300) and its copy; the bar in Movement and on the medication screen.
  - Manual test **M-WALK** (owner): a timed 20-minute brisk walk → minutes shown vs 20.
  - Tests: buckets at 99/100; a logged 30-min walk vs 25 cadence minutes → 30; a week across DST; no permission → the
    bar shows how to turn steps on (no number).
- [x] **T565 [S2] Protein gap, low intake, side-effect rules (FR-RX20…RX25, RX34).** Test-first.
  - `ProteinGap.suggest` (from 15:00 / second window end; pace; his foods used ≥ 2× in 28 days, not dismissed, never
    ESTIMATE; then bank basics; not when kcal > target).
  - `LowIntake.of` (close-day time or next morning; < threshold per NC-5; no pending photos; not PARTIAL) and
    `.repeated` (3 of 7, once per 7 days).
  - `SideEffects.careCardDue` (STOMACH_PAIN or VOMITING severe; VOMITING/DIARRHEA two days running; once per trigger)
    and `.fluidsLine`.
  - Tests: every branch; a day with a pending photo is never "low"; Sick days; a FASTED day (008) gets no day line
    (he said so himself) but counts toward the 3-of-7 line.
- [x] **T566 [S2] The visit summary builder (FR-RX44).** Test-first.
  - `VisitSummary.build` (all eleven sections; unknown ≠ 0; complete days only for averages; the > 1 %/week line for
    ≥ 3 weeks; dose text timeline from `DoseChanges`) and `VisitSummaryText.render` (he/en through a strings interface).
  - Tests: empty range; no weights; a dose change mid-range; several medications; a range across DST; text golden
    files he + en (invented data).

### C. Features
- [x] **T567 [S1] Medication form and the medication screen (FR-RX03, RX10, RX11, RX19, RX70, RX72).**
  - `MedicationForm` (name with NC-4 suggestions, form, schedule, dose as prescribed, instructions, leaflet link,
    start day, sites) — nothing about the dose is validated beyond length; the quiet-hours line for a time inside them.
  - `MedicationScreen`: medications (edit, end, dose timeline), dose history with sites, the last 8 sites, entry points
    to side effects, the care card, walking, tasks and the summary; ⋮ „על הליווי“, „כבה“, „מחק את נתוני הליווי“.
  - Tests: budgets; 200 % and TalkBack; ≤ 5 medications; ending one keeps history; a dose change records a timeline
    entry with Undo.
- [x] **T568 [S1] The Today card and dose answers (FR-RX12, RX13, RX18, NC-8).**
  - `MedicationCard` (due, taken-collapsed, unmarked with „לקחתי“ / „לא לקחתי“ and the leaflet pointer, add
    medication), the site chip row; one answer per due (the "already marked" line); the extra-log path with its line.
  - Module-off regression first: Today with the module off is pixel-identical to 1.7.0 (screenshot test).
  - Tests: budget 1 (taken) and 2 (unmarked answers); the card leaves after the window; a second „נלקח“ refused;
    Undo; rotation and process death keep an answer once; no NextAction and no widget change.
- [x] **T569 [S1] Side effects and the care card (FR-RX30…RX34, RX25).**
  - `SideEffectChips` (chips → severity row → saved with Undo; edit today's), the 28-day dots with text equivalents,
    `CareCardSheet` (static strings, sources, leaflet link), the self-opening rule, the water card's fluids line.
  - Manual review **[D] F48 U2**: the architect reads the care card next to the leaflet sections it cites.
  - Tests: budgets 2/3; severe stomach pain opens the card once; no diagnosis words (CopyLint); TalkBack text.
- [x] **T570 [S2] Protein first and low-intake lines (FR-RX20…RX24).**
  - Protein first in Today's macro order and the first-meal hint (module on only); `ProteinGapChips` (1 tap + Undo);
    the low-intake line on Today and in the close-day sheet header; the repeated line.
  - Module-off regression first: Today's protein row and the close-day header unchanged with the module off.
  - Tests: chips at 15:00 with protein behind; none when kcal > target; a chip logs at the usual amount to the current
    meal; the line at 21:00 below the threshold; never with a pending photo.
- [x] **T571 [S2] Medical tasks (FR-RX60…RX63).**
  - `MedTasksSection` (add in 2 taps, date, reminder offset and time, repeat, done with Undo); reminders through T563.
  - Tests: add/undo; a repeat creates the next with Undo removing both; a done task never rings; sort order.
- [x] **T572 [S2] The visit summary screen and sharing (FR-RX45…RX47).**
  - `VisitSummaryScreen` (range chips, language toggle, „שאלות לביקור“, optional name), „שתף כטקסט“, „שתף כ-PDF“
    (`SummaryPdf`: A4, RTL, page breaks, page numbers), FileProvider from `cache/summary/`, the 24 h sweep and the
    off-sweep; the week-4 card and the pre-visit offer (NC-6).
  - Manual test **M-PDF** (owner): open the PDF in two viewers; Hebrew reads right to left, numbers intact, text
    selectable or not (recorded).
  - Tests: budget 3; the PDF has the expected page count for a 12-week golden range; files swept; nothing in backups.

### D. Copy, QA and release
- [x] **T573 [S2] Copy, names and docs (FR-RX55, RX70…RX73, P13).**
  - All strings he/en (masculine Hebrew), `CopyLintTest` bans (FR-RX71), What's new 1.8.0 (the module line only for
    users with it on; the general line only for walking minutes under NC-2 (a)).
  - `docs/design-system.md` §O (P13, the card, chips, care card, summary page) and the §10 `medication` row;
    `ops/claude-review-prompt.md` (FR-RX55); `ops/manual-tests.md` (M-WALK, M-PDF, M-DOSE).
- [x] **T574 [S1] QA F46–F52 and the gate.**
  - Seven shapes per flow; `python3 android/scripts/qa_coverage.py --check` reads 009's flows with 0 missing (remove
    F46–F52 from `PLANNED` in the script when this task starts).
  - Screenshots: module off = 1.7.0 images unchanged; module on recorded he/en, light/dark, 100/200 %; Hebrew PNGs
    read at native size; screenshots use invented names only.
  - SC-RX8 function table → tests: a test-name list in `ops/qa/report-v1.8.0.md`.
  - A first-time audit (D-48) of the switch, setup, card, chips, care card and summary: 0 S1/S2, and "does any line
    read as advice about the dose?" = 0.
  - A privacy audit: run the export on a module-full database and read every pushed file; read a diagnostics report
    and a crash log.
  - The full local gate (fresh, `--rerun-tasks`), `kalil-checkpoint`, `kalil-qa`.
- [ ] **T575 [S1] Release (architect).**
  - A fresh-context review, then fixes; the EGM drift report (`/egm:egm-drift-report`).
  - `FROZEN_V5_SHA256` set (D-58); risk review R49–R59.
  - Version 1.8.0, CHANGELOG, README, `ops/local-release.md` with the next run number, CLAUDE.md state.
  - Beta build, smoke on a v4 database (the migration on a copy of real-shaped data), badging.
  - A PR with `[skip ci]`, merge, publish on `downloads`, the APK to the owner with M-DOSE, M-WALK and M-PDF.

## Amendments
Binding (architect accepted all, 2026-12-03) — from `docs/reviews/2026-12-03_009-goldfish.md` (G9-01…G9-32):


- **A-1 (G9-01) — Replace never wipes module data a file doesn't carry.** `BackupMeta` gains `carriesModule: Boolean`
  = `formatVersion ≥ 4 && scope != "repo" && data.medSettings != null`, read from the raw envelope/data **before**
  conversion (the envelope of a REPO snapshot gets `"scope":"repo"`). In `BackupSerializer.restore`, the five module
  tables are cleared and written in Replace **only when `carriesModule`**; otherwise they are left exactly as they are
  (Merge is unchanged: absent rows are no-ops). `RestoreService.hasAnyData()` also counts live module rows, so a Replace
  over a phone with only module data still keeps a safety copy. Tests in T561b: Replace with (a) a v3 fixture, (b) a
  REPO snapshot, (c) a FULL v4 file with `medSettings = null` → every module row unchanged; (d) a FULL v4 file with
  module rows → module tables equal the file; a phone with only module rows → a safety copy exists after Replace.
  `contracts/backup-format.md`: the rule in one line.
- **A-2 (G9-02) — A dose is identified by its local due date, not an instant.** Scheduled dose id =
  `dose-<medicationId>-<dueLocalDate>` (ISO date of the due day as the schedule defines it: the weekday's date for
  WEEKLY, the logical day for DAILY); `dueAt` stays as an informational column. `DoseSchedule.state` matches answers by
  (medicationId, due date), so a zone change or a time edit on the same day never re-opens an answered dose. Any live
  row for that due date answers it, **whatever its status (null included)**. A schedule edit made after the due date's
  dose was answered takes effect from the next due date. Tests in T560/T563: answer Thursday 18:00 in Asia/Jerusalem,
  switch the zone to Europe/London → no card, no reminder that Thursday; mark a daily 08:00 pill, change the time to
  09:00 → nothing due; a restored row with an unknown status → answered.
- **A-3 (G9-03) — One alarm per channel: plan the earliest, fire for all due.** `MedAlarmPlanner` returns at most one
  `ChannelInput` per channel: `MED_DOSE` = the earliest next due across live medications; `MED_FOLLOW_UP` = the earliest
  due + 2 h among unanswered dues; `MED_TASK` = the earliest task reminder. `fire` posts one notification per
  medication/task due at that minute (each under its own id, plan §5) and re-plans. A per-medication „אחר כך“ uses the
  ledger's snooze-with-extra (`snoozeExtra = medicationId`, the CR-18 meal-slot pattern). Task reminders get their own
  `NotificationKind.MED_TASK`, so a task post never makes a dose catch-up stale (AlarmPlan groups catch-ups by kind).
  Tests: two medications due 08:00 and 08:00 → two posts; 08:00 and 20:00 → both arm in turn; a task at 09:00 after a
  missed 08:00 dose (within TTL) → the dose still catches up.
- **A-4 (G9-04) — The gate rules in kinds, with the three NC-7 (a) holes closed.** `NotificationKind.MEDICATION` (dose
  and follow-up) and `NotificationKind.MED_TASK`, both appended last. `NotificationGate`: neither is in `RESTING_DROPS`
  or `TRAVEL_DROPS`; **MEDICATION posts inside quiet hours only for the dose reminder and for a „אחר כך“ he asked for**
  — the follow-up inside quiet hours is **dropped** (the card covers it; it never wakes him for a question). The
  planner passes which one it is (an argument of `post`, not a channel lookup in the gate). A MEDICATION „אחר כך“ is
  never moved to quiet end (`snooze(…, moveOutOfQuiet = false)`), so it stays on its logical day. `MED_TASK`
  reminders are **planned** at quiet end by `MedTasks.reminderAt` (never held by the gate), so no medication text goes
  through `build(HeldNotice)`. Every module post sets `VISIBILITY_PRIVATE` + the public version. Tests: a 23:00 dose →
  posts at 23:00, its follow-up at 01:00 → none; „אחר כך“ at 22:15 with quiet from 22:30 → posts at 22:45; a task at
  06:00 → planned 07:00.
- **A-5 (G9-05) — The channel follows the module state.** `ModuleState` ensures the channel exists whenever the module
  is on (app start, after a restore, on switch on) — creating an existing channel is a no-op — and deletes it when the
  module is turned off or its data deleted (`deleteNotificationChannel`; turning on again re-creates it). Channel name
  „תזכורות אישיות“ / "Personal reminders" (neutral in the system settings list). Tests: a Replace restore with module
  rows on a phone where the switch was never touched → the channel exists and the 18:00 dose posts; off → the channel
  is gone.
- **A-6 (G9-06) — The REPO snapshot is built from REPO data only.** `DataRepoExporter.export` takes `data =
  snapshot().forScope(REPO)` (the five module fields set to defaults) **before** it computes `snapshotDue` and before
  `export(data, REPO)` writes `writeSeq`; `export(…, REPO)` removes the five keys from the JSON object and adds
  `"scope":"repo"` to the envelope, then computes the checksum over the stripped `data`. `writeStamp()` (the push
  cursor) may stay FULL. Tests in `F46PrivacyTest`: logging only a dose → no new `snapshot/latest.json` in the next
  export; a snapshot's `writeSeq` equals the newest non-module stamp; the snapshot's `data` has none of the five keys
  and parses (checksum valid) as a REPO-scope file.
- **A-7 (G9-07) — Redact crash reports for real; promise only what is possible.** `CrashLog.report` passes the stack
  trace and the log lines through `Redaction.redact(text, secrets, names)`; `names` is an in-memory set kept current by
  `ModuleState` (medication names, dose texts, ≥ 2 characters, case-insensitive, whole-word where the script has words)
  — never a Room read in the uncaught handler. `Redaction` gets a `names` parameter without the 6-character minimum.
  FR-RX54/SC-RX2 wording: "no user-typed module text (names, doses, notes) and no module counts; class names in a stack
  trace may appear". Test: a thrown exception whose message contains „תרופה לדוגמה“ and a 4-character name → both
  masked in the saved report.
- **A-8 (G9-08) — Delete scrubs content, keeps tombstones.** „מחק את נתוני הליווי“ writes tombstones whose text fields
  are blanked (`name = ""`, `doseText = ""`, `doseChangesJson = "[]"`, `instructions/leafletUrl/note/title = null`,
  `site = null`), so merges still see the deletion but no later backup carries the words. The confirm text becomes:
  „הנתונים יימחקו מהטלפון ומהגיבויים הבאים. גיבויים ועותקי ביטחון קודמים עדיין מכילים אותם.“ / "Deleted from the phone and
  from future backups. Earlier backups and safety copies still contain them." Test: after delete, a FULL export
  contains no fixture name.
- **A-9 (G9-09) — Low intake only on a finished day.** `LowIntake.of` takes the `DayReading`: the line shows only when
  the day has **no open meal and no waiting photo** (`reading.open.isEmpty() && reading.pendingPhotos.isEmpty()`) or
  its state is COMPLETE — at/after the close-day time, or the next morning for yesterday. An OPEN day with an open meal
  gets nothing. Tests: 21:00, 700 kcal, dinner open → no line (Today and the close-day header); dinner skipped or day
  closed COMPLETE → the line.
- **A-10 (G9-10) — Off periods are data.** `med_settings` gains `offRangesJson TEXT NOT NULL DEFAULT '[]'`
  (`[{from, to}]`, epoch millis, appended on each off → on; the open range while off). `DoseSchedule.state` and
  `Adherence.of` take the off ranges: a due inside one is neither unmarked nor counted in "X of Y"; the summary lists
  "the module was off from … to …" in the doses section. Tests: off Tuesday, dose due Thursday, on Saturday → no card;
  the summary says 0 of 0 for that week and names the off range.
- **A-11 (G9-11) — One quiet door on Today every day the module is on.** NC-8 (a) is read as: the full dose card on
  dose/unmarked days as specified; on every other day the same card in its **collapsed one-line form**
  („הבא: חמישי · איך אתה מרגיש?“) with the ⋮ › „מתי לפנות לעזרה“. Budgets "log a side effect 3 from Today" and
  "open the care card 2 from Today" then hold every day. If the owner prefers nothing on Today (NC-8 (c)), the budget
  table must say "from the medication screen" and the hub place must be one tap from Today. Test: a non-dose day,
  module on → the line is there; log nausea in 3 taps.
- **A-12 (G9-12) — Arms are off until he turns them on.** Default enabled sites: abdomen R/L, thigh R/L; arm R/L are
  present but **off**, with the line „זרוע — לפי העלון, כשמישהו אחר מזריק“ next to them in the form. The suggestion
  copy stays „מוצע“ but only among enabled sites. Test: a fresh medication never suggests an arm.
- **A-13 (G9-13) — After any GitHub restore, look for module data in the folder.** When a backup folder is (or becomes)
  connected after a GitHub restore and its newest file `carriesModule` (A-1) while the phone has no module rows, offer
  once (checked when the folder is picked and whenever Settings › Backups opens with a folder connected; the offer
  stays until he answers; T575 R5): „בגיבוי בתיקייה יש נתוני ליווי תרופתי — לשחזר אותם?“ (Merge of the module tables only). This mentions the module
  only to someone whose own backup has it (P13 holds). Test: reinstall → GitHub restore → connect the folder → the offer
  → module rows back.
- **A-14 (G9-14) — Re-check after the NC answers.** If NC-2, NC-3 or NC-7 is answered with a non-recommended option, a
  short Goldfish pass on the changed sections runs before T560; NC-1's answer replaces the module-name string (G9-24).
- **A-15 (G9-15) — SC-RX1 states what is really unchanged.** Module off vs 1.7.0: (a) the day files, `profile.json`,
  `state/now.json`, summaries and weekly files byte-identical; (b) `snapshot/latest.json`'s `data` identical except
  `stepDays[].walkMinutes` (NC-2 (a)) and, with steps on, `walkGoal`/`walkGoalWeek` in the WALK reminder's
  `reminderConfigs[].scheduleJson` (the general walking goal, NC-2 (a); T575 D9-18), with the envelope's `formatVersion`, `schemaVersion`, `appVersion` and `scope`
  allowed to differ; (c) every screen identical except Movement/Progress and the steps detail (walking bar, NC-2 (a)),
  whose new images are recorded in T564; (d) the notification suite identical. T568/T574 use this list.
- **A-14 status (architect, 2026-12-03):** the owner answered every NC with the recommended option (spec › Clarifications), so no re-review is needed.
