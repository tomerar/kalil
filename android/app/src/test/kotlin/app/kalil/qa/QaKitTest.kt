package app.kalil.qa

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/** T102: the QA kit itself behaves (clock moves, traveller zone, fake imports). */
@RunWith(AndroidJUnit4::class)
class QaKitTest : FlowTest() {
    @Test
    fun `clock, traveller zone and fake Health Connect`() = runTest {
        val day = t.dayClock.stamp().logicalDay
        hours(24)
        assertThat(t.dayClock.stamp().logicalDay).isNotEqualTo(day)
        t.moveTo(ZoneId.of("Europe/London"))
        assertThat(t.dayClock.stamp().tzOffsetMin).isEqualTo(0)
        health.scaleWeighIn("2026-11-08", 91.8)
        health.steps("2026-11-08", 4200)
        assertThat(t.db.weightEntryDao().forDay("2026-11-08")!!.kg).isEqualTo(91.8)
        assertThat(t.db.stepDayDao().all().single().steps).isEqualTo(4200)
        logMeal()
        assertThat(t.db.foodEntryDao().all()).hasSize(1)
    }
}
