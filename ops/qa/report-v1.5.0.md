# QA report — v1.5.0 (006 Phase 27, T500–T510), 2026-11-30

**Recommendation: ready for T511** (fresh-context review, EGM drift, the release checkpoint). Open S1/S2 from this
session: 0. Two owner actions remain before the bank first ships: approve `data/food-bank/REVIEW.md` (FR-B03) and run
F35 U2 on the phone.

## Scope
- F34 bank and search (T500, T501, T504, T507), F35 usual now / repeat / dismiss / Today (T502, T504–T506),
  F36 promotion, learning, backup (T503, T507, T508); credits (T509).
- Touched screens: Add food (new order, „עכשיו בדרך כלל“, „כמו אתמול“ row, „שלך“ / „בסיסי“ / „עוד בסיסיים“, usual
  amounts, ⋮ „אל תציע“, bank source line in the amount step), Today (usual-now chips in the meal in state NOW), My
  foods (⋮ „הצע שוב“, the form's source line), the ingredient picker (bank foods by value), Settings › מתקדם (the „לא
  מוצעים“ list, About › „נתוני מזון“).
- Data: 246 foods (237 Israeli National Nutrition Database, 9 USDA SR Legacy), asset `food-bank.json` 82 KB; no Room
  change (schema 3 frozen), no backup format change, no new network call.

## Coverage
`qa_coverage.py --check`: **449 / 449 (100 %)**, 0 missing (F34–F36: 39 cases; F35 U2 is the device step in
`ops/manual-tests.md` › QA pass 1.5.0).

| Flow | Good | Bad | Mixed | Edge | Interruption | Recovery | First-time |
|---|---|---|---|---|---|---|---|
| F34 | G1–G4 | B1–B2 | M1 | E1–E3 | I1 | R1 | U1 |
| F35 | G1–G4 | B1–B2 | M1 | E1–E3 | I1 | R1 | U1, U2 (owner) |
| F36 | G1–G2 | B1–B2 | M1 | E1–E3 | I1 | R1–R2 | U1 |

