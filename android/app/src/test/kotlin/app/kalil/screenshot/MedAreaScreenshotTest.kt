package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.med.area.MedAreaActions
import app.kalil.ui.med.area.MedAreaSamples
import app.kalil.ui.med.area.MedAreaScreen
import app.kalil.ui.med.area.MedAreaUi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 016 T730b (plan §8): the area in every hero state at 100 %, 150 % and 200 % (Hebrew, light) and dark English at
 * 100 %. Built from [MedAreaSamples] through the real rules. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MedAreaScreenshotTest {
    private val variants = listOf(
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 1f),
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 1.5f),
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 2f),
        ScreenshotVariant(dark = true, hebrew = false, fontScale = 1f),
    )

    private fun shot(name: String, ui: MedAreaUi) =
        captureMatrix("med_area_$name", variants) { MedAreaScreen(ui, MedAreaActions()) }

    @Test fun due() = shot("due", MedAreaSamples.due)

    @Test fun late() = shot("late", MedAreaSamples.late)

    @Test fun eve() = shot("eve", MedAreaSamples.eve)

    @Test fun taken() = shot("taken", MedAreaSamples.taken)

    @Test fun early() = shot("early", MedAreaSamples.early)

    @Test fun skipped() = shot("skipped", MedAreaSamples.skipped)

    @Test fun between() = shot("between", MedAreaSamples.between)

    @Test fun daily() = shot("daily", MedAreaSamples.daily)

    @Test fun two() = shot("two", MedAreaSamples.two)

    @Test fun empty() = shot("empty", MedAreaSamples.empty)
}
