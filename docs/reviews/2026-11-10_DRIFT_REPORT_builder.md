# EGM drift report, builder pass (T451): 1.3.0, 2026-11-10

Method: EGM `egm-drift-report`. Only differences are listed, and only those **not already in**
`docs/reviews/2026-11-09_DRIFT_REPORT.md` (DR-01…DR-35, DD-01…DD-25) or in the SM-* state-machine review.
Superseded items (D-52: Gemini, in-app photo analysis; 003 Phase 19c) count only where a doc still says
they are current. Every item was checked against the code before it went in.

Code baseline: the committed tree at `HEAD` (cc66f18). `android/` is unchanged since the 1.3.0 merge
(2507843; `git diff 2507843 HEAD -- android` is empty). The working tree has uncommitted edits to
`ClaudeMealParser.kt` and its test (the v1.4 work has started). They are **not** part of 1.3.0 and were
left out.

Paths: A = `android/app/src/main/kotlin/app/kalil/`, C = `android/core/src/main/kotlin/app/kalil/core/`,
T = `android/app/src/test/kotlin/app/kalil/`.

## specs/001-mvp-core/spec.md

No new drift. Everything found is already covered by DD-01, DR-01…DR-12, or the SM-* findings.

## specs/001-mvp-core/plan.md

No new drift. The §2 algorithm constants (EWMA α 0.1, 2 kg outlier, 21/14/10-day windows, 0.7/0.3,
±150, regain 1.5 kg × 7 d, Mifflin-St Jeor, deficit cap) all match `C/target/*` and `C/trend/WeightTrend.kt`.
The stale sections (§3 AI, CI, versionCode) are DD-03.

## specs/001-mvp-core/data-model.md

- **DR-B01 · Claude meals are stored as "TEXT" + "AI"** (S3). This also covers design-system Part B §8 `EntryRow`,
  "AI/Claude badge".
  - A Claude import is saved with `FoodSource.TEXT`, `aiStatus = CONFIRMED` (`A/ui/claudemeal/ClaudeMealViewModel.kt:203-207`)
    and items with `ItemOrigin.AI` (`A/ui/add/ReviewProposalViewModel.kt:187`). These are the same values the old
    Gemini text path wrote.
  - `EntryBadge.CLAUDE` exists but is never assigned (`A/ui/today/TodayViewModel.kt:419-426`). So every Claude meal shows
    the **"AI"** badge, which is also the English word "AI" in the Hebrew UI (`res/values-iw/strings.xml:37`, P7).
  - The day file tells Claude `"source":"TEXT"` for its own estimates (`A/sync/DataRepoExporter.kt:350`).
  - data-model.md › food_entry doesn't say which values a Claude import gets.
  - 1.3 rows can't be told apart from pre-D-52 Gemini text rows except by date. The 1.4 `source = CLAUDE` migration
    (claude-meal-share › Kalil behaviour) needs a rule for them.
  - Fix:
    - Assign `EntryBadge.CLAUDE` to Claude imports.
    - Give the Hebrew badge a Hebrew label.
    - Document the 1.3 mapping (TEXT/CONFIRMED/AI) in data-model.md.
    - In T420b, add a backfill rule: TEXT entries created after the 1.3.0 install count as CLAUDE.
- **DD-B01 · Micro seed "stairs 2 floors" has no unit** (S4). The `unit` enum is `REPS|SECONDS`, and the seed is stored as
  `("@stairs", 2, REPS)` (`A/movement/MovementRepository.kt:421`). It reads as "floors" only through the plural string.
  Fix (doc): "stairs: stored as REPS = floors (label from `micro_stairs`)".

## specs/001-mvp-core/ux-flows.md

