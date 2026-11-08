package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.layout.LifeMode
import app.kalil.ui.lifemode.LifeModeContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 002 T232: the life mode sheet — light/dark × en/he × 100/200 % (the copy says exactly what pauses). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LifeModeScreenshotTest {
    @Test
    fun lifeModeSheet() = captureMatrix("life_mode_sheet") { LifeModeContent(LifeMode.SICK, onChoose = { _, _ -> }) }
}
