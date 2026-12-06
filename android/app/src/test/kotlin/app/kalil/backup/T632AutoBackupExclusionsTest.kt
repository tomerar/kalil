package app.kalil.backup

import app.kalil.data.corrupt.CorruptionState
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 012 T632 (FR-W72, A-27; F70 R2): the safety copies before a Replace restore (`files/restore-safety/`) and the kept
 * copies of a damaged database (`files/corrupt/`) never leave the phone through Android Auto Backup or a device
 * transfer — in both rule files. A-1: they are never pruned either (CorruptMoverTest F70_E1,
 * RestoreServiceTest F02_M3).
 */
class T632AutoBackupExclusionsTest {
    private val paths = listOf("file:${FolderBackupWriter.SAFETY_DIR}/", "file:${CorruptionState.DIR}/")

    private fun excludes(file: String, section: String?): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/$file"))
        val scope = section?.let { doc.getElementsByTagName(it).item(0) as Element } ?: doc.documentElement
        val nodes = scope.getElementsByTagName("exclude")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .map { "${it.getAttribute("domain")}:${it.getAttribute("path")}" }.toSet()
    }

    @Test
    fun `F70_R2 restore-safety and corrupt are excluded from legacy backup, cloud backup and device transfer`() {
        assertWithMessage("backup_rules.xml").that(excludes("backup_rules.xml", null)).containsAtLeastElementsIn(paths)
        for (section in listOf("cloud-backup", "device-transfer")) {
            assertWithMessage(section).that(excludes("data_extraction_rules.xml", section))
                .containsAtLeastElementsIn(paths)
        }
    }
}
