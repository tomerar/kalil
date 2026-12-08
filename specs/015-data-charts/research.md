# Research: charts you can read and analysis you can trust (015) → v1.9.6

**Date:** 2026-12-08. **Author:** the architect. **Inputs:**
- Three research passes: patterns in seven health apps, chart libraries, and projections / accessibility / layout. They are summarised here with sources.
- The owner's research page (published, approved on the phone): https://claude.ai/artifact/HUqG273JBtmfxUBTMuB1ko.
- A read-only inventory of the chart code on `main` at e0cbbddb. Its facts are in [gaps.md](./gaps.md).

**The owner's problem (2026-12-08, his words, translated):**
- "What I miss most is the data analysis. On the web you see an X and a Y axis, and it looks like a real dashboard. In the app it all looks so *drawn*."
- He asked about both the look and the content.
- It ships after the public release (1.9.5 first).

## 1. Finding
Kalil's charts can look and work like a professional dashboard **without a new library**.
- **Already in place (1.9.4):** one `KalilChart`, a value axis, ranges, scrub, a full view and a table of every value.
- **Missing:**
  - **height:** the plot is about a fifth of the screen;
  - **separation of noise from trend:** a calmer grid and a clearer goal;
  - **a precise cursor across every topic;**
  - **analysis, above all:** the pace per week, the date the goal is reached, comparison with the period before, and energy balance.
- **Why the charts look "drawn":** that comes from Kalil's Vico settings, not from Vico itself.

## 2. Patterns in the best apps (ranked by value on a small screen)
Apps checked: MacroFactor, Apple Health, Withings, Garmin Connect, Cronometer, Happy Scale, Fitbit.

| # | Pattern | Who does it | Kalil 1.9.4 | 015 |
|---|---|---|---|---|
| 1 | One big number for the range, the dates under it | all | ✅ readout (FR-G01) | keep |
| 2 | Raw weigh-ins faint, the trend bold | MacroFactor, Happy Scale, Libra | ⚠️ solid 9 dp dots since O-2 (owner asked for readable dots) | keep O-2; no change |
| 3 | 3–5 round ticks on the trailing side, a light grid | Apple, Withings | ✅ 3–4 ticks on the right; the grid is 1 dp solid | lighter grid, a unit over the axis, 4–5 ticks in the full view |
| 4 | Rolling range chips | all | ✅ 4 ranges | keep |
| 5 | Scrub replaces the headline | Apple, Garmin, MacroFactor | ✅ weight has a crosshair; bars only dim | a crosshair on every topic |
| 6 | Y axis fitted to the data and the goal | MacroFactor, Happy Scale | ✅ (weight pads min–max; goal within 5 kg) | keep |
| 7 | Goal line + target band | Cronometer, MacroFactor | ⚠️ line only | a ±10 % band on calories (= `okCalories`) |
| 8 | **Rate per week** | MacroFactor, Happy Scale, Hacker's Diet | ❌ only 7/30-day change | **new** |
| 9 | **Projected goal date, explainable** | MacroFactor, Happy Scale, Withings, Libra | ❌ forbidden by 014 FR-V23 | **new, owner: always, as a date** |
| 10 | **Comparison with the period before** | Apple Fitness (trends), Happy Scale (30 days) | ❌ | **new, as a number in a tile (owner)** |
| 11 | One insight sentence | Oura, Apple | ❌ | **not wanted (owner 2026-12-08)** |
| 12 | A card that opens a full view | all | ✅ „⤢“ | full view taller, zoom and pan, landscape |
| 13 | **Energy balance (intake vs estimated burn)** | MacroFactor | ❌ (the estimate is computed but only shown as text) | **new, full view only (owner)** |
| 14 | Neutral colours, shape + colour | Apple, Withings | ✅ P17, D-108 | keep |
| 15 | A table behind every chart | Apple (audio graph / data table) | ✅ SC-G2 | keep |

## 3. Library: stay on Vico, upgrade to 3.4.0
- **What Vico already supports** (used or unused by Kalil):
  - start and end axes;
  - `HorizontalLine` (the goal) and `HorizontalBox` (the target band);
  - a solid or dashed guideline;
  - `DefaultCartesianMarker` with a vertical line, and `persistentMarkers`;
  - `rememberVicoZoomState` / `rememberVicoScrollState` (pinch zoom and pan), with an initial scroll at the end;
  - `LineStroke.Dashed`;
  - the line drawing itself in on entry.
- **Kalil has zoom and scroll turned off** (`KalilChart.kt` ~505-506) and uses none of the band, dashed-line or marker-line features.
- **3.4.0:**
  - a minor release on the same API;
  - fixes in markers and zoom;
  - the model can animate between data sets;
  - a migration check is part of T701.
- **Two gaps that every library has, and that Kalil fills itself:**
  - **No screen-reader description.** Kalil keeps its own `semantics` plus the table (FR-G06).
  - **No built-in vertical line for "today".** Not needed: today is the right edge, and its label is „היום“.
- **Alternatives rejected:**
  - ComposeCharts: fewer features.
  - YCharts: closed May 2026.
  - Koala Plot: not yet stable.
  - MPAndroidChart 4: dated look; its Compose module is new.

