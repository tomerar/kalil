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
  module UI exists that isn't behind `ModuleGate`.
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
- [ ] **T560 [S1] `:core` module model (FR-RX10, RX11, RX13, RX18, RX19, RX01, RX07).** Test-first, package `core/med/`.
  - `MedEnums` (plan §1), `SitesOff` and `DoseChanges` codecs (unknown names dropped on read, never fail).
  - `DoseSchedule.dues/next/state`: weekly (ISO weekday + minute) and daily; logical day from 04:00; DST spring/fall
    (no lost or doubled due); state `Due` from 00:00 of the logical day, `Unmarked(until)` from due + 4 h to the next
    due (weekly) or the day's end (daily), `Answered` with a TAKEN/SKIPPED row for that due, `None` for NONE schedules
    and ended medications; the deterministic dose id `dose-<medicationId>-<dueAt epoch minutes>`.
  - `SiteRotation.next` (least recently used enabled site, fixed tie order).
  - `ModuleGate` + `ModuleEntry` (every entry point listed once).
  - Tests: every state; a dose answered on the next day; a weekday change mid-week; an ended medication; all sites
    off but one; DST weeks; the gate hides every entry when off.
- [ ] **T561 [S1] Schema 5, backup format 4, privacy scope — three tasks, three commits (skill `kalil-migration`;
  FR-RX50…RX54, plan §1–§2).**
  - [ ] **T561a** schema 5: `MedEntities.kt`, `MedDaos.kt`, `VERSION = 5`, `MIGRATION_4_5` (CREATE SQL from `5.json`)
    + `V5_COLUMNS` (NC-2), `ALL_MIGRATIONS`, exported `5.json`, `MigrationTest` 4 → 5 with real-shaped v4 rows (every
    row and value equal, new tables empty, identity hash), `FROZEN_V4_SHA256` still green, `data-model.md` (Schema v5).
  - [ ] **T561b** backup format 4 + scope: `BackupData` fields, `FormatConverters.CURRENT = 4` + `v3ToV4`,
    `EnumTolerance` per plan §1 (unknown `DoseStatus` → null, never TAKEN), fixture `backup-v4.json` (invented names),
    v1–v4 restore, Merge/Replace round trips, byte-stable v4 export, **`BackupScope.REPO`** (module keys absent) and
    the rule "a Replace from a REPO snapshot never wipes module tables"; `contracts/backup-format.md` (v4, scope).
  - [ ] **T561c** writers and exclusion: `MedicationRepository` (one writer for the five tables, `DataMutex`,
    `WriteClock`, Undo tokens, idempotent by id, the "higher severity wins" write, ≤ 5 live medications, `notifSlot`);
    `DataRepoExporter` uses REPO scope; **`F46PrivacyTest`**: a DB full of module rows → no module key or fixture name
    in any repo file (days, profile, state, summaries, weekly, snapshot); `Redaction` with names + diagnostics/crash
    report free of module fields (FR-RX54); `contracts/data-repo-layout.md`.
- [ ] **T562 [S1] The switch and P13 (FR-RX01…RX08, RX51).**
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
- [ ] **T563 [S1] Dose and task reminders (FR-RX14…RX17, RX61, plan §5–§6).** Test-first for the gate rules.
  - `NotificationKind.MEDICATION`, `AlarmChannel.MED_DOSE/MED_FOLLOW_UP/MED_TASK`; `NotificationGate`: MEDICATION never
    dropped by life modes; quiet hours bypassed for dose and follow-up only (NC-7 (a)); intensity ignored.
  - `MedAlarmPlanner` + `MedActionReceiver` (taken → the dose row with the suggested site; later ≤ 3; not now; done;
    tomorrow; the 10-min Undo answer by row id); channel `medication` created on first enable; `VISIBILITY_PRIVATE` +
    public version; ids per plan §5 + `NotificationIdsTest`.
  - Tests (fake clock): weekly and daily fire in Normal/Sick/Travel/Break and in quiet hours; one follow-up at +2 h,
    never a third; nothing after „נלקח“ (from the card, the notification or another device via restore); reboot and
    the 1.7 → 1.8 update re-arm; phone off past TTL → no post; module off → nothing armed; a task reminder inside
    quiet hours moves to quiet end.
- [ ] **T564 [S2] Walking minutes and the gradual goal (FR-RX40…RX43, NC-2).** Test-first.
  - `WalkMinutes.ofDay` (≥ 100 steps per minute bucket; max with logged WALK+RUN minutes), `WalkGoal.next` (start =
    2-week average rounded to 10, 60…target; +15 after a met week; never lowered by Kalil).
  - `HealthConnectSteps.refresh` minute buckets; `step_day.walkMinutes` via `MovementRepository.saveSteps` (NC-2 (a));
    the goal setting (target 30–300) and its copy; the bar in Movement and on the medication screen.
  - Manual test **M-WALK** (owner): a timed 20-minute brisk walk → minutes shown vs 20.
  - Tests: buckets at 99/100; a logged 30-min walk vs 25 cadence minutes → 30; a week across DST; no permission → the
    bar shows how to turn steps on (no number).