- **DR-B02 · NextActionCard is only about meals** (S3). §2.3 lists this priority:
  1. an overdue fast or window event
  2. an unlogged meal window
  3. water behind pace
  4. a planned workout
  5. a micro-workout
  6. the latest Claude NUDGE

  `TodayRules.nextAction` returns only SnapFirstMeal, SnapMeal, LogMissed or SuggestLifeMode (`C/today/TodayRules.kt:47-67`).
  Water pace isn't an input anywhere, and neither is it in `TodayState` (`C/layout/TodayLayoutPolicy.kt:9-20`). That
  breaks 002 FR-D05, which lists "water pace" as an input. Fasting events and Claude NUDGEs never reach the card.
  - Fix:
    - Add `waterBehindPace` and `fastEvent` to the `:core` rules (test-first) and show them in the card.
    - Or, if the meal-only card is intended, say so in §2.3 and FR-D05.
- **DR-B03 · Progress › Workouts has no steps chart and no micro-workout bars** (S3). §5 "אימונים" asks for:
  - a week view
  - a week streak
  - micro-workouts per day (bars)
  - a steps chart
  - recent workouts with pace

  `WorkoutsCard` shows only done/planned, the streak, the weekly micro total and recent rows
  (`A/ui/movement/WorkoutsCard.kt:33-75`). Neither Progress file shows steps (`A/ui/progress/ProgressScreen.kt`,
  `ProgressViewModel.kt`).
  - Fix: a 14-day steps bar chart (step_day) and micro done-per-day bars on the Workouts card. Use the Vico setup
    the weight chart already uses.

## specs/001-mvp-core/contracts/backup-format.md

- **DD-B02 · Retention of restore safety copies** (S4). The contract (Folder safety rules) says
  `files/restore-safety/…` keeps the "newest 5". The code never deletes a copy. It also mirrors each one into the
  backup folder as `<folder>/restore-safety/<name>` (`A/backup/RestoreService.kt:118-147`).
  - Fix (doc): "never pruned automatically (deleted by the owner in Settings › Backups), also copied to
    `<folder>/restore-safety/`".

## specs/001-mvp-core/contracts/data-repo-layout.md

- **DD-B03 · `state/now.json` and the day file have undocumented fields** (S4).
  - `now.json` has no schema in the contract (only "today so far, timers"). The app writes `generatedAt`, `day`, `time`,
    `targetKcal`, `eatenKcal`, `remainingKcal`, `proteinG`, `proteinTargetG`, `waterMl`, `waterGoalMl`, `mealsLogged`,
    `pendingPhotos` and `lastMealAt` (`A/sync/DataRepoExporter.kt:117-131`).
  - The day file writes `meals[].aiStatus` (`:47`, `:355`). The contract doesn't list it, although "only NONE/CONFIRMED
    count in eatenKcal" depends on it.
  - Fix (doc): add a now.json example and `meals[].aiStatus` to the contract (timers stay with DR-01).
- **DR-B04 · `pendingPhotos` is a Gemini leftover** (S4). It counts entries in PENDING or PROPOSED
  (`A/sync/DataRepoExporter.kt:257-260`). Since D-52 nothing new reaches those states, so Claude reads a field that only
  ever reports stale legacy rows.
  - Fix: export it as `legacyUnanalysed`, or drop it (keep it nullable for older readers); update ops/claude-review-prompt.md.

## specs/001-mvp-core/contracts/claude-meal-share.md

- **DD-B04 · Slot and time fallbacks aren't documented** (S4).
  - The contract and SKILL.md say `slot: null` means "app picks by time". The code uses the meal he chose before going to
    Claude first (kept for 3 h), then the meal window, then **SNACK** (`A/ui/claudemeal/ClaudeMealViewModel.kt:130-132`,
    `A/claude/ClaudeMeals.kt:33-41`).
  - The contract defines `time` only as "HH:MM local". The code applies two rules: up to 15 min ahead of now counts as
    now, and further ahead counts as **yesterday** (`C/claude/ClaudeMealTime.kt:9-22`). The screen then offers
    "it was now".
  - Fix (doc): add both rules to the `slot` and `time` rows.

## specs/001-mvp-core/contracts/ai-food-analysis.md

No new drift. This contract is superseded by D-52 (DD-09); its Validation table still matches `C/food/NutritionValidator.kt`.

