# Plan: Kalil as a professional tool with a face (014) → v1.9.4

**Base:** `main` with 1.9.3 merged (ab6ee287). File and line references were re-checked against that `main` on 2026-12-07 (`docs/reviews/2026-12-07_014-pre-build-check.md`); line numbers are approximate (~). **T660 re-checked every file:line below against the code on 2026-12-07 (branch `014-pro-redesign` at `5b493ff`): all 20 references still point at the named code; none had drifted. One was made more precise (the FAB: defined in `FoodSelection.kt`, drawn by `FoodDayScreen.kt`).**
**No schema change, no backup change:**
- no new table, column, DataStore key or backup field;
- `FROZEN_V6_SHA256` and backup format 4 stay.

**No new library:**
- Compose BOM 2026.11.01 (Material 3 Expressive is already in use: `MaterialExpressiveTheme`);
- Vico 3.3.1;
- Navigation 2.10.2.

**Reviews:** this plan includes the fixes from `docs/reviews/2026-12-06_014-architect-review.md` and the 2026-12-07 pre-build check.

## 1. Tokens

### 1.1 Area colour roles (FR-V01, D-103, D-108)
**The new file:** `ui/theme/KalilAreaColors.kt`.
- `data class AreaRoles(accent, container, onContainer, track, text, button, onButton)`.
- `KalilAreaColors(food, water, weight, movement, fasting)`, provided through `LocalKalilAreaColors`, light and dark (exposed as `KalilTheme.area`).
- **The same values in every theme.** Only the brand roles change per theme.
- **Replaces** the per-area fields of `KalilDataColors` (`calories` `#C8742A`, `water`, `weight`, `movement`, `fasting`). Those fields delegate to `KalilAreaColors`, so the Compose callers (rings, charts, tiles) read one source.
- **Resources:** notifications, the fasting Live Update and widgets read `res/values/colors.xml` (`data_fasting` in `FastingOngoing.kt` ~:159, re-checked T660, `data_water` in `ReminderScheduler.kt` ~:375/514/537, re-checked T660, `data_claude` in `ClaudeNotifier.kt` ~:204, re-checked T660). T661 sets each `data_*` to the new accent and adds a test that each equals its `KalilAreaColors` accent. Widgets keep their layout (Out) but get the same `data_*` colours.

| Area | Light accent | Light container | Light on-container | Light text (+ button fill) | Dark accent (= dark text, dark button) | Dark container | Dark on-container |
|---|---|---|---|---|---|---|---|
| Food / calories | **`#B5631C`** | `#FBE7D3` | `#7A4313` | **`#9A5214`** | `#F0A35E` | `#3A2413` | `#FBD7B5` |
| Water | `#1D6FC2` | `#D9EAFB` | `#0D4A86` | **`#1A63AD`** | `#5AA6F0` | `#12304D` | `#CFE4FB` |
| Weight | `#1E7A5A` | `#D3EEE2` | `#0F3B30` | **`#1A6E51`** | `#6FD3A6` | `#133A2E` | `#CDEFDF` |
| Movement | `#D9475A` | `#FBDDE1` | `#8A1F2B` | `#B8323F` | `#F07C88` | `#3E1A20` | `#FBD3D8` |
| Fasting | `#4C5FD5` | `#E0E3FA` | `#2A3590` | **`#4354C4`** | `#8C9BFF` | `#1F2550` | `#D5DAFC` |
| Track (all) | `#EEE8DA` (calorie ring keeps §P `#F8EEE5`) | | | | `#21382F` | | |

- **`onButton`:** light = white on the light `text` tone; dark = ink `#0F3B30` on the dark accent.
- **Measured on 2026-12-07** (WCAG, against cream `#F4EFE3`, white cards and each container):

