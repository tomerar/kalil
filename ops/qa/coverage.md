# QA Coverage (flow × shape)

Maintained by skill `kalil-qa`. Columns: G B M E I R · i18n · a11y. Cell = test name(s) / manual step / status.

| Flow | G | B | M | E | I | R | i18n | a11y |
|---|---|---|---|---|---|---|---|---|
| F01 | | | | | | | | |
| F02 | | | | | | | | |
| F03 | | | | | | | | |
| F04 | | | | | | | | |
| F05 | | | | | | | | |
| F06 | | | | | | | | |
| F07 | | | | | | | | |
| F08 | AdaptiveTdeeTest.steady weight…; WeeklyTargetTest.21 complete days… ✅ | AdaptiveTdeeTest.fewer than 10…; F08WeightFlowTest.F08_B2_* ; AdaptiveTdeeTest.no weigh-ins… ✅ | AdaptiveTdeeTest.goal reached…, regain…; WeeklyTargetTest.switching to maintenance…; ProgressViewModelTest ✅ | AdaptiveTdeeTest.change limited…, weekly limit never…; WeightTrendTest.missing days… ✅ | WeeklyTargetTest.little history… (late run, once per week) ✅ | BackupRoundTripTest.merge keeps one weekly target per week ✅ | progress_* screenshots en/he ✅ | chart content description; F08_B2 field name (BUG-001) ✅ |
| F09 | HabitsRepositoryTest.off-schedule log asks once…; FastingAndInsightsTest.insights…; HabitsRepositoryTest.a fast completes… + manual v0.5.0 step 4 [D] ✅ | FastingAndInsightsTest.FR-035…, eating time is over only after…; HabitsRepositoryTest.F09_B2 F09_R2 break the fast… (morning), after the window closed under the floor… ✅ | HabitsRepositoryTest.F09_B2 F09_R2 break the fast… (BROKEN_EARLY, neutral copy), F09_M2 food saved inside the fast…, food logged before the fast row existed… ✅ | FastingAndInsightsTest.an eating window across midnight…, F09_E1 cut-off at midnight…; HabitsRepositoryTest.F09_E1 a midnight cut-off leaves daytime food on schedule ✅ | HabitsRepositoryTest.F09_I1… ✅ | HabitsRepositoryTest.F09_R1…, switching to a cut-off mid-fast… (M4); F09_B2 F09_R2 break the fast… (no recreate) ✅ | habits_* / settings_habits_* screenshots en/he ✅ | chips/buttons ≥48dp, countdown not announced every second ✅ |
| F10 | MovementRepositoryTest.F10_G1…, F10_G2…; WorkoutStatsTest (adherence, streak, pace); workout reminder and evening nudge stay quiet once done (G3) + manual v0.6.0 steps 2–4 [D] ✅ | MovementRepositoryTest.F10_B1… + manual v0.6.0 step 6 [D] ✅ | MovementRepositoryTest.F10_M1…; micro prompt … Done, Later and Skip + manual step 5 [D] ✅ | MovementRepositoryTest.F10_E1…, two workouts on one day…; WorkoutStatsTest.week starts on Sunday ✅ | MovementRepositoryTest.F10_I1… + manual step 9 [D] ✅ | MovementRepositoryTest.F10_R1…, seeding twice…, workout undo… ✅ | today_lunch / progress_workouts / settings_movement screenshots en/he ✅ | 48dp targets, headings, stepper and delete labels with context ✅ |
| F11 | CoachTest.F11_G1…; WeeklySummaryTest.not before Sunday 20 00… (G2) + manual v0.7.0 steps 1, 6 [D] ✅ | WeeklySummaryTest.F11_B1…; CoachTest.F11_B2… ✅ | GeminiProviderTest.coach turns alternate… (data quoted) ✅ | CoachContextBuilderTest.fits the 2k-token budget…, missing data is said plainly… (E1) ✅ | CoachTest.no key, AI unavailable and the rate limit… (I1); WeeklySummaryTest.F11_I2… ✅ | WeeklySummaryTest.F11_R1…; SyncServiceTest.F06_R2…; BackupRoundTripTest.F02_R3… ✅ | coach / progress_weekly screenshots en/he ✅ | speaker in TalkBack, answers announced, labelled progress ✅ |
| F12 | | | | | | | | |
| F13 | | | | | | | | |
