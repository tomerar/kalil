package app.kalil.closeday

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.ReminderType
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderSetting
import app.kalil.ui.settings.ReminderSettingsContent
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** T549 (FR-E10, A-9, G8-18): Settings › Reminders „סגירת היום“ — on by default at 21:00, its own row and words. */
@RunWith(AndroidJUnit4::class)
class F41CloseDaySettingsTest {
    @get:Rule val compose = createComposeRule()

    private fun defaults(quiet: QuietHours = ReminderRepository.DEFAULT_QUIET) =
        ReminderRepository.TYPES.map { ReminderRepository.default(it).copy(quiet = quiet) }

    @Test
    fun `F41_G1 A-9 Closing the day is on at 21-00 with what it does - off in one tap`() {
        var saved: ReminderSetting? = null
        compose.setContent { KalilTheme { ReminderSettingsContent(defaults(), { saved = it }) } }
        val row = compose.onNode(hasText("Closing the day") and isToggleable())
        row.assertIsOn()
        compose.onNodeWithText("One evening check", substring = true).assertExists()
        compose.onNodeWithText("At 21:00", substring = true).assertExists()
        row.performSemanticsAction(SemanticsActions.OnClick)
        assertThat(saved!!.type).isEqualTo(ReminderType.CLOSE_DAY)
        assertThat(saved!!.enabled).isFalse()
        assertThat(saved!!.schedule).isEqualTo(ReminderSchedule.Daily(21 * 60))
    }

    @Test
    fun `F41_E1 G8-18 a time inside quiet hours says when it really comes - never the red warning`() {
        val quiet = QuietHours(22 * 60 + 30, 7 * 60)
        val settings = defaults(quiet).map {
            if (it.type == ReminderType.CLOSE_DAY) it.copy(schedule = ReminderSchedule.Daily(23 * 60)) else it
        }
        compose.setContent { KalilTheme { ReminderSettingsContent(settings, {}) } }
        compose.onNodeWithText("Inside quiet hours, so it comes at", substring = true).assertExists()
        compose.onNodeWithText("22:00", substring = true).assertExists()
        compose.onNodeWithText("inside quiet hours", substring = true).assertDoesNotExist()
    }
}
