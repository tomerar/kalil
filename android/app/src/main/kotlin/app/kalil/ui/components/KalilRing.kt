package app.kalil.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReducedMotion

/**
 * Circular progress with center value + unit + caption (design-system §8).
 * [progress] may exceed 1: the overflow continues in [overflowColor] — the same accent at 40 % (014 FR-V01,
 * plan §1.1: over target is never another colour, never red). Fills from the start side (clockwise in LTR,
 * counter-clockwise in RTL).
 */
@Composable
fun KalilRing(
    progress: Float,
    value: String,
    unit: String,
    caption: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    color: Color = KalilTheme.data.calories,
    overflowColor: Color = color.copy(alpha = OVER_LAP_ALPHA),
    size: Dp = 200.dp,
    strokeWidth: Dp = 16.dp,
    /** Today's hero ring: the number is displayMedium, not scaled by the ring size (DR-B08). */
    hero: Boolean = false,
    /** 014 T666: the area's track (`KalilTheme.area.*.track`); the 1.9.3 neutral track by default. */
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    /** 014 T666: the hero number's style (`KalilTheme.type.heroNumber`), font scale capped so it stays ≤ 56 sp. */
    heroStyle: TextStyle? = null,
    /** 014 T666: false when the caller animates [progress] itself (the ring cluster's fill from 0 on open). */
    animate: Boolean = true,
) {
    val reduced = rememberReducedMotion()
    val target = progress.coerceAtLeast(0f)
    val spring by animateFloatAsState(target, KalilMotion.ringFill(reduced), label = "ring")
    val animated = if (animate) spring else target
    val track = trackColor
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        modifier = modifier.size(size).clearAndSetSemantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawProgressRing(animated, color, overflowColor, track, strokeWidth.toPx(), rtl)
        }
        // 014 T666: a small macro ring carries no text of its own (its name and grams sit beside it).
        if (value.isEmpty() && unit.isEmpty() && caption.isEmpty()) return@Box
        // Text inside a fixed-size ring scales with the ring and caps font scaling at 1.3×, so the
        // hero number never wraps or clips even at 200% font (§4); TalkBack reads the full sentence.
        val fontScale = LocalDensity.current.fontScale
        val cap = minOf(fontScale, MAX_RING_FONT_SCALE) / fontScale
        val factor = (size / 200.dp) * cap
        // DR-B08: the hero number is displayMedium (45/52, design-system v2 §H), font scale capped at 1.3×.
        val valueStyle = if (hero && heroStyle != null) {
            // FR-V20: the hero number grows with the font to 56 sp at most (40 × 1.4).
            val heroCap = minOf(fontScale, MAX_HERO_NUMBER_SP / heroStyle.fontSize.value) / fontScale
            // BUG-153: its line height follows the capped size (an sp line height kept growing with the font, 82 dp
            // at 200 %, taller than the room the caption leaves).
            heroStyle.copy(
                fontSize = heroStyle.fontSize * heroCap,
                lineHeight = (heroStyle.lineHeight.value / heroStyle.fontSize.value).em,
            )
        } else if (hero) {
            MaterialTheme.typography.displayMedium.let { it.copy(fontSize = it.fontSize * cap) }
        } else {
            // T684: the line height follows the size, so the autosize below can fit the number in a small ring.
            MaterialTheme.typography.displaySmall.let {
                it.copy(fontSize = it.fontSize * factor, lineHeight = (it.lineHeight.value / it.fontSize.value).em)
            }
        }
        // 014 FR-V02: the unit scales with the ring but never below 12 sp — as he sees it, capped like the ring's
        // other text (T684, BUG-147: an uncapped 12 sp floor made „kcal“ 24 sp at 200 % and pushed „820“ out of a
        // small ring).
        val unitFloor = MIN_TEXT_SP * cap
        val unitStyle = MaterialTheme.typography.labelSmall.let {
            val scaled = it.fontSize * factor
            it.copy(fontSize = if (scaled.value < unitFloor) unitFloor.sp else scaled)
        }
        // 014 T666 (FR-V02): the caption scales with the ring but never below 12 sp — not even to fit (autosize floor).
        // The floor is 12 sp as he sees it at his font size, capped like the ring's text (1.3×): at 200 % 12 × 1.3 on
        // screen, not 12 × 2 (that pushed „kcal left“ out of the ring).
        val floorSp = MIN_TEXT_SP * cap
        val captionStyle = MaterialTheme.typography.bodyMedium.let {
            val scaled = it.fontSize * factor
            // The line height follows the size (bodyMedium's 20 sp stayed 20 × font scale and overflowed the ring).
            it.copy(
                fontSize = if (scaled.value < floorSp) floorSp.sp else scaled,
                lineHeight = (it.lineHeight.value / it.fontSize.value).em,
            )
        }
        // N-12: an inner margin past the stroke, so "1,950 / 1,130" never touches it at 200 % text. FT-19: at least the
        // square that fits inside the circle — the caption sits low, where the ring curves in.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(maxOf(strokeWidth + RING_TEXT_MARGIN, size * INSCRIBED_INSET)),
        ) {
            // T684 (BUG-147): the number takes what the caption leaves (weighted, so measured after it) and shrinks to
            // fit — at 200 % „13:10“ and „6,240“ cut the caption or themselves in a small ring. T687 (BUG-153): the
            // hero too — at 200 % „8,049“ took the height and cut „kcal over the target“ to its first line.
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.weight(1f, fill = false)) {
                if (hero) {
                    // Measured after the unit, shrinking (never clipping) a long "+1,234" at 1.3× text.
                    androidx.compose.foundation.text.BasicText(
                        ltr(value),
                        style = valueStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        maxLines = 1,
                        softWrap = false,
                        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                            minFontSize = valueStyle.fontSize * MIN_HERO_SHRINK,
                            maxFontSize = valueStyle.fontSize,
                        ),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                } else {
                    androidx.compose.foundation.text.BasicText(
                        ltr(value),
                        style = valueStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        maxLines = 1,
                        softWrap = false,
                        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                            minFontSize = valueStyle.fontSize * MIN_HERO_SHRINK,
                            maxFontSize = valueStyle.fontSize,
                        ),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (unit.isNotEmpty()) {
                    Text(
                        unit,
                        style = unitStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                    )
                }
            }
            // FT-19: the caption and its fraction shrink to fit their lines (never clipped, never over the stroke).
            // P5-10 (BUG-087): the hero's caption may take three lines, so „over target — tomorrow we keep going“ wraps
            // instead of shrinking to ~8 sp; at large text it keeps a margin more, where the ring curves in under it.
            val large = fontScale >= STACK_FONT_SCALE
            androidx.compose.foundation.text.BasicText(
                caption,
                style = captionStyle.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                ),
                modifier = if (hero && large) Modifier.padding(horizontal = RING_TEXT_MARGIN) else Modifier,
                maxLines = if (hero) HERO_CAPTION_LINES else 2,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                    minFontSize = (captionStyle.fontSize * MIN_CAPTION_SHRINK).let {
                        if (it.value < floorSp) floorSp.sp else it
                    },
                    maxFontSize = captionStyle.fontSize,
                ),
            )
        }
    }
}

