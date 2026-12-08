package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.settings.BackupSettingsContent
import app.kalil.ui.settings.BackupSettingsUiState
import app.kalil.ui.settings.ClaudeSyncContent
import app.kalil.ui.settings.ClaudeSyncUiState
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi") // ~ OnePlus 10T (6.7", 1080×2412)
class ShellScreenshotTest {
    private val zone = java.util.TimeZone.getDefault()

    /** BUG-201: the backup and Claude sync times are drawn in the zone the goldens were recorded in (CI: UTC). */
    @org.junit.Before fun utc() = java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))

    @org.junit.After fun restoreZone() = java.util.TimeZone.setDefault(zone)

    @Test
    fun todayLunchtime() = captureMatrix("today_lunch") {
        TodayScreen(TodaySamples.lunchtime, {}, movement = MovementSamples.week)
    }

    /** 005 T478 (A-6, A-7, G-06): the streak chip with its unit and the one-time rings hint under the rings. */
    @Test
    fun `F31_G2 today rings hint and streak unit`() = captureMatrix("today_rings_hint") {
        TodayScreen(TodaySamples.lunchtime.copy(ringsHint = true), {}, movement = MovementSamples.week)
    }

    @Test
    fun `F14_G1 Today in every theme`() = captureMatrix("today_lunch", THEME_MATRIX) {
        TodayScreen(TodaySamples.lunchtime, {}, movement = MovementSamples.week)
    }

    /** FT2-02 / FT2-09: tomorrow — "Tomorrow · planned", no per-meal "+", no day-complete switch, adds go to today. */
    @Test
    fun todayAhead() = captureMatrix("today_ahead", MATRIX.filter { !it.dark }) {
        // FT3-12: a realistic tomorrow (planned breakfast, nothing drunk), "Same as today" under lunch (FT3-02).
        TodayScreen(TodaySamples.tomorrow, {}, movement = MovementSamples.week)
    }

    @Test
    fun todayOverTarget() = captureMatrix("today_over", MATRIX.filter { it.fontScale == 1f }) {
        TodayScreen(TodaySamples.overTarget, {})
    }

    /** DR-28 Claude note spotlight + DR-B02 water-pace NextAction + DR-32 greeting and streak. */
    @Test
    fun `DR28_todayClaudeNote`() = captureMatrix("today_claude_note", MATRIX.filter { it.fontScale == 1f }) {
        TodayScreen(TodaySamples.claudeNote, {})
    }

    /** 011 T611 (ux §2.4): the status line under the cards, the backup banner inline (P6). */
    @Test
    fun todayStatusLine() = captureMatrix("today_status_line", MATRIX.filter { !it.dark }) {
        TodayScreen(
            TodaySamples.lunchtime.copy(backupBroken = true),
            {},
            movement = MovementSamples.week,
            remindersBlocked = true,
            restoreHeld = true,
        )
    }

    @Test
    fun todayEmptyWithBackupBanner() = captureMatrix("today_empty_banner", MATRIX.filter { it.fontScale == 1f }) {
        TodayScreen(TodaySamples.emptyDay.copy(backupBroken = true), {})
    }

    @Test
    fun appearanceSettings() = captureMatrix("settings_appearance") {
        app.kalil.ui.settings.AppearanceContent(
            app.kalil.ui.settings.AppearanceUiState(app.kalil.data.settings.AppearanceSettings(theme = "OCEAN")),
            dark = false,
            onTheme = { _, _ -> },
            onMode = {},
            onContrast = {},
            onReduceMotion = {},
        )
    }

    @Test
    fun backupSettings() = captureMatrix("settings_backups") {
        BackupSettingsContent(
            BackupSettingsUiState(
                folderName = "Documents/Kalil",
                lastFolderBackup = 1_762_500_000_000L,
                safetyCopies = listOf(
                    app.kalil.backup.SafetyCopy(
                        "kalil-before-restore-20251107-060000.json",
                        1_762_495_200_000L,
                        48_000,
                    ),
                ),
            ),
            {},
            {},
            {},
            {},
        )
    }

    /** T462 (DR-08): the restore list's rows — this app, beta, a newer-format file (disabled); the newest chosen. */
    @Test
    fun `T462 restore list`() = captureMatrix("settings_restore_list") {
        fun choice(key: String, appId: String, at: String, records: Int?) =
            app.kalil.backup.RestoreChoice(key, app.kalil.backup.BackupMeta(2, 3, "1.4.1", at, "d", appId), records)
        app.kalil.ui.settings.RestoreChoices(
            app.kalil.ui.settings.RestoreListUi(
                listOf(
                    // V1-06: a safety copy shows its kind and is never the pre-selected one.
                    choice("restore-safety/s1", "app.kalil.beta", "2026-11-09T14:00:00+07:00", 1_210),
                    choice("future", "app.kalil.beta", "2026-11-09T13:00:00+07:00", null),
                    choice("beta", "app.kalil.beta", "2026-11-08T13:00:00+07:00", 1_204),
                    choice("dev", app.kalil.BuildConfig.APPLICATION_ID, "2026-11-07T22:30:00+07:00", 1),
                ),
                selected = "beta",
            ),
        ) {}
    }

    @Test
    fun claudeSyncSettings() = captureMatrix("settings_claude_sync", MATRIX.filter { it.fontScale == 1f }) {
        ClaudeSyncContent(
            ClaudeSyncUiState(
                repo = "tomerar/kalil-data",
                tokenSet = true,
                lastPush = 1_762_500_000_000L,
                error = "offline",
            ),
            { _, _ -> },
            {},
            {},
            {},
        )
    }

    @Test
    fun waterSheet() = captureMatrix("water_sheet", MATRIX.filter { it.fontScale == 1f || !it.dark }) {
        androidx.compose.material3.Surface {
            // T414a–c: the drinks sheet — cups, + last, other…, −, the 7-day sparkline and the timeline.
            app.kalil.ui.today.DrinksCard(app.kalil.ui.today.TodaySamples.drinks, app.kalil.ui.today.DrinksActions())
        }
    }

    /** T461 (DR-31) → T611: the steps "today + 7 days" body in the Movement area — gaps skipped, RTL in Hebrew. */
    @Test
    fun `T461 steps week`() =
        captureMatrix("tile_sheet_steps", MATRIX.filter { it.fontScale == 1f || !it.dark }) {
            androidx.compose.material3.Surface {
                app.kalil.ui.today.StepsWeekContent(app.kalil.ui.today.TileSheetSamples.movement)
            }
        }

    /** T414d: the daily drinks goal in My day, with how drinks count. */
    @Test
    fun fluidGoal() = captureMatrix("settings_fluid_goal", MATRIX.filter { it.fontScale == 1f || !it.dark }) {
        androidx.compose.material3.Surface { app.kalil.ui.settings.FluidGoalContent(2500) {} }
    }

    @Test
    fun reminderSettings() = captureMatrix("settings_reminders", MATRIX.filter { it.fontScale == 1f }) {
        androidx.compose.material3.Surface {
            app.kalil.ui.settings.ReminderSettingsContent(
                app.kalil.notify.ReminderRepository.TYPES.map { app.kalil.notify.ReminderRepository.default(it) },
                {},
            )
        }
    }

    /**
     * T495 (owner 2026-11-30): the WHOLE Settings › Reminders place inside the same anchor SettingsScreen uses — the
     * reminders, then „שהתזכורות יגיעו“ with the access cards stacked below them (they used to be drawn on top). A tall
     * window so the cards are in the picture; dark, he + en, 100 %.
     */
    @Test
    fun `T495 reminders place with the access cards`() {
        RuntimeEnvironment.setQualifiers("+h1400dp")
        try {
            captureMatrix("settings_reminders_place", MATRIX.filter { it.dark && it.fontScale == 1f }) {
                app.kalil.ui.settings.SettingsAnchor(app.kalil.ui.navigation.SettingsSection.REMINDERS) {
                    app.kalil.ui.settings.ReminderSettingsPlace(
                        app.kalil.notify.ReminderRepository.TYPES.map {
                            app.kalil.notify.ReminderRepository.default(it)
                        },
                        {},
                        access = app.kalil.ui.onboarding.ReminderAccess(
                            notificationsAllowed = false,
                            batteryUnrestricted = false,
                        ),
                        fixes = app.kalil.ui.onboarding.ReminderFixes({}, {}, {}),
                    )
                }
            }
        } finally {
            RuntimeEnvironment.setQualifiers("+h891dp")
        }
    }

    /** T418 (US-L9, G14): "you usually eat lunch at 14:00 — move it?" under the meals on Today. */
    @Test
    fun todayMealMove() = captureMatrix("today_meal_move") {
        val lunch = app.kalil.core.reminders.MealWindow(app.kalil.core.model.MealSlot.LUNCH, 12 * 60 + 30, 14 * 60)
        val moved = lunch.copy(startMin = 14 * 60, endMin = 15 * 60 + 30)
        // In a column, as in Today's list (the harness Surface would stretch it to the full screen).
        androidx.compose.foundation.layout.Column {
            app.kalil.ui.today.MealMoveCard(
                app.kalil.core.reminders.MoveSuggestion(lunch.slot, 14 * 60, lunch, moved, samples = 9),
            ) {}
        }
    }

    @Test
    fun remindersStep() = captureMatrix("onboarding_reminders") {
        app.kalil.ui.onboarding.RemindersStepScreen(
            app.kalil.ui.onboarding.ReminderAccess(
                notificationsAllowed = true,
                batteryUnrestricted = false,
                missed = listOf(app.kalil.core.model.ReminderType.WATER),
            ),
            app.kalil.ui.onboarding.ReminderFixes({}, {}, {}),
            {},
        )
    }

    @Test
    fun progress() = captureMatrix("progress") {
        app.kalil.ui.progress.ProgressScreen(app.kalil.ui.progress.ProgressSamples.sample, {}, {})
    }

    @Test
    fun workoutsCard() = captureMatrix("progress_workouts", MATRIX.filter { it.fontScale == 1f }) {
        androidx.compose.material3.Surface { app.kalil.ui.movement.WorkoutsCard(MovementSamples.week) }
    }

    @Test
    fun weeklySummary() = captureMatrix("progress_weekly", MATRIX.filter { it.fontScale == 1f }) {
        androidx.compose.material3.Surface {
            app.kalil.ui.progress.WeeklySummaryCard(
                "2026-11-01",
                app.kalil.core.coach.WeeklyStats(5, 1900, 4, 110, 6, "2/3", 7000, -0.4),
                "**What worked:** breakfast every day. **Focus:** water before 14:00.",
            )
        }
    }

    @Test
    fun movementSettings() = captureMatrix("settings_movement", MATRIX.filter { it.fontScale == 1f }) {
        androidx.compose.material3.Surface {
            app.kalil.ui.settings.MovementSettingsContent(
                MovementSamples.settings,
                stepsAvailable = true,
                actions = app.kalil.ui.settings.MovementSettingsActions(),
            )
        }
    }

    @Test
    fun habits() = captureMatrix("habits", MATRIX.filter { it.fontScale == 1f }) {
        androidx.compose.material3.Surface {
            androidx.compose.foundation.layout.Column {
                app.kalil.ui.today.FastingCard(
                    app.kalil.core.habits.FastState.Fasting(opensInMin = 190, fastedMin = 790),
                    liftedToday = false,
                )
                app.kalil.ui.today.SnackContent(
                    remainingKcal = 420,
                    snacks = listOf(
                        app.kalil.data.entity.LibraryFoodEntity(
                            "s1",
                            0,
                            0,
                            null,
                            "Greek yogurt",
                            kcalPerServing = 120.0,
                            proteinG = 15.0,
                            carbsG = 6.0,
                            fatG = 3.0,
                        ),
                        app.kalil.data.entity.LibraryFoodEntity(
                            "s2",
                            0,
                            0,
                            null,
                            "Apple",
                            kcalPerServing = 80.0,
                            proteinG = 0.0,
                            carbsG = 21.0,
                            fatG = 0.0,
                        ),
                    ),
                    onLog = {},
                    onWater = {},
                    onLogOther = {},
                    onDismiss = {},
                )
            }
        }
    }

    @Test
    fun habitSettings() = captureMatrix("settings_habits", MATRIX.filter { it.fontScale == 1f }) {
        androidx.compose.material3.Surface {
            app.kalil.ui.settings.HabitSettingsContent(
                listOf(
                    app.kalil.data.entity.MealWindowEntity(
                        "b",
                        0,
                        0,
                        null,
                        "Breakfast",
                        app.kalil.core.model.MealSlot.BREAKFAST,
                        480,
                        570,
                    ),
                    app.kalil.data.entity.MealWindowEntity(
                        "l",
                        0,
                        0,
                        null,
                        "Lunch",
                        app.kalil.core.model.MealSlot.LUNCH,
                        750,
                        840,
                    ),
                ),
                app.kalil.core.habits.FastingPlan(app.kalil.core.model.FastingMode.INTERMITTENT, 12 * 60, 20 * 60),
                {},
                onPlan = { _, _ -> },
            )
        }
    }

    /**
     * T405: selection mode — contextual top bar ("1 selected", Select all) and the Move/Copy/Delete/Save bar. T409:
     * light and dark (F24 cross-cutting pass).
     */
    @Test
    fun `F24_U1 today selection in every theme`() = captureMatrix("today_selection") {
        app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime, selection = setOf("e1"))
    }

    @Test
    fun addFood() = captureMatrix("add_food") {
        // T477: 200 % added (the empty favorites line); 006 T504: the A-12 order (search → usual now → favorites)
        app.kalil.ui.add.AddFoodScreen(app.kalil.ui.add.AddFoodUiState(), {}, {}, {}, {}) { _, _ -> }
    }

    /** 011 T611 (A-14): home's next step with his usual for lunch („כרגיל: …“ + „משהו אחר“); tall, to show it all. */
    @Test
    @Config(qualifiers = "w411dp-h1600dp-xxhdpi")
    fun todayUsualChips() = captureMatrix("today_usual_chips") {
        val hebrew = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language in setOf("iw", "he")
        val state = app.kalil.ui.today.TodaySamples.lunchtime.let { s ->
            s.copy(
                meals = s.meals.map {
                    if (it.slot == app.kalil.core.model.MealSlot.LUNCH) it.copy(yesterdayIds = listOf("y1")) else it
                },
            )
        }
        app.kalil.ui.today.TodayScreen(
            state,
            {},
            usual = app.kalil.ui.today.UsualChipsActions(app.kalil.ui.add.AddFoodSamples.todayChips(hebrew)),
        )
    }

    /** 006 T504: usual now (his foods + bank basics), favorites, recents — each row with its usual amount. */
    @Test
    fun addFoodUsual() = captureMatrix("add_food_usual") {
        val hebrew = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language in setOf("iw", "he")
        app.kalil.ui.add.AddFoodScreen(app.kalil.ui.add.AddFoodSamples.hub(hebrew), {}, {}, {}, {}) { _, _ -> }
    }

    /** 011 T609 (ux §13.4): the meal tray after two items — expanded on tap; line 2 = the last change with Undo. */
    @Test
    fun addFoodTray() = captureMatrix("add_food_tray") {
        val hebrew = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language in setOf("iw", "he")
        val hub = app.kalil.ui.add.AddFoodSamples.hub(hebrew)
        val first = hub.usual.first()
        val items = listOf(
            app.kalil.core.food.MealTray.Item("e1", first.entity.name, 95.0),
            app.kalil.core.food.MealTray.Item("e2", if (hebrew) "לחם מלא" else "Whole wheat bread", 160.0),
        )
        app.kalil.ui.add.AddFoodScreen(
            hub.copy(slot = app.kalil.core.model.MealSlot.LUNCH),
            {},
            {},
            {},
            {},
            tray = app.kalil.ui.add.TrayUi(
                items,
                app.kalil.core.food.MealTray.summary(items),
                mapOf(first.key to 1),
                app.kalil.ui.add.TrayChange.Added("g", listOf("e2"), name = items.last().name),
                app.kalil.core.model.MealSlot.LUNCH,
                mealKcal = 775,
            ),
        ) { _, _ -> }
    }

    /** 012 T630 (FR-W62, mockups): right after a scan — „סרוק עוד“ leads the tray, before „סיום“. */
    @Test
    fun addFoodScanMore() = captureMatrix("add_food_scan_more") {
        val hebrew = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language in setOf("iw", "he")
        val hub = app.kalil.ui.add.AddFoodSamples.hub(hebrew)
        val items = listOf(
            app.kalil.core.food.MealTray.Item("e1", if (hebrew) "קורנפלקס" else "Cornflakes", 114.0, "i1"),
        )
        app.kalil.ui.add.AddFoodScreen(
            hub.copy(slot = app.kalil.core.model.MealSlot.BREAKFAST),
            {},
            {},
            {},
            {},
            tray = app.kalil.ui.add.TrayUi(
                items,
                app.kalil.core.food.MealTray.summary(items),
                last = app.kalil.ui.add.TrayChange.Added("g", listOf("e1"), name = items.single().name),
                slot = app.kalil.core.model.MealSlot.BREAKFAST,
                scan = 1,
            ),
        ) { _, _ -> }
    }

    /** 006 T504: a search — "שלך" (his promoted apple), then "בסיסי" and "עוד". */
    @Test
    fun addFoodSearch() = captureMatrix("add_food_search") {
        val hebrew = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language in setOf("iw", "he")
        app.kalil.ui.add.AddFoodScreen(app.kalil.ui.add.AddFoodSamples.search(hebrew), {}, {}, {}, {}) { _, _ -> }
    }

    @Test
    fun manualEntry() = captureMatrix("manual_entry", MATRIX.filter { !it.dark }) {
        app.kalil.ui.add.ManualEntryScreen(
            app.kalil.ui.add.ManualEntryUiState(
                items = listOf(
                    app.kalil.ui.add.ItemForm(
                        name = "Rice",
                        grams = "200",
                        kcal = "260",
                        protein = "5",
                        carbs = "56",
                        fat = "1",
                    ),
                ),
            ),
            {},
            { _, _ -> },
            {},
            {},
            {},
            {},
            {},
        )
    }

    /** T409 (BUG-024): an empty waiting photo opens on the new item's form — light/dark, en/he, 100/200 %. */
    @Test
    fun `F23_U1 edit sheet of an empty meal`() = captureMatrix("edit_entry_empty") {
        androidx.compose.material3.Surface {
            app.kalil.ui.edit.EditEntryContent(
                app.kalil.ui.edit.EditEntrySamples.emptyMeal,
                app.kalil.ui.edit.EditEntryActions(),
            )
        }
    }

    /** T403: the edit sheet's content (US-L1). */
    @Test
    fun editEntry() = captureMatrix("edit_entry") {
        androidx.compose.material3.Surface {
            app.kalil.ui.edit.EditEntryContent(
                app.kalil.ui.edit.EditEntrySamples.lunch,
                app.kalil.ui.edit.EditEntryActions(),
            )
        }
    }

    @Test
    fun reviewProposal() = captureMatrix("review_proposed") {
        app.kalil.ui.add.ReviewProposalScreen(app.kalil.ui.add.ReviewSamples.proposed, {
        }, { _, _ -> }, {}, {}, {}, {}, {})
    }

    @Test
    fun barcode() = captureMatrix("barcode", MATRIX.filter { it.fontScale == 1f }) {
        app.kalil.ui.add.BarcodeScreen(
            app.kalil.ui.add.BarcodeUiState(
                phase = app.kalil.ui.add.BarcodePhase.NOT_FOUND,
                barcode = "7290000066318",
                name = "Cottage 5%",
                kcal100 = "95",
            ),
            {},
            {},
            {},
            {},
            {},
        )
    }
}

