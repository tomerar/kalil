# Spec: charts you can read, analysis you can trust (015) → v1.9.6

**Status:** Ready for STEP 0 after the architect fresh review (`docs/reviews/2026-12-08_015-architect-review.md`, Amendments A-1…A-21) and the design + Vico review (`docs/reviews/2026-12-08_015-design-review.md`, Amendments A-22…A-34, owner answers of the same day). Written 2026-12-08 from the owner's answers of the same day. It builds after 1.9.5 is merged and the public release is out (the owner's order). STEP 0 (T700) runs a Goldfish review, and its accepted findings become binding Amendments.
**Decisions:** D-111…D-118. **Principle:** P18. **Risks:** R83…R86. **QA flows:** F85…F90. **Tasks:** T700…T716.
**No schema change, no backup change.**
- Schema 6 and backup format 4 stay.
- Every number comes from data Kalil already stores: weigh-ins, food, water, steps, micro-workouts, `target_history`.
- New calculations live in `:core` and are written test-first (Constitution II, VI).
- **One library bump:** Vico 3.3.1 → 3.4.0, the same API family (plan §1).

**Read with:**
- [research.md](./research.md): sources, and the owner's answers;
- [gaps.md](./gaps.md): the current code, with file:line and before pictures;
- [plan.md](./plan.md), [ux-flows.md](./ux-flows.md), [copy.md](./copy.md), [tasks.md](./tasks.md), [qa-flows.md](./qa-flows.md);
- [mockups.html](./mockups.html) and [`screens/`](./screens/).

**The 014 chart rules still bind** (FR-G01…G08, D-106, D-108, R-02) except where this spec amends them by name. **It amends:** FR-G01 (heights), FR-G02 (grid alpha, up to 5 ticks in the full view), FR-G07 (six tiles, the pair section), FR-V23 (the date) and D-106 (zoom in the full view). It clarifies D-108: the pair is two single-area charts aligned on time, never one plot of two areas (D-114).

## Why
- **The owner (2026-12-08):** "What I miss most is the data analysis. On the web you see an X and a Y axis, it looks like a real dashboard; in the app it looks *drawn*."
- **He wants both:**
  - **the look:** professional axes, a dashboard you read at a glance;
  - **the content:** how fast he is losing, when he will get there, how this month compares with the last, and what he eats against what he burns.
- **What exists:** Kalil already computes most of this (the trend, the adaptive expenditure, per-day targets). It only draws the raw series.

## Principle P18 — every number shows how it was made
1. **A derived number names its inputs.** This covers the pace, the date, the comparison and the estimated burn.
   - Each one has a „איך חישבתי“ link that shows his own numbers in one short sheet.
   - It is never a black box.
2. **Too little data → no number, and a line that says why.**
   - A number from thin data is worse than none.
   - The line is kind and concrete: „עוד שבועיים של שקילות“, never „אין מספיק נתונים“ alone.
3. **An estimate says it is one.**
   - „משוער“ / „בערך“ / „בקצב הזה“.
   - Never a promise, never a deadline, never "you must".
4. **No judgement.**
   - No red, no score, no praise for a fast drop (P17, Constitution IV).
   - A pace above the safe cap gets one neutral line about eating a little more.

## A. Look (all charts, all topics)

### FR-D01 Height
- **The card:** the plot is 220 dp plus the 24 dp label band (was 170).
- **The full view, portrait:** 300 dp (was 220).
- **The full view, landscape:** the plot takes the height left after the app bar and the readout row, at least 200 dp.
- **At 200 % font,** the label band grows with the text as today. The plot height doesn't shrink.

### FR-D02 A calmer grid
- **Guidelines:** `outlineVariant` at 50 % alpha.
- **The base line** (0 on bars, the lowest tick on weight) stays at 100 %.
- **Near the goal line:** a guideline whose y is within 8 dp of the goal line is not drawn, so the goal never sits on a gridline (seen in the 1.9.4 calories golden).
- **Ticks:**
  - The card keeps 3–4 ticks (`ChartSeries.ticks`, `maxTicks = 4`).
  - The full view allows up to 5 (`maxTicks = 5`), from the same step set {1, 2, 2.5, 5} × 10ⁿ.

### FR-D03 Unit over the axis
- Above the top tick, aligned to the axis labels: the unit in 12 sp muted.
- **The units:** `unit_kcal`, `unit_kg`, `unit_g`, `unit_ml`, and the new `unit_steps` „צעדים“ / `unit_times` „פעמים“ (MICRO).
- **TalkBack:** the unit is part of the chart summary, not a separate node.

### FR-D04 The calorie target band
- **Topic:** CALORIES only.
- **Drawing:**
  - a band from 0.9× to 1.1× of the goal value (today's target, as the goal line), drawn by a small custom `Decoration` in `drawUnderLayers` (A-24; Vico's `HorizontalBox` draws over the bars);
  - fill = the food area `container` at 60 % alpha;
  - drawn behind the bars and the grid.
- **Meaning:** it is the same ±10 % that `ChartSeries.okCalories` counts as „ימים קרובים ליעד“, so the band and the tile tell one story.
- **Legend:** on the card, the readout detail gets „טווח היעד ±10%“ (`chart_band`), hidden while a day is selected. In the full view, a legend row under the plot is always shown (A-28).
- **Not drawn on PROTEIN, STEPS, WATER or MICRO.** Their rule is "at or above the goal", so a band would mislead.

### FR-D05 One crosshair on every topic
- **When it shows:** a selected day (tap or scrub) draws a 1 dp vertical line in `onSurface` at 55 %, across the plot, on bar and line topics alike.
- **Bars:** the other bars still dim to 30 % (FR-G05).
- **The pair chart:** the line crosses both plots (FR-D33).

