# Tasks: the medication area, from zero (016) → v1.9.7

**Inputs:**
- [spec.md](./spec.md): P19, FR-MA01…MA123, SC-MA1…MA9;
- [plan.md](./plan.md), [gaps.md](./gaps.md), [screen-map.md](./screen-map.md), [ux-flows.md](./ux-flows.md), [copy.md](./copy.md);
- [qa-flows.md](./qa-flows.md): F91–F97;
- [screens.html](./screens.html) + [`screens/`](./screens/) and [prototype.html](./prototype.html);
- [code-facts.md](./code-facts.md), [owner-answers.md](./owner-answers.md), and the research report.

**Status:** ready. The base is `main` with 1.9.6. The branch is `016-medication-area`.

Builders never wait (CLAUDE.md):
- an open point takes the recommended option;
- it is logged in `ops/questions.md` ("assumed, to confirm");
- it is asked once, at the end.

The open points are spec §8 Assumed #1–#8. **Spec › Amendments A-1…A-22 bind** (the architect's pre-build Goldfish review); your STEP 0 continues from A-23. **The exception is data loss, security or medication safety:** take the safer option, then continue.

## Rules
- **Schema 7 + backup 5 through the kalil-migration skill:**
  - additive only;
  - a migration test with module data;
  - `FROZEN_V7_SHA256`;
  - the v5 contract and fixtures.
  
  Never a destructive migration.
- **Every write goes through `ChangeWriter`** (P14).
- **Pure logic in `:core`, test-first:** `MedWeek`, `DoseLevel`, `Supply`, `MedHunger`, `DosePeriods`, `LearnPick`, `MedReminderPlan`. Log red → green in `ops/build-log.md` under "## v1.9.7 (016)".
- **D-80 / D-120, the red line:**
  - nothing says take, skip, double or wait;
  - no threshold on the level;
  - nothing reads `DoseLevel` except the chart, its readout, the TalkBack summary, its table and its „איך חישבתי“ sheet (SC-MA6 grep test).
- **Privacy (D-79):** no medication anywhere outside the area, its More tile and its notifications (SC-MA1). REPO scope without module keys.
- **Never weaken, skip or delete a test.** A test that changes on purpose is listed in the commit body with its replacement (plan §4.4).
- **UI:**
  - P1–P19, design-system §R + §S + §T (016), kalil-screen;
  - he/en, RTL;
  - signed numbers via `signedRun`;
  - 200 % font, TalkBack, 48 dp (sites 60 dp);
  - light/dark, reduce motion;
  - per-keystroke typing in every field.
- **The screens bind for look; the spec wins for rules.** Log every deviation.
- **Goldens:** list each re-record with its reason; never re-record to hide a bug.
- **Commits:** one task = one commit with its id, `[skip ci]`, the local gate (D-50).
- **Use the skills:** kalil-task (every task), kalil-screen, kalil-migration, kalil-qa, kalil-checkpoint, kalil-release, ponytail, EGM.

