package app.kalil.ui.library

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalil.R

/**
 * 007 FR-M12 / A-1 (D-69): a save whose name is already in My foods. [canUpdate] only for his own row of the same
 * shape; otherwise only „שמור כחדש“ and „ביטול“. Kept in the saved state by its host (A-8: nothing is written while it
 * shows).
 */
@kotlinx.serialization.Serializable
data class ClashPrompt(
    val name: String,
    val canUpdate: Boolean,
    val rowId: String,
    /** A-33: restoring an archived food — only „שחזר בכל זאת“ (it comes back as " (n)") and „ביטול“. */
    val restore: Boolean = false,
)

enum class ClashAnswer { UPDATE, NEW, CANCEL }

/** P9 exception (A-29): the third allowed confirm — it guards stored values. */
@Composable
fun SaveClashDialog(prompt: ClashPrompt, onAnswer: (ClashAnswer) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAnswer(ClashAnswer.CANCEL) },
        // R6 / D7-08: the stored " (n)" stays plain; the name is shown as one bidi-isolated run
        text = { Text(stringResource(R.string.save_clash_title, app.kalil.ui.components.isolate(prompt.name))) },
        confirmButton = {
            if (prompt.canUpdate && !prompt.restore) {
                TextButton(onClick = { onAnswer(ClashAnswer.UPDATE) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.save_clash_update))
                }
            }
            TextButton(onClick = { onAnswer(ClashAnswer.NEW) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (prompt.restore) R.string.save_clash_restore else R.string.save_clash_new))
            }
        },
        dismissButton = {
            TextButton(onClick = { onAnswer(ClashAnswer.CANCEL) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
