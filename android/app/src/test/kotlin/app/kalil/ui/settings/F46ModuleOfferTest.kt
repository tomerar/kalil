package app.kalil.ui.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.backup.FileBackupFolder
import app.kalil.backup.RestoreService
import app.kalil.data.TestDb
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.med.MedicationRepository
import app.kalil.med.testModuleState
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/**
 * 009 A-13 (R5, D9-11): after a GitHub restore, the folder's module data is offered when a folder is already connected
 * (not only when one is picked), even after this phone's own backups without the module landed there; the offer stays
 * until he answers. Invented data only (BackupSeed).
 */
@RunWith(AndroidJUnit4::class)
class F46ModuleOfferTest : FlowTest() {
    @get:Rule val tmp = TemporaryFolder()

    private val root by lazy { tmp.newFolder("Kalil") }

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = Dispatchers.resetMain()

    private suspend fun <T> realTime(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { block() } }

    /** The old phone's last folder backup — it carries the module. */
    private suspend fun TestScope.oldPhoneBackup() {
        val old = TestDb()
        try {
            BackupSeed.seed(old.db)
            BackupSeed.seedV4(old.db)
            val s = settings(backgroundScope).apply { setBackupFolder(FOLDER) }
            BackupService(ctx, old.db, old.clock, old.dayClock, s, testLocal()) { FileBackupFolder(root) }
                .backUpToFolder()
        } finally {
            old.close()
        }
    }

    private fun vm(s: SettingsStore, service: BackupService) = BackupSettingsViewModel(
        ctx,
        s,
        service,
        RestoreService(t.db, service, s, { FileBackupFolder(root) }, t.clock),
        t.dayClock,
        testModuleState(ctx, t),
        t.db,
    )

    @Test
    fun `R5 A-13 a folder connected before the GitHub restore - offered, kept until answered, module back`() =
        runTest {
            oldPhoneBackup()
            // Reinstall: the folder is connected first, then the GitHub restore (no module in the repo snapshot)…
            val s = settings(backgroundScope).apply { setBackupFolder(FOLDER) }
            val local: DeviceLocalStore = testLocal()
            val service = BackupService(ctx, t.db, t.clock, t.dayClock, s, local) { FileBackupFolder(root) }
            BackupSeed.seed(t.db)
            local.markGitHubRestored()
            // …and this phone's own automatic backup (without the module) lands in the folder before he looks.
            t.advance(60_000L)
            service.backUpToFolder()

            val first = vm(s, service)
            assertThat(realTime { first.state.first { it.moduleOffer } }.moduleOffer).isTrue()
            // The screen closed without an answer: the flag stays, the offer comes back.
            assertThat(local.gitHubRestoredPending()).isTrue()
            val second = vm(s, service)
            realTime { second.state.first { it.moduleOffer } }
            second.answerModuleOffer(true)
            val repo = MedicationRepository(t.db, t.dayClock)
            realTime {
                while (repo.medications().isEmpty()) delay(POLL_MS)
            }
            assertThat(repo.medications().map { it.id }).containsExactly("med1", "med2")
            assertThat(local.gitHubRestoredPending()).isFalse()
        }

    @Test
    fun `R5 A-13 No is an answer - never asked again`() = runTest {
        oldPhoneBackup()
        val s = settings(backgroundScope).apply { setBackupFolder(FOLDER) }
        val local: DeviceLocalStore = testLocal()
        val service = BackupService(ctx, t.db, t.clock, t.dayClock, s, local) { FileBackupFolder(root) }
        local.markGitHubRestored()
        val first = vm(s, service)
        realTime { first.state.first { it.moduleOffer } }
        first.answerModuleOffer(false)
        realTime {
            while (local.gitHubRestoredPending()) delay(POLL_MS)
        }
        assertThat(MedicationRepository(t.db, t.dayClock).medications()).isEmpty()
    }

    private companion object {
        const val FOLDER = "content://kalil"
        const val WAIT_MS = 10_000L
        const val POLL_MS = 20L
    }
}
