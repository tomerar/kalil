package app.kalil.ui.about

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.layout.LifeMode
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Mode
import app.kalil.core.target.Sex
import app.kalil.core.target.TargetCalculator
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.domain.CurrentTarget
import app.kalil.ui.components.CALC_LINK_TAG
import app.kalil.ui.more.MoreItem
import app.kalil.ui.more.MoreScreen
import app.kalil.ui.more.MoreUi
import app.kalil.ui.more.moreTag
import app.kalil.ui.onboarding.GoalLinks
import app.kalil.ui.onboarding.SetupScreen
import app.kalil.ui.onboarding.SetupUiState
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 013 T648 (FR-I01, FR-I02, A-6, A-10, A-15, F76): „על קליל“ — the More row opens it; „איך קליל מחשב“ shows his own
 * numbers, the same `:core` results the app uses (3 personas), the manual and maintenance cases, the example before
 * setup, a „למה?“ with a source per section; the three „איך זה מחושב?“ links (48 dp text buttons) land on
 * their section.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T648AboutTest {
    @get:Rule val compose = createComposeRule()

    @After fun reset() = RuntimeEnvironment.setFontScale(1f)

    private val today = "2026-12-07"

    private fun profile(
        weightGoal: Double = 80.0,
        floor: Int = 1500,
        mode: Mode = Mode.LOSS,
        manual: Int? = null,
        protein: Int = TargetCalculator.defaultProteinG(weightGoal),
        activity: ActivityLevel = ActivityLevel.LIGHT,
    ) = ProfileEntity(
        createdAt = 0,
        updatedAt = 0,
        sex = Sex.MALE,
        birthYear = 1988,
        heightCm = 178.0,
        activityLevel = activity,
        goalWeightKg = weightGoal,
        paceKgPerWeek = 0.5,
        calorieFloorKcal = floor,
        mode = mode,
        manualTargetKcal = manual,
        proteinTargetG = protein,
    )

    private fun row(week: String, estimate: Int, target: Int, reason: String) =
        TargetHistoryEntity(week, 0, 0, null, week, estimate, target, 12, reason, 1)

    // --- F76 G1: the page's numbers are the app's own ---

    @Test
    fun `F76 G1 three personas - the page's numbers equal CurrentTarget's`() {
        val learned = listOf(
            row("2026-11-22", 2600, 2050, "NOT_ENOUGH_DATA;weighins=1;complete=3;required=10;history=21"),
            row("2026-11-29", 2480, 1930, "CLAMPED;observed=2400;estimate=2480;trend=-0.40"),
        )
        val personas = listOf(
            Triple(profile(), 92.0, emptyList()),
            Triple(profile(floor = 2250, activity = ActivityLevel.SEDENTARY), 92.0, emptyList()),
            Triple(profile(), 92.0, learned),
        )
        personas.forEach { (p, kg, history) ->
            val ui = checkNotNull(CalcExplain.of(p, kg, history, today))
            val initial = checkNotNull(CurrentTarget.initial(p, kg, today))
            assertThat(ui.example).isFalse()
            assertThat(ui.bmrKcal).isEqualTo(initial.bmrKcal)
            assertThat(ui.maintenanceKcal).isEqualTo(initial.tdeeKcal)
            assertThat(ui.deficitKcal).isEqualTo(initial.deficitKcal)
            assertThat(ui.targetKcal).isEqualTo(CurrentTarget.kcal(p, kg, today, history))
            assertThat(ui.floorKcal).isEqualTo(p.calorieFloorKcal)
            assertThat(ui.proteinG).isEqualTo(p.proteinTargetG)
        }
        // Persona 2: sedentary with the floor at or above maintenance (D-91) — the target is maintenance.
        val atMaint = checkNotNull(CalcExplain.of(personas[1].first, 92.0, emptyList(), today))
        assertThat(atMaint.atMaintenance).isTrue()
        assertThat(atMaint.targetKcal).isEqualTo(atMaint.maintenanceKcal)
        // Persona 3: after a real update the learned estimate is the maintenance in effect.
        val after = checkNotNull(CalcExplain.of(personas[2].first, 92.0, learned, today))
        assertThat(after.learnedKcal).isEqualTo(2480)
        // A "not enough data" row alone never says "after learning from you".
        assertThat(CalcExplain.of(profile(), 92.0, learned.take(1), today)?.learnedKcal).isNull()
        // No weigh-in yet → no answer (the page shows the example).
        assertThat(CalcExplain.of(profile(), null, emptyList(), today)).isNull()
    }

    @Test
    fun `F76 the calc page shows his numbers, bidi-free in English, with the target line`() {
        val ui = checkNotNull(CalcExplain.of(profile(), 92.0, emptyList(), today))
        show { AboutScreen(AboutPage.CALC, ui) }
        compose.onNodeWithText("How Kalil calculates").assertIsDisplayed()
        compose.onNodeWithText("At rest: your body burns about ${"%,d".format(ui.bmrKcal)} calories a day", true)
            .assertExists()
        compose.onNodeWithText("Your target today: ${"%,d".format(ui.targetKcal)} calories.").assertExists() // DS-17 b
        compose.onNodeWithTag("calc_example").assertDoesNotExist()
    }

    @Test
    fun `F76 M1 manual target - the page says it is manual and never shows a deficit line`() {
        val ui = checkNotNull(CalcExplain.of(profile(manual = 1800), 92.0, emptyList(), today))
        show { AboutScreen(AboutPage.CALC, ui) }
        // DS-17 b, DS-22
        compose.onNodeWithText("You set a manual target: 1,800 calories. Kalil doesn’t change it.").assertExists()
        compose.onNodeWithText("To lose", true).assertDoesNotExist()
    }

    @Test
    fun `A-10 floor at or above maintenance - the kind maintenance line, protein set differs from the rule`() {
        val p = profile(floor = 2250, activity = ActivityLevel.SEDENTARY, protein = 70)
        val ui = checkNotNull(CalcExplain.of(p, 92.0, emptyList(), today))
        show { AboutScreen(AboutPage.CALC, ui) }
        compose.onNodeWithText("Your floor is at or above what keeps your weight", true).assertExists()
        compose.onNodeWithText("Safety floor", true).assertDoesNotExist()
        compose.onNode(hasTestTag("about_calc")).performScrollToNode(hasTestTag(calcSectionTag(CalcSection.PROTEIN)))
        compose.onNodeWithText("Your target: 70 g a day. The starting rule is 1.6 g per kg of goal weight.") // DS-17 c
            .assertExists()
    }

    /**
     * BUG-117 (fresh review R-11): „איך קליל מחשב“ told every profile "Kalil starts learning from you in week three" —
     * false for a plan from before 1.9.3 (it learned from week 2). The line shows only for a new plan.
     */
    @Test
    fun `BUG-117 R-11 the early-weeks line shows only for a plan started with 1_9_3`() {
        val early = "In the first two weeks most of the loss is water"
        val existing =
            mutableStateOf(checkNotNull(CalcExplain.of(profile(), 92.0, emptyList(), today, newPlan = false)))
        show { AboutScreen(AboutPage.CALC, existing.value) }
        val list = compose.onNode(hasTestTag("about_calc"))
        list.performScrollToNode(hasTestTag(calcSectionTag(CalcSection.WEEKLY)))
        compose.onNodeWithText("Once a week Kalil checks itself", true).assertExists()
        compose.onNodeWithText(early, true).assertDoesNotExist()
        existing.value = checkNotNull(CalcExplain.of(profile(), 92.0, emptyList(), today, newPlan = true))
        compose.waitForIdle()
        compose.onNodeWithText(early, true).assertExists()
        assertThat(CalcExplain.example().newPlan).isTrue() // the example is a new person
    }

    /** BUG-118 (fresh review R-14): the wordmark heading is one TalkBack node that reads „קליל“ and the tagline. */
    @Test
    fun `BUG-118 R-14 the wordmark heading is merged - TalkBack's heading jump lands on its words`() {
        show { AboutScreen(AboutPage.WHAT, null) }
        val headings = compose.onAllNodes(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                androidx.compose.ui.semantics.SemanticsProperties.Heading,
            ),
        ).fetchSemanticsNodes()
        val words = headings.map {
            it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }
                .joinToString(" ") { t -> t.text }
        }
        assertThat(words).contains("Kalil Light. And full.")
        assertThat(words.filter { it.isBlank() }).isEmpty()
    }

    /**
     * BUG-126 (ponytail PT-1): the calc page rounded the pace to one decimal („0.8“) while Settings showed „0.75“ — one
     * `formatPace` (two decimals) for the page, Setup and the safety check.
     */
    @Test
    fun `BUG-126 PT-1 the pace reads 0_75 as in Settings`() {
        val ui = checkNotNull(CalcExplain.of(profile().copy(paceKgPerWeek = 0.75), 92.0, emptyList(), today))
        show { AboutScreen(AboutPage.CALC, ui) }
        compose.onNodeWithText("To lose 0.75 kg a week:", substring = true).assertExists()
        compose.onNodeWithText("To lose 0.8 kg", substring = true).assertDoesNotExist()
    }

    /** DS-16: one name per activity level — the onboarding label, without its examples. */
    @Test
    fun `DS-16 the activity level has the onboarding name`() {
        val ui = checkNotNull(CalcExplain.of(profile(activity = ActivityLevel.LIGHT), 92.0, emptyList(), today))
        show { AboutScreen(AboutPage.CALC, ui) }
        compose.onNodeWithText("With the activity you chose (“Light”)", substring = true).assertExists()
        compose.onNodeWithText("Lightly active", substring = true).assertDoesNotExist()
    }

    /** DS-17 a: the example page doesn't say "Here are yours." */
    @Test
    fun `DS-17 the example intro stops after the first sentence`() {
        show { AboutScreen(AboutPage.CALC, CalcExplain.example()) }
        compose.onNodeWithText("Every number in the app comes from a known formula.").assertExists()
        compose.onNodeWithText("Here are yours", substring = true).assertDoesNotExist()
    }

    /**
     * BUG-130 (QA 1.9.3): after process death „איך קליל מחשב“ drew its intro before the numbers came back, and the
     * restored scroll position was clamped to that one item — he landed at the top. Now the page waits for its numbers.
     */
    @Test
    fun `BUG-130 process death - the page waits for its numbers and keeps its scroll position`() {
        val ui = CalcExplain.example()
        val calc = mutableStateOf<CalcExplainUi?>(ui)
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        RuntimeEnvironment.setFontScale(1f)
        restore.setContent { KalilTheme { AboutScreen(AboutPage.CALC, calc.value) } }
        compose.onNode(hasTestTag("about_calc")).performScrollToNode(hasTestTag(calcSectionTag(CalcSection.BMI)))
        compose.onNodeWithText("Every number in the app comes from a known formula", true).assertDoesNotExist()
        calc.value = null // the new process: the view model reads Room again
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Every number in the app comes from a known formula", true).assertDoesNotExist()
        calc.value = ui
        compose.waitForIdle()
        compose.onNodeWithTag(calcSectionTag(CalcSection.BMI)).assertIsDisplayed()
    }

    @Test
    fun `F76 B1 no profile yet - the example, marked as one`() {
        show { AboutScreen(AboutPage.CALC, CalcExplain.example()) }
        compose.onNodeWithTag("calc_example").assertIsDisplayed()
        assertThat(CalcExplain.example().example).isTrue()
    }

    @Test
    fun `F76_E2 FR-I01 every section has Why with its source, 48 dp, at 200 percent`() {
        val ui = CalcExplain.example()
        show(scale = 2f) { AboutScreen(AboutPage.CALC, ui) }
        val list = compose.onNode(hasTestTag("about_calc"))
        CalcSection.entries.forEach { s ->
            list.performScrollToNode(hasTestTag("${calcSectionTag(s)}_why"))
            compose.onNodeWithTag("${calcSectionTag(s)}_why").assertHeightIsAtLeast(48.dp).performClick()
            compose.waitForIdle()
            list.performScrollToNode(hasText("Source: ", substring = true).and(hasAncestorTag(calcSectionTag(s))))
            compose.onNode(hasText("Source: ", substring = true).and(hasAncestorTag(calcSectionTag(s))))
                .assertExists()
        }
        list.performScrollToNode(hasText("Not medical advice", true))
        compose.onNodeWithText("Not medical advice", true).assertIsDisplayed()
    }

    @Test
    fun `F76_G2 FR-I02 a link lands on its section`() {
        show { AboutScreen(AboutPage.CALC, CalcExplain.example(), section = CalcSection.BMI) }
        compose.onNodeWithTag(calcSectionTag(CalcSection.BMI)).assertIsDisplayed()
        compose.onNodeWithText("Every number in the app comes from a known formula", true).assertDoesNotExist()
    }

    @Test
    fun `FR-I01 page 1 - wordmark, tagline, the two pages and the existing About content at its end`() {
        val opened = mutableListOf<AboutPage>()
        show {
            AboutScreen(AboutPage.WHAT, null, actions = AboutActions(onOpenPage = { opened += it })) {
                androidx.compose.material3.Text("footer")
            }
        }
        compose.onNodeWithText("Light. And full.").assertIsDisplayed()
        compose.onNodeWithText("leaves only if you connect Claude yourself", true).assertExists()
        compose.onNodeWithTag("about_open_calc").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("about_open_brand").performScrollTo().performClick()
        compose.onNode(hasTestTag("about_what")).performScrollToNode(hasText("footer"))
        compose.onNodeWithText("footer").assertIsDisplayed()
        assertThat(opened).containsExactly(AboutPage.CALC, AboutPage.BRAND).inOrder()
    }

    @Test
    fun `A-6 the More row is „About Kalil“`() {
        val opened = mutableListOf<MoreItem>()
        show { MoreScreen(MoreUi()) { opened += it } }
        compose.onNodeWithTag(moreTag(MoreItem.ABOUT)).performScrollTo().performClick()
        compose.onNodeWithContentDescription("About Kalil").assertExists()
        assertThat(opened).containsExactly(MoreItem.ABOUT)
    }

    @Test
    fun `A-30 Hebrew - masculine title, RTL`() {
        RuntimeEnvironment.setQualifiers("+iw")
        show { AboutScreen(AboutPage.CALC, CalcExplain.example()) }
        compose.onNodeWithText("איך קליל מחשב").assertIsDisplayed()
    }

    // --- FR-I02: the three links ---

    @Test
    fun `F76_G2 FR-I02 Today - the link under the calorie line, none while targets rest`() {
        var opened = 0
        val state = mutableStateOf(TodaySamples.lunchtime)
        show(scale = 2f) { TodayScreen(state.value, {}, onHowCalculated = { opened++ }) }
        compose.onNodeWithTag(CALC_LINK_TAG).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertThat(opened).isEqualTo(1)
        state.value = TodaySamples.lunchtime.copy(lifeMode = LifeMode.SICK)
        compose.waitForIdle()
        compose.onNodeWithTag(CALC_LINK_TAG).assertDoesNotExist()
    }

    @Test
    fun `FR-I02 Today without the link wired - unchanged`() {
        show { TodayScreen(TodaySamples.lunchtime, {}) }
        compose.onNodeWithTag(CALC_LINK_TAG).assertDoesNotExist()
    }

    // 014 T675 (D-110): the Target tab's cards and their link moved to the Calories full view › „איך נקבע היעד“.
    @Test
    fun `F76_G2 FR-I02 Progress targets - the link`() {
        var opened = 0
        show {
            app.kalil.ui.progress.ChartFullScreen(
                app.kalil.core.chart.ChartTopic.CALORIES,
                app.kalil.core.chart.ChartRange.MONTH,
                app.kalil.ui.navigation.ChartFullDest.TARGET,
                ProgressSamples.calories,
                ProgressSamples.sample,
                emptyList(),
                app.kalil.ui.progress.ChartFullActions(onHowCalculated = { opened++ }),
            )
        }
        compose.onNodeWithTag(CALC_LINK_TAG).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun `F76_G2 FR-I02 A-15 Settings › My goal - „How is this calculated?“ in editing mode`() {
        var opened = 0
        val goal = SetupUiState(
            step = 1,
            birthYear = "1988",
            heightCm = "178",
            weightKg = "92",
            goalWeightKg = "80",
            maxPace = 0.92,
            editing = true,
            preview = app.kalil.core.target.TargetResult(1848, 2540, 550, 1990, app.kalil.core.target.Limit.PACE),
        )
        show { SetupScreen(goal, GoalLinks(onHowCalculated = { opened++ }, onSafetyCheck = {})) {} }
        compose.onNodeWithText("How is this calculated?").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertThat(opened).isEqualTo(1)
    }

    private fun hasAncestorTag(tag: String) = androidx.compose.ui.test.hasAnyAncestor(hasTestTag(tag))

    private fun show(scale: Float = 1f, content: @androidx.compose.runtime.Composable () -> Unit) {
        RuntimeEnvironment.setFontScale(scale)
        compose.setContent { KalilTheme { content() } }
        compose.waitForIdle()
    }
}
