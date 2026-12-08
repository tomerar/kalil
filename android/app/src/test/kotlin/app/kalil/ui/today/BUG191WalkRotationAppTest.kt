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
 * BUG-191 (acceptance #17, H-6) in the real app: „מה זז“ › „הראה לי“, then the activity is recreated on step 2 (a
 * rotation) — the walk is still on step 2, and finishing it still marks „מה זז“ done (it is not offered again).
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class BUG191WalkRotationAppTest {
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
            }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun s(id: Int) = compose.activity.getString(id)

    @Test
    fun `BUG-191 a recreate on step 2 keeps the walk, and its end still marks What moved done`() {
        compose.waitUntilAtLeastOneExists(hasTestTag(WHAT_MOVED_TAG), WAIT_MS)
        compose.onNodeWithText(s(app.kalil.R.string.moved_show)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(s(app.kalil.R.string.coach_1)), WAIT_MS)
        compose.onNodeWithText(s(app.kalil.R.string.coach_next_tip)).performClick()
        compose.onNodeWithText(s(app.kalil.R.string.coach_2)).assertExists()

        compose.activityRule.scenario.recreate() // rotation
        compose.waitUntilAtLeastOneExists(hasText(s(app.kalil.R.string.coach_2)), WAIT_MS)

        compose.onNodeWithText(s(app.kalil.R.string.coach_next_tip)).performClick()
        compose.onNodeWithText(s(app.kalil.R.string.coach_done)).performClick()
        compose.waitUntil(WAIT_MS) { runBlocking { local.whatMovedDone() } }
        assertThat(runBlocking { local.whatMovedDone() }).isTrue()
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
