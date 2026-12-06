# Plan: Kalil as a professional tool with a face (014) → v1.9.4

**Base:** `main` after 1.9.3 (013) merges. File and line references point to `origin/013-bubble-brand`. T660 re-checks each one against `main` (mark each with "re-checked T660").
**No schema change, no backup change.** No new table, column, DataStore key or backup field. `FROZEN_V6_SHA256` and backup format 4 stay.
**No new library.** Compose BOM 2026.11.01 (Material 3 Expressive is already in use: `MaterialExpressiveTheme`), Vico 3.3.1, Navigation 2.10.2.

## 1. Tokens

### 1.1 Area colour roles (FR-V01, D-105)
New file `ui/theme/KalilAreaColors.kt`: `data class AreaRoles(accent, container, onContainer, track)` and `KalilAreaColors(food, water, weight, movement, fasting)`, provided through `LocalKalilAreaColors`, light and dark. **The same values apply in every theme** (only the brand roles change per theme).

| Area | Light accent | Light container | Light on-container | Dark accent | Dark container | Dark on-container |
|---|---|---|---|---|---|---|
| Food / calories | `#C8742A` | `#FBE7D3` | `#7A4313` | `#F0A35E` | `#3A2413` | `#FBD7B5` |
| Water | `#1D6FC2` (button) | `#D9EAFB` | `#0D4A86` | `#5AA6F0` | `#12304D` | `#CFE4FB` |
| Weight | `#1E7A5A` | `#D3EEE2` | `#0F3B30` | `#6FD3A6` | `#133A2E` | `#CDEFDF` |
| Movement | `#D9475A` | `#FBDDE1` | `#8A1F2B` | `#F07C88` | `#3E1A20` | `#FBD3D8` |
| Fasting | `#4C5FD5` | `#E0E3FA` | `#2A3590` | `#8C9BFF` | `#1F2550` | `#D5DAFC` |
| Track (all) | `#EEE8DA` | | | `#21382F` | | |

**Macros (series colours):**
- light: protein `#7A5AF8`, carbs `#2B86B3`, fat `#A87E00` (Part A, unchanged);
- **dark: protein `#A07CFF`, carbs `#2FA8C8`, fat `#BE9220`.** These replace the v4 mock's `#A48BFF / #5DB4DE / #E0B73A`, because on `#12221D` protein and carbs were ΔE 14.7 apart, below the normal-vision floor of 15.

**Palette check:** the dataviz validator (`validate_palette.js`) was run on 2026-12-06:
- **Light macros:** pass every check.
- **Dark macros:** the values above pass every check.
- **Area accents:** pass contrast against the surface. But movement (red) and weight (green) are only ΔE 3.3 apart for protan vision (6.7 in dark). That is acceptable **only** because area colour is never the only channel:
  - every tile, header and chart names its area in text, with its icon;
  - no chart ever plots two areas against each other.
  This rule is written into design-system §R and checked by SC-B3/SC-V6's semantics walk, which asserts that every area container has a text label.

**Contrast:** T661 extends the 013 theme contrast test (`ThemeQualityTest`/`ThemeContrastTest`, re-check the name at T660) to every role pair in the table, in light and dark, in all five themes:
- onContainer on container ≥ 4.5:1;
- accent on surface ≥ 3:1;
- white on the water and fasting accents ≥ 4.5:1 for buttons.

If a value fails, snap it to the nearest passing step of the same hue and log it in `ops/questions.md`.

**Over-target colour:**
- **retired from marks:** `KalilDataColors.caloriesOver` (used in `KalilRing.kt:48`) no longer paints a ring or a bar (P17, FR-G03);
- **what to do:** keep the field if other code reads it, but the ring draws the over-lap in the same accent. A test asserts that no chart or ring uses it.

### 1.2 Shape and type (FR-V02)
- **`ui/theme/Shape.kt`:**
  - `KalilShapeScale` gains `tile = 28`, `sheet = 32`, `fab = 22`, `hero = 40`;
  - `CardShape` becomes 28 (from `large` 24);
  - `HeroShape` stays 28;
  - sheets use `extraLarge` 32 at the top.
- **`ui/theme/Type.kt`:**
  - add `heroNumber` (40/800, proportional), `display` (56/800), `screenTitle` (26/800), `cardTitle` (20/700) and `axis` (10.5/400, tabular);
  - keep the existing roles; map the new ones onto `KalilTypography` where M3 has a slot (displayMedium, headlineSmall, titleLarge);
  - the rest go on `KalilTheme.type`.

