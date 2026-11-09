package app.kalil.celebrate

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.celebrate.Milestone
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import app.kalil.movement.MovementRepository
import app.kalil.ui.components.Celebration
import app.kalil.ui.haptics.KalilHaptics
import app.kalil.ui.haptics.LocalKalilHaptics
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** T236 (002 US-D8 #3): earned celebrations play once each, with a haptic, kindly, without motion if asked. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CelebrationsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()

    @After fun close() = t.close()

    @Test
    fun `a closed ring is celebrated once today - never again on the next check`() = runTest {
        BackupSeed.seed(t.db)
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        val c = Celebrations(t.db, MovementRepository(t.db, t.dayClock), settings, t.dayClock)
        assertThat(c.next(TODAY, listOf(0.5f, 0.3f, 0.1f))).isNull()
        assertThat(c.next(TODAY, listOf(1f, 0.3f, 0.1f))?.kind).isEqualTo(Milestone.RING_CLOSED)
        assertThat(c.next(TODAY, listOf(1f, 1f, 0.1f))).isNull()
    }

    @Test
    fun `SM-F-18 four checks at once celebrate the closed ring exactly once`() = runTest {
        BackupSeed.seed(t.db)
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s3.preferences_pb").also { it.delete() }
            },
        )
        val c = Celebrations(t.db, MovementRepository(t.db, t.dayClock), settings, t.dayClock)
        val played = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            List(4) { async { c.next(TODAY, listOf(1f, 0.3f, 0.1f)) } }.awaitAll()
        }
        assertThat(played.count { it?.kind == Milestone.RING_CLOSED }).isEqualTo(1)
    }

    @Test
    fun `SM-F-03 a full past day shown on Today plays nothing and leaves today's moment`() = runTest {
        BackupSeed.seed(t.db)
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s4.preferences_pb").also { it.delete() }
            },
        )
        val c = Celebrations(t.db, MovementRepository(t.db, t.dayClock), settings, t.dayClock)
        assertThat(c.next("2026-11-06", listOf(1f, 1f, 1f))).isNull() // yesterday, every ring closed
        assertThat(settings.celebrated()).isEmpty()
        assertThat(c.next(TODAY, listOf(1f, 0.3f, 0.1f))?.kind).isEqualTo(Milestone.RING_CLOSED)
    }

    @Test
    fun `reduce motion - no particles, still the line and the success haptic, then it ends`() {
        val played = mutableListOf<Int>()
        var done = false
        compose.setContent {
            CompositionLocalProvider(
                LocalKalilHaptics provides KalilHaptics(sdk = 35) {
                    played += it
                    true
                },
            ) {
                KalilTheme { Celebration(Milestone.FAST_COMPLETED, reduceMotion = true, onDone = { done = true }) }
            }
        }
        compose.onNodeWithText("Fast complete. Well done.").assertIsDisplayed()
        assertThat(played).containsExactly(android.view.HapticFeedbackConstants.CONFIRM)
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        assertThat(done).isFalse() // the line stays 2.5 s so it can be read
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        assertThat(done).isTrue()
    }

    private companion object {
        /** TestDb's clock: 2026-11-07 13:00 Bangkok. */
        const val TODAY = "2026-11-07"
    }
}
