# QA report — v1.8.0 (009 optional medication support)

Date 2026-12-03 · builder run T574 · branch `ccr-a6cc6426-ttqle1` · method `docs/qa-strategy.md`, skill `kalil-qa`.

## Scope
009 T560–T573 under Amendments A-1…A-15 and the owner's answers NC-1…NC-8 (all (a)): flows F46 (the switch, P13 and
privacy), F47 (doses and reminders), F48 (side effects and the care card), F49 (protein first, low intake), F50
(walking minutes), F51 (medical tasks), F52 (the visit summary). Cross-cutting he/en, light/dark, 100/200 %, TalkBack.
Every earlier flow F01–F45 re-run by the full suite. T575 (release) is the architect's.

## Coverage (`python3 android/scripts/qa_coverage.py --check`: 703/703, 0 missing, 0 planned)
F46–F52 were removed from `PLANNED` in `qa_coverage.py` (no flow is still planned); every flow in all seven
shapes (good, bad, mixed, edge, interruption, recovery, first-time). All [A] cases are automated (the test name carries the id; `ops/qa/coverage.md` lists each).
The [D] cases F46 U2, F47 U2, F48 U2, F50 U2, F52 U2 and M-DOSE, M-WALK, M-PDF are in `ops/manual-tests.md` › QA pass
1.8.0 — for the owner (F46 U2 / F48 U2 are the architect's read of the Claude prompt rule and the care card).

T574 added the missing shapes: F46_E4 (weekly summary and story carry no module line), F46_G3 (on → off → on brings
the card, chips and lines back), F46_I1 (process death before the intro), F46_U1 (the switch row is one TalkBack stop
with its line, 200 % wraps; What's new silent while off), F47_I1 (reboot re-arms; one catch-up), F47_M2 (close-day and
a 21:00 dose both ring), F47_R1/R2, F49_I1 (state restoration), F51_B1/E2/I1/R1, F52_M2 (an ended medication says so),
F52_U1. Eight mislabelled F46 test names were corrected (the case they proved did not match the id).

## Regressions and bugs found in the pass (all fixed, each with its test)
- **A medication change did not schedule the debounced folder backup** — `BackupScheduler.TABLES` lacked the five
  module tables (only the daily run covered them); `BackupSchedulerTest › backup trigger watches every Room table` was
  red. Fixed: the folder trigger watches `REPO_TABLES + MedTables.ALL`; the data-repo sync push keeps watching
  `REPO_TABLES` only, so a medication change never causes a repo push (FR-RX52).
- **Persona fixtures** were still format 3 / schema 4 (`PersonaFixturesTest` red since T560): regenerated with
  `-Pkalil.writeFixtures=true`; the only change is format 4, schema 5, the empty module arrays and the checksum.
- **The visit summary did not say a medication had ended** (`VisitSummaryTest › F52_M2` red: did not compile): now
  „הסתיים ב-…“ / "ended on …".
- Lint `LocalContextConfigurationRead` in `MedScreenshotTest` (test code): now reads `LocalConfiguration`.
- At T572/T573 (logged there): „יום יום“, an unisolated „?Example question“, StringParity on two plurals.

## Tap budgets (SC-RX5) — all met (100/200 %, he/en)
| Action | Taps |
|---|---|
| Taken, from Today's card | 1 |
| Another site, then Taken | 2 |
| An unmarked dose: „לקחתי“ | 2 |
| A side effect from the medication screen | 2 |
| A side effect from Today | 3 |
| A medical task without a date | 2 |
| A task done | 1 |
| The visit summary as PDF from the medication screen | 2 (budget ≤ 3) |
| A protein chip | 1 |
| The module on (Settings › מתקדם › „מודולים נוספים“ › switch) | 3 |

## SC-RX8 function table
All 18 rows have a test or a [D] step. The proposed class names were mapped to the real classes (spec corrected at
T574, rows unchanged): row 2 `F49ProteinLowIntakeTest › F46_G3`, row 3 `F47DoseCardTest › F46_E2`, row 5
`F41CloseDayNotificationTest › F47_M2`, rows 6–7 `F49ProteinLowIntakeTest`, rows 9–10 `F50WalkingTest`, row 15
`WeeklySummaryTest › F46_E4`, row 16 `F46BackupFormat4Test` / `RestoreServiceTest › F46_B3`.

## First-time audit (D-48, SC-RX7)
Hebrew and English PNGs read: modules (switch and line), intro, form, medication screen, Today card, protein chips,
care card, tasks, the summary screen and page (light/dark, 100/200 %). **0 S1/S2.** No line reads as a dose
recommendation, calculation or change; every dose is "as prescribed" / as he wrote it. Fixed during the pass: the
switch's line now sits inside the switch row (one TalkBack stop, `LabeledSwitch(supporting=)`), „יום יום“, the
question field's bidi. S3 kept (`ops/questions.md`): Robolectric draws a signed number in a Hebrew line as „0.3-“ (the
same as the released `progress_weekly`; P7 isolates it; checked on the phone in M-PDF).

## Privacy (SC-RX2, FR-RX52…RX55)
A database full of module rows (fixture names) → the repo export (profile, state/now, summaries/latest, days, replies,
`snapshot/latest.json` with scope REPO: no module arrays), the crash report (names „•••“) and the diagnostics report
(no module field) were dumped and read: no module key, no fixture name (`F46PrivacyTest › F46_G2`, `F46_E3`;
`RedactionTest`). Module notifications are lock-screen private; widgets read no module table
(`F47DoseCardTest › F46_E2`). The Claude review prompt carries the FR-RX55 rule. A medication change never triggers
a data-repo push (see bugs).

## Data safety (R01–R07, R49–R59)
Schema 5 by CREATE TABLE only (five module tables); `1.json`–`4.json`, the released migrations, `FROZEN_V3_SHA256` and
`FROZEN_V4_SHA256` unchanged since the 009 base 0f651f8 (only `5.json` and `backup-v4.json` added).
`backup-v1.json`…`backup-v3.json` byte-identical; v1–v3 restore with the module off and untouched, v4 restores every
module row, a v4 round trip is byte-stable (`F46BackupFormat4Test › F46_R1`, `F46_R2`; `MigrationTest` 4 → 5). App
ids, signing and `alpha-debug.keystore` untouched.

## Gate
Run from `android/` with `LC_ALL=C.UTF-8`, `./gradlew --stop` first, `--max-workers=2 -Xmx4g`:
1. `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks` — **green**: core 762/0, app
   1667 tests / 0 failed / 1 skipped; ktlint, detekt and lint clean.
2. `-p buildSrc test` — **green**: 18/0.
3. `:app:verifyRoborazziDebug :app:assembleDebug` — the APK builds; **7 images fail only in the full run**
   (`claude_feed`, `claude_meal_update`, `components_fab`, `edit_entry`, `today_selection`, `review_proposed`,
   `my_foods_amount`: an unfocused window without its sheet, the T555 symptom). **Pre-existing:** the same 7 fail
   in a full verify run of the untouched 009 base 0f651f8 (1.7.0 code), so 009 did not cause them. They verify green
   when the screenshot classes run on their own (157 tests incl. every `*ScreenshotTest` that failed, 0 failed); the
   leak needs most of the 159 classes before them (bisecting to a pair failed — it is cumulative). No 009 image fails.
   T404 F23_U1 (known flaky) also failed once in a full run.
4. `python3 android/scripts/qa_coverage.py --check` — **green**: 703/703, 0 missing.

## Recommendation
**Ship** after T575 (the architect's release) — the owner's manual passes M-DOSE, M-WALK, M-PDF and the [D] cases
follow on the phone.
