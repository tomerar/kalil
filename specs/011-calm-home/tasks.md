# Tasks: calm home, safe changes (011) → v1.9.0

**Status**: Ready after two gates: (1) the owner approves the mockups (T600, OQ-6); (2) STEP 0, an EGM Goldfish review of
spec + plan + tasks (artifacts in `docs/reviews/`). **Starts only after 1.8.1** (`specs/010-launch-readiness/`) is released. The accepted findings go into `## Amendments`, which is
binding.

**Rules**
- **Schema 5 → 6, additive:** CREATE TABLE `change_journal` + indices only, `MIGRATION_5_6` + test,
  `FROZEN_V6_SHA256`. Schema 5 stays frozen. Backup format is unchanged (the journal is device-only, FR-H45).
- **Journal first, UI second:** no screen moves until every write goes through `ChangeWriter` (T601–T603), and the
  architecture test (R61) is green.
- **Regression-first:** before a function moves off Today, a UI test pins its 1.8 behaviour and tap count; the same
  test then runs against its 1.9 place (SC-H4).
- Pure logic (journal summaries, reverse preconditions, tray totals) lives in `:core`, test-first.
- UI per P1–P14 and `kalil-screen`: he/en, 200 %, TalkBack, 48 dp, RTL, „…“ quotes.

**Order:** T600 → T601 → T602 → T603 → T604 → T605 → T606 → T607 → T608 → T609 → T610 → T611 → T612 → T613 → T614.

- [ ] **T600** Mockups (OQ-6): home, Food area, meal tray, change bar (both states), Today's changes sheet, in light,
  dark and he/en, at 360 dp and 200 %. Owner approves before T604.
- [ ] **T601** `:core` `ChangeJournal` model + `Revert` rules (precondition, group, revert-of-revert = redo) +
  summary rendering inputs. Test-first, with a property test for reverse ∘ apply = identity (SC-H2).
- [ ] **T602** Schema 6: `change_journal` entity/DAO, `MIGRATION_5_6`, migration test, exported `6.json`, frozen
  hash. Not in Kalil's backup file or the data repo (FR-H45). Android Auto Backup carries the whole DB file, so the
  journal goes with it like every other table (pruned at 30 d); D-88 records this.
- [ ] **T603** `ChangeWriter`: one writer wrapping `DataMutex` + transaction. Route every user-visible write (G-5
  inventory: food, items, water, weight, workouts, day state, med doses and side effects, notification receivers,
  the Claude outbox, Health Connect) through it. Architecture test: no DAO write outside `ChangeWriter`. The existing
  `UndoEvent`s become journal groups.
- [ ] **T604** Remove swipe-delete (`EntryRow`, `WaterCard`) and the gesture hint. Add the lint/test guard (FR-H51).
  QA F60 diagonal-scroll test.
- [ ] **T605** Change bar (FR-H42) as a shared scaffold slot above the bottom bar; restored-row highlight; TalkBack
  live region.
- [ ] **T606** Today's changes sheet (FR-H43/H44): day picker, „רק מחיקות“ filter, revert/redo per row, "changed
  since" path. Recently deleted becomes an entry in More.
- [ ] **T607** Daily pruning of the journal (30 d) in `DailyChecksWorker`; the post-restore line (FR-H45).
- [ ] **T608** Food area (H3): day sections, compact rows, header-only day swipe, calendar merge, ItemEditor „מחק“,
  selection mode. Move every Today food function (function table), each pinned by its regression test.
- [ ] **T609** Meal tray + stay-in-flow + multi-select "+" (H4); the 10 `popBackStack(TodayRoute)` routes return to
  their origin only on „סיום“.
- [ ] **T610** Water area (OQ-2 (a): its own screen), plus area entry points for weight, movement and medication (P13 gate).
- [ ] **T611** New home (H1): hero, area cards with one quick action each, one status line + sheet, backup banner,
  footer, FAB. Remove all entry rows from home.
- [ ] **T612** Bottom bar Today · Food · Progress · More (H2); More holds Claude, Settings, Recently deleted, Water,
  Weight, Movement, Medication. Deep links and notification routes (FR-H12). Predictive back.
- [ ] **T613** "What moved" card + 3-step coach mark (H7); copy en/iw; `CopyLintTest`.
- [ ] **T614** Checkpoint: full gate (build, tests, lint, screenshots he/en/dark/200 %), QA F60–F65 in seven shapes,
  tap-budget tests (SC-H3), benchmark (SC-H5), EGM drift report, release v1.9.0 (`kalil-release`).

## QA flows (to detail in qa-flows.md)
- **F60** Diagonal and fast scrolls over 20 entries: nothing is deleted.
- **F61** Delete → leave the screen → kill the app → reopen → the change bar or history shows it → undo → redo.
- **F62** Undo an older change while newer ones exist; undo a change whose row was edited since (the "changed since"
  path).
- **F63** A 4-item meal through search + multi-select; Back halfway: nothing is lost.
- **F64** Notification „נלקח“ / quick drink / Claude import appear in history with their source and are reversible.
- **F65** First-time: a stranger finds Food, finds yesterday's lunch, and restores a deleted item without help.

## Amendments
*(empty until STEP 0)*
