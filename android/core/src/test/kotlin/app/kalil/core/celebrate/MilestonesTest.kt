package app.kalil.core.celebrate

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 002 US-D8 #3: earned celebrations only — each milestone once, never for partial progress. */
class MilestonesTest {
    private val day = LocalDate.of(2026, 11, 9)
    private val none = MilestoneFacts(day, rings = listOf(0.5f, 0.4f, 0.2f))

    @Test
    fun `nothing earned - nothing celebrated`() {
        assertThat(Milestones.due(none, emptySet())).isEmpty()
    }

    @Test
    fun `the first ring that closes today - once, by ring`() {
        val facts = none.copy(rings = listOf(1f, 0.4f, 1f))
        val due = Milestones.due(facts, emptySet())
        assertThat(due.map { it.kind }).containsExactly(Milestone.RING_CLOSED)
        // Already celebrated today → nothing more for rings, even a second ring.
        assertThat(Milestones.due(facts, due.map { it.key }.toSet())).isEmpty()
        // Tomorrow it can happen again.
        assertThat(Milestones.due(facts.copy(day = day.plusDays(1)), due.map { it.key }.toSet())).hasSize(1)
    }

    @Test
    fun `fast completed, weekly plan met, new trend low - each its own key, all at once is fine`() {
        val facts = none.copy(fastCompletedId = "f9", weekMet = LocalDate.of(2026, 11, 9), newLowKg = 91.2)
        val due = Milestones.due(facts, emptySet())
        assertThat(
            due.map {
                it.kind
            },
        ).containsExactly(Milestone.FAST_COMPLETED, Milestone.WEEK_PLAN_MET, Milestone.NEW_LOW)
            .inOrder()
        assertThat(due.map { it.key }).containsExactly("fast:f9", "week:2026-11-09", "low:2026-11-09")
    }

    @Test
    fun `a fixed order - the ring first, then the fast`() {
        val facts = none.copy(rings = listOf(1f, 0f, 0f), fastCompletedId = "f9")
        assertThat(Milestones.due(facts, emptySet()).first().kind).isEqualTo(Milestone.RING_CLOSED)
    }

    @Test
    fun `new low - a real weigh-in today whose trend is the lowest yet, never an interpolated or first point`() {
        fun p(d: Long, trend: Double, interpolated: Boolean = false) =
            app.kalil.core.trend.TrendPoint(day.minusDays(d), trend, trend, interpolated, outlier = false)
        assertThat(Milestones.newLow(listOf(p(2, 92.0), p(1, 91.8), p(0, 91.6)), day)).isEqualTo(91.6)
        assertThat(Milestones.newLow(listOf(p(2, 91.0), p(1, 91.8), p(0, 91.6)), day)).isNull()
        assertThat(Milestones.newLow(listOf(p(1, 92.0), p(0, 91.6, interpolated = true)), day)).isNull()
        assertThat(Milestones.newLow(listOf(p(0, 91.6)), day)).isNull()
    }
}
