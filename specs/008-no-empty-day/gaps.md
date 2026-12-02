# 008 — Gaps: why a day stays empty in 1.6.0 (audit, 2026-12-02)

Owner, 2026-12-02: "הבעיה שלי זה להזין או לעקוב… היום אכלתי כבר ו[לא רשמתי]… יש לי קצת בעיות התמדה". The evidence
([research.md](./research.md) §1) says the number of days with *any* entry, steady week to week, predicts loss; detail
does not. This audit checks what 1.6.0 does when he eats and doesn't log. Every item has file:line evidence (paths
under `android/`; `core/…` = `core/src/main/kotlin/app/kalil/core/…`, `app/…` = `app/src/main/kotlin/app/kalil/…`).

## Inventory: what already exists and is reused

| # | Thing | Evidence | 008 use |
|---|---|---|---|
| X1 | A per-day status row, unique per day, in Room and in backups: `day_status(logicalDay unique, markedComplete)` | `app/data/entity/BodyEntities.kt:173-182`; `backup/BackupData.kt:47`; merged on the natural key `logicalDay`: `backup/BackupSerializer.kt:297-308` | The day's state lives here (D-72) |
| X2 | The "I logged everything" switch writes it | `ui/today/TodayScreen.kt:931` (DayFooter), `:2115-2141`; `ui/today/TodayViewModel.kt:917-920`; `data/repo/BodyRepositories.kt:175-183` | Merged into „לסגור את היום“ (P11) |
| X3 | The adaptive target uses "complete" days only: marked, or ≥ 2 counted meals and ≥ 60 % of target | `core/target/AdaptiveTdee.kt:96-97`, `:104-105`; days with nothing logged are skipped (`target/WeeklyTarget.kt:159-172`) | Extended with PARTIAL / FASTED / pending (FR-E40…E43) |
| X4 | Meal photos: `food_entry.photoPath`, `PhotoStore` (≤ 300 KB JPEG, `files/photos/yyyy/MM/`), photos mirrored to the folder backup (default on) | `app/food/PhotoStore.kt:22-48`; `data/settings/SettingsStore.kt:117,171`; `backup/BackupService.kt:181` | Snap now stores here (owner Q-2) |
| X5 | Entry states and the badge: PENDING → „ממתין לניתוח“, FAILED → „להזנה ידנית“; only NONE/CONFIRMED count | `core/model/Enums.kt:11`; `ui/today/TodayViewModel.kt:1008-1012`; `data/repo/FoodRepository.kt:91` (`counts`) | The pending photo (FR-E20…) |
| X6 | The photo review screen with „שלח ל-Claude“ for a photo that needs details (C-10) | `ui/add/ReviewProposalScreen.kt:206-219`; `claude/ClaudeMeals.kt:86-96` | Reused per pending photo |
| X7 | Usual-now per slot and moment; "כמו אתמול" per slot | `core/food/search/UsualNow.kt:62-63,108-131`; `data/repo/FoodRepository.kt:274` (`yesterdayMeal`) | „כמו בדרך כלל“ (FR-E07) |
| X8 | Meal reminders: one per meal window, 45 min after it ends, shown only if the meal is unlogged; three actions; Undo answer | `core/reminders/ReminderRules.kt:48,60-65,128-131`; `core/reminders/SmartReminders.kt:134-147`; `notify/ReminderScheduler.kt:298-313` (`answerMeal`) | The evening one is absorbed by close-day (D-74) |
| X9 | One notification gate (quiet hours, life modes, snooze) and one alarm coordinator | `core/notify/NotificationGate.kt:59-110`; `core/notify/AlarmPlan.kt:20-41` | New kind/channel `CLOSE_DAY` |
| X10 | Earlier days can be opened and logged to (‹ day ›, calendar) | `ui/today/TodayScreen.kt:1105-1150`; `LogRequest.day` `data/repo/FoodRepository.kt:111` | „אתמול עדיין פתוח“ (FR-E50) |
| X11 | Additive migration pattern with a column list | `data/KalilDatabaseFactory.kt:27-63` (`MIGRATION_2_3`, `V3_COLUMNS`); `KalilDatabase.kt:114` (VERSION 3) | `MIGRATION_3_4` (T541) |
| X12 | Backup format converters | `backup/BackupSerializer.kt:374-400` (`FormatConverters`, CURRENT 2 at :376); fixtures `app/src/test/resources/fixtures/backup-v1.json`, `backup-v2.json` | Format 3 (T541) |

## Gaps

