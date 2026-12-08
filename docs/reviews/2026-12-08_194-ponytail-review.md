# 014 pro-redesign — ponytail review (v1.9.4)

- Date: 2026-12-08
- Scope: `git diff 655ea193..e87f2916` on `014-pro-redesign` (release 1.9.4, T660…T692 + T687 WIP): the area colour
  roles, shape/type/motion tokens, `KalilScaffold` + the frame FAB, `ScreenHeader` + `BubbleMoods`, `RingCluster`,
  `AreaTile`, `:core` `ChartSeries` / `GoalProgress` / `FastWeek` / `WalkMinutes.forRemaining` / `SaveMoments` /
  `BackupRow`, `KalilChart` + the full view, the save moment, Today / Food / Add / Progress / the area screens /
  `FastingDest` / More / close day / Claude, transitions, the walk. Main code read at e87f2916; tests read only where a
  finding touches them.
- Method: ponytail `skills/ponytail-review/SKILL.md` (shallow clone of github.com/DietrichGebert/ponytail in the
  scratchpad, read as data only), followed by hand. Read-only: no Gradle run, no code edited, nothing committed.
- Hard limits honoured: the constitution, tests, migrations, backups, validation, accessibility and i18n stay;
  `ChangeWriter` stays the one writer; P13 (no bubble near medication), SC-V5 (no value into the bubble), D-88 and the
  tap budgets stay. No finding removes a test, a test seam, a TalkBack label or a string.
- Load assumed: one owner, one phone (README / product brief).

**What this change does:** 1.9.4 restyles Kalil as "a professional tool with a face": one colour per area
(`KalilAreaColors`), a floating pill nav with a „+“ on every tab, a shared header with a time-of-day bubble, a calorie +
protein ring cluster with 2×2 area tiles, a new Fasting area, and one `KalilChart` (Vico) fed by a pure `:core`
`ChartSeries`, with a full view and table. Saves get a small "moment" (FAB ✓, bubble hop) that writes nothing.

No must-fix. The `:core` rules are small and well tested, there are no unused strings and almost no dead
declarations. The waste is a handful of helpers written again beside an existing one, two near-copies of 1.9.3 UI,
and one chart animation that rebuilds the chart model on every frame.

## Should fix

### PT-01 — `animatedCount` is dead since the hero moved to `RingCluster` (delete)
- Where: `android/app/src/main/kotlin/app/kalil/ui/components/Format.kt:39-52`.
- Case: in 1.9.3 Today's hero called it twice (`TodayScreen.kt:1049-1050` at 655ea193). 1.9.4 counts with
  `Animatable` + `KalilMotion.countUp` (`RingCluster.kt:96-100`, `KalilChart.kt:814-823`); nothing in `src/main`,
  `src/test` or the benchmark calls `animatedCount` any more.
- Fix: delete the function (13 lines).

### PT-02 — the Water area is a second copy of `DrinksCard` (merge)
- Where: `ui/today/WaterCard.kt:120-196` `DrinksCard` (the "+ › שתייה" sheet, `WaterSheet`, still reached from
  `TodayScreen.kt:316, 340, 451`) and `:199-…` `WaterAreaContent`; `AgainRow` `:323-341` is `QuickRow` `:387-409`
  minus its "אחר" button.
- Case: both own the same `editor` / `cupsOpen` state, the fluids line, the cups row, `DrinkEditor(null …)`,
  „ערוך כוסות“ + `CupsEditor`, the empty line and the timeline rows. A fix to one (BUG-style: the editor's day, the
  remove-last rule) has to be made twice; the sheet keeps the 1.9.3 look beside the restyled area.
