package app.kalil.diagnostics

import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.BuildConfig
import app.kalil.backup.FileBackupFolder
import app.kalil.data.DatabaseVersionGuard
import app.kalil.data.KalilDatabase
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * 010 T593 (FR-L51, FR-L52, K-20, K-28, K-34, A-21, A-24, D-93): crash reports and the newer-data database copy stay in
 * Kalil's private storage and leave only through the share sheet (FileProvider, a per-URI read grant) — 1.8.0 wrote
 * them to the public `Download/Kalil`, readable by any app with storage access. The copy checkpoints the WAL first,
 * so the last writes are in it. Kalil's own PendingIntents carry a per-install token; a foreign app's intent doesn't.
 */
@RunWith(AndroidJUnit4::class)
class T593PrivateStorageTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Before fun clean() {
        File(context.filesDir, "crash").deleteRecursively()
        context.getDatabasePath(KalilDatabase.NAME).parentFile?.deleteRecursively()
        // BUG-201: the token is cached per JVM, its file per test's data dir — a token another test cached is never
        // in this test's file, so "a new process reads the same token" depended on the class order.
        InternalIntents.forgetForTest()
    }

    @Test
    fun `FR-L51 A-24 a crash report is kept privately, copied to the backup folder, and shared by content URI`() {
        CrashLog.pendingDir(context).resolve("kalil-crash-1.txt").writeText("boom")
        val root = tmp.newFolder("backup")
        assertThat(CrashLog.exportPending(context, FileBackupFolder(root))).isEqualTo(1)
        assertThat(root.resolve("logs/kalil-crash-1.txt").readText()).isEqualTo("boom") // his own folder: kept
        val latest = CrashLog.latest(context)!!
        assertThat(latest.readText()).isEqualTo("boom")
        assertThat(latest.canonicalPath).startsWith(context.filesDir.canonicalPath) // never public storage
        val share = CrashLog.shareIntent(context, latest)
        val inner = share.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        val uri = inner.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)!!
        assertThat(uri.scheme).isEqualTo("content")
        assertThat(uri.authority).isEqualTo("${BuildConfig.APPLICATION_ID}.files")
        assertThat(inner.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    @Test
    fun `A-24 without a backup folder the report is still kept, newest first, at most five`() {
        (1..7).forEach { i ->
            CrashLog.pendingDir(context).resolve("kalil-crash-2026010$i-000000.txt").writeText("r$i")
            CrashLog.exportPending(context, null)
        }
        assertThat(
            CrashLog.reports(context).map {
                it.readText()
            },
        ).containsExactly("r7", "r6", "r5", "r4", "r3").inOrder()
        assertThat(CrashLog.latest(context)!!.readText()).isEqualTo("r7")
    }

    @Test
    fun `FR-L51 K-34 the newer-data copy checkpoints the WAL and stays private`() {
        val file = context.getDatabasePath(KalilDatabase.NAME).apply { parentFile!!.mkdirs() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.enableWriteAheadLogging()
        db.rawQuery("PRAGMA wal_autocheckpoint=0", null).use { it.moveToFirst() }
        db.execSQL("CREATE TABLE t(v TEXT)")
        db.execSQL("INSERT INTO t VALUES('last write')")
        db.version = KalilDatabase.VERSION + 1
        // The writes are still only in the -wal file: a plain file copy (1.8.0) misses them.
        val plain = File(tmp.newFolder(), "plain.db").also { file.copyTo(it) }
        SQLiteDatabase.openDatabase(plain.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
            d.rawQuery("SELECT name FROM sqlite_master WHERE name = 't'", null).use {
                assertThat(it.count).isEqualTo(0)
            }
        }
        val copy = DatabaseVersionGuard.exportCopy(context)!!
        db.close()
        assertThat(copy.canonicalPath).startsWith(context.filesDir.canonicalPath)
        val alone = File(tmp.newFolder(), "copy.db").also { copy.copyTo(it) } // no -wal next to it
        SQLiteDatabase.openDatabase(alone.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
            d.rawQuery("SELECT v FROM t", null).use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getString(0)).isEqualTo("last write")
            }
            assertThat(d.version).isEqualTo(KalilDatabase.VERSION + 1)
        }
    }

    /**
     * T596 L1: Export must not change the newer app's database. A read-write open without the WAL flag switches a WAL
     * database back to a rollback journal (header bytes 18/19 go from 2 to 1) — the newer Kalil's file is modified.
     */
    @Test
    fun `T596 L1 the newer-data copy leaves a WAL database in WAL mode`() {
        val file = context.getDatabasePath(KalilDatabase.NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.enableWriteAheadLogging()
            db.execSQL("CREATE TABLE t(v TEXT)")
            db.execSQL("INSERT INTO t VALUES('kept')")
            db.version = KalilDatabase.VERSION + 1
        }
        assertThat(walHeader(file)).isEqualTo(listOf(2, 2))
        val copy = DatabaseVersionGuard.exportCopy(context)!!
        assertThat(walHeader(file)).isEqualTo(listOf(2, 2)) // still WAL: the newer app's file is untouched
        SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
            assertThat(d.version).isEqualTo(KalilDatabase.VERSION + 1)
        }
    }

    /** SQLite file header: byte 18 = write version, 19 = read version; 2 = WAL, 1 = rollback journal. */
    private fun walHeader(file: File): List<Int> = file.inputStream().use { input ->
        val header = ByteArray(20)
        check(input.read(header) == header.size)
        listOf(header[18].toInt(), header[19].toInt())
    }

    @Test
    fun `FR-L52 A-21 only Kalil's own intents carry the install's token`() {
        val own = InternalIntents.stamp(context, Intent("app.kalil.OPEN_CLAUDE_FEED"))
        assertThat(InternalIntents.trusted(context, own)).isTrue()
        assertThat(InternalIntents.trusted(context, Intent("app.kalil.OPEN_CLAUDE_FEED"))).isFalse()
        val forged = Intent("app.kalil.OPEN_CLAUDE_FEED").putExtra(InternalIntents.EXTRA_TOKEN, "guess")
        assertThat(InternalIntents.trusted(context, forged)).isFalse()
        InternalIntents.forgetForTest() // a new process reads the same token from the install's private file
        assertThat(InternalIntents.trusted(context, own)).isTrue()
    }
}
