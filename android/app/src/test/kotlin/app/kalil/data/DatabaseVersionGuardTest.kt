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
}
