package app.kalil.claude

import app.kalil.core.claude.LoopEventType
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.local.LegacyDeviceLocal
import app.kalil.data.local.LegacySource
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** 005 review-1: the Snap loop's device side — "זה עבד?" (A-15) and the stats writes (A-10 rule 8). */
class SnapLoopTest {
    @get:Rule val tmp = TemporaryFolder()

    private var now = 1_000_000L

    private fun loop(dir: File = tmp.newFolder()) = DeviceLocalStore(dir).let { it to SnapLoop(it) { now } }

    @Test
    fun `R1-03 Did it work - later asks at most once more, at the next Snap, never at each import`() = runBlocking {
        val (_, loop) = loop()
        loop.handoffSent()
        loop.answerImported()
        assertThat(loop.askWorked.value).isTrue() // the first import after the send asks
        loop.later()
        assertThat(loop.askWorked.value).isFalse()
        loop.answerImported() // the next import: not again
        assertThat(loop.askWorked.value).isFalse()
        assertThat(loop.askAtSnap()).isTrue() // once more, at the next Snap
        loop.later()
        assertThat(loop.askAtSnap()).isFalse() // and never again
        loop.answerImported()
        assertThat(loop.askWorked.value).isFalse()
        loop.handoffSent() // another photo: still not asked again
        assertThat(loop.askAtSnap()).isFalse()
    }

    @Test
    fun `R1-03 switching the experiment off clears the pending question`() = runBlocking {
        val (local, loop) = loop()
        local.setHandoffEnabled(true)
        loop.handoffSent()
        assertThat(local.handoffAskPending()).isTrue()
        local.setHandoffEnabled(false)
        assertThat(local.handoffAskPending()).isFalse()
        loop.answerImported()
        assertThat(loop.askWorked.value).isFalse()
        assertThat(loop.askAtSnap()).isFalse()
    }

    @Test
    fun `R2-05 SnapLoop setEnabled - OFF drops a pending question but keeps the done marker, OFF then ON never asks`() =
        runBlocking {
            val (local, loop) = loop()
            loop.setEnabled(true)
            assertThat(local.handoffEnabled()).isTrue()
            loop.handoffSent()
            loop.answerImported()
            assertThat(loop.askWorked.value).isTrue()
            loop.setEnabled(false) // a pending question goes with the experiment
            assertThat(loop.askWorked.value).isFalse()
            assertThat(local.handoffEnabled()).isFalse()
            assertThat(local.handoffAskPending()).isFalse()
            loop.setEnabled(true)
            loop.handoffSent() // asked again: never answered, never put off twice
            assertThat(loop.askAtSnap()).isTrue()
            loop.later()
            assertThat(loop.askAtSnap()).isTrue()
            loop.later() // the second "later" ends it ...
            loop.setEnabled(false)
            loop.setEnabled(true) // ... and OFF then ON doesn't bring it back
            loop.handoffSent()
            loop.answerImported()
            assertThat(loop.askWorked.value).isFalse()
            assertThat(loop.askAtSnap()).isFalse()
        }

    @OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.DelicateCoroutinesApi::class)
    @Test
    fun `R1-04 a stats write runs off the caller's thread and a failing store never throws into the Snap`() {
        // The first read of the store runs its init on the thread that does the I/O: Main must never be that thread.
        var ioThread: String? = null
        val legacy = object : LegacySource {
            override suspend fun read(): LegacyDeviceLocal {
                ioThread = Thread.currentThread().name
                return LegacyDeviceLocal()
            }

            override suspend fun clear(fresh: Boolean) = Unit

            override fun isPackageUpdate() = false
        }
        val main = newSingleThreadContext("snap-main")
        val loop = SnapLoop(DeviceLocalStore(tmp.newFolder(), legacy)) { now }
        runBlocking(main) { loop.record(LoopEventType.SNAP_TAP) }
        assertThat(ioThread).isNotNull()
        assertThat(ioThread).doesNotContain("snap-main") // debug mode adds " @coroutine#n"
        // A store that can't be written (no space, a broken folder): the Snap goes on, nothing thrown.
        val broken = SnapLoop(DeviceLocalStore(tmp.newFile("not-a-folder"))) { now }
        runBlocking(main) {
            broken.record(LoopEventType.SNAP_TAP)
            broken.handoffSent()
            broken.answerImported()
            assertThat(broken.askAtSnap()).isFalse()
            broken.answer(true)
            broken.later()
            assertThat(broken.events()).isEmpty()
        }
        main.close()
    }
}
