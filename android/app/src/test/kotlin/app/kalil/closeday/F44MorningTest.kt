package app.kalil.closeday

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.Lapse
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.core.today.NextAction
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * T551 (FR-E50…E52, FR-E70, FR-E71, A-12, A-13): the yesterday card and the morning's kind line on Today. Today is Sat
 * 2026-11-07 (Bangkok), yesterday 2026-11-06; target 2,000; default windows (the snack is not open, NC-3).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F44MorningTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()).apply { withMorning = true } }
    private val days by lazy { DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock) }
    private val yesterday = "2026-11-06"

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun at(day: Int, hour: Int, minute: Int) {
        val zone = ZoneId.of("Asia/Bangkok")
        val target = ZonedDateTime.of(2026, 11, day, hour, minute, 0, 0, zone).toInstant()
        rig.t.advance(target.toEpochMilli() - rig.t.clock.millis())
    }

    private fun profile() = runBlocking {
        val now = rig.t.clock.millis()
        ProfileRepository(rig.t.db.profileDao(), rig.t.dayClock).save(
            ProfileEntity(
                createdAt = now,
                updatedAt = now,
                sex = Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                manualTargetKcal = 2000,
                proteinTargetG = 140,
            ),
        )
    }

    /** A logged day before yesterday, so the morning has history (U1: a fresh install says nothing). */
    private fun history(vararg day: String) = day.forEach { rig.log("Toast", 300.0, MealSlot.BREAKFAST, it) }

    private fun show() {
        profile()
        compose.setContent { rig.TodayWithCloseDay() }
        until { !vm().state.value.loading }
    }

    private fun vm() = rig.restarted ?: rig.vm

    private fun action() = vm().state.value.nextAction

    private fun node(m: SemanticsMatcher): SemanticsNodeInteraction {
        until { compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
        return compose.onAllNodes(m)[0]
    }

    private fun tap(m: SemanticsMatcher) {
        rig.taps++
        node(m).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun exists(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()

    private fun text(t: String, substring: Boolean = false) = hasText(t, substring = substring)

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    /** A restart: a new Today view model on the same data and device marks. */
    private fun restart() {
        rig.restart()
        until { rig.restarted?.state?.value?.loading == false }
    }

    private fun dinnerOpen() {
        rig.log("Eggs", 400.0, MealSlot.BREAKFAST, yesterday)
        rig.log("Salad", 600.0, MealSlot.LUNCH, yesterday)
    }

    @Test
    fun `F44_G3 F44_R1 08-30 dinner open - hero, Fill in, Regular on yesterday, gone, budget 2, Undo brings it back`() {
        at(7, 8, 30)
        dinnerOpen()
        show()
        until { action() == NextAction.Yesterday(listOf(MealSlot.DINNER), 0) }
        node(text("Yesterday's missing: Dinner"))
        tap(text("Fill in"))
        node(text("Close yesterday") and heading)
        tap(hasContentDescription("Regular meal", substring = true))
        until { rig.live(yesterday).any { it.entry.mealSlot == MealSlot.DINNER } }
        assertThat(rig.taps).isEqualTo(2) // P10: the card's button + the size
        assertThat(rig.live("2026-11-07")).isEmpty() // FR-E51: it counts for yesterday
        until { action() !is NextAction.Yesterday }
        // R1: Undo of the log that finished yesterday → the card is back (before 12:00).
        tap(text("Undo")) // the sheet's snackbar
        until { rig.live(yesterday).none { it.entry.mealSlot == MealSlot.DINNER } }
        until { action() is NextAction.Yesterday }
    }

    @Test
    fun `F44_B1 11-59 shown, 12-01 not`() {
        at(7, 11, 59)
        dinnerOpen()
        show()
        until { action() is NextAction.Yesterday }
        at(7, 12, 1)
        restart()
        until { action() !is NextAction.Yesterday }
        assertThat(exists(text("Yesterday's missing", substring = true))).isFalse()
    }

    @Test
    fun `F44_B2 yesterday closed as PARTIAL - no card`() {
        at(7, 8, 30)
        dinnerOpen()
        runBlocking { days.setState(yesterday, DayStateKind.PARTIAL) }
        show()
        until { !vm().state.value.loading && action() !is NextAction.Yesterday }
        compose.waitForIdle()
        assertThat(action()).isNotInstanceOf(NextAction.Yesterday::class.java)
        assertThat(exists(text("Yesterday's missing", substring = true))).isFalse()
    }

    @Test
    fun `F44_B3 FR-E52 two quiet days - the life-mode card with line B's words, no yesterday card on top`() {
        at(7, 8, 30)
        history("2026-11-04")
        show()
        until { action() == NextAction.SuggestLifeMode }
        node(text("Good to have you back", substring = true))
        node(text("Sick, travelling or taking a break?", substring = true))
        assertThat(exists(text("Yesterday's missing", substring = true))).isFalse()
        assertThat(exists(text("Nothing logged yesterday", substring = true))).isFalse()
    }

    @Test
    fun `F44_G4 A-12 line A - yesterday not logged, not paused - in the card, once`() {
        at(7, 8, 30)
        history("2026-11-05")
        show()
        until { vm().state.value.lapse == Lapse.MISSED }
        node(text("Nothing logged yesterday — that's okay", substring = true))
        node(text("Yesterday's missing: Breakfast, Lunch, Dinner"))
        // The next morning with yesterday still empty is the life-mode card's (FR-E52) — line A was said once.
        at(8, 8, 30)
        restart()
        until { action() == NextAction.SuggestLifeMode }
        assertThat(vm().state.value.lapse).isNull()
        assertThat(exists(text("Nothing logged yesterday", substring = true))).isFalse()
    }

    @Test
    fun `F44_G5 A-12 line B - back after 2 missed days, on the first logged day only`() {
        at(7, 8, 30)
        history("2026-11-04")
        rig.log("Coffee", 50.0, MealSlot.BREAKFAST) // today: he's back
        show()
        until { vm().state.value.lapse == Lapse.BACK }
        node(text("Good to have you back", substring = true))
        at(8, 8, 30) // the day after: yesterday (the 7th) is logged → no line
        restart()
        until { vm().state.value.dayOffset == 0 && vm().state.value.day == "2026-11-08" }
        compose.waitForIdle()
        assertThat(vm().state.value.lapse).isNull()
    }

    @Test
    fun `F44_E3 A-13 a 130 percent day - line C as a one-line card, the close button hides it for today`() {
        at(7, 8, 30)
        rig.log("Eggs", 800.0, MealSlot.BREAKFAST, yesterday)
        rig.log("Pasta", 900.0, MealSlot.LUNCH, yesterday)
        rig.log("Pizza", 900.0, MealSlot.DINNER, yesterday) // 2,600 of 2,000
        history("2026-11-05")
        show()
        until { vm().state.value.lapse == Lapse.CALM }
        node(text("One day doesn't change the trend — today is a normal day."))
        assertThat(exists(text("big day", substring = true))).isFalse()
        assertThat(runBlocking { rig.local.morningMarks() }.lastCalm).isEqualTo("2026-11-07")
        tap(hasContentDescription("Hide this line for today"))
        until { vm().state.value.lapse == null }
        restart()
        compose.waitForIdle()
        assertThat(vm().state.value.lapse).isNull()
    }

    @Test
    fun `F44_E3 120 percent - no line`() {
        at(7, 8, 30)
        rig.log("Eggs", 800.0, MealSlot.BREAKFAST, yesterday)
        rig.log("Pasta", 800.0, MealSlot.LUNCH, yesterday)
        rig.log("Soup", 800.0, MealSlot.DINNER, yesterday) // 2,400 of 2,000
        history("2026-11-05")
        show()
        until { action() !is NextAction.Yesterday && !vm().state.value.loading }
        compose.waitForIdle()
        assertThat(vm().state.value.lapse).isNull()
        assertThat(exists(text("One day doesn't change the trend", substring = true))).isFalse()
    }

    @Test
    fun `F44_I1 Not now - hidden after a restart that day, shown again the next morning`() {
        at(7, 8, 30)
        dinnerOpen()
        show()
        until { action() is NextAction.Yesterday }
        tap(hasContentDescription("More for yesterday's card"))
        tap(text("Not now"))
        until { action() !is NextAction.Yesterday }
        restart()
        compose.waitForIdle()
        assertThat(action()).isNotInstanceOf(NextAction.Yesterday::class.java)
        at(8, 8, 30) // the 7th has nothing → open again
        restart()
        until { action() is NextAction.Yesterday }
    }

    @Test
    fun `F44_G6 R9 back after a lapse of 40 days - line B still shows`() {
        at(7, 8, 30)
        history("2026-09-28") // 40 days ago: nothing in the last 30 days, but not a fresh install
        rig.log("Coffee", 50.0, MealSlot.BREAKFAST) // today: he's back
        show()
        until { vm().state.value.lapse == Lapse.BACK }
        node(text("Good to have you back", substring = true))
    }

    @Test
    fun `F44_U1 a fresh install with no history - no line`() {
        at(7, 8, 30)
        show()
        compose.waitForIdle()
        until { !vm().state.value.loading }
        assertThat(vm().state.value.lapse).isNull()
    }

    @Test
    fun `F42_E3 a photo snapped yesterday counts in yesterday's card, not today's`() {
        at(7, 8, 30)
        dinnerOpen()
        runBlocking {
            rig.food.snap(app.kalil.data.repo.SnapRequest("p-y", "photos/p-y.jpg", MealSlot.DINNER, day = yesterday))
        }
        show()
        until { action() == NextAction.Yesterday(emptyList(), 1) }
        node(text("Yesterday: 1 photo waiting"))
        assertThat(vm().state.value.pendingPhotos).isEqualTo(0) // today's line says nothing
    }
}
