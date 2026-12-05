package app.kalil.qa

import android.net.Uri
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.backup.BackupFolder
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupSerializer
import app.kalil.backup.BackupService
import app.kalil.backup.FileBackupFolder
import app.kalil.backup.FolderBackupWriter
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.KalilDatabase
import app.kalil.data.TestDb
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.WriteClock
import app.kalil.data.secrets.SecretStore
import app.kalil.data.testLocal
import app.kalil.sync.DataRepoExporter
import app.kalil.sync.FakeGitHub
import app.kalil.sync.GitHubClient
import app.kalil.sync.GitHubClientFactory
import app.kalil.sync.GitHubRestore
import app.kalil.ui.changes.ChangesContent
import app.kalil.ui.changes.ChangesViewModel
import app.kalil.ui.onboarding.FailReason
import app.kalil.ui.onboarding.RestoreEvent
import app.kalil.ui.onboarding.RestorePhase
import app.kalil.ui.onboarding.RestoreScreen
import app.kalil.ui.onboarding.RestoreUiState
import app.kalil.ui.onboarding.RestoreViewModel
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.WhatMovedSource
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.Instant

/**
 * F02 Restore after reinstall (qa-flows.md): the restore screen's ViewModel over the real restore
 * services, a real backup folder on disk, FakeGitHub for kalil-data, and what the screen then says.
 * G1 (RestoreServiceTest), G2 (GitHubRestoreTest) and E1 (BackupFixtureTest) live with their layers.
 */
@RunWith(AndroidJUnit4::class)
class F02RestoreFlowTest : FlowTest() {
    @get:Rule val tmp = TemporaryFolder()

    @get:Rule val compose = createComposeRule()

