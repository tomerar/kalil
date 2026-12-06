package app.kalil.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.WorkoutType
import app.kalil.data.TestDb
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.health.FakeHealthReader
import app.kalil.health.HealthConnectWorkouts
import app.kalil.health.HealthReader
import app.kalil.movement.MovementRepository
import app.kalil.ui.areas.MovementAreaScreen
import app.kalil.ui.areas.WatchLink
import app.kalil.ui.movement.MovementUi
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 012 T624 (FR-W01, W02, W03 c, W15; A-12, A-13; mockups 1 and 3): Settings › Health & watch shows the workouts switch
 * with a status line that follows the actual grant, the denied line, „מה שכבר נכנס נשאר“ when off, and ends with what
 * Kalil reads; Movement's „לחבר את השעון“ connects or hides for good.
 */
@RunWith(AndroidJUnit4::class)
class T624WatchSettingsTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb()

    @After fun close() = t.close()

    private val zone = ZoneId.of("Asia/Bangkok")
    private val today = LocalDate.parse("2026-11-07")
    private val run = WorkoutLogEntity(
        "hc-a",
        Instant.parse("2026-11-07T00:10:00Z").toEpochMilli(),
        0,
        null,
        "2026-11-07",
        WorkoutType.RUN,
        32,
        5_100,
        null,
        MeasureSource.HEALTH_CONNECT,
    )

    private fun show(w: WatchWorkoutsUi, onToggle: (Boolean) -> Unit = {}, onOpen: () -> Unit = {}) =
        compose.setContent {
            KalilTheme {
                HealthSettingsContent(
                    available = true,
                    enabled = false,
                    onToggle = {},
                    onOpenPermissions = onOpen,
                    watch = w,
                    onWatchToggle = onToggle,
                )
            }
        }

    @Test
    fun `F66_G1 on - the switch is on and the status line names the last workout`() {
        var toggled: Boolean? = null
        show(WatchWorkoutsUi(available = true, on = true, last = run, today = today, zone = zone), { toggled = it })
        compose.onNodeWithText("Workouts from your watch").assertIsOn()
        compose.onNodeWithText("Runs, gym and walks of 30+ min appear in Movement by themselves", substring = true)
            .assertExists()
        compose.onNodeWithText("Last: Run, Today", substring = true).assertExists()
        compose.onNodeWithText("7:10", substring = true).assertExists()
        compose.onNodeWithText(
            "Kalil reads your workouts and sleep to fill them in for you. It never reads calories burned.",
        ).assertExists()
        compose.onNodeWithText("Workouts from your watch").performClick()
        assertThat(toggled).isFalse()
    }

    @Test
    fun `R67 on with nothing yet - an honest status line`() {
        show(WatchWorkoutsUi(available = true, on = true, today = today, zone = zone))
        compose.onNodeWithText("No workouts from the watch yet").assertExists()
    }

    @Test
    fun `F66_B1 A-12 denied (or the flag on without the grant) - off, the denied line, permissions one tap away`() {
        var opened = 0
        show(WatchWorkoutsUi(available = true, on = false, denied = true), onOpen = { opened++ })
        compose.onNodeWithText("Workouts from your watch").assertIsOff()
        compose.onNodeWithText(
            "Kalil didn't get access to your workouts. You can allow it in Health Connect.",
        ).assertExists()
        compose.onNodeWithText("Open permissions").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun `FR-W15 off after imports - what already came in stays`() {
        show(WatchWorkoutsUi(available = true, on = false, last = run, today = today, zone = zone))
        compose.onNodeWithText("Workouts from your watch").assertIsOff()
        compose.onNodeWithText("What already came in stays").assertExists()
    }

    @Test
    fun `F66_B2 Health Connect missing or outdated - the switch can't be turned on and says why`() {
        show(WatchWorkoutsUi(available = false, needsUpdate = true))
        compose.onNodeWithText("Workouts from your watch").assertIsNotEnabled()
        compose.onNodeWithText("Health Connect needs an update before Kalil can read from it.").assertExists()
    }

    @Test
    fun `SC-W2 without the watch block Settings shows weight as before plus the rationale line`() {
        compose.setContent { KalilTheme { HealthSettingsContent(available = true, enabled = false, onToggle = {}) } }
        compose.onNodeWithText("Import weight from Health Connect").assertExists()
        compose.onNodeWithText("Workouts from your watch").assertDoesNotExist()
    }

    @Test
    fun `F66_U1 FR-W02 Movement's link connects, its X hides it, and it is absent when null`() {
        var connect = 0
        var hide = 0
        var link by androidx.compose.runtime.mutableStateOf<WatchLink?>(WatchLink({ connect++ }, { hide++ }))
        compose.setContent {
            KalilTheme { MovementAreaScreen(MovementUi(), {}, {}, {}, watchLink = link) { _, _, _, _ -> } }
        }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Connect your watch"))
        compose.onNodeWithText("Connect your watch").performClick()
        compose.onNodeWithContentDescription("Hide").performClick()
        assertThat(connect).isEqualTo(1)
        assertThat(hide).isEqualTo(1)
        link = null
        compose.onNodeWithText("Connect your watch").assertDoesNotExist()
    }

    @Test
    fun `FR-W01 W02 the dialog's answer - exercise turns it on and imports, anything less stays off and denied`() =
        runTest {
            val settings = SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    tmp.newFile("s.preferences_pb").also { it.delete() }
                },
            )
            val stamps = WriteClock.forDatabase(t.dayClock, t.db)
            val movement = MovementRepository(t.db, t.dayClock, stamps, ChangeWriter(t.db, t.dayClock, stamps))
            val reader = FakeHealthReader().apply {
                sessions = listOf(
                    HealthReader.ExerciseRead(
                        "a",
                        Instant.parse("2026-11-07T00:10:00Z"),
                        Instant.parse("2026-11-07T00:42:00Z"),
                        WORKOUT_RUNNING,
                        0,
                        null,
                    ),
                )
            }
            val watch = HealthConnectWorkouts(reader, movement, settings, t.dayClock)
            assertThat(watch.onPermissionResult(setOf(HealthConnectWorkouts.DISTANCE))).isFalse()
            assertThat(settings.healthConnectWorkouts.first()).isFalse()
            assertThat(settings.healthWorkoutsDenied.first()).isTrue()
            assertThat(t.db.workoutLogDao().all()).isEmpty()
            // Allowed later in Health Connect's own screen: back in Settings it turns on and imports (FR-W03 b).
            reader.granted = setOf(HealthConnectWorkouts.EXERCISE)
            watch.recheck()
            assertThat(settings.healthConnectWorkouts.first()).isTrue()
            assertThat(settings.healthWorkoutsDenied.first()).isFalse()
            assertThat(t.db.workoutLogDao().all().map { it.id }).containsExactly("hc-a")
            watch.disable()
            assertThat(settings.healthConnectWorkouts.first()).isFalse()
            assertThat(t.db.workoutLogDao().all().single().deletedAt).isNull() // FR-W15: it stays
        }

    @Test
    fun `FR-W02 PT-8 connecting hides Movement's link for good - only a yes, from any door`() = runTest {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        val stamps = WriteClock.forDatabase(t.dayClock, t.db)
        val movement = MovementRepository(t.db, t.dayClock, stamps, ChangeWriter(t.db, t.dayClock, stamps))
        val local = testLocal()
        val watch = HealthConnectWorkouts(FakeHealthReader(), movement, settings, t.dayClock, local)
        watch.onPermissionResult(emptySet()) // "no": the link stays
        assertThat(local.watchLinkHidden()).isFalse()
        watch.onPermissionResult(setOf(HealthConnectWorkouts.EXERCISE)) // Settings' switch or the link: one owner
        assertThat(local.watchLinkHidden()).isTrue()
    }

    @Test
    fun `FR-W02 the hidden link stays hidden - device-only`() = runTest {
        val local = testLocal()
        assertThat(local.watchLinkHidden()).isFalse()
        local.hideWatchLink()
        assertThat(local.watchLinkHidden()).isTrue()
    }

    private companion object {
        const val WORKOUT_RUNNING = 56
    }
}
