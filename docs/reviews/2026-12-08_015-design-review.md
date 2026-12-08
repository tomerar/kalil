# 015 design + Vico review (2026-12-08)

**What:** an independent design, dataviz, accessibility and Compose/Vico feasibility review of `specs/015-data-charts/` (on `main` at c1f69a01), after the architect fresh review (A-1…A-21). Docs only; nothing is built yet.

**How:**
- Design skills: `dataviz`, `design-critique`, `accessibility-review` on `screens/after/*.png` and `mockups.html`.
- **Vico, read in its source** at the tags `v3.3.1` and `v3.4.0` (raw GitHub), plus the 3.4.0 release notes (2026-11-28). This was the biggest open risk: the earlier review didn't check any Vico API.
- The 1.9.4 code: `KalilChart.kt` (the scrub, the model build, the scroll/zoom states), `CalcLink.kt`, `libs.versions.toml`, `app/build.gradle.kts`.
- The A-1…A-21 fold-in was checked; three spots it missed are fixed below (DR-14…DR-16).

**Verdict:** the look and the analysis hold up, and the owner's choices are well served. **Four plan routes didn't exist in Vico as written** (DR-1…DR-4); they are replaced by simpler ones. Two product questions went to the owner; both answered with the recommended option. Ready for STEP 0 (T700) once 1.9.5 is on `main`.

## Owner answers (2026-12-08)
| Question | Answer |
|---|---|
| A zoomed chart pans… | day after day, with a tick (recommended) → A-22 |
| The energy tile reads… | „מאזן משוער: ‎−570‎ ליום“, no „~“ (recommended) → A-27 |

