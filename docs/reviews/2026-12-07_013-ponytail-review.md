# 013 bubble-brand — ponytail review (v1.9.3)

- Date: 2026-12-07
- Scope: `git diff 0ab3219..2647c67` on `013-bubble-brand` (release 1.9.3): bubble assets + export script, theme
  generator and brand colours, `KalilBubble` / `KalilWordmark` / `BubbleTitle`, launcher icon / splash / cold-start blink /
  notification glyphs, the bubble placements, `:core` early weeks + sedentary default + `SafetyCheck`, `SafetyApplier`
  and the safety check screens, „על קליל“ (About, `CalcExplain`), What's new, the consistency pass. Main code read in
  full at 2647c67 (`git archive`, so the parallel QA work on the branch did not change what was read); tests read only
  where a finding touches them.
- Method: ponytail `ponytail-review` skill (cloned from github.com/DietrichGebert/ponytail, followed by hand). Read-only:
  no Gradle run, no code edited, nothing committed.
- Hard limits honoured: the constitution, tests, migrations, backups, validation, accessibility and i18n stay;
  ChangeWriter stays the one writer; SC-C4 (safety answers only in view-model memory) and P13 (no bubble near
  medication) stay. No finding removes a test, a test seam or a safety check.
- Load assumed: one owner, one phone (README / product brief).

**What this change does:** 1.9.3 replaces the aperture mark with the Kalil bubble: 22 WebP pictures drawn by one
`KalilBubble` component (slow float, off under reduce-motion / off-screen / background), a raster adaptive icon with a
one-time cold-start blink, plain notification glyphs for medication, and a cream / ink / mint default theme. `:core`
stops learning from the first two weeks of a new plan, new profiles default to „יושבני“, and a short safety check
(answers kept only in memory) offers stricter settings that are applied in one transaction with an in-memory undo.
„על קליל“ gets three pages, including „איך קליל מחשב“ with his own numbers.

One small display bug. The rest is lean: no dead strings, every `BubbleKind` is placed, the asset growth is about
414 KB (budget 1.5 MB). The waste is a few helpers written again beside an existing one.

## Must fix

### PT-1 — „איך קליל מחשב“ shows the pace rounded to one decimal (bug)
- Where: `android/app/src/main/kotlin/app/kalil/ui/about/AboutScreen.kt:303` uses `app.kalil.ui.today.formatKg`
  (`ui/today/TodayScreen.kt:1539-1541`, `maximumFractionDigits = 1`, made for the weight trend).
- Problem: the pace slider moves in 0.05 steps (`SetupScreen.kt` `PACE_STEP`), and Settings shows it with two decimals
  (`SetupScreen.kt:438-442`). A pace of 0.75 kg a week reads „0.75“ in Settings › „היעד שלי“ but „0.8“ on the calc page
  (0.25 → „0.2“, 0.45 → „0.5“). The page promises "his own numbers".
