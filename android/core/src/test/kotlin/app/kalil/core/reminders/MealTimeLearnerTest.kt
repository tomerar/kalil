package app.kalil.core.reminders

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

class MealTimeLearnerTest {
    private val il = 120 // Israel winter offset (minutes)
    private val now = at(LocalDate.of(2026, 11, 9), 20, 0)
    private val lunch = MealWindow(MealSlot.LUNCH, 12 * 60, 13 * 60 + 30)
    private val dinner = MealWindow(MealSlot.DINNER, 19 * 60, 21 * 60)

    private fun at(d: LocalDate, h: Int, m: Int, offset: Int = il): Long =
        LocalDateTime.of(d, LocalTime.of(h, m)).toInstant(ZoneOffset.ofTotalSeconds(offset * 60)).toEpochMilli()

    private fun sample(
        dayOfMonth: Int,
        h: Int,
        m: Int = 0,
        slot: MealSlot = MealSlot.LUNCH,
        offset: Int = il,
        month: Int = 11,
        createdDelayMin: Long = 2,
        copiedFromId: String? = null,
        normal: Boolean = true,
    ): MealSample {
        val logged = at(LocalDate.of(2026, month, dayOfMonth), h, m, offset)
        return MealSample(slot, logged, offset, logged + createdDelayMin * 60_000, copiedFromId, normalMode = normal)
    }

    /** Lunch at 14:00 on Nov 2…8 (7 days). */
    private val lateLunches = (2..8).map { sample(it, 14) }

    @Test
    fun `F27_G2 G14 seven lunches at 14 00 suggest moving a 12 00 window`() {
        val s = MealTimeLearner.suggestions(lateLunches, listOf(lunch, dinner), now).single()
        assertThat(s.slot).isEqualTo(MealSlot.LUNCH)
        assertThat(s.usualMin).isEqualTo(14 * 60)
        assertThat(s.current).isEqualTo(lunch)
        assertThat(s.suggested).isEqualTo(MealWindow(MealSlot.LUNCH, 14 * 60, 15 * 60 + 30))
        assertThat(s.samples).isEqualTo(7)
    }

    @Test
    fun `G14 fewer than 7 samples suggest nothing`() {
        assertThat(MealTimeLearner.suggestions(lateLunches.drop(1), listOf(lunch), now)).isEmpty()
        assertThat(MealTimeLearner.usualMinute(lateLunches.drop(1), lunch, now)).isNull()
    }

    @Test
    fun `G14 a shift under 45 minutes is not suggested, 45 is`() {
        val near = (2..8).map { sample(it, 12, 44) }
        assertThat(MealTimeLearner.suggestions(near, listOf(lunch), now)).isEmpty()
        val edge = (2..8).map { sample(it, 12, 45) }
        assertThat(MealTimeLearner.suggestions(edge, listOf(lunch), now).single().usualMin).isEqualTo(12 * 60 + 45)
        val earlier = (2..8).map { sample(it, 11, 15) }
        assertThat(MealTimeLearner.suggestions(earlier, listOf(lunch), now).single().suggested.startMin)
            .isEqualTo(11 * 60 + 15)
    }

    @Test
    fun `F24_G3 B8 planned entries are ignored`() {
        val planned = lateLunches.map { it.copy(createdAt = it.loggedAt - 3_600_000) }
        assertThat(MealTimeLearner.learns(planned.first(), now)).isFalse()
        assertThat(MealTimeLearner.suggestions(planned, listOf(lunch), now)).isEmpty()
    }

    @Test
    fun `G14 copies are ignored`() {
        val copies = (2..8).map { sample(it, 14, copiedFromId = "e$it") }
        assertThat(MealTimeLearner.suggestions(copies, listOf(lunch), now)).isEmpty()
    }

    @Test
    fun `G14 entries logged more than 30 minutes after eating are ignored`() {
        val late = (2..8).map { sample(it, 14, createdDelayMin = 31) }
        assertThat(MealTimeLearner.suggestions(late, listOf(lunch), now)).isEmpty()
        val onTime = (2..8).map { sample(it, 14, createdDelayMin = 30) }
        assertThat(MealTimeLearner.suggestions(onTime, listOf(lunch), now)).hasSize(1)
    }

