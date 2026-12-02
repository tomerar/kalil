package app.kalil.target

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.AdaptiveResult
import app.kalil.data.TestDb
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.domain.CurrentTarget
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** T072: once per week a target_history row; not enough data → same target with the reason. Clock: Sat 2026-11-07. */
@RunWith(AndroidJUnit4::class)
class WeeklyTargetTest {
    private val t = TestDb()
    private val weekly = WeeklyTarget(t.db, FoodRepository(t.db, t.dayClock), t.dayClock)

    @After fun close() = t.close()

    private suspend fun meal(day: LocalDate, n: Int, kcal: Double) {
        val id = "e-$day-$n"
        val now = t.clock.millis()
        t.db.foodEntryDao().upsert(
            FoodEntryEntity(
                id,
                now,
                now,
                null,
                now,
                420,
                day.toString(),
                MealSlot.LUNCH,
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
                now,
                now,
                null,
                id,
                "Meal",
                300.0,
                kcal,
                30.0,
                50.0,
                20.0,
                ItemOrigin.MANUAL,
                null,
                null,
            ),
        )
    }

    @Test
    fun `F08_I1 little history - target unchanged, reason recorded, only once per week`() = runTest {
        BackupSeed.seed(t.db)
        t.db.targetHistoryDao().clear() // the seed already holds this week's row
        val o = weekly.runIfDue()!!
        assertThat(o.result).isInstanceOf(AdaptiveResult.NotEnoughData::class.java)
        // Saturday run (the Sunday was missed): takes effect from today, never retroactively.
        assertThat(o.entry.weekStart).isEqualTo("2026-11-07")
        assertThat(o.entry.targetKcal).isEqualTo(o.previousTargetKcal)
        assertThat(Reason.parse(o.entry.reason).first).isEqualTo("NO_WEIGH_INS") // no weigh-ins in the window yet
        assertThat(weekly.runIfDue()).isNull()
    }

    @Test
    fun `F08_G1 21 complete days - updated target within 150 kcal, then Today uses it`() = runTest {
        BackupSeed.seed(t.db)
        t.db.targetHistoryDao().clear()
        t.db.foodItemDao().clear() // children first (foreign keys)
        t.db.checkInDao().clear()
        t.db.foodEntryDao().clear()
        t.db.weightEntryDao().clear()
        val today = LocalDate.of(2026, 11, 7)
        val now = t.clock.millis()
        for (i in 1..21) {
            val day = today.minusDays(i.toLong())
            meal(day, 1, 1000.0)
            meal(day, 2, 1000.0)
            t.db.weightEntryDao().upsert(
                WeightEntryEntity(
                    "w$i",
                    now,
                    now,
                    null,
                    day.toString(),
                    92.0,
                    app.kalil.core.model.MeasureSource.MANUAL,
                ),
            )
        }
        val o = weekly.runIfDue()!!
        val r = o.result as AdaptiveResult.Updated
        assertThat(r.completeDays).isEqualTo(14)
        assertThat(r.observedKcal).isEqualTo(2000)
        assertThat(kotlin.math.abs(o.entry.targetKcal - o.previousTargetKcal)).isAtMost(150)
        val profile = t.db.profileDao().get()!!
        assertThat(
            CurrentTarget.kcal(profile, 92.0, "2026-11-07", t.db.targetHistoryDao().all()),
        ).isEqualTo(o.entry.targetKcal)
        assertThat(
            CurrentTarget.kcal(profile, 92.0, "2026-10-31", t.db.targetHistoryDao().all()),
        ).isNotEqualTo(o.entry.targetKcal)
    }

    @Test
    fun `no weight yet - nothing written, the formula target stays (never a floor lock)`() = runTest {
        BackupSeed.seed(t.db)
        t.db.targetHistoryDao().clear()
        t.db.weightEntryDao().clear()
        assertThat(weekly.runIfDue()).isNull()
        assertThat(t.db.targetHistoryDao().all()).isEmpty()
    }

    @Test
    fun `F08_M1 switching to maintenance sets target = estimate from today`() = runTest {
        BackupSeed.seed(t.db) // seed row: estimate 2540 for the week of Nov 1
        weekly.startMaintenance()
        val today = t.db.targetHistoryDao().all().single { it.weekStart == "2026-11-07" }
        assertThat(today.targetKcal).isEqualTo(2540)
        assertThat(Reason.parse(today.reason).first).isEqualTo("MAINTENANCE")
        val profile = t.db.profileDao().get()!!
        assertThat(CurrentTarget.kcal(profile, 92.0, "2026-11-07", t.db.targetHistoryDao().all())).isEqualTo(2540)
    }

    @Test
    fun `F45_G2 SC-E4 weekly intake - FASTED at 0, PARTIAL and pending-photo days out, unknown days skipped`() =
        runTest {
            BackupSeed.seed(t.db)
            t.db.targetHistoryDao().clear()
            t.db.foodItemDao().clear()
            t.db.checkInDao().clear()
            t.db.foodEntryDao().clear()
            t.db.weightEntryDao().clear()
            t.db.dayStatusDao().clear()
            t.db.lifeModeDao().clear() // the seed's Sick period would hide days
            val days = app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock)
            val today = LocalDate.of(2026, 11, 7)
            val now = t.clock.millis()
            for (i in 1..21) {
                val day = today.minusDays(i.toLong())
                t.db.weightEntryDao().upsert(
                    WeightEntryEntity(
                        "w$i",
                        now,
                        now,
                        null,
                        day.toString(),
                        92.0,
                        app.kalil.core.model.MeasureSource.MANUAL,
                    ),
                )
                if (i == 1) {
                    days.setState(day.toString(), app.kalil.core.day.DayStateKind.FASTED) // no entries: 0 kcal
                    continue
                }
                meal(day, 1, 1000.0)
                meal(day, 2, 1000.0)
                if (i in 2..4) days.setState(day.toString(), app.kalil.core.day.DayStateKind.PARTIAL)
                if (i == 5) {
                    t.db.foodEntryDao().upsert(
                        FoodEntryEntity(
                            "p5",
                            now,
                            now,
                            null,
                            now,
                            420,
                            day.toString(),
                            MealSlot.DINNER,
                            FoodSource.PHOTO,
                            "photos/2026/11/p5.jpg",
                            AiStatus.PENDING,
                            false,
                            null,
                        ),
                    )
                }
            }
            val r = weekly.runIfDue()!!.result as AdaptiveResult.Updated
            // Recent 14 = days 1..14: the FASTED day 1 and days 6..14 → 10 (PARTIAL 2..4 and pending 5 left out).
            assertThat(r.completeDays).isEqualTo(10)
            // Window: FASTED 0 + days 6..21 at 2000 → 32000 / 17.
            assertThat(r.observedKcal).isEqualTo(1882)
        }
}
