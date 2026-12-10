package app.kalil.screenshot

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.SitesOff
import app.kalil.ui.med.area.MarkSheetContent
import app.kalil.ui.med.area.MedAreaActions
import app.kalil.ui.med.area.MedAreaSamples
import app.kalil.ui.med.area.MedAreaScreen
import app.kalil.ui.med.area.MedAreaUi
import app.kalil.ui.med.area.sheetFor
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 016 T731 (plan §8; screens 05, 12): the mark sheet's content — DUE (now, the grid with the suggested and last week's
 * sites), LATE (the due day preselected), arms off (the leaflet line), a pill (no grid) — and the area with its supply
 * line. Hebrew light at 100 / 150 / 200 %, dark English at 100 %. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MedMarkSheetScreenshotTest {
    private val variants = listOf(
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 1f),
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 1.5f),
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 2f),
        ScreenshotVariant(dark = true, hebrew = false, fontScale = 1f),
    )

    private fun sheet(name: String, ui: MedAreaUi) = captureMatrix("med_mark_$name", variants) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            MarkSheetContent(ui.sheetFor()!!, ui.now, ui.zone) { _, _ -> }
        }
    }

    @Test fun due() = sheet("due", MedAreaSamples.due)

    @Test fun late() = sheet("late", MedAreaSamples.late)

    @Test fun armsOff() = sheet(
        "arms_off",
        MedAreaSamples.build(
            MedAreaSamples.at(12, 10, 9),
            meds = listOf(MedAreaSamples.med().copy(sitesOff = SitesOff.encode(SitesOff.DEFAULT_OFF))),
        ),
    )

    @Test fun pill() = sheet("pill", MedAreaSamples.daily)

    @Test fun supply() = captureMatrix("med_area_supply", variants) {
        val med = MedAreaSamples.med().copy(
            supplyPerPack = 4,
            supplyCount = 1,
            supplySetAt = MedAreaSamples.at(12, 8, 0),
        )
        MedAreaScreen(MedAreaSamples.build(MedAreaSamples.at(12, 9, 12), meds = listOf(med)), MedAreaActions())
    }
}
