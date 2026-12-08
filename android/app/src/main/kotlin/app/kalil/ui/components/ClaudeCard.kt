package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.claude.ChipArea
import app.kalil.core.claude.ClaudeChips
import app.kalil.core.claude.DataChip
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme

/** Structured body of a Claude message (contracts/data-repo-layout.md `card.kind`). */
@Immutable
sealed interface ClaudeCardBody {
    data class Diff(val rows: List<DiffRow>) : ClaudeCardBody

    data class Progress(val rows: List<ProgressRow>) : ClaudeCardBody

    data class Table(val header: List<String>, val rows: List<List<String>>) : ClaudeCardBody

    data class Checklist(val items: List<Pair<String, Boolean>>) : ClaudeCardBody
}

@Immutable
data class ProgressRow(val label: String, val value: Float, val goal: Float, val text: String)

enum class Feedback { UP, DOWN }

/** Claude message card: title, short body, structured card, quick replies, 👍/👎 (§8, FR-084). */
@Composable
fun ClaudeCard(
    title: String,
    body: String,
    time: String,
    modifier: Modifier = Modifier,
    card: ClaudeCardBody? = null,
    quickReplies: List<String> = emptyList(),
    onQuickReply: (String) -> Unit = {},
    feedback: Feedback? = null,
    onFeedback: (Feedback) -> Unit = {},
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = KalilTheme.data.claude, modifier = Modifier.size(20.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold).byContent(),
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp).weight(1f),
                )
                Text(
                    time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(markdownLite(body), style = MaterialTheme.typography.bodyLarge.byContent())
            // 014 T681 (FR-V42): up to three data chips from the card's own rows, above the card as 1.9.3 drew it
            // (its goals and other rows stay: the card keeps everything it has).
            val chips = dataChips(card)
            if (chips.isNotEmpty()) DataChips(chips)
            when (card) {
                is ClaudeCardBody.Diff -> DiffTable(card.rows)
                is ClaudeCardBody.Progress -> ProgressRows(card.rows)
                is ClaudeCardBody.Table -> TableBody(card)
                is ClaudeCardBody.Checklist -> ChecklistBody(card)
                null -> Unit
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickReplies.forEach { reply ->
                        AssistChip(onClick = { onQuickReply(reply) }, label = { Text(reply) })
                    }
                }
                IconToggleButton(checked = feedback == Feedback.UP, onCheckedChange = { onFeedback(Feedback.UP) }) {
                    Icon(Icons.Rounded.ThumbUp, stringResource(R.string.feedback_up))
                }
                IconToggleButton(checked = feedback == Feedback.DOWN, onCheckedChange = { onFeedback(Feedback.DOWN) }) {
                    Icon(Icons.Rounded.ThumbDown, stringResource(R.string.feedback_down))
                }
            }
        }
    }
}

/** FR-V42: chips only from what the card carries — a progress row's shown value, a table row's second cell. */
private fun dataChips(card: ClaudeCardBody?): List<DataChip> = when (card) {
    is ClaudeCardBody.Progress -> ClaudeChips.of(card.rows.map { it.label to it.text.substringBefore(" / ") })
    is ClaudeCardBody.Table -> ClaudeChips.of(card.rows.map { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } })
    else -> emptyList()
}

/** FR-V42: each chip in its area's container, the label above the value in the area's text tone; one TalkBack node. */
@Composable
private fun DataChips(chips: List<DataChip>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        chips.forEach { chip ->
            val roles = KalilTheme.area.of(chip.area)
            val value = ltr(chip.value)
            val cd = stringResource(R.string.a11y_label_value, chip.label, value)
            Surface(
                shape = DATA_CHIP_SHAPE,
                color = roles.container,
                modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = cd },
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        chip.label,
                        style = MaterialTheme.typography.labelLarge.byContent(),
                        color = roles.onContainer,
                        maxLines = 2,
                    )
                    Text(
                        value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = roles.text,
                    )
                }
            }
        }
    }
}

/** FR-V42: Kalil's area roles for a chip's area (protein is Food's, P17). */
private fun app.kalil.ui.theme.KalilAreaColors.of(area: ChipArea) = when (area) {
    ChipArea.FOOD -> food
    ChipArea.WATER -> water
    ChipArea.WEIGHT -> weight
    ChipArea.MOVEMENT -> movement
    ChipArea.FASTING -> fasting
}

private val DATA_CHIP_SHAPE = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)

@Composable
private fun ProgressRows(rows: List<ProgressRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            val cd = stringResource(R.string.a11y_label_value, row.label, row.text)
            Column(Modifier.semantics(mergeDescendants = true) { contentDescription = cd }) {
                Row {
                    Text(row.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(ltr(row.text), style = MaterialTheme.typography.bodyMedium)
                }
                LinearProgressIndicator(
                    progress = { if (row.goal > 0f) (row.value / row.goal).coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    color = KalilTheme.data.claude,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

@Composable
private fun TableBody(table: ClaudeCardBody.Table) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val hasHeader = table.header.isNotEmpty()
        (if (hasHeader) listOf(table.header) + table.rows else table.rows).forEachIndexed { i, cells ->
            Row(Modifier.fillMaxWidth()) {
                cells.forEach { cell ->
                    Text(
                        cell,
                        style = if (hasHeader && i == 0) {
                            MaterialTheme.typography.labelLarge
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistBody(list: ClaudeCardBody.Checklist) {
    val done = stringResource(R.string.checklist_done)
    val open = stringResource(R.string.checklist_open)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        list.items.forEach { (text, checked) ->
            val cd = stringResource(R.string.a11y_pair, text, if (checked) done else open)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription =
                        "$text, ${if (checked) done else open}"
                },
            ) {
                Icon(
                    if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    null,
                    tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium.byContent(),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@KalilPreviews
@Composable
private fun ClaudeCardPreview() = KalilTheme {
    ClaudeCard(
        "Daily summary",
        "Great protein day. Tomorrow: water before lunch.",
        "23:00",
        card = ClaudeCardBody.Progress(
            listOf(
                ProgressRow("Calories", 1820f, 1950f, "1,820 / 1,950"),
                ProgressRow("Water", 2250f, 2500f, "2,250 / 2,500"),
            ),
        ),
        quickReplies = listOf("Thanks", "Plan dinner"),
    )
}
