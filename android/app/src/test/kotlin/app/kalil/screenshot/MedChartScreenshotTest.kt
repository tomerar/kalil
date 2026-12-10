package app.kalil.screenshot

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.Ingredient
import app.kalil.ui.med.area.HowLevelContent
import app.kalil.ui.med.area.LevelHintRow
import app.kalil.ui.med.area.MedAreaSamples
import app.kalil.ui.med.area.MedChartCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 016 T732 (plan §8; screens 07, 09, 10): the chart card — the estimated level (BETWEEN, 4 marks in the window), the
 * weight by dose with two dose periods (DUE: the card opens on weight), the level's „איך חישבתי“ and the hint row.
 * Hebrew light at 100 / 200 %, dark English at 100 %. Invented names and weights.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MedChartScreenshotTest {
    private val variants = listOf(
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 1f),
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 2f),
        ScreenshotVariant(dark = true, hebrew = false, fontScale = 1f),
    )
    private val s = MedAreaSamples

    @Test fun level() = captureMatrix("med_chart_level", variants) {
        val ui = s.charted()
        MedChartCard(ui.charts, ui.zone, {}, {}, {}, Modifier.padding(16.dp))
    }

    @Test fun weight() = captureMatrix("med_chart_weight", variants) {
        val doses = s.history.mapIndexed { i, d -> d.copy(doseMg = if (i < 2) 2.5 else 5.0) }
        val ui = s.charted(now = s.at(12, 10, 9), doses = doses)
        MedChartCard(ui.charts, ui.zone, {}, {}, {}, Modifier.padding(16.dp))
    }

    @Test fun howLevel() = captureMatrix("med_how_level", variants) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            HowLevelContent(s.charted().charts.single().level!!)
        }
    }

    @Test fun hint() = captureMatrix("med_level_hint", variants) {
        LevelHintRow({}, Modifier.padding(16.dp))
    }

    @Test fun semaglutideNoMg() = captureMatrix("med_chart_weight_only", variants.take(1)) {
        val ui = s.charted(ingredient = Ingredient.SEMAGLUTIDE, mg = null)
        MedChartCard(ui.charts, ui.zone, {}, {}, {}, Modifier.padding(16.dp))
    }
}
