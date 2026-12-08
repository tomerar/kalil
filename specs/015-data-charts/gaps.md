# Gaps: the 1.9.4 charts against the 015 target

**Base:** `main` at e0cbbddb (1.9.4 merged). Line numbers are approximate (~) and will drift once 1.9.5 merges. T700 re-checks every one of them.
**Pictures:**
- **Before:** the 1.9.4 goldens, copied to [`screens/before/`](./screens/before/).
- **After:** the mockups in [`screens/after/`](./screens/after/) and [mockups.html](./mockups.html).

**Read this first, builder:**
- **Every gap below has three parts:** what is on screen now (with the picture), the code that causes it, and what 015 changes. The FR ids point into [spec.md](./spec.md).
- **1.9.5 fixes, already done.** The 1.9.5 fix pass (branch `fix-1.9.5`, T693) handles acceptance findings #2, #7, #12, #14, #15, #16 and #26:
  - the first week;
  - the weight trend carried to today;
  - the consistency bars;
  - the `readout_bucket` plural;
  - the bucket count;
  - the Water row;
  - the O-2 label.
- **Don't redo them.** If one of them is not on `main` when you start, stop and log it.

## A. Look

### G-01 The plot is short
- **Now:**
  - The card plot is 170 dp plus a 24 dp label band, about a fifth of a phone screen (`before/chart_calories_month_light_he_100pct.png`).
  - The full view is 220 dp (`before/chart_full_calories_light_he_100pct.png`), where the range chips and the readout take as much height as the plot.
- **Code:** `KalilChart.kt` ~756 `PLOT_HEIGHT = 170.dp`; `ChartFullScreen.kt` ~508 `FULL_PLOT = 220.dp`.
- **015:**
  - 220 dp on the card;
  - 300 dp in the portrait full view;
  - in landscape, the height that is left (FR-D01).

### G-02 The grid competes with the data
- **Now:**
  - The guidelines are 1 dp solid `outlineVariant`, at full strength.
  - The time axis line is the same colour.
  - In the calories picture the 2,000 gridline runs right through the goal line.
- **Code:** `KalilChart.kt` ~343 `grid = rememberLineComponent(Fill(outlineVariant), 1.dp)`.
- **015:**
  - guidelines at 50 % alpha;
  - the zero / base line stays at full strength;
  - a guideline closer than 8 dp to the goal line is not drawn (FR-D02).

### G-03 The axis has no unit
- **Now:**
  - The right axis reads „3,000 · 2,000 · 1,000 · 0“ with no unit.
  - The unit appears only in the readout above.
  - On steps you can't tell 15,000 of what.
- **015:** a small unit label above the top tick: „קק״ל“, „ק״ג“, „צעדים“, „גרם“, „מ״ל“ (FR-D03).

### G-04 The target is a line only, though "near the target" is a range
- **Now:** calories draw one goal line, while the full view counts „ימים קרובים ליעד“ as ±10 % of each day's target (`ChartSeries.okCalories`, ~245). The band you're counting is invisible.
- **015:** a light band from 90 % to 110 % of today's target on the Calories chart only, behind the bars (`HorizontalBox`), with its own legend line (FR-D04).

### G-05 The crosshair is on weight only
- **Now:** a selected weight day shows a vertical line. A selected bar day only dims the other bars (`KalilChart.kt` ~479-488 `persistentMarkers` for WEIGHT only).
- **015:**
  - one crosshair on every topic and on the pair chart (FR-D05);
  - the 30 % dim stays.

### G-06 The full view shows "lowest 0 kcal"
- **Now:** in `before/chart_full_calories_light_he_100pct.png` the tile „הכי נמוך“ reads **0 קק״ל**. A FASTED day counts as a 0-kcal day in `ChartSeries.summary` (~220-230), so the lowest is always 0 once he fasts once. That reads as an error.
- **015:** min and max are taken over LOGGED days only. FASTED days still count in the average and in "days near the target" as they do today (FR-D06).

### G-07 Duplicate steps chart on Movement
- **Now:** `before/area_movement_light_he_100pct.png` shows the steps `KalilChart`. Below it, inside `WorkoutsCard`, the old `MovementHistory` draws steps again (`MovementCharts.kt` ~55-101, called from `WorkoutsCard.kt` ~82). It has:
  - a left axis;
  - `d/M` labels;
  - unknown days drawn as 0 bars;
  - its own goal style.
  It breaks FR-G02/G03.
- **015:**
  - the duplicate steps chart is removed;
  - the micro-workouts chart becomes a `KalilChart` with topic `MICRO` (count per day, no goal);
  - `MovementCharts.kt` is deleted (FR-D40).

