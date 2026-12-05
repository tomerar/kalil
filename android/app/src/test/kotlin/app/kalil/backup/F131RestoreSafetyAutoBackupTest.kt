package app.kalil.backup

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * F1-31 (H6-4, 010 A-25 / S-3): the safety copies before a Replace restore (`files/restore-safety/`, each a full
 * backup) stay out of Auto Backup and device transfer — N restores never fill the 25 MB quota and silently stop the
 * cloud backup. They stay on the phone and in the backup folder (`<folder>/restore-safety/`).
 */
class F131RestoreSafetyAutoBackupTest {
    private val safety = "file:${FolderBackupWriter.SAFETY_DIR}/"

    private fun excludes(file: String, section: String?): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/$file"))
        val scope = section?.let { doc.getElementsByTagName(it).item(0) as Element } ?: doc.documentElement
        val nodes = scope.getElementsByTagName("exclude")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .map { "${it.getAttribute("domain")}:${it.getAttribute("path")}" }.toSet()
    }

    @Test
    fun `F131 restore-safety is excluded from legacy backup, cloud backup and device transfer`() {
        assertWithMessage("backup_rules.xml").that(excludes("backup_rules.xml", null)).contains(safety)
        for (section in listOf("cloud-backup", "device-transfer")) {
            assertWithMessage(section).that(excludes("data_extraction_rules.xml", section)).contains(safety)
        }
    }
}
