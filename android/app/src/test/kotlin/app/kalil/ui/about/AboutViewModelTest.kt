package app.kalil.ui.about

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MeasureSource
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.data.TestDb
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.WeightEntryEntity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/**
 * 013 review PT-3 (with R-1 / R-11): „איך קליל מחשב“ reads the latest live weigh-in (not every row) and day 0 of the
 * plan from the first live weigh-in's write time — back-dated Health Connect rows written today keep a new plan new.
 */
@RunWith(AndroidJUnit4::class)
class AboutViewModelTest {
    private val start = LocalDate.of(2027, 1, 3)
    private val t = TestDb(millis(start).let(Instant::ofEpochMilli))

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        t.close()
        Dispatchers.resetMain()
    }

    private fun millis(d: LocalDate) = Instant.parse("${d}T06:00:00Z").toEpochMilli()

    private suspend fun seed(created: LocalDate) {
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
        // 30 days of past scale readings imported today (written now, dated back), one deleted newer row.
        val now = millis(start)
        for (i in 1..30) {
            val day = start.minusDays(i.toLong()).toString()
            t.db.weightEntryDao().upsert(
                WeightEntryEntity("w-$day", now, now, null, day, 96.0 + i / 10.0, MeasureSource.HEALTH_CONNECT),
            )
        }
        t.db.weightEntryDao().upsert(WeightEntryEntity("w-del", now, now, now, start.toString(), 50.0))
    }

    private suspend fun calc() = AboutViewModel(t.db, t.dayClock).calc.filterNotNull().first()

    @Test
    fun `PT-3 R-1 a new plan with imported weights - the latest live weigh-in, still a new plan`() = runTest {
        seed(created = start)
        val ui = calc()
        assertThat(ui.example).isFalse()
        assertThat(ui.newPlan).isTrue()
        val expected = CalcExplain.of(t.db.profileDao().get()!!, 96.1, emptyList(), start.toString())!!
        assertThat(ui.bmrKcal).isEqualTo(expected.bmrKcal) // yesterday's 96.1 kg, not the deleted 50 kg
    }

    @Test
    fun `PT-3 R-11 an existing plan - not a new plan`() = runTest {
        seed(created = LocalDate.of(2026, 11, 1))
        assertThat(calc().newPlan).isFalse()
    }
}