## 4. Pace and projected date (owner: always show, as a date)
| App | How | Source |
|---|---|---|
| MacroFactor | Weekly rate = trend-weight change over the last 20 days. ETA shown, never "catch up"; with a deadline the user changes the goal rate. Formula not published. | help.macrofactorapp.com/dashboard/future_weight; …/articles/202-what-should-i-do-if-im-pursuing-a-goal-with-a-strict-timeline |
| Happy Scale | Projects "if you keep up your current trends"; milestones with dates; compares with 30 days ago by default | happyscale.com/support; apps.apple.com/us/app/happy-scale/id532430574 |
| Libra | Smoothing (7 days) and a separate forecast window; users report the date swinging by months day to day | community.myfitnesspal.com/en/discussion/10603888 |
| Withings | The date assumes you follow the app's plan; formula not published | support.withings.com/hc/en-us/articles/202313656 |
| The Hacker's Diet | Least-squares line through the trend; slope = rate; warns that one long line hides reversals | fourmilab.ch/hackdiet/www/subsubsection1_4_1_0_8_4.html |

None of the five shows an uncertainty band.

**Kalil's rule** (spec FR-D20…D24, `:core` test-first):
- **Pace:** the least-squares slope of the trend over the last 21 days (the same window as `AdaptiveTdee`).
- **The date is shown only when:**
  - there is enough data;
  - the trend moves toward the goal by at least 0.1 kg a week;
  - the mode is LOSS.
- **When it can't be shown,** a calm line says why. The owner chose "always", which means always when it can be computed honestly.
- **Rounding:** the date snaps to a fixed 7-day grid. A small daily change then doesn't move it (Libra's problem) and nothing has to be stored.

**Safe pace:**
- NHS: 0.5–1 kg a week (assets.nhs.uk/tools/download-panels/data/weight-loss/pdf/wlp1.pdf).
- CDC: 1–2 lb a week, and people who lose at that pace keep it off more often (cdc.gov/healthy-weight-growth/losing-weight).
- Kalil's own cap: Constitution IV and `TargetCalculator.MAX_WEEKLY_LOSS_FRACTION` = 1 % of body weight a week.
- No app documents a kind way to flag a too-fast pace. Kalil adds one neutral line, never red, after two windows above 1 %.

## 5. Energy balance
- **MacroFactor:**
  - shows 30 days of intake bars, with expenditure as a dotted line;
  - computes the deficit as the average burn minus the average intake;
  - calls expenditure an "estimate" and "back-looking".
  - Sources: help.macrofactorapp.com/en/articles/224-interpreting-the-energy-balance-widget; help.macrofactorapp.com/FAQ/interpet_energy_expenditure.
- **Kalil already has the estimate:** `AdaptiveTdee`, stored weekly in `target_history.estimatedTdee`.
- **The plan:** draw it as a dashed step line in the Calories full view, labelled „הוצאה משוערת“, from the first learned week only.
- **This is not watch data.** D-97 stands: calories burned from a watch are never imported or shown.

## 6. Two scales: stacked charts, never a dual axis
- Datawrapper: a general audience is likely to misread dual axes (datawrapper.de/blog/dualaxis).
- Stephen Few found no case where a dual axis beats the alternatives (perceptualedge.com/articles/visual_business_intelligence/dual-scaled_axes.pdf).
- Isenberg et al. 2011: overlaid dual-scale charts did worst in their user study (lri.fr/~isenberg/publications/papers/Isenberg_2011_ASO.pdf).
- **Owner (2026-12-08):** two stacked, aligned charts with one time axis and one shared crosshair. This keeps D-108 and the design-system rule "never a second axis".

## 7. Accessibility and layout
- **Apple chart guidelines** (developer.apple.com/design/human-interface-guidelines/charts):
  - give an overview first (what it shows, the period, the bounds);
  - give context before the value;
  - no subjective words;
  - don't hide critical information behind interaction;
  - the whole plot is the touch target;
  - familiar tick steps;
  - fewer, lighter gridlines on interactive charts;
  - a y-axis on the trailing side is fine.
- **Compose:** a Canvas chart is invisible to TalkBack. Kalil already gives the chart one node with a summary and custom actions (FR-G06). 015 adds min, max and latest to the summary, plus an "open the table" action (developer.android.com/develop/ui/compose/accessibility/traversal; dev.to/eevajonnapanula/more-accessible-graphs-with-jetpack-compose-part-1-adding-content-description-43be).
- **Haptics:**
  - `SEGMENT_FREQUENT_TICK` (API 34) is the soft tick for many steps; it is already used per day (`KalilHaptics.kt`).
  - `CLOCK_TICK` is the compatibility fallback (developer.android.com/reference/androidx/core/view/HapticFeedbackConstantsCompat).
  - **Owner (2026-12-08): yes, keep it.**
- **Height:** no published rule. The research page used about 35–40 % of the screen height, and the owner approved that look: **220 dp on the card, 300 dp in the full view.**

## 8. What the owner decided (2026-12-08, multiple choice)
| Question | Answer |
|---|---|
| Projected goal date | **Always, as a date.** (Recommended was "only when stable"; the spec shows it whenever it can be computed honestly and says why when not, see spec FR-D22) |
| Calories and weight together | Two stacked, aligned charts, one crosshair (recommended) |
| Energy balance | Yes, in the full view, as an estimate (recommended) |
| Landscape | A landscape full view with zoom and pan (recommended) |
| One insight sentence over each chart | **No** |
| Which charts get the upgrade | All of them: the four Progress topics plus Water, Movement and every other chart (recommended) |
| Comparison with the period before | A number in a tile (recommended) |
| Haptic tick per day while scrubbing | Yes (recommended) |

## 9. Not found
- Apple Health's and Fitbit's exact wording.
- The Material data-visualization page (the fetch failed).
- An NIH primary page for the safe-pace rule.
- An AHA primary source for "1 % a week". Kalil's 1 % comes from its own Constitution IV, not from that claim.
