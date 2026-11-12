package app.kalil.data.local

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Properties

/**
 * R2-02 (review-2, S3): the Snap loop stats and the handoff keys live in their own noBackup file, so a stats write
 * (every Snap) never rewrites the install identity in `device-local.properties` (installId, restoreEpoch).
 */
class R2LoopFileTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun props(file: File) = Properties().apply { file.inputStream().use { load(it) } }

    @Test
    fun `R2-02 a stats write leaves device-local properties untouched - same bytes and mtime`() = runTest {
        val dir = tmp.newFolder()
        val store = DeviceLocalStore(dir)
        store.installId()
        store.bumpRestoreEpoch()
        store.updateLoopEvents { "first" } // any one-time move is done here
        val identity = File(dir, "device-local.properties")
        identity.setLastModified(IDENTITY_MTIME)
        val bytes = identity.readBytes()
        store.updateLoopEvents { "$it,second" }
        store.setHandoffEnabled(true)
        store.setHandoffAskPending()
        store.deferHandoffAsk()
        store.answerHandoffWorked(true)
        store.setHandoffEnabled(false)
        assertThat(identity.readBytes()).isEqualTo(bytes)
        assertThat(identity.lastModified()).isEqualTo(IDENTITY_MTIME)
        assertThat(store.loopEvents()).isEqualTo("first,second")
        assertThat(store.restoreEpoch()).isEqualTo(1L)
    }

    @Test
    fun `R2-02 existing loop and handoff keys move once from device-local properties`() = runTest {
        val dir = tmp.newFolder()
        File(dir, "device-local.properties").writeText(
            "installId=install-1\ndeviceId=device-1\nrestoreEpoch=3\nsnapLoopEvents=encoded\n" +
                "handoffEnabled=1\nhandoffWorked=0\nhandoffAskPending=2\n",
        )
        val store = DeviceLocalStore(dir)
        assertThat(store.loopEvents()).isEqualTo("encoded")
        assertThat(store.handoffEnabled()).isTrue()
        assertThat(store.handoffWorked()).isFalse()
        assertThat(store.handoffAskPending()).isTrue()
        assertThat(store.handoffAskAtImport()).isFalse()
        val identity = props(File(dir, "device-local.properties"))
        assertThat(identity.stringPropertyNames()).containsExactly("installId", "deviceId", "restoreEpoch")
        assertThat(props(File(dir, "snap-loop.properties")).stringPropertyNames())
            .containsExactly("snapLoopEvents", "handoffEnabled", "handoffWorked", "handoffAskPending")
        val restarted = DeviceLocalStore(dir) // a new process: the moved values, nothing copied twice
        assertThat(restarted.installId()).isEqualTo("install-1")
        assertThat(restarted.restoreEpoch()).isEqualTo(3L)
        assertThat(restarted.loopEvents()).isEqualTo("encoded")
        assertThat(restarted.handoffEnabled()).isTrue()
    }

    private companion object {
        const val IDENTITY_MTIME = 1_600_000_000_000L
    }
}