- Fix: one `formatPace(kg)` (two decimals, the locale's digits) in `ui/components/Format.kt`; the calc page, Setup's
  private `formatKg` (`SetupScreen.kt:438-442`) and the safety check's private `pace()`
  (`ui/safety/SafetyCheckScreen.kt:331-335`, the same code with `isolate`) all call it. Add one line to `T648AboutTest`
  with `paceKgPerWeek = 0.75` (today the test only uses 0.5, which hides it).
- Why safe: display only; Setup and the safety check keep byte-identical text; the calc page now matches them.
- Effort: S. About −8 lines (two private copies go).
- If we skip it: a wrong-looking number on the one page that explains the numbers.

## Should fix

### PT-2 — The "maintenance in effect" rule is written twice (merge)
- Where: `android/app/src/main/kotlin/app/kalil/ui/about/CalcExplain.kt:66-68` re-implements
  `domain/CurrentTarget.kt:30-31` (latest live `target_history` row up to the day → `estimatedTdee` if > 0). The
  comment at `:67` already says it must match "the one CurrentTarget caps with".
- Fix: `CurrentTarget.learnedMaintenance(history, day): Int?` (the filter + max + `takeIf { it > 0 }`); `kcal()` adds its
  `profile.mode == LOSS` check on top, `CalcExplain` adds `?: initial.tdeeKcal`.
- Why safe: same rows, same result; a later change to the rule (e.g. a minimum history) then reaches the page too.
  `T648AboutTest` and the SC-C1 golden tests cover both paths.
- Effort: S. About −3 lines, one rule.

### PT-3 — About's view model loads every weigh-in to find the latest (reuse)
- Where: `ui/about/CalcExplain.kt:133` and `:136` — `weightEntryDao().observeAll()` then
  `filter { deletedAt == null }.maxByOrNull { logicalDay }`.
- Fix: `db.weightEntryDao().observeLatest()` (`data/dao/Daos.kt:389-390`, the same query in SQL, already used by
  `SetupViewModel` through `WeightRepository.observeLatest()`).
- Why safe: identical row (live, newest logical day). Less work on every weigh-in change while the page is open.
- Effort: S. −1 line.

### PT-4 — „איך זה מחושב?“ button written twice (reuse)
- Where: `ui/today/TodayScreen.kt:1042-1051` `CalcLink` (48 dp TextButton, `R.string.calc_link`, `CALC_LINK_TAG`) is
  used by Today and, across packages, by Progress (`ui/progress/ProgressScreen.kt:321`). Setup's `GoalLinkRow`
  (`ui/onboarding/SetupScreen.kt:254-268`) builds the same button again, without the tag.
- Fix: move `CalcLink` + `CALC_LINK_TAG` to `ui/components/` and call it from `GoalLinkRow`.
- Why safe: same text, size and click; Settings' link gains the shared test tag (tests that find it by text still pass).
  Also removes the progress→today import.
- Effort: S. About −3 lines.

### PT-5 — Three `when` maps over `CalcSection` (merge)
- Where: `ui/about/AboutScreen.kt:261-286` — `heading()`, `why()`, `source()` each list the six sections.
- Fix: put the three string ids on the enum: `enum class CalcSection(@StringRes val heading: Int, @StringRes val why:
  Int, @StringRes val source: Int)` (`:63`); `CalcCard` reads `section.heading` etc.
- Why safe: the same strings; a new section can no longer miss one of the three maps. `T648AboutTest` and
  `AboutScreenshotTest` catch a drift.
- Effort: S. About −20 lines.

## Nice to have

### PT-6 — The GLOW pulse never runs (delete)
- Where: `ui/components/KalilBubble.kt:147`, `:161`, `:206` (`glow`, the alpha line, `GLOW_DEPTH`).
- What: GLOW is placed only in About › „על המותג“, and that row passes `animate = false`
  (`ui/about/AboutScreen.kt:358`, A-22 "no float, no pulse"). No placement in `placement-map.md` animates GLOW.
- Fix: drop the three lines (and the spec/design-system sentence "a soft pulse for GLOW") until a placement needs it.
  The same row shows GLOW at 40 dp, yet `bubble_glow.webp` is 32.7 KB (2.5× a companion); re-exporting it is optional.
- Why safe: production never draws the pulse. Architect's call, since spec FR-B04 still names it.
- Effort: S. −4 lines.

### PT-7 — The window background still has the 1.9.2 colours
- Where: `android/app/src/main/res/values/colors.xml:8` `kalil_window_background #F5FBF5` and
  `res/values-night/colors.xml:3` `#0F1512`; the theme now paints cream `#F4EFE3` / night `#0B1714`
  (`ui/theme/Color.kt`). `values/themes.xml` and `values-v31/themes.xml` use the old colour as `windowBackground`.
- Problem: on API 29–30 (no system splash) and on every warm start, the first frame is green-white, then cream.
- Fix: set both values to the brand cream / night (or let `tools/gen-colors.mjs` write them, as it writes `Color.kt`).
- Why safe: colours only; `BrandIconScreenshotTest` / `ThemeQualityTest` unaffected.
- Effort: S. 2 lines.

### PT-8 — Protein rounding copied into `SafetyCheck` (reuse)
- Where: `core/.../target/SafetyCheck.kt:65-68` (`PROTEIN_ROUNDING = 5`, `kidneyProteinG`) repeats
  `core/.../target/TargetCalculator.kt:76` and `:81-82` (`defaultProteinG`), whose constants this change made
  `internal` anyway.
- Fix: `internal fun TargetCalculator.proteinG(kg: Double, perKg: Double)` with the rounding; `defaultProteinG` and
  `kidneyProteinG` call it; drop the second `PROTEIN_ROUNDING`.
- Why safe: same arithmetic; `SafetyCheckTest` and `MethodConstantsTest` keep the values.
- Effort: S. −3 lines.

### PT-9 — The "not enough data" order lives in two places (merge)
- Where: `target/WeeklyTargetWorker.kt:76-82` (EARLY_WEEKS → no weigh-ins → not enough) repeats
  `target/WeeklyTarget.kt:227-231` `Reason.notEnoughCode`.
- Fix: make `notEnoughCode` internal and `when (Reason.notEnoughCode(r))` in the worker.
- Why safe: one ordering (A-8: EARLY_WEEKS wins) for the stored code and the notification text.
- Effort: S. About −1 line, one rule.

### PT-10 — "Title with a bubble at its start" built by hand twice (merge)
- Where: `ui/closeday/CloseDaySheet.kt:228-244` (MEDIUM CLOSED + `titleLarge` heading) and
  `ui/claudemeal/SnapHandoff.kt:99-114` (MEDIUM PHOTO + `titleMedium` heading) are the same Row as
  `ui/components/KalilBubble.kt:192-202` `BubbleTitle`, only with another size and style.
- Fix: give `BubbleTitle` `size: BubbleSize = SMALL`, `style: TextStyle = LocalTextStyle.current`, `modifier`, and a
  `heading()` semantics flag; the two sheets call it.
- Why safe: the same layout (12 vs 16 dp gap is the one visual difference to settle); placement tests walk
  `BubbleKindKey`, which stays.
- Effort: S. About −12 lines.

### PT-11 — `Onboarding` object holds one constant (yagni)
- Where: `core/.../target/Onboarding.kt:1-7`.
- Fix: `TargetCalculator.DEFAULT_ACTIVITY` (next to the other target defaults); callers in `SetupViewModel` and three
  tests change their import.
- Effort: S. −5 lines. Take it only if the file is touched anyway.

## Checked and kept (not findings)
- `LocalBubbleMotion`, `LocalBubbleFrameObserver`, `BubbleKindKey`, `ColdStartBlink.resetForTest`, `ClaudeFoodStepContent`
  and `SettingsTopBar` made `internal`, the `Bmr` / `TargetCalculator` / `AdaptiveTdee` constants made `internal`, the
  `Brand*` colour vals (read only by `ThemeQualityTest`), `export_bubble.lock.json` — test seams and test anchors.
- `KalilBubble(contentDescription)`: no caller passes it today, but it is the accessibility path for a bubble that
  carries a state (design-system §Q). Kept (accessibility).
- `SafetyAnswer.toString`, `SafetyUiState.toString`, `SafetyUndo.toString`, `forget()` on finish and `onCleared`, no
  `SavedStateHandle` — SC-C4 / A-12 privacy guarantees. Kept.
- `SafetyApplier` writing the profile and target rows outside the change journal, with its own in-memory undo — a
  recorded decision (A-2: a journal line would reveal the answer). Kept.
- `CloseDay*`'s `bubble` flag and `calmBubble(…, medication)` — P13. The two "medication shows" tests (`medCard == null`
  vs `medCard != null || LocalMedHero`) use the same module gate (`ModuleGate.visible` = module on), so they agree.
