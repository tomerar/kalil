# Tasks: Kalil as a professional tool with a face (014) → v1.9.4

**Inputs:**
- [spec.md](./spec.md): P17, FR-V01…V50, FR-G01…G08, SC-V1…V8, SC-G1…G3.
- [plan.md](./plan.md).
- [ux-flows.md](./ux-flows.md).
- [copy.md](./copy.md).
- [qa-flows.md](./qa-flows.md): F77–F84.
- [mockups.html](./mockups.html) (approved and binding for look and motion; spec §E lists where the spec wins; the published copy is https://claude.ai/artifact/3bY6kCUrW8eTsWjTquU8hE).
- `docs/reviews/2026-12-06_194-design-grill.md` and `docs/reviews/2026-12-06_014-architect-review.md`.

**Status:** ready once 1.9.3 is merged to `main`. Builders never wait (CLAUDE.md). An open point:
- takes the recommended option;
- is logged in `ops/questions.md` ("assumed, to confirm");
- is asked once, at the end.

The three open points in spec › Clarifications › Assumed are logged by T660 (chart direction and the „+“ tap were confirmed by the owner on 2026-12-06).

**Rules**
- **No schema or backup change.** If a task seems to need one: stop it, log it, and take the no-schema route. kalil-migration is used only to *prove* nothing changed (SC-V7).
- **Pure logic in `:core`, test-first.** That covers `ChartSeries`, `BubbleMood`, `GoalProgress`, walk minutes, the backup 48 h rule and the fasting week. Log red → green in `ops/build-log.md` under "## v1.9.4 (014)".
- **Every write goes through `ChangeWriter`.** The R61 architecture test stays green, and the save moment never writes anything itself.
- **Nothing is lost (SC-V8).** Every 1.9.3 item on Today, Progress and More keeps a place with the same tap count (spec FR-V20, FR-V22, FR-V24).
- **The mockups bind** for layout, colours and motion. Where the mockup and the spec differ, the spec wins (spec §E). Log every other deviation.
- **UI:** per P1–P17, design-system §P/§Q/§R and kalil-screen. That means:
  - he/en, RTL, 200 % font;
  - TalkBack, 48 dp targets;
  - light/dark;
  - „…“ quotes and bidi-isolated numbers;
  - per-keystroke typing in UI tests.
- **Goldens:** re-recording them is expected. Every re-record is listed in the commit body with its reason. A golden is never re-recorded to hide a bug.
- **Tests:** never weaken or delete one to get green. Tap **counts** (SC-H3/SC-H4) do not change. Selectors may move only as the T660 screen map lists.
- **Commits:** one task = one commit with its id, `[skip ci]`; local gate (D-50).

## Phase 0
- [ ] **T660 STEP 0**
  - **Goldfish review:** an EGM review (fresh context) of spec, plan, ux-flows, copy, tasks, qa-flows and mockups.html. Accepted findings go to `## Amendments` (binding), and the review goes to `docs/reviews/`.
  - **Re-check:** every file:line in plan.md against `main`. Mark each "re-checked T660".
  - **Assumptions:** log the three open spec assumptions in `ops/questions.md`.
  - **Screen map:** `specs/014-pro-redesign/screen-map.md`. For every screen and sheet in the app, record:
    - what it shows today;
    - its 1.9.4 owner FR;
    - "unchanged", "restyle" or "rebuild";
    - any test selector that moves.

    Settings, onboarding and medication screens get "restyle (tokens only)".
  - **Function table (SC-V8):** every 1.9.3 item on Today, Food, Progress and More, with its 1.9.4 place and its tap count before and after. It goes in the same file.
  - **Baseline:** run the existing tap-budget, screenshot and benchmark suites on `main` and save the numbers in the build log.

## Phase 1 — foundations
- [ ] **T661 Area colour roles** (FR-V01, plan §1.1).
  - `KalilAreaColors.kt` in light and dark, with five roles (accent, container, onContainer, track, text). Use the food accent `#B5631C` and the dark macros from plan §1.1.
  - The `KalilDataColors` area fields delegate to it.
  - Notifications and the fasting Live Update read the same accents.
  - Extend `ThemeQualityTest` to every role pair, in all five themes, light and dark (SC-V2).
  - A test that no ring or bar uses `caloriesOver`.
- [ ] **T662 Shape, type and motion** (FR-V02, V03; plan §1.2–1.3).
  - **Shape:** the scale, then `CardShape` = 28.
  - **Type:** add the type roles, with a 12 sp minimum.
  - **Motion scheme:** swap to `MotionScheme.expressive()`. Data marks use their own damping-1.0 specs (`dataSpatial`), and a test proves no data mark overshoots.
  - **Tokens:** keep `ringFill` and `stagger`; add `countUp`.
  - **Reduce-motion:** one gate, with a frame-clock test helper for SC-V3.
- [ ] **T663 Haptics** (FR-V04): `SEGMENT_TICK` and `CONFIRM` call sites, behind the existing haptics setting.

## Phase 2 — components and `:core`
- [ ] **T690 `:core` small rules** (test-first; plan §3.5).
  - `GoalProgress`: `(start − trend) / (start − goal)`, clamped to 0–100, LOSS only, otherwise null.
  - `WalkSuggestion`: minutes = ⌈remaining ÷ 100⌉, or null at the goal.
  - `BackupFreshness`: stale after 48 h.
  - `FastWeek`: 7 pills from `FastHistory`.
  - The time bands live in `BubbleMood` (T665).
- [ ] **T664 `KalilScaffold` + FAB** (FR-V10, V11; D-109).
  - **The nav:** the floating pill, in theme colours. It **never hides**. At font scale ≥ 1.5, unselected items show their icon only. The Claude dot sits on „עוד“.
  - **The FAB (64 dp)** on the four tabs, Today included:
    - tap = the restyled `KalilFabMenu` sheet (same entries, same order);
    - long-press = the `CaptureFab` Claude camera.
  - **Bottom padding:** content padding = the measured height of the bottom stack, including the change bar's two-line form at 200 %.
  - Replace `ShortNavigationBar`.
  - **Tests:** the tap tests stay unchanged and green (SC-V1). Amend design-system §P C5 in the same commit.
- [ ] **T665 `ScreenHeader` + `BubbleSize.HEADER` + `BubbleMood`** (FR-V12, V13; D-104).
  - **`BubbleMood` in `:core`, test-first:**
    - the time bands, including SLEEPY from the close-day time;
    - one-shot events;
    - no value inputs (the SC-V5 structural test).
  - **`BubbleSize`:** SMALL 40, HEADER 56, MEDIUM 72, LARGE 160.
  - **No bubble:**
    - on medication routes;
    - while the low-intake line shows;
    - with a second bubble on screen.
  - **Distance:** a ≥ 48 dp rule test.
- [ ] **T666 `RingCluster`** (FR-V20).
  - Reuse `KalilRing`.
  - The over-target lap in the same accent.
  - Count-up and fill on change, with no overshoot.
  - The footer action („+ הוסף“ / „פתח מחדש“).
  - The medication protein line and chips inside the card.
  - The TalkBack sentence (copy `hero_a11y` / `hero_over_a11y`).
  - The 200 % layout.
- [ ] **T667 `AreaTile` + `AreaHero`** (FR-V20, V23).
  - Container colours.
  - Each tile's quick action (water +250, שקילה, + אימון, התחל/סיים).
  - The wide weight tile when fasting is off.
  - The water wave, paused off-screen and under reduce-motion.
  - `kalilShared` keys.
- [ ] **T668 `:core` `ChartSeries`** (FR-G03, G04; plan §3.1).
  - Test-first, covering every SC-G1 case: the day-kind table, per-day targets, the water goal, the rolling week, and the ticks.
  - Replace `ProgressScreen.ChartRange` and `windowed`.
  - Build the 60-day and 400-day fixtures.
- [ ] **T669 `KalilChart`** (FR-G01…G03, G05, G06, G08; plan §3.2).
  - **Marks:** bars and a line on Vico. **LTR with today on the right** (R-02 kept); the axis on the right; the goal line; the day kinds; dimming.
  - **Reading:** the readout with count-up; drag selection with `SEGMENT_TICK`; the keyboard; the TalkBack summary.
  - **Tests:**
    - screenshots: 4 ranges × bar/line × light/dark × he/en;
    - SC-G3: no 0 bar for an unlogged day; FASTED = 0; over-target in the same colour; a falling weight is a falling line (R-02).
- [ ] **T670 Chart full view** (FR-G07, plan §3.4).
  - `ChartFullDest` (`@Serializable`).
  - The summary tiles, the macro split, and „איך נקבע היעד“ (moved from the Target tab).
  - The table, and each row's behaviour by topic.
  - SC-G2: the table equals the plotted values (test).
- [ ] **T671 Save moment** (FR-V40).
  - The controller, wired per the spec's write-kind table:
    - each item „+“ in Add, „כרגיל“, quick calories, Claude import;
    - water, weigh-in, workout;
    - close day, fast start/end, edits, undo/redo.
  - Inside Add: the row ✓ and the tray pulse; the hop plays when „סיום“ returns.
  - The change bar is unchanged. Under reduce-motion, only the change bar shows.

## Phase 3 — screens
- [ ] **T672 Today** (FR-V20; ux-flows §1).
  - The header, `RingCluster` (or the fasting hero when `Hero.FASTING`), the restyled `NextActionCard`, and the 2×2 tiles with their actions.
  - **Every 1.9.3 key keeps its order** (spec table). Coach tip 2 gets its new copy.
  - All states from ux-flows §1, with screenshots.
- [ ] **T673 Food timeline** (FR-V21; ux-flows §2).
  - `MealTimeline` with the logged, now, later and closed states.
  - The day row with swipe + ‹ ›, and the 24 dp header gap.
  - Item rows unchanged; no swipe delete (the D-89 test stays green).
- [ ] **T674 Add** (FR-V31; ux-flows §3). A restyle, with no logic change:
  - the header, the search highlight and the three ways;
  - the `+`/✓ rows, each one saving at once (D-90);
  - the floating tray with „סיום“, which amends §P MealTray;
  - the D-94 question at capture.
- [ ] **T675 Progress** (FR-V22; ux-flows §4; D-107, D-110).
  - The topics and `KalilChart`.
  - **Every card in its D-110 place:** consistency, the weekly summary + Story, patterns, maintenance/regain/outlier notes under Weight.
  - **What moves:** Target → the Calories full view; Workouts → Movement; „עוד“ weigh-ins → Weight; past fasts → Fasting, with a link kept in „עוד“.
- [ ] **T676 Water + Weight** (FR-V23; ux-flows §6–§7).
  - **Water:** the glass hero, the amounts with a visible „עוד“, the list, the chart against the user's goal.
  - **Weight:**
    - the chart as hero;
    - the road to the goal from `GoalProgress` („שמירה על משקל“ outside LOSS);
    - „כל השקילות“;
    - the weigh-in sheet, typed by default with ± second;
    - the outlier flow unchanged;
    - all the weight states.
- [ ] **T691 Fasting area `FastingDest`** (FR-V23; ux-flows §9; D-110).
  - A new route built from `FastingHero`/`FastingTimer`, `FastWeek`, „צומות קודמים“, the Live Update row and „הגדרות צום“.
  - The fasting tile opens it.
  - Fasting off → no route; More › צום still opens Settings.
  - Start, end and edit keep their 1.9.3 behaviour and journal entries.
- [ ] **T677 Movement** (FR-V23; ux-flows §8).
  - The steps ring and the walk suggestion from `WalkSuggestion`.
  - The chart.
  - Workouts („מהשעון“) and „+ אימון“.
  - No calories burned (D-97).
- [ ] **T678 More** (FR-V24; ux-flows §10).
  - The 3×2 tiles, the list with „צומות קודמים“, and the backup row: stale after 48 h → the `BackupBanner` style.
  - The medication tile only with the module on, with no bubble.
- [ ] **T679 Sheets: close day + weigh-in + others** (FR-V30, V32; ux-flows §11).
  - Every existing sheet gets the 32 corner, the handle and the scrim.
  - Close day: the tick draw and the MEDIUM 72 bubble (only when everything is logged and no medication line shows); every 008 option and „בטל“ kept; no total.
- [ ] **T680 Empty and first-time states** (FR-V41; ux-flows §12).
  - The three time bands with the LARGE 160 bubble.
  - „כמו אתמול בבוקר“ only when it applies.
  - The charts' first week.
- [ ] **T681 Claude screen** (FR-V42; ux-flows §13).
  - The chips; cards keep their actions, quick replies and feedback.
  - Data chips from `cardJson` only.
  - The typing state and the stale line.
- [ ] **T682 Token-only restyle of everything else** (from the T660 screen map): Settings, onboarding, medication, „שינויים“, „נמחקו לאחרונה“, about, recovery. Shapes, type and colours only.

## Phase 4 — motion
- [ ] **T683 Transitions** (FR-V50; ux-flows §14).
  - Tile → area shared element, with predictive back on area screens.
  - The full chart view from the end side, with predictive back.
  - Fade-through between tabs.
  - Stagger caps.
  - SC-V3 frame-clock tests under reduce-motion.

## Phase 5 — quality
- [ ] **T684 Accessibility pass.**
  - TalkBack order per ux-flows; 48 dp everywhere.
  - 200 % font on Today, Food, Progress, the full view, Water and the nav.
  - RTL and LTR; switch access on the chart.
  - Contrast (SC-V2).
  - The SC-B3/SC-V6 walk on every header, tile and sheet.
- [ ] **T685 Performance** (SC-V4).
  - Macrobenchmark scrolls of Today and Food, against the T660 baseline.
  - Infinite transitions pause off-screen.
  - Today renders in < 300 ms; log → UI in < 100 ms.
  - The APK delta is noted.
- [ ] **T686 What's new** (`:core release/WhatsNew.kt`): three lines for 1.9.4 — the new look, charts you can open, and the save moment. Copy goes in copy.md and stays at most 3 lines.

## Phase 6 — QA and release
- [ ] **T687 QA F77–F84** in seven shapes (kalil-qa), registered in `android/scripts/qa_coverage.py`.
  - The whole suite is green (F01–F84).
  - The T660 function table is walked (SC-V8), and SC-V7 is proved with kalil-migration's check.
  - Device steps go in `ops/manual-tests.md` › "QA pass 1.9.4".
- [ ] **T688 Fresh review + drift.**
  - A fresh-context review of the diff (bugs, rules, a11y).
  - `/egm:egm-drift-report` (docs vs code). Fix every accepted finding with a regression test.
  - `/ponytail-review`.
  - Update `docs/design-system.md` §R with any value that changed during the build.
- [ ] **T689 Release 1.9.4** (kalil-checkpoint + kalil-release).
  - Version bump, changelog, README status, merge to `main` after green.
  - The owner runs Actions › release (D-92).
  - Ask the open questions from `ops/questions.md` in one round.

**Order:** T660 → T661–T663 → T690 → T664–T671 → T672–T682 (T691 after T676) → T683 → T684–T686 → T687–T689.

## Amendments
*(T660 writes these. They bind.)*
