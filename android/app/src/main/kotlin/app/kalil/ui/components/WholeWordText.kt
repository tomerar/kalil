package app.kalil.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle

/**
 * 014 T684 (BUG-148): a short label whose words never break across lines. When a word would break (a 200 %
 * „My medication“ in a half-width tile became „medicatio / n“), the label steps down until it fits whole — never
 * below 12 sp (FR-V02). A plain layout pass, so it works inside rows measured by their intrinsic height.
 */
@Composable
fun WholeWordText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    val floor = (MIN_TEXT_SP / style.fontSize.value).coerceAtMost(1f)
    Text(
        text,
        style = style.copy(fontSize = style.fontSize * scale),
        color = color,
        modifier = modifier,
        onTextLayout = { layout ->
            if (scale > floor && breaksWord(layout)) scale = (scale * STEP).coerceAtLeast(floor)
        },
    )
}

/** True when a line ends inside a word (a letter or digit on both sides of the break). */
fun breaksWord(layout: TextLayoutResult): Boolean {
    val text = layout.layoutInput.text.text
    return (0 until layout.lineCount - 1).any { line ->
        val end = layout.getLineEnd(line)
        end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
    }
}

private const val STEP = 0.92f
