package app.kalil.movement

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.ReminderType
import app.kalil.core.model.WorkoutType
import app.kalil.data.TestDb
import app.kalil.data.entity.StepDayEntity
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 009 T564 (FR-RX40…RX43, NC-2 (a)): walking minutes saved with the steps and the gradual weekly goal, through the one
 * writer. TestDb: Sat 2026-11-07 13:00 Bangkok (this week = Sun 2026-11-01).
 */
@RunWith(AndroidJUnit4::class)
class F50WalkingTest : FlowTest() {
    private val week = 7 * 24 * 3_600_000L

    private fun cadence(min: Int, rest: Int = 30) = List(min) { 120L } + List(rest) { 40L }

    private suspend fun stepDay(day: String, walk: Int?, db: TestDb = t) =
        db.db.stepDayDao().upsert(StepDayEntity("s-$day", 1, 1, null, day, 4000, walk))

    private suspend fun minutesOf(day: String) =
        t.db.stepDayDao().all().single { it.logicalDay == day && it.deletedAt == null }.walkMinutes

    @Test
    fun `F50_G1 25 minutes at 100+ steps - 25 walking minutes saved with the steps`() = runTest {
        movement.saveSteps("2026-11-07", 5000, cadence(25))
        val row = t.db.stepDayDao().all().single()
        assertThat(row.steps).isEqualTo(5000)
        assertThat(row.walkMinutes).isEqualTo(25)
    }

    @Test
    fun `F50_B2 99 steps in a minute is not counted, 100 is`() = runTest {
        movement.saveSteps("2026-11-07", 199, listOf(99L, 100L))
        assertThat(minutesOf("2026-11-07")).isEqualTo(1)
    }

    @Test
    fun `F50_M1 a logged 30-minute walk and 25 cadence minutes the same day - 30, never 55`() = runTest {
        movement.saveSteps("2026-11-07", 5000, cadence(25))
        movement.logWorkout(WorkoutType.WALK, 30, null, null)
        // Before the next refresh the read takes the max; the refresh then saves it.
        assertThat(movement.walkMinutes(LocalDate.of(2026, 11, 7))[LocalDate.of(2026, 11, 7)]).isEqualTo(30)
        movement.saveSteps("2026-11-07", 5100, cadence(25))
        assertThat(minutesOf("2026-11-07")).isEqualTo(30)
        // A gym session is not walking.
        movement.logWorkout(WorkoutType.GYM, 60, null, null)
        assertThat(movement.walkWeek(keep = true).minutes).isEqualTo(30)
    }

    @Test
    fun `F50_G2 weeks of 80 and 100 - goal 90, a met week adds 15, a missed week keeps it`() = runTest {
        stepDay("2026-10-20", 80)
        stepDay("2026-10-27", 100)
        stepDay("2026-11-02", 70)
        assertThat(movement.walkWeek(keep = true)).isEqualTo(WalkWeek(minutes = 70, goal = 90, target = 150))
        assertThat(movement.settings().walkGoalWeek).isEqualTo("2026-11-01")
        stepDay("2026-11-03", 25) // this week ends at 95 ≥ 90
        t.advance(week)
        assertThat(movement.walkWeek(keep = true).goal).isEqualTo(105)
        stepDay("2026-11-09", 60) // 60 < 105
        t.advance(week)
        stepDay("2026-11-16", 70)
        assertThat(movement.walkWeek(keep = true)).isEqualTo(WalkWeek(minutes = 70, goal = 105, target = 150))
    }

    @Test
    fun `F50_B1 steps off - the goal is not stored, nothing new in the backup or export`() = runTest {
        stepDay("2026-10-20", 80)
        val before = t.db.reminderConfigDao().all()
        movement.walkWeek(keep = false)
        assertThat(t.db.reminderConfigDao().all()).isEqualTo(before)
        assertThat(before.none { it.type == ReminderType.WALK }).isTrue()
    }

    @Test
    fun `F50_E1 a week across the DST change - seven days, Sunday to Saturday`() = runTest {
        // Israel falls back on Sun 2026-10-25; Sat 2026-10-31 12:00 local.
        val db = TestDb(Instant.parse("2026-10-31T10:00:00Z")).apply { moveTo(ZoneId.of("Asia/Jerusalem")) }
        try {
            val repo = MovementRepository(db.db, db.dayClock)
            stepDay("2026-10-24", 50, db) // last week
            (25..31).forEach { stepDay("2026-10-$it", 10, db) }
            assertThat(repo.walkWeek(keep = false).minutes).isEqualTo(70)
        } finally {
            db.close()
        }
    }

    @Test
    fun `F50_E2 the target set to 60 while the goal is 90 - the goal is 60 at once`() = runTest {
        stepDay("2026-10-20", 80)
        stepDay("2026-10-27", 100)
        assertThat(movement.walkWeek(keep = true).goal).isEqualTo(90)
        movement.saveWalkTarget(60)
        assertThat(movement.settings().walkGoal).isEqualTo(60)
        assertThat(movement.walkWeek(keep = true)).isEqualTo(WalkWeek(minutes = 0, goal = 60, target = 60))
        movement.saveWalkTarget(5)
        assertThat(movement.settings().walkTarget).isEqualTo(30)
        movement.saveWalkTarget(999)
        assertThat(movement.settings().walkTarget).isEqualTo(300)
        // The walk reminder itself is untouched (off, 17:00).
        assertThat(movement.settings().walkReminder).isFalse()
        assertThat(movement.settings().walkAtMin).isEqualTo(17 * 60)
    }

    @Test
    fun `F50_I1 Health Connect fails mid-refresh - the day keeps its minutes, the next refresh fills it`() = runTest {
        movement.saveSteps("2026-11-07", 5000, cadence(25))
        movement.saveSteps("2026-11-07", 5200, null) // the minute read threw → null
        assertThat(t.db.stepDayDao().all().single().steps).isEqualTo(5200)
        assertThat(minutesOf("2026-11-07")).isEqualTo(25)
        movement.saveSteps("2026-11-07", 5400, cadence(31))
        assertThat(minutesOf("2026-11-07")).isEqualTo(31)
    }

    @Test
    fun `F50_R1 a refresh after a restore recomputes yesterday and today, older days kept`() = runTest {
        stepDay("2026-11-04", 40)
        stepDay("2026-11-06", 10)
        stepDay("2026-11-07", null) // restored from a 1.7 backup: not computed
        movement.saveSteps("2026-11-06", 4000, cadence(22))
        movement.saveSteps("2026-11-07", 4000, cadence(12))
        assertThat(minutesOf("2026-11-04")).isEqualTo(40)
        assertThat(minutesOf("2026-11-06")).isEqualTo(22)
        assertThat(minutesOf("2026-11-07")).isEqualTo(12)
    }
}
