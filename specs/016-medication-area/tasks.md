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

The open points are spec §8 Assumed #1–#6. **The exception is data loss, security or medication safety:** take the safer option, then continue.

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
- [ ] **T720 STEP 0**
  - **Goldfish:** an EGM review (fresh context) of spec, plan, gaps, screen-map, ux-flows, copy, tasks, qa-flows and the screens. Accepted findings go to spec › Amendments (binding); the review goes to `docs/reviews/`.
  - **Re-check** every file:line in gaps.md, plan.md and code-facts.md against `main`, and mark each "re-checked T720".
  - **Labels:** re-open the Mounjaro and Wegovy US Prescribing Information §12.3 and the Medication Guides. Confirm the half-life, bioavailability and Tmax in spec FR-MA71, and the red flags in copy §H. Write `docs/medication-method.md`: the model, constants, sources with URL and date, and "what it is not" (like `docs/nutrition-method.md`). **If a label number differs, take the label's number and log it.**
  - **Assumptions:** log spec §8 Assumed #1–#6 in `ops/questions.md`.
  - **Baseline:** record the Macrobenchmark for opening the Weight area (plan §9).

## Phase 1 — data
- [ ] **T721 Schema 7** (FR-MA120, plan §2.1)
  - The entities, `MedHungerEntity` + DAO, `MIGRATION_6_7`, `VERSION = 7`, the exported `7.json`.
  - `MigrationTest` 6 → 7 with module data and the 1 → 7 chain; `FROZEN_V7_SHA256`.
- [ ] **T722 Backup 5** (FR-MA121, plan §2.2)
  - `CURRENT = 5`, the 4 → 5 converter, `MODULE_KEYS` + `medHunger`, `carriesModule`, `EnumTolerance`.
  - The fixture `backup-v5.json`; the contract row.
  - Tests: v1…v5 fixtures, round trip, REPO scope.
- [ ] **T723 Repository and journal** (FR-MA103, MA105, MA106, MA122, plan §2.3)
  - `JournalTables.MED` += medication, med_hunger.
  - Journaled: `saveMedication` and `endMedication`.
  - New: `answerDue`, `setSupply`, `boughtPack`, `backfillMg`, `saveHunger`.
  - Snapshot `doseMg`.
  - `INSTRUCTIONS_MAX = 1000`; no silent cut reachable from the UI.
  - Undo tests for each new write (`MedUndo.Rows` exact).

## Phase 2 — `:core` (test-first)
- [ ] **T724 `MedWeek`** (FR-MA20…MA34, MA40, plan §3.1)
  - Every listed case, including DST, the night case, early, late, skipped, unmarked expiry, daily, and the rank.
  - `MedCard` stays until T733 removes its last caller.
- [ ] **T725 `DoseLevel` + `docs/medication-method.md` constants test** (FR-MA70…MA73, plan §3.2)
- [ ] **T726 `Supply`, `MedHunger`, `DosePeriods`, `LearnPick`** (FR-MA63…MA65, MA83, MA77, MA79, MA92, plan §3.3–3.6)
- [ ] **T727 `MedReminderPlan`** (FR-MA50…MA57, plan §5.1, §5.6)
  - The whole table, the 22:00 cap, quiet hours, off ranges, early mark, two medications, DST.

## Phase 3 — reminders and navigation
- [ ] **T728 Planner, channel, actions** (FR-MA51…MA60, plan §5)
  - The `medication_quiet` channel (created and deleted with the module, `ModuleState.syncChannel`).
  - `NotificationKind.MEDICATION_EVE` and the gate.
  - The EVE posts; the three actions (`ACTION_SKIP`); „אחר כך“ = cancel only; the follow-up replaces the first.
  - The new content (copy §E) and the task date in words.
  - The upgrade re-plan (§5.5).
  - Tests: `F91…`, `NotificationIdsTest`, `F56MedChannelTest` extended.
- [ ] **T729 Every notification opens the area** (FR-MA03, MA04, plan §5.4)
  - `ACTION_OPEN_MED` + target.
  - `KalilApp` builds the back stack Today › More › area (› Tools).
  - `SettingsSection.MEDICATION` routes to `MedDest`; Settings keeps only the switch.
  - UI test SC-MA4.

## Phase 4 — the area (kalil-screen)
- [ ] **T730 Colour, hero, ring, rows, pill, change bar** (FR-MA02, MA10…MA14, MA20…MA35, MA110…MA113)
  - `AreaRoles.med` (light/dark, contrast measured and logged), the More tile, `MedAreaScreen`, `MedHero`, `WeekRing` (centre test), `MedRows`, the bottom pill.
  - The area change bar (G-9).
  - The confirm morph (FR-MA45).
  - Goldens per plan §8 (hero, tile).
- [ ] **T731 Mark sheet and site grid** (FR-MA40…MA47)
  - Chips, pickers, `SiteGrid` (arms on/off), the target subtitle, early/late/skip.
  - The supply line + „קניתי עט“ (FR-MA63…MA66).
  - Goldens.
- [ ] **T732 Charts** (FR-MA70…MA80, plan §6)
  - `KalilChart` `bands` + `marks` (byte-identical without them).
  - `LevelChart`, the tabs, both How sheets, the per-period lines, the hint row.
  - TalkBack summaries + tables.
  - The SC-MA6 grep test.
- [ ] **T733 Feel, hard day, knowledge; Today cleanup** (FR-MA81…MA93, MA01)
  - `FeelSheet` (hunger, body, the revealed help, red flags with `ACTION_DIAL`), `LearnSheet`.
  - Move `ProteinGapChips` and `LowIntakeText` into the area.
  - Remove the Today card, hero extras and close-day line (plan §4.4).
  - SC-MA1 tests and goldens (Today with the module on = off).
- [ ] **T734 Tools and the form** (FR-MA94…MA97, MA100…MA106)
  - `MedToolsDest` with the 8 rows: History (with late answers and corrections, the schedule-change lines), Sites, Symptoms table, Hunger table, Tasks (edit/delete), Summary, My medications (end with confirmation, supply fix, reorder), Reminders.
  - The 3-step form, ingredient prefill, the mg field, counters, the backfill question.
  - Remove `MedicationScreen`, `MedicationPlace` leftovers, `week4Offer`, the WalkingBar use, and unused strings (grep and lint first; list them).

## Phase 5 — close
- [ ] **T735 Copy and nothing lost**
  - All he/en strings from copy.md.
  - `MedCopyTest` (banned words).
  - [screen-map.md](./screen-map.md) Test column filled: every row has a test or a manual case (SC-MA2).
- [ ] **T736 QA gate and release 1.9.7**
  - **kalil-qa:** F91–F97 in seven shapes, plus F46–F53 re-run (the 1.8 module flows stay green or are replaced, and listed).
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
