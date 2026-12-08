package app.kalil.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalil.ui.theme.HeroShape
import app.kalil.ui.theme.KalilTheme

/**
 * Exactly one suggestion with exactly one button — the single most important action now (§8). 008: an optional kind
 * [line] under the words (FR-E70) and a [trailing] ⋮ (the yesterday card's „לא עכשיו“, FR-E50).
 * 014 T672 (FR-V20, ux §1): ink (dark: mint) — the theme's `primary` — corner 28, the words 20/700, the line at 85 %,
 * the button filled with `primaryContainer` (mint on ink).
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
    NextStepSurface(modifier) {
        val body: @Composable (Modifier) -> Unit = { m ->
            Row(m, verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text, style = KalilTheme.type.cardTitle)
                    line?.let { NextStepLine(it) }
                }
                trailing?.invoke()
            }
        }
        // FT-11: at large text (≥ 150 %) the button goes under the words, full width — the text keeps the whole
        // width, so a word like "Claude" never breaks in the middle.
        if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                body(Modifier)
                Button(
                    onClick = onAction,
                    colors = nextStepButtonColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(actionLabel) }
            }
        } else {
            // O-1 (BUG-173): a long button („הוסף ארוחה ליום הזה“) goes under the words, at the end, whenever beside
            // it the words would get < 60 % of the card.
            WordsAndAction(
                { body(Modifier) },
                {
                    Button(
                        onClick = onAction,
                        colors = nextStepButtonColors(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(actionLabel, maxLines = 1) }
                },
                Modifier.padding(16.dp),
            )
        }
    }
}

/**
 * 014 T672 (FR-V20, ux §1; design-system §R): the next step's card — ink in light, mint in dark (the theme's `primary`,
 * so every theme keeps its own pair), corner 28, its words in `onPrimary`.
 */
@Composable
fun NextStepSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = HeroShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

/** The next step's small line (a time, a kind word): 13 sp at 85 % of the card's words. */
@Composable
fun NextStepLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = LINE_SP),
        color = LocalContentColor.current.copy(alpha = LINE_ALPHA),
        modifier = modifier,
    )
}

/** The next step's main button: filled with `primaryContainer` (mint on ink in „קליל“). */
@Composable
fun nextStepButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

/** The next step's second button: a 2 dp outline in the card's words colour. */
@Composable
fun nextStepOutline(): BorderStroke = BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimary)

/** Text and outlined buttons on the next step read in the card's words colour (never `primary` on `primary`). */
@Composable
fun nextStepTextColors(): ButtonColors = ButtonDefaults.textButtonColors(
    contentColor = MaterialTheme.colorScheme.onPrimary,
)

private val LINE_SP = 13.sp
private const val LINE_ALPHA = 0.85f

@KalilPreviews
@Composable
private fun NextActionCardPreview() = KalilTheme {
    NextActionCard("Snap your lunch — the window closes at 14:00", "Snap", {})
}
