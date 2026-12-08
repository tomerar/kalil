# Tasks: charts you can read, analysis you can trust (015) → v1.9.6

**Inputs:**
- [spec.md](./spec.md): P18, FR-D01…D43, SC-D1…D8;
- [plan.md](./plan.md), [gaps.md](./gaps.md), [ux-flows.md](./ux-flows.md), [copy.md](./copy.md);
- [qa-flows.md](./qa-flows.md): F85–F90;
- [mockups.html](./mockups.html) and [`screens/`](./screens/);
- [research.md](./research.md).

**Status:** ready after 1.9.5 is merged to `main` and the public release is out. Builders never wait (CLAUDE.md):
- an open point takes the recommended option;
- it is logged in `ops/questions.md` ("assumed, to confirm");
- it is asked once, at the end.

The open points are spec › Clarifications › Assumed #1–#5.

**Rules**
- **No schema or backup change.** If a task seems to need one: stop, log it, and take the no-schema route. kalil-migration only proves nothing changed (F90).
- **Pure logic in `:core`, test-first:**
  - `WeightPace`, `GoalDate`;
  - the `ChartSeries` additions;
  - the summary rule.
  - **Reuse:** `TargetCalculator.MAX_WEEKLY_LOSS_FRACTION`, `AdaptiveTdee.WINDOW_DAYS`, `ChartSeries.ticks`, `WeightTrend`, `ConfirmedWeights`, and the existing reason parser.
  - Log red → green in `ops/build-log.md` under "## v1.9.6 (015)".
- **The 014 chart tests stay green:** T669, T670, O2, ChartRange, ChartFullOpenDay, the R-02 falling line. Tests that change on purpose are listed in the commit body (§2.3 of the plan names them).
- **The mockups bind for look; the spec wins for rules.** Log every deviation.
- **UI:** P1–P18, design-system §R, and kalil-screen:
  - he/en, RTL with an LTR plot;
  - 200 % font, TalkBack, 48 dp;
  - light/dark;
  - per-keystroke typing where there is a field.
- **Goldens:** re-recording is expected for every chart. List each one with its reason; never re-record to hide a bug.
- **Commits:** one task = one commit with its id, `[skip ci]`, the local gate (D-50).

## Phase 0
- [ ] **T700 STEP 0**
  - **Goldfish:** an EGM review (fresh context) of spec, plan, gaps, ux-flows, copy, tasks, qa-flows and mockups.html. Accepted findings go to spec › Amendments (binding); the review goes to `docs/reviews/`.
  - **Re-check** every file:line in gaps.md and plan.md against `main` after 1.9.5, and mark each "re-checked T700". In particular, confirm:
    - 1.9.5 #2 (first week from stored days);
    - #7 (the trend carried to today);
    - #12 (consistency bars) are on `main`.
  - **Baseline:** record the 1.9.5 Macrobenchmark numbers for scrub and Progress scroll (SC-D5).
  - **Assumptions:** log spec Assumed #1–#5 in `ops/questions.md`.

## Phase 1 — library and `:core`
- [ ] **T701 Vico 3.4.0** (plan §1)
  - A version-only bump. The API check is done (spec A-25); look for the 3.4.0 number-formatting change wherever Kalil uses a Vico default formatter.
  - The chart suite is green; golden diffs are reviewed and listed.
  - The API changes are logged.
  - **Fallback:** stay on 3.3.1 and log it.
- [ ] **T702 `summary` min/max over LOGGED days** (FR-D06, plan §2.3)
  - Test-first: FASTED never sets min; FASTED only → null.
  - Update the intentionally changed `ChartSeriesTest` / T670 tile assertions.
- [ ] **T702b `ChartTopic.MICRO` plumbing** (A-11)
  - The topic, `DayInput` path, the read-only DAO query, the `load` branch, and every `when (topic)` including `SummaryTiles` and `fullGoal`. No UI yet (T715 places it).
- [ ] **T703 The grow: measure first** (FR-D07, A-23, plan §2.4)
  - From the T700 grow baseline: under 5 % janky → keep the 1.9.4 grow; else the clip reveal (logged). Either way a `buildModel` counter test: no per-frame rebuild on scrub, selection or pan.
  - T669 reduce motion, BUG-162 and the stagger stay green.
- [ ] **T704 `WeightPace`** (FR-D20, D23, plan §4.1)
  - Test-first: thin data; 6 weigh-ins in 14 days; gaps; a flat tail after 1.9.5 #7; the slope sign; percent; `tooFast` with both windows.
  - Assert `WINDOW_DAYS == AdaptiveTdee.WINDOW_DAYS`.
- [ ] **T705 `GoalDate`** (FR-D22, plan §4.2)
  - Test-first, every case listed in plan §4.2, including the snap, the cap and the date counted from the last weigh-in (A-29).