### FR-D06 Lowest and highest are real days
- **The rule:** in `ChartSeries.summary`, `min` and `max` come from LOGGED days only.
- **Unchanged:** FASTED days keep counting in `average` and in `daysOk` / `daysCounted`.
- **Why:** a fast is a real 0 for the average, but „הכי נמוך 0“ reads as an error (gaps G-06).
- **If no LOGGED day exists in the range,** the tile shows „—“.

### FR-D07 Animation without rebuilding
- **The rule:** the chart model is built once per data change.
- **The grow animation:**
  - uses Vico's chart animation (plan §2.4) instead of rebuilding the model every frame;
  - FR-G08 holds: bars grow left to right, staggered, about 300 ms; the line draws in; nothing bounces; reduce motion shows the end state at once.
- **Performance gate (SC-D5):** the year range of weight (365 points) and the pair chart scrub without janky frames.

## B. The full view: zoom, pan and landscape (D-115, amends D-106 "no zoom or pan" for the full view only)

### FR-D10 Zoom and pan
- **Where:**
  - in the full view only (`ChartFullDest`), on its main chart and on the pair chart;
  - the cards on Progress and the areas stay fixed.
- **Gestures:**
  - **Pinch** zooms the time axis around the fingers. **Minimum:** the whole range ("fit"). **Maximum:** 7 days on screen (weight, or daily bar ranges) or 4 buckets (quarter, year).
  - **When zoomed in:** a one-finger sideways drag pans by whole days, one tick per day (A-22, owner). A long-press then drag scrubs. A tap selects.
  - **When at "fit":** behaviour is exactly as 1.9.4 (FR-G05): a sideways drag scrubs and a vertical drag scrolls the page.
  - **Double-tap** returns to "fit".
- **R-02 holds:** on open, the chart is scrolled to the end, so today sits on the right. Panning moves back in time to the left in both languages.
- **The value axis while zoomed:**
  - It is recomputed for the visible days (`ChartSeries.ticks` over the visible window), so a zoomed week of weight isn't flat.
  - The goal line and band follow.
- **The „הכל“ chip:** while zoomed, a chip „הכל“ appears at the end of the range row. Tapping it returns to "fit". It is 48 dp high.
- **A range change** resets the zoom.
- **Haptics:** one `SEGMENT_TICK` when the zoom reaches "fit" or the maximum. These follow the haptics setting.

### FR-D11 Landscape
- **The layout (full view in landscape):**
  - the top app bar, compact (56 dp);
  - one row with the readout at the start and the range chips at the end;
  - the plot fills the rest (FR-D01);
  - the tiles, the extra sections and the table follow below and scroll.
- **Rotating keeps:**
  - topic;
  - range;
  - the selected day;
  - the zoom window (`rememberSaveable`).
- **Cards on Progress and the areas:** nothing changes in landscape (they stay a column).

### FR-D12 No zoom for TalkBack
TalkBack users get the table and the day actions (FR-G06, FR-D14). Zoom is never the only way to a value.

### FR-D13 Labels follow the zoom
- **The time-axis label cadence** (`labelSpacing`, `dailyLabelIndices`) is computed for the visible window, not the whole range.
- **Labels never overlap.** The measured-label placer from T684 / BUG-151 applies.

### FR-D14 Accessibility additions
- **`chart_a11y`** becomes `chart_a11y_full`: topic, range, average, lowest, highest, latest day's value, target.
- **On weight** it reads: topic, range, trend now, the change, the pace (if any), and the date sentence or its fallback (FR-D22).
- **A new custom action „פתח את הטבלה“** (`chart_open_table`) on the card opens the full view scrolled to the table.
- **The pair chart is one node.** Its summary names both topics. The day actions move both. `stateDescription` reads both values of the selected day.

## C. Weight analysis (D-112, amends 014 FR-V23 "no date, no forecast")

### FR-D20 Pace (`:core` `WeightPace`, test-first)
- **Inputs:**
  - the trend points (`WeightTrend.compute`, the same as the chart);
  - the real weigh-ins: trend points with `!interpolated && !outlier` (the rule `AdaptiveTdee` and `ProgressViewModel` already use; a Health Connect weigh-in counts). `ConfirmedWeights` is only passed into `WeightTrend.compute`, as today;
  - today.
