package app.kalil.qa

import android.Manifest
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Charter 1 probe: busy day, offline lunch photo still waiting for analysis. */
@RunWith(AndroidJUnit4::class)
class F06PendingMealReminderTest : FlowTest() {
    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun `F06_M3 a lunch snapped offline (AI pending) gets no did-you-eat reminder (QA C1-1)`() = runTest {
        // 13:00 Bangkok: the owner snapped lunch with no network → entry PENDING in the lunch slot.
        food.log(FoodSource.PHOTO, emptyList(), MealSlot.LUNCH, photoPath = "p.jpg", aiStatus = AiStatus.PENDING)
        val scheduler = ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock)
            .apply { createChannels() }
        scheduler.fire(ReminderType.MEAL, MealSlot.LUNCH)
        // Expected: lunch counts as logged for the reminder (it is on Today, waiting for AI).
        assertThat(notifications()).isEmpty()
    }
}
