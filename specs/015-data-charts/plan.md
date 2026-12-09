# Plan: charts you can read, analysis you can trust (015) → v1.9.6

**Base:**
- `main` after 1.9.5 merges.
- The references below were read on `main` at e0cbbddb (1.9.4). They are approximate (~), and T700 re-checks each one against the 1.9.5 `main`.
- **Not changed:**
  - Schema 6 (`FROZEN_V6_SHA256`);
  - backup format 4;
  - DataStore keys, the data repo export and Claude's view.
- **kalil-migration** is used only to prove nothing changed (SC-D8 / F90).

## 1. Library: Vico 3.3.1 → 3.4.0 (T701)
- **The change:** `android/gradle/libs.versions.toml`, `vico = "3.4.0"` (the `compose-m3` artifact; nothing else changes).
- **Already checked (design review 2026-12-08, A-25):** 3.4.0 has no breaking changes; minSdk 24; `columnCollectionSpacing` → `groupSpacing` and `mergeMode` deprecated (unused here); number formatting of `CartesianValueFormatter.decimal` and the default `HorizontalLine`/`HorizontalBox` labels changed. 015 no longer needs Vico zoom, scroll or animation APIs (A-22, A-23).
- **Still check, against the code:**
  - renamed or deprecated APIs used in `KalilChart.kt` (`rememberShowOnPress`, `CartesianMarkerVisibilityListener`, `HorizontalAxis.ItemPlacer.aligned`, `CartesianLayerRangeProvider.fixed`, `persistentMarkers`, `ColumnProvider`);
  - the animation API for FR-D07;
  - the zoom and scroll state API for FR-D10.
  - Use Context7 (`/patrykandpatrick/vico`) or the GitHub release page. Log what changed in `ops/build-log.md`.
- **The gate:** the version bump alone, with no visual change.
  - All chart tests are green, including T669, T670, O2 and `ChartsScreenshotTest`.
  - The goldens are unchanged, or each changed one is listed with a reason. A 1 px anti-alias shift is acceptable and is listed.
- **If 3.4.0 breaks something that can't be fixed in one task:** stay on 3.3.1, log it, and build FR-D07 / FR-D10 on 3.3.1. Zoom, scroll and the animation spec exist in 3.3.1 too.

## 2. `KalilChart` (APP `ui/components/KalilChart.kt`)

### 2.1 Sizes (FR-D01)
| Constant | Was | Now |
|---|---|---|
| `PLOT_HEIGHT` | 170 dp | 220 dp |
| `ChartFullScreen.FULL_PLOT` | 220 dp | 300 dp |
| `PAIR_CAL_PLOT` (new) | — | 200 dp |
| `PAIR_WEIGHT_PLOT` (new) | — | 160 dp |
| landscape full plot | — | `maxHeight − readout row`, `coerceAtLeast(200.dp)` |

### 2.2 Grid, unit, band and crosshair (FR-D02…D05)
- **Grid:**
  - `grid` → `Fill(outlineVariant.copy(alpha = 0.5f))`.
  - The time-axis line gets its own `rememberLineComponent` at full `outlineVariant`; today it reuses `grid` (~364), A-17.
- **Gridline near the goal (A-25, verified in 3.3.1 and 3.4.0):** wrap the `step(...)` placer (`object : VerticalAxis.ItemPlacer by base`) and override `getLineValues(context, axisHeight, maxLabelHeight, position)` = the label values minus any whose pixel distance to the goal is < 8 dp (y → px from `context.ranges.getYRange(position)` and `context.layerBounds`, as `HorizontalBox` does). Its default returns `null` (= the label values).
  - The label stays; only the guideline goes. No fallback is needed.
- **Ticks:** the full view passes `maxTicks = 5` into `chartTicks(...)` → `ChartSeries.ticks(...)` (the parameter exists, ~264).
- **Unit (FR-D03):** `VerticalAxis.rememberEnd(title = unit, titleComponent = label in 12 sp muted)`.
  - With `titlePosition = BaseAxis.TitlePosition.End` (A-25, exists in 3.3.1 and 3.4.0) the title is drawn upright, centred on the axis line, above the plot. Check 200 % font and he/en in the goldens; no fallback.
  - Add `unit_steps` and `unit_times` (copy.md).
