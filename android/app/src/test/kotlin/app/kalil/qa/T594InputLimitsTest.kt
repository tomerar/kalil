package app.kalil.qa

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupException
import app.kalil.backup.BackupIo
import app.kalil.backup.BackupSerializer
import app.kalil.ui.claude.proposalOf
import app.kalil.ui.med.withScheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock

/**
 * T594 (010 FR-L53, FR-L54, K-21, K-29…K-32): input from outside Kalil is capped and checked. A leaflet link opens only
 * as http, https or tel; the Claude feed editor reads „1,5“ as 1.5; a backup import over 50 MB or with a version that
 * isn't a number is refused with a reason (1.8.0: out of memory / an IllegalArgumentException crash); the backup JSON
 * work runs on Dispatchers.Default.
 */
@RunWith(AndroidJUnit4::class)
class T594InputLimitsTest : FlowTest() {
    @Test
    fun `K-30 only http, https and tel links open`() {
        assertThat(withScheme("example.com/leaflet.pdf")).isEqualTo("https://example.com/leaflet.pdf")
        assertThat(withScheme("https://example.com/a")).isEqualTo("https://example.com/a")
        assertThat(withScheme("HTTP://example.com")).isEqualTo("HTTP://example.com")
        assertThat(withScheme("tel:+15550100")).isEqualTo("tel:+15550100")
        assertThat(withScheme("example.com:8080/x")).isEqualTo("https://example.com:8080/x")
        listOf(
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///sdcard/x.html",
            "content://app.kalil.files/crash/x",
            "market://details?id=x",
            " ",
        ).forEach { assertThat(withScheme(it)).isNull() }
    }

    @Test
    fun `K-31 the feed editor reads a decimal comma`() {
        val item = proposalOf("Yogurt", "150", "97,5", "8,5", "6", "4,2")!!
        assertThat(item.kcal).isEqualTo(97.5)
        assertThat(item.proteinG).isEqualTo(8.5)
        assertThat(item.fatG).isEqualTo(4.2)
        assertThat(proposalOf("Yogurt", "", "", "", "", "")).isNull()
    }

    @Test
    fun `K-32 an import over the cap is refused before it is read whole`() {
        val e = assertThrows(BackupException::class.java) { BackupIo.readCapped(ByteArray(11).inputStream(), max = 10) }
        assertThat(e.reason).isEqualTo(BackupException.Reason.TOO_LARGE)
        assertThat(BackupIo.readCapped(ByteArray(10).inputStream(), max = 10)).hasLength(10)
        assertThat(BackupIo.MAX_IMPORT_BYTES).isEqualTo(50 * 1024 * 1024)
    }

    @Test
    fun `K-32 a formatVersion that isn't a number is an unsupported file, not a crash`() {
        val serializer = BackupSerializer(t.db, Clock.systemUTC(), "test", "device")
        listOf("{}", "[1]", "\"four\"", "null").forEach { v ->
            val text = """{"app":"kalil","formatVersion":$v,"schemaVersion":5,"data":{}}"""
            val e = assertThrows(BackupException::class.java) { serializer.parse(text) }
            assertThat(e.reason).isEqualTo(BackupException.Reason.UNSUPPORTED_FORMAT)
        }
        val schema = """{"app":"kalil","formatVersion":4,"schemaVersion":{},"data":{}}"""
        assertThat(assertThrows(BackupException::class.java) { serializer.parse(schema) }.reason)
            .isEqualTo(BackupException.Reason.CHECKSUM_MISMATCH) // read as schema 0, then the usual checks
    }

    @Test
    fun `FR-L54 backup JSON work runs on Dispatchers Default`() {
        val thread = runBlocking { BackupIo.cpu { Thread.currentThread().name } }
        assertThat(thread).contains("DefaultDispatcher")
    }
}
