package app.kalil.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

/** G6 (T410): a database written by a newer Kalil is detected before Room opens it — never a crash loop. */
@RunWith(AndroidJUnit4::class)
class DatabaseVersionGuardTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun dbAt(version: Int) {
        val file = ctx.getDatabasePath(KalilDatabase.NAME).apply {
            parentFile?.mkdirs()
            delete()
        }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { it.version = version }
    }

    @Test
    fun `G6 no database, the same version, or older - not newer`() {
        ctx.getDatabasePath(KalilDatabase.NAME).delete()
        assertThat(DatabaseVersionGuard.isNewerThanApp(ctx)).isFalse()
        dbAt(KalilDatabase.VERSION)
        assertThat(DatabaseVersionGuard.isNewerThanApp(ctx)).isFalse()
        dbAt(2)
        assertThat(DatabaseVersionGuard.isNewerThanApp(ctx)).isFalse()
    }

    @Test
    fun `G6 a database from a newer Kalil is caught and the file is left untouched`() {
        dbAt(KalilDatabase.VERSION + 1)
        assertThat(DatabaseVersionGuard.isNewerThanApp(ctx)).isTrue()
        assertThat(DatabaseVersionGuard.versionOnDisk(ctx)).isEqualTo(KalilDatabase.VERSION + 1)
    }

    /**
     * 008 F45_E2 (R27, R41): 1.7.0 writes schema 4; the 1.6 guard is this same check with VERSION 3, so a 1.6 install
     * over 1.7 data sees a newer database and shows "needs a newer Kalil" + Export instead of opening it.
     */
    @Test
    fun `F45_E2 a schema-4 database is newer than the 1_6 schema 3 - refused with Export, file untouched`() {
        assertThat(KalilDatabase.VERSION).isAtLeast(4)
        dbAt(4)
        val onDisk = DatabaseVersionGuard.versionOnDisk(ctx)!!
        assertThat(onDisk > V1_6_SCHEMA).isTrue() // what the 1.6 guard computes
        assertThat(DatabaseVersionGuard.isNewerThanApp(ctx)).isFalse() // 1.7 and later open it
        assertThat(DatabaseVersionGuard.versionOnDisk(ctx)).isEqualTo(4)
    }

    /** 009 F46_R2 (R53): 1.8.0 writes schema 5; the 1.7 guard (VERSION 4) sees a newer database and refuses it. */
    @Test
    fun `F46_R2 a schema-5 database is newer than the 1_7 schema 4 - refused with Export, file untouched`() {
        assertThat(KalilDatabase.VERSION).isEqualTo(5)
        dbAt(5)
        val onDisk = DatabaseVersionGuard.versionOnDisk(ctx)!!
        assertThat(onDisk > V1_7_SCHEMA).isTrue() // what the 1.7 guard computes
        assertThat(DatabaseVersionGuard.isNewerThanApp(ctx)).isFalse() // 1.8 itself opens it
        assertThat(DatabaseVersionGuard.versionOnDisk(ctx)).isEqualTo(5)
    }

    private companion object {
        const val V1_6_SCHEMA = 3
        const val V1_7_SCHEMA = 4
    }
}