- **Window:** the 21 days ending today (the same length as `AdaptiveTdee.WINDOW_DAYS`).
- **Fitted days (A-1):** the daily trend points from the window start to the last real weigh-in in the window, inclusive. `trendNow` = the trend on that weigh-in day. A tail carried past the last weigh-in (1.9.5 #7) is never fitted.
- **Computed only when:**
  - at least 6 real weigh-ins fall in the window;
  - the first and the last of them are ≥ 14 days apart.
- **Otherwise** it returns `NotEnough(weighInsNeeded, daysNeeded)`.
- **The calculation:**
  - `kgPerWeek` = the least-squares slope of trend vs day over the window's days, × 7. Negative means losing.
  - `percentPerWeek` = `kgPerWeek / trendNow × 100`.
- **Rounding:** `kgPerWeek` to 0.1 kg for display and `percentPerWeek` to 0.1 %. The calculation keeps full precision.
- **Mode:** pace is shown in every mode. In MAINTENANCE it is the drift.

### FR-D21 Where pace shows
- **Progress › Weight topic:** the `Summary` tiles become four in a 2×2 grid:
  - „מגמה“;
  - „7 ימים“;
  - „30 ימים“;
  - **„קצב“** (new): for example „−0.5 ק״ג בשבוע“, with the detail „0.6% מהמשקל“.
  - **Nothing is lost** (D-110).
- **The Weight full view:** the tiles become 2×3 (FR-D25).
- **With no pace:** the „קצב“ tile shows „—“ and the line `pace_needs_weighins` or `pace_needs_days` (plurals). Weigh-ins are shown when `weighInsNeeded > 0`, otherwise days; `daysNeeded = max(0, 14 − (last − first real weigh-in in the window))`.

### FR-D22 The projected date (`:core` `GoalDate`, test-first; owner: "always, as a date")
**Inputs:**
- `WeightPace`;
- `trendNow`;
- `goalKg`;
- `mode`;
- today.

**Output: one of these, evaluated in this order (A-2):** None → Reached → NotEnough → NotDown → compute the weeks with the capped pace → Far → OnDate.

| Result | When | Shown (he) |
|---|---|---|
| `OnDate(day, weeks, capped)` | LOSS, pace known, trend above goal, `kgPerWeek ≤ −0.1` (losing at least 0.1 kg a week) | „בקצב הזה תגיע ל-‎78‎ ק״ג בערך ב-‎14 במרץ‎“ |
| `Far` | as `Date`, but more than 104 weeks away | „בקצב הזה זה ייקח יותר משנתיים“ |
| `NotDown` | LOSS, pace known, `kgPerWeek > −0.1` | „המגמה לא יורדת כרגע, אז עוד אין תאריך משוער“ |
| `NotEnough` | no pace yet | „תאריך משוער יופיע אחרי עוד %1$d שקילות“ (or days) |
| `Reached` | LOSS, `trendNow ≤ goalKg` | „הגעת ליעד“ (new key `goal_date_reached`, no emoji) |
| `None` | mode MAINTENANCE, or no goal set, or no trend | nothing (no line; the date tile is omitted) |

**How the date is computed:**
- `weeks = (trendNow − goalKg) / min(−kgPerWeek, TargetCalculator.maxPaceKgPerWeek(trendNow))`, kept fractional for the date and the sheet. (`TargetCalculator.weeksToGoal` rounds up to whole weeks for onboarding; the date needs days, so it is not reused, but `maxPaceKgPerWeek` is.)
- `day = lastRealWeighIn + round(weeks × 7)` days (A-29; not today), then **snapped to a fixed 7-day grid.** The grid is the Sunday on or after that day, matching the Sun–Sat weeks of D-73.
- **Why the snap:** small daily changes of pace don't move the date, and nothing is stored (research §4: Libra's date swings by months).
- **Format:** "day + month" in the app's locale (`d בMMMM` / `MMMM d`). The year is added only when the date is in another year.

**Rules:**
- **The date is never computed from a pace faster than the pace cap.** If `−kgPerWeek` is greater than 1 % of `trendNow` a week (Constitution IV), the date uses the capped pace: 1 % a week.
  - The date never rewards a crash pace.
  - FR-D23 shows the neutral line.
- **Never below a safe weight.** `GoalDate` uses the stored `goalKg` as it is. The goal itself was checked by `GoalCheck` at setup. 015 adds no new goal rule.

**Where it shows:**
- under the weight chart on Progress (the Weight topic);
- in the Weight full view (tile „תאריך משוער“, FR-D25);
- on the Weight area under „הדרך ליעד“, replacing nothing.

**The „איך חישבתי“ link:** it opens a sheet (FR-D24).

### FR-D23 A pace above the cap (Constitution IV)
- **When:** `WeightPace` over the last 21 days, **and** over the 21 days ending 7 days ago, are both faster than 1 % of body weight a week.
- **What shows:** one line under the date, in the weight area `text` colour (never red, no icon of alarm):
  - „אתה יורד יותר מ-1% בשבוע. מותר לאכול קצת יותר, וזה עוזר לשמור על התוצאה.“
- **How it is computed:** from two windows, so nothing is stored. It disappears when either window is ≤ 1 %.
- **It never:**
  - changes a target;
  - sends a notification;
  - shows in Claude's data;
  - shows in MAINTENANCE mode.

### FR-D24 „איך חישבתי“ (P18)
A bottom sheet, built from his own numbers:
1. „המגמה שלך עברה מ-‎82.4‎ ל-‎81.0‎ ק״ג ב-21 הימים האחרונים: ‎−0.47‎ ק״ג בשבוע.“ (`how_pace_1`; „עברה“, not „ירדה“, so it fits a gain too)
2. „עד היעד ‎78.0‎ נשארו ‎3.0‎ ק״ג. ‎3.0 ÷ 0.47‎ ≈ ‎6.4‎ שבועות.“
3. When capped: „לחישוב התאריך השתמשתי בקצב של 1% בשבוע, הקצב המרבי שקליל מתכנן.“ (`how_pace_capped`; never „הקצב הבטוח“, which judges)
4. „זו הערכה. היא מתעדכנת עם כל שקילה, ומעוגלת לשבוע.“
5. A link „איך קליל מחשב“ → More › „על קליל“ › the method page (D-101).

### FR-D25 The Weight full view tiles
The tiles become six, in a 2×3 grid. **New behaviour:** they stack to one column at 150 % font (the 1.9.4 full-view tiles never stacked; only the Progress `Summary` did). In MAINTENANCE or with no goal, the date tile is omitted (5 tiles).
- „מגמה עכשיו“;
- „שינוי בתקופה“;
- **„קצב“;**
- **„תאריך משוער“** (the date, or „—“ with the fallback as detail);
- „שקילות“;
- „השקילה הנמוכה“.

