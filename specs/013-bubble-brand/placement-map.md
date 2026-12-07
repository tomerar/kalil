# FR-B05 placement map + `setSmallIcon` list (013, T640 STEP 0)

**Made:** 2026-12-06 by T640 from the code at `main` 0ab3219 (= the 1.9.2 tree). **Binding** for T644/T645 together with
`tasks.md` › Amendments (A-3, A-4, A-13, A-16…A-22, A-27, A-36). Paths are under `android/app/src/main/kotlin/app/kalil/`.

**Rules used for every row** (P16, D-100, SC-B3): a placement replaces an icon or fills an empty place; never a new
screen, message or step. Never in the same row as, or within 48 dp of, a calorie, weight, protein or BMI number (steps,
ml, minutes and clock times are not banned numbers). Never on a medication screen, sheet or notification, nor on
health (safety-check) screens. One bubble per screen: when an empty-state bubble shows, the header bubble hides
(A-3). The only multi-bubble exception is About › „על המותג“ (A-22). Kinds not placed are not exported (A-29).

Legend — **Today:** what the place shows in 1.9.2. **1.9.3:** kind · size, or **none** + the reason.

## 1. Screens

| # | Screen / place (code) | Today (1.9.2) | 1.9.3 | Why |
|---|---|---|---|---|
| 1 | System splash (API 31+ via `res/values-v31/themes.xml`, new; API 29–30 `windowBackground`) | platform default: launcher icon on `kalil_window_background` | adaptive icon (bubble) on ink `#0F3B30` | FR-B03, A-14 |
| 2 | Cold-start blink overlay (`ui/KalilApp.kt`, new; *as built `ui/ColdStartBlink.kt` via `MainActivity`, API 31+ only — R-7*) | — | WELCOME blink, ≤ 500 ms, launcher cold start only, not in onboarding, none under reduce-motion | FR-B03, A-14 |
| 3 | Onboarding › Welcome (`ui/onboarding/RestoreScreen.kt:105`, `OnboardingStep.WELCOME`) | title + body text, no image | **WELCOME · LARGE** + wordmark + tagline | FR-B05, FR-B07, A-4 |
| 4 | Onboarding › Backup folder (`onboarding/BackupFolderScreen.kt:142`) | text + folder buttons | none | not in the three onboarding kinds; keep the step short (A-4) |
| 5 | Onboarding › Profile + Goal (`onboarding/SetupScreen.kt:112` ProfileStep, `:169` GoalStep) | height/weight/birth-year fields; goal, pace, target preview kcal, BMI ask | none | weight, kcal and BMI numbers (A-4) |
| 6 | Onboarding › Safety check (new, after the profile save) | — | none | health screen (A-36) |
| 7 | Onboarding › Your day (`onboarding/DaySetupStep.kt:343`) | wake time, meal windows | **MORNING · LARGE** | clock times only (A-4) |
| 8 | Onboarding › Reminders (`onboarding/BatteryStep.kt:205`) | permission card | none | not in the three onboarding kinds (A-4) |
| 9 | Onboarding › Photo, last step (`ui/claudemeal` `ClaudeFoodStep`, `KalilApp.kt:836-845`) | Claude setup text | **NICE_JOB · LARGE** | FR-B05 "NICE_JOB on the last step" |
| 10 | Today / home (`ui/today/TodayScreen.kt`) | hero ring (kcal, protein), area cards, next-step card | none, except row 11 | home cards summarize numbers (P16) |
| 11 | Today › CALM hero in Sick / Break (`TodayScreen.kt:1381-1389`, `SpotlightTile` icon `SelfImprovement`) | icon tile, no numbers (targets hidden) | **SICK_DAY / BREAK · MEDIUM** replaces the icon; hidden while the medication card shows or a number is within 48 dp; Travel: none (normal hero) | A-21 |
| 12 | Today › existing-user safety card (new) | — | none | health (A-36) |
| 13 | Today › Celebration overlay (`ui/components/Celebration.kt:35`, from `TodayScreen.kt:348`) | particles + one line over the hero | none | drawn over kcal; NEW_LOW is a weight event (A-13) |
| 14 | Food tab (`ui/food/FoodDayScreen.kt:270-271`) | top bar, `DayHeader` „היום · 1,030 קק״ל“ 12 dp below, meals, `DayTotals` | header: none | kcal in `DayHeader` within 12 dp (A-3) |
| 15 | Water area (`ui/areas/AreaScreens.kt:106`, `AreaScaffold` :67) | top bar title, `DayHeader(withKcal = false)`, drinks card (ml) | **WATER · SMALL** on the title row, title's start side | ml is not a banned number |
| 16 | Weight area (`areas/AreaScreens.kt:157-178`) | top bar, trend chart (kg) 8 dp below, „שקילה“, weigh-in rows (kg) | header: none | kg chart and rows (A-3) |
| 17 | Movement area (`areas/AreaScreens.kt:233`) | top bar, steps week, workouts card | **MOVEMENT · SMALL** header | steps/minutes are not banned numbers |
| 18 | Medication area (`areas/AreaScreens.kt:283`, `MedDest`) | dose card, side effects, tasks | none | medication route (P13) |
| 19 | Progress (`ui/progress/ProgressScreen.kt`, tabs weight / insights / workouts / targets) | charts, summaries, target history (kcal, kg) | header: none | numbers under the title (A-3) |
| 20 | More (`ui/more/MoreScreen.kt:113`) | list with icons | none | a list of rows; About is a row here |
| 21 | About › „מה זה קליל“ (new `ui/about/AboutScreen.kt`, `AboutDest`) | today: `AlertDialog` with `AboutSection()` (`MoreScreen.kt:150-160`) | **WELCOME · LARGE** + wordmark + tagline; ends with the existing `AboutSection()` content (version, What's new, crash share, credits, diagnostics) | FR-I01, A-6 |
| 22 | About › „איך קליל מחשב“ | — | none | the user's numbers |
| 23 | About › „על המותג“ | — | static row of the 8 moods (WELCOME, MORNING, NICE_JOB, NUDGE, OOPS, CLOSED, GLOW, SLEEPY), decorative, no float | the one exception (A-22) |
| 24 | Settings hub (`ui/settings/SettingsScreen.kt:220`) | rows with current values (goal kg …) | none | values in rows |
| 25 | Settings › „גיבוי“ (`SettingsPlace.BACKUP`, `SettingsScreen.kt:415`) | backup folder, restore, safety copies | **BACKUP · SMALL** on the place title | no banned numbers |
| 26 | Settings › „היעד שלי“ (`SettingsPlace.GOAL`, `:382-395`, `SetupRoute` editing) | the two setup steps | none (+ two text buttons: „איך זה מחושב?“, „בדיקת בטיחות“) | weight/kcal (A-15) |
| 27 | Settings › „היום שלי“ (`SettingsPlace.MY_DAY`; More › „צום“ lands here, `KalilApp.kt:879-886`) | day setup + fasting | **FASTING · SMALL** on the place title | clock times only (A-20) |
| 28 | Settings › „אימונים“ (`SettingsPlace.WORKOUTS`; holds Steps and Health / „בריאות ושעון“, `placeOf` :78-85) | step goal, HC switches | **WATCH · SMALL** on the place title | steps are not banned (A-20) |
| 29 | Settings › „תזכורות“, „צילום ו-AI“, „מראה“, „מתקדם“ | settings | none | not in FR-B05; „מתקדם“ holds the modules switch (P13) |
| 30 | Settings › medication place (`SettingsPlace.MEDICATION`, `ui/med/MedicationPlace.kt`) | module settings | none | medication route |
| 31 | Medication screen / visit summary (`ui/med/MedicationScreen.kt:99`, `med/VisitSummaryScreen.kt:206`) | doses, PDF | none | medication route; PDF never |
| 32 | Add food (`ui/add/AddFoodScreen.kt`) | search, results with kcal, tray | none | kcal; see empty state E12 |
| 33 | Barcode (`ui/add/BarcodeScreen.kt`) | camera | none | camera preview, product kcal |
| 34 | Manual entry / item editor / My food edit (`add/ManualEntryScreen.kt`, `components/ItemEditor.kt`, `library/MyFoodEditScreen.kt`) | kcal fields | none | kcal |
| 35 | Review proposal / Claude meal (`add/ReviewProposalScreen.kt`, `claudemeal/ClaudeMealScreen.kt:128`) | items with kcal | none | kcal; there is no "reading" state (A-18) |
| 36 | Claude meal problem screen (`claudemeal/ClaudeMealScreen.kt:336`) | error title + text + actions | **OOPS · MEDIUM** | an error, no numbers (A-18) |
| 37 | Claude feed (`ui/claude/ClaudeFeedScreen.kt:141`) | messages | none (see E1) | messages may hold numbers |
| 38 | My foods (`ui/library/MyFoodsScreen.kt`) | lists with kcal | none | kcal |
| 39 | Weekly Story (`ui/story/StoryScreen.kt:54`) | cards with numbers | none | numbers |
| 40 | Food › 📅 day list (`ui/diary/DiaryScreen.kt:76`, `food/HistorySheet.kt`) | calendar, day kcal | none | kcal |
| 41 | Recently deleted (`ui/deleted/RecentlyDeletedScreen.kt`) | rows with kcal | none | kcal |
| 42 | Changes sheet „שינויים“ (`ui/changes/ChangesSheet.kt:46`) | journal sentences (kcal, kg) | none (see E8) | numbers in sentences |
| 43 | Close-day sheet (`ui/closeday/CloseDaySheet.kt:209`) | title, summary, size chips „קלה · 320“, pending photos, footer | **CLOSED · MEDIUM** at the title's start, only in the all-logged state (no open-meal rows, no pending) | kcal chips otherwise (A-16) |
| 44 | Photo later / handoff sheet (`claudemeal/SnapHandoff.kt:77` `SnapSourceSheet`) | source rows | **PHOTO · MEDIUM** | no numbers |
| 45 | Handoff preview / worked dialogs (`SnapHandoff.kt:129`, `:219`) | photo, yes/no | none | one bubble already in the flow's sheet; dialogs stay plain |
| 46 | Craving sheet (`food/FoodHosts.kt:214` → `today/HabitCards.kt` `SnackSheet`) | title, „נשארו {kcal}“, snacks with kcal, wait timer | **CRAVING · MEDIUM** beside the countdown in the wait state only, hidden when kcal text is within 48 dp | kcal under the title (A-17) |
| 47 | Life-mode sheet (`ui/lifemode/LifeModeSheet.kt:56`) | mode list + effects text | none | the bubble lives in the CALM hero (row 11) |
| 48 | Corrupt-data screen (`ui/corrupt/CorruptDataScreen.kt:149`) | title, text, restore / share / start over | **SAFE · LARGE** (OOPS · LARGE for its error state) | 012 A-25, no numbers |
| 49 | Newer-data screen (`ui/NewerDataScreen.kt:35`) | text + share | **SAFE · LARGE** | no numbers |
| 50 | Sheets and dialogs with numbers (edit entry, weight dialog, workout dialog, weigh-ins sheet, status sheet, day-lock dialog, capture FAB sheet, save-clash, What's new dialog) | — | none | numbers or a plain question; What's new is a text dialog |
| 51 | Notifications | `ic_stat_kalil` vector | `ic_stat_kalil` (bubble glyph); medication → `ic_stat_plain`; large icon unchanged (none set, except the Claude meal photo) | FR-B02, A-27 |

## 2. Empty states

| # | Empty state (code) | Today (1.9.2) | 1.9.3 | Why |
|---|---|---|---|---|
| E1 | Claude feed empty (`claude/ClaudeFeedScreen.kt:293-294`, `EmptyState`) | title + body | **THINKING · LARGE** (*also on the not-connected feed, DS-4*) | replaces "Claude reads" (A-18) |
| E2 | Progress › weight tab, no weights (`progress/ProgressScreen.kt:203-204`) | `EmptyState` | **PROGRESS · LARGE** | no numbers while empty |
| E3 | Progress › insights, nothing yet (first week) (`ProgressScreen.kt:254`) | `EmptyState` (title only) | **PROGRESS · LARGE** | FR-B05 "Progress first week" |
| E4 | Progress › workouts empty (`ProgressScreen.kt:265`) | `EmptyState` | none | not in FR-B05 |
| E5 | Progress › targets empty (`ProgressScreen.kt:287`) | `EmptyState` | none | about calorie targets |
| E6 | Weight area, no weigh-ins (`areas/AreaScreens.kt:171` skips the chart) | only the „שקילה“ button | **WEIGHT · LARGE** above the button (*plus a title and body, DS-5*) | fills an empty place (A-3) |
| E7 | Food day with no entries (`food/FoodDayScreen.kt:284-307`) | meal sections with „+ הוסף“ | **FOOD · MEDIUM**, list item after the meals with 48 dp padding above and below | ≥ 48 dp from `DayHeader`/`DayTotals` kcal (A-3) |
| E8 | „שינויים“ empty (`changes/ChangesSheet.kt:112`) | one line | **SETTINGS · LARGE** | FR-B05 |
| E9 | Movement: no steps / no micro days / no workouts (`movement/MovementCharts.kt:68`, `:86`; `movement/WorkoutsCard.kt:85`) | hint lines | none (the Movement header already has its bubble) | one per screen; F72 Mixed |
| E10 | Water: no drinks (`today/WaterCard.kt:166`) | one line | none (header has WATER) | one per screen |
| E11 | Today: timeline empty, Food card empty, fast history empty (`TodayScreen.kt:1651`, `today/HomeCards.kt:184`, `today/FastingHero.kt:145`) | lines | none | home (P16) |
| E12 | Add food: no match / no favorites (`add/AddFoodScreen.kt:426`, `:499`) | one calm line | none | keyboard open, quick-kcal row and tray kcal, P10 (A-19) |
| E13 | My foods empty lists (`library/MyFoodsScreen.kt:191`, `:235`…) | `EmptyState` / lines | none | not in FR-B05 |
| E14 | Day list empty (`diary/DiaryScreen.kt:98-99`) | `EmptyState` | none | not in FR-B05 |
| E15 | Recently deleted empty (`deleted/RecentlyDeletedScreen.kt:85-86`) | `EmptyState` | none | not in FR-B05 |
| E16 | Medication empty / tasks empty (`med/MedicationPlace.kt:249`, `med/MedTasksSection.kt:91`) | `MedEmptyState` / line | none | medication |
| E17 | Diagnostics empty (`settings/Diagnostics.kt:121`) | line | none | a technical list |

**Totals:** 51 screen rows (incl. sheets, dialogs and notifications) and 17 empty-state rows. Bubbles placed: 19 screen
rows (2 splash/blink, 3 onboarding, 1 Today CALM hero, 5 headers, 1 About page + 1 brand row, OOPS on the import
problem, CLOSED, PHOTO, CRAVING, SAFE ×2) and 6 empty states (E1, E2, E3, E6, E7, E8). Kinds used: WELCOME, MORNING,
NICE_JOB, OOPS, CLOSED, SAFE, THINKING, FOOD, WATER, WEIGHT, MOVEMENT, PROGRESS, FASTING, PHOTO, BACKUP, WATCH, CRAVING,
SICK_DAY, BREAK (= SLEEPY art), SETTINGS, plus NUDGE, GLOW, SLEEPY on the brand row. Not exported: REMINDERS
(`companions/25.png`), the suitcase (`companions/30.png`), `moods/draft_05.png`, `moods/draft_07.png` (A-29).

## 3. Every `setSmallIcon` call (and the tile icon)

| # | File:line | Builder | Medication? | 1.9.3 icon |
|---|---|---|---|---|
| 1 | `notify/ReminderScheduler.kt:231` | `show` (meal / weigh-in / water reminders) | no | `ic_stat_kalil` |
| 2 | `notify/ReminderScheduler.kt:300` | `answerSnooze` | no | `ic_stat_kalil` |
| 3 | `notify/ReminderScheduler.kt:328` | `answerMeal` | no | `ic_stat_kalil` |
| 4 | `notify/ReminderScheduler.kt:488` | `answerWeighIn` | no | `ic_stat_kalil` |
| 5 | `notify/ReminderScheduler.kt:513` | `answerWater` | no | `ic_stat_kalil` |
| 6 | `notify/ReminderScheduler.kt:536` | `drinkNotSaved` | no | `ic_stat_kalil` |
| 7 | `notify/AlarmCoordinator.kt:476` | `build(HeldNotice)` — weekly target, weekly summary | no | `ic_stat_kalil` |
| 8 | `notify/MedActionReceiver.kt:277` | `builder` — dose/task answer | **yes** | **`ic_stat_plain`** |
| 9 | `notify/MedActionReceiver.kt:281` | its public version | **yes** | **`ic_stat_plain`** |
| 10 | `notify/CloseDayPlanner.kt:116` | `build` close-day note | no | `ic_stat_kalil` |
| 11 | `notify/CloseDayPlanner.kt:294` | `answer` | no | `ic_stat_kalil` |
| 12 | `notify/ClaudeNotifier.kt:203` | `post` Claude messages | no | `ic_stat_kalil` |
| 13 | `notify/ClaudeNotifier.kt:285` | `postReviewNeeded` | no | `ic_stat_kalil` |
| 14 | `notify/MedAlarmPlanner.kt:291` | `base` public version (dose reminder, medical task) | **yes** | **`ic_stat_plain`** |
| 15 | `notify/MedAlarmPlanner.kt:295` | `base` (dose reminder, medical task) | **yes** | **`ic_stat_plain`** |
| 16 | `movement/MovementAlarms.kt:304` | `builder` workout / nudge | no | `ic_stat_kalil` |
| 17 | `health/DailyChecksWorker.kt:106` | `post` daily checks | no | `ic_stat_kalil` |
| 18 | `habits/FastingAlarms.kt:149` | `answerLater` | no | `ic_stat_kalil` |
| 19 | `habits/FastingAlarms.kt:185` | `show` fasting reminders | no | `ic_stat_kalil` |
| 20 | `habits/FastingOngoing.kt:151` | ongoing fast (Live Update) | no | `ic_stat_kalil` |
| 21 | `habits/CravingTimer.kt:122` | craving timer done | no | `ic_stat_kalil` |
| — | `AndroidManifest.xml:183` | `WaterTileService` `android:icon` (quick-settings tile) | no | `@drawable/ic_stat_kalil` |

**Summary:** 21 `setSmallIcon` calls in 11 files + 1 manifest icon. Medication: 4 calls in 2 files (#8, #9, #14, #15;
two are lock-screen public versions) → `ic_stat_plain`. All the others keep the resource name `ic_stat_kalil` (the drawable
changes, the code does not). No widget glyph exists; no large icon is set except the Claude meal photo
(`ClaudeNotifier.kt:210`). F71 E2 asserts both the main and the public small icon of every medication builder.