## skills/kalil-meal/SKILL.md (vs `C/claude/ClaudeMealParser.kt` + `NutritionValidator`)

- **DD-B05 · The skill doesn't give the per-item limits** (S3). Kalil **drops** an item above 2,500 kcal or 2,000 g
  (`C/food/NutritionValidator.kt:44-45, 72-73`). The skill never says so (SKILL.md:45-46). A whole family pizza, a big
  tray, or a 2.5 L bottle entered as `grams` is silently left out and only appears in the "dropped" line.
  - Fix (skill): "one item ≤ 2,500 kcal and ≤ 2,000 g; split anything bigger (e.g. per slice / per portion)".
- **DD-B06 · The low-confidence threshold doesn't match** (S3). The skill tells Claude to use "0.5 or less when portion
  or cooking method is a guess" (SKILL.md:88-89). The app highlights only `< 0.5` (`LOW_CONFIDENCE_BELOW = 0.5`, strict,
  `NutritionValidator.kt:47, 91`), so a guessed item at exactly 0.5 is not highlighted for review.
  - Fix (skill): "0.4 or less when … a guess", or flag `≤ 0.5` in the code and in ai-food-analysis.md. Pick one.
- **DD-B07 · Macro check: 20% vs 25%** (S4). The skill's self-check is "within ~20%" (SKILL.md:46). The app tolerates 25%
  (`MACRO_TOLERANCE = 0.25`, `NutritionValidator.kt:46`).
  - Fix (skill): state 25%, the app's rule, so Claude's check and Kalil's flag agree.

## specs/002-design-refresh/spec.md

- **DD-B08 · Key Entities "LifeMode" uses old field names** (S4). The spec says `startedAt, plannedEndAt?, endedAt?`. The
  code and data-model.md use logical days: `startDay, plannedEndDay?, endedDay?`
  (`A/data/entity/LifeEntities.kt:352-364`).
  - Fix (doc): rename them in the spec.
- See DR-B02 (FR-D05 lists "water pace" as an input, but there is no such input).

## specs/002-design-refresh/design-system-v2.md and docs/design-system.md (Part A)

- **DD-B09 · "ΔE ≥ 12 between every pair of data colors" isn't what the test checks** (S3; accessibility claim).
  §A (and the same rule in FR-D04 and design-system-v2 §A) promises ΔE ≥ 12 for every pair. `ThemeQualityTest` exempts
  four pairs and lets them go down to 7.5 (`T/ui/theme/ThemeQualityTest.kt:166-178`, applied at `:80`):
  - calories/claude
  - protein/fasting
  - carbs/water
  - water/fasting

  The test's note "they never share one chart" is in no design doc. On Today, carbs (hero macros) and water (anchor
  tile) sit next to each other.
  - Fix (doc): list the four pairs, the 7.5 floor and the "never in one chart" rule in §A. Or retune those tones until
    they reach 12.
- **DR-B05 · The FAB radius is 20 dp, not 24** (S4). §F says "FAB 24". The code has `RoundedCornerShape(20.dp)` twice
  (`A/ui/components/CaptureFab.kt:87, 93`).
  - Fix: `KalilShapeScale.large`.
- **DR-B06 · NextActionCard uses the tile radius** (S4). §F says "hero & NextActionCard = largeIncreased (28)". The card
  uses `CardShape` (24) (`A/ui/components/NextActionCard.kt:22`).
  - Fix: `HeroShape`.
- **DR-B07 · Bento gaps are 8 dp, not 12** (S4). §E says "12 dp gaps". The code has `GAP = 8.dp` in `BentoGrid`
  (`A/ui/components/Bento.kt:42, 47, 138`) and Today's column uses `spacedBy(8.dp)` (`A/ui/today/TodayScreen.kt:426`).
  - Fix: 12 dp, or change §E to 8 dp (the 8-dp grid in Part B §5). Then update the screenshots.