- `ic_stat_plain` beside `ic_stat_kalil` (A-27/A-31, P13), the blink foreground in five densities (~23 KB), the debug
  slate background — needed.
- Bubbles placed in lazy lists (Changes, Food day, Weight) build their own centred Box: `EmptyState` is `fillMaxSize`
  and cannot sit in a list item. Kept.
- Many call sites write `app.kalil.ui.components.KalilBubble(…)` fully qualified instead of importing — style, not a
  finding.
- All 75 new English strings are referenced; the removed `activity_*_hint`, `more_about`, `whats_new_version` have no
  callers left. The More tab's old in-place About dialog is gone (good).

Verdict: fix PT-1 first; the rest can ship. Lean: about −60 lines possible (PT-1…PT-11).
Not checked: no build or test run (read-only review); WebP dimensions read from the file headers (all 480 px), sizes
from git.

## Resolution (T651 part A, 2026-12-07)
- PT-7 — **fixed** in `10aa2a0` (BUG-125): `kalil_window_background` = cream #F4EFE3 / night #0B1714; test
  `T644ColdStartBlinkTest` „BUG-125 PT-7 …“ red → green.

## Resolution (T651 part B, 2026-12-07)
- PT-1 — **fixed** in `6c9668d` (BUG-126): `formatPace` in `ui/components/Format.kt` (two decimals); About, Setup and the
  safety check call it (Setup / safety text byte-identical). T648AboutTest „BUG-126 …“ (0.75) red → green.
- PT-2 — **fixed** in `6c9668d`: `CurrentTarget.learnedMaintenance(history, day)`; `kcal()` adds the LOSS check, `CalcExplain`
  falls back to the formula. Covered by T648AboutTest F76 G1 and the SC-C1 goldens (unchanged).
- PT-3 — **fixed** in `6c9668d`: About reads `observeLatest()` and a new `observeFirstWrittenAt()` (MIN(createdAt) of live
  weigh-ins; a DAO query, no schema change) for `PlanStart.of(…, firstWeightWrittenAt, …)` — R-11's day 0 kept.
  AboutViewModelTest (2 tests: imported back-dated weights keep a new plan new; an existing plan isn't).
- PT-4 — **fixed** in `6c9668d`: `ui/components/CalcLink.kt` (+ `CALC_LINK_TAG`) for Today, Progress and Settings.
- PT-5 — **fixed** in `6c9668d`: `CalcSection(heading, why, source)`; the three `when` maps are gone.
- PT-6 — **kept** (release-owner ruling: the GLOW pulse is named in FR-B04).
- PT-7 — fixed in part A (`10aa2a0`, BUG-125).
- PT-8 — **fixed** in `6c9668d`: `TargetCalculator.proteinG(kg, perKg)`; `defaultProteinG` and `kidneyProteinG` call it; the
  second `PROTEIN_ROUNDING` is gone (SafetyCheckTest, MethodConstantsTest green).
- PT-9 — **fixed** in `6c9668d`: `Reason.notEnoughCode` is internal; the worker's text follows it (A-8 test green).
- PT-10 — **fixed** in `6c9668d`: `BubbleTitle(title, bubble, modifier, size, style, heading)`; the close-day and photo sheets
  call it. The gap is 12 dp for all (the photo sheet's was 16 dp: `handoff_source*` goldens re-recorded).
- PT-11 — **fixed** in `6c9668d`: `TargetCalculator.DEFAULT_ACTIVITY`; `Onboarding.kt` deleted, callers and tests updated.

