package app.kalil.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupSchedulerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val t = TestDb()

    @Before fun init() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    @After fun close() = t.close()

    @Test
    fun `repeated changes do not push back a pending backup (no starvation)`() {
        val scheduler = BackupScheduler(context, t.db)
        kotlinx.coroutines.runBlocking { scheduler.onDataChanged() }
        val first = WorkManager.getInstance(context).getWorkInfosForUniqueWork(BackupScheduler.DEBOUNCED).get().single()
        kotlinx.coroutines.runBlocking { scheduler.onDataChanged() }
        kotlinx.coroutines.runBlocking { scheduler.onDataChanged() }
        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(BackupScheduler.DEBOUNCED).get()
        assertThat(infos.map { it.id }).containsExactly(first.id)
        assertThat(infos.single().state).isEqualTo(WorkInfo.State.ENQUEUED)
        assertThat(infos.single().initialDelayMillis).isEqualTo(15 * 60_000L)
    }

    @Test
    fun `daily backup is scheduled once`() {
        val scheduler = BackupScheduler(context, t.db)
        scheduler.scheduleDaily()
        scheduler.scheduleDaily()
        assertThat(WorkManager.getInstance(context).getWorkInfosForUniqueWork(BackupScheduler.DAILY).get()).hasSize(1)
    }

    @Test
    fun `backup trigger watches every Room table`() {
        val schema = java.io.File(
            "schemas/app.kalil.data.KalilDatabase/${app.kalil.data.KalilDatabase.VERSION}.json",
        ).readText()
        val tables = Regex("\"tableName\": \"([a-z_]+)\"").findAll(schema).map { it.groupValues[1] }.toSet()
        assertThat((BackupScheduler.TABLES + BackupScheduler.DEVICE_ONLY).toSet()).isEqualTo(tables)
        assertThat(BackupScheduler.TABLES.toSet()).containsNoneIn(BackupScheduler.DEVICE_ONLY)
    }
}