## D. Bar topics: comparison, energy, together

### FR-D30 Comparison with the period before (owner: a number in a tile)
- **`:core` `ChartSeries.previous(range, today)`:** the same-length window just before the visible one:
  - WEEK: the 7 days before;
  - MONTH: the 30 before;
  - QUARTER: the 13 weeks before;
  - YEAR: the 12 calendar months before.
- **`ChartSeries.compare(now, before)`** returns `delta = average(now) − average(before)`, using the same counted-day rule as the average.
- **It returns `NotEnough` unless both periods have enough counted days:** at least `max(3, 40 % of the days)` each.
- **Where:** the full view of CALORIES, PROTEIN, STEPS, WATER and MICRO gets a tile:
  - label „לעומת 30 הימים שלפני“ (per range);
  - value „‎−50‎ קק״ל ליום“, signed with U+2212;
  - no colour for direction;
  - the detail is the previous average, „לפני: 1,830“;
  - with too little data: „—“ and „אין מספיק ימים לפני“.
- **History:** `ChartFullViewModel.HISTORY_DAYS` 400 → 800, so YEAR can compare with the year before.
- **Not on weight.** Weight has pace instead.

### FR-D31 Energy balance (owner: yes, in the full view)
- **What:** in the Calories full view only, a dashed step line „הוצאה משוערת“ over the bars.
- **The data:**
  - `target_history.estimatedTdee` from the **learned** weeks only: rows whose `reason` holds an `observed=` part, written by `WeeklyTarget.kt` ~205 and read by the existing reason parser (`ProgressScreen.kt` ~745 `burn`).
  - Each day takes the estimate of the latest learned week starting on or before it.
  - Days before the first learned week have no line.
- **The drawing:**
  - 1.5 dp `LineStroke.Dashed` (4 dp dash, 4 dp gap) in the food area `text` tone;
  - its end label is „הוצאה משוערת ‎2,350‎“ (A-27: no „~“), drawn as the goal label is, at the start of the plot so the two labels never collide;
  - no points.
- **It is an estimate.** The label says „משוערת“, and the „איך חישבתי“ sheet (FR-D32) explains it.
- **D-97 stands.** No watch or Health Connect calories, ever. This is Kalil's own back-looking estimate from food and weight.
- **D-108 holds.** Intake and expenditure are the same area (energy, food colour family); no second axis.
- **Before the first learned week:** no line. The tile shows „—“ with the detail „אחרי 4 שבועות של רישום ושקילות“.
- **On QUARTER / YEAR (buckets):** the line takes each bucket's average estimate over its days that have one.

### FR-D32 The energy tile and its sheet
- **The tile „מאזן משוער“** (A-27; was „פער משוער“):
  - value = average intake − average burn over the range's days that have both an estimate and a counted intake, rounded to 10 and always signed: „‎−570‎ ליום“ (A-5, A-27);
  - detail „אכלת 1,780 · הוצאה ‎2,350‎“;
  - when intake is above the estimate: „‎+120‎ ליום“, with no colour and no warning.
  - It is rounded to 10.
- **The „איך חישבתי“ sheet:**
  - how the estimate is learned (from his food and his weight trend, weekly, 21 days);
  - the last three learned weeks with their estimate;
  - „זו הערכה שמסתכלת אחורה. קליל לא משתמש בקלוריות מהשעון.“;
  - a link to „איך קליל מחשב“.

### FR-D33 Calories and weight together (D-114; owner: two stacked charts, one crosshair)
- **Where:** a section „קלוריות ומשקל יחד“ in the Calories full view and in the Weight full view, after the tiles.
- **The layout:**
  - one readout;
  - the Calories plot (200 dp, bars, goal line, no band);
  - then the Weight plot (160 dp, trend line, weigh-in dots).
- **One shared time axis:** labels only under the lower plot.
- **Each plot keeps its own value axis on the right,** with its unit (FR-D03). Never two axes on one plot.
- **One selection index for both:**
  - tap or scrub on either plot selects the day in both;
  - the crosshair crosses both;
  - one haptic tick per day.
- **The readout:**
  - with nothing selected: „ממוצע 1,780 קק״ל · מגמה ‎−1.4‎ ק״ג“ for the range;
  - with a day selected: „יום ג׳ · 3.12 · 1,840 קק״ל · מגמה 81.2 ק״ג“.
- **Ranges:** the full view's range chip drives both.
  - On QUARTER and YEAR, calories are the existing buckets, and weight is the trend at each bucket's last day: `ChartSeries.weightAt(buckets, weightPoints)`, test-first.
  - Both plots then have the same number of x positions.
- **Zoom and pan (FR-D10)** move both plots together.
- **With no weigh-ins** in the range, the Weight plot shows the FR-V41 empty line, and the section stays.

## E. Every chart (owner: all of them)

### FR-D40 Movement
- The old `MovementHistory` (steps + micro, `MovementCharts.kt`) is removed.
- **Steps:** the `KalilChart(STEPS)` above it stays as the only steps chart.
- **Micro-workouts:**
  - become `KalilChart(MICRO)` inside `WorkoutsCard`;
  - value = done micro-workouts that day;
  - goal = none;
  - bars from 0;
  - the movement area accent;
  - the four ranges, the full view and the table like any topic.
- **`ChartTopic.MICRO`** is added in `:core`; its data is `WorkoutStats` / `DayMovement.microDone`.
- **An unknown day** (no step record) is EMPTY, never a 0 bar (FR-G03).

### FR-D41 Sparklines
- `WeekSparkline` draws today on the right in both languages (R-02). It uses the LTR plot inside RTL, like `KalilChart`.
- Its TalkBack text lists the values from the oldest to today, as now.

