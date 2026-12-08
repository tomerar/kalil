package app.kalil.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.brand.BubbleMoods
import app.kalil.core.layout.LifeMode
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.areas.MovementAreaScreen
import app.kalil.ui.areas.WeightAreaScreen
import app.kalil.ui.more.MoreScreen
import app.kalil.ui.more.MoreUi
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.progress.ProgressScreen
import app.kalil.ui.theme.KalilTheme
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
 * 014 T665 (FR-V12, FR-V13, D-104, A-1, A-4, A-16): the screen header's bubble — the time band of the logical day with
 * each tab's companion, an area's own kind at any hour, HEADER 56 dp, ≥ 48 dp from every calorie, weight, protein or
 * BMI number — and Today's header keeps every 1.9.3 control at 100 % and 200 % text.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T665ScreenHeaderTest(private val fontScale: Float) {
    @get:Rule val compose = createComposeRule()

    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private fun show(clock: BubbleClock = BubbleClock(at(12, 30)), content: @Composable () -> Unit) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent { KalilTheme { CompositionLocalProvider(LocalBubbleClock provides clock) { content() } } }
        compose.waitForIdle()
    }

    @After fun resetFont() = RuntimeEnvironment.setFontScale(1f)

    private fun bubbles() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(BubbleKindKey), true)
        .fetchSemanticsNodes()

    private fun kinds() = bubbles().map { it.config[BubbleKindKey] }

    /** SC-B3 / FR-V12: the one bubble is ≥ 48 dp from (and never in the row of) a number with a banned unit. */
    private fun assertClearOfNumbers(requireNumbers: Boolean = true) {
        val b = bubbles().single().boundsInRoot
        val minGap = with(compose.density) { 48.dp.toPx() }
        val numbers = compose.onAllNodes(SemanticsMatcher("any") { true }, true).fetchSemanticsNodes().flatMap { n ->
            val texts = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            texts.filter { T645BubblePlacementTest.banned(it) }.map { it to n.boundsInRoot }
        }.filterNot { (_, r) -> r.isEmpty } // BUG-143: a node clipped out of the list (0 × 0) is not on screen
        if (requireNumbers) assertWithMessage("a screen with numbers to keep clear of").that(numbers).isNotEmpty()
        numbers.forEach { (text, r) ->
            assertWithMessage("„$text“ in the bubble's row").that(r.top < b.bottom && b.top < r.bottom).isFalse()
            assertWithMessage("„$text“ within 48 dp").that(T645BubblePlacementTest.gap(b, r)).isAtLeast(minGap)
        }
    }

    @Test fun `FR-V13 sizes - SMALL 40, HEADER 56, MEDIUM 72, LARGE 160`() {
        show { Column { BubbleSize.entries.forEach { KalilBubble(BubbleKind.FOOD, it, Modifier.testTag(it.name)) } } }
        assertThat(BubbleSize.entries.map { it.name }).containsExactly("SMALL", "HEADER", "MEDIUM", "LARGE").inOrder()
        mapOf(BubbleSize.SMALL to 40, BubbleSize.HEADER to 56, BubbleSize.MEDIUM to 72, BubbleSize.LARGE to 160)
            .forEach { (s, dp) ->
                compose.onNodeWithTag(s.name).assertWidthIsEqualTo(dp.dp).assertHeightIsEqualTo(dp.dp)
            }
    }

    @Test fun `FR-V13 Food at 08-00 - MORNING`() {
        show(BubbleClock(at(8))) { app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime) }
        assertThat(kinds()).containsExactly(BubbleKind.MORNING)
    }

    @Test fun `FR-V13 Food at 12-30 - its companion FOOD`() {
        show { app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime) }
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
    }

    @Test fun `FR-V13 A-16 Today from the close-day time - SLEEPY`() {
        show(BubbleClock(at(20, 30), closeDayMinute = at(20, 30))) { TodayScreen(TodaySamples.lunchtime, {}) }
        assertThat(kinds()).containsExactly(BubbleKind.SLEEPY)
    }

    @Test fun `FR-V13 A-16 close-day off - SLEEPY from 21-00, the companion before`() {
        show(BubbleClock(at(21), closeDayMinute = null)) { ProgressScreen(ProgressSamples.sample, {}, {}) }
        assertThat(kinds()).containsExactly(BubbleKind.SLEEPY)
    }

    @Test fun `FR-V13 day start 6 - 05-00 is still last night on More`() {
        show(BubbleClock(at(5), dayStartHour = 6)) { MoreScreen(MoreUi()) {} }
        assertThat(kinds()).containsExactly(BubbleKind.SLEEPY)
    }

    @Test fun `FR-V13 day start 6 - 06-00 is morning on More`() {
        show(BubbleClock(at(6), dayStartHour = 6)) { MoreScreen(MoreUi()) {} }
        assertThat(kinds()).containsExactly(BubbleKind.MORNING)
    }

    @Test fun `FR-V13 an area shows its own kind at any hour - Movement at 23-00`() {
        show(BubbleClock(at(23))) { MovementAreaScreen(MovementSamples.week, {}, {}, {}) { _, _, _, _ -> } }
        assertThat(kinds()).containsExactly(BubbleKind.MOVEMENT)
    }

    @Test fun `FR-V13 the companions - the band maps COMPANION to the tab's kind, every other mood to its own`() {
        assertThat(app.kalil.core.brand.BubbleMood.COMPANION.kind(BubbleKind.PROGRESS)).isEqualTo(BubbleKind.PROGRESS)
        assertThat(
            app.kalil.core.brand.BubbleMood.entries.filterNot {
                it.name == "COMPANION"
            }.map { it.kind(BubbleKind.FOOD).name },
        )
            .containsExactly("MORNING", "SLEEPY", "NICE_JOB", "CLOSED", "THINKING").inOrder()
        assertThat(BubbleClock(0).closeDayMinute).isEqualTo(BubbleMoods.DEFAULT_CLOSE_MINUTE)
    }

    // --- FR-V12 distance (SC-B3): the header bubble ≥ 48 dp from every number with a banned unit ---

    @Test fun `F77_E4 FR-V12 48 dp - Today's header bubble and the hero's kcal`() {
        show { TodayScreen(TodaySamples.lunchtime, {}) }
        assertClearOfNumbers()
    }

    @Test fun `F77_E4 F79_E4 FR-V12 48 dp - Food's header bubble and the day summary`() {
        show { app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime) }
        assertClearOfNumbers()
    }

    @Test fun `F77_E4 FR-V12 48 dp - Weight's header bubble and the readout`() {
        show { WeightAreaScreen(ProgressSamples.sample, emptyList(), {}, {}, {}, { _, _ -> }, {}) }
        assertClearOfNumbers()
    }

    @Test fun `F77_E4 FR-V12 48 dp - Progress's header bubble and the weight numbers`() {
        show { ProgressScreen(ProgressSamples.sample, {}, {}) }
        assertClearOfNumbers()
    }

    @Test fun `F77_E4 More - any calorie, weight, protein or BMI text stays 48 dp away`() {
        show { MoreScreen(MoreUi()) {} }
        assertClearOfNumbers(requireNumbers = false)
    }

    @Test fun `F77_E4 Movement - any calorie, weight, protein or BMI text stays 48 dp away`() {
        show { MovementAreaScreen(MovementSamples.week, {}, {}, {}) { _, _, _, _ -> } }
        assertClearOfNumbers(requireNumbers = false)
    }

    // --- F77 G4 (T687): every tab's header bubble at HEADER 56 with the tab's companion in the 11:00 band ---

    private fun assertHeader(kind: BubbleKind) {
        val b = bubbles().single()
        assertThat(b.config[BubbleKindKey]).isEqualTo(kind)
        val px = with(compose.density) { 56.dp.toPx() }
        assertThat(b.boundsInRoot.width).isWithin(1f).of(px)
        assertThat(b.boundsInRoot.height).isWithin(1f).of(px)
    }

    @Test fun `F77_G4 Today at 11-00 - FOOD, 56 dp`() {
        show(BubbleClock(at(11))) { TodayScreen(TodaySamples.lunchtime, {}) }
        assertHeader(BubbleKind.FOOD)
    }

    @Test fun `F77_G4 Food at 11-00 - FOOD, 56 dp`() {
        show(BubbleClock(at(11))) { app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime) }
        assertHeader(BubbleKind.FOOD)
    }

    @Test fun `F77_G4 Progress at 11-00 - PROGRESS, 56 dp`() {
        show(BubbleClock(at(11))) { ProgressScreen(ProgressSamples.sample, {}, {}) }
        assertHeader(BubbleKind.PROGRESS)
    }

    @Test fun `F77_G4 More at 11-00 - SETTINGS, 56 dp`() {
        show(BubbleClock(at(11))) { MoreScreen(MoreUi()) {} }
        assertHeader(BubbleKind.SETTINGS)
    }

    // --- A-4: Today's header keeps every 1.9.3 control ---

    @Test fun `F84_G3 A-4 Today's header - one-tap gear, the menu, the calendar and the day arrows`() {
        var settings = 0
        var calendar = 0
        show { TodayScreen(TodaySamples.lunchtime, { settings++ }, onOpenCalendar = { calendar++ }) }
        compose.onNodeWithContentDescription(str(R.string.settings_title)).performClick()
        assertThat(settings).isEqualTo(1)
        compose.onNodeWithContentDescription(str(R.string.history_open_calendar)).performClick()
        assertThat(calendar).isEqualTo(1)
        compose.onAllNodes(hasContentDescription(str(R.string.cd_previous_day))).assertCountEquals(1)
        compose.onAllNodes(hasContentDescription(str(R.string.cd_next_day))).assertCountEquals(1)
        compose.onNodeWithContentDescription(str(R.string.cd_avatar_menu)).performClick()
        listOf(R.string.life_mode_menu, R.string.coach_menu, R.string.recently_deleted_title, R.string.my_foods_title)
            .forEach { compose.onAllNodes(hasText(str(it))).assertCountEquals(1) }
    }

    @Test fun `F84_G3 A-4 Today's header - the life-mode chip and the planned-day words stay visible`() {
        show { TodayScreen(TodaySamples.lunchtime.copy(lifeMode = LifeMode.TRAVEL, dayOffset = -1), {}) }
        compose.onAllNodes(hasText(str(app.kalil.ui.lifemode.modeName(LifeMode.TRAVEL)))).assertCountEquals(1)
        compose.onAllNodes(hasText(str(R.string.today_ahead_tomorrow))).assertCountEquals(1)
    }

    private fun str(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "font {0}")
        fun scales(): List<Array<Any>> = listOf(arrayOf(1f), arrayOf(2f))
    }
}
