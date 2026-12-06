# Plan: Kalil as a professional tool with a face (014) → v1.9.4

**Base:** `main` after 1.9.3 (013) merges. File and line references point to `origin/013-bubble-brand`; T660 re-checks each one against `main` and marks it "re-checked T660".
**No schema change, no backup change:**
- no new table, column, DataStore key or backup field;
- `FROZEN_V6_SHA256` and backup format 4 stay.

**No new library:**
- Compose BOM 2026.11.01 (Material 3 Expressive is already in use: `MaterialExpressiveTheme`);
- Vico 3.3.1;
- Navigation 2.10.2.

**Review:** this plan includes the fixes from `docs/reviews/2026-12-06_014-architect-review.md`.

## 1. Tokens

### 1.1 Area colour roles (FR-V01, D-103, D-108)
**The new file:** `ui/theme/KalilAreaColors.kt`.
- `data class AreaRoles(accent, container, onContainer, track, text)`.
- `KalilAreaColors(food, water, weight, movement, fasting)`, provided through `LocalKalilAreaColors`, light and dark.
- **The same values in every theme.** Only the brand roles change per theme.
- **Replaces** the per-area fields of `KalilDataColors`. Those fields delegate to `KalilAreaColors`, so the 1.9.3 callers (rings, notifications, the fasting Live Update) read one source.

| Area | Light accent | Light container | Light on-container | Light text tone | Dark accent | Dark container | Dark on-container |
|---|---|---|---|---|---|---|---|
| Food / calories | **`#B5631C`** | `#FBE7D3` | `#7A4313` | `#A85B17` | `#F0A35E` | `#3A2413` | `#FBD7B5` |
| Water | `#1D6FC2` | `#D9EAFB` | `#0D4A86` | `#1D6FC2` | `#5AA6F0` | `#12304D` | `#CFE4FB` |
| Weight | `#1E7A5A` | `#D3EEE2` | `#0F3B30` | `#1E7A5A` | `#6FD3A6` | `#133A2E` | `#CDEFDF` |
| Movement | `#D9475A` | `#FBDDE1` | `#8A1F2B` | `#B8323F` | `#F07C88` | `#3E1A20` | `#FBD3D8` |
| Fasting | `#4C5FD5` | `#E0E3FA` | `#2A3590` | `#4C5FD5` | `#8C9BFF` | `#1F2550` | `#D5DAFC` |
| Track (all) | `#EEE8DA` (calorie ring keeps §P `#F8EEE5`) | | | | `#21382F` | | |

- **In dark, the text tone equals the accent.** Each dark accent is ≥ 4.5:1 on the dark surface.
- **The food accent was `#C8742A` in v4.** It measured below 3:1 against its own track and container, so it was changed to `#B5631C`. The new value measures:
  - white 4.41 (an 18/700 button label: passes the 3:1 large-text rule);
  - cream 3.84;
  - track 3.61;
  - calorie container 3.67.
- **Numbers in body text** (the meal total, „1,130“) use the text tone `#A85B17` (≥ 4.5:1 on the surface).

**Macros (series colours):**
- light: protein `#7A5AF8`, carbs `#2B86B3`, fat `#A87E00` (Part A, unchanged);
- **dark: protein `#A07CFF`, carbs `#2FA8C8`, fat `#BE9220`.** These replace the v4 mock's `#A48BFF / #5DB4DE / #E0B73A`, because on `#12221D` protein and carbs were ΔE 14.7 apart, below the normal-vision floor of 15.

**Palette check** (the dataviz validator, `validate_palette.js`, 2026-12-06):
- **Macros:** the light and dark macros pass every check.
- **Area accents:** pass contrast.
- **The colour-blind gap:** movement (red) and weight (green) are only ΔE 3.3 apart for protan vision (6.7 in dark). That is acceptable **only** because area colour is never the only channel (D-108):
  - every tile, header and chart names its area in text, with its icon;
  - no chart ever plots two areas against each other.
  The rule is checked by SC-V6's semantics walk ("every area container has a text label").

**Contrast test:** T661 extends `ThemeQualityTest` (013) to every role pair, in light and dark, in all five themes:
- onContainer and text tone on the container, and the text tone on the surface: ≥ 4.5:1;
- the accent against the surface, the track and the container: ≥ 3:1;
- white on accent buttons: ≥ 4.5:1, or ≥ 3:1 where the label is ≥ 18/700.