### FR-D42 Water and Steps areas
- They get FR-D01…D07, FR-D14 and FR-D30 through `KalilChart` and the full view.
- No other change.

### FR-D43 The haptic tick (owner: yes)
- **The per-day tick stays exactly as built:** `SEGMENT_FREQUENT_TICK`, falling back to `TEXT_HANDLE_MOVE` below API 34, once per day change, through `KalilHaptics`, which follows the app's haptics setting.
- **015 extends it to:**
  - the pair chart (one tick per day, not two);
  - the zoom limits (FR-D10).

## Success criteria
- **SC-D1:** `WeightPace`, `GoalDate`, `ChartSeries.previous/compare/weightAt`, the `summary` min/max rule and the energy series are `:core` functions with red→green tests, including:
  - the thin-data, flat, gain, reached, cap and far cases;
  - the 7-day snap;
  - January 1;
  - DST;
  - `dayStartHour`.
- **SC-D2:** the table equals the plot (SC-G2) for every topic including MICRO, and for both plots of the pair chart.
- **SC-D3:** no text node on any chart screen contains "burned", "שרפת" or a Health Connect calorie value (D-97). The pace line has no red (P17).
- **SC-D4:** goldens at 100 % and 200 %, he/en, light/dark for:
  - every changed chart;
  - the pair chart;
  - the landscape full view;
  - each `GoalDate` result.
- **SC-D5:**
  - **Macrobenchmark:** a scrub across the weight YEAR in the full view and across the pair chart has janky frames < 5 % and no frozen frames, against the 1.9.5 baseline.
  - **Unit test:** the model is built once per data change.
- **SC-D6:** after a rotation, the topic, range, selection and zoom are the same (UI test).
- **SC-D7:** TalkBack: each chart's summary includes min, max and latest; the „פתח את הטבלה“ action opens the table.
- **SC-D8 (nothing lost, D-110):** every 1.9.5 chart item keeps its place and tap count; the 7 and 30-day weight tiles are still there.

## Out (decided, not built)
- **One insight sentence over each chart:** the owner said no (2026-12-08). D-117.
- **A dual-axis chart:** never (D-114, D-108, the design-system rule).
- **A projection line drawn into the future on the chart:** it would put today away from the right edge (R-02). The date is text only.
- **An uncertainty band on the date:** none of the apps checked shows one, and the 7-day snap gives stability.
- **A daily / weekly / monthly averaging switch in the full view:** the ranges already bucket (QUARTER = weeks, YEAR = months).
- **Changing the weekly summary's "days on target" rule** (gaps G-18).
- **Fasting duration and walking-minutes charts:** not asked; a later spec if wanted.
- **Widgets:** no chart change.
- **Claude:** sees no pace, date or energy number. Claude's data stays as in 1.9.5.

## Clarifications
### 2026-12-08 (owner, after the research page; multiple choice)
- **The projected goal date:** "always, as a date". The architect had recommended "only when stable". The spec shows it whenever `GoalDate` can compute it honestly and says why when not (FR-D22).
- **Calories and weight:** two stacked, aligned charts with a shared crosshair (recommended).
- **Energy balance:** yes, in the full view, labelled as an estimate (recommended).
- **Landscape:** a landscape full view with zoom and pan (recommended).
- **An insight sentence over each chart:** no.
- **Which charts:** all of them (recommended).
- **Comparison with the period before:** a number in a tile (recommended).
- **A haptic tick on each day while scrubbing:** yes (recommended).
- **Order:** after 1.9.5 and the public release.

### Assumed, to confirm (T700 logs these in `ops/questions.md`; the builder asks at the end)
1. **The pace thresholds:** ≥ 6 confirmed weigh-ins in 21 days, ≥ 14 days apart, and −0.1 kg a week as the "moving" line. The research suggested 8 weigh-ins; 6 suits someone who weighs every few days.
2. **The date snap:** the Sunday on or after the computed day.
3. **The calorie band:** shown only on calories, at ±10 %.
4. **The micro-workouts chart:** a `KalilChart(MICRO)` rather than a text line.
5. **The pace above the cap:** a neutral line after two windows above 1 % a week.
6. **The too-fast line in a plan's first weeks:** shown as in any week (the safer option; it only permits eating more and changes nothing). Asked at the end, with #1–#5.

### 2026-12-08 (owner, after the design + Vico review; multiple choice)
- **Panning a zoomed chart:** "day after day, with a tick" (recommended). The window moves in whole days, one haptic tick per day; the calories and weight plots always move together (A-22).
- **The energy tile:** „מאזן משוער: ‎−570‎ ליום“ (recommended), with no „~“ anywhere (A-27).

## Amendments
Architect fresh review, 2026-12-08 (two Goldfish reviewers: code accuracy and implementation readiness; `docs/reviews/2026-12-08_015-architect-review.md`). These bind; where the text above says otherwise, these win. STEP 0 T700 adds its own findings after them.

