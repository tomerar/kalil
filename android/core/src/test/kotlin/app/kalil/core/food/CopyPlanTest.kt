package app.kalil.core.food

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** T401 (G19): where a moved or copied meal lands. */
class CopyPlanTest {
    private val zone = ZoneId.of("Asia/Jerusalem")

    private fun at(d: Int, h: Int, min: Int = 0) =
        ZonedDateTime.of(2026, 11, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    private val now = at(9, 13) // Mon 2026-11-09 13:00
    private val breakfast = CopyPlan.Source(at(8, 8, 15), 120, MealSlot.BREAKFAST) // yesterday 08:15

    @Test
    fun `T401 G19 L4 a copy keeps the source's clock time on the target day, and its slot unless one is chosen`() {
        val p = CopyPlan.place(breakfast, CopyPlan.Target(LocalDate.of(2026, 11, 5)), now, zone)!!
        assertThat(p.epochMillis).isEqualTo(at(5, 8, 15))
        assertThat(p.logicalDay).isEqualTo(LocalDate.of(2026, 11, 5))
        assertThat(p.slot).isEqualTo(MealSlot.BREAKFAST)
        assertThat(p.planned).isFalse()
        val lunch = CopyPlan.place(breakfast, CopyPlan.Target(LocalDate.of(2026, 11, 5), MealSlot.LUNCH), now, zone)!!
        assertThat(lunch.slot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `F24_E1 F24_G2 T401 G19 L4 to today - a time still ahead becomes now, an earlier one is kept`() {
        val dinner = CopyPlan.Source(at(8, 19, 30), 120, MealSlot.DINNER)
        val today = CopyPlan.place(dinner, CopyPlan.Target(LocalDate.of(2026, 11, 9)), now, zone)!!
        assertThat(today.epochMillis).isEqualTo(now)
        assertThat(today.planned).isFalse()
        assertThat(CopyPlan.place(breakfast, CopyPlan.Target(LocalDate.of(2026, 11, 9)), now, zone)!!.epochMillis)
            .isEqualTo(at(9, 8, 15))
    }

    @Test
    fun `T555 D8-02 A-2 an explicit moment on the target day wins over the source's clock time`() {
        val lateLunch = CopyPlan.Source(at(8, 21, 30), 120, MealSlot.LUNCH) // yesterday's lunch logged at 21:30
        val mid = at(9, 13, 15)
        val evening = at(9, 21) // answered at 21:00 today
        val target = CopyPlan.Target(LocalDate.of(2026, 11, 9), MealSlot.LUNCH, at = mid)
        val p = CopyPlan.place(lateLunch, target, evening, zone)!!
        assertThat(p.epochMillis).isEqualTo(mid)
        assertThat(p.offsetMinutes).isEqualTo(120)
        assertThat(p.logicalDay).isEqualTo(LocalDate.of(2026, 11, 9))
        assertThat(p.planned).isFalse()
    }

    @Test
    fun `T401 G19 L4 future days up to a week are planned, later ones are refused`() {
        val tomorrow = CopyPlan.place(breakfast, CopyPlan.Target(LocalDate.of(2026, 11, 10)), now, zone)!!
        assertThat(tomorrow.epochMillis).isEqualTo(at(10, 8, 15))
        assertThat(tomorrow.planned).isTrue()
        assertThat(CopyPlan.place(breakfast, CopyPlan.Target(LocalDate.of(2026, 11, 16)), now, zone)).isNotNull()
        assertThat(CopyPlan.place(breakfast, CopyPlan.Target(LocalDate.of(2026, 11, 17)), now, zone)).isNull()
    }

    @Test
    fun `T401 G18 G19 a late snack after midnight stays after midnight of the target day`() {
        val snack = CopyPlan.Source(at(8, 0, 40), 120, MealSlot.SNACK) // logical day 7.11, 00:40
        val p = CopyPlan.place(snack, CopyPlan.Target(LocalDate.of(2026, 11, 4)), now, zone)!!
        assertThat(p.epochMillis).isEqualTo(at(5, 0, 40))
        assertThat(p.logicalDay).isEqualTo(LocalDate.of(2026, 11, 4))
    }

    @Test
    fun `T401 G19 the same day keeps the exact moment and offset (a traveller's meal is not shifted)`() {
        val abroad = CopyPlan.Source(at(8, 8, 15), 60, MealSlot.BREAKFAST) // logged in a +01:00 zone
        val p = CopyPlan.place(abroad, CopyPlan.Target(LocalDate.of(2026, 11, 8), MealSlot.SNACK), now, zone)!!
        assertThat(p.epochMillis).isEqualTo(abroad.epochMillis)
        assertThat(p.offsetMinutes).isEqualTo(60)
        assertThat(p.slot).isEqualTo(MealSlot.SNACK)
    }
}
