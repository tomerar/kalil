package app.kalil.core.fasting

import app.kalil.core.habits.FastState
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T222 (US-D6 #1, F19 E1): what the ongoing fasting notification shows, and when it updates (≤ 15 min). */
class FastingNotificationModelTest {
    private val now = 1_000_020_000L // a whole minute (16 667 min)
    private val min = 60_000L

    @Test
    fun `fasting - countdown to the window, progress of the fast, End fast action`() {
        val c = FastingNotificationModel.content(FastState.Fasting(opensInMin = 120, fastedMin = 840), now)!!
        assertThat(c.phase).isEqualTo(FastingNotificationModel.Phase.FASTING)
        assertThat(c.endsAt).isEqualTo(now + 120 * min)
        assertThat(c.progress).isWithin(0.001f).of(840f / 960f)
        assertThat(c.canEndFast).isTrue()
    }

    @Test
    fun `kitchen closed after a cut-off - counts down to reopening, no End fast`() {
        val c = FastingNotificationModel.content(FastState.KitchenClosed(opensInMin = 300), now)!!
        assertThat(c.phase).isEqualTo(FastingNotificationModel.Phase.KITCHEN_CLOSED)
        assertThat(c.endsAt).isEqualTo(now + 300 * min)
        assertThat(c.canEndFast).isFalse()
    }

    @Test
    fun `eating window - counts down to the close, no ongoing nag outside a fast when off`() {
        val c = FastingNotificationModel.content(FastState.Eating(closesInMin = 45), now)!!
        assertThat(c.phase).isEqualTo(FastingNotificationModel.Phase.EATING)
        assertThat(c.endsAt).isEqualTo(now + 45 * min)
        assertThat(FastingNotificationModel.content(FastState.Off, now)).isNull()
        assertThat(FastingNotificationModel.content(FastState.Open(closesInMin = 600), now)).isNull()
    }

    @Test
    fun `F19_E1 cadence - at most every 15 min, and exactly at the next phase edge`() {
        val long = FastingNotificationModel.content(FastState.Fasting(opensInMin = 120, fastedMin = 600), now)!!
        assertThat(FastingNotificationModel.nextUpdateAt(long, now)).isEqualTo(now + 15 * min)
        val soon = FastingNotificationModel.content(FastState.Fasting(opensInMin = 7, fastedMin = 953), now)!!
        assertThat(FastingNotificationModel.nextUpdateAt(soon, now)).isEqualTo(now + 7 * min)
    }

    @Test
    fun `progress never leaves 0 to 1`() {
        val over = FastingNotificationModel.content(FastState.Fasting(opensInMin = 0, fastedMin = 2000), now)!!
        assertThat(over.progress).isEqualTo(1f)
    }

    @Test
    fun `F19_E1 only a fast refreshes every 15 min - other phases wake at their edge, the kitchen closing too`() {
        val eating = FastingNotificationModel.content(FastState.Eating(closesInMin = 300), now)!!
        assertThat(FastingNotificationModel.nextUpdateAt(eating, now)).isEqualTo(now + 300 * min)
        assertThat(FastingNotificationModel.nextEdgeAt(FastState.Open(closesInMin = 90), now)).isEqualTo(now + 90 * min)
        assertThat(FastingNotificationModel.nextEdgeAt(FastState.Off, now)).isNull()
    }

    @Test
    fun `the countdown ends on the minute (seconds are dropped)`() {
        val c = FastingNotificationModel.content(FastState.Fasting(opensInMin = 10, fastedMin = 950), now + 42_000)!!
        assertThat(c.endsAt).isEqualTo(now + 10 * min)
    }
}
