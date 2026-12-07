package app.kalil.target

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.AdaptiveResult
import app.kalil.core.target.NotEnoughReason
import app.kalil.core.target.Sex
import app.kalil.data.TestDb
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.repo.FoodRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/**
 * 013 T646 FR-C01 in the app (A-1, A-8, A-34, SC-C2): `WeeklyTarget.runIfDue` passes `planStart` = the earliest of the
 * profile's day, the first weigh-in and the first target week. A new plan stores `EARLY_WEEKS` rows (the target stays)
 * until the first weekly run on or after day 28; a reinstall + Merge restore never restarts the learning.
 */
@RunWith(AndroidJUnit4::class)
class EarlyWeeksWeeklyTargetTest {
    private val start = LocalDate.of(2027, 1, 3) // Sunday; a plan started with 1.9.3

    private fun day(i: Int) = start.plusDays(i.toLong())

    private fun millis(d: LocalDate) = Instant.parse("${d}T06:00:00Z").toEpochMilli()

    private fun kg(i: Int) = if (i < 14) 96.0 - 0.15 * i else 96.0 - 0.15 * 14 - 0.07 * (i - 14)

    private suspend fun seed(t: TestDb, created: LocalDate, days: IntRange) {
        val c = millis(created)
        t.db.profileDao().upsert(
            ProfileEntity(
                createdAt = c,
                updatedAt = c,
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
            val d = day(i)
            val at = millis(d)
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

    private suspend fun replay(created: LocalDate, data: IntRange, from: Int, to: Int): List<WeeklyOutcome> {
        val t = TestDb(Instant.ofEpochMilli(millis(day(from))))
        try {
            seed(t, created, data)
            val weekly = WeeklyTarget(t.db, FoodRepository(t.db, t.dayClock), t.dayClock)
            val out = mutableListOf<WeeklyOutcome>()
            for (i in from..to) {
                weekly.runIfDue()?.let { out += it }
                t.advance(86_400_000L)
            }
            return out
        } finally {
            t.close()
        }
    }

    @Test
    fun `F74_G2 SC-C2 A-34 a new profile - EARLY_WEEKS rows keep the target, the first update is the run on day 28`() =
        runTest {
            val rows = replay(created = start, data = 0..42, from = 0, to = 42)
            val first = rows.first { it.result is AdaptiveResult.Updated }
            assertThat(first.entry.weekStart).isEqualTo(day(28).toString()) // Sunday 2027-01-31
            val early = rows.takeWhile { it.result is AdaptiveResult.NotEnoughData }
            assertThat(early.map { it.entry.weekStart })
                .containsExactly(day(0).toString(), day(7).toString(), day(14).toString(), day(21).toString())
                .inOrder()
            early.forEach { o ->
                assertThat(Reason.parse(o.entry.reason).first).isEqualTo("EARLY_WEEKS")
                assertThat((o.result as AdaptiveResult.NotEnoughData).reason).isEqualTo(NotEnoughReason.EARLY_WEEKS)
                assertThat(o.entry.targetKcal).isEqualTo(o.previousTargetKcal) // the target stays
                assertThat(o.entry.algorithmVersion).isEqualTo(1)
            }
            // D-91: never above maintenance.
            val updated = first.result as AdaptiveResult.Updated
            assertThat(updated.targetKcal).isAtMost(updated.estimateKcal)
        }

    @Test
    fun `F74_E4 A-1 reinstall + Merge restore on day 60 - a fresh profile day never restarts the learning`() = runTest {
        // Same 60 days of data; one profile row from day 0 (kept by a Replace restore), one re-created on day 60.
        val kept = replay(created = start, data = 0..59, from = 60, to = 60).single()
        val merged = replay(created = day(60), data = 0..59, from = 60, to = 60).single()
        assertThat(merged.result).isInstanceOf(AdaptiveResult.Updated::class.java)
        assertThat(merged.result).isEqualTo(kept.result)
        assertThat(merged.entry.reason).isEqualTo(kept.entry.reason)
        assertThat(merged.entry.targetKcal).isEqualTo(kept.entry.targetKcal)
    }

    @Test
    fun `A-8 the stored code and the notification text for the early weeks`() = runTest {
        val o = replay(created = start, data = 0..10, from = 10, to = 10).single()
        val (code, values) = Reason.parse(o.entry.reason)
        assertThat(code).isEqualTo("EARLY_WEEKS")
        assertThat(values.keys).containsExactly("weighins", "complete", "required", "history").inOrder()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val (_, text) = WeeklyTargetWorker.message(context, o)
        assertThat(text).isEqualTo(context.getString(R.string.reason_early_weeks))
    }
}
