package app.kalil.screenshot

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.backup.BackupLine
import app.kalil.core.med.MedTileKind
import app.kalil.core.med.MedTileLine
import app.kalil.ui.med.area.MedMoreTile
import app.kalil.ui.med.area.MedTileUi
import app.kalil.ui.more.MoreScreen
import app.kalil.ui.more.MoreUi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId

/**
 * 011 T612 (ux §8): More — Claude with its unread mark and the module on, across the matrix. 014 T678 (FR-V24): the
 * tiles and the list; the backup row as it reads with no backup yet, and in the `BackupBanner` style (A-25).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MoreScreenshotTest {
    @Test
    fun more() = captureMatrix("more") {
        MoreScreen(
            MoreUi(claude = true, claudeUnread = true, med = true, fasting = true),
            BackupLine.Never,
            medTile = MedTileUi(MedTileLine(MedTileKind.TODAY, THURSDAY_10), ring = 7),
            zone = UTC,
        ) {}
    }

    /** 016 T730a (FR-MA02, plan §8 "the More tile × 4 states"): the berry tile alone — no name, no dose. */
    @Test
    fun medTileDue() = medTile("med_tile_due", MedTileUi(MedTileLine(MedTileKind.TODAY, THURSDAY_10), ring = 7))

    @Test
    fun medTileTaken() = medTile("med_tile_taken", MedTileUi(MedTileLine(MedTileKind.TAKEN, THURSDAY_10), ring = 1))

    @Test
    fun medTileBetween() = medTile(
        "med_tile_between",
        MedTileUi(MedTileLine(MedTileKind.ON_DAY, THURSDAY_10), ring = 5),
    )

    @Test
    fun medTileDaily() = medTile("med_tile_daily", MedTileUi(MedTileLine(MedTileKind.SKIPPED_TODAY)))

    private fun medTile(name: String, ui: MedTileUi) = captureMatrix(name) {
        Column(Modifier.padding(16.dp)) { MedMoreTile(ui, UTC) {} }
    }

    private companion object {
        /** Thursday 10.12.2026 10:00 UTC. */
        const val THURSDAY_10 = 1_796_896_800_000L
        val UTC: ZoneId = ZoneId.of("UTC")
    }

    @Test
    fun moreFirstRun() = captureMatrix("more_plain") { MoreScreen(MoreUi(), BackupLine.Never) {} }

    @Test
    fun moreBackupBroken() = captureMatrix("more_backup_broken") { MoreScreen(MoreUi(), BackupLine.Stale(2)) {} }
}
