package app.kalil.backup

import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.ui.eventually
import app.kalil.ui.settings.BackupSettingsSection
import app.kalil.ui.settings.BackupSettingsViewModel
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean

/**
 * T462 (DR-08, Goldfish 2026-11-11 #8) regression-first: Settings › Backups › Restore from folder lists every backup
 * in the folder — every app's latest, daily/, kalil-previous-* and the restore-safety copies — newest exportedAt first
 * and pre-selected; a newer-format file shows, disabled. On 1.4.0 it went straight to the newest latest file.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T462RestoreListTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val phone = TestDb()
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After fun close() {
        scope.cancel()
        phone.close()
    }

    private val root by lazy { tmp.newFolder("Kalil") }

    /** A backup by [appId] exported at [at] (its own data: one extra glass of water), written to [path]. */
    private fun backup(path: String, appId: String, at: String) {
        val t = TestDb(Instant.parse(at))
        val json = runBlocking {
            BackupSeed.seed(t.db)
            t.db.waterEntryDao().upsert(
                app.kalil.data.entity.WaterEntryEntity("w-$path", 1, 1, null, 1, 0, "2026-11-08", 250),
            )
            BackupSerializer(t.db, t.clock, "1.4.0", "d", appId = appId).export()
        }
        File(root, path).apply { parentFile?.mkdirs() }.writeText(json)
        t.close()
    }

    /** A file from a newer Kalil (format 99): listed, never restorable here. */
    private fun newer(path: String, at: String) = File(root, path).writeText(
        """{"app":"kalil","formatVersion":99,"schemaVersion":9,"appVersion":"9.0.0","exportedAt":"$at",""" +
            """"appId":"app.kalil.beta","checksum":"x","data":{}}""",
    )

    private fun folder() {
        newer("kalil-app.kalil.future-latest.json", "2026-11-09T13:00:00+07:00")
        backup("kalil-app.kalil.beta-latest.json", "app.kalil.beta", "2026-11-08T06:00:00Z")
        backup("daily/kalil-app.kalil.beta-2026-11-07.json", "app.kalil.beta", "2026-11-07T06:00:00Z")
        backup("kalil-app.kalil.dev-latest.json", "app.kalil.dev", "2026-11-06T06:00:00Z")
        backup("kalil-previous-app.kalil.beta-20261105-130000.json", "app.kalil.beta", "2026-11-05T06:00:00Z")
        backup("restore-safety/kalil-before-restore-20261104-130000.json", "app.kalil.dev", "2026-11-04T06:00:00Z")
    }

    private val settings by lazy {
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") })
    }

    /** V1-05: a file the folder can't read (a provider error on one document) — every read of it throws. */
    private var unreadable: String? = null

    /** R3-02: how the service reads this phone's safety copies (null = the real read). */
    private var phoneRead: ((File) -> ByteArray)? = null

    /** R2-01: runs before every safety-copy listing (a latch makes it slow). */
    private var safetyGate: (suspend () -> Unit)? = null

    private val factory = BackupFolderFactory {
        val real = FileBackupFolder(root)
        object : BackupFolder by real {
            override fun read(path: String): ByteArray? =
                if (path == unreadable) throw java.io.IOException("provider error") else real.read(path)
        }
    }
    private val service by lazy {
        BackupService(ctx, phone.db, phone.clock, phone.dayClock, settings, testLocal(), DataMutex(), factory)
    }

    private fun viewModel(): BackupSettingsViewModel {
        val restore = RestoreService(phone.db, service, settings, factory, phone.clock)
        phoneRead?.let { restore.readSafetyCopy = it }
        safetyGate?.let { restore.beforeSafetyList = it }
        return BackupSettingsViewModel(
            ctx,
            settings,
            service,
            restore,
            phone.dayClock,
            app.kalil.med.testModuleState(ctx, phone),
            phone.db,
        )
    }

    private val row = SemanticsMatcher("a restore row") {
        it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(ROW) == true
    }

    private fun rows(): List<String> = compose.onAllNodes(row, useUnmergedTree = true).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.TestTag].removePrefix(ROW) }

    private fun pickFolder(
        vm: BackupSettingsViewModel,
        title: String = "Choose a backup",
        confirm: String = "Import this backup?",
    ) {
        compose.setContent { KalilTheme { BackupSettingsSection({ said += it }, vm) } }
        vm.restoreFolderPicked(Uri.parse("content://kalil"))
        compose.eventually {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText(confirm).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** What the snackbar said (busy ends after it). */
    private val said = mutableListOf<String>()

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    private fun waitFor(text: String) = compose.eventually {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun restoredWater(): List<String> = runBlocking {
        phone.db.waterEntryDao().all().map { it.id }.filter { it.startsWith("w-") }
    }

    @Test
    fun `T462 Restore from folder lists every backup, newest first, the newest restorable one pre-selected`() {
        folder()
        val vm = viewModel()
        pickFolder(vm)
        compose.onNodeWithText("Choose a backup").assertExists()
        assertThat(rows()).containsExactly(
            "kalil-app.kalil.future-latest.json",
            "kalil-app.kalil.beta-latest.json",
            "daily/kalil-app.kalil.beta-2026-11-07.json",
            "kalil-app.kalil.dev-latest.json",
            "kalil-previous-app.kalil.beta-20261105-130000.json",
            "restore-safety/kalil-before-restore-20261104-130000.json",
        ).inOrder()
        compose.onNodeWithTag(ROW + "kalil-app.kalil.beta-latest.json").assertIsSelected()
        compose.onNodeWithTag(ROW + "kalil-app.kalil.future-latest.json").assertIsNotEnabled().assertIsNotSelected()
        runBlocking { assertThat(phone.db.foodEntryDao().all()).isEmpty() } // listing never restores anything
    }

    @Test
    fun `T462 choosing another backup goes through the usual confirm and restores exactly that one`() {
        folder()
        val vm = viewModel()
        pickFolder(vm)
        compose.onNodeWithTag(ROW + "daily/kalil-app.kalil.beta-2026-11-07.json").performScrollTo().performClick()
        until { compose.onNodeWithTag(ROW + "daily/kalil-app.kalil.beta-2026-11-07.json").assertIsSelected() }
        compose.onNodeWithTag(ROW + "kalil-app.kalil.beta-latest.json").assertIsNotSelected()
        compose.onNodeWithTag(ROW + "kalil-app.kalil.future-latest.json").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(ROW + "daily/kalil-app.kalil.beta-2026-11-07.json").assertIsSelected() // newer: no pick
        compose.onNodeWithText("Continue").performClick()
        waitFor("Import this backup?")
        compose.onNodeWithText("Combine both (recommended)").performClick()
        compose.eventually { said.isNotEmpty() } // the whole restore ran
        assertThat(said).containsExactly("Import complete")
        assertThat(restoredWater()).containsExactly("w-daily/kalil-app.kalil.beta-2026-11-07.json")
    }

    @Test
    fun `T462 D-56 - restoring another app's backup adopts nothing, so this app's own file is never overwritten`() {
        folder()
        val own = File(root, "kalil-app.kalil.dev-latest.json").readText()
        val vm = viewModel()
        pickFolder(vm) // beta's latest is pre-selected: not this app's own file F
        compose.onNodeWithText("Continue").performClick()
        waitFor("Import this backup?")
        compose.onNodeWithText("Combine both (recommended)").performClick()
        compose.eventually { said.isNotEmpty() } // the whole restore ran
        assertThat(said).containsExactly("Import complete")
        assertThat(runBlocking { service.backUpToFolder(ownerConfirmed = true) })
            .isEqualTo(BackupOutcome.Failed(BackupErrorCode.FOLDER_HAS_DATA)) // G3 asks first
        assertThat(File(root, "kalil-app.kalil.dev-latest.json").readText()).isEqualTo(own)
    }

    @Test
    fun `T462 D-56 - restoring this app's own file adopts it, so the next backup may write`() {
        folder()
        val vm = viewModel()
        pickFolder(vm)
        compose.onNodeWithTag(ROW + "kalil-app.kalil.dev-latest.json").performScrollTo().performClick()
        until { compose.onNodeWithTag(ROW + "kalil-app.kalil.dev-latest.json").assertIsSelected() }
        compose.onNodeWithText("Continue").performClick()
        waitFor("Import this backup?")
        compose.onNodeWithText("Only the backup", substring = true).performClick()
        compose.eventually { said.isNotEmpty() } // the whole restore ran
        assertThat(said).containsExactly("Import complete")
        assertThat(restoredWater()).containsExactly("w-kalil-app.kalil.dev-latest.json")
        assertThat(runBlocking { service.backUpToFolder(ownerConfirmed = true) })
            .isInstanceOf(BackupOutcome.Written::class.java)
    }

    @Test
    fun `T462 Cancel closes the list and restores nothing`() {
        folder()
        val vm = viewModel()
        pickFolder(vm)
        compose.onNodeWithText("Cancel").performClick()
        compose.eventually { compose.onAllNodesWithText("Choose a backup").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Import this backup?").assertDoesNotExist()
        assertThat(restoredWater()).isEmpty()
    }

    @Test
    fun `T462 a folder with only a newer-format backup says update Kalil, no list`() {
        newer("kalil-app.kalil.future-latest.json", "2026-11-09T13:00:00+07:00")
        val vm = viewModel()
        compose.setContent { KalilTheme { BackupSettingsSection({ said += it }, vm) } }
        vm.restoreFolderPicked(Uri.parse("content://kalil"))
        compose.eventually { said.isNotEmpty() }
        assertThat(said).containsExactly(ctx.getString(app.kalil.R.string.onb_newer_format))
        assertThat(vm.state.value.restoreList).isNull()
        compose.onNodeWithText("Choose a backup").assertDoesNotExist()
    }

    @Test
    fun `T462 TalkBack - each row is one radio button that says app, date and records`() {
        folder()
        pickFolder(viewModel())
        compose.onNodeWithTag(ROW + "kalil-app.kalil.beta-latest.json")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assert(hasText("Kalil (beta)"))
            .assert(hasText("records.", substring = true))
        compose.onNodeWithTag(ROW + "kalil-app.kalil.dev-latest.json").assert(hasText("Kalil (alpha) · this app"))
        compose.onNodeWithTag(ROW + "kalil-app.kalil.future-latest.json")
            .assert(hasText("Made by a newer Kalil — update Kalil to restore it"))
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `T462 Hebrew RTL at 200 percent - בחר גיבוי, every row reachable, the newest pre-selected`() {
        folder()
        val vm = viewModel()
        pickFolder(vm, title = "בחר גיבוי", confirm = "לייבא את הגיבוי?")
        compose.onNodeWithText("בחר גיבוי").assertExists()
        // V1-07: "the newest one you can restore" — the newest file may be newer-format (disabled) or a safety copy.
        compose.onNodeWithText("כל הגיבויים בתיקייה, החדש ביותר ראשון. הגיבוי הרגיל החדש ביותר שאפשר לשחזר כבר מסומן.")
            .assertExists()
        compose.onNodeWithTag(ROW + "kalil-app.kalil.beta-latest.json").assert(hasText("גיבוי רגיל"))
        compose.onNodeWithTag(ROW + "kalil-app.kalil.beta-latest.json").assertIsSelected().assert(hasText("קליל (בטא)"))
        compose.onNodeWithTag(ROW + "restore-safety/kalil-before-restore-20261104-130000.json")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("המשך").assertIsDisplayed()
    }

    @Test
    fun `V1-05 one unreadable file is skipped - every other backup is still listed`() {
        folder()
        unreadable = "daily/kalil-app.kalil.beta-2026-11-07.json"
        val vm = viewModel()
        pickFolder(vm)
        compose.onNodeWithText("Choose a backup").assertExists()
        assertThat(rows()).containsExactly(
            "kalil-app.kalil.future-latest.json",
            "kalil-app.kalil.beta-latest.json",
            "kalil-app.kalil.dev-latest.json",
            "kalil-previous-app.kalil.beta-20261105-130000.json",
            "restore-safety/kalil-before-restore-20261104-130000.json",
        ).inOrder()
        assertThat(said).isEmpty()
    }

    @Test
    fun `V2-06 R3-02 an unreadable safety copy on the phone is skipped - the readable one and the folder listed`() {
        folder()
        val safety = File(ctx.filesDir, RestoreService.SAFETY_DIR).apply { mkdirs() }
        backup("phone-copy.json", "app.kalil.dev", "2026-11-03T06:00:00Z")
        File(root, "phone-copy.json").copyTo(File(safety, "kalil-before-restore-20261103-130000.json"))
        File(root, "phone-copy.json").delete()
        // R3-02: a regular, valid file every read of fails (EIO), through a portable seam — on any OS, never skipped.
        // The V1-05 phone path read it outside a try.
        val broken = File(safety, "kalil-before-restore-20261102-130000.json")
        File(safety, "kalil-before-restore-20261103-130000.json").copyTo(broken)
        phoneRead = { f -> if (f.name == broken.name) throw java.io.IOException("EIO") else f.readBytes() }
        val vm = viewModel()
        pickFolder(vm)
        compose.onNodeWithText("Choose a backup").assertExists()
        assertThat(rows()).contains(RestoreService.PHONE + "kalil-before-restore-20261103-130000.json")
        assertThat(rows()).doesNotContain(RestoreService.PHONE + "kalil-before-restore-20261102-130000.json")
        assertThat(rows()).contains("kalil-app.kalil.beta-latest.json")
        assertThat(said).isEmpty()
    }

    @Test
    fun `V1-06 a newer safety copy is listed with its kind but the newest regular backup is pre-selected`() {
        folder()
        // Replace made a safety copy of what was on the phone just now: the newest file, but not a backup to restore.
        backup("restore-safety/kalil-before-restore-20261109-120000.json", "app.kalil.dev", "2026-11-09T12:00:00Z")
        val vm = viewModel()
        pickFolder(vm)
        assertThat(rows().take(2)).containsExactly(
            "restore-safety/kalil-before-restore-20261109-120000.json",
            "kalil-app.kalil.future-latest.json",
        ).inOrder()
        compose.onNodeWithTag(ROW + "kalil-app.kalil.beta-latest.json").assertIsSelected()
        compose.onNodeWithTag(ROW + "restore-safety/kalil-before-restore-20261109-120000.json").assertIsNotSelected()
            .assert(hasText("Safety copy", substring = true))
        compose.onNodeWithTag(ROW + "kalil-previous-app.kalil.beta-20261105-130000.json")
            .assert(hasText("Earlier copy", substring = true))
        compose.onNodeWithTag(ROW + "kalil-app.kalil.beta-latest.json").assert(hasText("Regular backup"))
        compose.onNodeWithTag(ROW + "daily/kalil-app.kalil.beta-2026-11-07.json").assert(hasText("Regular backup"))
    }

    @Test
    fun `R2-01 a slow safety-copy list never writes back a stale state - one Import complete and busy ends`() {
        folder()
        val latch = CompletableDeferred<Unit>()
        val armed = AtomicBoolean(false)
        val gated = AtomicBoolean(false)
        val safety = File(ctx.filesDir, RestoreService.SAFETY_DIR)
        safetyGate = {
            if (armed.get() && gated.compareAndSet(false, true)) { // the refresh after the restore: slow
                safety.mkdirs()
                File(safety, "kalil-before-restore-20261112-120000.json").writeText("{}")
                latch.await()
            }
        }
        val vm = viewModel()
        pickFolder(vm)
        compose.onNodeWithText("Continue").performClick()
        waitFor("Import this backup?")
        armed.set(true)
        compose.onNodeWithText("Combine both (recommended)").performClick()
        compose.eventually { said.isNotEmpty() && !vm.state.value.busy && gated.get() }
        latch.complete(Unit) // the slow list returns after the snackbar was shown and busy ended
        compose.eventually { vm.state.value.safetyCopies.isNotEmpty() }
        compose.waitForIdle()
        assertThat(said).containsExactly("Import complete")
        assertThat(vm.state.value.busy).isFalse()
        safety.deleteRecursively()
    }

    /** R3-06: the first safety-copy listing (at init) waits on [first]; the next one on [second]. */
    private fun twoSlowLists(
        first: CompletableDeferred<Unit>,
        second: CompletableDeferred<Unit>,
        cancelled: AtomicBoolean,
    ) =
        java.util.concurrent.atomic.AtomicInteger().also { calls ->
            safetyGate = {
                when (calls.getAndIncrement()) {
                    0 -> try {
                        first.await()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        cancelled.set(true)
                        throw e
                    }
                    1 -> second.await()
                }
            }
        }

    @Test
    fun `R3-06 a newer safety-copy refresh cancels the older one - never an out-of-order list`() {
        val first = CompletableDeferred<Unit>()
        val second = CompletableDeferred<Unit>()
        val cancelled = AtomicBoolean(false)
        val calls = twoSlowLists(first, second, cancelled)
        val vm = viewModel()
        compose.setContent { KalilTheme { BackupSettingsSection({ said += it }, vm) } }
        compose.eventually { calls.get() == 1 } // the refresh at init waits
        vm.deleteSafetyCopy("kalil-before-restore-20261112-120000.json") // a second refresh
        compose.eventually { calls.get() == 2 }
        // BUG-204: the cancel reaches the older list on Dispatchers.IO, which waitForIdle does not wait for; the newer
        // one is still held, so the older refresh is cancelled before the newer can land (conflated).
        compose.eventually { cancelled.get() }
        assertThat(cancelled.get()).isTrue()
        second.complete(Unit)
        compose.eventually { !vm.state.value.busy }
        first.complete(Unit)
    }

    @Test
    fun `R3-06 busy lasts until the last of two overlapping jobs ends`() {
        val first = CompletableDeferred<Unit>()
        val second = CompletableDeferred<Unit>()
        val calls = twoSlowLists(first, second, AtomicBoolean(false))
        val vm = viewModel()
        compose.setContent { KalilTheme { BackupSettingsSection({ said += it }, vm) } }
        compose.eventually { calls.get() == 1 }
        vm.deleteSafetyCopy("kalil-before-restore-20261112-120000.json") // busy until its refresh returns
        compose.eventually { calls.get() == 2 && vm.state.value.busy }
        vm.checkBackup() // a second job, done at once (no folder chosen)
        compose.eventually { said.isNotEmpty() }
        compose.waitForIdle()
        assertThat(vm.state.value.busy).isTrue() // the delete still runs
        second.complete(Unit)
        compose.eventually { !vm.state.value.busy }
        first.complete(Unit)
    }

    private companion object {
        const val ROW = "restore_row:"
    }
}
