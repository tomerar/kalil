package app.kalil.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.AreaRoles
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.KalilShapeScale
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * 014 T667 (FR-V20, D-86, plan §2 `AreaTile`, ux §1): a home tile in its area's container colour — name, value and a
 * caption, and **one quick action** of its own (a 48 dp pill; [filledAction] = the area's filled `button` role, else a
 * light pill in the area's text tone). The rest of the tile opens the area ([onOpen]). Corner 28, at least 120 dp
 * high; it grows with the text and never cuts it (A-20: at large font the pill goes under the caption).
 *
 * TalkBack reads the tile as one node, the 1.9.3 area card's sentence `a11y_area_card` („שתייה, 1.3 מתוך 2.5 ל׳. פותח
 * את שתייה“: [spoken]), and the pill as a second node with its own label (A-10). [sharedKey] = the tile → area shared
 * element (FR-V50), the same key as the area's [AreaHero].
 */
@Composable
fun AreaTile(
    roles: AreaRoles,
    title: String,
    spoken: String,
    onOpen: () -> Unit,
    action: AreaPill?,
    modifier: Modifier = Modifier,
    value: String? = null,
    caption: String? = null,
    filledAction: Boolean = false,
    sharedKey: String? = null,
    /** Drawn under the words, inside the tile's shape (the water wave); give it `Modifier.matchParentSize()`. */
    backdrop: (@Composable BoxScope.() -> Unit)? = null,
    /** A small picture in the value's place (the weight's 7-day line); decorative. */
    graphic: (@Composable () -> Unit)? = null,
) {
    val label = androidx.compose.ui.res.stringResource(app.kalil.R.string.a11y_area_card, title, spoken)
    val stacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    Surface(
        onClick = onOpen,
        shape = CardShape,
        color = roles.container,
        contentColor = roles.onContainer,
        modifier = modifier
            .let { m -> sharedKey?.let { m.kalilShared(it, area = true) } ?: m }
            .heightIn(min = TILE_MIN_HEIGHT)
            .testTag("area_card_$title")
            .semantics {
                contentDescription = label
                role = Role.Button
            },
    ) {
        Box(propagateMinConstraints = true) {
            backdrop?.invoke(this)
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // The words are read once, in the tile's sentence above.
                Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = roles.text,
                    )
                    value?.let { Text(it, style = KalilTheme.type.screenTitle, color = roles.text) }
                    graphic?.invoke()
                    if (value == null && graphic == null) caption?.let { Caption(it) }
                }
                val bottomCaption = caption.takeIf { value != null || graphic != null }
                val pill: @Composable () -> Unit = { action?.let { TilePill(it, roles, filledAction, stacked) } }
                if (stacked) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        bottomCaption?.let { Caption(it, Modifier.fillMaxWidth().clearAndSetSemantics {}) }
                        pill()
                    }
                } else if (bottomCaption != null || action != null) {
                    // BUG-137: beside a pill a caption broke inside its words („8,0/00“). The caption keeps its own
                    // width; when caption and pill do not fit on one line, the pill moves under it, at the end.
                    Layout(
                        content = {
                            Box(Modifier.clearAndSetSemantics {}) { bottomCaption?.let { Caption(it) } }
                            Box { pill() }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        measurePolicy = CaptionPillPolicy,
                    )
                }
            }
        }
    }
}

/**
 * BUG-137: caption at the start and pill at the end on one line while both fit whole; else the caption takes the
 * width and the pill goes under it, at the end. Intrinsics follow the same rule, so a 2×2 row (IntrinsicSize.Min)
 * is as tall as its tallest tile and never clips a pill (FlowRow under-reports its height when it wraps).
 */
private object CaptionPillPolicy : MeasurePolicy {
    private val gap = 8.dp