- Fix: keep one body. `QuickRow(…, onOther: (() -> Unit)?)` replaces `AgainRow`; move the shared editor/timeline block
  into one private composable that both call (or let `WaterSheet` host `WaterAreaContent` without the glass). No tap
  count changes (the sheet's entries stay).

### PT-03 — `TileSparkline` re-draws `WeekSparkline` (reuse)
- Where: `ui/components/AreaTile.kt:356-380` (new) vs `ui/components/WeekSparkline.kt:31-…` (1.9.0).
- Case: `WeekSparkline` already draws a null-skipping week line with `fromZero = false` (min…max, "weight") and a
  `height` parameter. The only difference is that the tile's line is decorative (its tile sentence speaks).
- Fix: call `WeekSparkline(week, spoken = …, color, cdRes, fromZero = false, height = 36.dp)` with a `decorative`
  flag (or `cdRes = null`) that skips the content description; delete `TileSparkline`, `SPARK_HEIGHT`,
  `SPARK_STROKE` (~30 lines).

### PT-04 — the chart rebuilds its Vico model on every animation frame (speed)
- Where: `ui/components/KalilChart.kt:266-269` (`grow` on `KalilMotion.value()`), `:459-460`
  `remember(points, topic, grow.value, ticks, range) { buildModel(…) }`, `:620-677`.
- Case: on every Progress topic or range change and every first show, each frame of the spring allocates a new
  `CartesianChartModel` (3 series for weight) and Vico re-measures the layers. On a year range that is 12–365
  entries per frame for ~0.3–0.5 s; on a low-end phone that is the jank SC-V4 budgets. A-12 asked for the
  per-column fraction in an `ExtraStore` key and the line as a clip reveal, so the model is built once.
- Fix: build the model once per `(points, topic, range)`; read `grow` inside the `ColumnProvider` / decoration draw
  (an `ExtraStore` key or a `State` read in draw) and clip the line layer by `grow` (`clipRect` in a decoration or a
  `drawWithContent` on the host). Also matches FR-G08's 1,000 ms line (drift D14-05).

### PT-05 — the Fasting area writes its own time button and clock text (reuse)
- Where: `ui/fasting/FastingAreaScreen.kt:504-525` `TimeCorner` vs `ui/components/FastingTimer.kt:80-95`
  `TimeText` (same `TextButton` + `heightIn(48)` + `onClick(label = editLabel)` semantics, only style/colour differ);
  `FastingAreaScreen.kt:672-673` `clock()` and `ui/today/HomeCards.kt:296-303` `clockText()` + `DAY_MINUTES` /
  `HOUR_MINUTES` vs the existing `ui/settings/ReminderSettings.kt:421` `hhmm(minute)` and `ui/food/FoodMeals.kt:643`
  `hhmm(min)`.
- Case: four "minute of day → HH:MM" helpers now exist; the 1.9.4 two add `Locale.ROOT` (correct: Latin digits),
  the older two do not — a future fix will land in one of them only.
- Fix: make `FastingTimer`'s `TimeText` internal with `style` / `color` parameters and call it from the area; keep
  one `internal fun hhmm(minuteOfDay: Int)` (floorMod 24 h, `Locale.ROOT`) in `Format.kt` and point the four callers
  at it.

### PT-06 — `BackupRow.line` restates `BackupAge.broken` (merge)
- Where: `android/core/src/main/kotlin/app/kalil/core/backup/BackupRow.kt:34-42` vs
  `core/backup/DataIntegrity.kt:28-33` `BackupAge.broken`.
- Case: FR-V24 / A-25 demand "one rule for both places". `BackupRow.line` re-derives it
  (`!folderChosen || failed` → Paused, `stale` → Stale) and each `BackupLine` subtype hard-codes `broken`. If Today's
  rule changes (say a new "folder lost permission" input), More keeps the old one and the two places disagree — the
  exact R-risk the plan removed `BackupFreshness` for.
- Fix: have `line()` branch on `BackupAge.broken(…)` first (then pick Paused vs Stale), and compute
  `BackupLine.broken` from that one call; or add a `BackupRowTest` case that asserts
  `line(...).broken == BackupAge.broken(...)` over the input grid (one test, no new code).

### PT-07 — Progress and More run a second full `TodayViewModel` for the „+“ (speed / lean)
- Where: `ui/KalilApp.kt:592-597`, `:769-774`, `:1014-1029` — `hiltViewModel<TodayViewModel>(activity, key =
  "frame_fab")`; Today and Food each have their own (`FoodDayScreen.kt:94`, `AreaScreens.kt:177`).
- Case: the frame FAB on Progress and More needs only "is today closed" and the capture lambdas, but a keyed
  activity-scoped `TodayViewModel` subscribes to every Today flow (entries, drinks, movement, fasting, coach, Claude,
  med) for the whole activity life — the same Room queries run twice while Today's own VM is alive. One user, so
  not a bug; it is the "same work done twice" ponytail flags.
- Fix: reuse Today's own activity-scoped VM instance if it is already activity-scoped (one key), or read the day lock
  from the small source `rememberDayCapture` needs (`DayStateRepository` for today) in a tiny VM. Keep A-18's
  behaviour and F77 G3.

## Nice to have

### PT-08 — `KalilDataColors.caloriesOver` is a field nobody reads (delete)
- Where: `ui/theme/KalilDataColors.kt:19, 36, 46` (+ `areaDataColors` parameter).
- Case: its KDoc says "Retired by 014 FR-V01: no ring or bar paints it". `NoCaloriesOverTest` scans the sources for the
  word outside the theme file, so it stays green (and stronger) once the field is gone — the compiler then forbids it.
- Fix: delete the field and its two values. Keep `NoCaloriesOverTest` as is.

### PT-09 — `BubbleEvent.ClaudeReading` has no producer (yagni)
- Where: `core/brand/BubbleMood.kt:21-25` (+ `BubbleEvent.ALL`, the THINKING branch in `BubbleMoods.of`).
- Case: no `:app` code emits it; the Claude screen sets THINKING directly (`ClaudeFeedScreen.kt:179, 216, 334`).
  `BubbleMood.THINKING` stays needed only through this event.
- Fix: drop `ClaudeReading` (and `BubbleMood.THINKING` if nothing else maps it), keeping the SC-V5 structural test on
  the remaining events; or wire it if FR-V13 is kept (drift D14-04 decides).

### PT-10 — one-line aliases and copies of shared constants
- `ui/today/TodayHero.kt:160` `heroCardColor() = raisedSurface()` — call `raisedSurface()`; and move
  `raisedSurface()` from `RingCluster.kt:188` to `ui/theme` (it is a theme rule used by 6 callers, not a ring part).
- `ui/more/MoreScreen.kt:482` `LARGE_FONT = 1.5f` and `ui/progress/ProgressScreen.kt:520` a private
  `STACK_FONT_SCALE = 1.5f` shadowing the public `ui/components/Bento.kt:87` `STACK_FONT_SCALE` — use the public one.
- `ui/components/KalilChart.kt:714` `shortDate(day)` is a fourth "d.M" formatter (`ChangeSentence.kt:81`,
  `MedTasksSection.kt:184`, `MedicationForm.kt:308` for d.M.yyyy) — keep one in `Format.kt`.

### PT-11 — `composeReports` Gradle switch (delete or keep out of the app build)
- Where: `android/app/build.gradle.kts:190-198`.
- Case: a one-off investigation aid for T685, off by default, read by nothing in CI or the docs except the build log.
  It is config nobody sets.
- Fix: delete it (the same two lines can be passed once with `-P` via an init script when needed), or keep it and
  name it in `docs/stack.md` §4 so it is not a mystery.

## Checked, no finding
- `:core` `ChartSeries`, `GoalProgress`, `FastWeek`, `WalkMinutes.forRemaining`, `SaveMoments`, `BubbleMoods`,
  `MacroSplit`, `EmptyDay`: each is one small object with its own test; no second copy in `:app`.
- New strings: every key added in `values/strings.xml` is read in `src/main`; he and en have the same key set.
- New declarations: apart from PT-01 and PT-08, no non-preview declaration in `src/main` is unreferenced.
- `KalilScaffold` slots (`FabSlots`, `AreaActionSlot`), `IdleLoop`, `Entrance`, `KalilSheet`, `WaterWave`: each has
  several callers; not speculative.
- No new library (Vico 3.3.1, Navigation, Compose BOM unchanged); no schema, migration or backup file touched.

---

## Resolution (T688, 2026-12-08)

Applied only where the change is a pure simplification with green tests; no test, TalkBack label or string removed.

| Item | Resolution |
|---|---|
| PT-01 | **Applied.** `animatedCount` deleted. |
| PT-02 | **Deferred** (question #61): merging the Water area and the drinks sheet touches shared UI and goldens. |
| PT-03 | **Deferred** (question #61): not a pure reuse — `WeekSparkline` has a heading, dots and runs right→left in Hebrew; the tile's line is LTR (R-02) and label-free. |
| PT-04 | **Deferred** (question #61, drift D14-05): changes how Vico draws; needs a device to measure. |
| PT-05 | **Applied.** One `hhmm(minuteOfDay)` in `Format.kt` (floorMod 24 h, `Locale.ROOT`) replaces the Food, Settings and fasting-tile copies; the Fasting area's `TimeCorner` calls `FastingTimer`'s `TimeText` (now internal, with style/colour). |
| PT-06 | **Applied.** `BackupRow.line` branches on `BackupAge.broken` first; the existing grid test (`every broken line is exactly when Today's rule says broken`) stays green. |
| PT-07 | **Deferred** (question #61): a new small view model for the frame FAB is new code; A-18 and F77 G3 stay as built. |
| PT-08 | **Applied.** `KalilDataColors.caloriesOver` deleted; `NoCaloriesOverTest` unchanged; `ThemeQualityTest`'s colour list drops the deleted shade (it was excluded from every check). |
| PT-09 | **Applied** (with drift D14-04): `BubbleEvent.ClaudeReading` and `BubbleMood.THINKING` removed; `BubbleMoodTest` drops the dead event's assertion on purpose; the SC-V5 structural test stays. |
| PT-10 | **Applied:** `heroCardColor()` → `raisedSurface()`; More's `LARGE_FONT` and Progress's private `STACK_FONT_SCALE` → the public `STACK_FONT_SCALE`; one `shortDate` „d.M“ in `Format.kt` (ChangeSentence ×2 and MedTasksSection use it). `raisedSurface()` stays in `ui/components` (a move is not a simplification). |
| PT-11 | **Kept and documented:** `-PcomposeReports` is named in `docs/stack.md` §4 (the T685 evidence method). |

**Counts:** 11 items: 7 applied (PT-01, 05, 06, 08, 09, 10, 11 documented), 4 deferred to question #61 (PT-02, 03, 04, 07).
