package app.kalil.ui.changes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.core.journal.Area

/**
 * 011 A-29 (ux §6.3 a11y): while the change bar offers „בטל“, the rows, meal headers and area cards **of the area
 * where the change happened** carry the TalkBack custom action „בטל: <sentence>“ — the bar's own Undo, one swipe away.
 */
data class UndoAction(val area: Area, val label: String, val run: () -> Unit) {
    fun accessibilityAction() = CustomAccessibilityAction(label) {
        run()
        true
    }
}

/** Provided by the app from the change bar's state; null = no Undo to offer. */
val LocalUndoAction = compositionLocalOf<UndoAction?> { null }

/** The action for [area], or null when the bar's change is from another area. */
fun UndoAction?.forArea(area: Area): UndoAction? = this?.takeIf { it.area == area }

/** The bar's Undo as a TalkBack action: only while the bar offers „בטל“ (not a redo, not a blocked Undo). */
@Composable
fun rememberUndoAction(bar: ChangeBarViewModel): UndoAction? {
    val ui by bar.state.collectAsStateWithLifecycle()
    val res = androidx.compose.ui.platform.LocalResources.current
    return ui?.takeIf { it.action == app.kalil.core.journal.BarAction.Undo && it.changedSince == null }?.let {
        UndoAction(
            it.group.area,
            res.getString(app.kalil.R.string.a11y_undo_action, ChangeSentence.of(res, it.summary, it.group.madeDay)),
            bar::act,
        )
    }
}
