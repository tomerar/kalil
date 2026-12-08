# 015 design critique + accessibility review (Kalil 1.9.6 charts)

Date: 2026-12-09. Method: `design:design-critique` + `design:accessibility-review` (WCAG 2.1 AA), adapted to static
Roborazzi goldens (`android/app/src/test/screenshots/`, 1233 px = 411 dp, 3 px = 1 dp). Read-only: no code changed.
Compared against `specs/015-data-charts/screens/after/*.png`, `spec.md` FR-D01…D43 + Amendments, `copy.md`,
`docs/design-system.md` §R/§S. Contrast numbers are computed from sampled golden pixels (WCAG relative luminance);
"estimated" means the colour was sampled from an anti-aliased or alpha-blended area.

## Overall impression
The charts now read like a tool: a clear readout → range → plot → tiles order, today on the right in every chart
checked (cards, full view, landscape, pair, sparkline, MICRO, year), numbers in the unit-over-axis style, axis labels
at about 8.5:1 (light) and 11:1 (dark), 48 dp range segments, ⤢ and „הכל“. No „שרפת“/"burned" wording in any chart
(the only "burned" string is the Health Connect rationale, a negation). The biggest gaps are small and local: the
percent sign and minus in the weight tiles, the missing legend entry and mismatched number for the estimated burn,
the faint band and partial bars, and the 200 % label collisions.

## What works well
- R-02 holds everywhere checked, incl. the water sparkline (big dot at the right) and the zoomed landscape view.
- Hierarchy: the hero number → detail line → range → plot order is the same on the card, the full view and the pair.
- Contrast of data marks: full bars 3.8:1 (light, `#B5631C` on `#F4EFE3`), 8.8:1 (dark, `#F0A35E` on `#0B1714`);
  goal line 3.8:1 / 5.3:1; dashed burn line 5.1:1 (light, `#9A5214`); axis text ≥ 8:1.
- Touch: range segments measure 144 px = 48 dp; ⤢ is a 48 dp `FilledTonalIconButton`; „הכל“ has `heightIn(48.dp)`.
- Landscape follows FR-D11 (readout at the start, chips at the end, plot fills the rest).
- The pair lines up its two plots (same value-axis width), one readout, labels only under the lower plot.
- Derived numbers are neutral (no red); the fast-pace line is in the weight text tone, no alarm icon.

## Findings