| Area | text / cream | text / container | onButton / button (light) | accent / cream | accent / container | ink / dark accent |
|---|---|---|---|---|---|---|
| Food | 5.10 | 4.87 | 5.85 | 3.84 | 3.67 | 5.98 |
| Water | 5.33 | 4.99 | 6.12 | 4.46 | 4.17 | 4.83 |
| Weight | 5.39 | 5.04 | 6.19 | 4.59 | 4.29 | 6.84 |
| Movement | 5.13 | 4.64 | 5.89 | 3.66 | 3.31 | 4.70 |
| Fasting | 5.54 | 5.01 | 6.36 | 4.69 | 4.23 | 4.88 |

- **Why the text tones changed:** the first 014 tones (food `#A85B17` 4.39, water `#1D6FC2` 4.46 on cream; 4.17–4.29 on the containers) and white on the food and movement accents (4.41, 4.20) were below 4.5.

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

**Contrast test:** T661 extends `ThemeQualityTest` (013; 5 themes × light/dark × 3 contrast levels) to every role pair:
- `text` on the surface, the cards and the container; `onContainer` on the container; `onButton` on `button`: ≥ 4.5:1;
- the accent against the surface, the track and the container: ≥ 3:1;
- the `colors.xml` `data_*` values equal the accents.

If a value fails, snap it to the nearest passing step of the same hue and log it in `ops/questions.md`.

**Over-target colour:** `KalilDataColors.caloriesOver` (`KalilRing.kt` ~:48, re-checked T660) no longer paints any ring or bar. The ring draws its over-lap in the same accent at 40 %. A test asserts that no chart or ring uses it.

