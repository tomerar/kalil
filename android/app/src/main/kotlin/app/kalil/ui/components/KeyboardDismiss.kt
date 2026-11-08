package app.kalil.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager

/**
 * 1.0.2 (owner report): a tap on empty space clears text focus, which hides the keyboard.
 * Applied once at the app root. Buttons, fields and lists consume their own taps first, so only
 * taps that land on nothing interactive reach this handler; drags (scrolling) never count as taps.
 */
fun Modifier.dismissKeyboardOnTapOutside(): Modifier = composed {
    val focus = LocalFocusManager.current
    onTapOutside { focus.clearFocus(force = true) }
}

/** Runs [action] for taps that no child consumed (tested; focus clearing itself is Compose's job). */
internal fun Modifier.onTapOutside(action: () -> Unit): Modifier = composed {
    val current by rememberUpdatedState(action)
    pointerInput(Unit) { detectTapGestures(onTap = { current() }) }
}
