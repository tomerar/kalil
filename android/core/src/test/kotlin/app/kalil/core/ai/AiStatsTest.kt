package app.kalil.core.ai

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T110 / R03: a simple 7-day success/failure count so a degrading free tier is visible. */
class AiStatsTest {
    @Test
    fun `counts per day, last 7 days only`() {
        var lines = emptyList<String>()
        lines = AiStats.record(lines, "2026-10-30", ok = true) // 8 days before → dropped later
        repeat(3) { lines = AiStats.record(lines, "2026-11-06", ok = true) }
        lines = AiStats.record(lines, "2026-11-07", ok = false)
        lines = AiStats.record(lines, "2026-11-07", ok = true)
        assertThat(AiStats.week(lines, "2026-11-07")).isEqualTo(AiStats.Week(ok = 4, failed = 1))
        assertThat(lines).hasSize(2) // old day pruned
    }

    @Test
    fun `broken lines are ignored`() {
        assertThat(AiStats.week(listOf("garbage", "2026-11-07,x,1"), "2026-11-07")).isEqualTo(AiStats.Week(0, 0))
    }
}
