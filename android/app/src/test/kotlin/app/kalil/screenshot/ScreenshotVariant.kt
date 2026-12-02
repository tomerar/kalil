package app.kalil.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.KalilThemeName
import com.github.takahirom.roborazzi.captureRoboImage
import org.robolectric.RuntimeEnvironment

/** One cell of the design-system screenshot matrix: theme × language × font scale. */
data class ScreenshotVariant(
    val dark: Boolean,
    val hebrew: Boolean,
    val fontScale: Float,
    val theme: KalilThemeName = KalilThemeName.KALIL,
) {
    val suffix: String =
        listOfNotNull(
            theme.takeIf { it != KalilThemeName.KALIL }?.name?.lowercase(), // Kalil keeps the v1 file names
            if (dark) "dark" else "light",
            if (hebrew) "he" else "en",
            "${(fontScale * 100).toInt()}pct",
        ).joinToString("_")
}

/** 002 T210: the four other themes × light/dark (en, he for one) — the Kalil theme runs the full [MATRIX]. */
val THEME_MATRIX: List<ScreenshotVariant> = KalilThemeName.entries.filter { it != KalilThemeName.KALIL }.flatMap { t ->
    listOf(ScreenshotVariant(false, false, 1f, t), ScreenshotVariant(true, t == KalilThemeName.SUNSET, 1f, t))
}

/** light/dark × en(LTR)/he(RTL) × 100%/200% font — 8 images per component (T098). */
val MATRIX: List<ScreenshotVariant> = buildList {
    for (dark in listOf(false, true)) {
        for (hebrew in listOf(false, true)) {
            for (scale in listOf(1f, 2f)) {
                add(ScreenshotVariant(dark, hebrew, scale))
            }
        }
    }
}

/**
 * Captures [content] for every [MATRIX] variant into src/test/screenshots/<name>_<variant>.png.
 * Locale, night mode and font scale are set through Robolectric qualifiers so resources,
 * layout direction and isSystemInDarkTheme() all follow, exactly like on a device.
 */
fun captureMatrix(name: String, variants: List<ScreenshotVariant> = MATRIX, content: @Composable () -> Unit) {
    for (v in variants) {
        removeLeftoverWindows()
        RuntimeEnvironment.setQualifiers(
            "+" + listOf(if (v.hebrew) "iw" else "en", if (v.dark) "night" else "notnight").joinToString("-"),
        )
        RuntimeEnvironment.setFontScale(v.fontScale)
        captureRoboImage("src/test/screenshots/${name}_${v.suffix}.png") {
            KalilTheme(theme = v.theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
    }
    RuntimeEnvironment.setFontScale(1f)
}

/**
 * T555: a window another test in the same JVM left behind (a sheet still open when its activity ended) stays in
 * Robolectric's window list; the next capture then draws an unfocused window without its sheet (7 images failed only
 * in the full run). Remove such windows before each capture.
 */
internal fun removeLeftoverWindows() {
    val global = Class.forName("android.view.WindowManagerGlobal")
    val wmg = global.getMethod("getInstance").invoke(null)

    @Suppress("UNCHECKED_CAST")
    val names = global.getMethod("getViewRootNames").invoke(wmg) as Array<String>
    val getRoot = global.getMethod("getRootView", String::class.java)
    val remove = global.getMethod("removeView", android.view.View::class.java, Boolean::class.javaPrimitiveType)
    for (name in names) {
        val root = getRoot.invoke(wmg, name) as? android.view.View ?: continue
        runCatching { remove.invoke(wmg, root, true) }
    }
    org.robolectric.shadows.ShadowLooper.idleMainLooper()
}
