package app.kalil.target

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.model.MeasureSource
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.data.TestDb
import app.kalil.data.entity.DayStatusEntity
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.repo.FoodRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * 013 SC-C1 (T646a, A-28): the app-level golden. `WeeklyTarget.runIfDue` replayed day by day over the same 60-day
 * fixture as `:core` `ScC1GoldenTest` → the `target_history` rows it writes (week, estimate, target, complete days,
 * reason text, algorithm version). Recorded from the 1.9.2 code BEFORE 1.9.3 touched the calculation: an existing
 * profile — created 400 days ago, on the fixture's first day, or freshly re-created by a reinstall + Merge restore
 * (A-1) — must keep getting exactly these rows. Never re-record it to make a change pass.
 */
@RunWith(AndroidJUnit4::class)
class ScC1TargetHistoryGoldenTest {
    private data class FixtureDay(
        val date: LocalDate,
        val kg: Double?,
        val typed: Boolean,
        val meals: Int,
        val kcal: Int,
        val state: DayStateKind?,
    )

    private val fixture = File("../core/src/test/resources/sc-c1/fixture-60d.csv").readLines()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { line ->
            val c = line.split(',')
            // Pending photos (column 8) are a :core-only detail here: the app fixture logs plain meals.
            FixtureDay(
                LocalDate.parse(c[1]),
                c[2].takeIf { it.isNotEmpty() }?.toDouble(),
                c[3] == "M",
                c[4].toInt(),
                c[5].toInt(),
                c[6].takeIf { it.isNotEmpty() }?.let { DayStateKind.valueOf(it) },
            )
        }

    private val first = fixture.first().date
    private val end = LocalDate.of(2026, 12, 6)
    private val replayFrom = first.plusDays(14)

    private fun millis(day: LocalDate) = Instant.parse("${day}T06:00:00Z").toEpochMilli()

    private suspend fun seed(t: TestDb, createdAt: Long, pace: Double, floor: Int) {
        t.db.profileDao().upsert(
            ProfileEntity(
                createdAt = createdAt,
                updatedAt = createdAt,
                sex = Sex.MALE,
                birthYear = 1985,
                heightCm = 178.0,
                activityLevel = ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = pace,
                calorieFloorKcal = floor,
                proteinTargetG = 130,
            ),
        )
        for (d in fixture) {
            val at = millis(d.date)
            d.kg?.let {
                t.db.weightEntryDao().upsert(
                    WeightEntryEntity(
                        "w-${d.date}",
                        at,
                        at,
                        null,
                        d.date.toString(),
                        it,
                        if (d.typed) MeasureSource.MANUAL else MeasureSource.HEALTH_CONNECT,
                    ),
                )
            }
            for (n in 0 until d.meals) {
                val id = "e-${d.date}-$n"
                val kcal = d.kcal / d.meals + if (n == d.meals - 1) d.kcal % d.meals else 0
                t.db.foodEntryDao().upsert(
                    FoodEntryEntity(
                        id,
                        at,
                        at,
                        null,
                        at,
                        420,
                        d.date.toString(),
                        MealSlot.entries[n % 4],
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
                        kcal.toDouble(),
                        30.0,
                        50.0,
                        20.0,
                        ItemOrigin.MANUAL,
                        null,
                        null,
                    ),
                )
            }
            d.state?.let { s ->
                t.db.dayStatusDao().upsert(
                    DayStatusEntity(
                        "s-${d.date}",
                        at,
                        at,
                        null,
                        d.date.toString(),
                        markedComplete = s == DayStateKind.COMPLETE || s == DayStateKind.FASTED,
                        state = s,
                    ),
                )
            }
        }
    }

    /** Day by day from day 14 to the Sunday after the fixture: every row `runIfDue` writes, in order. */
    private suspend fun replay(name: String, createdAt: Long, pace: Double = 0.5, floor: Int = 1500): List<String> {
        val t = TestDb(Instant.ofEpochMilli(millis(replayFrom)))
        try {
            seed(t, createdAt, pace, floor)
            val weekly = WeeklyTarget(t.db, FoodRepository(t.db, t.dayClock), t.dayClock)
            val out = mutableListOf<String>()
            var day = replayFrom
            while (!day.isAfter(end)) {
                weekly.runIfDue()?.let { o ->
                    val e = o.entry
                    out += "$name ${e.weekStart} estimate=${e.estimatedTdee} target=${e.targetKcal} " +
                        "complete=${e.completeDays} reason=${e.reason} algorithm=${e.algorithmVersion} " +
                        "result=${o.result::class.simpleName} previousTarget=${o.previousTargetKcal}"
                }
                t.advance(DAY_MS)
                day = day.plusDays(1)
            }
            // What is stored is exactly what was returned (no second writer, nothing deleted).
            assertThat(t.db.targetHistoryDao().all().filter { it.deletedAt == null }).hasSize(out.size)
            return out
        } finally {
            t.close()
        }
    }

    private val golden = File("src/test/resources/sc-c1/target-history-golden.txt")

    @Test
    fun `F74_M1 SC-C1 A-28 A-1 the target_history rows of the 60-day fixture are today's, every existing profile`() =
        runTest {
            val variants = listOf(
                replay("A-created-400-days-ago", millis(end.minusDays(400))),
                replay("A-created-on-day-0", millis(first)),
                replay("A-merge-restore-created-today", millis(end)),
            )
            val b = replay("B-pace-1.0-floor-1800", millis(first), pace = 1.0, floor = 1800)
            val text = (variants.flatten() + b).joinToString("\n", postfix = "\n")
            if (System.getenv("UPDATE_GOLDEN") == "1" && !golden.exists()) golden.writeText(text) // first record only
            assertThat(text).isEqualTo(golden.readText())
            // The three existing-profile variants write the very same rows.
            val bodies = variants.map { rows -> rows.map { it.substringAfter(' ') } }
            assertThat(bodies[1]).isEqualTo(bodies[0])
            assertThat(bodies[2]).isEqualTo(bodies[0])
            assertThat(bodies[0].size).isAtLeast(6)
        }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