/** Movement samples for screenshots (Sat, 2 of 3 workouts, a 2-week streak). */
object MovementSamples {
    private val plan = app.kalil.data.entity.WorkoutPlanEntity(
        "p1",
        0,
        0,
        null,
        app.kalil.movement.MovementRepository.maskOf(java.time.DayOfWeek.SUNDAY),
        7 * 60,
        app.kalil.core.model.WorkoutType.RUN,
        30,
    )
    val week = app.kalil.ui.movement.MovementUi(
        summary = app.kalil.movement.MovementSummary(
            week = app.kalil.core.habits.Adherence(2, 3),
            streakWeeks = 2,
            plannedToday = null,
            doneToday = false,
            microDone = 1,
            steps = 6240,
        ),
        stepGoal = 8000,
        stepsOn = true,
        microTarget = 3,
        ring = 0.78f,
        walk = app.kalil.movement.WalkWeek(minutes = 70, goal = 90, target = 150),
        recent = listOf(
            app.kalil.data.entity.WorkoutLogEntity(
                "w1",
                2,
                2,
                null,
                "2026-11-03",
                app.kalil.core.model.WorkoutType.GYM,
                45,
            ),
            app.kalil.data.entity.WorkoutLogEntity(
                "w2",
                1,
                1,
                null,
                "2026-11-01",
                app.kalil.core.model.WorkoutType.RUN,
                28,
                distanceM = 5000,
            ),
        ),
        microThisWeek = 6,
        // DR-B03: a fixed week of steps and quick exercises for the charts.
        history = listOf(7400, 9100, 5200, 8300, 6600, 10200, 6240).zip(listOf(1, 2, 0, 3, 1, 2, 1))
            .mapIndexed { i, (steps, micro) ->
                val day = java.time.LocalDate.of(2026, 11, 1).plusDays(i.toLong())
                app.kalil.core.habits.DayMovement(day, steps, micro)
            },
    )

    /** 014 T677: the Movement area — the week above with its steps, ending on 2026-11-07 (6,240 of 8,000 today). */
    val area = week.copy(
        stepsWeek = listOf(7400, 9100, 5200, 8300, 6600, 10200, 6240),
        today = java.time.LocalDate.of(2026, 11, 7),
    )
    val settings = app.kalil.ui.settings.MovementSettingsUi(
        plans = listOf(plan),
        exercises = listOf(
            app.kalil.data.entity.MicroExerciseEntity(
                "e1",
                0,
                0,
                null,
                "@pushups",
                10,
                app.kalil.core.model.ExerciseUnit.REPS,
            ),
            app.kalil.data.entity.MicroExerciseEntity(
                "e2",
                0,
                0,
                null,
                "@plank",
                30,
                app.kalil.core.model.ExerciseUnit.SECONDS,
            ),
        ),
        stepsOn = true,
    )
}
