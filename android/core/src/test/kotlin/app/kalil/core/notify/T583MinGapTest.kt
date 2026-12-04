package app.kalil.core.notify

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * T583 (FR-L30, A-5 (3)): a 60 s backstop per channel — a reminder channel is never armed sooner than
 * [AlarmPlan.MIN_GAP_MS] after that same channel last fired, whatever its planner asks (the water loop, K-4).
 * Channels without a notification (widget edges, planned entries, held) and other channels are not delayed.
 */
class T583MinGapTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val now = LocalDateTime.of(2026, 12, 3, 12, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `T583 a water alarm asked for 1 s after its own firing is armed 60 s after that firing`() {
        val state = AlarmState(
            channels = listOf(ChannelInput(AlarmChannel.WATER, Due.At(now + 1_000))),
            ledger = mapOf("WATER" to LedgerEntry(scheduledAt = now - 5_000, firedAt = now - 5_000)),
        )
        val water = AlarmPlan.plan(state, now, zone).single { it.channel == AlarmChannel.WATER }
        assertThat(water.at).isEqualTo(now - 5_000 + AlarmPlan.MIN_GAP_MS)
        assertThat(water.dueAt).isEqualTo(water.at)
    }

    @Test
    fun `T583 the gap is per channel - another channel's firing never delays this one`() {
        val state = AlarmState(
            channels = listOf(ChannelInput(AlarmChannel.MEAL, Due.At(now + 1_000))),
            ledger = mapOf("WATER" to LedgerEntry(scheduledAt = now - 5_000, firedAt = now - 5_000)),
        )
        assertThat(AlarmPlan.plan(state, now, zone).single().at).isEqualTo(now + 1_000)
    }

    @Test
    fun `T583 a time already past the gap is unchanged, and channels without a notification are never delayed`() {
        val state = AlarmState(
            channels = listOf(
                ChannelInput(AlarmChannel.WATER, Due.At(now + 2 * AlarmPlan.MIN_GAP_MS)),
                ChannelInput(AlarmChannel.WIDGET_EDGE, Due.At(now + 1_000)),
            ),
            ledger = mapOf(
                "WATER" to LedgerEntry(scheduledAt = now - 5_000, firedAt = now - 5_000),
                "WIDGET_EDGE" to LedgerEntry(scheduledAt = now - 5_000, firedAt = now - 5_000),
            ),
        )
        val plan = AlarmPlan.plan(state, now, zone).associateBy { it.channel }
        assertThat(plan.getValue(AlarmChannel.WATER).at).isEqualTo(now + 2 * AlarmPlan.MIN_GAP_MS)
        assertThat(plan.getValue(AlarmChannel.WIDGET_EDGE).at).isEqualTo(now + 1_000)
    }
}