    @Test
    fun `G14 deleted entries and non-normal life mode days are ignored`() {
        val deleted = lateLunches.map { it.copy(deleted = true) }
        assertThat(MealTimeLearner.suggestions(deleted, listOf(lunch), now)).isEmpty()
        val vacation = (2..8).map { sample(it, 14, normal = false) }
        assertThat(MealTimeLearner.suggestions(vacation, listOf(lunch), now)).isEmpty()
    }

    @Test
    fun `G14 only the last 14 days count`() {
        val old = (20..26).map { sample(it, 14, month = 10, offset = il) }
        assertThat(MealTimeLearner.suggestions(old, listOf(lunch), now)).isEmpty()
        val future = (10..16).map { sample(it, 14) } // not eaten yet
        assertThat(MealTimeLearner.suggestions(future, listOf(lunch), now)).isEmpty()
    }

    @Test
    fun `G14 one sample per day and slot - the first meal counts`() {
        val twice = (3..8).flatMap { listOf(sample(it, 14), sample(it, 14, 30)) }
        assertThat(MealTimeLearner.suggestions(twice, listOf(lunch), now)).isEmpty() // 6 days only
        val withFirst = twice + sample(2, 14)
        assertThat(MealTimeLearner.suggestions(withFirst, listOf(lunch), now).single().usualMin).isEqualTo(14 * 60)
    }

    @Test
    fun `G14 even sample count uses the middle two`() {
        val eight = (1..8).map { sample(it, if (it <= 4) 14 else 15) }
        assertThat(MealTimeLearner.usualMinute(eight, lunch, now)).isEqualTo(14 * 60 + 30)
    }

    @Test
    fun `F27_R1 G14 after no the slot is not asked again for 14 days`() {
        val declined = mapOf(MealSlot.LUNCH to now - 13L * 24 * 3_600_000)
        assertThat(MealTimeLearner.suggestions(lateLunches, listOf(lunch), now, declined)).isEmpty()
        val longAgo = mapOf(MealSlot.LUNCH to now - 14L * 24 * 3_600_000)
        assertThat(MealTimeLearner.suggestions(lateLunches, listOf(lunch), now, longAgo)).hasSize(1)
    }

    @Test
    fun `F28 local wall time from the stored offset across the DST change`() {
        // Israel DST ended on 2026-10-25: +03:00 before, +02:00 after. Lunch at 14:00 local every day.
        val nowOct = at(LocalDate.of(2026, 10, 30), 20, 0)
        val samples = (20..24).map { sample(it, 14, month = 10, offset = 180) } +
            (26..29).map { sample(it, 14, month = 10, offset = 120) }
        val s = MealTimeLearner.suggestions(samples, listOf(lunch), nowOct).single()
        assertThat(s.usualMin).isEqualTo(14 * 60)
        assertThat(s.samples).isEqualTo(9)
    }

    @Test
    fun `G14 late dinners around midnight use a circular median`() {
        val late = MealWindow(MealSlot.DINNER, 23 * 60, 23 * 60 + 59)
        val around = (2..8).map { sample(it, 0, if (it % 2 == 0) 10 else 0, slot = MealSlot.DINNER) }
        val s = MealTimeLearner.suggestions(around, listOf(late), now).single()
        assertThat(s.usualMin).isEqualTo(10)
        assertThat(s.suggested).isEqualTo(MealWindow(MealSlot.DINNER, 10, 69))
        val close = MealWindow(MealSlot.DINNER, 23 * 60 + 40, 23 * 60 + 59)
        assertThat(MealTimeLearner.suggestions(around, listOf(close), now)).isEmpty()
    }

    @Test
    fun `G14 each slot is learnt from its own samples`() {
        val dinners = (2..8).map { sample(it, 19, 30, slot = MealSlot.DINNER) }
        val s = MealTimeLearner.suggestions(lateLunches + dinners, listOf(lunch, dinner), now)
        assertThat(s.map { it.slot }).containsExactly(MealSlot.LUNCH)
    }
}
