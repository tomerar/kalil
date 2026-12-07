package app.kalil.target

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.AdaptiveResult
import app.kalil.core.target.Sex
import app.kalil.data.TestDb
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.repo.FoodRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 013 T650 F74 in the app (FR-C01, A-1, A-34): `WeeklyTarget.runIfDue` around the plan start — the logical day (04:00),
 * a DST change, a run that never wrote (the process killed), and an old backup restored on a new install.
 */
@RunWith(AndroidJUnit4::class)
class F74EarlyWeeksAppTest {
    private fun kg(i: Int) = if (i < 14) 96.0 - 0.15 * i else 96.0 - 0.15 * 14 - 0.07 * (i - 14)

    /** Noon UTC: the same logical day in Bangkok (19:00) and Jerusalem (14:00 / 15:00). */
    private fun noon(d: LocalDate) = Instant.parse("${d}T12:00:00Z").toEpochMilli()

    /** A profile created at [created], and every day of [days] fully logged: a weigh-in and three meals. */
    private suspend fun seed(t: TestDb, created: Long, first: LocalDate, days: IntRange) {
        t.db.profileDao().upsert(
            ProfileEntity(
                createdAt = created,
                updatedAt = created,
                sex = Sex.MALE,
                birthYear = 1985,
                heightCm = 178.0,
                activityLevel = ActivityLevel.SEDENTARY,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                proteinTargetG = 130,
            ),
        )
        for (i in days) {
            val d = first.plusDays(i.toLong())
            val at = noon(d)
            t.db.weightEntryDao().upsert(WeightEntryEntity("w-$d", at, at, null, d.toString(), kg(i)))
            for (n in 0 until 3) {
                val id = "e-$d-$n"
                t.db.foodEntryDao().upsert(
                    FoodEntryEntity(
                        id,
                        at,
                        at,
                        null,
                        at,
                        420,
                        d.toString(),
                        MealSlot.entries[n],
                        FoodSource.MANUAL,
                        null,
                        AiStatus.NONE,
                        false,
                        null,
                    ),
                )
                t.db.foodItemDao().upsert(
                    FoodItemEntity(
                        "i-$id",
                        at,
                        at,
                        null,
                        id,
                        "Meal",
                        300.0,
                        if (n == 0) 700.0 else 600.0,
                        30.0,
                        50.0,
                        20.0,
                        ItemOrigin.MANUAL,
                        null,
                        null,
                    ),
                )
            }
        }
    }

    /** Runs the weekly job once a day at noon UTC from [from] to [to] (day numbers after [first]). */
    private suspend fun runDays(t: TestDb, first: LocalDate, from: Int, to: Int, skip: Set<Int> = emptySet()) =
        buildList {
            val weekly = WeeklyTarget(t.db, FoodRepository(t.db, t.dayClock), t.dayClock)
            for (i in from..to) {
                t.setNow(noon(first.plusDays(i.toLong())))
                if (i !in skip) weekly.runIfDue()?.let { add(i to it) }
            }
        }

    private fun TestDb.setNow(millis: Long) = advance(millis - clock.millis())

    private val Pair<Int, WeeklyOutcome>.updated get() = second.result is AdaptiveResult.Updated

    @Test
    fun `F74_E2 a profile created at 02_30 belongs to the day before - day 0 counts from the logical day`() = runTest {
        val first = LocalDate.of(2027, 1, 3) // Sunday = day 0
        val bangkok = ZoneId.of("Asia/Bangkok") // TestDb's zone
        // Created at 02:30 on Monday (day 1): before 04:00, so the logical day is Sunday, day 0. Data from day 1.
        val at0230 = ZonedDateTime.of(first.plusDays(1).atTime(2, 30), bangkok).toInstant().toEpochMilli()
        val early = TestDb(Instant.ofEpochMilli(noon(first)))
        try {
            seed(early, at0230, first, 1..42)
            val runs = runDays(early, first, 1, 42)
            assertThat(runs.first { it.updated }.first).isEqualTo(28) // day 0 = Sunday → the run on day 28
        } finally {
            early.close()
        }
        // Control: created at 04:30 the same morning → logical day 1 → day 28 is still early, the first update is 35.
        val at0430 = ZonedDateTime.of(first.plusDays(1).atTime(4, 30), bangkok).toInstant().toEpochMilli()
        val late = TestDb(Instant.ofEpochMilli(noon(first)))
        try {
            seed(late, at0430, first, 1..42)
            val runs = runDays(late, first, 1, 42)
            assertThat(runs.single { it.first == 28 }.second.entry.reason).startsWith("EARLY_WEEKS")
            assertThat(runs.first { it.updated }.first).isEqualTo(35)
        } finally {
            late.close()
        }
    }

