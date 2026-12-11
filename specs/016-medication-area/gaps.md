# Gaps: why the 1.9.6 medication area feels half-working (016)

Every line was checked against `main` @ 1b2624e (the 1.9.6 tree) by the architect on 2026-12-10, using [code-facts.md](./code-facts.md). T720 re-checks each one and marks it "re-checked T720". **Re-checked T720 (2026-12-10):** `main` @ 1b2624e = the tree above for `android/` (no change since 61a527f); every row holds.

| # | Gap | Cause (file:line) | Fix |
|---|---|---|---|
| G-1 | No control to mark this week's dose in the area | `MedicationScreen.kt` `DoseHistory` (used :141) shows „רשום מנה שלקחתי“ only while history is empty; the row ⋮ is `logExtra` (`MedicationRepository.kt` :474), which never answers a due | The hero and bottom pill (FR-MA13, MA20, MA43) |
| G-2 | An early dose can't be answered | `DoseSchedule.ANSWER_AHEAD_MIN = 12*60` (:70), used in `state` (:163) and `unmarkedUntil` (:200) | `MedWeek.markTarget` (FR-MA40) |
| G-3 | A late dose can only be dated due / yesterday / today | `MedCard.takenChoices` (:97) | Chips plus a date/time picker of 6 days (FR-MA41) |
| G-4 | Every notification opens the app wherever it was | `MedAlarmPlanner.openToday()` (:309-316): a plain `MainActivity` intent | `openArea(target)` + `ACTION_OPEN_MED` (plan §5.4) |
| G-5 | Two homes: Today's card and „הכן סיכום“ open Settings | `TodayScreen.kt:258-262` → `SettingsSection.MEDICATION`; `openSummary()` (:318-330) | One home, `MedDest` (FR-MA04) |
| G-6 | „סיום טיפול“ is a primary button with no confirmation | `MedicationScreen.kt` medication card actions | ⋮ / Tools with a confirmation and undo (FR-MA97) |
| G-7 | 14 sections at one level | `MedicationScreen.kt` :99 (RemindersOffCard … footer); the area wraps it in one item (`AreaScreens.kt:753-765`) | The fixed order of FR-MA11; the rest in Tools |
| G-8 | The dot strip has no dates, legend or axis | `SideEffects.kt` :160-211 `SymptomDots` | A dated table in Tools (FR-MA94 item 3) |
| G-9 | The area drops every undo token | `AreaScreens.kt` :761 `onMessage = { text, _ -> … }` | The area change bar (FR-MA14) |
| G-10 | Instructions cut at 120 characters without a word | `INSTRUCTIONS_MAX = 120` (`MedicationRepository.kt` :817); `take()` at :366 and `MedicationForm.kt:111` | 1,000 with a visible counter; no silent cut (FR-MA103) |
| G-11 | The same silent cut on name, dose and notes | Repo :359/:364/:539; `MedicationForm.kt:91/100`, `MedicationScreen.kt:457`, `MedTasksSection.kt:208`, `SideEffects.kt:126` | The same (FR-MA103) |
| G-12 | The task reminder prints a raw ISO date | `MedAlarmPlanner.kt` :270-274 (`med_task_on` = `%1$s · %2$s`) | Date in words (FR-MA59) |
| G-13 | Tasks can't be edited or deleted | `MedTasksSection.kt` | Edit and delete in Tools (FR-MA94 item 5) |
| G-14 | No evening-before reminder; „אחר כך“ snoozes 30 min up to 3× | `MedAlarmPlanner` `LATER_MIN` / `MAX_LATER` (:349-350); `postDose` :234-259; there is no evening kind | EVE kind; „אחר כך“ = silence until the follow-up (FR-MA51, MA55) |
| G-15 | No „לא לקחתי“ in the notification | `postDose` actions: taken / later / not-now | Three actions (FR-MA52, MA54) |
| G-16 | Medication edits aren't journaled | `JournalTables.MED` (:49) = dose, side effect, task only; `saveMedication` (:297) and `endMedication` (:374) write directly | `medication` + `med_hunger` journaled (FR-MA122) |
| G-17 | Today shows medication (card, hero extras, close-day line) | `TodayScreen.kt:258-262, 285, 411, 657, 806-808`; `TodayHero.kt:128-140` | Removed; the content moves into the area (FR-MA01, MA89, MA90) |
| G-18 | The walking bar sits in the medication area | `MedicationScreen.kt:143` `WALKING_IN_MODULE` | Removed from the module; walking stays in Movement (014) |
| G-19 | No medication area colour | `KalilAreaColors` (:28-34) has 5 areas; the More tile is neutral (`MoreScreen.kt:212-237`) | Berry `AreaRoles` (FR-MA110) |
| G-20 | A weekday or time change is recorded but never shown | `ScheduleTimeline` | History shows a line at the change („מ-17.12: שני 09:00“) |
| G-21 | No way to see whether it works | — | The level and weight-by-dose charts (FR-MA70…MA80) |
| G-22 | No dose amount as a number; no ingredient | `MedicationEntity.doseText` only (`MedEntities.kt:58-80`, "never parsed" :54) | Optional `doseMg` + `ingredient` (FR-MA102, MA104; D-120) |
