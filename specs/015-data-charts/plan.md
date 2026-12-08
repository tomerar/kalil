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
- **First, check the release notes for 3.3.x → 3.4.0:**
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
- **Gridline near the goal:** Vico has no per-guideline filter. Use a custom `VerticalAxis.ItemPlacer` that wraps `step(...)` and drops a tick's guideline when `|tickY − goalY|` < 8 dp in pixels.
  - The label stays; only the guideline goes. Do it with `getLineValues` versus `getLabelValues`; 3.x separates them. Check the 3.4.0 signature.
  - **Fallback:** draw the guidelines yourself in the `Decoration` and set the axis `guideline = null`.
- **Ticks:** the full view passes `maxTicks = 5` into `chartTicks(...)` → `ChartSeries.ticks(...)` (the parameter exists, ~264).
- **Unit (FR-D03):** `VerticalAxis.rememberEnd(title = unit, titleComponent = label in 12 sp muted)`.
  - If the title is drawn rotated in 3.4.0, draw the unit as a `Decoration` text at the top-end corner instead.
  - Add `unit_steps` and `unit_times` (copy.md).
- **Band (FR-D04):** `HorizontalBox(y = { 0.9 * goal..1.1 * goal }, box = rememberShapeComponent(Fill(area.food.container.copy(alpha = 0.6f))))`.
  - It is added to `decorations` **before** the goal line.
  - CALORIES only.
- **Crosshair (FR-D05):** the existing `PlotMarks.crosshairMarker` (~595-600) is drawn for every topic (`persistentMarkers` at the selected index). Today that is WEIGHT only (~479-488).

### 2.3 Summary rule (FR-D06; `:core`, T702)
- **The change:** `ChartSeries.summary` (~220-230): `min` and `max` over points with `kind == LOGGED` and a value.
- **Unchanged:** `average`, `daysOk` and `daysCounted`.
- **Test-first:** a FASTED day doesn't set min = 0; a range with only FASTED days gives min = max = null.
- **The tests that change on purpose:** `ChartSeriesTest` cases that assert min 0 with a FASTED day. Find them, and list each in the commit body.

### 2.4 Animation (FR-D07, T703)
- **Today:** `buildModel(points, topic, grow, axisMin, range)` (~632-682) multiplies the values by `grow`, and is re-run per frame (~470).
- **015:**
  - Build the model **once** with the real values: `remember(points, topic, ticks, range)`.
  - The grow uses `rememberCartesianChart(..., animationSpec = …)` and the model's own transition from an empty model (all values at `axisMin`) to the real one, in 3.4.0.
  - The stagger (`stagger()`, ~685-691) is applied by a `drawingModelInterpolator` that delays each column by its index (`STAGGER_SHARE`).
  - **If 3.4.0 has no per-entry interpolator:** keep the stagger off the data path. Clip-reveal the plot from left to right with a `drawWithContent` clip whose width animates; that was 014 A-12, deferred as #61.
- **Must hold:**
  - FR-G08;
  - BUG-162 (a saved value moves its own bar only, no re-grow);
  - reduce motion = the end state at once.
  - Existing tests: T669 (367 reduce motion, 385 BUG-162, 431 stagger).
- **New test:** a counter on `buildModel` calls stays 1 across a 300 ms grow (SC-D5).

### 2.5 Selection model shared by the pair (FR-D33)
- **Today:** `KalilChart` holds `selected` in `rememberSaveable` (~178-188).
- **015:** lift it to a small state holder:
  - `ChartSelection(selected: Int?, onSelect: (Int?) -> Unit)`.
  - `KalilChart` takes an optional external one. Without one, it keeps its own, so every caller is unchanged.
  - The pair passes the same holder to both plots, and plays the haptic once.
  - `ScrubController` (~517-556) gains no new logic; it calls `onSelect`.

## 3. Full view (APP `ui/progress/ChartFullScreen.kt`, `ChartFullViewModel.kt`)

### 3.1 Zoom, pan and landscape (FR-D10…D13, T707, T708)
- **Turning it on:** `rememberVicoZoomState(zoomEnabled = fullView, initialZoom = Zoom.Content, minZoom = Zoom.Content, maxZoom = Zoom.x(maxScale))` and `rememberVicoScrollState(scrollEnabled = fullView, initialScroll = Scroll.Absolute.End)`.
  - `maxScale` = `n / 7` for daily ranges and `n / 4` for bucketed ones.
  - The card passes `fullView = false`, so it stays as 1.9.4.
- **Gestures:**
  - **At "fit"** (zoom == content): `scrollEnabled` is effectively nothing to scroll, and `ScrubController` works as today.
  - **When zoomed:** `ScrubController` stops taking sideways drags; Vico's scroll takes them. A long-press (`detectDragGesturesAfterLongPress`) starts a scrub. The tap is unchanged.
  - **Double-tap** = reset to `Zoom.Content`, then scroll to the end.
- **The axis follows the visible window:**
  - Read the visible x range from the scroll state (`scrollState.value`, `zoomState.value`) and the layer's x step.
  - Compute `ChartSeries.ticks` over the visible points' min and max (weight), or `0…max(visible bars, 1.1 × goal on CALORIES, visible energy max)` (bars, A-6). Feed it to `CartesianLayerRangeProvider`.
  - Recompute only when the visible window changes by a whole day (`derivedStateOf`), not every frame.
- **The „הכל“ chip:** shown when `zoom > content`; tapping it does the same as double-tap.
- **Landscape:**
  - `ChartFullScreen` reads `LocalConfiguration.current.orientation`.
  - In landscape, the first `LazyColumn` item is a `Row(readout, range chips)` instead of the stacked pair.
  - The plot height comes from `BoxWithConstraints` over the viewport (the `LazyColumn` item gets `Modifier.fillParentMaxHeight()` minus the row).
- **Saved state:** `range`, `selected` and the zoom window (first visible day and zoom factor) go in `rememberSaveable`.

### 3.2 Tiles (FR-D21, D25, D30, D32; T709, T711, T713)
- **`SummaryTiles` (~259-314):** it becomes a `LazyVerticalGrid`-free 2-column flow. It is the same `Row`/`Column` code as now, with 6 slots instead of 4. At 150 % font it is one column.
- **Weight:** trend now · change · **pace** · **projected date** · weigh-ins · lowest.
- **Bars:** average · **compared with before** · lowest · highest · days near / at the goal · (CALORIES only) **estimated gap**.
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
  - the lower host has scroll and zoom disabled; its gestures go to the top host's zoom and scroll state, which both read (A-9).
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
    data class Known(val kgPerWeek: Double, val percentPerWeek: Double, val trendNow: Double) : Pace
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
| R84 | Zoom and scrub fight over the same drag | Explicit rule FR-D10 (fit = scrub, zoomed = pan, long-press = scrub); F86 gesture tests |
| R85 | The estimated burn is read as fact, or mixed with watch calories | „משוערת“ in every label; the sheet; D-97 test SC-D3; only learned weeks |
| R86 | Vico 3.4.0 breaks a golden or a gesture silently | T701 is a version-only step with the full chart suite and golden diff review |