    private fun IntrinsicMeasureScope.oneLine(caption: IntrinsicMeasurable, pillWidth: Int, width: Int): Boolean =
        pillWidth == 0 || caption.maxIntrinsicWidth(Constraints.Infinity) + gap.roundToPx() + pillWidth <= width

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val (captionM, pillM) = measurables
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val pill = pillM.measure(loose)
        val width = constraints.maxWidth
        val gapPx = gap.roundToPx()
        return if (oneLine(captionM, pill.width, width)) {
            val caption = captionM.measure(loose.copy(maxWidth = (width - pill.width - gapPx).coerceAtLeast(0)))
            val height = maxOf(caption.height, pill.height)
            layout(width, height) {
                caption.placeRelative(0, (height - caption.height) / 2)
                pill.placeRelative(width - pill.width, (height - pill.height) / 2)
            }
        } else {
            val caption = captionM.measure(loose)
            val top = if (caption.height > 0) caption.height + gapPx else 0
            layout(width, top + pill.height) {
                caption.placeRelative(0, 0)
                pill.placeRelative(width - pill.width, top)
            }
        }
    }

    private fun IntrinsicMeasureScope.height(measurables: List<IntrinsicMeasurable>, width: Int): Int {
        val (caption, pill) = measurables
        val pillWidth = pill.maxIntrinsicWidth(Constraints.Infinity)
        val pillHeight = pill.maxIntrinsicHeight(pillWidth)
        return if (oneLine(caption, pillWidth, width)) {
            maxOf(caption.maxIntrinsicHeight((width - pillWidth - gap.roundToPx()).coerceAtLeast(0)), pillHeight)
        } else {
            val captionHeight = caption.maxIntrinsicHeight(width)
            (if (captionHeight > 0) captionHeight + gap.roundToPx() else 0) + pillHeight
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        height(measurables, width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        height(measurables, width)

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables.maxOf { it.minIntrinsicWidth(height) }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables.sumOf { it.maxIntrinsicWidth(height) } + gap.roundToPx()
}

/** Test seam (BUG-137): every caption's text layout, so a test can see where its lines break. Never set in the app. */
internal val LocalTileCaptionLayout = staticCompositionLocalOf<((String, TextLayoutResult) -> Unit)?> { null }

@Composable
private fun Caption(text: String, modifier: Modifier = Modifier) {
    val seam = LocalTileCaptionLayout.current
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = Int.MAX_VALUE,
        onTextLayout = { layout -> seam?.invoke(text, layout) },
    )
}

@Composable
private fun TilePill(pill: AreaPill, roles: AreaRoles, filled: Boolean, stacked: Boolean) {
    Button(
        onClick = pill.onClick,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (filled) roles.button else MaterialTheme.colorScheme.surface,
            contentColor = if (filled) roles.onButton else roles.text,
        ),
        modifier = Modifier.heightIn(min = 48.dp).let { m ->
            pill.description?.let { d -> m.semantics { contentDescription = d } } ?: m
        }.let { m -> pill.tag?.let { m.testTag(it) } ?: m },
    ) {
        Text(
            pill.label,
            fontWeight = FontWeight.Bold,
            maxLines = if (stacked) Int.MAX_VALUE else 1,
        )
    }
}

/**
 * Home's tiles in [columns] (A-20: `TodayLayout.columns`, one from font scale 1.5): two per row, each row as tall as
 * its tallest tile; a last tile alone spans the row (FR-V20: the weight tile while fasting is off). Gap 12.
 */
@Composable
fun AreaTileGrid(columns: Int, tiles: List<@Composable (Modifier) -> Unit>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
        if (columns <= 1) {
            tiles.forEach { it(Modifier.fillMaxWidth()) }
        } else {
            tiles.chunked(columns).forEach { row ->
                if (row.size == 1) {
                    row.single()(Modifier.fillMaxWidth())
                } else {
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
                    ) { row.forEach { it(Modifier.weight(1f).fillMaxHeight()) } }
                }
            }
        }
    }
}

/**
 * 014 T667 (plan §2 `AreaHero`, FR-V23): the hero of an area screen — its container colour, corner 40, the area's
 * on-container text. Water's glass, Weight's chart, Movement's ring and Fasting's clock go inside (T676, T677, T691).
 * [sharedKey] = the key of the home tile it opens from (FR-V50).
 */