## Tap budgets (SC-B3, A-12, A-19; from the meal header "+", typing not counted)
| Action | Budget | Counted at 100 % | Counted at 200 % | Test |
|---|---|---|---|---|
| A bank food never logged ("apple": +, the row, Log) | 3 | 3 | 3 | `T504AddFoodBankTest.F34_G1 SC-B3 …` |
| Usual now from Add food (+, the row's +) | 2 | 2 | 2 (on screen without scrolling) | `F35_G2`, `F35_E3` |
| The Today chip | 1 | 1 | 1 | `T506UsualChipsTodayTest.F35_G3 …` |
| Repeat yesterday from Add food (+, „כמו אתמול“) | 2 | 2 | — | `T505RepeatYesterdayTest.F35_G4` |

## Search quality and speed
- SC-B1: 40 fixed queries (Hebrew and English, each naming its variant: final letters, niqqud, ASCII ' and ", ״/׳,
  full/defective spelling, a missing space, a hyphen, English words) → the right food in the top 3, 40/40 (bank only,
  fresh install).
- F34_E2 (A-25): 1,000 library rows + 246 bank foods, index built and one query per run, warm-up, median of 20:
  **4.59 ms** (limit 100 ms, ×3 on CI).

## Regression-first
| Fix | Test | Red on 1.4.4 | Green |
|---|---|---|---|
| A-1 learn() rewrote a per-100 g / bank-linked row | `T503LearnRegressionTest.F36_B1 …` (2) | "expected: 52.0 but was: 90.0" | ✅ |
| A-3 learn() never linked its item to the row | `T503LearnRegressionTest.T503 a plain learned row …` | "expected not to be: null" | ✅ |
| A-14 manual entry never learned | `T508ManualLearnsTest.T508 a manual entry is remembered …` | "missing (1): Mom's soup" | ✅ |

## Bugs found while building
| Source | Sev | Status |
|---|---|---|
| „תפ“ ranked „פירה“ (an alias) above „תפוח“ (a name) at the same level | S3 | fixed: a name beats an alias (FoodSearchTest) |
| Add food's search index collected the DAO on `Dispatchers.Default` and outlived its database in tests | S3 | fixed: only the CPU work moves to Default |
| „(data.gov.il)“ closing parenthesis on the wrong end in Hebrew | S3 | fixed: an RLM after it (screenshot read) |
| Settings list: the name touched the ↻ icon | S4 | fixed: 12 dp gap |
| The new "Search foods" placeholder leaked into My foods (shared string) | S3 | fixed: a separate string; My foods unchanged (golden) |
| Architecture test B4: two new classes referenced `LibraryFoodDao` | S3 | fixed: they read through `LibraryRepository` |
| A mechanical T506 edit dropped the NaN guard on Today's drink kcal (`roundToIntSafe`) | S3 | fixed before the gate (guard restored) |

## Gate (fresh, `--rerun-tasks`, daemons stopped first)
- Step 1 `clean ktlintCheck detekt lint :core:test :app:testDebugUnitTest --rerun-tasks`: **green** — core 595/595,
  app 1303 (1 skipped, 0 failed), lint 0 errors / 65 warnings, ktlint + detekt clean. Earlier runs of the same step:
  one stopped on ktlint/detekt (fixed), one on `FoodWriteArchitectureTest` (fixed), one with 1 failure under load —
  `T404DeleteAnyWayTest.F23_U1 F24_U1 … swipe hint …` ("found 1 node … 'Got it'"): alone 10/10 green, and the whole
  step re-run green.
- Step 2 `-p buildSrc test --rerun-tasks`: 17/17 (ClaudeInstructions 5, FoodBank 12).
- Step 3 `:app:verifyRoborazziDebug :app:assembleDebug`: **green** — 1303 tests, every golden matches; the debug APK has
  `assets/food-bank.json` (82,055 bytes). An earlier step-3 run had 2 load failures (`F23EditDeleteFlowTest.F23_U1
  Hebrew at 200 percent …`, `T414DrinksTodayTest.F26_U1 Hebrew …`, both "could not find any node" on performScrollTo):
  alone 1/1 and 5/5 green; the step re-run green.
- `FROZEN_V3_SHA256` (MigrationTest) green; no Migration; backup goldens unchanged (BackupFixtureTest green).

## Screenshots (he/en × light/dark × 100/200 %, touched screens only)
New: `add_food_usual`, `add_food_search`, `today_usual_chips` (h1600dp), `my_foods_form_bank`,
`settings_dismissed_foods`, `about_food_data`. Re-recorded: `add_food` (the A-12 order). Read at native size (Hebrew):
`add_food_usual_light_he_100pct`, `add_food_usual_dark_he_200pct`, `add_food_search_light_he_200pct`,
`today_usual_chips_light_he_100pct`, `my_foods_form_bank_light_he_100pct`, `settings_dismissed_foods_dark_he_200pct`,
`about_food_data_light_he_200pct`, `about_food_data_dark_he_100pct` — RTL, „…“ quotes, „קליל“ never spelled otherwise,
nothing clipped.

## Risks
- **R35** wrong bank values: generator rejects density, A-18 tolerance, missing he/en, reused ids, brands; source shown
  on every bank food; owner review of `REVIEW.md` open.
- **R36** suggestions push foods he cuts down: „אל תציע“ on Add food and Today (with Undo), never on SNACK while the
  craving chip shows, never during a fast / cut-off / Sick / Break; restorable in My foods and Settings.
- **R37** stale data: generic foods only, `source_updated` kept per row.
- **R01** no schema or backup change. Dismissals are device-only (lost on a reinstall — known limit, A-10).

## Not verified on a real phone (owner)
- F35 U2 — a meal day of real use (`ops/manual-tests.md` › QA pass 1.5.0).
- FR-B03 — approve `data/food-bank/REVIEW.md` (ops/questions.md, open).

## Known issues for the changelog (T511)
- Claude's SKILL baseline may differ from the bank's values (A-26).
- "אל תציע" is kept on this phone only; a reinstall forgets it (A-10).
- Edit-sheet corrections still don't update the library (A-14, out of scope).
