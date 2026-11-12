package app.kalil.ui.claudemeal

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/** R3-05 (review-3, S4): one failed flag read is OFF for that emission only — the flag flow keeps following writes. */
class R3FlagFlowTest {
    @Test
    fun `R3-05 a failed read falls back once - the next write still reaches the switch`() = runBlocking {
        val changes = MutableStateFlow(0)
        val reads = AtomicInteger()
        val values = CopyOnWriteArrayList<Boolean>()
        val flow = readOnEach(changes, false) {
            if (reads.getAndIncrement() == 0) throw IOException("broken store") else true
        }
        val job = launch(Dispatchers.Default) { flow.collect { values += it } }
        withTimeoutOrNull(5_000) { while (values.isEmpty()) delay(10) }
        changes.value = 1 // he toggled the switch ON, the store works again
        withTimeoutOrNull(5_000) { while (values.size < 2) delay(10) }
        job.cancel()
        assertThat(values).containsExactly(false, true).inOrder()
    }
}