- **DR-B08 · The hero number is ~40 sp, not displayMedium 45/52** (S4). §H asks for displayMedium. `KalilRing` uses
  `displaySmall` (36 sp) scaled by the ring size (`A/ui/components/KalilRing.kt:66-67`). The hero ring is 220 dp
  (`A/ui/today/TodayScreen.kt:667`), so the number comes out at ≈ 39.6 sp.
  - Fix: base the ring value on `displayMedium` for the hero; keep the 1.3× font cap.
- **DD-B10 · §I component names don't exist** (S4). Several names in §I aren't in the code (`FastingHero` is DR-33):
  - `ThemeSwatch` is the private `Swatch` (`A/ui/settings/AppearanceScreen.kt:176`).
  - `StoryPager` + `StoryCard` are `StoryScreen` / `StoryPage` (`A/ui/story/StoryScreen.kt:54, 123`).
  - `FastingOngoingNotification` + `FastingLiveUpdate` are both `A/habits/FastingOngoing.kt`.
  - Part B §8 `TrendChart` is the weight chart inside `ProgressScreen.kt`.
  - Fix (doc): use the real names, so future searches find them.

## docs/design-system.md (Part B, still binding where Part A is silent)

- **DR-B09 · Notification channels don't match §10** (S3).
  - §10 lists separate `workouts` and `micro` channels. Both are posted on one channel, `movement`
    (`A/movement/MovementAlarms.kt:60-65, 311`). The owner can't silence micro-workout prompts and keep workout
    reminders, or the other way round.
  - There is no `system` channel.
  - Channels that exist but aren't listed: `target` (`A/target/WeeklyTargetWorker.kt:40`), `weekly`
    (`A/coach/WeeklySummaryNotice.kt:18`), `checks` (`A/health/DailyChecksWorker.kt:115`), `craving`
    (`A/habits/CravingTimer.kt:110`) and `fasting_live` (`A/habits/FastingOngoing.kt:184`).
  - Fix: add `workouts` and `micro` channels (creating new ids is safe; migrate the movement prefs). Make §10 list every
    real channel id.
- **DR-B10 · The meal reminder has no "Log favorite" action** (S3). §10 promises "📷 Snap · Log favorite". The meal
  notification offers only Snap (and Later) (`A/notify/ReminderScheduler.kt:250-257`), so an owner who eats a usual meal
  must open the app. That fails P10 (tap budgets in 004).
  - Fix: add "Log favorite" (the top library meal for that slot) with an Undo-able, confirm-in-notification save. Or drop
    it from §10.
- **DR-B11 · Fasting window notifications have no actions** (S4). §10 says "Fasting: End fast · Snooze 30m". The window
  open and close heads-ups are built with no action (`A/habits/FastingAlarms.kt:116-118`). Only the ongoing notification
  has End fast and +250 ml. Snooze 30m exists nowhere.
  - Fix: add End fast to the closing heads-up and Snooze 30m to the opening one. Or narrow §10.
- **DD-B11 · "Use wallpaper colors" was never built** (S4). §3 still offers an optional "Use wallpaper colors" setting. No
  dynamic-color code exists (`A/ui/theme/*`), and 002 replaced it with Kalil + 4 curated themes.
  - Fix (doc): delete the sentence. True black is already DR-34.

## specs/003-easy-mode/spec.md

No new drift. FR-E01, FR-E02, FR-E07, FR-E12 and FR-E13 match the code:
- `C/reminders/MealPlanSuggester.kt`
- `T/i18n/CopyLintTest.kt:34`
- the Documents start URI in the folder pickers
- `TodayRules.cravingChip`

The Gemini-era items (FR-E08–E10, US-E1/E4, SC-E1) are DD-21. P7 is broken by the "AI" badge (DR-B01).

## Summary