@Composable
fun AreaHero(
    roles: AreaRoles,
    modifier: Modifier = Modifier,
    sharedKey: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = KalilShapeScale.hero,
        color = roles.container,
        contentColor = roles.onContainer,
        modifier = modifier.let { m -> sharedKey?.let { m.kalilShared(it, area = true) } ?: m }.fillMaxWidth(),
    ) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content) }
}

/**
 * The water wave (ux §1 / §6): the day's water as a level ([fraction] of the goal, 0…1) with a soft wave on top that
 * drifts over 4 s. The level rises with the value spring (`KalilMotion.value()`, no overshoot) and snaps under reduce
 * motion. The drift is an [IdleLoop]: no frames while off-screen, in the background, under reduce motion or in the
 * screenshot harness (014 plan §6, SC-V3). Decorative: the tile's sentence says the amount.
 */
@Composable
fun WaterWave(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    /**
     * 014 T684 (BUG-149): what is drawn again, clipped to the water — the glass's words in their on-the-wave colour,
     * so they read on the wave and above it. Decorative for TalkBack (the glass says the amount).
     */
    onWave: (@Composable () -> Unit)? = null,
) {
    val reduced = rememberReduceMotion()
    val level by animateFloatAsState(
        fraction.coerceIn(0f, 1f),
        if (reduced) snap() else KalilMotion.value(),
        label = "water level",
    )
    val loop = rememberIdleLoop(WAVE_CYCLE_MILLIS)
    Box(modifier.fillMaxSize().trackOnScreen(loop), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            if (level <= 0f) return@Canvas
            drawPath(wavePath(size, level, loop.phase, WAVE_AMPLITUDE.toPx()), color)
        }
        if (onWave != null) {
            Box(
                Modifier
                    .matchParentSize()
                    .clearAndSetSemantics { }
                    .drawWithContent {
                        if (level <= 0f) return@drawWithContent
                        clipPath(wavePath(size, level, loop.phase, WAVE_AMPLITUDE.toPx())) {
                            this@drawWithContent.drawContent()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { onWave() }
        }
    }
}

/** The water's outline: the level ([level] of the height) with a soft wave on top, shifted by [phase] (0…1). */
private fun wavePath(size: androidx.compose.ui.geometry.Size, level: Float, phase: Float, amplitude: Float): Path {
    val top = size.height * (1f - level) + amplitude
    val shift = phase * size.width
    return Path().apply {
        moveTo(0f, size.height)
        var x = 0f
        val step = size.width / WAVE_STEPS
        while (x <= size.width + step) {
            val y = top + amplitude * sin(2 * PI * (x + shift) / size.width).toFloat()
            lineTo(x, y)
            x += step
        }
        lineTo(size.width, size.height)
        close()
    }
}

/**
 * A small 7-day line (oldest → today, left → right in every language, R-02) of the days that have a value; nothing
 * when fewer than two days do. Decorative: the tile's sentence says the trend.
 */
@Composable
fun TileSparkline(values: List<Double?>, color: Color, modifier: Modifier = Modifier) {
    val points = values.withIndex().filter { it.value != null }
    if (points.size < 2) return
    Canvas(modifier.fillMaxWidth().height(SPARK_HEIGHT).padding(vertical = 4.dp)) {
        val min = points.minOf { it.value!! }
        val max = points.maxOf { it.value!! }
        val span = (max - min).takeIf { it > 0 } ?: 1.0
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val offsets = points.map { (i, v) ->
            Offset(i * stepX, (size.height * (1 - (v!! - min) / span)).toFloat())
        }
        val path = Path().apply {
            moveTo(offsets.first().x, offsets.first().y)
            offsets.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, color, style = Stroke(SPARK_STROKE.toPx(), cap = StrokeCap.Round))
    }
}

private val TILE_MIN_HEIGHT = 120.dp
private val TILE_GAP = 12.dp
private val WAVE_AMPLITUDE = 4.dp
private val SPARK_HEIGHT = 36.dp
private val SPARK_STROKE = 3.dp
private const val WAVE_STEPS = 24
private const val WAVE_CYCLE_MILLIS = 4_000L
