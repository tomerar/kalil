package app.kalil.qa

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.reminders.WeighInReply
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.ui.settings.HealthSettingsContent
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 003 T320 (U-D-08, U-O-19): the weigh-in notification answers; a Health Connect "no" is explained. */
@RunWith(AndroidJUnit4::class)
class F08WeighInAnswerTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val nm get() = ctx.getSystemService(NotificationManager::class.java)
    private val scheduler by lazy {
        ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock).apply { createChannels() }
    }

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun shown(): Notification = shadowOf(nm).allNotifications.single()

    @Test
    fun `F08_G2 typed 92,4 kg in the notification - saved, and it says so`() {
        val reply = WeighInReply.parse("92,4 kg")
        assertThat(reply).isEqualTo(WeighInReply.Result.Saved(92.4))
        scheduler.answerWeighIn(reply)
        assertThat(shown().extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Saved: \u206892.4\u2069 kg")
        assertThat(shown().actions).isNull() // nothing more to do; it leaves by itself
    }

    @Test
    fun `F08_B4 typed words - not saved, the reason and the reply box again`() {
        scheduler.answerWeighIn(WeighInReply.parse("about ninety"))
        val n = shown()
        assertThat(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            .isEqualTo("Not saved — type just the number, for example 92.4")
        assertThat(n.actions.single().remoteInputs).isNotEmpty()
        scheduler.answerWeighIn(WeighInReply.parse("924"))
        assertThat(shown().extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            .isEqualTo("Not saved — a weight between 25 and 350 kg")
    }

    @Test
    @Config(qualifiers = "iw")
    fun `F08_G2 in Hebrew - נשמר`() {
        scheduler.answerWeighIn(WeighInReply.Result.Saved(92.4))
        assertThat(shown().extras.getString(Notification.EXTRA_TITLE)).isEqualTo("נשמר: \u206892.4\u2069 ק״ג")
    }

    @Test
    fun `F12_U2 Health Connect declined - explained, with the permissions screen one tap away`() {
        var opened = 0
        compose.setContent {
            KalilTheme {
                HealthSettingsContent(available = true, enabled = false, onToggle = {
                }, denied = true, onOpenPermissions = { opened++ })
            }
        }
        compose.onNodeWithText(
            "Kalil didn't get access to your weight. You can allow it in Health Connect.",
        ).assertExists()
        compose.onNodeWithText("Open permissions").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun `F12_U3 Health Connect needs an update - the update button, not a dead switch`() {
        var updated = 0
        compose.setContent {
            KalilTheme {
                HealthSettingsContent(available = false, enabled = false, onToggle = {
                }, needsUpdate = true, onUpdate = { updated++ })
            }
        }
        compose.onNodeWithText("Update Health Connect").performClick()
        assertThat(updated).isEqualTo(1)
    }
}