### 1.3 Motion (FR-V03)
- **`ui/theme/KalilTheme.kt:27`:** `MotionScheme.standard()` becomes `MotionScheme.expressive()`. `KalilMotion` already holds the expressive values (its KDoc says the swap "changes nothing visible"); T662 proves it with the existing motion tests.
- **`KalilMotion`** gains three tokens:
  - `ringFill` (1,100 ms spring, damping 0.75);
  - `countUp` (600–900 ms, `FastOutSlowIn`);
  - `stagger` (60 ms, cap 6).
- **Reduce motion:** one gate, `LocalReduceMotion` (already in `KalilMotion.kt:89`). Every new animation reads it. A frame-clock test is in SC-V3.

### 1.4 Haptics (FR-V04)
`ui/haptics/KalilHaptics.kt` already has the vocabulary. The new call sites are the chart scrub (`SEGMENT_TICK`) and the save moment (`CONFIRM`). Nothing new is added to the vocabulary.

## 2. Components (new or changed in `ui/components/`)

| Component | New or changed | What | Notes |
|---|---|---|---|
| `KalilScaffold` | new | floating pill nav + FAB + content padding + hide-on-scroll | replaces `ShortNavigationBar` at `KalilApp.kt:416`. Uses a `NestedScrollConnection` for hiding. The change bar sits above the bar and blocks hiding. |
| `KalilFab` | changed (`CaptureFab.kt`) | 64 dp, corner 22, mint; `+` → `✓` morph | the long-press menu is unchanged (`KalilFabMenu.kt`); the morph is driven by `SaveMomentState` |
| `ScreenHeader` | new | bubble (`BubbleSize.HEADER` 56 dp) + title + subtitle + ≤ 2 actions or one chip | adds `HEADER(56.dp)` to `BubbleSize` (`KalilBubble.kt:70`). On medication routes the bubble is null. |
| `RingCluster` | new | calorie ring 150 + three macro rings 42, footer | reuses `KalilRing.kt` and its `drawProgressRing`; adds the over-lap drawing (same accent, 40 % alpha) |
| `AreaTile` | changed (`AreaCard.kt`) | container colour, corner 28, 120 dp, one quick action, `kalilShared(key)` | the water wave is `Canvas` + `rememberInfiniteTransition`, stopped under reduce-motion and off-screen |
| `MealTimeline` | new (`ui/food/`) | rail (time, dot, line) + meal card states: logged, now, later, closed | reuses `MealSlotSection` content; the dot pulse is an infinite transition, off under reduce-motion |
| `KalilChart` | new | readout + range + plot + full-view button; bar and line | wraps Vico (§3); fed by `:core` `ChartSeries` |
| `ChartFullView` | new route | `Routes.ChartFull(topic, range)` | §3.4 |
| `SaveMoment` | new | a `CompositionLocal` controller: FAB morph, bubble hop, count-up trigger | the change bar (D-89) is unchanged and remains the undo |
| `AreaHero` | new | area-coloured hero container for area screens | Water glass, Weight chart-as-hero, Movement ring, Fasting clock |

**Previews:** each component gets previews in he/en, light/dark and 200 % font, in `KalilPreviews.kt` style.

## 3. Charts (FR-G01…G08, D-106)

### 3.1 `:core` — `app/kalil/core/chart/ChartSeries.kt` (new, test-first)
```kotlin
enum class ChartRange { WEEK, MONTH, QUARTER, YEAR }          // 7 d, 30 d, 13 weeks, 12 months
data class ChartPoint(
    val start: LocalDate, val end: LocalDate,                  // a day, or a week or month bucket
    val value: Double?,                                        // null = nothing logged
    val partial: Boolean,                                      // today, not over
    val loggedDays: Int, val totalDays: Int,
    val trend: Double? = null,                                 // weight only
)
data class ChartSummary(val average: Double?, val min: Double?, val max: Double?,
                        val daysOk: Int, val daysLogged: Int, val change: Double? = null)
object ChartSeries {
    fun daily(values: Map<LocalDate, Double>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun bucketed(values: Map<LocalDate, Double>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun weight(weighIns: Map<LocalDate, Double>, trend: Map<LocalDate, Double>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun summary(points: List<ChartPoint>, ok: (Double) -> Boolean): ChartSummary
    fun ticks(min: Double, max: Double, startAtZero: Boolean, maxTicks: Int = 4): List<Double>   // nice 1/2/2.5/5 × 10^n
}
```
**Rules:**
- **Which days count:** `today` is the logical day (`logicalday/LogicalDay.kt`). `partial` is true only for today's day point. Averages skip null and partial points.
- **What feeds it:**
  - daily calories and protein come from the existing per-day sums (`history/DayHistory.kt`, `today/WeekSeries.kt`, re-check T660);
  - steps come from the movement repo's daily history (`ui/movement/MovementCharts.kt` reads it today);
  - weight comes from `trend/WeightTrend.kt`.
