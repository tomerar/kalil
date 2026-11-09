package app.kalil.backup

import app.kalil.data.secrets.SecretStore
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** T031 / FR-011: secrets and photos never reach Auto Backup or device transfer. */
class AutoBackupRulesTest {
    private val required = setOf(
        "file:datastore/${SecretStore.DATASTORE_NAME}.preferences_pb",
        "sharedpref:${SecretStore.KEYSET_PREFS}.xml",
        "file:photos/",
        // G4 (T433a): the alarm ledger is install-specific (T446b moves it to the device-local store).
        "sharedpref:reminder_log.xml",
        // G26 / SM-D-18 (T438): crash reports stay on the phone (shared by the owner, never auto-backed-up).
        "file:crash/",
        // NEW-01 (T449): a restore's own copy (files/restore-pending/) never travels to another install.
        "file:${RestoreService.PENDING_DIR}/",
    )

    private fun excludes(file: String, section: String?): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/$file"))
        val scope = section?.let { doc.getElementsByTagName(it).item(0) as Element } ?: doc.documentElement
        val nodes = scope.getElementsByTagName("exclude")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .map { "${it.getAttribute("domain")}:${it.getAttribute("path")}" }.toSet()
    }

    @Test
    fun `legacy full backup excludes secrets and photos`() {
        assertWithMessage(
            "backup_rules.xml",
        ).that(excludes("backup_rules.xml", null)).containsAtLeastElementsIn(required)
    }

    @Test
    fun `android 12+ cloud backup and device transfer exclude secrets and photos`() {
        for (section in listOf("cloud-backup", "device-transfer")) {
            assertWithMessage(
                section,
            ).that(excludes("data_extraction_rules.xml", section)).containsAtLeastElementsIn(required)
        }
    }

    @Test
    fun `manifest references both rule files`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertWithMessage("manifest").that(manifest).contains("@xml/data_extraction_rules")
        assertWithMessage("manifest").that(manifest).contains("@xml/backup_rules")
    }
}