- **A-1 Pace inputs.** Real weigh-in = a trend point with `!interpolated && !outlier`; `ConfirmedWeights` (MANUAL only) is never used to count. Fit from the window start to the last real weigh-in; `trendNow` = the trend on that day. Pace is computed in `ProgressViewModel.build()`, where the `TrendPoint`s exist (`ProgressUiState.trend` is `List<Double>`), and exposed on the UI state.
- **A-2 GoalDate order and names.** None (MAINTENANCE / goal null / trend null) → Reached → NotEnough → NotDown → weeks with the capped pace → Far (> 104) → OnDate. Names: `OnDate`, `Far`, `NotDown`, `NotEnough`, `Reached`, `None`; the enum is `Mode.MAINTENANCE`.
- **A-3 Rounding.** The tile shows pace to 0.1 kg; the sheet shows pace to 0.01 kg and weeks to 0.1. When capped, the sheet's line 2 divides by `0.01 × trendNow` and says so. `pace_pct` shows the absolute value; −0.0 displays as 0.0.
- **A-4 tooFast.** If either window is `NotEnough`, it is false.
- **A-5 Energy gap sign.** value = intake − burn, rounded to 10, always signed (U+2212 or +), prefixed „~“ (A-27 removes the „~“ and renames the tile „מאזן משוער“). „אכלת“ is the average over the same subset of days (days with both a counted intake and an estimate).
- **A-6 Bar axis while zoomed or with energy.** Bar ticks span 0…max(visible bars, 1.1 × goal on CALORIES, the visible energy maximum), so the band and the dashed line are never clipped. The same holds unzoomed.
- **A-7 Taps and zoom.** The double-tap detector exists only while zoomed; the first tap of a double-tap does not change the selection. At fit, taps are immediate as in 1.9.4. Zoomed: a vertical drag still scrolls the page. WEEK: maxScale = 1, so no zoom, no „הכל“ chip and no limit tick.
- **A-8 TalkBack and zoom.** `stateDescription` adds only „בתצוגה מוגדלת“; a custom action „הכל“ (`chart_all`) resets. Nothing tells a TalkBack user to double-tap.
- **A-9 Pair sync.** The lower plot has `scrollEnabled = false` and `zoomEnabled = false`; its gestures are routed to the top plot's state, which both hosts read. No one-way mirroring.
- **A-10 Pair data.** The Weight full view has no calorie data today (`ChartFullViewModel` loads one topic; WEIGHT is `flowOf(ChartFullData())`). The pair uses a second `ChartFullViewModel` instance (`hiltViewModel(key = "pair")`) shown with CALORIES, in both full views. The weight series comes from `ProgressViewModel` as now.
- **A-11 MICRO plumbing.** (a) A read-only DAO query `MicroWorkoutLogDao.observeDoneSince(since)` (status DONE, live rows); no schema change. (b) `ChartFullViewModel.load` gets a MICRO branch over the same `since`. (c) The Movement area uses a second `chartVm` (`key = "micro"`). (d) A day's value is the count of DONE logs. A day before the first micro log ever is EMPTY; after it, a day with none is a real 0 (micro is a count, not a measurement like steps). (e) Every `when (topic)` gets a MICRO branch, including the `else` branches the compiler won't flag: `SummaryTiles` (no "days at goal" tile for MICRO, so 4 tiles) and `fullGoal` (null). (f) `MovementHistoryCardTest` is deleted with `MovementHistory`, and any hint text it showed for zero micro-workouts moves under the MICRO chart (D-110).
- **A-12 Tile counts.** CALORIES 6, PROTEIN / STEPS / WATER 5, MICRO 4; WEIGHT 6, or 5 in MAINTENANCE or with no goal.
- **A-13 Accessibility summaries.** Bars: avg / min / max / latest / target (`chart_a11y_full`); MICRO uses `chart_a11y_nogoal` (no target). Weight: trend / change / pace / date (`chart_a11y_weight`). SC-D7 is read this way.
- **A-14 Table and target sections.** `ChartFullDest.section` gains `TABLE` (`Routes.kt` ~117). The full view scrolls by **item key**, not by the fixed `HOW_TARGET_INDEX = 3` (`ChartFullScreen.kt` ~504), so the new tiles, the pair and the landscape row can't break the A-15 TARGET link. Callers that get `onOpenTable`: `ProgressScreen.kt` ~322 and ~479, `AreaScreens.kt` ~255 and ~573, and MICRO.
- **A-15 Reason parser.** Reuse `app.kalil.target.Reason.parse` (`WeeklyTarget.kt` ~224, used by `ProgressViewModel` ~149); no new `TargetReason.kt`. The estimate is written around `WeeklyTarget.kt` ~73-99.
- **A-16 Method page (D-101, P18).** Add rows for `WeightPace.MIN_WEIGH_INS`, `WeightPace.MIN_SPREAD_DAYS` (renamed from MIN_SPAN_DAYS, to avoid a clash with `AdaptiveTdee.MIN_SPAN_DAYS = 7`), `GoalDate.MOVING_KG`, `GoalDate.FAR_WEEKS`, and the compare thresholds (3 days, 40 %) to `docs/nutrition-method.md` and `MethodConstantsTest`. „איך חישבתי“ links through the existing `CalcLink` / `onHowCalculated` route (`calc_title`), with no new link key.
- **A-17 Look details.** The time-axis base line gets its own component (it shares `grid` today, `KalilChart.kt` ~364). `chartTicks` gains a `maxTicks` parameter, and `KalilChart` gains `fullView`, `selection` and `onOpenTable` parameters (all new). The axis unit is a separate mapping `axisUnitOf(topic)`; `unitOf(STEPS)` stays null, so readouts, tables and tiles don't change.
- **A-18 Band wording.** The band uses today's target (as the goal line). When the target changed inside the range, it differs from the per-day `okCalories` count, and that's acceptable; the copy says „טווח היעד“, not "the days counted".
- **A-19 Compare rule.** delta = mean over counted days (not bucket means), rounded as that topic's average tile.
- **A-20 Measurable criteria.** SC-D5: janky frames < 5 % absolute and no worse than the baseline + 1 point. Plan §3.3 measures on the reference device named in `docs/stack.md`.
- **A-21 Tests that change on purpose** (list each in its commit): `ChartSeriesTest` ~163 (F81_B1, min = 0); `WeekSparklineTest` ~14-15 (the RTL mirror); `MovementHistoryCardTest` (deleted); the T670 A-15 test (scroll by key); `T684AccessibilityTest` (`chart_a11y` renamed); any test asserting "no date" on „הדרך ליעד“.

