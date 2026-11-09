package app.kalil.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.repo.FastBreakThreshold
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.habits.HabitsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * T449 re-review #3 (docs/reviews/2026-11-09_state-machines-rereview-3.md): the restore findings R3-02, R3-05 and
 * R3-07 (a). R3-01 is in FolderBackupWriterTest (and the R2-07 test), R3-03/04/07 (b) in T449Fixes3AlarmTest.
 */
@RunWith(AndroidJUnit4::class)
class T449Fixes3BackupTest {
    @get:Rule val tmp = TemporaryFolder()
    private val old = TestDb()
    private val phone = TestDb()
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @After fun close() {
        old.close()
        phone.close()
    }

    private fun TestScope.settings(): SettingsStore = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.newFolder(), "s.preferences_pb") },
    )

    private fun service(settings: SettingsStore) = BackupService(
        ctx,
        phone.db,
        phone.clock,
        phone.dayClock,
        settings,
        testLocal(),
        DataMutex(),
        BackupFolderFactory { error("none") },
    )

    private fun restoreOf(backup: BackupService, settings: SettingsStore) =
        RestoreService(phone.db, backup, settings, BackupFolderFactory { error("no folder") }, phone.clock)

    private suspend fun oldBackup(): ParsedBackup {
        BackupSeed.seed(old.db)
        val s = BackupSerializer(old.db, old.clock, "1.4.0", "old")
        return s.parse(s.export())
    }

    private fun pendingJob() = File(ctx.filesDir, "${RestoreService.PENDING_DIR}/job.properties")

    private suspend fun log(name: String) = FoodRepository(phone.db, phone.dayClock).log(
        FoodSource.MANUAL,
        listOf(NewItem(name, 50.0, 150.0, 5.0, 20.0, 3.0, ItemOrigin.MANUAL)),
    )

    private suspend fun liveNames() = phone.db.foodItemDao().all().filter { it.deletedAt == null }.map { it.name }

    /** The process dies here: the restore coroutine is gone (a plain cancel no longer stops it, R3-07). */
    private suspend fun dies(outer: CompletableDeferred<Job>): Nothing {
        outer.await().cancel()
        throw CancellationException("process died")
    }

    // ---- R3-02 (S3) -----------------------------------------------------------------------------------------------

    @Test
    fun `R3-02 a Replace killed after its commit is finished at the next start even when a write landed first`() =
        runTest {
            val parsed = oldBackup()
            val settings = settings()
            val backup = service(settings)
            val restore = restoreOf(backup, settings)
            log("Toast")
            val outer = CompletableDeferred<Job>()
            restore.afterReplace = {
                restore.afterReplace = null
                dies(outer)
            }
            val cut = async { restore.restore(parsed, RestoreMode.REPLACE) }
            outer.complete(cut)
            runCatching { cut.await() }
            assertThat(pendingJob().exists()).isTrue()

            log("Bread") // a write before the next start moves the high-water mark past the restore's
            restore.resumePending() // next cold start

            assertThat(RestoreService.held.value).isFalse() // the restore is in: nothing to ask, nothing skipped
            assertThat(pendingJob().exists()).isFalse()
            assertThat(settings.current().onboardingDone).isTrue() // the after-restore steps ran
            assertThat(liveNames()).contains("Bread")
            assertThat(RestoreMarker.read(phone.db)).isNull() // done: the marker is cleared
        }

    @Test
    fun `R3-02 a Merge rolled back before its commit is never taken for committed - it is merged at the next start`() =
        runTest {
            val parsed = oldBackup()
            val settings = settings()
            val backup = service(settings)
            val restore = restoreOf(backup, settings)
            val outer = CompletableDeferred<Job>()
            restore.beforeReplace = {
                restore.beforeReplace = null
                dies(outer)
            }
            val cut = async { restore.restore(parsed, RestoreMode.MERGE) }
            outer.complete(cut)
            runCatching { cut.await() }
            assertThat(pendingJob().exists()).isTrue()
            assertThat(RestoreMarker.read(phone.db)).isNull() // rolled back with the transaction

            restore.resumePending()
            val names = old.db.foodItemDao().all().filter { it.deletedAt == null }.map { it.name }
            assertThat(liveNames()).containsAtLeastElementsIn(names)
            assertThat(pendingJob().exists()).isFalse()
        }

    // ---- R3-05 (S3) -----------------------------------------------------------------------------------------------

    @Test
    fun `R3-05 a 1_3 backup merged later never makes this phone's 1_4 fasts 1_3 ones - its hand ends stay ended`() =
        runTest {
            val settings = settings()
            val habits = HabitsRepository(phone.db, phone.dayClock)
            BackupSeed.seed(phone.db)
            phone.db.fastLogDao().clear()
            habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
            habits.markLegacyFastsOnce(settings) // this 1.4 install's one-time re-encoding
            phone.db.fastLogDao().clear()
            val cutoff = settings.legacyFastsMarkedAt()!!
            val now = phone.clock.millis()
            val hour = 3_600_000L
            // This phone (1.4): a fast broken by a meal at -1 h that he later moved away (NEW-04) → it reopens.
            phone.db.fastLogDao().upsert(
                FastLogEntity(
                    "mine",
                    now - 15 * hour,
                    cutoff + 1,
                    null,
                    now - 15 * hour,
                    now + hour,
                    now - hour,
                    FastStatus.BROKEN_EARLY,
                ),
            )
            // His old 1.3 phone, its clock an hour ahead: "End fast" stored like a meal (no food at its end).
            old.db.fastLogDao().upsert(
                FastLogEntity(
                    "theirs",
                    now - 40 * hour,
                    now + hour,
                    null,
                    now - 40 * hour,
                    now - 24 * hour,
                    now - 30 * hour,
                    FastStatus.BROKEN_EARLY,
                ),
            )
            val v13 = BackupSerializer(old.db, old.clock, "1.3.0", "old").run { parse(export()) }
                .let { it.copy(meta = it.meta.copy(formatVersion = 1)) }
            restoreOf(service(settings), settings).restore(v13, RestoreMode.MERGE)

            FoodRepository(phone.db, phone.dayClock, fastBreak = FastBreakThreshold(settings)).log(
                FoodSource.MANUAL,
                listOf(NewItem("Tea", 100.0, 0.0, 0.0, 0.0, 0.0, ItemOrigin.MANUAL)),
            )
            val rows = phone.db.fastLogDao().all().associateBy { it.id }
            assertThat(rows.getValue("mine").status).isEqualTo(FastStatus.ACTIVE)
            val theirs = rows.getValue("theirs")
            assertThat(theirs.status).isEqualTo(FastStatus.BROKEN_EARLY) // a 1.3 hand end is never reopened
            assertThat(theirs.plannedEndAt).isEqualTo(theirs.actualEndAt) // re-encoded explicitly in the restore
            assertThat(theirs.updatedAt).isAtLeast(cutoff)
            assertThat(settings.legacyFastsMarkedAt()).isEqualTo(cutoff) // one cut-off; restores never move it
        }

    // ---- R3-07 (S3) -----------------------------------------------------------------------------------------------

    @Test
    fun `R3-07 Back after the commit never cancels the after-restore steps`() = runTest {
        val parsed = oldBackup()
        val settings = settings()
        val backup = service(settings)
        val restore = restoreOf(backup, settings)
        val outer = CompletableDeferred<Job>()
        restore.afterReplace = {
            restore.afterReplace = null
            outer.await().cancel() // he leaves the screen right after the commit
        }
        val back = async { restore.restore(parsed, RestoreMode.REPLACE) }
        outer.complete(back)
        runCatching { back.await() }

        // No cold start needed: the steps after the commit ran, and the job is done.
        assertThat(settings.current().onboardingDone).isTrue()
        assertThat(backup.local.lastBackupCounts()).isEqualTo(backup.liveCounts())
        assertThat(pendingJob().exists()).isFalse()
        assertThat(RestoreMarker.read(phone.db)).isNull()
    }
}
