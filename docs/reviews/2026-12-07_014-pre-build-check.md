# 014 pre-build check against the 1.9.3 code (2026-12-07)

**Asked by the owner:** „לפני שהוא מתחיל 1.9.4 … תעשה בדיקה ותראה שכל הפרטים תקינים ונכונים“.
**Done by:** the architect, with three fresh-context reviewers reading `main` after the 1.9.3 merge (code, docs, and the plan against the code).
**Scope:** the 1.9.3 close-out, and every 014 document (spec, plan, ux-flows, copy, tasks, qa-flows, mockups prose) against the real 1.9.3 code.
**Verdict:** 1.9.3 closed cleanly. The 014 plan had **47 mismatches** with the code: wrong names, missing items, rules that already exist, and one format the QA script cannot read. **All 47 are fixed in the docs** (this commit). The build can start at T660. Three new assumptions (#6–#8) go into the end-of-build question round.

---

## A. 1.9.3 close-out
| Item | State |
|---|---|
| 013 merged to `main`; questions #1–#21 in `ops/questions.md` | All answered (a) by the owner on 2026-12-07; #21 now points at 014 FR-V50 / T683 |
| Schema 6, backup format 4, `ALGORITHM_VERSION` 1 | Unchanged; 014 keeps them (SC-V7) |
| `ops/qa/bugs.md` BUG-089 („צלם לאחר כך“ chip in Add) | Its status still says "deferred to 1.9.2", but 1.9.2 shipped D11-10. T660 checks the code and closes or reopens it |
| Release tags | There is no `v*` tag on origin. The public release (Actions › release, D-92) is the owner's button; 014 does not depend on it |
| Device passes `ops/manual-tests.md` › "QA pass 1.9.3" | Owner steps; they do not block 014 |
| Items the 1.9.3 reviews marked "later" | Stay in their logs; none touches a file 014 rebuilds without a 014 task covering it |

## B. The plan against the code (fixed)
Each row: what the 014 docs said, what the 1.9.3 code has, and the fix. Line numbers are approximate ("~") and the builder re-checks them in T660.

### The frame and Today
| # | The docs said | The code has | Fixed in |
|---|---|---|---|
| P-01 | The FAB exists on the tabs; restyle it | The FAB is drawn only by Food (`FoodSelection.kt` `CaptureFab`, `rememberDayCapture`), hidden on a day ahead, a closed day and in selection mode; `T612NavigationTest` D01 asserts no FAB on Today | FR-V11, plan §2, T664: it moves into the scaffold with its day context and hide rules; D01 changes on purpose (D-109) |
| P-02 | The „+“ sheet with Add food first | `captureActions` order: Snap in Claude/Paste, Add food, Barcode, Manual, Craving, Drinks, Weight, Workout | FR-V11, ux §0, D-109 text |
| P-03 | Today's keys: backup, sleep, what_moved, header, hero… | Header first (unkeyed), then `backup`, `sleep_line`, CoachMark 0, `what_moved`, `safety_card`, `hero`, CoachMark 1, … | FR-V20 table, plan §4.2, ux §1, F78 G2 |
| P-04 | Two hero variants | `TodayLayoutPolicy.Hero {RING, FASTING, CALM}`; FASTING draws `FastingSplitHero` or `FastingCard` | FR-V20, plan §4.2 |
| P-05 | The ring opens Food | Ring tap → Progress › target (`SharedKeys.RING`); long-press → `DayTimelineSheet`; `CalcLink` under the hero | FR-V20/V22: tap → the Calories full view „איך נקבע היעד“, long-press and CalcLink kept |
| P-06 | Header: bubble, greeting, date, week chip | Today's header also has ‹ ›, 📅 and the avatar menu (life mode, Claude, deleted, My foods) and the rings legend | FR-V12: ‹ › in the subtitle, 📅, ⋮; the week chip moves into the hero (assumption #7) |
| P-07 | SC-H3 selectors not named | `F65HomeBudgetTest` drives „Opens Food“, „Add food“, „Breakfast 520“ and the water pill „+330“ | FR-V20, plan §4.2, F78 G6 |
| P-08 | Water tile action „+250“ | The 1.9.3 pill is the last drink again („+330“, J16) | FR-V20, T667, ux §1, copy `tile_water_again` |
| P-09 | `nav` hides nowhere; the 120 dp cap | The add flow (`AddFoodDest`) has no nav in 1.9.3 | FR-V10: absent in the add flow; the cap counts the pill + a one-line change bar |
| P-10 | `ScreenHeader` is new | 1.9.3 has `AreaScaffold`, `BubbleTitle`, `LocalBubbleFrameObserver` | FR-V12, plan §2: built on them |
| P-11 | Bands 04:00–10:59 … | The logical day starts at `dayStartHour` (default 4, editable) | FR-V13, plan §3.5/§5, F78 E5 |
| P-12 | Greeting bands 4/11/17/21 | `Greeting.forHour` (`core/today/TodayHeader.kt`) uses 5/12/17/22 (DR-32) | Greeting unchanged; only the bubble follows the bands |
| P-13 | A COMPANION bubble kind | No such `BubbleKind` | Companion map: Today FOOD, Food FOOD, Progress PROGRESS, More SETTINGS; areas their own kind |
| P-14 | Header bubble on Food / Weight / Progress, MEDIUM empty Food | 013 #7 / A-3 say no bubble there; `T645BubblePlacementTest` rows 10, 14, 16, 19 assert it | FR-V12/V41: D-104 supersedes from 1.9.4, rows amended in T665; Food's `empty_bubble` → LARGE (assumption #6) |

### Areas, More and Add
| # | The docs said | The code has | Fixed in |
|---|---|---|---|
| P-15 | Water amounts +150/+250/+500 | His own cups (`DrinkCups.visible`), `CupsEditor`, „שוב“, „אחר“, remove-last (`DrinksCard`) | FR-V23, T676, ux §6, F82 G1 |
| P-16 | `WaterGoal` setting | `ProfileEntity.waterGoalMl` (default 2500) | plan §3.1, F82 G1 |
| P-17 | The weigh-in becomes typed-first | `WeightDialog` (`ui/components`) is already typed | FR-V23, T676: restyle, ± added |
| P-18 | Outlier = 2 kg | The rule is `> OUTLIER_KG` | ux §7, F82 E1 |
| P-19 | `GoalMode.LOSS`, start = onboarding start weight, 0–100 | `Mode {LOSS, MAINTENANCE}` in `TargetCalculator.kt`; no start weight is stored | `GoalProgress`: `Mode.LOSS`, start = the first weigh-in, clamped 0–1 |
| P-20 | New `WalkSuggestion` | `core/habits/Walking.kt` `WalkMinutes.BRISK_STEPS` = 100 | Reuse: `WalkMinutes.forRemaining` |
| P-21 | New `BackupFreshness` (48 h, never = stale) | `BackupAge.stale` (24 h, never = not stale) and Today's `backupBroken` | Reuse; More and Today share one rule (FR-V24, F83 B2) |
| P-22 | `FastWeek` DONE / OPEN / NONE | The spec's pills are full, shorter, today | FULL / SHORT / ACTIVE / NONE everywhere |
| P-23 | `SettingsRoute(FASTING)` | No fasting section; More › צום goes to `SettingsSection.MY_DAY` | FR-V23, plan §4, T691, ux §9 |
| P-24 | Add: three way tiles (צלם, ברקוד, Claude) | Barcode is the scan icon in the search field (012 FR-W61); Add is the `AddFoodDest` route | FR-V31: two tiles + the scan icon; a route drawn as a sheet |
| P-25 | The tray changes to „סיום“ | Already `tray_done` „סיום“, with a last-change line, „בטל“ and „סרוק עוד“ | FR-V31, T674: kept |

### Charts
| # | The docs said | The code has | Fixed in |
|---|---|---|---|
| P-26 | `enum DayKind` | `core/day/DayKind` already exists (NONE, OPEN, COMPLETE, PARTIAL, FASTED) | `ChartDayKind` |
| P-27 | `DayState.FASTED` / "any live entry" | `DayStateKind {COMPLETE, PARTIAL, FASTED}`; D-73's rule is `LoggedDay.isLogged` | plan §3.1 `DayInput` |
| P-28 | Per-day target from `GoalCheck` | `GoalCheck` holds BMI/goal checks; the day's target is `DayTarget.kcal` | plan §3.1, F81 E2 |
| P-29 | Vico `Interaction.Pointer` | Vico 3.3.1 has no such type | `CartesianMarkerController.rememberShowOnPress(consumeMoveEvents = true)` + `rememberVicoScrollState(scrollEnabled = false)` |
| P-30 | "The existing day route" for table rows | `FoodRoute` and `WaterDest` are `data object`s; a day is opened with `SelectedDay.jumpTo` | plan §3.4, F81 G4 |
| P-31 | The full view slides in "with `KalilNavTransitions`" | `KalilNavTransitions` is fade-through only; no card → area shared element exists | plan §3.4, T683: one new slide pair; the shared element is new work |
| P-32 | Line refs `:312`, `:315`, `:460`, `:416`, `:70`, `:886` | Now ~:332, ~:335, ~:483, ~:417, ~:94, ~:927/935 | plan, re-checked again in T660 |

### Foundations
| # | The docs said | The code has | Fixed in |
|---|---|---|---|
| P-33 | Food text tone `#A85B17` | It measures 4.2:1 on the food container (< 4.5) | New text tones food `#9A5214`, water `#1A63AD`, weight `#1A6E51`, fasting `#4354C4` (movement `#B8323F` kept), all ≥ 4.6:1 on cream and container |
| P-34 | White text on the accent buttons | White on the food (4.41) and movement (4.20) accents is below 4.5:1 | New `button` / `onButton` roles: the text tone as fill under white in light; ink on the accent in dark (≥ 4.8:1) |
| P-35 | Notifications read `KalilDataColors` | Notifications read `res/values/colors.xml` (`data_fasting`, `data_water`, `data_claude`) | T661: update the XML + a test that it equals the accents |
| P-36 | The type roles map onto M3 | `KalilTheme.type` does not exist; `labelSmall` is 11 | New `KalilTheme.type`; `labelSmall` → 12 |
| P-37 | A new `dataSpatial` spring | `KalilMotion.value()` is damping 1.0, stiffness 380 | Reuse it |
| P-38 | "One reduce-motion gate" (new) | `rememberReduceMotion()` already combines the setting and the system scale | Reuse it |
| P-39 | The save moment plays CONFIRM | `ConfirmMorphButton` already plays CONFIRM | One CONFIRM per save (T663, F80 G3) |
| P-40 | The chart scrub ticks with `SEGMENT_TICK` | `SEGMENT_TICK` is the stepper tick (`HomeCards.kt`); the 1.9.3 chart scrub already uses `SEGMENT_FREQUENT_TICK` (`ProgressScreen.kt` ~:462, design-system Part A §D) | `SEGMENT_FREQUENT_TICK` for the scrub in every doc |
| P-41 | Two new benchmarks | `scrollToday` exists | Add only a Food scroll |
| P-42 | What's new lines in `:core release/WhatsNew.kt` | The rule is in `:core`; the lines are `whats_new_version` + the `whats_new_items` string-array, shown by `ui/settings/WhatsNew.kt` | T686, copy §What's new |

## C. Copy and document consistency (fixed)
| # | Finding | Fix |
|---|---|---|
| P-43 | copy.md invented keys that exist under other names: `greet_*` (= `greeting_*`), `week_chip` (= `consistency_this_week`), `nav_claude_unread` (= `nav_more_unread_cd`), `pending_details` (= `badge_pending`), `day_prev/next`, `coach_tip_2` (CoachMark 2 has no such key; `coach_1…3` belong to „מה זז“); the new `backup_never` clashed with an existing key | Reuse list in copy §Rules; `coach_fab` new; `backup_row_age` / `backup_row_never` |
| P-44 | Hebrew plurals had no "two" form (days, weeks, months, minutes, fasts, backup age); `meal_more_items` did not match the ux „עוד 8“; the readouts said „השבוע“ for a rolling 7 days; `close_rest` / `close_goodnight` had no screen | „יומיים / שבועיים / חודשיים / שתי דקות“ forms; „עוד N“; „7 הימים האחרונים“ … „12 החודשים האחרונים“; the two strings dropped |
| P-45 | „הכול“ vs the app's „הכל“ (`close_day_all_logged` is „הכל רשום“) | New strings use „הכל“; the six old „הכול“ are aligned in T682 |
| P-46 | qa-flows could not be read by `qa_coverage.py` (headings `## F77:` instead of `## F77 — `; `F1` is not a shape letter); many table cells had no case; F82 said "watch + manual → one row", against 012 #18 (typed first → one row; watch first → two rows) | Rewritten: every cell has a bullet, U for first-time, both 012 #18 orders, plus cases for the FAB day context and hide rules, a non-default day start and close-day time, contrast, the function table, More, haptics and the walk |
| P-47 | 011 promised a three-step „הראה לי“ walk (FR-H73, drift D12-01); 1.9.0 built tips only, and 014 had no task for it | New FR-V51, SC-V9, plan §5.1, T692, copy §walk, ux §15, F78 U1–U2 (assumption #8) |

**The mockups' prose** (`mockups.html`, the text beside each phone) still shows the earlier wording in about 25 places (the „+250“ water tile, three Add ways, a 48 h backup row, „הכול“, the greeting bands, the FAB "on tabs" without its day rules, and others). The pictures stay binding for look and motion; **the spec wins on every point where the prose differs** (spec §E). The mockups are not re-published, to keep the approved v4 as the owner saw it.

## D. Also updated
- `docs/design-system.md` v2.8: §R roles and tones, FAB and header rules, Today's order, the walk; §Q sizes for 1.9.4.
- `docs/decisions.md`: D-103 roles, D-104 supersedes 013 #7 / A-3, D-108 text tones, D-109 the real sheet order and the day context.
- `CLAUDE.md`, `docs/roadmap.md` (T660–T692, SC-V1…V9), `ops/redesign-prompt.md` (reads this file first; reuse list).

## E. New assumptions for the end-of-build round (logged by T660)
6. The header bubble on Food, Weight and Progress (D-104) replaces 013 #7 — recommended: yes, with the 24 dp gaps.
7. Today's header keeps ‹ ›, 📅 and ⋮ — recommended: yes (nothing moves to More).
8. The „הראה לי“ walk is offered once to everyone from What's new 1.9.4 — recommended: yes.
