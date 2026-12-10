package app.kalil.med

import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupData
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupSerializer
import app.kalil.backup.RestoreMode
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.data.TestDb
import app.kalil.notify.AlarmCoordinator
import app.kalil.ui.settings.BackupMessage
import app.kalil.ui.settings.restoredMessage
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 009 T562 (FR-RX01, RX04…RX06, RX08, RX51; A-5, A-8, A-13): the switch's data side — off by default, off → on
 * restores every row, delete scrubs, restores into an off phone keep the data hidden. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class F46ModuleStateTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val t = TestDb()
    private val repo = MedicationRepository(t.db, t.dayClock)
    private val module = ModuleState(ctx, t.db, repo) { AlarmCoordinator.local(ctx, t.db, t.dayClock) }
    private val nm = ctx.getSystemService(NotificationManager::class.java)

    @After fun close() = t.close()

    private fun serializer(d: TestDb) = BackupSerializer(d.db, d.clock, appVersion = "1.8.0", deviceId = "device-9")

    private suspend fun addMed(name: String = "Example pill") = repo.saveMedication(
        MedDraft(name, MedForm.PILL, MedSchedule.DAILY, null, 8 * 60, "as prescribed"),
    ) as MedSave.Saved

    private suspend fun liveRows() = with(t.db) {
        listOf(
            medicationDao().live().size,
            medDoseDao().live().size,
            medSideEffectDao().since("2000-01-01").size,
            medTaskDao().live().size,
        )
    }

    @Test
    fun `F46_B1 a fresh install is off and every entry point is hidden (SC-RX1)`() = runTest {
        assertThat(module.isOn()).isFalse()
        assertThat(t.db.medSettingsDao().all()).isEmpty()
        assertThat(nm.getNotificationChannel(ModuleState.CHANNEL)).isNull()
    }

    /**
     * D9-01: the gate is the one rule the screens ask — every [ModuleEntry] is asked through `ModuleGate.visible`
     * in the app code (a new entry nobody asks fails here), and the What's new module line follows it. The rendered
     * checks: F49ProteinLowIntakeTest D9-01 (Today), F46ModuleSwitchTest (hub), F47DoseReminderTest F46_B1.
     */
    @Test
    fun `D9-01 every entry point asks the gate in the app code, the What's new line follows it`() = runTest {
        val code = java.io.File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }
            .joinToString("\n") { it.readText() }
        ModuleEntry.entries.forEach { e ->
            assertThat(code).contains("ModuleGate.visible(ModuleEntry.${e.name}")
        }
        val off = ModuleGate.visible(ModuleEntry.WHATS_NEW_LINE, module.isOn())
        assertThat(app.kalil.core.release.WhatsNew.items(listOf("general"), listOf("module"), off))
            .containsExactly("general")
    }

    @Test
    fun `F46_B1 a 1_7 upgrade with data stays off (the v4 rows arrive without a module row)`() = runTest {
        BackupSeed.seed(t.db)
        assertThat(module.isOn()).isFalse()
    }

    @Test
    fun `F46_G1 on creates the channel (A-5) - off keeps every row and deletes the channel - on again shows all`() =
        runTest {
            module.setEnabled(true)
            assertThat(module.isOn()).isTrue()
            assertThat(nm.getNotificationChannel(ModuleState.CHANNEL)).isNotNull()
            assertThat(nm.getNotificationChannel(ModuleState.CHANNEL).lockscreenVisibility)
                .isEqualTo(android.app.Notification.VISIBILITY_PRIVATE)
            val med = addMed()
            repo.answer(med.id, LocalDate.parse("2026-11-07"), null, DoseStatus.TAKEN)
            repo.logSymptom(Symptom.NAUSEA, Severity.MILD)
            repo.saveTask(repo.newTask(app.kalil.core.med.MedTaskKind.BLOOD_TEST))
            val before = liveRows()

            val undo = module.setEnabled(false)
            assertThat(module.isOn()).isFalse()
            assertThat(nm.getNotificationChannel(ModuleState.CHANNEL)).isNull()
            assertThat(liveRows()).isEqualTo(before) // FR-RX04: off never deletes

            module.undo(undo) // the snackbar's Undo
            assertThat(module.isOn()).isTrue()
            assertThat(nm.getNotificationChannel(ModuleState.CHANNEL)).isNotNull()
            assertThat(liveRows()).isEqualTo(before)
            assertThat(liveRows()).isEqualTo(listOf(1, 1, 1, 1))
        }

    @Test
    fun `F46_B2 delete - scrubbed tombstones, module off, a FULL export carries no fixture word (A-8)`() = runTest {
        module.setEnabled(true)
        repo.markIntroSeen()
        val med = addMed("Zelbrimor")
        repo.answer(med.id, LocalDate.parse("2026-11-07"), null, DoseStatus.TAKEN)
        repo.logSymptom(Symptom.OTHER, Severity.MILD, note = "notemarker")
        val task = repo.newTask(app.kalil.core.med.MedTaskKind.OTHER).copy(title = "taskmarker")
        repo.saveTask(task)
        java.io.File(SummaryFiles.dir(ctx), "s.pdf").apply { parentFile?.mkdirs() }.writeText("x")

        module.deleteAll()
        assertThat(module.isOn()).isFalse()
        assertThat(liveRows()).isEqualTo(listOf(0, 0, 0, 0))
        assertThat(t.db.medicationDao().all().single().name).isEmpty()
        assertThat(t.db.medSettingsDao().all().single().deletedAt).isNotNull()
        assertThat(SummaryFiles.dir(ctx).exists()).isFalse()
        assertThat(MedNames.current).isEmpty()
        val full = serializer(t).export(serializer(t).snapshot())
        listOf("Zelbrimor", "as prescribed", "notemarker", "taskmarker").forEach { assertThat(full).doesNotContain(it) }

        // On again after a delete: a fresh start with the intro again, nothing old shows.
        module.setEnabled(true)
        assertThat(repo.settings()!!.introSeenAt).isNull()
        assertThat(repo.medications()).isEmpty()
    }

    @Test
    fun `F46_M2 a Merge with module rows into an off phone keeps them hidden and says so (FR-RX51)`() = runTest {
        val other = TestDb()
        try {
            BackupSeed.seedV4(other.db)
            // The file's module was turned off before the backup: rows present, enabled = false.
            other.db.medSettingsDao().upsert(other.db.medSettingsDao().get()!!.copy(enabled = false, updatedAt = 99))
            val parsed = serializer(t).parse(serializer(other).export(serializer(other).snapshot()))
            serializer(t).restore(parsed, RestoreMode.MERGE)
            assertThat(module.isOn()).isFalse()
            assertThat(repo.medications()).isNotEmpty()
            assertThat(restoredMessage(parsed.data.liveModuleRows, module.isOn()))
                .isEqualTo(BackupMessage.IMPORTED_MODULE_HIDDEN)
            assertThat(restoredMessage(0, false)).isEqualTo(BackupMessage.IMPORTED)
            assertThat(restoredMessage(parsed.data.liveModuleRows, true)).isEqualTo(BackupMessage.IMPORTED)
        } finally {
            other.close()
        }
    }

    @Test
    fun `F46_R4 reinstall plus a folder restore (Replace) brings the module back on with its data`() = runTest {
        val old = TestDb()
        try {
            BackupSeed.seed(old.db)
            BackupSeed.seedV4(old.db)
            val parsed = serializer(t).parse(serializer(old).export(serializer(old).snapshot()))
            serializer(t).restore(parsed, RestoreMode.REPLACE)
            assertThat(module.isOn()).isTrue()
            assertThat(repo.medications().map { it.id }).containsExactly("med1", "med2")
        } finally {
            old.close()
        }
    }

    @Test
    fun `F46_B3 A-13 the folder's module data merges back after a GitHub restore - module tables only`() = runTest {
        BackupSeed.seed(t.db)
        val foodBefore = t.db.foodEntryDao().all()
        val folder = TestDb()
        try {
            BackupSeed.seed(folder.db)
            BackupSeed.seedV4(folder.db)
            folder.db.foodEntryDao().all().forEach {
                // the folder's food differs; it must not arrive
                folder.db.foodEntryDao().upsert(it.copy(updatedAt = Long.MAX_VALUE / 2, deletedAt = 1))
            }
            val parsed = serializer(t).parse(serializer(folder).export(serializer(folder).snapshot()))
            assertThat(parsed.meta.carriesModule).isTrue()
            serializer(t).restore(parsed, RestoreMode.MERGE, onlyModule = true)
            assertThat(t.db.foodEntryDao().all()).isEqualTo(foodBefore)
            assertThat(module.isOn()).isTrue()
            assertThat(repo.medications()).hasSize(2)
        } finally {
            folder.close()
        }
    }

    @Test
    fun `A-5 a Replace restore with module rows on a phone that never touched the switch - channel and dose post`() =
        runTest {
            org.robolectric.Shadows.shadowOf(ctx as android.app.Application)
                .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
            assertThat(nm.getNotificationChannel(ModuleState.CHANNEL)).isNull()
            val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default)
            try {
                module.start(scope) // the app's start: the channel follows the stored state from now on
                val old = TestDb()
                try {
                    BackupSeed.seed(old.db)
                    BackupSeed.seedV4(old.db)
                    val parsed = serializer(t).parse(serializer(old).export(serializer(old).snapshot()))
                    serializer(t).restore(parsed, RestoreMode.REPLACE)
                } finally {
                    old.close()
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    kotlinx.coroutines.withTimeout(10_000) {
                        while (nm.getNotificationChannel(ModuleState.CHANNEL) == null) kotlinx.coroutines.delay(20)
                    }
                }
                val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
                app.kalil.notify.MedAlarmPlanner(ctx, t.db, t.dayClock, app.kalil.data.testLocal(), c)
                c.recompute()
                val due = app.kalil.qa.FakeAlarms.keys().getValue("MED_DOSE")
                val local = java.time.Instant.ofEpochMilli(due).atZone(t.dayClock.zone())
                assertThat(local.hour to local.minute).isEqualTo(18 to 0) // the restored weekly 18:00 dose
                t.advance(due - t.clock.millis())
                c.fireNow(app.kalil.core.notify.AlarmChannel.MED_DOSE)
                val posted = org.robolectric.Shadows.shadowOf(nm)
                    .getNotification(app.kalil.notify.MedAlarmPlanner.doseId(0))
                assertThat(posted).isNotNull()
                assertThat(posted.channelId).isEqualTo(ModuleState.CHANNEL)
            } finally {
                scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
            }
        }

    @Test
    fun `F46_G1 the in-memory names follow the medications (A-7)`() = runTest {
        module.setEnabled(true)
        addMed("Quandatix")
        assertThat(MedNames.current).contains("Quandatix")
        assertThat(BackupData.MODULE_KEYS).hasSize(6) // 016 A-9 (on purpose): + medHunger
    }
}
