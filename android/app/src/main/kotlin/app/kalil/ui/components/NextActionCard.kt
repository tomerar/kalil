package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.kalil.ui.theme.HeroShape
import app.kalil.ui.theme.KalilTheme

/**
 * Exactly one suggestion with exactly one button — the single most important action now (§8). 008: an optional kind
 * [line] under the words (FR-E70) and a [trailing] ⋮ (the yesterday card's „לא עכשיו“, FR-E50).
 */
@Composable
fun NextActionCard(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    line: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Surface(shape = HeroShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = modifier.fillMaxWidth()) {
        val body: @Composable (Modifier) -> Unit = { m ->
            Row(m, verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    line?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                trailing?.invoke()
            }
        }
        // FT-11: at large text (≥ 150 %) the button goes under the words, full width — the text keeps the whole
        // width, so a word like "Claude" never breaks in the middle.
        if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                body(Modifier)
                Button(onClick = onAction, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(actionLabel)
                }
            }
        } else {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                body(Modifier.weight(1f))
                Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
            }
        }
    }
}

@KalilPreviews
@Composable
private fun NextActionCardPreview() = KalilTheme {
    NextActionCard("Snap your lunch — the window closes at 14:00", "Snap", {})
}