### 1.2 Shape and type (FR-V02)
- **`ui/theme/Shape.kt`:**
  - `KalilShapeScale` gains `tile = 28`, `sheet = 32`, `fab = 22`, `hero = 40`; *(superseded by A-29: tile and sheet reuse M3's `largeIncreased` / `extraLarge` — `ui/theme/Shape.kt`)*
  - `CardShape` becomes 28 (from `large` 24); `HeroShape` stays 28;
  - sheets use 32 at the top.
- **`ui/theme/Type.kt`:**
  - **new roles:** `heroNumber` (40/800, proportional), `display` (56/800), `screenTitle` (26/800), `cardTitle` (20/700) and `axis` (**12**/400, tabular);
  - **minimum size:** 12 sp everywhere, so `labelSmall` moves from 11 to 12 (the ring unit uses it);
  - **no remapping of M3 slots:** `displayMedium`, `headlineSmall` and `titleLarge` already style the hero number, the EmptyState title, the capture sheet and the close-day titles, so changing them would restyle those by accident. The new roles live on a new `KalilTheme.type` (today `KalilTheme` only has `data`).
- **Touch:** every new control sits in a 48 dp `minimumInteractiveComponentSize`, even where its visual is 44.

### 1.3 Motion (FR-V03)
- **The scheme** (`ui/theme/KalilTheme.kt` ~:27, re-checked T660): `MotionScheme.standard()` becomes `MotionScheme.expressive()`. `KalilMotion` already holds expressive values (its KDoc says the swap "changes nothing visible"); T662 proves it with the existing motion tests.
- **Data never bounces:**
  - reuse the existing `KalilMotion.value()` spec (damping 1.0, stiffness 380); no new `dataSpatial`;
  - every ring, bar, line-draw and count uses it or a tween;
  - the expressive overshoot specs are only for controls (FAB, sheets, chips, the bubble, the tray).
- **Tokens:**
  - **kept as they are:** `ringFill` (no-bounce) and `stagger` (40 ms, cap 6);
  - **one new:** `countUp`, 600–900 ms `tween(easing = EaseOutCubic)`.
- **Reduce motion:** every new animation reads `rememberReduceMotion()` (`KalilMotion.kt` ~:93, re-checked T660), which combines Kalil's setting (`LocalReduceMotion`) with the system animator scale. For SC-V3, reuse the 1.9.3 `LocalBubbleFrameObserver` frame-clock seam and generalise it into `assertNoSpatialFrames`.

### 1.4 Haptics (FR-V04)
`ui/haptics/KalilHaptics.kt` already has the vocabulary. The new call sites:
- the chart scrub: `SEGMENT_FREQUENT_TICK` (as the existing scrubs);
- the save moment: `CONFIRM`. The 1.9.3 `ConfirmMorphButton` already fires CONFIRM, so the save moment must not fire a second one (one haptic per save);
- close day: `CONFIRM` once.

Nothing new is added to the vocabulary.

## 2. Components (new or changed in `ui/components/`)

| Component | New or changed | What | Notes |
|---|---|---|---|
| `KalilScaffold` | new | floating pill nav, FAB slot, change-bar slot, content padding | replaces `ShortNavigationBar` (`KalilApp.kt` ~:417, re-checked T660). **It never hides while a tab shows; it is absent in the add flow** (`AddFoodDest`, the tray: §P C3). Colours: container `primary`, selected pill `primaryContainer`, labels `onPrimary`. Font scale ≥ 1.5: unselected items are icon-only (labels kept in semantics). The bottom padding is the measured stack height (`SubcomposeLayout` or `onSizeChanged` → `PaddingValues`), so a two-line change bar at 200 % never covers the last row. The Claude unread dot sits on „עוד“. |
| `KalilFab` | changed (`CaptureFab.kt`; in 1.9.3 drawn only by Food, `FoodSelection.kt` ~:135 defines it, `FoodDayScreen.kt` ~:342 draws it; re-checked T660) | 64 dp, corner 22, `primaryContainer` (mint in „קליל“; other themes follow their scheme); `+` → `✓` morph | **moves into `KalilScaffold`, on all four tabs (D-109).** Tap = the `KalilFabMenu` sheet with the `TodayScreen.kt` `captureActions` order, restyled; long-press = `CaptureMethod.CLAUDE`, unchanged. The day: Food and Today → `rememberDayCapture` for the day on screen (the D-94 question; hidden on a day ahead, a closed day and in selection mode, as today); Progress and More → today. Keeps `kalilShared(SharedKeys.CAPTURE)`. The morph is driven by `SaveMomentState`. Fix the stale `KalilFabMenu.kt` KDoc. |
| `ScreenHeader` | new | bubble (`BubbleSize.HEADER` 56) + title + subtitle + ≤ 2 actions or one chip | Built on the 1.9.3 `AreaScaffold` (`AreaScreens.kt` ~:75, re-checked T660) and `BubbleTitle`. `BubbleSize` (`KalilBubble.kt` ~:94, re-checked T660) becomes SMALL 40, HEADER 56, MEDIUM 72, LARGE 160; the 1.9.3 off-screen, lifecycle and reduce-motion gating (`LocalBubbleFrameObserver`) stays. The bubble is null on medication routes, while the low-intake line shows, and when another bubble is on screen. |
| `RingCluster` | new | calorie ring 150 + three macro rings 42 *(superseded by A-3: a protein ring only, when `proteinTargetG` exists)*, footer with the Food action | reuses `KalilRing.kt` `drawProgressRing`; draws the over-lap (same accent, 40 %); medication protein line and chips in a slot under the macros |
| `AreaTile` | changed (`AreaCard.kt`; Today's `HomeAreaCards`, `HomeCards.kt` ~:118, re-checked T660) | container colour, corner 28, 120 dp, **one quick action**, `kalilShared(key)` | water = the last drink again („+N“, `waterPill` ~:201 re-checked T660, kept for J16/SC-H3), weight שקילה, movement + אימון, fasting התחל/סיים (a new tile: Food moves into the hero); `span = 2` for weight when fasting is off; the water wave is `Canvas` + `rememberInfiniteTransition`, stopped under reduce-motion and off-screen |
| `MealTimeline` | new (`ui/food/`) | rail (time, dot, line) + meal card states: logged, now, later, closed | reuses `MealSlotSection` content and the 012 item rows; the dot pulse is an infinite transition, off under reduce-motion |
| `KalilChart` | new | readout + range + plot + full-view button; bar and line | wraps Vico (§3.2); fed by `:core` `ChartSeries` |
| `ChartFullView` | new route | `ChartFullDest(topic, range)` *(as built: `topic: String, range: String, section: String? = null` — A-15)* | §3.4 |
| `SaveMoment` | new | a `CompositionLocal` controller: FAB morph, bubble hop, count-up trigger | driven by the write kinds in spec FR-V40; the change bar (D-89) is unchanged and stays the undo |
| `AreaHero` | new | area-coloured hero container for area screens | Water glass, Weight chart-as-hero, Movement ring, Fasting clock |
| `MealTray` | changed | floating 64 dp pill („סיום“ already in 1.9.3, `tray_done`) | amends §P MealTray (56 dp docked). Logic unchanged: each „+“ saves at once (D-90); the last-change line with „בטל“ and „סרוק עוד“ stay. |

**Previews:** each component gets previews in he/en, light/dark and 200 % font, in `KalilPreviews.kt` style.

## 3. Charts (FR-G01…G08, D-106)

### 3.1 `:core` — `app/kalil/core/chart/ChartSeries.kt` (new, test-first)
```kotlin
enum class ChartRange { WEEK, MONTH, QUARTER, YEAR }   // 7 d, 30 d, 13 rolling 7-day buckets, 12 calendar months
enum class ChartDayKind { LOGGED, FASTED, PARTIAL, PENDING, TODAY, EMPTY }   // FR-G03 table; `core/day/DayKind` already exists
data class ChartPoint(
    val start: LocalDate, val end: LocalDate,           // a day, or a bucket
    val value: Double?,                                 // null = nothing counted
    val kind: ChartDayKind,                             // day points; buckets use LOGGED/EMPTY
    val target: Double?,                                // that day's target (bucket: average of its days)
    val loggedDays: Int, val totalDays: Int,
    val partialData: Boolean = false,                   // protein: some entries without protein
    val trend: Double? = null,                          // weight only
)
data class ChartSummary(val average: Double?, val min: Double?, val max: Double?,
                        val daysOk: Int, val daysCounted: Int, val change: Double? = null)
// as built: `change` lives in a separate WeightSummary(trendNow, change, weighIns, lowest); a bucket ChartPoint keeps
// its own day points (`days`), and `summary` reads days, never buckets (T688, BUG-161)
object ChartSeries {
    fun daily(days: Map<LocalDate, DayInput>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun bucketed(days: Map<LocalDate, DayInput>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun weight(weighIns: Map<LocalDate, Double>, trend: Map<LocalDate, Double>, today: LocalDate, range: ChartRange): List<ChartPoint>
    fun summary(points: List<ChartPoint>, ok: (value: Double, target: Double?) -> Boolean): ChartSummary
    fun ticks(min: Double, max: Double, startAtZero: Boolean, maxTicks: Int = 4): List<Double>   // nice 1/2/2.5/5 × 10^n
}
data class DayInput(val value: Double?, val target: Double?,
                    val state: DayStateKind?,            // core/day/DayState.kt: COMPLETE, PARTIAL, FASTED
                    val logged: Boolean,                 // LoggedDay.isLogged (D-73), reused
                    val pendingPhotos: Int, val missingProtein: Boolean = false)
```
**Rules:**
- **Day kind:** `today` is the logical day (`logicalday/LogicalDay.kt` with the profile's `dayStartHour`, default 4; never a hard-coded 04:00). The kind follows the FR-G03 table, in this order *(superseded by A-6: TODAY, PENDING, FASTED, PARTIAL, LOGGED, EMPTY — `ChartSeries.kind`)*:
  1. today (not over) → TODAY;
  2. `DayStateKind.FASTED` → FASTED (value 0);
  3. `DayStateKind.PARTIAL` → PARTIAL;
  4. pending photos > 0 → PENDING;
  5. `LoggedDay.isLogged` → LOGGED (D-73's rule, reused);
  6. otherwise → EMPTY (value null).
- **Averages and the summary count LOGGED and FASTED only.**
- **Targets:**
  - each day carries its own target from `core/target/DayTarget.kt` `DayTarget.kcal(…)` (`GoalCheck` holds only BMI and goal checks);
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
  - water: the day's drinks against `ProfileEntity.waterGoalMl` (default 2500);
  - weight: `trend/WeightTrend.kt`.
- **Replaced:** `ChartRange` in `ProgressScreen.kt` (~:332, re-checked T660; `TWO_WEEKS, MONTH, THREE_MONTHS, ALL`) and `ProgressUiState.windowed` (~:335, re-checked T660). The old "ALL" range is gone; older history lives in the full view's table, Food's 📅 list and „כל השקילות“ (assumption #5).
- **Tests (SC-G1):**
  - windows of 7, 30, 13×7 and 12 months;
  - every `ChartDayKind`;
  - a FASTED day counts as 0;
  - PARTIAL, PENDING and TODAY are excluded from averages;
  - per-day targets;
  - a year that crosses a calendar year; a DST day; the `dayStartHour` boundary (default 4 and a non-default 6);
  - weight trend points on days without weigh-ins;
  - the water goal;
  - the rolling week ≠ the D-73 Sun–Sat week;
  - ticks are clean numbers.

### 3.2 Vico mapping (`ui/components/KalilChart.kt`)
- **Direction (D-106, keeps R-02):**
  - the chart is laid out **LTR inside RTL screens**, exactly as `ProgressScreen.kt` (~:483, re-checked T660) does today (`CompositionLocalProvider(LocalLayoutDirection provides Ltr)`);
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
  - drag selection: `CartesianMarkerController.rememberShowOnPress(consumeMoveEvents = true)` with `rememberVicoScrollState(scrollEnabled = false)`, zoom off (Vico 3.3.1 has no `Interaction.Pointer`; T666's spike confirms the press-and-drag path first);
  - per-entry colours: `ColumnCartesianLayer.ColumnProvider`;
  - a `SEGMENT_FREQUENT_TICK` haptic when the index changes;
  - vertical drags go to the parent scroll.
- **Readout:** plain Compose above the chart. Number changes use `countUp`. The TalkBack text is in copy.md §Charts.
- **Keyboard:** `Modifier.onPreviewKeyEvent` on the chart:
  - ← older, → newer, in both languages (the chart is LTR);
  - Home / End jump to the ends;
  - Escape clears the selection.
- **Motion:** bars grow with `dataSpatial`, staggered left → right, 300 ms in total; the line draws in 1,000 ms; under reduce-motion, nothing animates. *(Superseded by A-30: no `dataSpatial` token — `KalilMotion.value()`; as built see spec FR-G08's note.)*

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
- **The route:** `@Serializable data class ChartFullDest(val topic: ChartTopic, val range: ChartRange)` *(as built: strings plus `section: String? = null`, A-15)*. Typed Navigation 2.10, like the 011 destinations. It is a plain screen, not a sheet, because predictive back and the table need room. Process death restores the topic and range from the route.
- **What it shows:**
  - the chart at 220 dp;
  - the summary tiles (`ChartSummary`);
  - for calories: the macro split, and „איך נקבע היעד“ (the old Target tab composables);
  - the table: a `LazyColumn`, 31 rows, then „עוד N“.
- **Row taps:** there is no day route (`FoodRoute` and `WaterDest` are `data object`s). A row calls the shared `SelectedDay.jumpTo(day, today)` (as `HistoryViewModel` does), then navigates:
  - calories and protein → Food on that day;
  - water → Water on that day;
  - weight → that weigh-in's editor;
  - steps → nothing;
  - week and month rows → expand to their days.
- **Transition:** it enters from the **end side**, spatial default, with predictive back. `KalilNavTransitions` (`SharedTransitions.kt` ~:56, re-checked T660) is fade-through only, so T667 adds one `slideIntoContainer`/`slideOutOfContainer` pair for `ChartFullDest` (reduce-motion → fade).

### 3.5 `:core` small rules (T690, test-first; reuse before writing)
| Rule | File | Rule text |
|---|---|---|
| `GoalProgress` | new `core/target/GoalProgress.kt` | `(start − trend) / (start − goal)`, clamped 0–1 (the UI shows a whole %). Only in `Mode.LOSS` (`TargetCalculator.kt`) with start > goal; otherwise null → „שמירה על משקל“. `start` = the first weigh-in on record: no start weight is stored (`ProfileEntity` has `goalWeightKg` only). |
| Walk minutes | **reuse** `core/habits/Walking.kt` | add `WalkMinutes.forRemaining(steps)`: null at or above the goal; else ⌈remaining ÷ `BRISK_STEPS` (100)⌉, capped at 90 |
| Backup staleness | **reuse** `BackupAge.stale` (24 h; never backed up = not stale) and Today's `backupBroken` | no new rule *(as built: Today's rule moved into `:core` as `BackupAge.broken`, and More's row words it through `BackupRow` / `BackupLine` — the same rule, shared; T688 PT-06 makes `BackupRow.line` branch on it)*. The first plan's 48 h `BackupFreshness` is dropped: two rules would disagree between Today and More. |
| `FastWeek` | new `core/habits/FastWeek.kt` | 7 pills from `FastHistory`, the logical days ending today: FULL (reached the planned hours), SHORT (ended early), ACTIVE (today, running), NONE; plus the counts for the plural line |
| Time bands | new `core/brand/BubbleMood.kt` (§5) | `dayStartHour` → 10:59 MORNING; 11:00 → the close-day time COMPANION; the close-day time → `dayStartHour` SLEEPY |

## 4. Screens — code touch points
| Screen | Files | Change |
|---|---|---|
| Scaffold | `ui/KalilApp.kt` (~:417 the bar, re-checked T660) | `KalilScaffold`; routes unchanged; the FAB moves from Food to the four tabs; `T612NavigationTest` D01 ("no FAB on Today") is updated on purpose |
| Today | `ui/today/TodayScreen.kt` (list ~:615–745; `captureActions` ~:765; re-checked T660), `HomeCards.kt`, `FastingHero.kt`, `components/AreaCard.kt` | §4.2 |
| Food | `ui/food/FoodDayScreen.kt`, `FoodMeals.kt` | `MealTimeline`; the day row with swipe + ‹ ›; **a 24 dp gap between the header and the day summary** *(as built 36 dp, question #11)*; item rows unchanged (012 D11-06); the FAB leaves `FoodSelection.kt`; the empty day's `empty_bubble` goes MEDIUM → LARGE 160 |
| Add | `ui/add/*` (`AddFoodDest` stays a route) | styled as a sheet; two way tiles (צלם, Claude) *(superseded by A-9/A-37: „צלם ב-Claude“, „הדבק“, „הזן ידנית“, „האוכל שלי“, „צלם לאחר כך“)* + the field's scan icon (FR-W61); the tray floats; logic unchanged |
| Progress | `ui/progress/ProgressScreen.kt`, `ProgressViewModel.kt` | §4.1 |
| Areas | `ui/areas/AreaScreens.kt`, `ui/today/WaterCard.kt` (`DrinksCard`, `CupsEditor`), `ui/movement/*`, `ui/components/WeightDialog.kt` | `AreaHero` family, `KalilChart`, the bottom primary action; Water's buttons = his `DrinkCups.visible` + „עוד“ + „ערוך כוסות“; the weigh-in is already typed (± added) |
| Fasting | **new** `ui/fasting/FastingAreaScreen.kt` + `FastingDest` | *(as built: its own `FastingClock` for the live `H:MM:SS` and editable corners; the corners use `FastingTimer`'s `TimeText`, drift D14-06)* built from `ui/today/FastingHero.kt`, `components/FastingTimer.kt`, `FastWeek`, the past-fasts list (T463) (`FastingSplitHero`, `FastingCard`) and a link to `SettingsRoute(SettingsSection.MY_DAY.name)` (there is no FASTING section). More › צום opens `FastingDest` when fasting is on, otherwise MY_DAY as today (`KalilApp.kt` ~:927/935: `openMoreItem` and its `FASTING` branch, re-checked T660) |
| More | `ui/more/MoreScreen.kt` | 3×2 `AreaTile` grid + list, including „צומות קודמים“; the backup row uses the `BackupBanner` style when Today's `backupBroken` is true (`BackupAge.stale` or a failed backup) |
| Close day | `ui/closeday/*` | the CLOSED bubble at MEDIUM 72, ✓ draw, button → „היום נסגר ✓“; options unchanged |
| Claude | `ui/claude/*` | header, chips; cards keep `actionsJson`, quick replies, feedback; data chips from `cardJson` |
| Empty states | `components/EmptyState.kt` (013 A-35) and Food's `empty_bubble` | `BubbleSize.LARGE` 160 on empty days; copy by time band |

### 4.1 Progress — where each item goes (D-110)
`ProgressScreen` becomes `TopicSelector` + `KalilChart(topic)` + a topic card list:

| Topic | Cards under the chart, in order |
|---|---|
| קלוריות | `ConsistencyCard` (D-73, 8 weekly bars), `WeeklySummaryCard` + Story button, `PatternsCard` |
| משקל | the „שקילה“ pill, `MaintenanceCard` (when in maintenance), `RegainNote` (when shown), the unconfirmed-weigh-in note, `ConsistencyCard`, `PatternsCard`, link „כל השקילות“ |
| צעדים | `ConsistencyCard`, `PatternsCard`, link „אימונים ←“ (Movement) |
| חלבון | `ConsistencyCard`, `PatternsCard` |

The „עוד“ menu keeps „צומות קודמים“ (→ `FastingDest` list) so T463's 2 taps stay.

### 4.2 Today — order and hero (spec FR-V20)
- **The order is 1.9.3's** (`TodayScreen.kt` ~:615–745, re-checked T660): header (unkeyed), `backup`, `sleep_line`, CoachMark 0, `what_moved`, `safety_card`, `hero`, CoachMark 1, `past`/`ahead`/`next`, `spotlight`, `coach_cards`, `areas`, `med`, `status`, `footer`.
- **`hero` reads `TodayLayoutPolicy.Hero`** (`RING, FASTING, CALM`):
  - RING → `RingCluster` with the Food part, `CalcLink` under it, and `FastingCard` while Eating/Open;
  - FASTING → the restyled `FastingSplitHero` / `FastingCard`;
  - CALM → the life-mode card, unchanged.
  - Ring tap → the Calories full view at „איך נקבע היעד“ (replaces `SharedKeys.RING` → Progress › Target); ring long-press → `DayTimelineSheet`, unchanged.
- **The header row:** ‹ › and the date in the subtitle, 📅, and ⋮ (the old avatar menu, settings, the rings legend). The week chip („השבוע: X מתוך Y“) moves into the hero footer.
- **`areas` is the 2×2 grid** (Water, Movement, Weight, Fasting), weight spanning two columns when fasting is off.
- **Kept selectors (SC-H3 `F65HomeBudgetTest`, J16):** the Food part's „Opens Food“ node, „Add food“, the per-meal summary text and the water tile's „+N“ pill. Any selector that has to move is listed in T660's screen map and the test changes in the same commit.

## 5. The bubble (FR-V12/V13, D-104)
- **`BubbleMood`** has two parts:
  - **the rules:** a pure `:core` mapping, `app/kalil/core/brand/BubbleMood.kt`, test-first. Its inputs are the local time, the close-day time, the screen's companion kind, and one-shot events (`Saved`, `DayClosed`, `ClaudeReading`). It returns `MORNING, COMPANION, SLEEPY, NICE_JOB, CLOSED, THINKING`; *(as built since T688: `ClaudeReading` and the THINKING mood removed — no producer; the Claude screen keeps its own THINKING bubble, FR-V42, drift D14-04)*
  - **the UI controller:** in `ui/components/KalilBubble.kt`, it maps that enum to `BubbleKind`.
- **No input that carries a value.** The event types hold no numbers (SC-V5, structural). The v4 water-goal cup is not built.
- **Greeting text** (Today only): the 1.9.3 `Greeting.forHour` (`core/today/TodayHeader.kt`, 5/12/17/22) stays unchanged. Only the bubble follows the bands.
- **Companions:** Today FOOD, Food FOOD, Progress PROGRESS, More SETTINGS; an area screen always shows its own kind. COMPANION is a `:core` result, not a `BubbleKind`: the UI maps it to the screen's kind.
- **Placement rules from 013 stay:**
  - no bubble on medication routes or with the low-intake line;
  - one bubble per screen;
  - the SC-B3 distance ≥ 48 dp.

## 5.1 „הראה לי“ — the three-step walk (FR-V51, T692)
- **Where:** `ui/today/WhatMovedCard.kt`'s „הראה לי“ starts it (in 1.9.0 it opened the three tips; those stay as `coach_1…3`). A `WalkOverlay` on the Today route draws three anchored cards with „הבא“ / „סיום“: the hero's „+ הוסף“, the „אוכל“ nav item, and a demo change bar above the pill.
- **Anchors** are `onGloballyPositioned` bounds published by the hero and `KalilScaffold` (no new node ids in tests: the existing content descriptions find them).
- **It writes nothing:** the demo bar is a stateless `ChangeBar` with fake text, not `ChangeWriter`; no Room row, no journal entry. Only `DeviceLocalStore` keeps „seen“, like the 1.9.0 tips.
- **What's new 1.9.4** offers it once („להראות לך איפה הכל?“, owner #8). TalkBack: each card is announced and focus moves to its anchor; reduce motion → cards appear without movement; back or „סיום“ ends it at any step.

## 6. Performance (SC-V4)
- **Budgets:** `docs/stack.md` §4. Today renders in < 300 ms, and log → UI is < 100 ms.
- **Benchmark:** `android/benchmark/.../KalilBenchmarks.kt` already has `scrollToday` (`FrameTimingMetric`); add a Food scroll. They are compared to the T660 baseline: no frozen frames, and janky frames < 5 %.
- **Infinite transitions:** the water wave, the "now" pulse and the bubble float pause off-screen (`LocalLifecycleOwner` + visibility) and under reduce-motion.
- **Recomposition:** the charts are drawn by Vico. On selection, the readout recomposes alone, never the plot.

## 7. Order (matches tasks.md)
1. **Foundations:** tokens, shapes, type, motion, haptics.
2. **`:core` rules:** T690.
3. **Components:** scaffold, header, rings, tiles, chart + `ChartSeries`, full view, save moment.
4. **Screens:** Today → Food → Add → Progress → Water/Weight → Fasting → Movement → More → sheets → empty → Claude → token-only restyle.
5. **Motion pass:** transitions and predictive back.
6. **Quality:** a11y, 200 %, RTL, dark, perf, goldens.
7. **The walk (FR-V51, T692)** after What's new (T683).
8. **Release:** QA F77–F84, drift, release.

## 8. Risks touched
- **New:** R77–R82.
- **Existing:**
  - R60 (the split adds taps: home keeps the Food action and the tile actions);
  - R61 (one writer, `ChangeWriter`);
  - R72 (the bubble next to a number) and R73 (the safety check reads as advice: `safety_card` is restyled only);
  - the tap budgets (SC-H3/SC-H4).

See `docs/risks.md`.
