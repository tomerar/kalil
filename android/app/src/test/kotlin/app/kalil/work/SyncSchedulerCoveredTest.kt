package app.kalil.work

import androidx.work.WorkInfo.State
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** T437: "already scheduled?" looks at every run of the unique chain, not only the first. */
class SyncSchedulerCoveredTest {
    @Test
    fun `SM-D-15 a waiting run anywhere in the chain covers the change - no extra backups or commits`() {
        // APPEND_OR_REPLACE keeps the finished run first in the list; the waiting one comes after it.
        assertThat(SyncScheduler.covered(listOf(State.SUCCEEDED, State.ENQUEUED))).isTrue()
        assertThat(SyncScheduler.covered(listOf(State.RUNNING, State.BLOCKED))).isTrue()
        assertThat(SyncScheduler.covered(listOf(State.SUCCEEDED, State.FAILED))).isFalse()
        assertThat(SyncScheduler.covered(emptyList())).isFalse()
    }
}
