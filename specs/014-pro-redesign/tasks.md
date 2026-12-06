# Tasks: Kalil as a professional tool with a face (014) → v1.9.4

**Inputs:**
- [spec.md](./spec.md): P17, FR-V01…V50, FR-G01…G08, SC-V1…V7, SC-G1…G3.
- [plan.md](./plan.md).
- [ux-flows.md](./ux-flows.md).
- [copy.md](./copy.md).
- [qa-flows.md](./qa-flows.md): F77–F84.
- [mockups.html](./mockups.html) (approved and binding; the published copy is https://claude.ai/artifact/3bY6kCUrW8eTsWjTquU8hE).
- `docs/reviews/2026-12-06_194-design-grill.md`.

**Status:** ready once 1.9.3 is merged to `main`. Builders never wait (CLAUDE.md). An open point:
- takes the recommended option;
- is logged in `ops/questions.md` ("assumed, to confirm");
- is asked once, at the end.
The four points in spec › Clarifications › Assumed are already logged there.

**Rules**
- **No schema or backup change.** If a task seems to need one: stop it, log it, and take the no-schema route. kalil-migration is used only to *prove* nothing changed (SC-V7).
- **Pure logic in `:core`, test-first.** `ChartSeries` and the bubble mood mapping go there. Log red → green in `ops/build-log.md` under "## v1.9.4 (014)".
- **Every write goes through `ChangeWriter`.** The R61 architecture test stays green, and the save moment never writes anything itself.
- **The mockups are binding** for layout, colours and motion. Where the mockup and the spec differ, the spec wins (for example, the dark macro colours in plan §1.1). Log every deviation.
- **UI:** per P1–P17, design-system §P/§Q/§R and kalil-screen. That means he/en, RTL, 200 % font, TalkBack, 48 dp, light/dark, „…“ quotes, bidi-isolated numbers, and per-keystroke typing in UI tests.
- **Goldens:** re-recording them is expected. Every re-record is listed in the commit body with its reason. A golden is never re-recorded to hide a bug.
- **Tests:** never weaken or delete one to get green. The tap-budget tests (SC-H3/SC-H4) do not change.
- **Commits:** one task = one commit with its id, `[skip ci]`; local gate (D-50).

## Phase 0
- [ ] **T660 STEP 0**
  - EGM Goldfish review (fresh context) of spec, plan, ux-flows, copy, tasks, qa-flows and mockups.html. Accepted findings go to `## Amendments` (binding), and the review goes to `docs/reviews/`.
  - Re-check every file:line in plan.md against `main` and mark each "re-checked T660".
  - **Screen inventory:** every screen and sheet in the app, with what it shows today, its 1.9.4 owner FR, and "unchanged" or "restyle" or "rebuild". This becomes `specs/014-pro-redesign/screen-map.md`, so no screen is forgotten. Settings, onboarding and medication screens get "restyle (tokens only)".
  - Run the existing tap-budget, screenshot and benchmark suites on `main` and save the baseline numbers in the build log.

## Phase 1 — foundations
- [ ] **T661 Area colour roles** (FR-V01, plan §1.1).
  - `KalilAreaColors.kt` in light and dark, with the dark macros from plan §1.1.
  - Extend the theme contrast test to every role pair in all five themes (SC-V2).
  - A test that no ring or bar uses `caloriesOver`.
- [ ] **T662 Shape, type and motion** (FR-V02, V03; plan §1.2–1.3).
  - Shape scale, then `CardShape` = 28.
  - Add the type roles.
  - Swap to `MotionScheme.expressive()` (the existing motion tests prove nothing jumps).
  - Add the `ringFill`, `countUp` and `stagger` tokens.
  - **Reduce-motion:** one gate, with a frame-clock test helper for SC-V3.
- [ ] **T663 Haptics** (FR-V04): `SEGMENT_TICK` and `CONFIRM` call sites, behind the existing haptics setting.

## Phase 2 — components
- [ ] **T664 `KalilScaffold` + FAB** (FR-V10).
  - The floating pill nav and the 64 dp FAB with the `+` → `✓` morph.
  - Hide on scroll down; never hide while the change bar shows.
  - Content padding on every scrolling screen.
  - Replace `ShortNavigationBar`. **Tap tests unchanged and green (SC-V1).**
- [ ] **T665 `ScreenHeader` + `BubbleSize.HEADER` + `BubbleMood`** (FR-V11, V12, D-104).
  - `BubbleMood` lives in `:core` with test-first rules: time-of-day bands, one-shot events, and no value inputs (SC-V5 structural test).
  - Medication routes → no bubble. One bubble per screen.
- [ ] **T666 `RingCluster`** (FR-V20).
  - Reuse `KalilRing`.
  - Over-target lap in the same accent.
  - Count-up and fill on change.
  - The TalkBack sentence (copy `hero_a11y` / `hero_over_a11y`).
  - 200 % layout.
- [ ] **T667 `AreaTile` + `AreaHero`** (FR-V20, V23).
  - Container colours, the water wave (paused off-screen and under reduce-motion), and `kalilShared` keys.
- [ ] **T668 `:core` `ChartSeries`** (FR-G04, plan §3.1).
  - Test-first: every SC-G1 case. Ticks too.
  - Replace `ProgressScreen.ChartRange` and `windowed`.
- [ ] **T669 `KalilChart`** (FR-G01…G03, G05, G06, G08; plan §3.2).
  - Bars and line on Vico: axis, goal line, today partial, unlogged dot, dimming.
  - Readout with count-up; drag selection with `SEGMENT_TICK`; keyboard; the TalkBack summary.
  - Screenshot tests: 4 ranges × bar/line × light/dark × he/en.
  - SC-G3 test: no 0 bar for an unlogged day, and over-target in the same colour.
- [ ] **T670 Chart full view** (FR-G07, plan §3.4).
  - Route, summary tiles, macro split, „איך נקבע היעד“ (moved from the Target tab), the table, and a row → Food day.
  - SC-G2: the table equals the plotted values (test).
- [ ] **T671 Save moment** (FR-V40).
  - The controller, wired to every save path: add tray, „כרגיל“, water buttons, weigh-in, quick calories, Claude import, close day.
  - The change bar is unchanged.
  - Under reduce-motion, only the change bar shows.

## Phase 3 — screens
- [ ] **T672 Today** (FR-V20; ux-flows §1). Header, `RingCluster`, restyled `NextActionCard`, 2×2 tiles. Other items keep their keys and order. All states from ux-flows §1, with screenshots.
- [ ] **T673 Food timeline** (FR-V21; ux-flows §2).
  - `MealTimeline` with logged, now, later and closed states, and the day row with swipe + ‹ ›.
  - Item rows unchanged; no swipe delete (D-89 test still green).
- [ ] **T674 Add** (FR-V31; ux-flows §3). Restyle only, with no logic change: header, search highlight, three ways, `+`/✓ rows, and the floating tray.
- [ ] **T675 Progress** (FR-V22; ux-flows §4; D-107).
  - Topics, `KalilChart`, tiles and the insight card.
  - Target → full view; workouts → removed from Progress (Movement keeps them).
- [ ] **T676 Water + Weight** (FR-V23; ux-flows §6–§7).
  - Water: glass hero, amounts, list, week chart.
  - Weight: the chart as hero, the road to the goal, weigh-ins, the weigh-in sheet. All the weight states.
- [ ] **T677 Movement + Fasting** (FR-V23; ux-flows §8–§9).
  - Movement: steps ring, chart, workouts („מהשעון“).
  - Fasting: ring clock, week pills, the lock-screen row, and the one state button.
- [ ] **T678 More** (FR-V24; ux-flows §10): 3×2 tiles, the list, and the backup card after 48 h. The medication tile appears only with the module on, and has no bubble.
- [ ] **T679 Sheets: close day + weigh-in + others** (FR-V30, V32; ux-flows §11). Every existing sheet gets the 32 corner, the handle and the scrim. Close day gets the tick draw and the 104 bubble, with no total.
- [ ] **T680 Empty and first-time states** (FR-V41; ux-flows §12): the three time bands, „כמו אתמול בבוקר“ only when it applies, and the charts' first week.
- [ ] **T681 Claude screen** (FR-V42; ux-flows §13): chips, cards with data chips, the typing state, and the stale line.
- [ ] **T682 Token-only restyle of everything else** (from the T660 screen map): Settings, onboarding, medication, „שינויים“, „נמחקו לאחרונה“, about, recovery. Shapes, type and colours only.

## Phase 4 — motion
- [ ] **T683 Transitions** (FR-V50; ux-flows §14).
  - Tile → area shared element, with predictive back on area screens and the full chart view.
  - Fade-through between tabs.
  - Stagger caps.
  - SC-V3 frame-clock tests under reduce-motion.

## Phase 5 — quality
- [ ] **T684 Accessibility pass.**
  - TalkBack order per ux-flows; 48 dp everywhere; 200 % font on Today, Food, Progress, the full view and Water.
  - RTL and LTR; switch access on the chart.
  - Contrast (SC-V2).
  - The SC-B3/SC-V6 walk on every header, tile and sheet, including "every area container has a text label" (plan §1.1).
- [ ] **T685 Performance** (SC-V4).
  - Macrobenchmark scrolls of Today and Food, against the T660 baseline.
  - Infinite transitions pause off-screen.
  - Today renders in < 300 ms; log → UI in < 100 ms.
  - The APK delta is noted.
- [ ] **T686 What's new** (`:core release/WhatsNew.kt`): three lines for 1.9.4: the new look, charts you can open, and the save moment. Copy goes in copy.md and stays at most 3 lines.

## Phase 6 — QA and release
- [ ] **T687 QA F77–F84** in seven shapes (kalil-qa), registered in `android/scripts/qa_coverage.py`. The whole suite is green (F01–F84). Device steps go in `ops/manual-tests.md` › "QA pass 1.9.4".
- [ ] **T688 Fresh review + drift.**
  - A fresh-context review of the diff (bugs, rules, a11y) and `/egm:egm-drift-report` (docs vs code). Fix every accepted finding with a regression test.
  - `/ponytail-review`.
  - Update `docs/design-system.md` §R with any value that changed during the build.
- [ ] **T689 Release 1.9.4** (kalil-checkpoint + kalil-release).
  - Version bump, changelog, README status, merge to `main` after green.
  - The owner runs Actions › release (D-92).
  - Ask the open questions from `ops/questions.md` in one round.

## Amendments
*(T660 writes these. They bind.)*
