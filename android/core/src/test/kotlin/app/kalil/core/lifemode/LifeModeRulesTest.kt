package app.kalil.core.lifemode

import app.kalil.core.habits.Adherence
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.ReminderType
import app.kalil.core.target.DayIntake
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 002 FR-D09 / F17: what each life mode pauses, and which days it covers. */
class LifeModeRulesTest {
    private val mon = LocalDate.of(2026, 11, 2)

    @Test
    fun `F17_G1 the FR-D09 table`() {
        val normal = LifeModeRules.effects(LifeMode.NORMAL)
        assertThat(ReminderType.entries.all { normal.allows(it) }).isTrue()
        assertThat(normal.mealNudges).isTrue()
        assertThat(LifeMode.entries.filter { LifeModeRules.effects(it).mealNudges }).containsExactly(LifeMode.NORMAL)
        assertThat(normal.showTargets).isTrue()
        assertThat(normal.streaksPaused).isFalse()
        assertThat(normal.excludeFromTdee).isFalse()
        assertThat(normal.fastingWorkoutsPaused).isFalse()

        for (mode in listOf(LifeMode.SICK, LifeMode.BREAK)) {
            val e = LifeModeRules.effects(mode)
            assertThat(ReminderType.entries.filter { e.allows(it) }).containsExactly(ReminderType.WATER)
            assertThat(e.showTargets).isFalse()
            assertThat(e.streaksPaused).isTrue()
            assertThat(e.excludeFromTdee).isTrue()
            assertThat(e.fastingWorkoutsPaused).isTrue()
        }

        val travel = LifeModeRules.effects(LifeMode.TRAVEL)
        assertThat(travel.allows(ReminderType.MEAL)).isFalse() // gentler: no meal-window nags
        assertThat(travel.allows(ReminderType.WATER)).isTrue()
        assertThat(travel.showTargets).isTrue()
        assertThat(travel.streaksPaused).isTrue()
        assertThat(travel.excludeFromTdee).isTrue()
        assertThat(travel.fastingWorkoutsPaused).isFalse() // optional: still offered, never counted against
    }

    @Test
    fun `F17_E1 a mode started mid-day covers that whole day - and runs until it ends`() {
        val sick = LifeModePeriod(LifeMode.SICK, start = mon.plusDays(2), plannedEnd = null, ended = mon.plusDays(4))
        assertThat(LifeModeRules.modeOn(mon.plusDays(1), listOf(sick))).isEqualTo(LifeMode.NORMAL)
        assertThat(LifeModeRules.modeOn(mon.plusDays(2), listOf(sick))).isEqualTo(LifeMode.SICK)
        assertThat(LifeModeRules.modeOn(mon.plusDays(3), listOf(sick))).isEqualTo(LifeMode.SICK)
        // Ended on day 4 = back to Normal that day (the owner chose to come back).
        assertThat(LifeModeRules.modeOn(mon.plusDays(4), listOf(sick))).isEqualTo(LifeMode.NORMAL)
    }

    @Test
    fun `F17_B1 a planned end in the past - the mode is over, Normal again`() {
        val travel = LifeModePeriod(LifeMode.TRAVEL, start = mon, plannedEnd = mon.plusDays(3), ended = null)
        assertThat(LifeModeRules.current(listOf(travel), mon.plusDays(2))).isEqualTo(LifeMode.TRAVEL)
        assertThat(LifeModeRules.current(listOf(travel), mon.plusDays(3))).isEqualTo(LifeMode.TRAVEL) // last day
        assertThat(LifeModeRules.current(listOf(travel), mon.plusDays(4))).isEqualTo(LifeMode.NORMAL)
        assertThat(LifeModeRules.expired(travel, mon.plusDays(4))).isTrue()
        assertThat(LifeModeRules.expired(travel, mon.plusDays(3))).isFalse()
    }

    @Test
    fun `F17_G2 adaptive TDEE - Sick, Travel and Break days are left out, Normal days kept`() {
        val periods = listOf(
            LifeModePeriod(LifeMode.SICK, start = mon.plusDays(1), plannedEnd = null, ended = mon.plusDays(3)),
            LifeModePeriod(LifeMode.TRAVEL, start = mon.plusDays(5), plannedEnd = mon.plusDays(5), ended = null),
        )
        val week = (0L..6L).map { DayIntake(mon.plusDays(it), 2000, 3, markedComplete = true) }
        val kept = LifeModeRules.countedForTdee(week, periods).map { it.day }
        assertThat(kept).containsExactly(mon, mon.plusDays(3), mon.plusDays(4), mon.plusDays(6)).inOrder()
    }

    @Test
    fun `F17_E1 week streak - a paused week neither breaks nor adds`() {
        val met = Adherence(3, 3)
        val missed = Adherence(1, 3)
        // Weeks oldest → newest: met, missed-but-sick, met; current week in progress.
        val weeks = listOf(met, missed, met)
        val paused = setOf(1)
        val streak = LifeModeRules.weekStreak(weeks, paused, current = Adherence(0, 3))
        assertThat(streak).isEqualTo(2)
        // Without the pause the missed week breaks it.
        assertThat(LifeModeRules.weekStreak(weeks, emptySet(), current = Adherence(0, 3))).isEqualTo(1)
    }

    @Test
    fun `overlapping periods - the most recently started one wins, deleted ones never count`() {
        val a = LifeModePeriod(LifeMode.TRAVEL, start = mon, plannedEnd = null, ended = null)
        val b = LifeModePeriod(LifeMode.SICK, start = mon.plusDays(2), plannedEnd = null, ended = null)
        assertThat(LifeModeRules.modeOn(mon.plusDays(3), listOf(a, b))).isEqualTo(LifeMode.SICK)
        assertThat(LifeModeRules.modeOn(mon.plusDays(1), listOf(a, b))).isEqualTo(LifeMode.TRAVEL)
    }

    @Test
    fun `NextActionCard offers a mode after 2 whole days with nothing logged - in Normal, never for a new user`() {
        val today = mon.plusDays(5)
        val before = setOf(mon, mon.plusDays(1), mon.plusDays(2))
        assertThat(LifeModeRules.suggestAfterQuietDays(before, today, LifeMode.NORMAL)).isTrue()
        assertThat(LifeModeRules.suggestAfterQuietDays(before + mon.plusDays(4), today, LifeMode.NORMAL)).isFalse()
        assertThat(LifeModeRules.suggestAfterQuietDays(before, today, LifeMode.SICK)).isFalse()
        assertThat(LifeModeRules.suggestAfterQuietDays(emptySet(), today, LifeMode.NORMAL)).isFalse()
    }
}
