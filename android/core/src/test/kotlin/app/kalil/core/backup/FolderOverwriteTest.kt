package app.kalil.core.backup

import app.kalil.core.backup.FolderOverwrite.Decision
import app.kalil.core.backup.FolderOverwrite.Existing
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T433a: the G3 overwrite decision table as amended by B6 (backup-format.md › Overwrite decision table). */
class FolderOverwriteTest {
    private val ours = "install-ours"

    private fun decide(f: Existing?, adopted: String? = null, upgrade: Boolean = false) =
        FolderOverwrite.decide(f, ours, adoptedFromChecksum = adopted, realUpgrade = upgrade)

    @Test
    fun `a newer file is never written, whoever wrote it`() {
        assertThat(
            decide(Existing(newerFormat = true, installId = ours, checksum = "c")),
        ).isEqualTo(Decision.UPDATE_KALIL)
        assertThat(decide(Existing(newerFormat = true, installId = null, checksum = "c"), upgrade = true))
            .isEqualTo(Decision.UPDATE_KALIL)
    }

    @Test
    fun `no file - write`() {
        assertThat(decide(null)).isEqualTo(Decision.WRITE)
    }

    @Test
    fun `our own install or the file we adopted - write`() {
        assertThat(decide(Existing(false, ours, "c"))).isEqualTo(Decision.WRITE)
        assertThat(decide(Existing(false, "other", "c"), adopted = "c")).isEqualTo(Decision.WRITE)
        assertThat(decide(Existing(false, null, "c"), adopted = "c")).isEqualTo(Decision.WRITE)
    }

    @Test
    fun `a 1_3 file on a real upgrade is adopted once`() {
        assertThat(decide(Existing(false, null, "c"), upgrade = true)).isEqualTo(Decision.ADOPT_AND_WRITE)
    }

    @Test
    fun `SM-D-01 reinstall or fresh install that finds data asks once and never writes`() {
        // Auto Backup brought back the old folder; the file in it is newer than this install's database.
        assertThat(decide(Existing(false, null, "c"))).isEqualTo(Decision.ASK)
        assertThat(decide(Existing(false, "old-install", "c"))).isEqualTo(Decision.ASK)
        assertThat(decide(Existing(false, "old-install", "c"), adopted = "other", upgrade = true))
            .isEqualTo(Decision.ASK)
    }

    @Test
    fun `a file without a checksum never matches a missing adoption`() {
        assertThat(decide(Existing(false, "x", checksum = null), adopted = null)).isEqualTo(Decision.ASK)
    }
}