- **Ponytail:** reuse these sources. `ChartSeries` only shapes them.
- **What gets replaced:**
  - **`ChartRange` in `ProgressScreen.kt:312`** (`TWO_WEEKS, MONTH, THREE_MONTHS, ALL`) is replaced by the `:core` one. `ProgressUiState.windowed` (`:315`) moves to `ChartSeries`.
  - **The old "ALL" range** is gone. The full view's table and Food's 📅 day list give the older history (assumed, to confirm #4).
- **Tests (SC-G1):**
  - 7, 30, 91 and 365 windows;
  - an unlogged day gives a null value;
  - the partial day is excluded;
  - a week bucket has its logged-days count;
  - a year crosses a calendar year;
  - a DST day;
  - the 04:00 logical boundary;
  - weight trend points exist on days without weigh-ins;
  - ticks are clean numbers.

### 3.2 Vico mapping (`ui/components/KalilChart.kt`)
- **Bars:** `rememberColumnCartesianLayer` with one column: the area accent, thickness `min(24.dp, 0.62 × slot)`, 4 dp top corners, square at the base.
  - **Partial today:** drawn at 45 % alpha via a per-entry colour provider.
  - **Unlogged:** no column; a 5 dp dot via a decoration at y = 0.
  - **Dimming:** while a day is selected, every other column is at 30 % alpha.
- **Line:** `rememberLineCartesianLayer` for the trend (2.5 dp) plus a second point-only line for weigh-ins (35 %, hidden for YEAR). Today's point gets a 2 dp ring in the card colour.
- **Axes:**
  - `VerticalAxis` at the end in LTR terms, which is the right in RTL; tick values come from `ChartSeries.ticks`; guidelines are hairlines in the line colour; labels use `type.axis`;
  - `HorizontalAxis` labels come from `ChartPoint` (week: day letters; month: every 7th; quarter: every 3rd; year: every 2nd);
  - the x order is reversed so that today is on the left (RTL time). Keep Vico's layout direction LTR and reverse the series, which is the existing `scaleX` approach in `ProgressScreen` (re-check T660).
- **Goal line:** `HorizontalLine` decoration, 1.5 dp, ink at 55 %, with an axis-side label of the bold value and „יעד“ above it.
- **Selection:**
  - Vico `CartesianMarker` with an empty label (no floating tooltip), plus `CartesianMarkerVisibilityListener` → `onSelect(index)`, which updates the readout state;
  - drag selection uses `Interaction.Pointer` and `rememberVicoScrollState(scrollEnabled = false)`;
  - `Zoom.Content`/zoom off;
  - a `SEGMENT_TICK` haptic when the index changes.
- **Readout:** plain Compose above the chart. Number changes use `countUp` (`animateFloatAsState`), and the TalkBack text is in copy.md §Charts.
- **Keyboard:** `Modifier.onPreviewKeyEvent` on the chart: ←/→ (RTL-aware), Home/End, Escape.

### 3.3 Where `KalilChart` replaces existing charts
| Screen | Today | 1.9.4 |
|---|---|---|
| Progress › Weight | `ProgressScreen.weightTab` line chart | `KalilChart(topic = WEIGHT)` |
| Progress › Target | `targetTab` text | moves into the Calories full view, „איך נקבע היעד“ (D-107) |
| Progress › Workouts | `workoutsTab` | removed from Progress; Movement keeps `WorkoutsCard` |
| Progress › Insights | `insightsTab` | the insight card under the chart |
| Progress (new) | — | `KalilChart(CALORIES)`, `KalilChart(STEPS)`, `KalilChart(PROTEIN)` |
| Weight area | (011 area screen) | the chart card is the hero, `KalilChart(WEIGHT)` in the weight container |
| Movement | `MovementCharts.kt` column chart | `KalilChart(STEPS)` |
| Water, Fasting | week strips | water: `KalilChart(WATER)` with a 2.5 L goal line; fasting keeps 7 pills (not a chart, P17's "breakdown" lives in its list) |

### 3.4 Full view
- **Route:** `Routes.ChartFull(topic: String, range: String)` in `ui/navigation/Routes.kt`. A plain screen, not a sheet, because predictive back and the table need room.
- **What it shows:** the chart at 220 dp, the summary tiles (`ChartSummary`), the macro split (calories), „איך נקבע היעד“ (calories, from the old Target tab composables), and the table (`LazyColumn` rows, 31 then „עוד N“). A row opens Food on that day via the existing day route.
- **Transition:** it enters from the start side with `KalilNavTransitions` (`SharedTransitions.kt:56`), spatial default.

## 4. Screens — code touch points
| Screen | Files | Change |
|---|---|---|
| Scaffold | `ui/KalilApp.kt` (~`:416` the bar) | `KalilScaffold`; routes unchanged |
| Today | `ui/today/TodayScreen.kt` (`item(key=…)` list `:609–712`), `HomeCards.kt`, `WaterCard.kt`, `ui/components/AreaCard.kt` | header → `ScreenHeader`; hero → `RingCluster`; `NextActionCard` restyled; areas → 2×2 `AreaTile`; other items keep their keys and order |
| Food | `ui/food/FoodDayScreen.kt`, `FoodMeals.kt` | `MealTimeline`; the day row with swipe + ‹ ›; item rows unchanged (012 D11-06) |
| Add | `ui/add/*` (the one add sheet, 007) | restyle: header + chip, 56 dp search, three ways, `+`/✓ rows, the floating tray (D-90 logic unchanged) |
| Progress | `ui/progress/ProgressScreen.kt`, `ProgressViewModel.kt` | topics + `KalilChart`; tabs per §3.3 |
| Areas | `ui/areas/AreaScreens.kt`, `ui/movement/*`, `ui/today/FastingHero.kt`, `components/FastingTimer.kt`, `WeightDialog.kt` | `AreaHero` family, `KalilChart`, the bottom primary action |
| More | `ui/more/MoreScreen.kt` | 3×2 `AreaTile` grid + list; backup row → card after 48 h |
| Close day | `ui/closeday/*` | CLOSED bubble 104 dp, ✓ draw, button → „היום נסגר ✓“ |
| Claude | `ui/claude/*` | header, chips, cards with data chips |
| Empty states | `components/EmptyState.kt` (013 A-35) | `BubbleSize.LARGE` → 170 dp for empty days only (`EMPTY_DAY`); copy by time of day |

## 5. The bubble (FR-V11/V12, D-104)
- **`BubbleMood`** has two parts:
  - **the rules:** a pure `:core` mapping, `app/kalil/core/brand/BubbleMood.kt`, test-first. It returns a `:core` enum (`MORNING, COMPANION, EVENING, NICE_JOB, CLOSED, THINKING`);
  - **the UI controller:** in `ui/components/KalilBubble.kt`, it maps that enum to `BubbleKind`.
- **Its inputs:** the time of day, the screen's companion kind, and one-shot events (`Saved`, `DayClosed`, `ClaudeReading`).
- **No input that carries a value.** The event types hold no numbers, which makes SC-V5 structural: there is nothing to react to.
- **Output:** a `BubbleKind` plus a hop animation.
- **Placement rules from 013 stay:** medication routes have no bubble, one per screen, and the SC-B3 distance holds.

## 6. Performance (SC-V4)
- **Benchmark:** `android/benchmark/.../KalilBenchmarks.kt` gets two Macrobenchmark scrolls, Today and Food, measuring `FrameTimingMetric`.
- **Infinite transitions:** the water wave, the "now" pulse and the bubble float pause off-screen (`LocalLifecycleOwner` + visibility) and under reduce-motion.
- **Recomposition:** charts are drawn by Vico. The readout recomposes alone, never the plot, on selection.

## 7. Order (fits tasks.md)
1. Foundations (tokens, shapes, type, motion, haptics).
2. Components (scaffold, header, rings, tiles, timeline, chart + `:core`).
3. Screens (Today → Food → Add → Progress + full view → areas → More → sheets → empty → Claude).
4. Motion pass (transitions, save moment, predictive back).
5. Quality (a11y, 200 %, RTL, dark, perf, goldens).
6. QA F77–F84, drift, release.

## 8. Risks touched
R77–R82 (new), R61 (ChangeWriter), R72/R73 (bubble placement), R40s (tap budgets). See `docs/risks.md`.
