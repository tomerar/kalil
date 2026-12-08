package app.kalil.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.unit.dp
import app.kalil.core.layout.LifeMode
import app.kalil.screenshot.MedSamples
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.areas.MovementAreaScreen
import app.kalil.ui.areas.WeightAreaScreen
import app.kalil.ui.claudemeal.ClaudeMealActions
import app.kalil.ui.claudemeal.ClaudeMealProblem
import app.kalil.ui.claudemeal.ClaudeMealScreen
import app.kalil.ui.claudemeal.ClaudeMealUiState
import app.kalil.ui.claudemeal.SnapSourceList
import app.kalil.ui.closeday.CloseDayActions
import app.kalil.ui.closeday.CloseDayContent
import app.kalil.ui.onboarding.DaySetupScreen
import app.kalil.ui.onboarding.DaySetupUiState
import app.kalil.ui.onboarding.RestoreScreen
import app.kalil.ui.onboarding.RestoreUiState
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.progress.ProgressScreen
import app.kalil.ui.settings.SettingsPlace
import app.kalil.ui.settings.SettingsTopBar
import app.kalil.ui.settings.placeBubble
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.DrinksActions
import app.kalil.ui.today.SnackContent
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 013 T645 SC-B3 (P16, D-100, placement-map.md, A-3, A-4, A-13, A-16…A-21, A-36): walks every placement of the map
 * at 100 % and 200 % text. Each screen shows exactly the bubble the map gives it (or none), and no calorie, weight,
 * protein or BMI text sits in the bubble's row or within 48 dp of it. Medication screens and celebrations show none.
 * (T648 added About, rows 21–23 with the A-22 mood row; T647 added the safety check, A-36.)
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T645BubblePlacementTest(private val fontScale: Float) {
    @get:Rule val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent { KalilTheme { content() } }
        compose.waitForIdle()
    }

    @After fun resetFont() = RuntimeEnvironment.setFontScale(1f)

    private val bubbles get() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(BubbleKindKey), true)
        .fetchSemanticsNodes()

    /** Texts (and descriptions) that carry a calorie, weight, protein or BMI number. */
    private fun bannedTexts(): List<Pair<String, Rect>> =
        compose.onAllNodes(SemanticsMatcher("any text") { true }, true).fetchSemanticsNodes().flatMap { n ->
            val texts = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                n.config.getOrNull(SemanticsProperties.EditableText)?.text.let { listOfNotNull(it) } +
                n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            // BUG-143: a node clipped out of the list (off screen) reports an empty rect at (0, 0) — it is not drawn,
            // so it is never "next to" the bubble.
            texts.filter { banned(it) }.map { it to n.boundsInRoot }.filterNot { it.second.isEmpty }
        }

    private fun assertPlaced(expected: BubbleKind?) {
        val found = bubbles
        if (expected == null) {
            assertWithMessage("no bubble here").that(found.map { it.kind() }).isEmpty()
            return
        }
        assertWithMessage("one bubble per screen").that(found.map { it.kind() }).containsExactly(expected)
        val b = found.single().boundsInRoot
        val minGap = with(compose.density) { 48.dp.toPx() }
        bannedTexts().forEach { (text, r) ->
            val sameRow = r.top < b.bottom && b.top < r.bottom
            assertWithMessage("„$text“ is in the bubble's row").that(sameRow).isFalse()
            assertWithMessage("„$text“ is within 48 dp of the bubble").that(gap(b, r)).isAtLeast(minGap)
        }
    }

    private fun SemanticsNode.kind() = config[BubbleKindKey]

    // --- onboarding (A-4) ---

    @Test fun `F72_G1 row 3 Welcome - WELCOME`() {
        show { RestoreScreen(RestoreUiState(), {}, {}, {}) }
        assertPlaced(BubbleKind.WELCOME)
    }

    @Test fun `F72_G1 row 7 Your day in onboarding - MORNING`() {
        show { DaySetupScreen(DaySetupUiState(), {}, {}, { _, _, _ -> }, {}, {}, {}, bubble = true) }
        assertPlaced(BubbleKind.MORNING)
    }

    @Test fun `F72_G1 row 9 the last onboarding step - NICE_JOB`() {
        show { app.kalil.ui.claudemeal.ClaudeFoodStepContent({}, {}) }
        assertPlaced(BubbleKind.NICE_JOB)
    }

    @Test fun `F72_G1 row 5 setup and goal steps - none`() {
        show {
            app.kalil.ui.onboarding.SetupScreen(
                app.kalil.ui.onboarding.SetupUiState(
                    step = 1,
                    birthYear = "1988",
                    heightCm = "178",
                    weightKg = "92",
                    goalWeightKg = "80",
                ),
            ) {}
        }
        assertPlaced(null)
    }

    // --- Today (A-21, A-13, P16) ---

    @Test fun `F72_G1 row 11 Today in Sick - SICK_DAY replaces the calm hero's icon`() {
        show { TodayScreen(TodaySamples.lunchtime.copy(lifeMode = LifeMode.SICK), {}) }
        assertPlaced(BubbleKind.SICK_DAY)
    }

    @Test fun `F72_G1 row 11 Today in Break - BREAK`() {
        show { TodayScreen(TodaySamples.lunchtime.copy(lifeMode = LifeMode.BREAK), {}) }
        assertPlaced(BubbleKind.BREAK)
    }

    @Test fun `F72_G1 row 11 Today in Sick with the medication card - none (P13)`() {
        show { TodayScreen(TodaySamples.lunchtime.copy(lifeMode = LifeMode.SICK), {}, medCard = {}) }
        assertPlaced(null)
    }

    // D-104 (014 FR-V12, amends 013 #7 / A-3): Today's header has the bubble — at 12:30 the companion band, FOOD.
    @Test fun `F72_G1 row 10 D-104 Today in Travel - FOOD in the header`() {
        show { TodayScreen(TodaySamples.lunchtime.copy(lifeMode = LifeMode.TRAVEL), {}) }
        assertPlaced(BubbleKind.FOOD)
    }

    @Test fun `F72_G1 row 10 D-104 Today normal - FOOD in the header`() {
        show { TodayScreen(TodaySamples.lunchtime, {}) }
        assertPlaced(BubbleKind.FOOD)
    }

    @Test fun `F72_G1 row 10 A-1 Today normal with the dose card - no header bubble`() {
        show { TodayScreen(TodaySamples.lunchtime, {}, medCard = {}) }
        assertPlaced(null)
    }

    @Test fun `F72_G1 row 13 A-13 celebrations - none`() {
        show { Celebration(app.kalil.core.celebrate.Milestone.NEW_LOW, reduceMotion = true, onDone = {}) }
        assertPlaced(null)
    }

    // --- areas (A-3) ---

    @Test fun `F72_G1 row 15 Water - WATER in the header, the ml is not a banned number`() {
        // 014 T676: the real Water area (the glass, his cups, the list, the chart).
        show { app.kalil.ui.areas.WaterAreaScreen(TodaySamples.drinks, DrinksActions()) }
        assertPlaced(BubbleKind.WATER)
    }

    @Test fun `F72_G1 row 17 Movement - MOVEMENT in the header`() {
        show { MovementAreaScreen(MovementSamples.week, {}, {}, {}) { _, _, _, _ -> } }
        assertPlaced(BubbleKind.MOVEMENT)
    }

    // D-104 (014 FR-V12): the area's own kind in the header, 24 dp above the readout — ≥ 48 dp from the kg.
    @Test fun `F72_G1 row 16 D-104 Weight with weigh-ins - WEIGHT in the header, clear of the kg`() {
        val road = ProgressSamples.sample.copy(startKg = 94.0, goalShare = 0.2) // T676: the hero and the road
        show { WeightAreaScreen(road, emptyList(), {}, {}, {}, { _, _ -> }, {}) }
        assertPlaced(BubbleKind.WEIGHT)
    }

    @Test fun `E6 Weight with no weigh-ins - WEIGHT above the button`() {
        val empty = ProgressSamples.sample.copy(trend = emptyList(), latestTrendKg = null)
        show { WeightAreaScreen(empty, emptyList(), {}, {}, {}, { _, _ -> }, {}) }
        assertPlaced(BubbleKind.WEIGHT)
    }

    @Test fun `F72_G1 row 19 E2 Progress - none with a trend, PROGRESS when empty`() {
        show { ProgressScreen(ProgressSamples.sample.copy(trend = emptyList(), loading = false), {}, {}) }
        assertPlaced(BubbleKind.PROGRESS)
    }

    // 014 T675 (D-107): the Insights tab is gone — its first week is a bar topic with no days yet.
    @Test fun `E3 Progress in the first week - PROGRESS`() {
        show { ProgressScreen(ProgressSamples.sample, {}, {}, initialTopic = app.kalil.core.chart.ChartTopic.CALORIES) }
        assertPlaced(BubbleKind.PROGRESS)
    }

    // D-104 (014 FR-V12): Progress's header has the bubble — the companion band, PROGRESS.
    @Test fun `F72_G1 row 19 D-104 Progress with a trend - PROGRESS in the header`() {
        show { ProgressScreen(ProgressSamples.sample, {}, {}) }
        assertPlaced(BubbleKind.PROGRESS)
    }

    // --- Food (A-3 E7, row 14) ---

    @Test fun `E7 a Food day with nothing logged - FOOD between the meals and the totals`() {
        show { app.kalil.ui.food.FoodDayScreen(TodaySamples.emptyDay) }
        assertPlaced(BubbleKind.FOOD)
    }

    // D-104 (014 FR-V12): Food's header has the bubble, 24 dp above the day summary — ≥ 48 dp from its kcal.
    @Test fun `F72_G1 row 14 D-104 a Food day with entries - FOOD in the header, clear of the kcal`() {
        show { app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime) }
        assertPlaced(BubbleKind.FOOD)
    }

    // --- More (014 FR-V12, D-104, A-1) ---

    @Test fun `D-104 More - SETTINGS in the header`() {
        show { app.kalil.ui.more.MoreScreen(app.kalil.ui.more.MoreUi()) {} }
        assertPlaced(BubbleKind.SETTINGS)
    }

    @Test fun `D-104 A-1 More with the medication tile - SETTINGS (a neutral link, no dose data)`() {
        show { app.kalil.ui.more.MoreScreen(app.kalil.ui.more.MoreUi(med = true)) {} }
        assertPlaced(BubbleKind.SETTINGS)
    }

    // --- Settings places (A-3, A-20) ---

    @Test fun `F72_G1 row 25 Settings backup - BACKUP on the place title`() {
        show {
            Scaffold(topBar = { SettingsTopBar("Backup", {}, placeBubble(SettingsPlace.BACKUP)) }) { p ->
                Column(Modifier.padding(p)) {
                    app.kalil.ui.settings.BackupSettingsContent(
                        app.kalil.ui.settings.BackupSettingsUiState(folderName = "Documents/Kalil"),
                        {},
                        {},
                        {},
                        {},
                    )
                }
            }
        }
        assertPlaced(BubbleKind.BACKUP)
    }

    @Test fun `F72_G1 row 28 Settings workouts - WATCH on the place title, steps are not banned`() {
        show {
            Scaffold(topBar = { SettingsTopBar("Workouts", {}, placeBubble(SettingsPlace.WORKOUTS)) }) { p ->
                Column(Modifier.padding(p).verticalScroll(rememberScrollState())) {
                    app.kalil.ui.settings.MovementSettingsContent(
                        MovementSamples.settings,
                        stepsAvailable = true,
                        actions = app.kalil.ui.settings.MovementSettingsActions(),
                    )
                    app.kalil.ui.settings.HealthSettingsContent(available = true, enabled = true, onToggle = {})
                }
            }
        }
        assertPlaced(BubbleKind.WATCH)
    }

    @Test fun `F72_G1 row 27 Settings my day - FASTING on the title, the day screen keeps its icon`() {
        show {
            Scaffold(topBar = { SettingsTopBar("My day", {}, placeBubble(SettingsPlace.MY_DAY)) }) { p ->
                Column(Modifier.padding(p)) {
                    DaySetupScreen(DaySetupUiState(), {}, {}, { _, _, _ -> }, {}, {}, {}, showSkip = false)
                }
            }
        }
        assertPlaced(BubbleKind.FASTING)
    }

    @Test fun `F72_G1 rows 24 26 29 30 every other Settings place - none`() {
        val placed = SettingsPlace.entries.associateWith { placeBubble(it) }.filterValues { it != null }
        assertThat(placed).containsExactly(
            SettingsPlace.BACKUP,
            BubbleKind.BACKUP,
            SettingsPlace.MY_DAY,
            BubbleKind.FASTING,
            SettingsPlace.WORKOUTS,
            BubbleKind.WATCH,
        )
    }

    // --- sheets and recovery ---

    @Test fun `F72_G1 row 36 the Claude import's problem screen - OOPS`() {
        show {
            ClaudeMealScreen(
                ClaudeMealUiState(loading = false, problem = ClaudeMealProblem.NO_BLOCK),
                ClaudeMealActions(),
            )
        }
        assertPlaced(BubbleKind.OOPS)
    }

    @Test fun `F72_G1 row 35 the Claude meal with kcal - none`() {
        val review = app.kalil.ui.add.ReviewSamples.proposed.let { it.copy(items = it.items.take(1)) }
        show { ClaudeMealScreen(ClaudeMealUiState(loading = false, review = review), ClaudeMealActions()) }
        assertPlaced(null)
    }

    @Test fun `F72_G1 row 43 A-16 close-day sheet, all logged - CLOSED`() {
        show { CloseDayContent(closeDay(open = false), confirmFasted = false, actions = CloseDayActions()) }
        assertPlaced(BubbleKind.CLOSED)
    }

    @Test fun `F72_G1 row 43 A-16 close-day sheet with open meals (kcal chips) or the medication module - none`() {
        show {
            Column {
                CloseDayContent(closeDay(open = true), confirmFasted = false, actions = CloseDayActions())
                CloseDayContent(
                    closeDay(open = false),
                    confirmFasted = false,
                    actions = CloseDayActions(),
                    bubble = false,
                )
            }
        }
        assertPlaced(null)
    }

    // 014 FR-V12 (BUG-164, review M4): one bubble per screen. Today and Food got a header bubble in 1.9.4; a sheet with
    // its own bubble (close day, all logged; the craving wait with the coach row) opens over them in the frame, and
    // the 45 % scrim still shows the header — so the screen's bubble steps aside while the sheet's shows.
    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    private fun overToday(sheet: @Composable () -> Unit, open: () -> Boolean) = show {
        KalilScaffold(selected = app.kalil.ui.navigation.TopLevelDestination.TODAY, onSelect = {}) { _ ->
            TodayScreen(TodaySamples.lunchtime, {})
            if (open()) KalilSheet(onDismissRequest = {}) { sheet() }
        }
    }

    private fun kinds() = bubbles.map { it.kind() }

    @Test fun `BUG-164 FR-V12 the close-day sheet over Today - CLOSED only, FOOD back once it closes`() {
        var open by androidx.compose.runtime.mutableStateOf(true)
        overToday({ CloseDayContent(closeDay(open = false), confirmFasted = false, actions = CloseDayActions()) }) {
            open
        }
        assertWithMessage("one bubble per screen").that(kinds()).containsExactly(BubbleKind.CLOSED)
        open = false
        compose.waitForIdle()
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
    }

    @Test fun `BUG-164 FR-V12 the craving wait over Today - CRAVING only`() {
        overToday({ snack(waiting = true, coach = true) }) { true }
        assertWithMessage("one bubble per screen").that(kinds()).containsExactly(BubbleKind.CRAVING)
    }

    @Test fun `BUG-164 FR-V12 a sheet without a bubble leaves the header's`() {
        overToday({ snack(waiting = true, coach = false) }) { true }
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
    }

    @Test fun `F72_G1 row 44 the photo source sheet - PHOTO`() {
        show { SnapSourceList(copyFirst = false, onCamera = {}, onGallery = {}, onCopy = {}) }
        assertPlaced(BubbleKind.PHOTO)
    }

    @Test fun `F72_G1 row 46 A-17 craving wait with the coach row - CRAVING beside the countdown`() {
        show { snack(waiting = true, coach = true) }
        assertPlaced(BubbleKind.CRAVING)
    }

    @Test fun `F72_G1 row 46 A-17 craving wait without the coach row, and before the wait - none`() {
        show {
            Column {
                snack(waiting = true, coach = false)
                snack(waiting = false, coach = true)
            }
        }
        assertPlaced(null)
    }

    @Test fun `F72_G1 row 48 corrupt data - SAFE`() {
        show { app.kalil.ui.corrupt.CorruptDataScreen(app.kalil.ui.corrupt.CorruptUiState(canRestore = true), {}) }
        assertPlaced(BubbleKind.SAFE)
    }

    @Test fun `F72_G1 row 48 corrupt data after a failed restore - OOPS`() {
        show {
            app.kalil.ui.corrupt.CorruptDataScreen(
                app.kalil.ui.corrupt.CorruptUiState(canRestore = true, restoreFailed = true),
                {},
            )
        }
        assertPlaced(BubbleKind.OOPS)
    }

    @Test fun `F72_G1 row 49 newer data - SAFE`() {
        show { app.kalil.ui.NewerDataScreen() }
        assertPlaced(BubbleKind.SAFE)
    }

    @Test fun `E1 the empty Claude feed - THINKING`() {
        show {
            app.kalil.ui.claude.ClaudeFeedScreen(
                app.kalil.ui.claude.ClaudeFeedUiState(nextRun = "15:00", syncConfigured = true),
                app.kalil.ui.claude.FeedActions(),
            )
        }
        assertPlaced(BubbleKind.THINKING)
    }

    @Test fun `E8 the changes sheet - SETTINGS on an empty day, none with rows (kcal)`() {
        val t = app.kalil.data.TestDb()
        val stamps = app.kalil.data.repo.WriteClock.forDatabase(t.dayClock, t.db)
        val vm = app.kalil.ui.changes.ChangesViewModel(
            app.kalil.data.journal.ChangeJournalRepository(
                t.db,
                app.kalil.data.journal.ChangeWriter(t.db, t.dayClock, stamps),
            ),
            t.dayClock,
        )
        try {
            val day = "2026-11-07"
            show {
                app.kalil.ui.changes.ChangesContent(
                    app.kalil.ui.changes.ChangesUi(day, day, emptyList(), emptyList(), false, null, false),
                    vm,
                    onOpenRecentlyDeleted = {},
                )
            }
            assertPlaced(BubbleKind.SETTINGS)
        } finally {
            app.kalil.ui.today.stopViewModels(listOf(vm))
            t.close()
        }
    }

    @Test fun `F72_G1 row 47 the life-mode sheet - none (the bubble lives in the calm hero)`() {
        show { app.kalil.ui.lifemode.LifeModeContent(LifeMode.SICK, onChoose = { _, _ -> }) }
        assertPlaced(null)
    }

    // --- medication (P13): never a bubble ---

    @Test fun `F72_E1 F77_E2 rows 18 30 31 E16 medication screens, card, tasks and intro - none`() {
        show {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                app.kalil.ui.med.MedicationScreen(
                    MedSamples.state,
                    app.kalil.ui.med.MedScreenActions(),
                    zone = MedSamples.zone,
                )
                MedSamples.cards.forEach { app.kalil.ui.today.MedicationCard(it, app.kalil.ui.today.MedCardActions()) }
                app.kalil.ui.med.MedIntro(onOk = {})
                app.kalil.ui.med.MedEmptyState(onAdd = {}, onSkip = {})
            }
        }
        assertPlaced(null)
    }

    @Test fun `F77_E2 Today showing the low-intake line - no bubble on the screen`() {
        show {
            TodayScreen(
                TodaySamples.lunchtime,
                {},
                medCard = { app.kalil.ui.today.LowIntakeText(app.kalil.med.LowIntakeLine.DAY) },
            )
        }
        val list = compose.onNode(androidx.compose.ui.test.hasScrollToKeyAction())
        list.performScrollToKey("med") // the line sits below the fold: bring it in to prove it is there
        compose.onNode(androidx.compose.ui.test.hasText("You ate little today", substring = true)).assertExists()
        list.performScrollToIndex(0) // back to the top, where a header or hero bubble would be
        assertPlaced(null)
    }

    // --- the walker itself ---

    @Test fun `F72_E1 SC-B3 the walker catches a bubble next to a calorie number`() {
        show {
            androidx.compose.foundation.layout.Row {
                KalilBubble(BubbleKind.FOOD, BubbleSize.MEDIUM)
                androidx.compose.material3.Text("520 kcal")
            }
        }
        assertThat(runCatching { assertPlaced(BubbleKind.FOOD) }.isFailure).isTrue()
        listOf("1,030 kcal", "92.4 kg", "Protein: 60 g a day", "BMI 27", "Left 1,420").forEach {
            assertWithMessage(it).that(banned(it)).isTrue()
        }
        listOf("8,000 steps", "2,500 ml", "9:59", "Lunch", "30 days").forEach {
            assertWithMessage(it).that(banned(it)).isFalse()
        }
    }

    // --- helpers ---

    @Composable
    private fun snack(waiting: Boolean, coach: Boolean) = SnackContent(
        remainingKcal = 420,
        snacks = emptyList(),
        onLog = {},
        onWater = {},
        onLogOther = {},
        onDismiss = {},
        waitEndsAt = if (waiting) System.currentTimeMillis() + 5 * 60_000L else null,
        onAskCoach = if (coach) ({}) else null,
    )

    private fun closeDay(open: Boolean): app.kalil.day.CloseDayData {
        val sizes = listOf(
            app.kalil.core.day.SizeChip(app.kalil.core.day.Size.LIGHT, 380),
            app.kalil.core.day.SizeChip(app.kalil.core.day.Size.REGULAR, 560),
            app.kalil.core.day.SizeChip(app.kalil.core.day.Size.BIG, 780),
        )
        return app.kalil.day.CloseDayData(
            day = "2026-11-07",
            today = true,
            yesterday = false,
            reading = app.kalil.core.day.DayReading(
                app.kalil.core.day.DayKind.OPEN,
                null,
                if (open) listOf(app.kalil.core.model.MealSlot.LUNCH) else emptyList(),
                emptySet(),
                emptyList(),
            ),
            open = if (open) {
                listOf(
                    app.kalil.day.OpenMeal(app.kalil.core.model.MealSlot.LUNCH, sizes, null),
                )
            } else {
                emptyList()
            },
            pending = emptyList(),
            hasEntries = true,
            windowSlots = setOf(app.kalil.core.model.MealSlot.LUNCH),
        )
    }

    // --- 013 T648 About (placement-map rows 21–23, A-6, A-22) ---

    @Test fun `F72_G1 row 21 About - What Kalil is - WELCOME, and the About content below it has none`() {
        show {
            app.kalil.ui.about.AboutScreen(app.kalil.ui.about.AboutPage.WHAT, null) {
                app.kalil.ui.settings.DataCredits()
            }
        }
        assertPlaced(BubbleKind.WELCOME)
    }

    @Test fun `F72_G1 row 22 About - How Kalil calculates - none (his numbers)`() {
        val calc = app.kalil.ui.about.CalcExplain.example()
        show { app.kalil.ui.about.AboutScreen(app.kalil.ui.about.AboutPage.CALC, calc) }
        assertPlaced(null)
        assertThat(bannedTexts()).isNotEmpty() // the page is full of kcal — exactly why it has no bubble
    }

    @Test fun `F72_G1 row 23 A-22 About - the brand - the eight moods in one static row, no number on the page`() {
        show { app.kalil.ui.about.AboutScreen(app.kalil.ui.about.AboutPage.BRAND, null) }
        assertWithMessage("the one exception: the eight moods").that(bubbles.map { it.kind() })
            .containsExactlyElementsIn(app.kalil.ui.about.BRAND_MOODS).inOrder()
        assertThat(bannedTexts()).isEmpty()
        // DS-8 (T651): MEDIUM moods in one row that scrolls sideways — one row at every font scale.
        assertWithMessage("one row").that(bubbles.map { it.positionInRoot.y }.distinct()).hasSize(1)
    }

    // --- 013 T647 A-36: the safety check and its home card are plain health screens ---

    @Test fun `T647 A-36 the safety check - none on the question, the offers, the saved screen or the way back`() {
        val samples = listOf(
            app.kalil.ui.safety.SafetySamples.question,
            app.kalil.ui.safety.SafetySamples.result,
            app.kalil.ui.safety.SafetySamples.applied,
            app.kalil.ui.safety.SafetySamples.backToLoss,
        )
        val state = androidx.compose.runtime.mutableStateOf(samples.first())
        show { app.kalil.ui.safety.SafetyCheckScreen(state.value, app.kalil.ui.safety.SafetyActions()) }
        samples.forEach {
            state.value = it
            compose.waitForIdle()
            assertPlaced(null)
        }
    }

    @Test fun `T647 A-36 the safety card on home - none`() {
        show {
            app.kalil.ui.today.TodayScreen(
                app.kalil.ui.today.TodaySamples.lunchtime,
                {},
                safetyCard = { app.kalil.ui.safety.SafetyCard(onOpen = {}, onDismiss = {}) },
            )
        }
        compose.onNode(androidx.compose.ui.test.hasTestTag(app.kalil.ui.safety.SAFETY_CARD_TAG)).assertExists()
        val card = compose.onNode(androidx.compose.ui.test.hasTestTag(app.kalil.ui.safety.SAFETY_CARD_TAG))
            .fetchSemanticsNode().boundsInRoot
        bubbles.forEach { b ->
            assertWithMessage("a bubble on the safety card").that(b.boundsInRoot.overlaps(card)).isFalse()
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "font {0}")
        fun scales(): List<Array<Any>> = listOf(arrayOf(1f), arrayOf(2f))

        /** A number with a calorie, weight, protein or BMI unit; a thousands number unless it counts steps or ml. */
        fun banned(text: String): Boolean {
            if (!text.any { it.isDigit() }) return false
            val unit = Regex("""\d\s*(kcal|cal\b|calories|kg|g\b|grams)|protein|BMI""", RegexOption.IGNORE_CASE)
            val thousands = Regex("""\d,\d{3}""").containsMatchIn(text) &&
                !Regex("""steps|ml\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            return unit.containsMatchIn(text) || thousands
        }

        /** The shortest distance between two rectangles (0 when they touch or overlap). */
        fun gap(a: Rect, b: Rect): Float {
            val dx = maxOf(0f, b.left - a.right, a.left - b.right)
            val dy = maxOf(0f, b.top - a.bottom, a.top - b.bottom)
            return kotlin.math.sqrt(dx * dx + dy * dy)
        }
    }
}