## Phase 2 — look (every chart)
- [ ] **T706 Look: height, grid, unit, band, crosshair** (FR-D01…D05, plan §2.1–2.2)
  - Card 220 dp and full view 300 dp. The band as an underlay `Decoration` (A-24), the full-view legend row (A-28), the dark check (A-33).
  - Grid at 50 %, with none near the goal.
  - The unit over the axis; the calories band; the crosshair on every topic.
  - The new strings (`unit_steps`, `unit_times`, `chart_band`).
  - Re-record the chart, progress and area goldens.

## Phase 3 — full view
- [ ] **T707 Zoom and pan in the full view** (FR-D10, D12, D13, A-22, A-32, plan §3.1: a `ChartWindow`, our own pinch/pan, Vico scroll and zoom stay off)
  - Fit = 1.9.4 behaviour.
  - Zoomed: drag pans day by day with a tick, long-press scrubs, double-tap resets, the „הכל“ chip; never past today.
  - The axis refits to the visible window; labels refit; haptics at the limits.
  - **UI tests:** gestures in he and en; R-02 (initial scroll at the end); a range change resets the zoom.
- [ ] **T708 Landscape full view and saved state** (FR-D11, SC-D6)
  - The landscape layout.
  - Rotation keeps the topic, range, selection and zoom (UI test).
  - Goldens: full calories and full weight, landscape, he/en.

## Phase 4 — weight analysis
- [ ] **T709 Pace and date on Progress › Weight** (FR-D21, D22, D23)
  - The 4th tile „קצב“. The date line and the too-fast line inside the card, „איך חישבתי“ as a 48 dp text button (A-30).
  - The date line under the chart in all six `GoalDate` states.
  - The too-fast line.
  - De-duplicate `NewLow` (gaps G-17).
  - `WeightPace` is computed in `ProgressViewModel.build()` (A-1).
  - Goldens for each state.
- [ ] **T710 The date on the Weight area** (FR-D22, amends FR-V23)
  - The line under „הדרך ליעד“.
  - Update the FR-V23 text in 014 spec with a pointer to D-112.
  - Remove or adjust any test that asserted "no date" on the road; list it.
- [ ] **T711 The „איך חישבתי“ sheet + the Weight full view tiles** (FR-D24, D25)
  - The method page rows and `MethodConstantsTest` entries for the new constants (A-16).
  - The sheet with his numbers, and the capped line.
  - The link to „איך קליל מחשב“.
  - 6 tiles.
  - The `chart_a11y_weight` summary.

## Phase 5 — bar topics
- [ ] **T712 Energy balance** (FR-D31, D32, plan §4.3–4.4)
  - `ChartSeries.energy` test-first.
  - Reuse `Reason.parse` (`WeeklyTarget.kt` ~224); no new parser (A-15).
  - The dashed step line with its card-coloured halo (A-26), from learned weeks only; the tile „מאזן משוער“ (A-27) and its sheet.
  - **SC-D3:** a test that no text node holds "burned"/„שרפת“, and no Health Connect energy is read.
- [ ] **T713 Comparison with the period before** (FR-D30)
  - `ChartSeries.previous` / `compare` test-first: each range; YEAR across January; NotEnough at the 40 % edge.
  - `HISTORY_DAYS` 800, with the load time measured (plan §3.3).
  - T713 owns every compare tile: CALORIES, PROTEIN, STEPS, WATER and MICRO.
- [ ] **T714 Calories and weight together** (FR-D33, plan §2.5, §3.4)
  - `ChartSeries.weightAt` test-first.
  - `ChartSelection` lifted, with no caller change.
  - `KalilChartPair`; one haptic per day; shared zoom.
  - The section in both full views; SC-D2 for both plots.
  - Goldens for week and quarter, he/en, light/dark, 100 % and 200 % (SC-D4).
  - The second `ChartFullViewModel` (`key = "pair"`, A-10) and one `ChartWindow` for both plots (A-22); no chips of its own (A-31).

## Phase 6 — every other chart, and close
- [ ] **T715 Movement and sparklines** (FR-D40, D41, D42)
  - `ChartTopic.MICRO`, with `KalilChart(MICRO)` in `WorkoutsCard`.
  - Delete `MovementCharts.kt` and its unused strings (grep first).
  - `WeekSparkline` today on the right (UI test he/en).
  - The `chart_a11y_full` summary and the „פתח את הטבלה“ action on every card (FR-D14, SC-D7).
- [ ] **T716 QA gate and release 1.9.6**
  - **kalil-qa:** F85–F90, the seven shapes.
  - **Macrobenchmark** (SC-D5) against the T700 baseline.
  - **Reviews:** a fresh review, ponytail, Design critique + accessibility review on the after screenshots, and EGM drift.
  - **SC-D8:** the function table shows nothing is lost.
  - **Docs:**
    - `docs/design-system.md` §R + P18;
    - CLAUDE.md Current state;
    - `ops/questions.md` (ask Assumed #1–#5 in one round at the end);
    - the roadmap.
  - **Release:** a local beta via kalil-release (`ops/local-release.md`). The public release only through Actions › release, by the owner (D-92).
