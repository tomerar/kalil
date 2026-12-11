package app.kalil.med

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupData
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.core.claude.SnapLoopStats
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.data.TestDb
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedSideEffectEntity
import app.kalil.data.entity.MedTaskEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.diagnostics.CrashLog
import app.kalil.food.PhotoStore
import app.kalil.sync.DataRepoExporter
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 009 T561c (FR-RX52…RX54, A-6, A-7, SC-RX3): the medication module never reaches the kalil-data repo, a crash report
 * or the diagnostics report. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class F46PrivacyTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val repo = MedicationRepository(t.db, t.dayClock)
    private val local: DeviceLocalStore = testLocal()

    @After fun close() = t.close()

    private fun TestScope.exporter(): DataRepoExporter {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        return DataRepoExporter(
            t.db,
            FoodRepository(t.db, t.dayClock),
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, local) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
    }

    /** 5 medications, 50 doses, 30 side effects, 10 tasks — every free-text field holds an invented marker. */
    private suspend fun seedModule() {
        repo.setEnabled(true)
        NAMES.forEachIndexed { i, name ->
            val saved = repo.saveMedication(
                MedDraft(
                    name = name,
                    form = if (i % 2 == 0) MedForm.INJECTION else MedForm.PILL,
                    schedule = if (i == 0) MedSchedule.WEEKLY else MedSchedule.DAILY,
                    weekday = 4,
                    timeMin = 9 * 60,
                    doseText = "$DOSE $i",
                    instructions = "$INSTRUCTIONS $i",
                    leafletUrl = "https://example.org/leaflet-$i",
                ),
            )
            assertThat(saved).isInstanceOf(MedSave.Saved::class.java)
        }
        val meds = repo.medications()
        val base = LocalDate.parse("2026-09-01")
        repeat(50) { n ->
            val m = meds[n % meds.size]
            val day = base.plusDays(n.toLong()).toString()
            t.db.medDoseDao().upsert(
                MedDoseEntity(
                    "dose-${m.id}-$day",
                    1,
                    1,
                    null,
                    m.id,
                    day,
                    null,
                    1,
                    DoseStatus.TAKEN,
                    m.doseText,
                    note = "$NOTE $n",
                ),
            )
        }
        repeat(30) { n ->
            t.db.medSideEffectDao().upsert(
                MedSideEffectEntity(
                    "se-$n",
                    1,
                    1,
                    null,
                    base.plusDays(n.toLong()).toString(),
                    1,
                    Symptom.entries[n % Symptom.entries.size],
                    Severity.MILD,
                    "$NOTE se $n",
                ),
            )
        }
        repeat(10) { n ->
            t.db.medTaskDao().upsert(
                MedTaskEntity("task-$n", 1, 1, kind = MedTaskKind.OTHER, title = "$TASK $n", note = "$NOTE task $n"),
            )
        }
    }

    @Test
    fun `F46_G2 a database full of module rows - no module key or fixture word in any repo file`() = runTest {
        BackupSeed.seed(t.db)
        seedModule()
        assertThat(t.db.medDoseDao().all()).hasSize(50)
        val files = exporter().export(sinceMillis = null)
        assertThat(files.map { it.path }).containsAtLeast("profile.json", "state/now.json", DataRepoExporter.SNAPSHOT)
        files.forEach { f ->
            val text = String(f.bytes!!)
            (BackupData.MODULE_KEYS + MARKERS).forEach { word ->
                assertWithMessage("${f.path} contains $word").that(text.contains(word, ignoreCase = true)).isFalse()
            }
        }
        val snapshot = String(files.first { it.path == DataRepoExporter.SNAPSHOT }.bytes!!)
        assertThat(snapshot).contains("\"scope\":\"repo\"")
    }

    @Test
    fun `F46_G2 logging only a dose makes no new snapshot due`() = runTest {
        BackupSeed.seed(t.db)
        seedModule()
        val exporter = exporter()
        exporter.export(sinceMillis = null) // the first push (an export may write its own default rows)
        val cursor = exporter.writeStamp()
        local.advancePushCursor(local.pushCursor(), cursor, snapshot = true)
        assertThat(local.snapshotCursor()).isEqualTo(cursor)

        val med = repo.medications().first()
        val written = repo.answer(med.id, LocalDate.parse("2026-11-07"), null, DoseStatus.TAKEN)
        assertThat(written).isInstanceOf(DoseWrite.Written::class.java)
        assertThat(exporter.export(cursor).map { it.path }).doesNotContain(DataRepoExporter.SNAPSHOT)
        // A meal (a REPO write) still makes it due.
        t.db.waterEntryDao().upsert(
            app.kalil.data.entity.WaterEntryEntity(
                "w-after",
                cursor + 5,
                cursor + 5,
                null,
                cursor,
                420,
                "2026-11-07",
                250,
            ),
        )
        assertThat(exporter.export(cursor).map { it.path }).contains(DataRepoExporter.SNAPSHOT)
    }

    @Test
    fun `F46_E3 a crash report masks the names and dose texts he typed (A-7)`() = runTest {
        seedModule()
        assertThat(MedNames.current).contains(NAMES[0])
        val error = IllegalStateException("bad row ${NAMES[1]} with $DOSE 1")
        val text = CrashLog.report("main", error, "log: saving ${NAMES[2].uppercase()} done\n")
        NAMES.take(3).forEach { assertWithMessage(it).that(text.contains(it, ignoreCase = true)).isFalse() }
        assertThat(text).doesNotContain("$DOSE 1")
        assertThat(text).contains("Kalil crash report")
    }

    @Test
    fun `F97_I1 R7 a crash report also masks instructions, notes and task titles - and before the first Room read`() =
        runTest {
            val file = java.io.File(tmp.newFolder(), MedNames.FILE)
            try {
                MedNames.attach(file)
                repo.setEnabled(true)
                repo.saveMedication(
                    MedDraft(
                        "Brivomet",
                        MedForm.PILL,
                        MedSchedule.DAILY,
                        null,
                        480,
                        "as prescribed",
                        instructions = "after supper with juniper",
                    ),
                )
                repo.logSymptom(Symptom.OTHER, Severity.MILD, note = "tingly marker")
                repo.saveTask(repo.newTask(MedTaskKind.OTHER).copy(title = "Dr Exampleson", note = "room 12b"))
                val words = listOf("after supper with juniper", "tingly marker", "Dr Exampleson", "room 12b")

                fun report() = CrashLog.report("main", IllegalStateException(words.joinToString(" | ")), "")
                words.forEach { assertWithMessage(it).that(report()).doesNotContain(it) }
                // A new process: nothing read from Room yet — the saved list masks them.
                MedNames.forgetForTest()
                assertThat(MedNames.current).isEmpty()
                (words + "Brivomet").forEach { assertWithMessage("early $it").that(report()).doesNotContain(it) }
                MedNames.attach(file)
                assertThat(MedNames.current).containsAtLeastElementsIn(words)
                // Delete scrubs the saved list too.
                repo.deleteAll()
                assertThat(file.exists()).isFalse()
            } finally {
                MedNames.resetForTest()
            }
        }

    @Test
    fun `F46_E3 the diagnostics report has no module field`() = runTest {
        seedModule()
        val report = SnapLoopStats.report(emptyList(), t.clock.millis(), handoffWorked = true, handoffOn = true)
        (BackupData.MODULE_KEYS + MARKERS + listOf("medication", "dose")).forEach { word ->
            assertWithMessage(word).that(report.contains(word, ignoreCase = true)).isFalse()
        }
    }

    @Test
    fun `T561c the writer - at most 5 live medications, lowest free slot, one answer per due, undo`() = runTest {
        seedModule()
        val meds = repo.medications()
        assertThat(meds.map { it.notifSlot }).containsExactly(0, 1, 2, 3, 4)
        val sixth = MedDraft("Sixth example", MedForm.PILL, MedSchedule.DAILY, null, 600, "as prescribed")
        assertThat(repo.saveMedication(sixth)).isEqualTo(MedSave.TooMany)
        repo.endMedication(meds[2].id)
        val saved = repo.saveMedication(sixth) as MedSave.Saved
        assertThat(t.db.medicationDao().get(saved.id)!!.notifSlot).isEqualTo(2)

        val day = LocalDate.parse("2026-11-07")
        val first = repo.answer(meds[0].id, day, null, DoseStatus.SKIPPED) as DoseWrite.Written
        val second = repo.answer(meds[0].id, day, null, DoseStatus.TAKEN)
        assertThat(second).isInstanceOf(DoseWrite.AlreadyMarked::class.java)
        assertThat((second as DoseWrite.AlreadyMarked).row.status).isEqualTo(DoseStatus.SKIPPED)
        repo.undo(first.undo)
        assertThat(t.db.medDoseDao().get(first.id)!!.deletedAt).isNotNull()
        assertThat(repo.answer(meds[0].id, day, null, DoseStatus.TAKEN)).isInstanceOf(DoseWrite.Written::class.java)
    }

    @Test
    fun `T561c the writer - a symptom keeps the higher severity, a dose change starts a timeline entry`() = runTest {
        repo.setEnabled(true)
        val (id, _) = repo.logSymptom(Symptom.NAUSEA, Severity.SEVERE)
        repo.logSymptom(Symptom.NAUSEA, Severity.MILD)
        assertThat(t.db.medSideEffectDao().get(id)!!.severity).isEqualTo(Severity.SEVERE)
        repo.logSymptom(Symptom.NAUSEA, Severity.MILD, exact = true)
        assertThat(t.db.medSideEffectDao().get(id)!!.severity).isEqualTo(Severity.MILD)
        assertThat(id).isEqualTo("se-2026-11-07-NAUSEA")

        val draft =
            MedDraft(NAMES[0], MedForm.INJECTION, MedSchedule.WEEKLY, 4, 540, "$DOSE A", startDay = "2026-10-01")
        val saved = repo.saveMedication(draft) as MedSave.Saved
        repo.saveMedication(draft.copy(doseText = "$DOSE B"), saved.id)
        val changes = app.kalil.core.med.DoseChanges.decode(t.db.medicationDao().get(saved.id)!!.doseChangesJson)
        assertThat(changes.map { it.fromDay.toString() to it.text })
            .containsExactly("2026-10-01" to "$DOSE A", "2026-11-07" to "$DOSE B").inOrder()
    }

    @Test
    fun `A-10 off then on records one closed off range and never deletes rows`() = runTest {
        seedModule()
        val undo = repo.setEnabled(false)
        assertThat(repo.offRanges(repo.settings()).single().to).isNull()
        t.advance(60_000)
        repo.setEnabled(true)
        val ranges = repo.offRanges(repo.settings())
        assertThat(ranges).hasSize(1)
        assertThat(ranges.single().to).isNotNull()
        assertThat(repo.medications()).hasSize(5)
        assertThat(undo).isInstanceOf(MedUndo.Rows::class.java)
    }

    @Test
    fun `F97_I1 016 A-9 delete scrubs the numbers he typed too - mg, ingredient, supply, hunger - and their changes`() =
        runTest {
            repo.setEnabled(true)
            val id = (
                repo.saveMedication(
                    MedDraft(
                        NAMES[0],
                        MedForm.INJECTION,
                        MedSchedule.WEEKLY,
                        6,
                        540,
                        "$DOSE A",
                        startDay = "2026-10-03",
                        ingredient = app.kalil.core.med.Ingredient.TIRZEPATIDE,
                        doseMg = 2.5,
                        supplyPerPack = 4,
                        supplyLeft = 2,
                    ),
                ) as MedSave.Saved
            ).id
            repo.answer(id, LocalDate.parse("2026-11-07"), null, DoseStatus.TAKEN)
            repo.saveHunger("2026-11-07", 7)
            repo.saveHunger("2026-11-06", 4)
            assertThat(t.db.medDoseDao().all().single().doseMg).isEqualTo(2.5)
            repo.deleteAll()
            t.db.medicationDao().all().forEach {
                assertThat(it.deletedAt).isNotNull()
                assertThat(listOf(it.ingredient, it.doseMg, it.supplyPerPack, it.supplyCount, it.supplySetAt))
                    .containsExactly(null, null, null, null, null)
            }
            t.db.medDoseDao().all().forEach { assertThat(it.doseMg).isNull() }
            assertThat(t.db.medHungerDao().all()).hasSize(2)
            t.db.medHungerDao().all().forEach {
                assertThat(it.deletedAt).isNotNull()
                assertThat(it.value).isEqualTo(0)
            }
            val left = t.db.changeJournalDao().all().filter {
                it.area == app.kalil.core.journal.Area.MED || it.tableName in app.kalil.core.journal.JournalTables.MED
            }
            assertThat(left).isEmpty()
        }

    private companion object {
        val NAMES = listOf("Zelbrimor", "Quandatix", "Vorpenal", "Ostrilux", "Pemdaflor")
        const val DOSE = "dosetextmarker"
        const val INSTRUCTIONS = "instructionmarker"
        const val NOTE = "notemarker"
        const val TASK = "taskmarker"
        val MARKERS = NAMES + listOf(DOSE, INSTRUCTIONS, NOTE, TASK, "example.org/leaflet")
    }
}