If a value fails, snap it to the nearest passing step of the same hue and log it in `ops/questions.md`.

**Over-target colour:** `KalilDataColors.caloriesOver` (`KalilRing.kt:48`) no longer paints any ring or bar. The ring draws its over-lap in the same accent at 40 %. A test asserts that no chart or ring uses it.

### 1.2 Shape and type (FR-V02)
- **`ui/theme/Shape.kt`:**
  - `KalilShapeScale` gains `tile = 28`, `sheet = 32`, `fab = 22`, `hero = 40`;
  - `CardShape` becomes 28 (from `large` 24); `HeroShape` stays 28;
  - sheets use 32 at the top.
- **`ui/theme/Type.kt`:**
  - **new roles:** `heroNumber` (40/800, proportional), `display` (56/800), `screenTitle` (26/800), `cardTitle` (20/700) and `axis` (**12**/400, tabular);
  - **minimum size:** 12 sp everywhere;
  - **mapping:** the new roles map onto M3 slots where one exists (displayMedium, headlineSmall, titleLarge). The rest go on `KalilTheme.type`.
- **Touch:** every new control sits in a 48 dp `minimumInteractiveComponentSize`, even where its visual is 44.

### 1.3 Motion (FR-V03)
- **The scheme** (`ui/theme/KalilTheme.kt:27`): `MotionScheme.standard()` becomes `MotionScheme.expressive()`. `KalilMotion` already holds expressive values (its KDoc says the swap "changes nothing visible"); T662 proves it with the existing motion tests.
- **Data never bounces:**
  - the new `KalilMotion.dataSpatial` is a spring with dampingRatio 1.0 and stiffness `Spring.StiffnessMediumLow`;
  - every ring, bar, line-draw and count uses it or a tween;
  - the expressive overshoot specs are only for controls (FAB, sheets, chips, the bubble, the tray).
- **Tokens:**
  - **kept as they are:** `ringFill` (no-bounce) and `stagger` (40 ms, cap 6);
  - **one new:** `countUp`, 600–900 ms `tween(easing = EaseOutCubic)`.
- **Reduce motion:** one gate, `LocalReduceMotion` (`KalilMotion.kt:89`). Every new animation reads it. A frame-clock helper (`assertNoSpatialFrames`) backs SC-V3.

### 1.4 Haptics (FR-V04)
`ui/haptics/KalilHaptics.kt` already has the vocabulary. The new call sites:
- the chart scrub: `SEGMENT_TICK`;
- the save moment: `CONFIRM`;
- close day: `CONFIRM` once.

Nothing new is added to the vocabulary.

## 2. Components (new or changed in `ui/components/`)

| Component | New or changed | What | Notes |
|---|---|---|---|
| `KalilScaffold` | new | floating pill nav, FAB slot, change-bar slot, content padding | replaces `ShortNavigationBar` (`KalilApp.kt:416`). **It never hides.** Colours: container `primary`, selected pill `primaryContainer`, labels `onPrimary`. Font scale ≥ 1.5: unselected items are icon-only (labels kept in semantics). The bottom padding is the measured stack height (`SubcomposeLayout` or `onSizeChanged` → `PaddingValues`), so a two-line change bar at 200 % never covers the last row. The Claude unread dot sits on „עוד“. |
| `KalilFab` | changed (`CaptureFab.kt`) | 64 dp, corner 22, mint; `+` → `✓` morph | **tap = `KalilFabMenu` sheet** (restyled, same entries and order); **long-press = the Claude camera** (`CaptureFab` `onLongClick`, unchanged). Shown on the four tabs only. The morph is driven by `SaveMomentState`. |
| `ScreenHeader` | new | bubble (`BubbleSize.HEADER` 56) + title + subtitle + ≤ 2 actions or one chip | `BubbleSize` (`KalilBubble.kt:70`) becomes SMALL 40, HEADER 56, MEDIUM 72, LARGE 160. The bubble is null on medication routes, while the low-intake line shows, and when another bubble is on screen. |
| `RingCluster` | new | calorie ring 150 + three macro rings 42, footer with the Food action | reuses `KalilRing.kt` `drawProgressRing`; draws the over-lap (same accent, 40 %); medication protein line and chips in a slot under the macros |
| `AreaTile` | changed (`AreaCard.kt`) | container colour, corner 28, 120 dp, **one quick action**, `kalilShared(key)` | water +250, weight שקילה, movement + אימון, fasting התחל/סיים; `span = 2` for weight when fasting is off; the water wave is `Canvas` + `rememberInfiniteTransition`, stopped under reduce-motion and off-screen |
| `MealTimeline` | new (`ui/food/`) | rail (time, dot, line) + meal card states: logged, now, later, closed | reuses `MealSlotSection` content and the 012 item rows; the dot pulse is an infinite transition, off under reduce-motion |
| `KalilChart` | new | readout + range + plot + full-view button; bar and line | wraps Vico (§3.2); fed by `:core` `ChartSeries` |
| `ChartFullView` | new route | `ChartFullDest(topic, range)` | §3.4 |
| `SaveMoment` | new | a `CompositionLocal` controller: FAB morph, bubble hop, count-up trigger | driven by the write kinds in spec FR-V40; the change bar (D-89) is unchanged and stays the undo |
| `AreaHero` | new | area-coloured hero container for area screens | Water glass, Weight chart-as-hero, Movement ring, Fasting clock |
| `MealTray` | changed | floating 64 dp pill, „סיום“ | amends §P MealTray (56 dp docked). Logic unchanged: each „+“ saves at once (D-90). |

