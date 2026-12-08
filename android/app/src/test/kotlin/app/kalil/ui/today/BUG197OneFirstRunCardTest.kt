package app.kalil.ui.today

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.MainActivity
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * BUG-197 (acceptance #23, F01 / F78 first-time): after a restore of data from before 1.9 the first-Today tips and
 * „מה זז“ both want Today's top — one first-run card at a time: the tips first (they lead the list), then „מה זז“.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class BUG197OneFirstRunCardTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var local: DeviceLocalStore

    @get:Rule(order = 1)
    val existingUser = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking {
                settings.setOnboardingDone(true)
                settings.setWhatsNewSeen(
                    ApplicationProvider.getApplicationContext<android.content.Context>()
                        .getString(app.kalil.R.string.whats_new_version),
                )
                BackupSeed.seed(db) // rows from before 1.9 → „מה זז“ shows
                local.markSafetyCheckDone()
                settings.setCoachMark(0) // a finished restore starts the first-Today tips (RestoreViewModel)
            }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun s(id: Int) = compose.activity.getString(id)

    @Test
    fun `BUG-197 after a restore the first-Today tip shows alone, then What moved`() {
        compose.waitUntilAtLeastOneExists(hasText(s(app.kalil.R.string.coach_ring)), WAIT_MS)
        compose.waitForIdle()
        assertThat(compose.onAllNodes(hasTestTag(WHAT_MOVED_TAG)).fetchSemanticsNodes()).isEmpty()
        compose.onNodeWithText(s(app.kalil.R.string.coach_skip)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(WHAT_MOVED_TAG), WAIT_MS)
        assertThat(compose.onAllNodes(hasText(s(app.kalil.R.string.coach_ring))).fetchSemanticsNodes()).isEmpty()
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
