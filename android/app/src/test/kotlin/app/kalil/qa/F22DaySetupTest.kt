package app.kalil.qa

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.core.reminders.DaySetup
import app.kalil.notify.ReminderRepository
import app.kalil.ui.onboarding.DaySetupScreen
import app.kalil.ui.onboarding.DaySetupViewModel
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** F22 (003 US-E2, FR-E01–E03): "Your day" — the app fixes what it can compute; problems sit on the meal. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F22DaySetupTest : FlowTest() {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = Dispatchers.resetMain()

    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private fun scheduler() = app.kalil.notify.ReminderScheduler(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(),
        t.db,
        reminders,
        t.dayClock,
    )

    private fun notifier(s: app.kalil.data.settings.SettingsStore) = app.kalil.notify.ClaudeNotifier(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(),
        t.db,
        s,
        t.dayClock,
    )

    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }

    private fun vm(handle: SavedStateHandle = SavedStateHandle()): DaySetupViewModel = runBlocking {
        // The first-run defaults (DefaultSchedule): breakfast 08:00–09:30, lunch, snack, dinner 19:00–20:30.
        app.kalil.core.habits.DefaultSchedule.mealWindows.forEachIndexed { i, w ->
            t.db.mealWindowDao().upsert(
                app.kalil.data.entity.MealWindowEntity(
                    "mw$i",
                    1,
                    1,
                    null,
                    w.slot.name,
                    w.slot,
                    w.startMin,
                    w.endMin,
                    127,
                ),
            )
        }
        val s = settings(kotlinx.coroutines.CoroutineScope(Dispatchers.Default))
        DaySetupViewModel(handle, t.db, reminders, t.dayClock, s, scheduler(), notifier(s)).also { v ->
            withContext(Dispatchers.Default) { withTimeout(10_000) { v.state.first { it.windows.isNotEmpty() } } }
        }
    }

    private fun show(v: DaySetupViewModel) = compose.setContent {
        KalilTheme {
            val state by v.state.collectAsStateWithLifecycle()
            DaySetupScreen(state, v::setWake, v::setSleep, { i, a, b ->
                v.setWindow(i, a, b)
            }, v::fix, v::undoMove, { v.save() })
        }
    }

    private fun DaySetupViewModel.meal(slot: MealSlot) = state.value.windows.first { it.slot == slot }

    private fun tap(text: String, exact: Boolean = false) =
        compose.onNodeWithText(text, substring = !exact).performScrollTo().performTouchInput { click() }

    @Test
    fun `F22_G1 the 08-30 case - breakfast moves to 09-00 to 10-30 by itself, with an undo note, no error`() {
        val v = vm()
        v.setWake(at(8, 30))
        assertThat(v.meal(MealSlot.BREAKFAST).let { it.startMin to it.endMin }).isEqualTo(at(9) to at(10, 30))
        assertThat(v.state.value.problems).isEmpty()
        show(v)
        compose.onNodeWithText("Breakfast: now 09:00–10:30", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `F22_B1 a breakfast he set by hand stays - the problem is named on that meal and fixed with one real tap`() {
        val v = vm()
        v.setWindow(0, start = at(8), end = at(9, 30)) // he touched it
        v.setWake(at(8, 30))
        val p = v.state.value.problems.single()
        assertThat(p.kind).isEqualTo(DaySetup.Kind.MEAL_BEFORE_WAKE)
        show(v)
        compose.onNodeWithText("Breakfast at 08:00 is before you wake up (08:30).", substring = true)
            .performScrollTo().assertIsDisplayed()
        tap("Move to 09:00–10:30")
        compose.waitForIdle()
        assertThat(v.state.value.problems).isEmpty()
        assertThat(v.meal(MealSlot.BREAKFAST).startMin).isEqualTo(at(9))
    }

    @Test
    fun `F22_E1 AM-PM slip - sleep 11-00 asks 'did you mean 23-00' and one tap fixes it`() {
        val v = vm()
        v.setSleep(at(11))
        show(v)
        tap("Yes, I meant 23:00")
        compose.waitForIdle()
        assertThat(v.state.value.sleepMin).isEqualTo(at(23))
        assertThat(v.state.value.problems).isEmpty()
    }

    @Test
    fun `F22_M1 touched vs untouched - his lunch stays, the untouched breakfast follows the new wake-up`() {
        val v = vm()
        v.setWindow(1, start = at(13), end = at(14)) // lunch by hand
        v.setWake(at(6))
        assertThat(v.meal(MealSlot.LUNCH).let { it.startMin to it.endMin }).isEqualTo(at(13) to at(14))
        assertThat(v.meal(MealSlot.BREAKFAST).startMin).isEqualTo(at(6, 30))
    }

    @Test
    fun `F22_R1 undo puts the moved meal back and it then counts as his`() {
        val v = vm()
        v.setWake(at(8, 30))
        show(v)
        // Breakfast's "Undo" is the first one (the snack moved too).
        compose.onAllNodesWithText("Undo")[0].performScrollTo().performTouchInput { click() }
        compose.waitForIdle()
        assertThat(v.meal(MealSlot.BREAKFAST).startMin).isEqualTo(at(8))
        assertThat(v.state.value.problems.single().slot).isEqualTo(MealSlot.BREAKFAST) // now a suggestion, not a move
    }

    @Test
    fun `F22_I1 process death mid-edit keeps wake-up, moves and touched meals`() {
        val handle = SavedStateHandle()
        val v = vm(handle)
        v.setWake(at(8, 30))
        lateinit var st: app.kalil.data.settings.SettingsStore
        val restored =
            DaySetupViewModel(
                handle,
                t.db,
                reminders,
                t.dayClock,
                settings(kotlinx.coroutines.CoroutineScope(Dispatchers.Default)).also { st = it },
                scheduler(),
                notifier(st),
            )
        assertThat(restored.state.value.wakeMin).isEqualTo(at(8, 30))
        assertThat(restored.state.value.autoMoved.map { it.slot }).contains(MealSlot.BREAKFAST)
    }

    @Test
    fun `F22_U1 first-time, Hebrew - he only presses Continue with a broken meal - the day is saved, fixed and told`() {
        RuntimeEnvironment.setQualifiers("+iw")
        val v = vm()
        v.setWindow(3, start = at(21), end = at(22, 45)) // dinner into quiet hours
        show(v)
        compose.onNodeWithText("כבר בשעות השקט", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("הקדם ל-", substring = true).performScrollTo().assertIsDisplayed()
        tap("המשך עם התיקון האוטומטי", exact = true) // one button; it says it will fix (review M6)
        compose.waitUntil(10_000) { v.state.value.done }
        assertThat(v.state.value.fixedOnSave).isEqualTo(1)
        val dinner = runBlocking { t.db.mealWindowDao().all().single { it.mealSlot == MealSlot.DINNER } }
        assertThat(dinner.endMin).isAtMost(at(22))
    }

    @Test
    fun `F22_E2 an impossible day with no AM-PM guess - Continue sets a bedtime and says so`() {
        val v = vm()
        v.setWake(at(19)) // typed 19:00 instead of 07:00; sleep 23:00 → 4 h
        assertThat(v.state.value.problems.single().suggestedSleepMin).isNull()
        v.save()
        compose.waitUntil(10_000) { v.state.value.done }
        assertThat(v.state.value.sleepSetOnSave).isEqualTo(at(11)) // wake + 16 h, told in the confirmation
    }

    @Test
    fun `F22_U3 wake 08-30 - the 07-30 weigh-in and the 08-00 water start move into his day, and he is told`() {
        val v = vm()
        v.setWake(at(8, 30))
        v.save()
        compose.waitUntil(10_000) { v.state.value.done }
        assertThat(v.state.value.remindersMovedOnSave).isEqualTo(2)
        val all = runBlocking { reminders.all() }
        // T496 (owner 2026-11-30): the untouched weigh-in is not pinned — it follows the wake-up, 15 min after it.
        val weigh = all.single { it.type == app.kalil.core.model.ReminderType.WEIGH_IN }
        assertThat(weigh.schedule).isEqualTo(app.kalil.core.reminders.ReminderSchedule.Daily(at(7, 30)))
        assertThat(weigh.effectiveSchedule).isEqualTo(app.kalil.core.reminders.ReminderSchedule.Daily(at(8, 45)))
        val water = all.single { it.type == app.kalil.core.model.ReminderType.WATER }.schedule
            as app.kalil.core.reminders.ReminderSchedule.Interval
        assertThat(water.startMin).isEqualTo(at(9))
    }
}