Design + Vico review, 2026-12-08 (`docs/reviews/2026-12-08_015-design-review.md`). Every Vico claim below was read in the Vico source at the tags `v3.3.1` and `v3.4.0`, not assumed. These bind and win over A-1…A-21 where they differ.

- **A-22 Zoom is a data window, not Vico's zoom (owner: day after day, with a tick).** It supersedes the Vico zoom/scroll route of plan §3.1 and A-9.
  - **Why:** in Vico, `scrollEnabled` lives on the `VicoScrollState` (and zoom works only when scroll does), and the state keeps the measuring context of the last host that drew it. One state can't drive two hosts with one of them disabled (A-9 can't be built as written), the visible days would have to be derived from pixels every frame, and `ScrubController` and Vico's scrollable would share one drag (R84).
  - **The rule:** both hosts keep `scrollEnabled = false` and `zoomEnabled = false` (as in 1.9.4). The full view holds one `ChartWindow(end: Int, count: Int)` (indices into the full series) in `rememberSaveable`; the model, ticks, label cadence (FR-D13), goal/band/energy and table-equals-plot are computed on the visible slice.
  - **Gestures** (own `pointerInput` on the plot `Box`, `PointerEventPass.Initial`, full view only): two pointers = pinch, which changes `count` around the centroid day, from fit (all) to 7 days / 4 buckets; at fit nothing else changes (FR-G05 as 1.9.4). Zoomed, a one-finger sideways drag moves `end` by whole days (one slot width of travel = one day), with one `SEGMENT_FREQUENT_TICK` per day; `ScrubController` is told "panning" and refuses the move. A long-press, then drag, scrubs; a vertical drag scrolls the page; double-tap and „הכל“ = fit (A-7 stands). `end` can't pass today: R-02 holds by construction.
  - **The pair** renders the same `ChartWindow`; there is nothing to sync.
  - **Selection** stays an index into the full series; a selected day panned out of view keeps its selection and readout. Rotation and process death keep the window (F86 R1 now expects the zoom to survive).
  - **Haptics:** one `SEGMENT_TICK` on reaching fit or the maximum (FR-D10); pan ticks follow the haptics setting.
- **A-23 The grow animation: measure first (FR-D07).** Vico's difference animation (`animationSpec`, `animateIn`) exists only on the `CartesianChartHost(modelProducer = …)` overload; Kalil uses the `model = …` overload, which has none, so plan §2.4's route doesn't exist.
  - The per-frame rebuild runs only during the ~300 ms grow on open or a range change; a scrub never rebuilds (the `grow` key stays 1).
  - **T703:** T700's baseline records janky frames during the grow of weight YEAR and the calories full view. Under 5 % → keep the 1.9.4 grow unchanged, and T703 is only a test that a scrub, a selection or a pan by one day rebuilds the model at most once (no per-frame rebuild). At 5 % or more → the 014 A-12 clip reveal (deferred #61), logged as a look deviation.
  - Don't move to `CartesianChartModelProducer`: its model is asynchronous and would break the synchronous table-equals-plot tests (SC-G2).
  - SC-D5's unit test reads: "the model is built once per data or window change; a scrub or a selection never rebuilds it".
- **A-24 The calorie band is drawn under the layers.** Vico's `HorizontalBox` draws in `drawOverLayers` (3.3.1 and 3.4.0), so it would tint the bars. Use a ~15-line custom `Decoration` overriding `drawUnderLayers`, with the `HorizontalBox` y-to-pixel math. Vico draws decoration underlays before the axis guidelines and the layers (`CartesianChart.draw`), so the band sits behind both.
- **A-25 Verified Vico APIs; the fallbacks go.**
  - Unit: `VerticalAxis.rememberEnd(title = …, titleComponent = …, titlePosition = BaseAxis.TitlePosition.End)` draws upright, centred on the axis line, above the plot (3.3.1 and 3.4.0). Drop the "rotated title → Decoration" fallback; check it at 200 % font and in en/he.
  - No gridline through the goal: wrap the `step` placer and override `VerticalAxis.ItemPlacer.getLineValues` (exists; its default `null` means "the label values"). Drop the "draw guidelines in a Decoration" fallback.
  - `LineCartesianLayer.LineStroke.Dashed(thickness, dashLength, gapLength)` and `persistentMarkers` exist as the plan uses them.
  - **3.4.0 (released 2026-11-28):** no breaking changes; minSdk 24 (Kalil is 29); `columnCollectionSpacing` → `groupSpacing` and `mergeMode` deprecated (Kalil uses neither); number formatting changed in `CartesianValueFormatter.decimal` and in the default labels of `HorizontalLine`/`HorizontalBox`, so T701 checks every place Kalil uses a Vico default formatter. T701 stays a version-only step.