- **Band (FR-D04, A-24):** a small `BandDecoration(y = { 0.9 * goal..1.1 * goal }, box = rememberShapeComponent(Fill(area.food.container.copy(alpha = 0.6f))))` that overrides **`drawUnderLayers`**, with the y-to-pixel math of Vico's `HorizontalBox`. Not `HorizontalBox` itself: it draws in `drawOverLayers` and would tint the bars.
  - Vico draws decoration underlays before the guidelines and the layers (`CartesianChart.draw`), so the band sits behind both.
- **Energy line (FR-D31, A-26):** two `LineStroke.Dashed` lines on the same series: a 5.5 dp one in the card colour, then the 1.5 dp one in the food text tone (dash 4 dp, gap 4 dp), so it reads where it crosses a bar.
- **Legend (A-28):** the full view's CALORIES plot gets a legend row under it (goal · band · estimated burn); plain Compose, not Vico's legend.
  - CALORIES only.
- **Crosshair (FR-D05):** the existing `PlotMarks.crosshairMarker` (~595-600) is drawn for every topic (`persistentMarkers` at the selected index). Today that is WEIGHT only (~479-488).

### 2.3 Summary rule (FR-D06; `:core`, T702)
- **The change:** `ChartSeries.summary` (~220-230): `min` and `max` over points with `kind == LOGGED` and a value.
- **Unchanged:** `average`, `daysOk` and `daysCounted`.
- **Test-first:** a FASTED day doesn't set min = 0; a range with only FASTED days gives min = max = null.
- **The tests that change on purpose:** `ChartSeriesTest` cases that assert min 0 with a FASTED day. Find them, and list each in the commit body.

