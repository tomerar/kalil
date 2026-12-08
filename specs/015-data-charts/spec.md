# Spec: charts you can read, analysis you can trust (015) → v1.9.6

**Status:** Draft. Written 2026-12-08 from the owner's answers of the same day. It builds after 1.9.5 is merged and the public release is out (the owner's order). STEP 0 (T700) runs a Goldfish review, and its accepted findings become binding Amendments.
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

**The 014 chart rules still bind** (FR-G01…G08, D-106, D-108, R-02) except where this spec amends them by name.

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
  - a `HorizontalBox` from 0.9× to 1.1× of the goal value (today's target, as the goal line);
  - fill = the food area `container` at 60 % alpha;
  - drawn behind the bars and the grid.
- **Meaning:** it is the same ±10 % that `ChartSeries.okCalories` counts as „ימים קרובים ליעד“, so the band and the tile tell one story.
- **Legend:** the first time a range shows the band, the readout detail gets „טווח היעד ±10%“ (`chart_band`). It is hidden again while a day is selected.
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
  - **When zoomed in:** a one-finger sideways drag pans. A long-press then drag scrubs. A tap selects.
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
  - the confirmed weigh-in days (`ConfirmedWeights`);
  - today.
- **Window:** the 21 days ending today (= `AdaptiveTdee.WINDOW_DAYS`).
- **Computed only when:**
  - at least 6 confirmed weigh-ins fall in the window;
  - the first and the last of them are ≥ 14 days apart.
- **Otherwise** it returns `NotEnough(weighInsNeeded, daysNeeded)`.
- **The calculation:**
  - `kgPerWeek` = the least-squares slope of trend vs day over the window's days, × 7. Negative means losing.
  - `percentPerWeek` = `kgPerWeek / trendNow × 100`.
- **Rounding:** `kgPerWeek` to 0.1 kg for display and `percentPerWeek` to 0.1 %. The calculation keeps full precision.
- **Mode:** pace is shown in every mode. In MAINTAIN it is the drift.

### FR-D21 Where pace shows
- **Progress › Weight topic:** the `Summary` tiles become four in a 2×2 grid:
  - „מגמה“;
  - „7 ימים“;
  - „30 ימים“;
  - **„קצב“** (new): for example „−0.5 ק״ג בשבוע“, with the detail „0.6% מהמשקל“.
  - **Nothing is lost** (D-110).
- **The Weight full view:** the tiles become 2×3 (FR-D25).
- **With no pace:** the „קצב“ tile shows „—“ and the line `pace_needs` („עוד %1$d שקילות“ or „עוד %1$d ימים“, a plural).

### FR-D22 The projected date (`:core` `GoalDate`, test-first; owner: "always, as a date")
**Inputs:**
- `WeightPace`;
- `trendNow`;
- `goalKg`;
- `mode`;
- today.

**Output: one of these.**

| Result | When | Shown (he) |
|---|---|---|
| `Date(day, weeks)` | LOSS, pace known, trend above goal, `kgPerWeek ≤ −0.1` (losing at least 0.1 kg a week) | „בקצב הזה תגיע ל-‎78‎ ק״ג בערך ב-‎14 במרץ‎“ |
| `Far` | as `Date`, but more than 104 weeks away | „בקצב הזה זה ייקח יותר משנתיים“ |
| `NotDown` | LOSS, pace known, `kgPerWeek > −0.1` | „המגמה לא יורדת כרגע, אז עוד אין תאריך משוער“ |
| `NotEnough` | no pace yet | „תאריך משוער יופיע אחרי עוד %1$d שקילות“ (or days) |
| `Reached` | LOSS, `trendNow ≤ goalKg` | „הגעת ליעד“ (new key `goal_date_reached`, no emoji) |
| `Maintain` | mode MAINTAIN, or no goal set | nothing (no line) |

**How the date is computed:**
- `weeks = (trendNow − goalKg) / −kgPerWeek`.
- `day = today + round(weeks × 7)` days, then **snapped to a fixed 7-day grid.** The grid is the Sunday on or after that day, matching the Sun–Sat weeks of D-73.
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
  - shows in MAINTAIN mode.

### FR-D24 „איך חישבתי“ (P18)
A bottom sheet, built from his own numbers:
1. „המגמה שלך ירדה מ-‎82.4‎ ל-‎81.0‎ ק״ג ב-21 הימים האחרונים: ‎−0.47‎ ק״ג בשבוע.“
2. „עד היעד ‎78.0‎ נשארו ‎3.0‎ ק״ג. ‎3.0 ÷ 0.47‎ ≈ ‎6.4‎ שבועות.“
3. When capped: „לחישוב השתמשתי בקצב של 1% בשבוע, הקצב הבטוח.“
4. „זו הערכה. היא מתעדכנת עם כל שקילה, ומעוגלת לשבוע.“
5. A link „איך קליל מחשב“ → More › „על קליל“ › the method page (D-101).

### FR-D25 The Weight full view tiles
The tiles become six, in a 2×3 grid. They stack to one column at 150 % font, as in 1.9.4.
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
  - its end label is „הוצאה משוערת ‎~2,350‎“, drawn as the goal label is, at the start of the plot so the two labels never collide;
  - no points.
- **It is an estimate.** The label says „משוערת“, and the „איך חישבתי“ sheet (FR-D32) explains it.
- **D-97 stands.** No watch or Health Connect calories, ever. This is Kalil's own back-looking estimate from food and weight.
- **D-108 holds.** Intake and expenditure are the same area (energy, food colour family); no second axis.
- **Before the first learned week:** no line. The tile shows „—“ with the detail „אחרי 4 שבועות של רישום ושקילות“.
- **On QUARTER / YEAR (buckets):** the line takes each bucket's average estimate over its days that have one.

### FR-D32 The energy tile and its sheet
- **The tile „פער משוער“:**
  - value `average burn − average intake` over the range's days that have both an estimate and a counted intake, for example „‎~570‎ ליום“;
  - detail „אכלת 1,780 · הוצאה ‎~2,350‎“;
  - when intake is above the estimate, the value is signed: „‎+120‎ ליום“, with no colour and no warning.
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

## Amendments
(STEP 0 T700 adds the accepted Goldfish findings here. They bind.)
