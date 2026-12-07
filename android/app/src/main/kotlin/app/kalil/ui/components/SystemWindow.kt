package app.kalil.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** The activity behind a Compose context (null in a preview or a plain context). */
internal fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/**
 * 013 review R-9 (SC-C4 spirit, D-79): while this is composed the window is secure — the system keeps no Recents
 * snapshot and takes no screenshot, so a ticked answer never lands on disk. Cleared when it leaves.
 */
@Composable
fun SecureWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

/**
 * 013 review R-12 + R-7 (a): the status- and navigation-bar icons follow the app's own Light/Dark choice (not only the
 * system's), and stay light while the brand ink of the cold-start blink is under them ([overInk]).
 */
@Composable
fun SystemBarIcons(dark: Boolean, overInk: Boolean = false) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark && !overInk
            isAppearanceLightNavigationBars = !dark && !overInk
        }
    }
}
