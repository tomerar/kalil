# QA flows: 015 → v1.9.6 (F85–F90)

The format follows `android/scripts/qa_coverage.py`:
- The seven shapes are **G** good, **B** bad, **M** mixed, **E** edge, **I** interruption, **R** recovery and **U** first-time.
- **[A]** means automated; **[D]** means done on the device by a person.

The 014 chart flows F81 (charts) and F84 (motion, accessibility, nothing lost) are re-run unchanged.

## F85 — the chart look on every topic (FR-D01…D07, D40…D42)
- **G1** [A] Card plot 220 dp and full view 300 dp, on Calories, Weight, Steps, Protein, Water and MICRO (layout test).
- **G2** [A] The calories band spans 0.9×–1.1× of today's target. The band is drawn on CALORIES only (pixel test on all six topics), and behind the bars: a bar pixel inside the band keeps the bar colour (A-24). The full view shows the legend row (A-28).
- **G3** [A] A tap on a bar topic draws the crosshair, dims the others to 30 % and plays one tick. A sideways drag gives one tick per day.
- **G4** [A] The unit label sits over the axis for each topic, in he and en.
- **B1** [A] A range where every day is FASTED → the „הכי נמוך“ and „הכי גבוה“ tiles show „—“ and the average is 0 (FR-D06).
- **M1** [A] A month with LOGGED, FASTED, PARTIAL and EMPTY days → min/max come from LOGGED days only. The average and the days-near count are as in 1.9.5.
- **E1** [A] A goal line within 8 dp of a tick → that guideline is not drawn, and its label is.
- **E2** [A] Steps 0–40,000 and weight spans of 0.1–100 kg → clean ticks (≤ 4 on the card, ≤ 5 in the full view).
- **E3** [A] Movement: no `MovementHistory` node. The MICRO chart shows an unknown day as EMPTY, not a 0 bar.
- **E4** [A] `WeekSparkline` in Hebrew → the newest point is at the right edge.
- **I1** [A] A data change during the grow → the chart ends in the new state, and the model is built once per change (counter).
- **R1** [A] Reduce motion → the end state at once, with no frames of growth.
- **U1** [D] A stranger reads "how much did I eat on Tuesday" from the card in ≤ 2 taps.

## F86 — zoom, pan and landscape (FR-D10…D13, SC-D6)
- **G1** [A] Open a full view → fit, today at the right edge (en and he).
- **G2** [A] Pinch in → the „הכל“ chip shows and the axis refits to the visible days. Double-tap → fit, and the chip goes.
- **G3** [A] Zoomed: a one-finger drag pans to older days (to the left in both languages) by whole days, one tick per day, and never past today; a long-press then drag scrubs with ticks (A-22).
- **B1** [A] On the card (not the full view), a pinch does nothing; a sideways drag scrubs as 1.9.5.
- **M1** [A] Zoom in, then change the range → the zoom resets and the new range shows at fit.
- **E1** [A] Max zoom → 7 days on screen (daily) or 4 buckets, with one `SEGMENT_TICK` at the limit and none past it.
- **E2** [A] Weight YEAR zoomed to one week → the labels don't overlap at 200 % font.
- **I1** [A] Rotate while zoomed with a day selected → the same topic, range, day and zoom window.
- **I2** [A] Predictive back half-way, then cancel, while zoomed → the full view is intact.
- **R1** [A] Process death in a zoomed landscape full view → the same topic, range and zoom window (`ChartWindow` is saved, A-22); the selection is never wrong.
- **U1** [D] In landscape, a stranger zooms into last week and back with no instructions.

## F87 — pace and the projected date (FR-D20…D25, P18)
- **G1** [A] 60 days of daily weigh-ins falling linearly 0.5 kg a week (the EWMA trend needs the run-in), goal 3 kg below the trend → the pace tile „‎−0.5‎ ק״ג בשבוע“ and the date line with a Sunday date ≈ 6 weeks ahead.
- **G2** [A] „איך חישבתי“ → the tile equals the sheet's pace rounded to 0.1; the sheet's date equals the line's. The link opens „איך קליל מחשב“.
- **G3** [A] The same date shows on Progress, in the Weight full view and on the Weight area.
- **B1** [A] 5 weigh-ins in 21 days → no pace; „עוד שקילה אחת“ and „תאריך משוער יופיע אחרי עוד שקילה אחת“ (plural forms in he/en).
- **B2** [A] Flat or gaining trend → `NotDown` line, no date, no red, no warning icon.
- **M1** [A] Pace −1.5 % a week in both windows → the date uses 1 % (`capped`), the sheet says so, and the too-fast line shows. When only one window is above 1 %, there's no line.
- **E1** [A] Choose today, trendNow and the goal so the unsnapped days for −0.50 and −0.49 kg/week fall on Monday and Tuesday of the same week → the same Sunday date. A pair that straddles a Sunday → exactly 7 days apart.
- **E2** [A] 105 weeks away → the `Far` line. A date in the next year includes the year.
- **E3** [A] `trendNow ≤ goal` → „הגעת ליעד“. MAINTENANCE, or no goal → no line at all, and no date tile.
- **E4** [A] Health Connect weigh-ins count toward the 6; an unconfirmed outlier and an interpolated day do not (A-1).
- **E5** [A] The same weigh-ins read on the day of the last weigh-in and 6 days later → the same date (counted from the last weigh-in, A-29).
- **I1** [A] Add a weigh-in from the date sheet's screen and come back → the line updates; undo it → it goes back.
- **R1** [A] Restore a backup → the same pace and date (nothing stored).
- **U1** [D] The owner reads the line and the sheet and says it sounds like an estimate, not a promise (R83).