### G-08 Small charts that still run in reading direction
- **Now:** `WeekSparkline` (`WeekSparkline.kt` ~31-60; water card, steps sheet) mirrors in Hebrew, putting the newest point on the left (`before/water_sheet_light_he_100pct.png`, `before/tile_sheet_steps_light_he_100pct.png`). This goes against R-02 / D-106.
- **Note:** `ConsistencyBars` is fixed in 1.9.5 (#12).
- **015:** `WeekSparkline` always puts today on the right (FR-D41).

### G-09 The Vico model is rebuilt every animation frame
- **Now:** `KalilChart.kt` ~470 `remember(points, topic, grow.value, …)` builds a new `CartesianChartModel` for each frame of the 300 ms grow. That is harmless on a 7-bar week, but costly on a 365-point year and with the pair chart.
- **015:** the model is built once per data change. The grow uses Vico's own animation, `CartesianChart` `animationSpec` with the model interpolator. FR-G08 (stagger, no bounce, reduce motion) stays (FR-D07).

## B. Analysis

### G-10 No pace
- **Now:** Progress › Weight shows the trend and the change over 7 and 30 days (`ProgressScreen.kt` ~500-519). No kg-per-week number exists anywhere. `TargetCalculator.weeksToGoal` is used only in onboarding.
- **015:** `:core` `WeightPace` gives the least-squares slope of the trend over 21 days, in kg a week and as a % of body weight (FR-D20, D21).

### G-11 No projected date, and 014 forbade one
- **Now:** FR-V23 (014) says „הדרך ליעד“ has "no date, no forecast".
- **Owner, 2026-12-08:** show the projected date always, as a date.
- **015:**
  - `:core` `GoalDate`, test-first, with a kind fallback line when no date can be computed honestly;
  - shown under the weight chart on Progress, in the Weight full view and under „הדרך ליעד“;
  - amends FR-V23 (D-112, FR-D22…D24).

### G-12 No comparison with the period before
- **Now:** nothing.
- **015:**
  - a tile „לעומת 30 הימים שלפני“ in every bar topic's full view (FR-D30);
  - bar topics load 800 days instead of 400 so a year can be compared with the year before (`ChartFullViewModel.kt` ~152 `HISTORY_DAYS`).

### G-13 The expenditure estimate is computed but never drawn
- **Now:** `AdaptiveTdee` writes `target_history.estimatedTdee` every Sunday (`WeeklyTarget.kt` ~73-99; the reason string ~205, parsed by `Reason.parse` ~224). It appears only as text in „איך נקבע היעד“ (`ProgressScreen.kt` ~603-660, `burn(v)` ~745).
- **015:**
  - a dashed step line „הוצאה משוערת“ on the Calories full view, from the first learned week;
  - a tile „מאזן משוער“ (FR-D31, D32; A-27).

### G-14 Calories and weight are never seen together
- **Now:** the two charts are on separate topics; to compare a week you switch back and forth.
- **015:** a section „קלוריות ומשקל יחד“ in both full views: two stacked plots on one time axis with one crosshair and one readout (FR-D33). There is no dual axis (D-114).

## C. Interaction

### G-15 No zoom, no pan, no landscape layout
- **Now:**
  - Zoom and scroll are off (`KalilChart.kt` ~505-506), per D-106.
  - The app doesn't lock orientation (the manifest has no `screenOrientation`), so in landscape the full view is the portrait column, stretched.
- **015:**
  - the full view only gains pinch zoom, pan and a landscape layout (D-115, FR-D10…D13);
  - the card stays fixed.

### G-16 TalkBack hears the average only
- **Now:** `chart_a11y` = topic, range, the summary number, the target (`KalilChart.kt` ~234-247).
- **015:**
  - The summary adds the lowest, highest and latest values. On weight it adds the pace and the date sentence.
  - A custom action „פתח את הטבלה“ opens the full view at the table.
  - The pair chart reads both values (FR-D14).

## D. Consistency issues found on the way (small, fixed while touching the code)
- **G-17:** the milestone line „הכי נמוך עד עכשיו“ is built twice (`ProgressScreen.kt` ~393-403 and ~490-497). One function stays (T709).
- **G-18:** the weekly summary's "days on target" means floor..target (`WeeklySummaryStats.kt` ~41), while the chart's means ±10 %. **Not changed in 015.** The two count different things and have different names on screen. Logged in Out.
- **G-19:** the 014 spec FR-G03 says weigh-in dots are 35 %. The code draws solid 9 dp dots since BUG-174 (O-2, the owner's request). 015 corrects the spec text to the code, and the dots don't change.

## Re-checked T700 (2026-12-08, on main 0d21c468 with 1.9.5)
Every file:line below and in this document was re-checked against the 1.9.5 code (re-checked T700). Lines that moved
more than ±10 (A-67): `chart_a11y` `KalilChart.kt:214-221`; `PLOT_HEIGHT` `:767`; the grid `:349`; the model build
`:481`; `persistentMarkers` `:490-499`; `crosshairMarker` `:606-611`; `buildModel` `:643-693`; `FULL_PLOT`
`ChartFullScreen.kt:522`; `HOW_TARGET_INDEX` `:518`; `SummaryTiles` `:273-328`; `HISTORY_DAYS`
`ChartFullViewModel.kt:152`; `ChartSeries.summary` `:239-249`; `okCalories` `:264`; `ticks(maxTicks)` `:283`;
`Summary` `ProgressScreen.kt:513-532`; `NewLow` `:393-404` and `:502-510`; `TopicChartCard` `:302-334`; `burn`
`:758`; `GoalRoad` `AreaScreens.kt:419`; the area charts `:255`, `:574`; `Reason.parse` `WeeklyTarget.kt:224`; the
estimate rows `:73-99`, the reason `:205`; `ChartFullDest` `Routes.kt:117`; `WeekSparklineTest` `:18-19`.
1.9.5 on main: #2 = BUG-176 (`ChartSeries.firstWeek`), #7 = BUG-181 (`ChartSeries.lastTrend`, a readout; the trend
still ends at the last weigh-in, A-35), #12 = BUG-186 (consistency bars) — all present.
