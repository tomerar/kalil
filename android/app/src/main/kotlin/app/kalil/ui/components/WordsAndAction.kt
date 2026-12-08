package app.kalil.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** The words' share of the width below which the button goes under them (acceptance O-1). */
const val MIN_WORDS_SHARE = 0.6f

/** Test tags: the words' slot and the whole row (O-1 layout tests). */
const val WORDS_TAG = "words_beside_action"
const val WORDS_ROW_TAG = "words_and_action"

/**
 * Acceptance O-1 (owner 2026-12-08): words and one button on a card. The button sits beside the words while they keep
 * at least [MIN_WORDS_SHARE] of the width; otherwise it goes under them, at the end — the words never wrap a word per
 * line next to a long button („היום סגור ✓ · פתח מחדש“, „הוסף ארוחה ליום הזה“). The button's one-line width decides,
 * so the same rule holds at any width, font size and language. The words fill whatever width they get; the row
 * centres both vertically and keeps the modifier's minimum height.
 */
@Composable
fun WordsAndAction(
    words: @Composable () -> Unit,
    action: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = 12.dp,
    stackGap: Dp = 8.dp,
) {
    Layout(
        contents = listOf(
            { Box(Modifier.testTag(WORDS_TAG), propagateMinConstraints = true) { words() } },
            action,
        ),
        modifier = modifier.testTag(WORDS_ROW_TAG),
    ) { (wordsM, actionM), constraints ->
        // A card always has a width; unbounded (a horizontal scroller) keeps the words on one side.
        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            wordsM.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) } +
                actionM.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) } + gap.roundToPx()
        }
        val gapPx = gap.roundToPx()
        val actionWidth = actionM.maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
        val beside = actionM.isEmpty() || width - actionWidth - gapPx >= (width * MIN_WORDS_SHARE).roundToInt()
        val wordsWidth = if (beside && actionM.isNotEmpty()) width - actionWidth - gapPx else width
        val loose = Constraints(maxWidth = width, maxHeight = constraints.maxHeight)
        val actions = actionM.map { it.measure(loose) }
        val wordsP = wordsM.map {
            it.measure(Constraints(wordsWidth, wordsWidth, 0, constraints.maxHeight))
        }
        val wordsH = wordsP.maxOfOrNull { it.height } ?: 0
        val actionH = actions.maxOfOrNull { it.height } ?: 0
        if (beside) {
            val height = maxOf(wordsH, actionH, constraints.minHeight)
            layout(width, height) {
                wordsP.forEach { it.placeRelative(0, (height - it.height) / 2) }
                actions.forEach { it.placeRelative(width - it.width, (height - it.height) / 2) }
            }
        } else {
            val stackGapPx = stackGap.roundToPx()
            val content = wordsH + stackGapPx + actionH
            val height = maxOf(content, constraints.minHeight)
            val top = (height - content) / 2
            layout(width, height) {
                wordsP.forEach { it.placeRelative(0, top) }
                actions.forEach { it.placeRelative(width - it.width, top + wordsH + stackGapPx) }
            }
        }
    }
}
