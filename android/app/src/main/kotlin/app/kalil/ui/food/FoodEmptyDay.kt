package app.kalil.ui.food

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.brand.EmptyBand
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleSize
import app.kalil.ui.components.KalilBubble
import app.kalil.ui.components.kind
import app.kalil.ui.theme.KalilMotion
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The empty page's two actions (A-24: each is an existing writer or door; this page writes nothing itself). */
class EmptyDayActions(
    /** „צלם ארוחה“: the D-71 photo now, details later — the same capture as the now card's „צלם לאחר כך“. */
    val onSnap: () -> Unit = {},
    /** „כמו אתמול בבוקר“: 006/T406 repeat-yesterday into BREAKFAST (journaled); null = yesterday had no breakfast. */
    val onLikeYesterday: (() -> Unit)? = null,
    /** „+ הוסף“: Add for this day (the same door as the „+“). */
    val onAdd: () -> Unit = {},
    /** „הערכה גסה“: the 008 close-day sheet with its rough sizes (P12). */
    val onRough: () -> Unit = {},
)

/**
 * 014 T680 (FR-V41, ux-flows §12): an empty Food day is never blank — the LARGE bubble of the time band, one sentence,
 * one line and two actions. It replaces 1.9.3's MEDIUM `empty_bubble` and the header bubble is dropped while it shows
 * (one per screen). Motion: the bubble pops in on the spatial spring, then floats; the text and buttons fade in 40 ms
 * apart — once per showing, nothing at all under reduce motion.
 */
@Composable
internal fun EmptyDayPage(band: EmptyBand, actions: EmptyDayActions, modifier: Modifier = Modifier) {
    // Reduce motion, and the golden harness (its rest pose, [LocalBubbleMotion]): everything is shown at once.
    val still = rememberReduceMotion() || !app.kalil.ui.components.LocalBubbleMotion.current
    var played by rememberSaveable { mutableStateOf(still) }
    val pop = remember { Animatable(if (played) 1f else 0f) }
    val parts = remember { List(PARTS) { Animatable(if (played) 1f else 0f) } }
    LaunchedEffect(Unit) {
        if (played) return@LaunchedEffect
        launch { pop.animateTo(1f, KalilMotion.Spatial.default()) }
        parts.forEachIndexed { i, a ->
            launch {
                delay(KalilMotion.staggerDelay(i + 1).toLong())
                a.animateTo(1f, KalilMotion.Effects.default())
            }
        }
        played = true
    }
    val (title, sub) = when (band) {
        EmptyBand.MORNING -> R.string.empty_morning to R.string.empty_morning_sub
        EmptyBand.NOON -> R.string.empty_noon to R.string.empty_noon_sub
        EmptyBand.EVENING -> R.string.empty_evening to R.string.empty_evening_sub
    }
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(EMPTY_DAY_TAG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.padding(bottom = 12.dp).graphicsLayer {
                scaleX = START_SCALE + (1 - START_SCALE) * pop.value
                scaleY = scaleX
                alpha = pop.value
            },
        ) {
            KalilBubble(band.mood.kind(BubbleKind.FOOD), BubbleSize.LARGE)
        }
        Text(
            stringResource(title),
            style = KalilTheme.type.cardTitle,
            textAlign = TextAlign.Center,
            modifier = Modifier.fade(parts[0].value).semantics { heading() },
        )
        Text(
            stringResource(sub),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fade(parts[0].value).padding(horizontal = 16.dp),
        )
        val (first, second) = when (band) {
            EmptyBand.MORNING -> snapButton(actions) to actions.onLikeYesterday?.let { like ->
                EmptyAction(R.string.empty_like_yesterday, like)
            }
            EmptyBand.NOON -> snapButton(actions) to EmptyAction(R.string.area_quick_add, actions.onAdd)
            EmptyBand.EVENING -> EmptyAction(R.string.empty_rough, actions.onRough) to
                EmptyAction(R.string.area_quick_add, actions.onAdd)
        }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = first.onClick,
                modifier = Modifier.fade(parts[1].value).fillMaxWidth().heightIn(min = BUTTON_HEIGHT),
            ) {
                if (first.photo) Icon(Icons.Rounded.AddAPhoto, null, Modifier.padding(end = 8.dp))
                Text(stringResource(first.label), style = MaterialTheme.typography.titleMedium)
            }
            second?.let { s ->
                Button(
                    onClick = s.onClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.fade(parts[2].value).fillMaxWidth().heightIn(min = BUTTON_HEIGHT),
                ) { Text(stringResource(s.label), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

private class EmptyAction(val label: Int, val onClick: () -> Unit, val photo: Boolean = false)

private fun snapButton(actions: EmptyDayActions) = EmptyAction(R.string.empty_snap, actions.onSnap, photo = true)

/** An effect, not a move: the stagger only fades (SC-V3 — nothing spatial under reduce motion, nothing at all here). */
private fun Modifier.fade(value: Float): Modifier = graphicsLayer { alpha = value }

const val EMPTY_DAY_TAG = "food_empty_day"
private const val PARTS = 3
private const val START_SCALE = 0.6f
private val BUTTON_HEIGHT = 56.dp
