package app.kalil.core.fasting

import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** DR-01: the day file's `fasting` object `{mode, window, status}` for Claude. */
class FastingDayTest {
    private val window = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 12 * 60, windowEndMin = 20 * 60)
    private val cutoff = FastingPlan(FastingMode.CUTOFF, cutoffMin = 20 * 60 + 30)

    @Test
    fun `DR-01 no plan means no fasting object`() {
        assertThat(FastingDay.of(FastingPlan(FastingMode.OFF), isToday = true, minuteOfDay = 600, pastFast = null))
            .isNull()
        assertThat(FastingDay.window(FastingPlan(FastingMode.INTERMITTENT))).isNull()
        assertThat(FastingDay.of(FastingPlan(FastingMode.CUTOFF), true, 600, null)).isNull()
    }

    @Test
    fun `DR-01 today shows the live phase`() {
        assertThat(FastingDay.of(window, true, 13 * 60, null)).isEqualTo(
            FastingDay.Summary("INTERMITTENT", "12:00-20:00", "EATING"),
        )
        assertThat(FastingDay.of(window, true, 21 * 60, null)!!.status).isEqualTo("FASTING")
        assertThat(FastingDay.of(cutoff, true, 13 * 60, null)).isEqualTo(
            FastingDay.Summary("CUTOFF", "04:00-20:30", "OPEN"),
        )
        assertThat(FastingDay.of(cutoff, true, 22 * 60, null)!!.status).isEqualTo("KITCHEN_CLOSED")
    }

    @Test
    fun `DR-01 a past day shows how that day's fast went, or NONE`() {
        assertThat(FastingDay.of(window, false, 0, FastStatus.COMPLETED)!!.status).isEqualTo("COMPLETED")
        assertThat(FastingDay.of(window, false, 0, FastStatus.BROKEN_EARLY)!!.status).isEqualTo("BROKEN_EARLY")
        assertThat(FastingDay.of(window, false, 0, null)!!.status).isEqualTo("NONE")
    }
}
