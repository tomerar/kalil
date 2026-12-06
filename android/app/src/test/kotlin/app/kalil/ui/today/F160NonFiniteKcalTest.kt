package app.kalil.ui.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * F1-60 (BUG-094, fresh review R4): home reads a day whose calories are not a number (a damaged row: +∞ and −∞ add up
 * to NaN; SQLite keeps infinities) without crashing — BUG-075's `roundToInt()` throws on NaN where `toInt()` gave 0.
 */
@RunWith(AndroidJUnit4::class)
class F160NonFiniteKcalTest {
    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    @Test
    fun `BUG-094 R4 a day whose kcal add up to NaN opens without a crash`() {
        rig.log("Toast", 120.0, MealSlot.BREAKFAST)
        rig.log("Soup", 200.0, MealSlot.LUNCH)
        rig.t.db.openHelper.writableDatabase.execSQL("UPDATE food_item SET kcal = 1e999 WHERE name = 'Toast'")
        rig.t.db.openHelper.writableDatabase.execSQL("UPDATE food_item SET kcal = -1e999 WHERE name = 'Soup'")
        val vm = rig.vm
        val watch = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
        val failure = mutableListOf<Throwable>()
        watch.launch(kotlinx.coroutines.CoroutineExceptionHandler { _, e -> failure += e }) { vm.state.collect {} }
        val end = System.currentTimeMillis() + 10_000
        while (vm.state.value.loading && failure.isEmpty() && System.currentTimeMillis() < end) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        watch.cancel()
        assertThat(failure).isEmpty()
        val state = vm.state.value
        assertThat(state.loading).isFalse()
        assertThat(state.energy.eatenKcal).isEqualTo(0) // not a number → 0, as `toInt()` read it before 1.9.1
    }
}