- [ ] **T565 [S2] Protein gap, low intake, side-effect rules (FR-RX20…RX25, RX34).** Test-first.
  - `ProteinGap.suggest` (from 15:00 / second window end; pace; his foods used ≥ 2× in 28 days, not dismissed, never
    ESTIMATE; then bank basics; not when kcal > target).
  - `LowIntake.of` (close-day time or next morning; < threshold per NC-5; no pending photos; not PARTIAL) and
    `.repeated` (3 of 7, once per 7 days).
  - `SideEffects.careCardDue` (STOMACH_PAIN or VOMITING severe; VOMITING/DIARRHEA two days running; once per trigger)
    and `.fluidsLine`.
  - Tests: every branch; a day with a pending photo is never "low"; Sick days; a FASTED day (008) gets no day line
    (he said so himself) but counts toward the 3-of-7 line.
- [ ] **T566 [S2] The visit summary builder (FR-RX44).** Test-first.
  - `VisitSummary.build` (all eleven sections; unknown ≠ 0; complete days only for averages; the > 1 %/week line for
    ≥ 3 weeks; dose text timeline from `DoseChanges`) and `VisitSummaryText.render` (he/en through a strings interface).
  - Tests: empty range; no weights; a dose change mid-range; several medications; a range across DST; text golden
    files he + en (invented data).

### C. Features
- [ ] **T567 [S1] Medication form and the medication screen (FR-RX03, RX10, RX11, RX19, RX70, RX72).**
  - `MedicationForm` (name with NC-4 suggestions, form, schedule, dose as prescribed, instructions, leaflet link,
    start day, sites) — nothing about the dose is validated beyond length; the quiet-hours line for a time inside them.
  - `MedicationScreen`: medications (edit, end, dose timeline), dose history with sites, the last 8 sites, entry points
    to side effects, the care card, walking, tasks and the summary; ⋮ „על הליווי“, „כבה“, „מחק את נתוני הליווי“.
  - Tests: budgets; 200 % and TalkBack; ≤ 5 medications; ending one keeps history; a dose change records a timeline
    entry with Undo.
- [ ] **T568 [S1] The Today card and dose answers (FR-RX12, RX13, RX18, NC-8).**
  - `MedicationCard` (due, taken-collapsed, unmarked with „לקחתי“ / „לא לקחתי“ and the leaflet pointer, add
    medication), the site chip row; one answer per due (the "already marked" line); the extra-log path with its line.
  - Module-off regression first: Today with the module off is pixel-identical to 1.7.0 (screenshot test).
  - Tests: budget 1 (taken) and 2 (unmarked answers); the card leaves after the window; a second „נלקח“ refused;
    Undo; rotation and process death keep an answer once; no NextAction and no widget change.
- [ ] **T569 [S1] Side effects and the care card (FR-RX30…RX34, RX25).**
  - `SideEffectChips` (chips → severity row → saved with Undo; edit today's), the 28-day dots with text equivalents,
    `CareCardSheet` (static strings, sources, leaflet link), the self-opening rule, the water card's fluids line.
  - Manual review **[D] F48 U2**: the architect reads the care card next to the leaflet sections it cites.
  - Tests: budgets 2/3; severe stomach pain opens the card once; no diagnosis words (CopyLint); TalkBack text.
- [ ] **T570 [S2] Protein first and low-intake lines (FR-RX20…RX24).**
  - Protein first in Today's macro order and the first-meal hint (module on only); `ProteinGapChips` (1 tap + Undo);
    the low-intake line on Today and in the close-day sheet header; the repeated line.
  - Module-off regression first: Today's protein row and the close-day header unchanged with the module off.
  - Tests: chips at 15:00 with protein behind; none when kcal > target; a chip logs at the usual amount to the current
    meal; the line at 21:00 below the threshold; never with a pending photo.
- [ ] **T571 [S2] Medical tasks (FR-RX60…RX63).**
  - `MedTasksSection` (add in 2 taps, date, reminder offset and time, repeat, done with Undo); reminders through T563.
  - Tests: add/undo; a repeat creates the next with Undo removing both; a done task never rings; sort order.
- [ ] **T572 [S2] The visit summary screen and sharing (FR-RX45…RX47).**
  - `VisitSummaryScreen` (range chips, language toggle, „שאלות לביקור“, optional name), „שתף כטקסט“, „שתף כ-PDF“
    (`SummaryPdf`: A4, RTL, page breaks, page numbers), FileProvider from `cache/summary/`, the 24 h sweep and the
    off-sweep; the week-4 card and the pre-visit offer (NC-6).
  - Manual test **M-PDF** (owner): open the PDF in two viewers; Hebrew reads right to left, numbers intact, text
    selectable or not (recorded).
  - Tests: budget 3; the PDF has the expected page count for a 12-week golden range; files swept; nothing in backups.

### D. Copy, QA and release
- [ ] **T573 [S2] Copy, names and docs (FR-RX55, RX70…RX73, P13).**
  - All strings he/en (masculine Hebrew), `CopyLintTest` bans (FR-RX71), What's new 1.8.0 (the module line only for
    users with it on; the general line only for walking minutes under NC-2 (a)).
  - `docs/design-system.md` §O (P13, the card, chips, care card, summary page) and the §10 `medication` row;
    `ops/claude-review-prompt.md` (FR-RX55); `ops/manual-tests.md` (M-WALK, M-PDF, M-DOSE).
- [ ] **T574 [S1] QA F46–F52 and the gate.**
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
*(empty — filled from the STEP 0 Goldfish review; binding once written.)*
