package app.kalil.qa

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ai.AiResult
import app.kalil.ai.FoodRequest
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/** T102: the QA kit itself behaves (scripted AI, clock moves, traveller zone, fake imports). */
@RunWith(AndroidJUnit4::class)
class QaKitTest : FlowTest() {
    @Test
    fun `scripted AI answers in order, then reports no key`() = runTest {
        ai.foodScript += FakeAiProvider.quota429
        ai.foodScript += FakeAiProvider.notFood
        val r = FoodRequest(text = "x", locale = "en-US", mealSlot = MealSlot.LUNCH, localTime = "13:00")
        assertThat(ai.analyzeFood(r)).isInstanceOf(AiResult.Retryable::class.java)
        assertThat(ai.analyzeFood(r)).isEqualTo(FakeAiProvider.notFood)
        assertThat(ai.analyzeFood(r)).isInstanceOf(AiResult.Fatal::class.java)
        assertThat(ai.foodRequests).hasSize(3)
    }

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