    private val oldPhone = TestDb(Instant.parse("2026-11-06T06:00:00Z"))
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }

    @Before fun main() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        // 010 T583 (FR-L30): reminders are armed only while they can be shown — the restored phone allows them.
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun close() {
        Dispatchers.resetMain()
        oldPhone.close()
        server.close()
    }

    /** The new phone: real backup + restore services; folder URIs map to directories. */
    private inner class Phone(
        scope: CoroutineScope,
        private val folders: Map<String, File> = emptyMap(),
        local: DeviceLocalStore? = null,
    ) {
        private fun open(uri: String): BackupFolder = FileBackupFolder(folders.getValue(uri))

        val settings = settings(scope)
        val backup = BackupService(ctx, t.db, t.clock, t.dayClock, settings, testLocal()) { open(it) }
        val restore = RestoreService(t.db, backup, settings, { open(it) }, t.clock, deviceLocal = local)
        private val secrets = SecretStore(
            PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "k.preferences_pb") },
            aead(),
        )
        private val clients = GitHubClientFactory { token, repo ->
            GitHubClient(OkHttpClient(), token, repo, baseUrl = server.url("/").toString())
        }
        val gitHub = GitHubRestore(clients, restore, backup, secrets)

        fun screen() = RestoreViewModel(ctx, restore, settings, gitHub)
    }

    private fun aead(): Aead {
        AeadConfig.register()
        return KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun oldSerializer() = BackupSerializer(oldPhone.db, oldPhone.clock, "0.1.0", "old-phone")

    /** The old phone writes its folder backup the real way (latest + daily copy). */
    private suspend fun oldPhoneBacksUp(root: File, day: String = "2026-11-06"): String {
        val serializer = oldSerializer()
        val json = serializer.export()
        FolderBackupWriter(FileBackupFolder(root), FolderBackupWriter.inspector(serializer)).write(json, day)
        return json
    }

    private suspend fun RestoreViewModel.await(done: (RestorePhase) -> Boolean): RestorePhase =
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { state.map { it.phase }.first(done) } }

    private suspend fun RestoreViewModel.awaitExit() =
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { exit.first { it != null } } }

    private fun show(state: RestoreUiState) = compose.setContent {
        KalilTheme { RestoreScreen(state, onEvent = {}, onPickFolder = {}, onStartFresh = {}) }
    }

    private fun shown(text: String, substring: Boolean = true) =
        compose.onNodeWithText(text, substring = substring).performScrollTo().assertIsDisplayed()

    private suspend fun snapshotOf(db: KalilDatabase) = BackupSerializer(db, t.clock, "t", "t").snapshot()

    @Test
    fun `F02_B1 corrupted latest - falls back to the newest valid daily copy and says so`() {
        lateinit var state: RestoreUiState
        runTest {
            val root = tmp.newFolder("Kalil")
            BackupSeed.seed(oldPhone.db)
            oldPhoneBacksUp(root, "2026-11-05")
            oldPhone.db.weightEntryDao().upsert(
                WeightEntryEntity("kg2", 2, 2, null, "2026-11-06", 92.0),
            )
            val good = oldPhoneBacksUp(root, "2026-11-06")
            File(root, "kalil-latest.json").writeText(good.dropLast(40)) // torn / damaged file
            val phone = Phone(backgroundScope, mapOf("content://k" to root))
            val vm = phone.screen()
            vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://k")))
            val found = vm.await { it is RestorePhase.Found } as RestorePhase.Found
            assertThat(found.summary.usedFallback).isTrue()
            assertThat(found.summary.weighIns).isEqualTo(2) // the newest daily (11-06), not 11-05
            vm.onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
            vm.awaitExit()
            assertThat(t.db.weightEntryDao().all().map { it.kg }).containsExactly(92.4, 92.0)
            state = RestoreUiState(phase = found)
        }
        show(state)
        shown("The newest file was damaged, so this is the latest good daily copy.")
    }

    @Test
    fun `F02_B2 folder with no backups - No backup found, start fresh still offered`() {
        lateinit var state: RestoreUiState
        runTest {
            val phone = Phone(backgroundScope, mapOf("content://empty" to tmp.newFolder("Empty")))
            val vm = phone.screen()
            vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://empty")))
            vm.await { it == RestorePhase.NotFound }
            assertThat(phone.settings.current().backupFolderUri).isNull() // nothing adopted
            assertThat(phone.settings.current().onboardingDone).isFalse()
            state = vm.state.value
        }
        show(state)
        shown("No Kalil backup in that folder.")
        shown("Start", substring = false)
        shown("Restore from backup", substring = false)
    }

    @Test
    fun `F02_B3 backup from a newer app version - update Kalil first, nothing written`() {
        lateinit var state: RestoreUiState
        runTest {
            val root = tmp.newFolder("Newer")
            BackupSeed.seed(oldPhone.db)
            val current = "\"formatVersion\":${app.kalil.backup.FormatConverters.CURRENT}"
            val future = oldSerializer().export().replace(current, "\"formatVersion\":99")
            File(root, "kalil-latest.json").writeText(future)
            val before = root.walkTopDown().filter { it.isFile }.associate { it.path to it.readBytes().toList() }
            val phone = Phone(backgroundScope, mapOf("content://newer" to root))
            val vm = phone.screen()
            vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://newer")))
            vm.await { it == RestorePhase.NewerFormat }
            // Nothing written anywhere: database, settings, folder.
            assertThat(t.db.profileDao().get()).isNull()
            assertThat(t.db.foodEntryDao().all()).isEmpty()
            assertThat(phone.settings.current().backupFolderUri).isNull()
            assertThat(phone.backup.backUpToFolder()).isEqualTo(app.kalil.backup.BackupOutcome.NoFolder)
            val after = root.walkTopDown().filter { it.isFile }.associate { it.path to it.readBytes().toList() }
            assertThat(after).isEqualTo(before)
            state = vm.state.value
        }
        show(state)
        shown("This backup was made by a newer Kalil. Update Kalil first")
        shown("Update Kalil", substring = false) // re-audit E-13: the fix is a button
    }

    @Test
    fun `F02_B4 wrong or expired GitHub token - clear error, folder restore still works`() {
        lateinit var state: RestoreUiState
        runTest {
            val root = tmp.newFolder("Kalil")
            BackupSeed.seed(oldPhone.db)
            val json = oldPhoneBacksUp(root)
            fake.externalCommit(DataRepoExporter.SNAPSHOT, json)
            fake.tokenOk = false
            val phone = Phone(backgroundScope, mapOf("content://k" to root))
            val vm = phone.screen()
            vm.onEvent(RestoreEvent.ChooseGitHub)
            vm.onEvent(RestoreEvent.GitHubEntered("o/r", "expired"))
            vm.await { it == RestorePhase.Failed(FailReason.GITHUB_TOKEN) }
            assertThat(phone.settings.current().dataRepo).isNull() // nothing saved for a refused token
            state = vm.state.value
            // The folder path is still there and works.
            vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://k")))
            vm.await { it is RestorePhase.Found }
            vm.onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
            vm.awaitExit()
            assertThat(snapshotOf(t.db)).isEqualTo(oldSerializer().snapshot())
        }
        show(state)
        shown("GitHub didn't accept the access key")
        shown("Restore from backup", substring = false)
    }

    @Test
    fun `F02_M1 replace over local data - safety copy saved first, backup restored, safety copy listed`() {
        runTest {
            val root = tmp.newFolder("Kalil")
            BackupSeed.seed(oldPhone.db)
            oldPhoneBacksUp(root)
            // This phone already has its own data (e.g. Auto Backup brought some back).
            logMeal("Local toast", kcal = 310.0)
            weights.logToday(95.5)
            val local = snapshotOf(t.db)
            val phone = Phone(backgroundScope, mapOf("content://k" to root))
            val vm = phone.screen()
            withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { vm.state.first { it.hasLocalData } } }
            vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://k")))
            vm.await { it is RestorePhase.Found }
            vm.onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
            vm.awaitExit()
            assertThat(snapshotOf(t.db)).isEqualTo(oldSerializer().snapshot())
            val safety = File(ctx.filesDir, RestoreService.SAFETY_DIR).listFiles()!!.toList()
            assertThat(safety.map { it.name }.single()).matches("kalil-before-restore-\\d{8}-\\d{6}\\.json")
            // The safety copy is a complete, restorable backup of what was here before.
            TestDb().apply {
                val s = BackupSerializer(db, clock, "t", "t")
                s.restore(s.parse(safety.single().readText()), RestoreMode.REPLACE)
                assertThat(s.snapshot()).isEqualTo(local)
                close()
            }
        }
    }

    @Test
    fun `J18 F02_M1 replace on a used phone - backup back, journal empty, Changes says why, What moved once`() {
        runTest {
            val root = tmp.newFolder("Kalil")
            BackupSeed.seed(oldPhone.db)
            oldPhoneBacksUp(root)
            logMeal("Local toast", kcal = 310.0) // journaled on this phone
            assertThat(t.db.journalGroups()).isNotEmpty()
            val local = DeviceLocalStore(tmp.newFolder())
            val vm = Phone(backgroundScope, mapOf("content://k" to root), local).screen()
            withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { vm.state.first { it.hasLocalData } } }
            vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://k")))
            vm.await { it is RestorePhase.Found }
            vm.onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
            vm.awaitExit()
            assertThat(snapshotOf(t.db)).isEqualTo(oldSerializer().snapshot())
            assertThat(t.db.journalGroups()).isEmpty()
            // Changes: no rows from before, and one line saying the restore is why.
            val store = ViewModelStore()
            try {
                val changes = ChangeWriter(t.db, t.dayClock, WriteClock.forDatabase(t.dayClock, t.db))
                val sheet = ViewModelProvider.create(
                    store,
                    viewModelFactory {
                        initializer { ChangesViewModel(ChangeJournalRepository(t.db, changes), t.dayClock, local) }
                    },
                )[ChangesViewModel::class]
                compose.setContent {
                    KalilTheme {
                        val ui by sheet.state.collectAsState()
                        ui?.let { ChangesContent(it, sheet, onOpenRecentlyDeleted = {}) }
                    }
                }
                compose.waitUntil(WAIT_MS) {
                    compose.onAllNodesWithText(
                        ctx.getString(R.string.changes_after_restore),
                    ).fetchSemanticsNodes().isNotEmpty()
                }
                assertThat(sheet.state.value!!.rows).isEmpty()
            } finally {
                store.clear()
            }
            // „מה זז“ shows once for the restored (older, unjournaled) data, never after Got it.
            val moved = WhatMovedSource(t.db, local, t.dayClock)
            assertThat(moved.shouldShow()).isTrue()
            moved.done()
            assertThat(WhatMovedSource(t.db, local, t.dayClock).shouldShow()).isFalse()
        }
    }

    @Test
    fun `F02_M2 merge - newer local edit beats an older backup edit, a tombstone beats an older edit`() = runTest {
        val base = 1_000_000L
        val oldItem =
            FoodItemEntity("i1", base, base, null, "e1", "Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

        fun entry(id: String, updated: Long, deleted: Long? = null) =
            FoodEntryEntity(id, base, updated, deleted, base, 420, "2026-11-06", MealSlot.LUNCH, FoodSource.MANUAL)
        // Backup (old phone): e1 edited at +10 (older), e2 deleted at +30, e3 live at +10.
        oldPhone.db.foodEntryDao().upsertAll(listOf(entry("e1", base + 10), entry("e2", base + 30, base + 30)))
        oldPhone.db.foodEntryDao().upsert(entry("e3", base + 10))
        oldPhone.db.foodItemDao().upsert(oldItem.copy(updatedAt = base + 10, kcal = 300.0))
        val parsed = oldSerializer().run { parse(export()) }
        // This phone: e1 + its item edited later (+20), e2 edited at +20 (older than the deletion),
        // e3 deleted locally at +20 (newer than the backup's live copy).
        t.db.foodEntryDao().upsertAll(listOf(entry("e1", base + 20), entry("e2", base + 20)))
        t.db.foodEntryDao().upsert(entry("e3", base + 20, base + 20))
        t.db.foodItemDao().upsert(oldItem.copy(updatedAt = base + 20, kcal = 280.0))

        Phone(backgroundScope).restore.restore(parsed, RestoreMode.MERGE)

        val entries = t.db.foodEntryDao().all().associateBy { it.id }
        assertThat(entries.getValue("e1").updatedAt).isEqualTo(base + 20) // newer local edit wins
        assertThat(t.db.foodItemDao().forEntry("e1").single().kcal).isEqualTo(280.0)
        assertThat(entries.getValue("e2").deletedAt).isEqualTo(base + 30) // backup tombstone beats older edit
        assertThat(entries.getValue("e3").deletedAt).isEqualTo(base + 20) // local tombstone not resurrected
    }

    @Test
    fun `F02_E2 backup with 10,000 entries - scan and restore in under 10 s`() = runTest {
        val root = tmp.newFolder("Big")
        val base = 1_762_000_000_000L
        val entries = (0 until BIG).map { i ->
            val day = java.time.LocalDate.of(2026, 1, 1).plusDays((i / PER_DAY).toLong()).toString()
            FoodEntryEntity("e$i", base + i, base + i, null, base + i, 420, day, MealSlot.SNACK, FoodSource.MANUAL)
        }
        oldPhone.db.foodEntryDao().upsertAll(entries)
        oldPhone.db.foodItemDao().upsertAll(
            entries.map { e ->
                FoodItemEntity(
                    "i-${e.id}",
                    e.createdAt,
                    e.updatedAt,
                    null,
                    e.id,
                    "Apple",
                    150.0,
                    78.0,
                    0.4,
                    21.0,
                    0.3,
                    ItemOrigin.MANUAL,
                )
            },
        )
        oldPhoneBacksUp(root)
        val phone = Phone(backgroundScope, mapOf("content://big" to root))

        val started = System.nanoTime()
        val found = phone.restore.scanFolder("content://big") as app.kalil.backup.ScanResult.Found
        phone.restore.restore(found.backup, RestoreMode.REPLACE, fromFolderUri = "content://big")
        val seconds = (System.nanoTime() - started) / 1e9

        assertThat(found.meals).isEqualTo(BIG)
        assertThat(t.db.foodEntryDao().all()).hasSize(BIG)
        assertThat(t.db.foodItemDao().all()).hasSize(BIG)
        assertThat(seconds).isLessThan(MAX_RESTORE_SECONDS)
    }

    @Test
    fun `F02_I1 restore killed midway - transaction rolled back, database unchanged, retry works`() {
        lateinit var state: RestoreUiState
        runTest {
            val root = tmp.newFolder("Kalil")
            BackupSeed.seed(oldPhone.db)
            oldPhoneBacksUp(root)
            logMeal("Local toast", kcal = 310.0)
            val before = snapshotOf(t.db)
            val phone = Phone(backgroundScope, mapOf("content://k" to root))
            val vm = phone.screen()
            vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://k")))
            vm.await { it is RestorePhase.Found }
            // The "process dies" while the weight rows are written — after every table was cleared
            // and the food rows were already inserted, inside the same transaction.
            val sql = t.db.openHelper.writableDatabase
            sql.execSQL(
                "CREATE TRIGGER qa_killed BEFORE INSERT ON weight_entry BEGIN SELECT RAISE(ABORT, 'killed'); END",
            )
            vm.onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
            vm.await { it == RestorePhase.Failed(FailReason.DATABASE) }
            state = vm.state.value
            assertThat(snapshotOf(t.db)).isEqualTo(before)
            assertThat(phone.settings.current().onboardingDone).isFalse()

            sql.execSQL("DROP TRIGGER qa_killed") // the next launch: same backup, retry
            vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://k")))
            vm.await { it is RestorePhase.Found }
            vm.onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
            vm.awaitExit()
            assertThat(snapshotOf(t.db)).isEqualTo(oldSerializer().snapshot())
        }
        show(state)
        shown("Couldn't restore — nothing was changed.")
    }

    @Test
    fun `after a restore the reminders step re-arms the restored reminders (F02-R1, part)`() = runTest {
        val root = tmp.newFolder("Kalil")
        BackupSeed.seed(oldPhone.db) // profile language HE, water reminder on
        oldPhoneBacksUp(root)
        val phone = Phone(backgroundScope, mapOf("content://k" to root))
        val vm = phone.screen()
        vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://k")))
        vm.await { it is RestorePhase.Found }
        vm.onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
        assertThat(vm.awaitExit()).isEqualTo(app.kalil.ui.onboarding.RestoreExit.DONE)
        // DONE → onboarding's reminders step, whose Continue re-arms every reminder.
        val reminders = app.kalil.notify.ReminderScheduler(
            ctx,
            t.db,
            app.kalil.notify.ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        )
        app.kalil.ui.onboarding.RemindersStepViewModel(phone.settings, reminders).finish()
        assertThat(FakeAlarms.keys().keys).contains("WATER")
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val BIG = 10_000
        const val PER_DAY = 8
        const val MAX_RESTORE_SECONDS = 10.0
    }

    @Test
    fun `F02_R1 F02_U2 after restore - reminders rescheduled, language applied, keys asked again, tips on`() = runTest {
        val root = tmp.newFolder("Kalil")
        BackupSeed.seed(oldPhone.db) // profile language HE, water reminder on
        oldPhoneBacksUp(root)
        val phone = Phone(backgroundScope, mapOf("content://k" to root))
        phone.settings.setDataRepo("owner/kalil-data") // as a backup with the Claude repo brings it back
        val vm = phone.screen()
        vm.onEvent(RestoreEvent.FolderPicked(Uri.parse("content://k")))
        vm.await { it is RestorePhase.Found }
        vm.onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
        assertThat(vm.awaitExit()).isEqualTo(app.kalil.ui.onboarding.RestoreExit.DONE)
        // DONE → onboarding's reminders step, whose Continue re-arms every reminder.
        val reminders = app.kalil.notify.ReminderScheduler(
            ctx,
            t.db,
            app.kalil.notify.ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        )
        app.kalil.ui.onboarding.RemindersStepViewModel(phone.settings, reminders).finish()
        assertThat(FakeAlarms.keys().keys).contains("WATER")
        // The restored profile is Hebrew → the app switches to Hebrew.
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertThat(app.kalil.i18n.AppLanguage.lastApplied).isEqualTo(app.kalil.i18n.AppLanguage.HEBREW)
        // Keys never travel in backups → Today asks to add them again.
        assertThat(phone.settings.current().keysPrompt).isTrue()
        // 003 U-O-21 (F02_U2): no Day setup on this path — the first-Today tips still come.
        assertThat(phone.settings.current().coachMark).isEqualTo(0)
    }
}
