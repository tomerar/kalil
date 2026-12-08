package app.kalil.data.repo

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * BUG-167 (review L3): Progress and a chart's full view read „today“ once, so across the day start yesterday stayed
 * the TODAY point and the new day was missing. [dayTicks] re-reads the logical day every minute and emits only when it
 * changes, as Today's own ticker does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DayTicksTest {
    @Test
    fun `BUG-167 the logical day is re-read each minute and emitted once per day`() = runTest {
        var today = "2026-12-07"
        val seen = mutableListOf<String>()
        val job = backgroundScope.launch { dayTicks({ today }, tickMillis = 60_000L).toList(seen) }
        runCurrent()
        assertThat(seen).containsExactly("2026-12-07")
        advanceTimeBy(60_001L)
        assertThat(seen).containsExactly("2026-12-07") // same day: nothing new
        today = "2026-12-08" // 04:00 passed (the profile's day start)
        advanceTimeBy(60_001L)
        assertThat(seen).containsExactly("2026-12-07", "2026-12-08").inOrder()
        job.cancel()
    }
}