### 2.4 Animation (FR-D07, T703)
- **Today:** `buildModel(points, topic, grow, axisMin, range)` (~632-682) multiplies the values by `grow`, and is re-run per frame (~470).
- **015 (A-23, measure first):**
  - Vico's difference animation (`animationSpec`, `animateIn`) exists only on `CartesianChartHost(modelProducer = …)`. Kalil uses the `model = …` overload, which has none, so there is no "Vico's own grow" to switch to. Don't move to `CartesianChartModelProducer`: its model is asynchronous and would break the synchronous table-equals-plot tests.
  - The per-frame rebuild happens only in the ~300 ms grow (open, or a range change). A scrub, a selection or a pan never changes `grow`.
  - T700 records janky frames during the grow of weight YEAR and the calories full view. **Under 5 %:** keep the 1.9.4 grow as it is. **5 % or more:** the clip reveal (014 A-12, deferred #61: a `drawWithContent` clip whose width animates left → right, model built once), logged as a look deviation.
- **Must hold:**
  - FR-G08;
  - BUG-162 (a saved value moves its own bar only, no re-grow);
  - reduce motion = the end state at once.
  - Existing tests: T669 (367 reduce motion, 385 BUG-162, 431 stagger).
- **New test (SC-D5 as amended):** a counter on `buildModel`: a scrub across 30 days, a selection and a pan by one day each rebuild the model at most once; none rebuilds it per frame.

### 2.5 Selection model shared by the pair (FR-D33)
- **Today:** `KalilChart` holds `selected` in `rememberSaveable` (~178-188).
- **015:** lift it to a small state holder:
  - `ChartSelection(selected: Int?, onSelect: (Int?) -> Unit)`.
  - `KalilChart` takes an optional external one. Without one, it keeps its own, so every caller is unchanged.
  - The pair passes the same holder to both plots, and plays the haptic once.
  - `ScrubController` (~517-556) gains no new logic; it calls `onSelect`.

## 3. Full view (APP `ui/progress/ChartFullScreen.kt`, `ChartFullViewModel.kt`)

### 3.1 Zoom, pan and landscape (FR-D10…D13, T707, T708)
**A data window, not Vico's zoom (A-22; owner: day after day, with a tick).** Vico's scroll and zoom stay off, as in 1.9.4 (`rememberVicoScrollState(scrollEnabled = false)`, `rememberVicoZoomState(zoomEnabled = false, …)`). Why not Vico's: `scrollEnabled` lives on `VicoScrollState`, zoom needs scroll, and the state keeps the context of the last host that drew it, so one state can't drive the pair with the lower host disabled; and the visible days would be pixel math every frame.
- **The state:** `data class ChartWindow(val end: Int, val count: Int)`, indices into the **full** series, in `rememberSaveable` (a `listSaver` of two Ints), keyed by `range`. Fit = `ChartWindow(last, n)`. A range change resets to fit.
  - `KalilChart` takes the full `points` plus `window` (default = fit, so every card is unchanged). It slices internally; the `selected` key stays on the full series, so a pan never clears the selection (BUG-168 rule unchanged).
  - `minCount` = 7 for daily ranges, 4 for bucketed ones; WEEK has `n = 7`, so no zoom (A-7).
- **Gestures (full view only, `fullView = true`):** one `pointerInput` on the plot `Box`, in `PointerEventPass.Initial`:
  - **Two pointers:** pinch. `count = (count / zoomFactor).roundToInt().coerceIn(minCount, n)`, keeping the day under the centroid under the centroid (adjust `end`, clamp to `last`). The pointer changes are consumed, so the scrub never sees them.
  - **At fit:** nothing else is intercepted. `ScrubController` works as 1.9.4.
  - **Zoomed, one finger sideways:** pan. Each `slotWidth` of travel moves `end` by one (left = older, in both languages, the plot is LTR), clamped to `count − 1 … last`, with one `SEGMENT_FREQUENT_TICK` per day. `ScrubController` gets a `panning` flag and refuses the move. A vertical drag is left to the page.
  - **Zoomed, long-press then drag:** scrub (`ScrubController` as today, `panning = false`).
  - **Double-tap (zoomed only, A-7):** back to fit.
- **The axis follows the window:** the slice feeds `chartTicks` (weight: the visible min/max, A-32; bars: `0…max(visible bars, 1.1 × goal on CALORIES, visible energy max)`, A-6), the `CartesianLayerRangeProvider`, `dailyLabelIndices` / the measured placer (FR-D13, at least 3 labels, A-32), the goal line, the band, the energy line and the table rows. One rebuild per day moved, never per frame.
- **The „הכל“ chip:** shown when `count < n`; tapping it = double-tap. TalkBack: the custom action „הכל“ (A-8).
- **Landscape:**
  - `ChartFullScreen` reads `LocalConfiguration.current.orientation`.
  - In landscape, the first `LazyColumn` item is a `Row(readout, range chips)` instead of the stacked pair.
  - The plot height comes from `BoxWithConstraints` over the viewport (the `LazyColumn` item gets `Modifier.fillParentMaxHeight()` minus the row).
- **Saved state:** `range`, `selected` and the `ChartWindow` go in `rememberSaveable`, so rotation and process death keep the zoom (F86 R1).

### 3.2 Tiles (FR-D21, D25, D30, D32; T709, T711, T713)
- **`SummaryTiles` (~259-314):** it becomes a `LazyVerticalGrid`-free 2-column flow. It is the same `Row`/`Column` code as now, with 6 slots instead of 4. At 150 % font it is one column.
- **Weight:** trend now · change · **pace** · **projected date** · weigh-ins · lowest.
- **Bars:** average · **compared with before** · lowest · highest · days near / at the goal · (CALORIES only) **„מאזן משוער“** (A-27).
- **PROTEIN / STEPS / WATER / MICRO** have 5 tiles. The sixth slot is empty, not padded with a fake tile.

### 3.3 History (FR-D30)
- `ChartFullViewModel.HISTORY_DAYS` (~152): 400 → 800.
- `load` CALORIES builds a `DayInput` for each date (~103), so 801 inputs instead of 401. That is measured in T713, and must be under 50 ms on the reference device; otherwise only the previous period's days are kept as averages.

### 3.4 Pair section (FR-D33, T714)
- **New composable:** `ui/components/KalilChartPair.kt`. Inputs:
  - `calPoints`, `weightPoints` (both from `fullPoints`);
  - `range`;
  - `goalKcal`, `goalKg`;
  - `fullView = true`.
- **Data:** for WEEK and MONTH both series are daily and of the same length. For QUARTER and YEAR, `weightPoints` is replaced by `ChartSeries.weightAt(calBuckets, weightDaily)`.
- **The two plots:**
  - two `CartesianChartHost`s, the top one with `HorizontalAxis` labels off;
  - the same `rangeProvider` x span;
  - one `ChartSelection`;
  - one `ChartWindow` (§3.1) for both: each host renders the same slice, and the pinch/pan `pointerInput` wraps both plots, so a gesture on either moves both (A-22 supersedes A-9);
  - no range chips of its own (A-31).
  - calories come from a second `ChartFullViewModel` (`hiltViewModel(key = "pair")`, shown with CALORIES) in both full views (A-10).
- **Readout:** `pairReadout(...)` in the `readoutText` style, with strings in copy.md.
- **Where it goes:**
  - CALORIES: after `SplitCard`, before „איך נקבע היעד“;
  - WEIGHT: after the tiles.
  - Shared-element keys: none.

## 4. `:core` (all test-first, `android/core`)

### 4.1 `core/trend/WeightPace.kt` (T704)
```kotlin
sealed interface Pace {
    data class Known(val kgPerWeek: Double, val percentPerWeek: Double, val trendNow: Double, val lastWeighIn: LocalDate) : Pace  // A-29
    data class NotEnough(val weighInsNeeded: Int, val daysNeeded: Int) : Pace
}
object WeightPace {
    const val WINDOW_DAYS = 21           // = AdaptiveTdee.WINDOW_DAYS (assert equal in a test)
    const val MIN_WEIGH_INS = 6
    const val MIN_SPREAD_DAYS = 14     // A-16: not AdaptiveTdee.MIN_SPAN_DAYS (7)
    fun of(trend: List<TrendPoint>, today: LocalDate, window: Int = WINDOW_DAYS): Pace   // real = !interpolated && !outlier (A-1)
    fun tooFast(trend, today): Boolean   // FR-D23: both windows (ending today, ending today−7) > 1 %/week
}
```
- **The slope:** an ordinary least-squares fit of `trendKg` on the day index for the trend points inside the window, × 7.
  - The trend already ends at the last weigh-in or, after 1.9.5 #7, is carried to today. Use the points as the series gives them.
  - Fit from the window start to the last real weigh-in (`!interpolated && !outlier`) in the window; a carried tail is never fitted (A-1).
- **The 1 % cap** reuses `TargetCalculator.MAX_WEEKLY_LOSS_FRACTION` (0.01). Don't add a second constant.

### 4.2 `core/target/GoalDate.kt` (T705)
```kotlin
sealed interface GoalDate {
    data class OnDate(val day: LocalDate, val weeks: Double, val capped: Boolean) : GoalDate
    data object Far : GoalDate; data object NotDown : GoalDate; data object Reached : GoalDate; data object None : GoalDate
    data class NotEnough(val weighInsNeeded: Int, val daysNeeded: Int) : GoalDate
    companion object {
        const val MOVING_KG = 0.1; const val FAR_WEEKS = 104
        fun of(pace: Pace, trendNow: Double?, goalKg: Double?, mode: Mode, today: LocalDate): GoalDate
        fun snap(day: LocalDate): LocalDate = day.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        // A-29: day = snap(pace.lastWeighIn + round(weeks × 7) days), or snap(today) if that is earlier
    }
}
```
**Test cases:**
- thin data;
- flat (−0.05 kg a week);
- gain;
- reached (equal, and below);
- MAINTENANCE;
- no goal;
- capped (−1.5 % a week → uses 1 %, `capped = true`);
- far (105 weeks);
- the snap on a Sunday, a Saturday and across a year end;
- the date doesn't move when the pace changes by 2 % (within the same week);
- `trendNow` null.

### 4.3 `ChartSeries` additions (T702, T712, T714)
- **`summary`:** the min/max rule (§2.3).
- **`previous(range, today): List<LocalDate>`:** the window just before `days(range, today)`.
  - YEAR: the 12 calendar months before.
  - QUARTER: the 91 days before the first visible day.
- **`compare(now: List<ChartPoint>, before: List<ChartPoint>): Compare`:**
  - `Compare.Delta(delta, beforeAvg)` or `Compare.NotEnough`;
  - enough = counted days ≥ `max(3, ceil(0.4 × days))` in each period.
- **`weightAt(buckets: List<ChartPoint>, daily: List<ChartPoint>): List<ChartPoint>`:** for each bucket, the trend at its `end` (or the last trend inside it), with kind LOGGED if any weigh-in fell inside, else EMPTY.
- **`energy(days: List<LocalDate>, learned: List<Pair<LocalDate, Int>>): List<Int?>`:** the estimate in effect on each day. A bucketed version gives the average of the bucket's non-null days.
- **`ChartTopic.MICRO`** with its `DayInput.measured(count, target = null)` path. Update every `when (topic)` in app and core; the compiler lists them.

### 4.4 Energy input (T712)
- **The app's side:** `ChartFullViewModel` (CALORIES) reads `targetHistory.observeAll()` (it already does, for the target) and maps the rows to `learned` `(weekStart, estimatedTdee)` where the parsed reason has `observed`.
- **One parser, already there:** `app.kalil.target.Reason.parse` (`WeeklyTarget.kt` ~224, used by `ProgressViewModel` ~149). Reuse it (A-15).

## 5. Screens, code touch points
| Screen | File (~line) | Change |
|---|---|---|
| Progress › Weight | `ProgressScreen.kt` ~500-519 `Summary`; ~393-403 and ~490-497 `NewLow` (dedupe, G-17) | 4 tiles with „קצב“; the date line + „איך חישבתי“ under the chart |
| Progress, all topics | `ProgressScreen.kt` ~302-333 `TopicChartCard` | the new card height |
| Weight area | `AreaScreens.kt` ~413-469 `GoalRoad` | the date line under the bar (amends FR-V23) |
| Movement area | `WorkoutsCard.kt` ~82; `MovementCharts.kt` (delete) | `KalilChart(MICRO)`; remove `MovementHistory` and its strings if unused (`progress_steps_*`, `progress_micro_days_*`, `chart_goal`; grep first) |
| Sparklines | `WeekSparkline.kt` ~31-66 | LTR plot (today right) |
| Full view | `ChartFullScreen.kt` | zoom, landscape, 6 tiles, pair, energy |
| Sheets | new `ui/progress/HowCalculatedSheet.kt` | FR-D24 pace/date and FR-D32 energy; a `ModalBottomSheet` in the 1.9.4 sheet style |

## 6. Strings
All new strings are in [copy.md](./copy.md), he + en, with plurals where there is a count. CopyLintTest applies.

## 7. Order (= tasks.md)
1. T700 STEP 0.
2. T701 Vico.
3. T702–T705 `:core` (summary, model build, pace, date).
4. T706 look.
5. T707–T708 full view zoom and landscape.
6. T709–T711 weight pace / date UI and the sheet.
7. T712–T713 energy and compare.
8. T714 pair.
9. T715 Movement and sparklines.
10. T716 the QA gate, the release and the docs.

## 8. Risks
| Id | Risk | Prevention |
|---|---|---|
| R83 | The projected date reads as a promise or pressures him | P18 wording ("בקצב הזה", "בערך"); the 7-day snap; the pace cap; no notification; FR-D22 fallback lines; F87 copy check |
| R84 | Zoom and scrub fight over the same drag | One gesture owner (A-22: our own `pointerInput` in the Initial pass, `ScrubController.panning`); explicit rule FR-D10 (fit = scrub, zoomed = pan, long-press = scrub); F86 gesture tests |
| R85 | The estimated burn is read as fact, or mixed with watch calories | „משוערת“ in every label; the sheet; D-97 test SC-D3; only learned weeks |
| R86 | Vico 3.4.0 breaks a golden or a gesture silently | T701 is a version-only step with the full chart suite and golden diff review |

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