**Previews:** each component gets previews in he/en, light/dark and 200 % font, in `KalilPreviews.kt` style.

## 3. Charts (FR-G01…G08, D-106)

### 3.1 `:core` — `app/kalil/core/chart/ChartSeries.kt` (new, test-first)
```kotlin
enum class ChartRange { WEEK, MONTH, QUARTER, YEAR }   // 7 d, 30 d, 13 rolling 7-day buckets, 12 calendar months
enum class DayKind { LOGGED, FASTED, PARTIAL, PENDING, TODAY, EMPTY }   // FR-G03 table
data class ChartPoint(
    val start: LocalDate, val end: LocalDate,           // a day, or a bucket
    val value: Double?,                                 // null = nothing counted
    val kind: DayKind,                                  // day points; buckets use LOGGED/EMPTY
    val target: Double?,                                // that day's target (bucket: average of its days)
    val loggedDays: Int, val totalDays: Int,
    val partialData: Boolean = false,                   // protein: some entries without protein
    val trend: Double? = null,                          // weight only
)
data class ChartSummary(val average: Double?, val min: Double?, val max: Double?,
                        val daysOk: Int, val daysCounted: Int, val change: Double? = null)
object ChartSeries {
    fun daily(days: Map<LocalDate, DayInput>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun bucketed(days: Map<LocalDate, DayInput>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun weight(weighIns: Map<LocalDate, Double>, trend: Map<LocalDate, Double>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun summary(points: List<ChartPoint>, ok: (value: Double, target: Double?) -> Boolean): ChartSummary
    fun ticks(min: Double, max: Double, startAtZero: Boolean, maxTicks: Int = 4): List<Double>   // nice 1/2/2.5/5 × 10^n
}
data class DayInput(val value: Double?, val target: Double?, val state: DayState?,
                    val hasLiveEntries: Boolean, val pendingPhotos: Int, val missingProtein: Boolean = false)
```
**Rules:**
- **Day kind:** `today` is the logical day (`logicalday/LogicalDay.kt`). The kind follows the FR-G03 table, in this order:
  1. today (not over) → TODAY;
  2. `DayState.FASTED` → FASTED (value 0);
  3. `DayState.PARTIAL` → PARTIAL;
  4. pending photos > 0 → PENDING;
  5. any live entry → LOGGED (D-73's logged-day rule);
  6. otherwise → EMPTY (value null).
- **Averages and the summary count LOGGED and FASTED only.**
- **Targets:**
  - each day carries its own target from the target history (re-check T660: `target/GoalCheck.kt` or the day's stored target);
  - the goal line draws today's target;
  - the readout shows the selected day's.
- **Buckets:**
  - **QUARTER** = 13 rolling 7-day windows ending today;
  - **YEAR** = the 12 calendar months ending with this month;
  - each bucket's value is the average of its counted days, and it carries `loggedDays`.
- **Sources (ponytail: reuse them; `ChartSeries` only shapes them):**
  - calories and protein: `history/DayHistory.kt` and `today/WeekSeries.kt`;
  - day states: the 008 day-state store;
  - steps: the movement repo's daily history (`ui/movement/MovementCharts.kt` reads it today);
  - water: the day's drinks against the user's water goal (`WaterGoal` setting);
  - weight: `trend/WeightTrend.kt`.
- **Replaced:** `ChartRange` in `ProgressScreen.kt:312` (`TWO_WEEKS, MONTH, THREE_MONTHS, ALL`) and `ProgressUiState.windowed` (`:315`). The old "ALL" range is gone; older history lives in the full view's table, Food's 📅 list and „כל השקילות“ (assumption #5).
- **Tests (SC-G1):**
  - windows of 7, 30, 13×7 and 12 months;
  - every `DayKind`;
  - a FASTED day counts as 0;
  - PARTIAL, PENDING and TODAY are excluded from averages;
  - per-day targets;
  - a year that crosses a calendar year; a DST day; the 04:00 logical boundary;
  - weight trend points on days without weigh-ins;
  - the water goal;
  - the rolling week ≠ the D-73 Sun–Sat week;
  - ticks are clean numbers.

### 3.2 Vico mapping (`ui/components/KalilChart.kt`)
- **Direction (D-106, keeps R-02):**
  - the chart is laid out **LTR inside RTL screens**, exactly as `ProgressScreen.kt:460` does today (`CompositionLocalProvider(LocalLayoutDirection provides Ltr)`);
  - points are in date order, oldest left, **today on the right**;
  - no series reversal and no `scaleX`;
  - the R-02 regression test ("a falling weight draws a falling line") stays and runs in he and en.
- **Bars:** `rememberColumnCartesianLayer` with one column:
  - the area accent; thickness `min(24.dp, 0.62 × slot)`; 4 dp top corners, square at the base;
  - **TODAY, PARTIAL and PENDING:** 45 % alpha via a per-entry colour provider;
  - **FASTED:** a 2 dp cap at the base;
  - **EMPTY:** no column, but a 5 dp dot via a decoration at y = 0;
  - **dimming:** while a day is selected, every other column is at 30 %.
- **Line:**
  - the trend: `rememberLineCartesianLayer`, 2.5 dp;
  - weigh-ins: a second point-only line, 35 %, hidden in YEAR;
  - today's point gets a 2 dp ring in the card colour.
- **Axes:**
  - **the value axis:** `VerticalAxis.rememberEnd()`, i.e. on the right, next to today. Ticks come from `ChartSeries.ticks`; guidelines are 1 dp hairlines; labels use `type.axis` (12 sp, tabular);
  - **the time axis:** `HorizontalAxis` labels from `ChartPoint` (week: day letters; month: every 7th; quarter: every 3rd; year: every 2nd; today in bold).
- **Goal line:** a `HorizontalLine` decoration, 1.5 dp, ink at 55 %, with an axis-side label of the bold value and „יעד“ above it.
- **Selection:**
  - a Vico `CartesianMarker` with an empty label (no floating tooltip), plus `CartesianMarkerVisibilityListener` → `onSelect(index)`, which updates the readout state;
  - drag selection: `Interaction.Pointer` with `rememberVicoScrollState(scrollEnabled = false)`, zoom off;
  - a `SEGMENT_TICK` haptic when the index changes;
  - vertical drags go to the parent scroll.
- **Readout:** plain Compose above the chart. Number changes use `countUp`. The TalkBack text is in copy.md §Charts.
- **Keyboard:** `Modifier.onPreviewKeyEvent` on the chart:
  - ← older, → newer, in both languages (the chart is LTR);
  - Home / End jump to the ends;
  - Escape clears the selection.
- **Motion:** bars grow with `dataSpatial`, staggered left → right, 300 ms in total; the line draws in 1,000 ms; under reduce-motion, nothing animates.

### 3.3 Where `KalilChart` replaces existing charts
| Screen | Today | 1.9.4 |
|---|---|---|
| Progress › Weight | `ProgressScreen.weightTab` line chart | `KalilChart(WEIGHT)`, with the cards per §4.1 |
| Progress › Target | `targetTab` | the Calories full view › „איך נקבע היעד“ (D-110) |
| Progress › Workouts | `workoutsTab` | Movement keeps `WorkoutsCard`; Progress › צעדים links there |
| Progress › Insights | `insightsTab` | `PatternsCard` under every topic |
| Progress (new) | — | `KalilChart(CALORIES)`, `KalilChart(STEPS)`, `KalilChart(PROTEIN)` |
| Weight area | (011 area screen) | the chart card is the hero, `KalilChart(WEIGHT)` in the weight container |
| Movement | `MovementCharts.kt` column chart | `KalilChart(STEPS)` |
| Water | week strip | `KalilChart(WATER)` with the user's goal line |
| Fasting | week strip | 7 pills (`FastWeek`), not a chart |

### 3.4 Full view
- **The route:** `@Serializable data class ChartFullDest(val topic: ChartTopic, val range: ChartRange)`. Typed Navigation 2.10, like the 011 destinations. It is a plain screen, not a sheet, because predictive back and the table need room. Process death restores the topic and range from the route.
- **What it shows:**
  - the chart at 220 dp;
  - the summary tiles (`ChartSummary`);
  - for calories: the macro split, and „איך נקבע היעד“ (the old Target tab composables);
  - the table: a `LazyColumn`, 31 rows, then „עוד N“.
- **Row taps:**
  - calories and protein → Food on that day (the existing day route);
  - water → Water on that day;
  - weight → that weigh-in's editor;
  - steps → nothing;
  - week and month rows → expand to their days.
- **Transition:** it enters from the **end side** with `KalilNavTransitions` (`SharedTransitions.kt:56`), spatial default, with predictive back.

### 3.5 `:core` small rules (T690, test-first)
| Rule | File | Rule text |
|---|---|---|
| `GoalProgress` | `core/target/GoalProgress.kt` | `(start − trend) / (start − goal)`, clamped 0–1. Only in `GoalMode.LOSS` with start > goal; otherwise null → „שמירה על משקל“. `start` = the onboarding start weight. |
| `WalkSuggestion` | `core/movement/WalkSuggestion.kt` | null at or above the goal; else minutes = ⌈remaining ÷ 100⌉ (D-83 cadence ≈ 100 steps/min), capped at 90 |
| `BackupFreshness` | `core/backup/BackupFreshness.kt` | `STALE` when now − lastSuccess > 48 h, or when there was never a backup; else `OK` |
| `FastWeek` | `core/habits/FastWeek.kt` | 7 pills from `FastHistory`, the logical days ending today: DONE, OPEN (active), NONE |
| Time bands | `core/brand/BubbleMood.kt` (§5) | 04:00–10:59 MORNING; 11:00 → the close-day time COMPANION; the close-day time → 03:59 SLEEPY |

## 4. Screens — code touch points
| Screen | Files | Change |
|---|---|---|
| Scaffold | `ui/KalilApp.kt` (~`:416` the bar) | `KalilScaffold`; routes unchanged; the FAB on the four tabs |
| Today | `ui/today/TodayScreen.kt` (`item(key=…)` list `:609–712`), `HomeCards.kt`, `WaterCard.kt`, `components/AreaCard.kt` | §4.2 |
| Food | `ui/food/FoodDayScreen.kt`, `FoodMeals.kt` | `MealTimeline`; the day row with swipe + ‹ ›; **a 24 dp gap between the header and the day summary**; item rows unchanged (012 D11-06) |
| Add | `ui/add/*` (the one add sheet, 007) | restyle; the tray says „סיום“ (logic unchanged) |
| Progress | `ui/progress/ProgressScreen.kt`, `ProgressViewModel.kt` | §4.1 |
| Areas | `ui/areas/AreaScreens.kt`, `ui/movement/*`, `WeightDialog.kt` | `AreaHero` family, `KalilChart`, the bottom primary action; weigh-in typed-first |
| Fasting | **new** `ui/fasting/FastingAreaScreen.kt` + `FastingDest` | built from `ui/today/FastingHero.kt`, `components/FastingTimer.kt`, `FastWeek`, the past-fasts list (T463) and a link to `SettingsRoute(FASTING)`. More › צום opens `FastingDest` when fasting is on (`KalilApp.kt:886` otherwise unchanged) |
| More | `ui/more/MoreScreen.kt` | 3×2 `AreaTile` grid + list, including „צומות קודמים“; the backup row uses the `BackupBanner` style when `BackupFreshness` is STALE |
| Close day | `ui/closeday/*` | the CLOSED bubble at MEDIUM 72, ✓ draw, button → „היום נסגר ✓“; options unchanged |
| Claude | `ui/claude/*` | header, chips; cards keep `actionsJson`, quick replies, feedback; data chips from `cardJson` |
| Empty states | `components/EmptyState.kt` (013 A-35) | `BubbleSize.LARGE` 160 on empty days; copy by time band |

### 4.1 Progress — where each item goes (D-110)
`ProgressScreen` becomes `TopicSelector` + `KalilChart(topic)` + a topic card list:

| Topic | Cards under the chart, in order |
|---|---|
| קלוריות | `ConsistencyCard` (D-73, 8 weekly bars), `WeeklySummaryCard` + Story button, `PatternsCard` |
| משקל | the „שקילה“ pill, `MaintenanceCard` (when in maintenance), `RegainNote` (when shown), the unconfirmed-weigh-in note, `ConsistencyCard`, `PatternsCard`, link „כל השקילות“ |
| צעדים | `ConsistencyCard`, `PatternsCard`, link „אימונים ←“ (Movement) |
| חלבון | `ConsistencyCard`, `PatternsCard` |

The „עוד“ menu keeps „צומות קודמים“ (→ `FastingDest` list) so T463's 2 taps stay.

### 4.2 Today — key order (spec FR-V20)
The keys keep the 1.9.3 order: `backup`, `sleep_line`, `what_moved`, header, `hero`, `past`, `ahead`, `next`, `spotlight`, `coach_cards`, `areas`, `med`, `status`, `footer`.
- **`hero` reads `TodayLayoutPolicy`:**
  - `Hero.FASTING` → the restyled `FastingHero`;
  - otherwise → `RingCluster`.
- **`areas` is the 2×2 grid,** with weight spanning two columns when fasting is off.

## 5. The bubble (FR-V12/V13, D-104)
- **`BubbleMood`** has two parts:
  - **the rules:** a pure `:core` mapping, `app/kalil/core/brand/BubbleMood.kt`, test-first. Its inputs are the local time, the close-day time, the screen's companion kind, and one-shot events (`Saved`, `DayClosed`, `ClaudeReading`). It returns `MORNING, COMPANION, SLEEPY, NICE_JOB, CLOSED, THINKING`;
  - **the UI controller:** in `ui/components/KalilBubble.kt`, it maps that enum to `BubbleKind`.
- **No input that carries a value.** The event types hold no numbers (SC-V5, structural). The v4 water-goal cup is not built.
- **Greeting text** (Today only):
  - 04:00–10:59 „בוקר טוב“;
  - 11:00–16:59 „צהריים טובים“;
  - 17:00–20:59 „ערב טוב“;
  - 21:00–03:59 „לילה טוב“.
- **Placement rules from 013 stay:**
  - no bubble on medication routes or with the low-intake line;
  - one bubble per screen;
  - the SC-B3 distance ≥ 48 dp.

## 6. Performance (SC-V4)
- **Budgets:** `docs/stack.md` §4. Today renders in < 300 ms, and log → UI is < 100 ms.
- **Benchmark:** `android/benchmark/.../KalilBenchmarks.kt` gets two Macrobenchmark scrolls, Today and Food, measuring `FrameTimingMetric`. They are compared to the T660 baseline: no frozen frames, and janky frames < 5 %.
- **Infinite transitions:** the water wave, the "now" pulse and the bubble float pause off-screen (`LocalLifecycleOwner` + visibility) and under reduce-motion.
- **Recomposition:** the charts are drawn by Vico. On selection, the readout recomposes alone, never the plot.

## 7. Order (matches tasks.md)
1. **Foundations:** tokens, shapes, type, motion, haptics.
2. **`:core` rules:** T690.
3. **Components:** scaffold, header, rings, tiles, chart + `ChartSeries`, full view, save moment.
4. **Screens:** Today → Food → Add → Progress → Water/Weight → Fasting → Movement → More → sheets → empty → Claude → token-only restyle.
5. **Motion pass:** transitions and predictive back.
6. **Quality:** a11y, 200 %, RTL, dark, perf, goldens.
7. **Release:** QA F77–F84, drift, release.

## 8. Risks touched
- **New:** R77–R82.
- **Existing:**
  - R60 (the split adds taps: home keeps the Food action and the tile actions);
  - R61 (one writer, `ChangeWriter`);
  - R72 (the bubble next to a number) and R73 (the safety line reads as advice: nothing here changes it);
  - the tap budgets (SC-H3/SC-H4).

See `docs/risks.md`.
