package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.more.MoreScreen
import app.kalil.ui.more.MoreUi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 011 T612 (ux §8): More — Claude with its unread mark and the module on, across the matrix. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MoreScreenshotTest {
    @Test
    fun more() = captureMatrix("more") { MoreScreen(MoreUi(claude = true, claudeUnread = true, med = true)) {} }

    @Test
    fun moreFirstRun() = captureMatrix("more_plain") { MoreScreen(MoreUi()) {} }
}