| ID | sev | doc | evidence | fix |
|---|---|---|---|---|
| DR-B01 | S3 | data-model › food_entry; design-system §8 EntryRow; 003 P7 | `ClaudeMealViewModel.kt:203-207`, `ReviewProposalViewModel.kt:187`, `TodayViewModel.kt:419-426`, `values-iw/strings.xml:37`, `DataRepoExporter.kt:350` | CLAUDE badge for imports, Hebrew label, document the TEXT/AI mapping, backfill rule in T420b |
| DR-B02 | S3 | ux-flows §2.3; 002 FR-D05 | `TodayRules.kt:47-67`, `TodayLayoutPolicy.kt:9-20` | water-pace, fast-event and NUDGE in `:core` NextAction (test-first), or narrow the docs |
| DR-B03 | S3 | ux-flows §5 אימונים | `WorkoutsCard.kt:33-75`, `ProgressScreen.kt` | steps chart + micro-per-day bars |
| DR-B04 | S4 | data-repo-layout (now.json) | `DataRepoExporter.kt:257-260` | rename or drop `pendingPhotos`; update the review prompt |
| DR-B05 | S4 | design-system §F (FAB 24) | `CaptureFab.kt:87,93` | `KalilShapeScale.large` |
| DR-B06 | S4 | design-system §F (NextActionCard 28) | `NextActionCard.kt:22` | `HeroShape` |
| DR-B07 | S4 | design-system §E (12 dp gaps) | `Bento.kt:42,47,138`, `TodayScreen.kt:426` | 12 dp, or change the doc to 8 dp |
| DR-B08 | S4 | design-system §H (displayMedium hero) | `KalilRing.kt:66-67`, `TodayScreen.kt:667` | displayMedium base for the hero |
| DR-B09 | S3 | design-system §10 channels | `MovementAlarms.kt:60-65,311`; undocumented `target`, `weekly`, `checks`, `craving`, `fasting_live` | split workouts/micro; list the real ids |
| DR-B10 | S3 | design-system §10 (meals: Log favorite) | `ReminderScheduler.kt:250-257` | add the action, or drop it from the doc |
| DR-B11 | S4 | design-system §10 (fasting actions) | `FastingAlarms.kt:116-118` | End fast / Snooze 30m, or narrow the doc |
| DD-B01 | S4 | data-model › micro_exercise | `MovementRepository.kt:421` | note: stairs stored as REPS = floors |
| DD-B02 | S4 | backup-format › Folder safety rules | `RestoreService.kt:118-147` | "never pruned; mirrored to the folder" |
| DD-B03 | S4 | data-repo-layout › Layout / Day file | `DataRepoExporter.kt:47,117-131,355` | document the now.json schema and `meals[].aiStatus` |
| DD-B04 | S4 | claude-meal-share `slot`/`time`; SKILL.md:43-44 | `ClaudeMealViewModel.kt:130-132`, `ClaudeMealTime.kt:9-22` | document the hint→window→SNACK order and the 15-min/yesterday rule |
| DD-B05 | S3 | SKILL.md › Fields | `NutritionValidator.kt:44-45,72-73` | tell Claude: ≤ 2,500 kcal / ≤ 2,000 g per item; split bigger ones |
| DD-B06 | S3 | SKILL.md › How to estimate #4 | `NutritionValidator.kt:47,91` | "0.4 or less", or flag ≤ 0.5 in code |
| DD-B07 | S4 | SKILL.md › numbers (~20%) | `NutritionValidator.kt:46` | state 25% |
| DD-B08 | S4 | 002 spec › Key Entities LifeMode | `LifeEntities.kt:352-364` | startDay / plannedEndDay / endedDay |
| DD-B09 | S3 | design-system §A; 002 FR-D04; design-system-v2 §A | `ThemeQualityTest.kt:80,166-178` | document the 4 exempt pairs (≥ 7.5, never in one chart), or retune |
| DD-B10 | S4 | design-system §I, Part B §8 | `AppearanceScreen.kt:176`, `StoryScreen.kt:54,123`, `FastingOngoing.kt` | use the real component names |
| DD-B11 | S4 | design-system Part B §3 | no dynamic-color code in `ui/theme/` | delete "Use wallpaper colors" |

Counts: **S1 0 · S2 0 · S3 8 · S4 14**. That is 22 new items: 11 code drift (DR-B01…B11) and 11 doc drift
(DD-B01…B11).
