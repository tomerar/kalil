package app.kalil.screenshot

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.Ingredient
import app.kalil.notify.ReminderRepository
import app.kalil.ui.med.area.MedFormPage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 016 T734c (FR-MA100…MA104, A-5): the form — a new medication's step 1 with the defaults, and the edit as one page
 * (ingredient, the mg field, instructions near their limit with the counter, the evening notice, the folded dose
 * count open, and the A-5 line). Hebrew light at 100 / 200 %, dark English at 100 %. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MedFormScreenshotTest {
    private val variants = listOf(
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 1f),
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 2f),
        ScreenshotVariant(dark = true, hebrew = false, fontScale = 1f),
    )

    private val today = LocalDate.parse("2026-11-07")

    @Test
    fun newStep1() = captureMatrix("med_form_new", variants) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MedFormPage(null, today, ReminderRepository.DEFAULT_QUIET, planStart = { null }, onSave = {}, onCancel = {})
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h3000dp-xxhdpi")
    fun edit() = captureMatrix("med_form_edit", variants) {
        val med = MedSamples.injection.copy(
            ingredient = Ingredient.TIRZEPATIDE,
            doseMg = 2.5,
            instructions = "x".repeat(INSTRUCTIONS),
            supplyPerPack = 4,
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MedFormPage(
                med,
                today,
                ReminderRepository.DEFAULT_QUIET,
                planStart = { LocalDate.parse("2026-11-15") },
                onSave = {},
                onCancel = {},
            )
        }
    }

    private companion object {
        /** 85 % of 1,000: the counter shows, not yet the limit line. */
        const val INSTRUCTIONS = 850
    }
}
