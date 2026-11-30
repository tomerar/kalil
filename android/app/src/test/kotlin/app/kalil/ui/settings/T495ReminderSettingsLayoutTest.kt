package app.kalil.ui.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.unit.DpRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.navigation.SettingsSection
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertWithMessage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * T495 (owner 2026-11-30, S2): on his phone Settings › Reminders drew the „התראות“ / „סוללה“ cards on top of the
 * „כמה תזכורות“ row and the toggles — [ReminderSettingsSection] emitted three siblings into Settings' Anchor (a Box).
 * This renders the REAL place (SettingsScreen deep-linked to REMINDERS, Hilt graph) and compares bounds.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T495ReminderSettingsLayoutTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Before fun setUp() {
        hilt.inject()
        runBlocking { BackupSeed.seed(db) }
    }

    private fun bounds(text: String, substring: Boolean = false): DpRect =
        compose.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).onFirst()
            .getUnclippedBoundsInRoot()

    private fun assertCardsBelowControls(
        howOften: String,
        calm: String,
        lastNote: String,
        arrive: String,
        notif: String,
    ) {
        compose.setContent { KalilTheme { SettingsScreen(onBack = {}, section = SettingsSection.REMINDERS) } }
        compose.waitUntilAtLeastOneExists(hasText(lastNote, substring = true), 10_000)
        compose.waitUntilAtLeastOneExists(hasText(notif), 10_000)
        compose.waitForIdle()
        val intensityRow = bounds(calm)
        val note = bounds(lastNote, substring = true)
        val arriveTitle = bounds(arrive)
        val card = bounds(notif)
        assertWithMessage("„$howOften“ is above the segmented row").that(bounds(howOften).bottom)
            .isAtMost(intensityRow.top)
        assertWithMessage("the „$notif“ card title sits below the intensity row ($intensityRow vs $card)")
            .that(card.top).isAtLeast(intensityRow.bottom)
        assertWithMessage("the „$arrive“ title sits below the last reminder control ($note vs $arriveTitle)")
            .that(arriveTitle.top).isAtLeast(note.bottom)
        assertWithMessage("the card sits below its title").that(card.top).isAtLeast(arriveTitle.bottom)
    }

    @Test
    fun `T495 Settings Reminders - the Notifications card sits below the intensity row and the toggles`() =
        assertCardsBelowControls(
            howOften = "How often",
            calm = "Calm",
            lastNote = "No reminders and no Claude notifications",
            arrive = "So reminders arrive",
            notif = "Notifications",
        )

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `T495 Hebrew - the התראות card sits below the כמה תזכורות row and the toggles`() = assertCardsBelowControls(
        howOften = "כמה תזכורות",
        calm = "רגוע",
        lastNote = "בחלון הזה אין תזכורות",
        arrive = "שהתזכורות יגיעו",
        notif = "התראות",
    )
}