| ID | Sev | Screenshot | What I see | Why it matters | Smallest fix |
|---|---|---|---|---|---|
| DS-1 | High | `progress_pace_on_date_light_he_100pct`, `progress_pace_too_fast_light_he_100pct` | The pace detail renders „%0.5 מהמשקל“ / „%1.4 מהמשקל“: the percent sign sits on the left of the number (measured: `%` glyph left of the digits). After-picture and copy.md show „‎0.6%‎ מהמשקל“. | A number with its sign on the wrong side is misread; violates §G "signs and numbers are bidi-isolated". Cause visible in copy: `pace_pct` = `%1$s%%` puts `%` outside the isolate, so it resolves RTL. | Put the `%` inside the isolate (format `0.5%` first, then `ltr(...)`), or change the string to `‎%1$s‎` with the percent produced by the formatter. Add a golden assertion. |
| DS-2 | Medium | `progress_light_he_100pct`, `progress_pace_*_light_he_100pct` | Tiles „7 ימים“ / „30 ימים“ show „-0.4 ק״ג“, „-1.9 ק״ג“ with an ASCII hyphen; the „קצב“ tile beside them uses U+2212 („−0.5“). | copy.md rule: "a minus is U+2212 inside the isolate"; two minus glyphs in one 2×2 grid look inconsistent and the short hyphen is easy to miss (a loss read as a gain). | Route `progress_change_7/30` values through the same signed formatter as `pace_value`. |
| DS-3 | Medium | `progress_light_he_100pct`, `chart_full_weight_light_he_100pct` | „קצב“ tile shows „—“ with no detail line. In `progress_pace_not_enough` the same tile correctly says „עוד שתי שקילות“. | FR-D21 + P18 rule "a missing number says what's needed"; a bare dash looks like a bug. The month of weigh-ins in these fixtures also looks enough for a pace (≥ 6 in 21 days, ≥ 14 days apart) – worth checking that pace isn't wrongly `None`. | Always pair „—“ with `pace_needs_weighins`/`pace_needs_days`; verify why `WeightPace` returns no value for this fixture. |
| DS-4 | Medium | `chart_full_calories_light_he_100pct`, `…_en_100pct`, `…_dark_he_100pct` | The dashed „הוצאה משוערת“ line is drawn, but the legend row under the plot has only „יעד“ and „טווח היעד ±10%“. `ChartLegend()` has no energy item. | A-28: the legend shows the burn line "when the line shows". The dashed line is the only dashed mark in the app (§S); without a legend entry it can read as a second target. | Add a third `LegendItem(energy_line label, dashed swatch)` when `energy` has a value. |
| DS-5 | Medium | `chart_full_calories_light_he_100pct`, `…_en_100pct` | The burn label reads „2,280 הוצאה משוערת“ (EN "Estimated burn 2,280") and sits at the plot's start, beside the oldest (higher) segment; the tile below says „הוצאה 2,320“. | Two different burn numbers on one screen, and the label value belongs to the latest segment (code: `energy.lastOrNull`) but is placed next to the oldest one. P18: every number shows how it was made. | Either place the label at the end segment (today side), or label with the same average the tile uses; use one rounding for both. |
| DS-6 | Medium | `chart_full_calories_light_he_100pct`, `chart_calories_month_light_he_100pct` | ±10 % band `#F9EBDA` on `#F4EFE3` = about 1.03:1 (light); `#271F13` on `#0B1714` = about 1.13:1 (dark). The legend swatch is just as faint. | The band is the visual for „ימים קרובים ליעד“ (FR-D04). At ~1:1 most users, and anyone in sunlight, won't see it, so the tile and the chart no longer "tell one story". WCAG 1.4.11 asks 3:1 for graphics needed to understand content (the band is supplementary, so this is a readability, not a strict fail). | Raise the band alpha or use the food `container` at full strength plus 1 dp top/bottom edges in the food accent at 40 %; give the legend swatch the same edges. |
| DS-7 | Medium | `chart_full_calories_light_he_100pct`, `chart_pair_week_dark_he_100pct` | Partial/pending bars (45 %) measure about 1.7:1 in light (`#D8B08A`) and 2.7:1 in dark (`#725635`); the unlogged-day grey dot is about 2.4:1 in light (`#9F9B8E`). | These marks carry meaning ("today / partial", "not logged") and opacity is their only channel. Below 3:1 (WCAG 1.4.11) they fade into the background, and a partial bar looks like a dimmed bar during selection. | Keep 45 % fill but add a 1 dp outline in the full accent on partial bars (or a hatch); darken the unlogged dot to `onSurfaceVariant`. |
| DS-8 | Medium | `chart_full_calories_light_he_200pct` | At 200 % the goal label chip „יעד 1,900“ covers the tops of three bars and most of the dashed burn line; the burn label spans half the plot and overlaps the start of its own line. | FR-D13 "labels never overlap"; at large text the estimate line becomes unreadable and bar heights near the goal are hidden. | At font scale ≥ 1.5, move both line labels out of the plot (into the legend row / unit row) and keep only the lines inside. |
| DS-9 | Medium | `chart_weight_o2_month_light_he_100pct` (owner O-2) | One weigh-in at ~120 sets the top tick; the trend runs along the 117 base line for its first half, so it merges with the axis. | Readability of the main weight chart (owner screenshot O-2). The line is the story; here it's squeezed into the bottom quarter and partly hidden by the base line. | Add one step of padding below the lowest plotted value (lowest tick < min trend), and treat an outlier weigh-in as a dot that can sit outside the tick range instead of widening it. |
| DS-10 | Low | `chart_weight_year_light_he_100pct` | The year trend line has a regular saw-tooth (a small step about every week). | At 365 points the wobble reads as noise or a rendering glitch, on the range meant to show the big picture. | On YEAR, plot weekly trend points (as QUARTER does in the pair) or smooth the drawn path; keep the table exact. |
| DS-11 | Low | `progress_workouts_light_he_100pct` | MICRO readout shows „1.5“ with no unit; the after-picture shows „1 פעמים“. Day ג׳ has no bar and no grey dot, so you can't tell an unknown day from a 0. The golden shows no ⤢ button (the after-picture has one). | FR-D40: MICRO uses „פעמים“ (`unit_times`) and EMPTY for an unknown day; the full view is one tap away on every chart. | Add the unit to the MICRO readout; draw the grey dot for an unknown day; check that the workouts card passes `onOpenFull` (it may only be the test host). |
| DS-12 | Low | `progress_pace_on_date_light_he_100pct`, `progress_pace_too_fast_light_he_100pct` | „איך חישבתי“ sits alone about 35 dp below the date line, indented, not on the date line as in copy.md („… בערך ב-14 במרץ · איך חישבתי“) and the after-picture. | The link explains the number beside it; a floating link loses that tie and adds a row (P1 calm, easy mode). Touch size can't be measured from the picture. | Put the link inline after the date sentence (or right under it with no gap) and confirm a 48 dp target. |
| DS-13 | Low | `chart_pair_week_light_he_100pct`, `…_200pct` | The calories plot's „0“ tick and the weight plot's „ק״ג“ unit sit about 15 dp apart with no divider, so the two plots read as one tall chart. | D-114 two stacked charts: the reader must see where one ends. | Add 12–16 dp between the plots or a hairline divider above the weight unit. |
| DS-14 | Low | `chart_full_weight_light_he_200pct` | At 200 % „היום“ and the „89.5“ tick label touch corners at the bottom right. | Near-collision of time and value labels (FR-D13). | Reserve the value-axis width for the time labels too (end the time axis before the value labels). |

## Accessibility summary (WCAG 2.1 AA, static)
- 1.4.3 text contrast: pass for every text sampled (axis, readout, tiles, legend).
- 1.4.11 non-text contrast: full bars, goal line, burn line, trend line pass; band (DS-6), partial bars and unlogged dot
  (DS-7) fail or are borderline.
- 1.4.1 colour alone: partial vs full bars rely on opacity only (DS-7); burn line is dashed (pass once in the legend,
  DS-4); areas always named (pass).
- 1.4.4 / 1.4.10 resize text: 200 % goldens keep the plot height and wrap the readout, but labels collide (DS-8, DS-14).
- 2.5.5 target size: range segments 48 dp, ⤢ 48 dp, „הכל“ 48 dp min; „איך חישבתי“ not measurable (DS-12).
- Screen reader: not testable from pictures (chart summary and „פתח את הטבלה“ action are specified in FR-D14).

Not checked: motion, haptics, TalkBack output, the „איך חישבתי“ sheets, date-state goldens other than the pace ones.
