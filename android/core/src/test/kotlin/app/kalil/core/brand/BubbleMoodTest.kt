package app.kalil.core.brand

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * 014 T665 (FR-V13, D-104, A-16, plan §5): the header bubble follows the time of the logical day and one-shot actions
 * — never a value. Bands are counted in minutes from the day start (as `CloseDay.absorbs`).
 */
class BubbleMoodTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private fun mood(min: Int, close: Int? = at(21), dayStart: Int = 4, event: BubbleEvent? = null) =
        BubbleMoods.of(min, dayStartHour = dayStart, closeDayMinute = close, event = event)

    @Test
    fun `FR-V13 the default bands - day start 4, close at 21`() {
        assertThat(mood(at(4))).isEqualTo(BubbleMood.MORNING)
        assertThat(mood(at(10, 59))).isEqualTo(BubbleMood.MORNING)
        assertThat(mood(at(11))).isEqualTo(BubbleMood.COMPANION)
        assertThat(mood(at(20, 59))).isEqualTo(BubbleMood.COMPANION)
        assertThat(mood(at(21))).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(23, 59))).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(0, 30))).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(3, 59))).isEqualTo(BubbleMood.SLEEPY)
    }

    @Test
    fun `A-16 close-day off - SLEEPY from 21-00`() {
        assertThat(mood(at(20, 59), close = null)).isEqualTo(BubbleMood.COMPANION)
        assertThat(mood(at(21), close = null)).isEqualTo(BubbleMood.SLEEPY)
        assertThat(BubbleMoods.DEFAULT_CLOSE_MINUTE).isEqualTo(at(21))
    }

    @Test
    fun `FR-V13 a non-default day start of 6 - 05-00 is still last night, 06-00 is morning`() {
        assertThat(mood(at(5), dayStart = 6)).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(5, 59), dayStart = 6)).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(6), dayStart = 6)).isEqualTo(BubbleMood.MORNING)
        assertThat(mood(at(10, 59), dayStart = 6)).isEqualTo(BubbleMood.MORNING)
        assertThat(mood(at(11), dayStart = 6)).isEqualTo(BubbleMood.COMPANION)
        // With day start 6 the hours 04:00–05:59 belong to the night before.
        assertThat(mood(at(4), dayStart = 6)).isEqualTo(BubbleMood.SLEEPY)
    }

    @Test
    fun `A-16 a close-day time after midnight - 00-30 with day start 4`() {
        assertThat(mood(at(23, 30), close = at(0, 30))).isEqualTo(BubbleMood.COMPANION)
        assertThat(mood(at(0, 29), close = at(0, 30))).isEqualTo(BubbleMood.COMPANION)
        assertThat(mood(at(0, 30), close = at(0, 30))).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(3, 59), close = at(0, 30))).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(4), close = at(0, 30))).isEqualTo(BubbleMood.MORNING)
    }

    @Test
    fun `A-16 a close-day time at or before 11-00 - no COMPANION band`() {
        val close = at(10, 30)
        assertThat(mood(at(10, 29), close = close)).isEqualTo(BubbleMood.MORNING)
        assertThat(mood(at(10, 30), close = close)).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(11), close = close)).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(18), close = close)).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(11), close = at(11))).isEqualTo(BubbleMood.SLEEPY)
        val minutes = (0 until 24 * 60).map { mood(it, close = close) }.toSet()
        assertThat(minutes).doesNotContain(BubbleMood.COMPANION)
    }

    @Test
    fun `FR-V13 one-shot events win over the band - save, closed day, Claude reading`() {
        listOf(at(5), at(12), at(22)).forEach { m ->
            assertThat(mood(m, event = BubbleEvent.Saved)).isEqualTo(BubbleMood.NICE_JOB)
            assertThat(mood(m, event = BubbleEvent.DayClosed)).isEqualTo(BubbleMood.CLOSED)
            assertThat(mood(m, event = BubbleEvent.ClaudeReading)).isEqualTo(BubbleMood.THINKING)
        }
        assertThat(BubbleMoods.HOP_MILLIS).isEqualTo(1_800L)
    }

    @Test
    fun `every day start - the day starts in MORNING, the minute before is SLEEPY`() {
        (0..10).forEach { start ->
            // a day that starts before 11:00 (the app allows 0..23; 4 is the default)
            val moods = (0 until 24 * 60).map { mood(it, dayStart = start) }
            assertThat(mood(at(start), dayStart = start)).isEqualTo(BubbleMood.MORNING)
            assertThat(mood(Math.floorMod(at(start) - 1, 24 * 60), dayStart = start)).isEqualTo(BubbleMood.SLEEPY)
            assertThat(moods.toSet()).isAnyOf(
                setOf(BubbleMood.MORNING, BubbleMood.COMPANION, BubbleMood.SLEEPY),
                setOf(BubbleMood.MORNING, BubbleMood.SLEEPY),
            )
        }
    }

    /**
     * SC-V5 (structural): the bubble has no input that carries a value — the rule takes the minute, the day start,
     * the close-day minute and an event; every event is an object with no fields. A save with weight up or down,
     * calories under or over, gives the same mood.
     */
    @Test
    fun `F78_M1 SC-V5 no value input - the rule's parameters and the events carry no numbers`() {
        val of = BubbleMoods::class.java.declaredMethods.single { it.name == "of" }
        assertThat(of.parameterTypes.toList()).containsExactly(
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaObjectType,
            BubbleEvent::class.java,
        ).inOrder()
        assertThat(BubbleEvent.ALL).containsExactly(BubbleEvent.Saved, BubbleEvent.DayClosed, BubbleEvent.ClaudeReading)
        BubbleEvent.ALL.forEach { e ->
            val fields = e.javaClass.declaredFields.filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
            assertThat(fields).isEmpty()
        }
        assertThat(BubbleMood.entries.map { it.name }).containsExactly(
            "MORNING",
            "COMPANION",
            "SLEEPY",
            "NICE_JOB",
            "CLOSED",
            "THINKING",
        )
    }
}