## F88 — comparison and energy balance (FR-D30…D32, SC-D3)
- **G1** [A] Calories MONTH, with 30 full days before → the compare tile shows the signed delta and „לפני: …“. The same holds on Protein, Steps, Water and MICRO.
- **G2** [A] With learned `target_history` rows → the dashed step line changes on each learned week start, and the tile shows „מאזן משוער / ‎−570‎ ליום / אכלת 1,780 · הוצאה 2,350“, with no „~“ (A-27, A-41).
- **G3** [A] The energy sheet lists the last three learned weeks with their estimates.
- **B1** [A] Only `NotEnough` rows (no `observed=`) → no line; the tile shows „—“ and „אחרי 4 שבועות של רישום ושקילות“.
- **B2** [A] The previous period has 11 of 30 counted days (below 40 %) → „—“ and „אין מספיק ימים לפני“.
- **M1** [A] Intake above the estimate → „‎+120‎ ליום“; below → „‎−570‎ ליום“; no colour change, and no „~“ anywhere on the screen (A-5, A-27).
- **E1** [A] YEAR → compared with the 12 months before, using 800 days of history. The load stays within the plan §3.3 budget.
- **E2** [A] QUARTER / YEAR buckets → the energy line is each bucket's average of the days with an estimate.
- **E3** [A] SC-D3: no text node on any chart screen holds "burned", „שרפת“ or a Health Connect energy value, and no Health Connect energy record type is requested.
- **I1** [A] A new learned week arrives (the Sunday worker) while the full view is open → the line and the tile update.
- **R1** [A] Restore a backup with `target_history` → the same line.
- **U1** [D] The owner explains the energy tile back in his own words after reading the sheet (R85).

## F89 — calories and weight together (FR-D33, SC-D2)
- **G1** [A] The pair in the Calories and Weight full views: tap a day in either plot → one crosshair across both, one readout with both values, one tick.
- **G2** [A] SC-D2: both plots equal their table rows for WEEK, MONTH, QUARTER and YEAR.
- **B1** [A] No weigh-ins in the range → the weight plot shows the empty line, and the calories plot still works.
- **M1** [A] QUARTER → calories are weeks and weight is the trend at each week's end (`weightAt`), with the same number of x positions.
- **E1** [A] A day with a weigh-in but no food → „—“ for calories in the readout.
- **E2** [A] At 200 % font, the readout wraps without splitting a number from its unit.
- **I1** [A] Zoom or pan either plot → both show the same days (one `ChartWindow`, A-22); rotate → both are kept.
- **R1** [A] Back from the pair to Progress → Progress's own selection is unchanged.
- **U1** [D] A stranger finds "what did I eat the week my weight went up" in the pair.

## F90 — accessibility, performance, nothing lost (FR-D14, SC-D5, SC-D7, SC-D8)
- **G1** [A] Every card's TalkBack summary has the average, lowest, highest and latest values. Weight's has the pace and the date sentence.
- **G2** [A] „פתח את הטבלה“ opens the full view scrolled to the table.
- **G3** [A] SC-D8: every 1.9.5 chart item (tiles, cards, the 7- and 30-day weight tiles, the split, „איך נקבע היעד“, the table) keeps its place and tap count.
- **B1** [A] Haptics off in Settings → no tick on scrub, pair or zoom limits.
- **M1** [A] TalkBack + zoomed → `stateDescription` says zoomed, and the day actions still work.
- **E1** [A] Macrobenchmark: scrub across weight YEAR in the full view and across the pair → janky frames < 5 %, no frozen frames, against the T700 baseline.
- **E2** [A] Schema 6 `FROZEN_V6_SHA256` and backup format 4 are unchanged (kalil-migration proof).
- **E3** [A] Contrast: the band (food container at 60 %) behind bars keeps the bars ≥ 3:1. The dashed line in the food text tone is ≥ 3:1 on the card, light and dark, and stays readable where it crosses a bar (its card-coloured halo, A-26).
- **I1** [A] A configuration change mid-grow → the end state.
- **R1** [A] Old deep links to `ChartFullDest` (topic, range, section TARGET) still land right, scrolled by item key (A-14); section TABLE lands on the table.
- **U1** [D] A TalkBack-only run: read the weight pace and the date, then open the table.
