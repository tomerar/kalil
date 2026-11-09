package app.kalil.core.reminders

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** T419 fixes A: the meal-time learner sees late meals (CR-08) and counts days with his day start (CR-16). */
class T419MealTimeLearnerTest {
    private val il = 120
    private val now = at(LocalDate.of(2026, 11, 9), 20, 0)
    private val lunch = MealWindow(MealSlot.LUNCH, 12 * 60, 13 * 60 + 30)
    private val dinner = MealWindow(MealSlot.DINNER, 19 * 60, 21 * 60)

    private fun at(d: LocalDate, h: Int, m: Int): Long =
        LocalDateTime.of(d, LocalTime.of(h, m)).toInstant(ZoneOffset.ofTotalSeconds(il * 60)).toEpochMilli()

    private fun sample(day: Int, h: Int, m: Int = 0, slot: MealSlot, offSchedule: Boolean = false): MealSample {
        val logged = at(LocalDate.of(2026, 11, day), h, m)
        return MealSample(slot, logged, il, logged + 60_000, offSchedule = offSchedule)
    }

    @Test
    fun `CR-08 lunches at 14 30, outside the 12 00 window (filed as off-schedule snacks), still teach lunch`() {
        val late = (2..8).map { sample(it, 14, 30, MealSlot.SNACK, offSchedule = true) }
        val s = MealTimeLearner.suggestions(late, listOf(lunch, dinner), now).single()
        assertThat(s.slot).isEqualTo(MealSlot.LUNCH)
        assertThat(s.usualMin).isEqualTo(14 * 60 + 30)
        assertThat(MealTimeLearner.slotFor(late.first(), listOf(lunch, dinner))).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `CR-08 a snack he chose inside the day, or one far from every meal, teaches nothing`() {
        val chosen = (2..8).map { sample(it, 14, 30, MealSlot.SNACK, offSchedule = false) }
        assertThat(MealTimeLearner.suggestions(chosen, listOf(lunch, dinner), now)).isEmpty()
        val night = sample(3, 3, 0, MealSlot.SNACK, offSchedule = true) // 3 h 30 + from every window edge
        assertThat(MealTimeLearner.slotFor(night, listOf(lunch, dinner))).isEqualTo(MealSlot.SNACK)
    }

    @Test
    fun `CR-16 days are counted with his day start - a 05 30 bite belongs to the evening before`() {
        // Dinner at 20:00 and a bite filed as dinner at 05:30 the next morning, seven nights. With his day start
        // 06:00 each logical day's first dinner is 20:00; counted from 04:00, 05:30 would open a day of its own.
        val samples = (2..8).flatMap { d ->
            listOf(sample(d, 20, 0, MealSlot.DINNER), sample(d + 1, 5, 30, MealSlot.DINNER))
        }.filter { it.loggedAt <= now }
        val s = MealTimeLearner.suggestions(samples, listOf(dinner), now, dayStartHour = 6).single()
        assertThat(s.usualMin).isEqualTo(20 * 60)
        assertThat(MealTimeLearner.usualMinute(samples, dinner, now, dayStartHour = 6)).isEqualTo(20 * 60)
    }
}