    @Test
    fun `F74_E3 a DST change on day 19 - the first update is still the run on day 28`() = runTest {
        val first = LocalDate.of(2027, 3, 7) // Sunday; Israel moves to summer time on Friday 2027-03-26 (day 19)
        val zone = ZoneId.of("Asia/Jerusalem")
        assertThat(zone.rules.isDaylightSavings(Instant.ofEpochMilli(noon(first)))).isFalse()
        assertThat(zone.rules.isDaylightSavings(Instant.ofEpochMilli(noon(first.plusDays(28))))).isTrue()
        val t = TestDb(Instant.ofEpochMilli(noon(first))).also { it.moveTo(zone) }
        try {
            seed(t, noon(first), first, 0..42)
            val runs = runDays(t, first, 0, 42)
            assertThat(runs.map { it.first }).containsExactly(0, 7, 14, 21, 28, 35, 42).inOrder()
            assertThat(runs.takeWhile { !it.updated }.map { it.first }).containsExactly(0, 7, 14, 21).inOrder()
            assertThat(runs.first { it.updated }.first).isEqualTo(28)
        } finally {
            t.close()
        }
    }

    @Test
    fun `F74_I1 the Sunday run killed before its write - the next start writes the week's one row, then nothing`() =
        runTest {
            val first = LocalDate.of(2027, 1, 3)
            val t = TestDb(Instant.ofEpochMilli(noon(first)))
            try {
                seed(t, noon(first), first, 0..42)
                // Day 28's run dies before `upsert` (the only write): nothing is stored for that week.
                val runs = runDays(t, first, 0, 34, skip = setOf(28))
                val week = runs.filter { it.first in 28..34 }
                assertThat(week.map { it.first }).containsExactly(29) // the next start, once
                assertThat(week.single().updated).isTrue() // a late run on day 29 is not early either
                val rows = t.db.targetHistoryDao().all().filter { it.deletedAt == null }
                assertThat(rows.count { it.weekStart >= first.plusDays(28).toString() }).isEqualTo(1)
                // Starting again the same week (another process start) writes nothing more.
                assertThat(runDays(t, first, 29, 29)).isEmpty()
                assertThat(t.db.targetHistoryDao().all()).hasSize(rows.size)
            } finally {
                t.close()
            }
        }

    @Test
    fun `F74_R1 an old backup restored on a new install - a fresh profile day, old data, no early weeks`() = runTest {
        val today = LocalDate.of(2027, 1, 3) // the new install's first Sunday
        val oldFirst = LocalDate.of(2026, 11, 1) // the backup's plan started before 1.9.3
        val t = TestDb(Instant.ofEpochMilli(noon(today)))
        try {
            // Merge restore on a new install: the profile row is today's, the weigh-ins, meals and targets are old.
            seed(t, noon(today), oldFirst, 0..62)
            t.db.targetHistoryDao().upsert(
                TargetHistoryEntity(
                    "old",
                    noon(oldFirst.plusDays(7)),
                    noon(oldFirst.plusDays(7)),
                    null,
                    oldFirst.plusDays(7).toString(),
                    2600,
                    2050,
                    completeDays = 7,
                    reason = "UPDATED",
                    algorithmVersion = 1,
                ),
            )
            val run = runDays(t, today, 0, 0).single().second
            assertThat(run.result).isInstanceOf(AdaptiveResult.Updated::class.java)
            assertThat(run.entry.reason).doesNotContain("EARLY_WEEKS")
        } finally {
            t.close()
        }
    }
}