| ID | Gap | Evidence | Cost to the owner |
|---|---|---|---|
| N-1 | **Nothing asks him to close the day.** The only evening prompt is the dinner reminder (window 19:00–20:30 → 21:15), and only for dinner. A forgotten lunch is never asked about again. | `core/habits/DefaultSchedule.kt:12-17`; `core/reminders/ReminderRules.kt:128-131` | The day he "already ate and didn't log" stays a hole; the research's #1 lever (if-then evening check) is missing |
| N-2 | **No honest answer for "I don't know exactly".** Logging needs a food, a number, or Claude. „בערך“ doesn't exist; quick calories needs him to invent a number. | `ui/add/AddFoodScreen.kt` quick row (007 FR-M07); no estimate source in `core/model/Enums.kt:9` | He skips the meal instead (Patel 2022: simplified logging = 97 % vs 49 % of days) |
| N-3 | **No way to say „לא אכלתי“.** A skipped meal looks exactly like a forgotten one: the meal stays "לא נרשם" and the reminder fires. | `core/reminders/ReminderRules.kt:62` (`slot !in loggedSlots`); `ui/components/MealSlotSection.kt:27-29` | False reminders; the day can't be "complete" honestly |
| N-4 | **Partial and fasted days can't be told apart from complete ones.** `markedComplete` is a Boolean; a day with 2 meals and 60 % of target counts automatically even if dinner was never logged. A real fasted day with 0 entries counts only if he flips the switch. | `core/target/AdaptiveTdee.kt:96-97`; `target/WeeklyTarget.kt:163-167` | The adaptive target learns from under-reported days → target drifts down (R08) |
| N-5 | **A "pending" photo cannot exist in 1.6.0.** Every start and every restore turns PENDING into FAILED ("enter manually"), so a photo kept for later would flip state at the next launch. The review screen shows PENDING as an endless "waiting for analysis" spinner. | `claude/RecognitionRetired.kt:26-36`; `backup/RestoreService.kt:466-476`; `core/food/AiStatusTransitions.kt:33`; `ui/add/ReviewProposalViewModel.kt:124-129`; badge text „ממתין לניתוח“ `res/values-iw/strings.xml:54` | The research's claim "snap later needs no change" is **wrong**: the sweep and the review must change (FR-E22, T543) |
| N-6 | **No in-app "photo now, details later".** Every photo route goes to Claude now (Snap, FAB long-press, the meal row link); the in-app camera exists only inside the OFF-by-default handoff experiment. | `ui/today/TodayScreen.kt:981` (long-press → Claude, D-52); `:1801` (meal row → Claude); `ui/claudemeal/SnapHandoff.kt:327-333` (D-64) | When he can't stop to talk to Claude, nothing is recorded |
| N-7 | **Pending photos have no batch finish.** Each one opens its own review; „שלח ל-Claude“ sends one photo with no text, and an import never completes the photo entry — it adds a second meal. | `ui/add/ReviewProposalScreen.kt:211-217`; `claude/ClaudeMeals.kt:91-95` (`text = null`); contract "last block wins" `specs/001-mvp-core/contracts/claude-meal-share.md:43` | Duplicates or abandoned photos |
| N-8 | **A photo that waits could be deleted by retention.** The folder-backup photo retention removes phone copies older than keep-days (when set) regardless of the entry's state. | `backup/BackupService.kt:309-321` | The only record of a meal disappears from the phone |
| N-9 | **Yesterday is invisible in the morning.** Today opens on today; nothing says yesterday's dinner is missing. | `ui/today/TodayViewModel.kt:545-559` (only the viewed day) | The best moment to backfill (memory still fresh) passes |
| N-10 | **The streak is fragile and counts the wrong thing.** Two missed days reset it to 0; it counts only *counted* entries, so a day with a pending photo or a skipped meal doesn't count; the info sheet says "start it over". | `core/today/TodayHeader.kt:25-56`; `data/dao/Daos.kt:157-162` (`aiStatus IN ('NONE','CONFIRMED')`); `res/values/strings.xml:48` | "What the hell" effect after a reset (research §1) |
| N-11 | **Three different "logged day" rules.** Streak = counted entry; weekly summary / story = counted entry (`CoachDay.logged`); History = any entry incl. pending. | `data/dao/Daos.kt:157-162`; `coach/CoachContextLoader.kt:104`; `core/history/DayHistory.kt:30-35` | The same week reads 4 days in one place and 5 in another (P11: one job, one rule) |
| N-12 | **Days logged per week is buried** in the weekly summary card on Progress › Insights, once a week. | `ui/progress/WeeklySummaryCard.kt:45`; `ui/progress/ProgressScreen.kt:239` | The measure that predicts success is not where he looks every day |
| N-13 | **No kind word after a lapse.** After a missed or heavy day Today looks the same; the only reaction is the streak disappearing. | `ui/today/TodayScreen.kt:1152-1163` (chip hidden at 0) | Constitution IV: "a missed day is data, not failure" is not said anywhere |
| N-14 | **Evening notifications would pile up.** Dinner reminder 21:15 (default windows), the weekly summary notice Sunday 21:00–22:00, Claude's daily SUMMARY 22:00 (if the companion is on). A naive 21:00 close-day adds a fourth. | `core/reminders/ReminderRules.kt:128-131`; `coach/WeeklySummary.kt:145-146`; `core/messages/DailySummaryTime.kt:10-29` (D-38) | Notification fatigue (R09) |
| N-15 | **The Claude export can't tell a fasted or partial day** — `complete` is the TDEE rule only; skipped meals and pending photos per day are not exported (only today's `photosAwaitingManualEntry`). | `sync/DataRepoExporter.kt:362-365`, `:514`; `contracts/data-repo-layout.md:86-87` | Claude's hourly review nags about meals he skipped |

## N → FR map
N-1 → FR-E01…E12 · N-2 → FR-E30…E36 · N-3 → FR-E08, FR-E12 · N-4 → FR-E40…E44 · N-5 → FR-E22 · N-6 → FR-E20, FR-E21 ·
N-7 → FR-E24…E28 · N-8 → FR-E23 · N-9 → FR-E50…E52 · N-10 → FR-E60…E63 · N-11 → FR-E60 · N-12 → FR-E62 ·
N-13 → FR-E70…E72 · N-14 → FR-E10, FR-E11 · N-15 → FR-E45.
