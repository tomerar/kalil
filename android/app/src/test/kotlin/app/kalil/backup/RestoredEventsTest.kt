package app.kalil.backup

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** 1.8.1 gate: a slow collector of the restore signal must never make the signal fail for a newer one. */
class RestoredEventsTest {
    @Test
    fun `a stuck collector never blocks the restore signal for a new one`() = runTest {
        // A collector that never finishes handling (a leftover from an earlier app instance).
        val stuck = backgroundScope.launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            RestoreService.restoredEvents.collect { awaitCancellation() }
        }
        assertThat(RestoreService.restoredEvents.tryEmit(Unit)).isTrue() // the stuck one takes it
        assertThat(RestoreService.restoredEvents.tryEmit(Unit)).isTrue() // fills the buffer
        val fresh = backgroundScope.async(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            RestoreService.restoredEvents.first()
        }
        assertThat(RestoreService.restoredEvents.tryEmit(Unit)).isTrue() // failed before DROP_OLDEST
        assertThat(fresh.isCompleted).isTrue()
        stuck.cancel()
    }
}