private const val MAX_RING_FONT_SCALE = 1.3f
private const val MIN_HERO_SHRINK = 0.6f
private const val MIN_CAPTION_SHRINK = 0.45f

/** 014 FR-V02: nothing below 12 sp — a ring's caption included (the autosize floor too). */
internal const val MIN_TEXT_SP = 12f

/** 014 FR-V20: the hero number's ceiling at large font. */
private const val MAX_HERO_NUMBER_SP = 56f
private const val HERO_CAPTION_LINES = 3

/**
 * FT-19: the text block's margin — the inscribed square's (1 − 1/√2) / 2 ≈ 0.146 plus room for the stroke, so the
 * caption's lower line (where the ring curves in most) never touches it.
 */
private const val INSCRIBED_INSET = 0.16f
private const val FULL_CIRCLE = 360f
private const val TOP_ANGLE = -90f

/** 014 FR-V01: the over-lap is the ring's own accent at 40 %. */
internal const val OVER_LAP_ALPHA = 0.4f

/** Draws track + progress (+ overflow lap). Shared by [KalilRing] and the ring cluster. */
internal fun DrawScope.drawProgressRing(
    progress: Float,
    color: Color,
    overflowColor: Color,
    track: Color,
    strokePx: Float,
    rtl: Boolean,
    inset: Float = 0f,
) {
    val pad = strokePx / 2 + inset
    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
    val topLeft = Offset(pad, pad)
    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
    val dir = if (rtl) -1f else 1f
    drawArc(track, 0f, FULL_CIRCLE, false, topLeft, arcSize, style = Stroke(strokePx))
    val first = progress.coerceAtMost(1f)
    if (first > 0f) drawArc(color, TOP_ANGLE, dir * FULL_CIRCLE * first, false, topLeft, arcSize, style = stroke)
    val over = (progress - 1f).coerceIn(0f, 1f)
    if (over > 0f) {
        // 014 FR-V01: the over-lap reads as a lighter lap of the same accent — drawn on the track, not on the arc.
        drawArc(track, TOP_ANGLE, dir * FULL_CIRCLE * over, false, topLeft, arcSize, style = stroke)
        drawArc(overflowColor, TOP_ANGLE, dir * FULL_CIRCLE * over, false, topLeft, arcSize, style = stroke)
    }
}

@KalilPreviews
@Composable
private fun KalilRingPreview() = KalilTheme {
    KalilRing(0.58f, "820", "kcal", "1,130 / 1,950", "820 kcal left of 1,950")
}

private val RING_TEXT_MARGIN = 8.dp
