package app.kalil.data.journal

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupScope
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupSerializer
import app.kalil.backup.RestoreMode
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Role
import app.kalil.core.journal.Source
import app.kalil.data.TestDb
import app.kalil.data.entity.ChangeJournalEntity
import app.kalil.med.MedicationRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 011 T602 (FR-H45, data-model §6; STEP 0 A-6, A-7, A-22, A-23): the journal is device-only — never in Kalil's backup
 * file or the data repo — a restore empties it, and the medication-data delete purges its medication rows.
 */
@RunWith(AndroidJUnit4::class)
class T602JournalSchemaTest {
    private val t = TestDb()

    @After fun close() = t.close()

    private fun serializer() = BackupSerializer(t.db, t.clock, appVersion = "1.9.0", deviceId = "device-9")

    private fun row(
        id: String,
        group: String,
        area: Area = Area.FOOD,
        table: String = "food_entry",
        text: String = "",
    ) =
        ChangeJournalEntity(
            id = id,
            groupId = group,
            at = 1_000L,
            madeDay = "2026-11-07",
            logicalDay = "2026-11-07",
            area = area,
            kind = Kind.ADD,
            source = Source.APP,
            tableName = table,
            rowId = "r-$id",
            role = Role.ROW,
            beforeJson = null,
            afterJson = """{"id":"r-$id","note":"$text"}""",
            afterUpdatedAt = 1L,
            summaryJson = """{"area":"$area","kind":"ADD","names":["$text"]}""",
        )

    @Test
    fun `T602 JournalNotExported - the backup file and the repo snapshot carry no journal`() = runTest {
        BackupSeed.seedV4(t.db)
        t.db.changeJournalDao().insertAll(listOf(row("1", "g1", text = "journal-only-marker")))
        val s = serializer()
        for (scope in BackupScope.entries) {
            val json = s.export(s.snapshot(), scope)
            assertThat(json).doesNotContain("change_journal")
            assertThat(json).doesNotContain("journal-only-marker")
            assertThat(json.lowercase()).doesNotContain("journal")
        }
    }

    @Test
    fun `T602 A-7 the journal never moves the backup schema - 016 A-9 moves it to 7 with the v7 columns`() = runTest {
        // on purpose (016 T722, A-9): schema 7 adds backup-visible columns, so files say schemaVersion 7 and format 5
        // (≤ 1.9.6 refuses format 5 anyway). The journal (schema 6) itself still adds nothing to a backup (below).
        BackupSeed.seedV4(t.db)
        val s = serializer()
        val root = Json.parseToJsonElement(s.export(s.snapshot())).jsonObject
        assertThat(root.getValue("schemaVersion").jsonPrimitive.int).isEqualTo(7)
        assertThat(root.getValue("formatVersion").jsonPrimitive.int).isEqualTo(5)
        assertThat(BackupSerializer.BACKUP_SCHEMA).isEqualTo(7)
    }

    @Test
    fun `T602 A-23 a restore empties the journal in the same transaction`() = runTest {
        BackupSeed.seedV4(t.db)
        val s = serializer()
        val file = s.export(s.snapshot())
        t.db.changeJournalDao().insertAll(listOf(row("1", "g1"), row("2", "g2")))
        s.restore(s.parse(file), RestoreMode.REPLACE)
        assertThat(t.db.changeJournalDao().count()).isEqualTo(0)
        t.db.changeJournalDao().insertAll(listOf(row("3", "g3")))
        s.restore(s.parse(file), RestoreMode.MERGE)
        assertThat(t.db.changeJournalDao().count()).isEqualTo(0)
    }

    @Test
    fun `T602 A-23 a module-only restore removes only the medication groups`() = runTest {
        BackupSeed.seedV4(t.db)
        val s = serializer()
        val file = s.export(s.snapshot())
        t.db.changeJournalDao().insertAll(
            listOf(row("1", "food"), row("2", "med", Area.MED, "med_dose"), row("3", "med", Area.MED, "med_dose")),
        )
        s.restore(s.parse(file), RestoreMode.MERGE, onlyModule = true)
        assertThat(t.db.changeJournalDao().groupsNow().map { it.groupId }).containsExactly("food")
    }

    @Test
    fun `T602 A-6 deleting the medication data leaves no medication text in the journal`() = runTest {
        BackupSeed.seedV4(t.db)
        t.db.changeJournalDao().insertAll(
            listOf(
                row("1", "food", text = "יוגורט"),
                row("2", "dose", Area.MED, "med_dose", text = "Invented-med 2.5 mg"),
                row("3", "task", Area.MED, "med_task", text = "Invented visit"),
            ),
        )
        MedicationRepository(t.db, t.dayClock).deleteAll()
        val left = t.db.changeJournalDao().groupsNow()
        assertThat(left.map { it.groupId }).containsExactly("food")
        assertThat(left.joinToString { it.summaryJson }).doesNotContain("Invented")
    }
}
