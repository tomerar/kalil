package app.kalil.ui.med.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.MedTileKind
import app.kalil.core.med.MedTileLine
import app.kalil.ui.components.STACK_FONT_SCALE
import app.kalil.ui.components.isolate
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 016 FR-MA02 (plan §4.3, A-21): More's medication tile, a full-width row after the other tiles (its 1.9.6 place,
 * screen-map row 33): the berry container, „טיפול תרופתי“, the hero's short state and, for a weekly hero, the 64 dp
 * ring. It never names a medication or a dose. At ≥ 150 % font the ring stacks under the words.
 */
@Composable
fun MedMoreTile(ui: MedTileUi?, zone: ZoneId, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val roles = KalilTheme.area.med
    val title = stringResource(R.string.area_med)
    val line = ui?.line?.let { tileText(it, zone) }
    val stacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = roles.container,
        modifier = modifier.fillMaxWidth().heightIn(min = TILE_MIN),
    ) {
        val words: @Composable (Modifier) -> Unit = { m ->
            // The sentence TalkBack reads (the Surface merges it); the ring adds nothing to it.
            Column(
                m.clearAndSetSemantics {
                    contentDescription = listOfNotNull(title, line).joinToString(", ")
                    role = Role.Button
                },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Medication, null, tint = roles.onContainer, modifier = Modifier.size(20.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium, color = roles.onContainer)
                }
                line?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = roles.text,
                    )
                }
            }
        }
        val ring: @Composable () -> Unit = {
            ui?.ring?.let {
                WeekRing(it, roles.accent, roles.track, Modifier.testTag("med_tile_ring"), size = TILE_RING)
            }
        }
        if (stacked) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                words(Modifier.fillMaxWidth())
                ring()
            }
        } else {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                words(Modifier.weight(1f))
                ring()
            }
        }
    }
}

/** FR-MA02 / A-21: the short line; times are HH:mm, the day its full weekday name, both bidi-isolated. */
@Composable
fun tileText(line: MedTileLine, zone: ZoneId): String {
    val locale = LocalConfiguration.current.locales[0]
    val at = line.at?.let { Instant.ofEpochMilli(it).atZone(zone) }
    val time = at?.let { isolate(it.format(DateTimeFormatter.ofPattern("HH:mm", locale))) }.orEmpty()
    return when (line.kind) {
        MedTileKind.TODAY -> stringResource(R.string.medx_tile_due, time)
        MedTileKind.TOMORROW -> stringResource(R.string.medx_tile_eve, time)
        MedTileKind.ON_DAY -> stringResource(
            R.string.medx_tile_next,
            at?.format(DateTimeFormatter.ofPattern("EEEE", locale)).orEmpty(),
            time,
        )
        MedTileKind.TAKEN -> stringResource(R.string.medx_tile_taken)
        MedTileKind.LATE -> stringResource(R.string.medx_tile_late)
        MedTileKind.SKIPPED_WEEK -> stringResource(R.string.medx_tile_skipped)
        MedTileKind.SKIPPED_TODAY -> stringResource(R.string.medx_tile_daily_skipped)
    }
}

private val TILE_MIN = 104.dp