## Findings → resolution
| # | Severity | Area | Finding | Resolution |
|---|---|---|---|---|
| DR-1 | Blocker | Vico | A-9 can't be built. In Vico, `scrollEnabled` is a property of `VicoScrollState`, zoom works only when scroll does, and the state keeps the measuring context of the last host that drew it. So one state can't drive two hosts with the lower one disabled. Reading the visible days from Vico's scroll would also be pixel math each frame, and Vico's scrollable and `ScrubController` would share one drag (R84). | **A-22:** zoom is a data window (`ChartWindow(end, count)` in `rememberSaveable`) with our own pinch/pan; Vico scroll/zoom stay off as in 1.9.4. The pair shares the window, the axis/labels/table follow the slice, and rotation and process death keep the zoom. Plan §3.1, §3.4 rewritten; F86 G3/R1, F89 I1. |
| DR-2 | Blocker | Vico | Plan §2.4: "Vico's own grow" (`animationSpec`, model transition) exists only on `CartesianChartHost(modelProducer = …)`. Kalil uses the `model = …` overload, which has no animation. Moving to the producer makes the model async and breaks the synchronous table-equals-plot tests. | **A-23:** measure first. The per-frame rebuild happens only during the ~300 ms grow; a scrub never rebuilds. Under 5 % janky frames → keep 1.9.4's grow; else the clip reveal (014 #61). SC-D5's unit test reworded. T703 renamed. |
| DR-3 | Major | Vico / look | `HorizontalBox` draws in `drawOverLayers` (3.3.1 and 3.4.0): the ±10 % band would tint the bars, not sit behind them. | **A-24:** a ~15-line `Decoration` overriding `drawUnderLayers` (Vico draws decoration underlays before the guidelines and the layers). F85 G2 checks the bar pixel colour. |
| DR-4 | Minor | Vico | The plan carried fallbacks for the axis unit (a rotated title) and the gridline filter, "check the 3.4.0 signature". | **A-25:** verified. `TitlePosition.End` draws the unit upright above the axis; `ItemPlacer.getLineValues` exists (default `null`); `LineStroke.Dashed` and `persistentMarkers` exist. Fallbacks deleted. 3.4.0: no breaking changes, minSdk 24 (Kalil 29), changed number formatting in Vico's default formatters (T701 looks for it). |
| DR-5 | Major | A11y (1.4.11) | The dashed energy line in the food text tone `#9A5214` over a food bar `#B5631C` is ≈ 1.3:1 where they cross. | **A-26:** a card-coloured halo under the dash (5.5 dp then 1.5 dp). F90 E3 checks the crossing. Mockup updated. |
| DR-6 | Major | Copy / RTL | „~“ beside „−“ reads as a double dash in RTL (the mockup showed „‎~−570‎“ as „‎−570~‎“); the label „משוער“ already says it's an estimate. „פער“ (gap) is unsigned in meaning, yet the value is signed. | **A-27 (owner):** „מאזן משוער“, value „‎−570‎ ליום“, no „~“ anywhere. copy.md, spec FR-D31/D32, ux-flows, qa F88 M1, D-113, mockup. |
| DR-7 | Major | Dataviz | The full view draws three reference marks (goal line, band, dashed estimate) but the spec gave the band a one-time legend in the readout, and none for the dashed line. | **A-28:** a permanent legend row under the CALORIES full-view plot (it was already in the mockup); text in text tokens. |
| DR-8 | Major | Analysis | `trendNow` is the trend on the last real weigh-in (A-1), up to 7 days old, but the date was counted from today: the same data gave a later date each day without a weigh-in. | **A-29:** `day = snap(lastWeighIn + round(weeks × 7))`, or `snap(today)` if earlier; `Pace.Known.lastWeighIn`. F87 E5, T705. |
| DR-9 | Major | A11y (2.5.5) / layout | „איך חישבתי“ was an inline underlined link, below the 48 dp target; the date line sat outside the weight card and read as a caption of the tiles. | **A-30:** the date line (and the too-fast line) inside the card under the time axis; „איך חישבתי“ a 48 dp text button like `CalcLink`. Mockups 02 and 07 updated. |
| DR-10 | Minor | UX | The pair mockup had its own range chips, a second control for the same state on one screen. | **A-31:** no chips in the pair; its readout names the range. The mockup's „שקילה 82.1“ line is not built (copy wins). |
| DR-11 | Minor | Dataviz | Zoomed weight: the spec refits ticks to the visible days but never said what happens to a goal outside them. The landscape mockup showed 2 time labels for 12 days. | **A-32:** goal line hidden when outside (the readout still names it); at least 3 time labels in any window of 7+ slots. Mockup label cadence fixed. |
| DR-12 | Minor | Dark mode | The band (food container at 60 %) was only ever drawn on the light theme. | **A-33:** T706 checks it in dark; raise alpha in dark only if needed. |
| DR-13 | Minor | Safety | The too-fast line in a plan's first weeks (water weight) wasn't decided. | Assumed #6: shown as in any week (safer; it only permits eating more). Asked at the end. |
| DR-14 | Minor | Fold-in | ux-flows §9 still told TalkBack users to double-tap (A-8 forbids it). | Fixed (A-34). |
| DR-15 | Minor | Fold-in | FR-D24 lines 1 and 3 still said „ירדה“ and „הקצב הבטוח“ (copy.md had been fixed, R4–R5). | Fixed to match copy.md. |
| DR-16 | Minor | Fold-in | D-113 said "burn − intake"; A-5 says intake − burn. | Fixed in `docs/decisions.md`. |

## What works (keep it)
- **The pair** is the right answer to "calories and weight together": two plots, one time axis, one crosshair, each with its own right-hand unit. No dual axis (dataviz non-negotiable).
- **P18** (every number shows how it was made; thin data → a kind line, not a number) is the strongest idea in the package, and the „איך חישבתי“ sheet follows it with his own numbers.
- **The date safety rules** hold: the date never uses a pace above 1 %/week (Constitution IV), the Sunday snap stops daily jitter, nothing is stored, and the copy says „בקצב הזה … בערך“. With A-29 it no longer drifts between weigh-ins.
- **The look:** 220/300 dp plots, half-strength grid, the unit over the axis and no gridline through the goal make the 1.9.4 charts read like a dashboard (MacroFactor / Withings level) without adding colour. Text stays in text tokens; colour stays on the data (D-108).
- **Compare and energy tiles** are signed numbers with no colour for direction, as P17/P18 ask.

## Not checked
- No code was built or run; the Vico findings come from reading its source at the two tags.
- `ScrubController` under A-22 (the `panning` flag in the Initial pass) is a design, proven only when T707's gesture tests pass in he/en.
- The dark-theme look (A-33) and 200 % font of the new rows are left to T706/T716's goldens and design review.