## Phase 0
- [x] **T720 STEP 0** (2026-12-10: Goldfish G1-01…G1-14 → A-23…A-36, labels → A-37, `docs/reviews/2026-12-10_016-builder-goldfish.md`; file:lines re-checked; Assumed #1–#8 + #9–#13 in `ops/questions.md`; the Macrobenchmark baseline needs the phone → [D], logged)
  - **Goldfish:** an EGM review (fresh context) of spec, plan, gaps, screen-map, ux-flows, copy, tasks, qa-flows and the screens. Accepted findings go to spec › Amendments (binding); the review goes to `docs/reviews/`.
  - **Re-check** every file:line in gaps.md, plan.md and code-facts.md against `main`, and mark each "re-checked T720".
  - **Labels:** re-open the Mounjaro and Wegovy US Prescribing Information §12.3 and the Medication Guides. Confirm the half-life, bioavailability and Tmax in spec FR-MA71, and the red flags in copy §H. Write `docs/medication-method.md`: the model, constants, sources with URL and date, and "what it is not" (like `docs/nutrition-method.md`). **If a label number differs, take the label's number and log it.**
  - **Assumptions:** log spec §8 Assumed #1–#8 in `ops/questions.md`.
  - **Amendments:** check A-1…A-22 against the code too (`docs/reviews/2026-12-10_016-goldfish-review.md` lists what it verified).
  - **Baseline:** record the Macrobenchmark for opening the Weight area (plan §9).

## Phase 1 — data
- [x] **T721 Schema 7** (FR-MA120, plan §2.1)
  - The entities, `MedHungerEntity` + DAO, `MIGRATION_6_7`, `VERSION = 7`, the exported `7.json`.
  - `MigrationTest` 6 → 7 with module data and the 1 → 7 chain; `FROZEN_V7_SHA256`.
- [x] **T722 Backup 5** (FR-MA121, plan §2.2)
  - `CURRENT = 5`, the 4 → 5 converter, `MODULE_KEYS` + `medHunger`, `carriesModule`, `EnumTolerance`.
  - The fixture `backup-v5.json`; the contract row.
  - Tests: v1…v5 fixtures, round trip, REPO scope.
- [x] **T723 Repository and journal** (FR-MA103, MA105, MA106, MA122, plan §2.3) (2026-12-10: + `correctDose` A-28, `MedRevertGuard` A-6, the A-9 scrub; build log)
  - `JournalTables.MED` += medication, med_hunger.
  - Journaled: `saveMedication` and `endMedication`.
  - New: `answerDue`, `setSupply`, `boughtPack`, `backfillMg`, `saveHunger`.
  - Snapshot `doseMg`.
  - `INSTRUCTIONS_MAX = 1000`; no silent cut reachable from the UI.
  - Undo tests for each new write (`MedUndo.Rows` exact).

## Phase 2 — `:core` (test-first)
- [x] **T724 `MedWeek`** (FR-MA20…MA34, MA40, plan §3.1)
  - Every listed case, including DST, the night case, early, late, skipped, unmarked expiry, daily, and the rank.
  - `MedCard` stays until T733 removes its last caller.
- [x] **T725 `DoseLevel` + `docs/medication-method.md` constants test** (FR-MA70…MA73, plan §3.2)
- [x] **T726 `Supply`, `MedHunger`, `DosePeriods`, `LearnPick`** (FR-MA63…MA65, MA83, MA77, MA79, MA92, plan §3.3–3.6)
- [x] **T727 `MedReminderPlan`** (FR-MA50…MA57, plan §5.1, §5.6)
  - The whole table, the 22:00 cap, quiet hours, off ranges, early mark, two medications, DST.

## Phase 3 — reminders and navigation
- [x] **T728 Planner, channel, actions** (FR-MA51…MA60, plan §5)
  - The `medication_quiet` channel (created and deleted with the module, `ModuleState.syncChannel`).
  - `NotificationKind.MEDICATION_EVE` and the gate.
  - The EVE posts; the three actions (`ACTION_SKIP`); „אחר כך“ = cancel only; the follow-up replaces the first.
  - The new content (copy §E) and the task date in words.
  - The upgrade re-plan (§5.5).
  - Tests: `F91…`, `NotificationIdsTest`, `F56MedChannelTest` extended.
- [x] **T729 Every notification opens the area** (FR-MA03, MA04, plan §5.4)
  - `ACTION_OPEN_MED` + target.
  - `KalilApp` builds the back stack Today › More › area (› Tools).
  - `SettingsSection.MEDICATION` routes to `MedDest` (with A-11's summary case). The Settings place stays until T734d.
  - Request codes per target (A-12); `setLocalOnly` (A-20).
  - UI test SC-MA4.

## Phase 4 — the area (kalil-screen)
- [x] **T730a Area colour and the More tile** (FR-MA02, MA110, A-19, A-21)
  - `AreaRoles.med`, light and dark. Measure contrast and the hue distance to Movement, then log both.
  - The More tile: live state, no name, the 64 dp ring.
  - Goldens.
- [x] **T730b Hero, ring, rows, pill** (FR-MA10…MA13, MA20…MA35, A-3, A-4, A-16)
  - `MedAreaScreen`, `MedHero`, `WeekRing` (centre test, local stagger), `MedRows`, the bottom pill.
  - The `AreaHeader` menu slot.
  - Goldens for every state at 100 %, 150 % and 200 %.
- [x] **T730c The confirm moment and the change bar** (FR-MA14, MA45, A-1, A-8)
  - The morph, the area change bar (G-9).
  - `MedPart` MEDICATION/HUNGER/SUPPLY and the DOSE summary fields, so `ChangeSentence` renders the bar lines.
  - MED groups only inside the area (A-1); SC-MA1's "mark, then Today" case.
- [x] **T731 Mark sheet and site grid** (FR-MA40…MA47, A-15, A-17)
  - Chips, pickers (A-17's floor), `SiteGrid` (arms on/off), the target subtitle, early/late/skip.
  - Text by form (A-15).
  - The supply line + „קניתי עט“ (FR-MA63…MA66).
  - Goldens.
- [x] **T732 Charts** (FR-MA70…MA80, plan §6, A-13, A-16)
  - `KalilChart` `bands`, `marks`, `customFrom`, `readout` (byte-identical without them).
  - `LevelChart`, the tabs, both How sheets (with the A-13 line), the per-period lines, the hint row.
  - TalkBack summaries + tables.
  - The SC-MA6 grep test.
- [x] **T733 Feel, hard day, knowledge; leaving Today and Water** (FR-MA81…MA93, MA01, A-2, A-7)
  - `FeelSheet`: hunger; body; the revealed help, including the fluids line and the first-meal hint; the full 1.8 red-flag card with both tiers (A-7) and `ACTION_DIAL` in he only.
  - `LearnSheet` (cards by ingredient and form, A-15).
  - Move `ProteinGapChips` and `LowIntakeText` into the area.
  - Remove the Today card, the hero extras, the close-day line and the fluids line on Today and Water (plan §4.4, A-2).
  - The global What's new: no medication line; the area's one-time line (A-2).
  - SC-MA1 tests and goldens (Today and Water with the module on = off).
- [x] **T734a Tools + History, Sites, Symptoms, Hunger** (FR-MA94, MA95, G-20)
  - `MedToolsDest`.
  - History with late answers, corrections and the schedule-change lines; the symptom table; the hunger table.
- [x] **T734b Tasks, Summary, My medications, Reminders** (FR-MA94, MA96, MA97, A-6, A-21)
  - Tasks with edit and delete; the summary (also from a stale 1.9.6 intent, A-11).
  - My medications: end with confirmation, supply fix, reorder; reverts through `reactivatedSlots` (A-6).
  - Reminders: shows the times, with „שנה“ → the form.
- [x] **T734c The form** (FR-MA100…MA106, A-5, A-17)
  - 3 steps for a new medication.
  - Ingredient prefill, the mg field, counters (typed one character at a time).
  - The backfill question.
  - The schedule-change rule and line (A-5).
- [x] **T734d Removals** (plan §4.4)
  - Remove the Settings place (keep the switch), `MedicationScreen`, `MedicationPlace` leftovers, `week4Offer`, the WalkingBar use, `MedCard` if unused, and unused strings.
  - Grep and lint first; list every deletion and its replacement test.

## Phase 5 — close
- [x] **T735 Copy and nothing lost**
  - All he/en strings from copy.md.
  - `MedCopyTest` (banned words).
  - [screen-map.md](./screen-map.md) Test column filled: every row has a test or a manual case (SC-MA2).
- [x] **T736 QA gate and release 1.9.7**
  - **kalil-qa:** F91–F97 in seven shapes, plus F46–F56 re-run (the 1.8 module flows stay green or are replaced, and listed).
  - Add `specs/016-medication-area/qa-flows.md` to `qa_coverage.py` `FLOWS`.
  - **Macrobenchmark** `MedAreaOpen` (plan §9).
  - **Reviews:** a fresh review, ponytail, Design critique + accessibility review on the after screenshots, and EGM drift.
  - **Docs:**
    - `docs/design-system.md` §T (P19), updated to as built;
    - `docs/risks.md` R87–R90, updated to as built;
    - CLAUDE.md Current state;
    - `ops/manual-tests.md` › "QA pass 1.9.7" (SC-MA9);
    - `ops/questions.md` (one round at the end);
    - the roadmap.
  - **Release:** a local beta via kalil-release (`ops/local-release.md`, next run number 121). The public release only through Actions › release, by the owner (D-92).

## Phase 6 — 1.9.8 fix pass (the owner's phone check of 1.9.7)
- [x] **T737 The site is always his** (A-38; BUG-207…BUG-210, `ops/qa/bugs.md`)
  - History correction keeps its own time and site; „שנה שעה או מקום“.
  - An injection's „סימנתי שלקחתי“ opens the mark sheet; the notification's „נלקח“ names its site.
  - The hero's site chip opens Tools › History; an undone mark says „הסימון בוטל“.
  - `T737SiteFixesTest` (red first), goldens, local beta 1.9.8 (run 122).
- [x] **T738 One dose, one entry** (A-39; BUG-211, BUG-212)
  - History deletes an extra („נוספת“) entry: „מחק את הרישום“, journaled; „הרישום נמחק“ / Undo „הרישום הוחזר“.
  - The extra-dose sheet says „המנה של השבוע כבר נרשמה: …“ when this week's dose is already marked.
  - `T738ExtraEntryTest` (red first), local beta 1.9.8 (run 123).
- [x] **T739 Icons in the main bar** (A-40, amends 014 FR-V10; owner 2026-12-11)
  - Every tab: icon above its name; Progress = bars; ≥ 1.5 font scale as before.
  - Goldens re-recorded (the docked change bar and the „הראה לי“ walk show the bar), local beta 1.9.8 (run 124).