- **A-26 The energy line reads over bars.** The food text tone `#9A5214` on the food accent `#B5631C` is about 1.3:1 where the line crosses a bar (WCAG 1.4.11 wants 3:1). Draw it twice: first a 5.5 dp line in the card colour with the same dash, then the 1.5 dp dash. F90 E3 checks the crossing too.
- **A-27 The energy tile wording (owner 2026-12-08).** The tile is „מאזן משוער“ / "Estimated balance", value „‎−570‎ ליום“ (intake − burn, signed and bidi-isolated, A-5). No „~“ anywhere: the tile, its detail, the line label and the sheet. „משוער/ת“ already says it is an estimate (P18-3), and „~“ beside „−“ reads as a double dash in RTL (seen in the mockup).
- **A-28 A legend row in the full view.** Under the CALORIES full-view plot, always: the goal line · „טווח היעד ±10%“ · „הוצאה משוערת“ (when the line shows), each with its drawn swatch and the label in a text token (never the series colour). The card keeps the readout-detail rule of FR-D04. On the pair, no legend (each plot is named by its unit and the section title).
- **A-29 The date counts from the last weigh-in.** `trendNow` is the trend on the last real weigh-in (A-1), which can be up to a week old. So `day = lastRealWeighIn + round(weeks × 7)`, then the snap; if that is before today, `snap(today)`. `Pace.Known` carries `lastWeighIn: LocalDate`, and `GoalDate.of` uses it. Test: the same data read 6 days later gives the same date.
- **A-30 The date line sits in the weight card.** On Progress › Weight, the date line (and the too-fast line) are inside the card, under the time-axis labels; below the card they read as a caption of the tiles. „איך חישבתי“ is a `TextButton` at 48 dp minimum, like `CalcLink`, never an inline underlined span (WCAG 2.5.5). The same on the Weight area under „הדרך ליעד“.
- **A-31 The pair has no chips of its own.** The full view's range row drives it (FR-D33). With nothing selected, the readout's first line names the range („30 הימים האחרונים“). The day readout is `pair_readout_day` exactly; the mockup's „שקילה 82.1“ line is not built.
- **A-32 Zoomed axes.** Zoomed, the weight ticks span the visible days only; if the goal is outside them, the goal line isn't drawn, and the readout detail still names the goal. Bars keep A-6 (the goal is always inside). The time axis shows at least 3 labels in any window of 7 or more slots (the landscape mockup showed 2 for 12 days), with no overlap (BUG-151 placer).
- **A-33 Dark mode check.** T706's design review looks at the band (food `container` at 60 %) and the dashed line on the dark card. If the band can't be seen, raise its alpha in dark only, and log it.
- **A-34 Doc fixes, no behaviour change.** ux-flows §9 said "double-tap" to a TalkBack user (A-8 forbids it): fixed. FR-D24 lines 1 and 3 now match copy.md. D-113 said "burn − intake": fixed to A-5. The green „חדש“ tags in mockups.html are review markers, never built. Plan §2.2, §2.4, §3.1 and §3.4 are rewritten to A-22…A-25.

STEP 0 Goldfish review, 2026-12-08 (T700; `docs/reviews/2026-12-08_015-step0-goldfish.md`, G0-1…G0-33). Accepted
findings bind as A-35…A-67 in the wording of the review, with the builder's changes below; where these differ from
A-1…A-34, these win. Rejected findings would undo a line of the owner's builder prompt (`ops/charts-prompt.md`).

- **Accepted as written:** A-35 (G0-1: 1.9.5 #7 is BUG-181, the trend ends at the last weigh-in), A-39 (G0-5),
  A-40 (G0-6: zoom changes the plot, axes, lines and labels only; tiles, readout and table cover the whole range; on
  QUARTER/YEAR a pan moves one bucket, "day" = slot), A-41 (G0-7), A-42 (G0-8: T707 owns A-14), A-43 (G0-9), A-44
  (G0-10), A-45 (G0-11: the sheet's link is `CalcLink` / `calc_link`), A-46 (G0-12), A-47 (G0-13: the benchmarks are
  added; a run needs a seeded device, see the build log), A-48 (G0-14), A-49 (G0-15), A-50 (G0-16), A-51 (G0-17), A-52
  (G0-18), A-53 (G0-19), A-54 (G0-20), A-55 (G0-21: `KalilChartPair` = two `KalilChart`s with a hoisted selection and
  `showTimeAxis = false`), A-56 (G0-22: no double-tap; „הכל“, the `chart_all` action and a range change reset —
  logged as a question), A-57 (G0-23: the energy „איך חישבתי“ scrolls to „איך נקבע היעד“, which lists every learned
  week, with `how_energy_note` at its top; no separate energy sheet — logged as a question), A-60 (G0-26), A-61
  (G0-27), A-62 (G0-28), A-63 (G0-29), A-64 (G0-30), A-65 (G0-31), A-66 (G0-32), A-67 (G0-33).
- **G0-2, accepted in part (A-36):** the pair stays in BOTH full views (the owner's prompt, goal 5). In the Calories
  full view it reads the route's own CALORIES data and shares the screen's `ChartWindow` and selection (the slots
  match); there is no second view model there. In the Weight full view the pair reads a second `ChartFullViewModel`
  (`key = "pair"`, CALORIES) and keeps its own selection and window over its own series (the main weight plot is daily
  on QUARTER/YEAR, the pair is bucketed) — the review's fallback.
- **G0-3 rejected (A-37 not taken):** T701 bumps Vico to 3.4.0 as the prompt says, version-only, with the 3.3.1
  fallback.
- **G0-4, accepted in part (A-38):** only the full view loads 800 days (YEAR compare); the Progress cards and the
  areas keep 400, so no other screen builds more days. YEAR shows „אין מספיק ימים לפני“ until the history exists.
- **G0-24 rejected (A-58 not taken):** the zoom-limit tick stays (FR-D10, FR-D43).
- **G0-25 rejected (A-59 not taken):** the date tile stays in the Weight full view (the prompt, goal 3).
