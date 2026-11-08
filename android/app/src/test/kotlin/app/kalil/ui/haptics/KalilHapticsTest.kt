package app.kalil.ui.haptics

import android.view.HapticFeedbackConstants
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** T206 (FR-D03): the haptic vocabulary with API fallbacks and a per-type rate limit. */
class KalilHapticsTest {
    private var now = 1_000L
    private val played = mutableListOf<Int>()

    private fun haptics(sdk: Int) = KalilHaptics(sdk, clock = { now }) {
        played += it
        true
    }

    @Test
    fun `Android 15 plays every primary constant`() {
        val h = haptics(35)
        KalilHaptic.entries.forEach {
            h.perform(it)
            now += 1_000
        }
        assertThat(played).containsExactly(
            HapticFeedbackConstants.CONFIRM,
            HapticFeedbackConstants.REJECT,
            HapticFeedbackConstants.SEGMENT_TICK,
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
            HapticFeedbackConstants.CLOCK_TICK,
            HapticFeedbackConstants.LONG_PRESS,
            HapticFeedbackConstants.GESTURE_END,
        ).inOrder()
    }

    @Test
    fun `older Android falls back - and gesture end plays nothing below 30`() {
        val h = haptics(29)
        KalilHaptic.entries.forEach {
            h.perform(it)
            now += 1_000
        }
        assertThat(played).containsExactly(
            HapticFeedbackConstants.CONTEXT_CLICK,
            HapticFeedbackConstants.LONG_PRESS,
            HapticFeedbackConstants.CLOCK_TICK,
            HapticFeedbackConstants.TEXT_HANDLE_MOVE,
            HapticFeedbackConstants.CLOCK_TICK,
            HapticFeedbackConstants.LONG_PRESS,
        ).inOrder()
    }

    @Test
    fun `confirm and reject are rate limited to one per 300 ms, ticks never`() {
        val h = haptics(35)
        h.perform(KalilHaptic.CONFIRM)
        now += 100
        h.perform(KalilHaptic.CONFIRM) // a double tap: one buzz
        h.perform(KalilHaptic.REJECT) // a different type plays
        now += 300
        h.perform(KalilHaptic.CONFIRM)
        repeat(5) { h.perform(KalilHaptic.SEGMENT_TICK) }
        assertThat(played.count { it == HapticFeedbackConstants.CONFIRM }).isEqualTo(2)
        assertThat(played.count { it == HapticFeedbackConstants.REJECT }).isEqualTo(1)
        assertThat(played.count { it == HapticFeedbackConstants.SEGMENT_TICK }).isEqualTo(5)
    }
}
