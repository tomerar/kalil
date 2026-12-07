package app.kalil.screenshot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.ColdStartBlinkOverlay
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 013 T644 (FR-B01…B03, SC-B1): the launcher icon at 48 dp — the daily app on its ink gradient, the alpha on its slate
 * and the Android 13+ themed (monochrome) icon — on light and dark home screens; the notification glyphs at 24 dp and
 * at 24 px on a status bar; and the splash's look (ink, the icon in its circle) as the blink overlay draws it.
 * Unit tests run on the debug resources, so the alpha's background comes from `R.mipmap` and the daily app's from
 * its committed file.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class BrandIconScreenshotTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `SC-B1 launcher icon at 48 dp - daily, alpha and themed, on light and dark`() {
        removeLeftoverWindows()
        restartComposeMainDispatcher()
        val daily = BitmapFactory.decodeFile("src/main/res/mipmap-xxhdpi/ic_launcher_background.webp").asImageBitmap()
        captureRoboImage("src/test/screenshots/brand_icon_48dp.png") {
            Column {
                for (home in listOf(Color(0xFFECEFEA), Color(0xFF1B1F1D))) {
                    Row(
                        Modifier.background(home).padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(BitmapPainter(daily), 48.dp)
                        AppIcon(painterResource(R.mipmap.ic_launcher_background), 48.dp) // the alpha (slate)
                        ThemedIcon(48.dp, dark = home.luminanceDark())
                        AppIcon(BitmapPainter(daily), 96.dp)
                    }
                }
            }
        }
    }

    @Test
    fun `SC-B1 FR-B02 notification glyphs at 24 dp and 24 px on a status bar`() {
        removeLeftoverWindows()
        restartComposeMainDispatcher()
        captureRoboImage("src/test/screenshots/brand_glyph_24px.png") {
            val px24 = with(LocalDensity.current) { 24.toDp() }
            Row(
                Modifier.background(Color(0xFF202124)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (glyph in listOf(R.drawable.ic_stat_kalil, R.drawable.ic_stat_plain)) {
                    Image(painterResource(glyph), null, Modifier.size(24.dp))
                    Image(painterResource(glyph), null, Modifier.size(px24))
                }
            }
        }
    }

    @Test
    fun `FR-B03 the splash look - ink, the bubble icon in its circle (frame 1 of the blink)`() {
        removeLeftoverWindows()
        restartComposeMainDispatcher()
        captureRoboImage("src/test/screenshots/brand_splash.png") { ColdStartBlinkOverlay(onDone = {}) }
    }

    /** DS-12: the public app.kalil splash — its ink background from the committed main file, not debug's slate. */
    @Test
    fun `DS-12 FR-B03 the public splash look - the daily app's background`() {
        removeLeftoverWindows()
        restartComposeMainDispatcher()
        val daily = BitmapFactory.decodeFile("src/main/res/mipmap-xxhdpi/ic_launcher_background.webp").asImageBitmap()
        captureRoboImage("src/test/screenshots/brand_splash_public.png") {
            ColdStartBlinkOverlay(onDone = {}, background = BitmapPainter(daily))
        }
    }

    @Test
    fun `F71_E1 FR-B02 both glyphs rendered at 24 px hold only white and alpha, and the plain one has no face holes`() {
        val kalil = render(R.drawable.ic_stat_kalil)
        val plain = render(R.drawable.ic_stat_plain)
        for ((name, bmp) in listOf("ic_stat_kalil" to kalil, "ic_stat_plain" to plain)) {
            val pixels = (0 until 24).flatMap { x -> (0 until 24).map { y -> bmp.getPixel(x, y) } }
            assertWithMessage("$name has a visible shape")
                .that(pixels.count { android.graphics.Color.alpha(it) > 0 }).isGreaterThan(100)
            // Premultiplied alpha: an opaque-enough white pixel reads back as white.
            val tinted = pixels.filter { android.graphics.Color.alpha(it) >= 128 && it and 0xFFFFFF != 0xFFFFFF }
            assertWithMessage("$name holds only white and alpha").that(tinted).isEmpty()
        }
        assertThat(opaque(plain)).isGreaterThan(opaque(kalil)) // the face holes are filled (P13)
    }

    private fun render(id: Int): Bitmap {
        val d = ContextCompat.getDrawable(ctx, id)!!
        val bmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 24, 24)
        d.draw(Canvas(bmp))
        return bmp
    }

    private fun opaque(b: Bitmap) =
        (0 until 24).sumOf { x -> (0 until 24).count { y -> android.graphics.Color.alpha(b.getPixel(x, y)) >= 128 } }
}

private fun Color.luminanceDark() = red + green + blue < 1.5f

/** An adaptive icon as a launcher draws it: 108 dp of layers, 72 dp visible through a circle mask. */
@Composable
private fun AppIcon(background: Painter, size: Dp) {
    Box(Modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        Image(background, null, Modifier.requiredSize(size * 1.5f))
        Image(painterResource(R.mipmap.ic_launcher_foreground), null, Modifier.requiredSize(size * 1.5f))
    }
}

/** Android 13+ themed icon: the monochrome layer tinted on a wallpaper-coloured disc. */
@Composable
private fun ThemedIcon(size: Dp, dark: Boolean) {
    val disc = if (dark) Color(0xFF3A4A43) else Color(0xFFCFE8DC)
    val ink = if (dark) Color(0xFFCFE8DC) else Color(0xFF13322A)
    Box(Modifier.size(size).clip(CircleShape).background(disc), contentAlignment = Alignment.Center) {
        Image(
            painterResource(R.mipmap.ic_launcher_monochrome),
            null,
            Modifier.requiredSize(size * 1.5f),
            colorFilter = ColorFilter.tint(ink),
        )
    }
}
