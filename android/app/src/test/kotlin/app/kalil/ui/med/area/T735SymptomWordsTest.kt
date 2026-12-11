package app.kalil.ui.med.area

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.core.med.SymptomDay
import app.kalil.core.med.SymptomEntry
import app.kalil.ui.theme.KalilTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 016 T735 (copy, Hebrew agreement): the Symptoms sheet's day line says „בחילה (קלה)“ for a feminine name and
 * „כאב ראש (קל)“ for a masculine one; English stays "Nausea (Mild)".
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T735SymptomWordsTest {
    @get:Rule val compose = createComposeRule()

    private val day = LocalDate.parse("2026-11-07")
    private val ui = MedToolsUi(
        symptoms = listOf(
            SymptomDay(
                day,
                listOf(
                    SymptomEntry("s1", day, Symptom.NAUSEA, Severity.MILD),
                    SymptomEntry("s2", day, Symptom.HEADACHE, Severity.MILD),
                    SymptomEntry("s3", day, Symptom.DIZZINESS, Severity.SEVERE),
                ),
            ),
        ),
    )

    private fun show() = compose.setContent { KalilTheme { Column { SymptomsContent(ui) {} } } }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `Hebrew - a feminine symptom takes קלה, a masculine one קל`() {
        show()
        compose.onNodeWithText("בחילה (קלה), כאב ראש (קל), סחרחורת (חזקה)", substring = true).assertExists()
    }

    @Test
    fun `English - no gender`() {
        show()
        compose.onNodeWithText("Nausea (Mild), Headache (Mild), Dizziness (Severe)", substring = true).assertExists()
    }
}
