package app.kalil.screenshot

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.LearnPick
import app.kalil.core.med.ProteinFood
import app.kalil.core.med.ProteinGapResult
import app.kalil.med.FeelIntake
import app.kalil.ui.med.area.FeelActions
import app.kalil.ui.med.area.FeelContent
import app.kalil.ui.med.area.HelpCard
import app.kalil.ui.med.area.LearnContent
import app.kalil.ui.med.area.MedFeelUi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 016 T733 (plan §8; screens 13–16): the feel sheet (short, and with „קשה לי היום“ revealed), „ידע קצר“ and the help
 * card (Hebrew: with „חייג 101“). Hebrew light at 100 / 200 %, dark English at 100 %. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MedFeelScreenshotTest {
    private val variants = listOf(
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 1f),
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 2f),
        ScreenshotVariant(dark = true, hebrew = false, fontScale = 1f),
    )

    private val feel = MedFeelUi(
        loaded = true,
        today = LocalDate.of(2026, 12, 10),
        hungerLine = 4 to 7,
        intake = FeelIntake(
            day = "2026-12-10",
            proteinG = 46,
            proteinTargetG = 120,
            eatenKcal = 900,
            targetKcal = 1900,
            waterMl = 1100,
            waterGoalMl = 2500,
        ),
        gap = ProteinGapResult(
            74,
            listOf(
                ProteinFood("a", "Protein yogurt", 20.0, 150.0, 4, false, false),
                ProteinFood("c", "Cottage cheese 5%", 11.0, 95.0, 0, false, false, true),
            ),
        ),
    )

    private fun content(hard: Boolean) = @androidx.compose.runtime.Composable {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column { FeelContent(feel, glp1 = true, leaflet = null, actions = FeelActions(), startHard = hard) }
        }
    }

    @Test fun feel() = captureMatrix("med_feel", variants, content(hard = false))

    @Test
    @Config(qualifiers = "w411dp-h2600dp-xxhdpi")
    fun hardDay() = captureMatrix("med_feel_hard", variants, content(hard = true))

    @Test fun learn() = captureMatrix("med_learn", variants) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            LearnContent(LearnPick.cards(injection = true, glp1 = true), LearnPick.PROTEIN)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h1600dp-xxhdpi")
    fun help() = captureMatrix("med_help", variants) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) { HelpCard("example.org/leaflet") }
    }
}
