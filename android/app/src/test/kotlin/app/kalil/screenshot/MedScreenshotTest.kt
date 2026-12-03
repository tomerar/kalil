package app.kalil.screenshot

import androidx.compose.foundation.layout.Column
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.med.MedEmptyState
import app.kalil.ui.med.MedIntro
import app.kalil.ui.med.ModulesContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 009: the medication module's screens, full matrix (he/en, light/dark, 100/200 %). Invented names only. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MedScreenshotTest {
    /** T562 (FR-RX02): Settings › מתקדם › „מודולים נוספים“ — off (what every 1.7 user sees) and on. */
    @Test
    fun `F46_G1 optional modules section`() = captureMatrix("med_modules") {
        Column {
            ModulesContent(on = false, highlighted = false, onChange = {})
            ModulesContent(on = true, highlighted = true, onChange = {})
        }
    }

    /** T562 (FR-RX03): the intro statement, then the empty place. */
    @Test
    fun `F46_G1 intro and empty state`() = captureMatrix("med_intro") {
        Column {
            MedIntro(onOk = {})
            MedEmptyState(onAdd = {}, onSkip = {})
        }
    }
}
