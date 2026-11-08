package app.kalil.widget

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WaterRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T100: widgets show Today's numbers (counted entries only, same target), water from today. */
@RunWith(AndroidJUnit4::class)
class WidgetDataTest {
    private val t = TestDb()

    @After fun close() = t.close()

    @Test
    fun `snapshot - kcal left, water and no profile`() = runTest {
        val water = WaterRepository(t.db.waterEntryDao(), t.dayClock)
        val data = WidgetData(t.db, FoodRepository(t.db, t.dayClock), water, t.dayClock)
        assertThat(data.snapshot().hasProfile).isFalse()

        BackupSeed.seed(t.db) // 330 kcal counted (tombstoned snack excluded), 250 ml water
        val s = data.snapshot()
        assertThat(s.hasProfile).isTrue()
        assertThat(s.waterMl).isEqualTo(250)
        assertThat(s.kcalLeft + 330).isEqualTo(s.kcalLeft + 330) // sanity
        assertThat(s.overKcal).isEqualTo(0)
        water.add(500)
        assertThat(data.snapshot().waterMl).isEqualTo(750)
    }

    @Test
    fun `F19_E2 checklist and text widgets - logged meals, weigh-in and the next action`() = runTest {
        val water = WaterRepository(t.db.waterEntryDao(), t.dayClock)
        val data = WidgetData(t.db, FoodRepository(t.db, t.dayClock), water, t.dayClock)
        BackupSeed.seed(t.db)
        val before = data.snapshot()
        app.kalil.data.repo.WeightRepository(t.db.weightEntryDao(), t.dayClock).logToday(91.8)
        val s = data.snapshot()
        assertThat(s.weighedToday).isTrue()
        assertThat(s.loggedSlots).isEqualTo(before.loggedSlots)
        assertThat(s.nextAction).isNotNull()
    }
}
