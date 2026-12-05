package app.kalil.qa

import android.Manifest
import android.app.NotificationManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.habits.CravingTimer
import app.kalil.habits.FastingOngoing
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.SnackContent
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 003 T319 (U-D-09, U-D-18): fasting start/end on the card; the craving chip and its 10-minute timer. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F09DailyComfortsTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val nm get() = ctx.getSystemService(NotificationManager::class.java)

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    /** 13:00 now, eating 12:00–20:00. */
    private suspend fun eatingUntil20() {
        BackupSeed.seed(t.db)
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60))
        habits.syncFastLog() // the seed's last fast ended when today's window opened
    }

    @Test
    fun `F09_G3 Start fast now - fasting at once, lock screen follows, completes at next opening`() = runTest {
        eatingUntil20()
        assertThat(habits.currentState()).isInstanceOf(FastState.Eating::class.java)

        assertThat(habits.startFastNow()).isTrue()
        assertThat(habits.startFastNow()).isFalse() // never a second fast
        assertThat(habits.currentState()).isEqualTo(FastState.Fasting(opensInMin = 23 * 60, fastedMin = 0))
        FastingOngoing(ctx, habits, t.dayClock).update()
        assertThat(shadowOf(nm).allNotifications.single().actions.map { it.title.toString() }).contains("End fast")

        hours(2) // 15:00 — still inside the planned window: the early fast keeps running
        habits.syncFastLog()
        assertThat(habits.hasActiveFast()).isTrue()
        assertThat(habits.currentState()).isEqualTo(FastState.Fasting(opensInMin = 21 * 60, fastedMin = 120))

        hours(8) // 23:00 — the plan's fast; no second one is created
        habits.syncFastLog()
        assertThat(
            t.db.fastLogDao().all().count {
                it.deletedAt == null && it.status == FastStatus.ACTIVE
            },
        ).isEqualTo(1)

        hours(13.5) // 12:30 next day — the window opened at 12:00: completed
        habits.syncFastLog()
        assertThat(t.db.fastLogDao().all().maxBy { it.startAt }.status).isEqualTo(FastStatus.COMPLETED)
    }

    @Test
    fun `F09_M3 End fast from the card - recorded as ended early, the card shows the eating window again`() = runTest {
        eatingUntil20()
        habits.startFastNow()
        hours(1)
        habits.endFastNow()
        assertThat(t.db.fastLogDao().all().maxBy { it.startAt }.status).isEqualTo(FastStatus.BROKEN_EARLY)
        // 14:00 → the window closes at 20:00 as usual.
        assertThat(habits.currentState()).isEqualTo(FastState.Eating(closesInMin = 6 * 60))
    }

    @Test
    fun `F09_R3 End fast on an early fast after the window closed - it stays ended, no second fast that night`() =
        runTest {
            eatingUntil20()
            hours(5) // 18:00 — inside the window: start early
            habits.startFastNow()
            hours(3) // 21:00 — the plan's fast would have started at 20:00
            habits.endFastNow()
            habits.syncFastLog() // what the lock screen / the card refresh run right after
            assertThat(habits.hasActiveFast()).isFalse()
            assertThat(
                t.db.fastLogDao().all().count {
                    it.deletedAt == null &&
                        it.startAt >= t.clock.millis() - 4 * 3_600_000L
                },
            )
                .isEqualTo(1)
            assertThat(habits.currentState()).isInstanceOf(FastState.Eating::class.java)
        }

    @Test
    fun `F09_R4 fast ended by breakfast, then Start fast again - it really starts (never a dead button)`() = runTest {
        eatingUntil20()
        hours(19) // 08:00 next day — the plan says fasting until 12:00
        habits.syncFastLog()
        habits.endFastNow()
        assertThat(habits.currentState()).isInstanceOf(FastState.Eating::class.java) // the card offers Start
        assertThat(habits.startFastNow()).isTrue()
        assertThat(habits.currentState()).isInstanceOf(FastState.Fasting::class.java)
    }

    @Test
    fun `F09_M4 a forgotten meal added to yesterday never breaks tonight's fast`() = runTest {
        eatingUntil20()
        hours(9) // 22:00, fasting
        habits.syncFastLog()
        food.log(
            app.kalil.core.model.FoodSource.MANUAL,
            listOf(
                app.kalil.data.repo.NewItem(
                    "Lunch",
                    300.0,
                    500.0,
                    30.0,
                    50.0,
                    15.0,
                    app.kalil.core.model.ItemOrigin.MANUAL,
                ),
            ),
            day = java.time.LocalDate.parse(t.dayClock.today()).minusDays(1).toString(),
        )
        hours(14.5) // 12:30 next day: the window opened at 12:00
        habits.syncFastLog()
        assertThat(t.db.fastLogDao().all().maxBy { it.startAt }.status).isEqualTo(FastStatus.COMPLETED)
    }

    @Test
    fun `F09_U1 the card shows Start fast in the eating window and End fast (with a kind confirm) while fasting`() {
        var started = 0
        var ended = 0
        var s by androidx.compose.runtime.mutableStateOf(TodaySamples.lunchtime.copy(fasting = FastState.Eating(120)))
        compose.setContent {
            KalilTheme { TodayScreen(s, {}, onStartFast = { started++ }, onEndFast = { ended++ }) }
        }
        compose.onNodeWithText("Start fast now").performScrollTo().performClick()
        assertThat(started).isEqualTo(1)
        s = TodaySamples.lunchtime.copy(fasting = FastState.Fasting(opensInMin = 60, fastedMin = 600))
        compose.onNodeWithText("End fast").performScrollTo().performClick()
        compose.onNodeWithText("Break the fast now?").assertExists()
        compose.onNodeWithText("Yes, log it").performClick()
        assertThat(ended).isEqualTo(1)
    }

    @Test
    fun `F09_U2 afternoon - I want a snack in the Snack section opens the snack flow`() {
        var opened = 0
        compose.setContent {
            KalilTheme {
                app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime.copy(cravingChip = true), onCraving = {
                    opened++
                })
            }
        }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("I want a snack"))
        compose.onNodeWithText("I want a snack").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F09_U2 in Hebrew the chip and the fasting button read naturally`() {
        compose.setContent {
            KalilTheme {
                // 011 T611 (FR-H03): with no meal due, home's next step is „בא לי לנשנש“
                TodayScreen(
                    TodaySamples.lunchtime.copy(
                        cravingChip = true,
                        fasting = FastState.Eating(120),
                        nextAction = app.kalil.core.today.NextAction.None,
                    ),
                    {},
                )
            }
        }
        compose.onNodeWithText("התחל צום עכשיו").performScrollTo().assertExists()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("בא לי לנשנש"))
    }

    @Test
    fun `F09_I2 the 10-minute wait runs as an alarm, notifies when over, and the sheet picks up after`() {
        val timer = CravingTimer(ctx, t.dayClock)
        val ends = timer.start()
        assertThat(ends).isEqualTo(t.clock.millis() + 10 * 60_000L)
        runBlocking { timer.arm() } // start() arms in the background; this waits for it
        assertThat(FakeAlarms.keys()["CRAVING"]).isEqualTo(ends)
        timer.closed() // he left the sheet mid-wait: the wait keeps going
        assertThat(timer.endsAt()).isEqualTo(ends)
        assertThat(timer.awaitingAnswer()).isFalse()

        t.advance(10 * 60_000L)
        runBlocking { timer.fire() }
        assertThat(
            shadowOf(nm).allNotifications.single().extras.getString("android.title"),
        ).isEqualTo("10 minutes are up")
        assertThat(timer.awaitingAnswer()).isTrue() // Today reopens the sheet once

        compose.setContent {
            KalilTheme { SnackContent(500, emptyList(), {}, {}, {}, {}, waitEndsAt = ends - 1) }
        }
        compose.onNodeWithText("How do you feel now?").assertExists()
        timer.closed()
        assertThat(timer.endsAt()).isNull()
        assertThat(shadowOf(nm).allNotifications).isEmpty()
    }
}
