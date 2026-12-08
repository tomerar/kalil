package app.kalil.ui.add

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.food.roundKcal
import app.kalil.core.model.MealSlot
import app.kalil.ui.components.countPulse
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.isolate
import app.kalil.ui.today.slotName

/**
 * The tray's actions: „סיום“, ✕ on an item, line 2's „בטל“ and (after quick calories) „שמור לאוכל שלי“; 012 T630: a tap
 * on an item edits it (FR-W60, A-32) and „סרוק עוד“ opens the scanner again (FR-W62).
 */
class TrayActions(
    val onDone: () -> Unit = {},
    val onRemove: (String) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onSaveQuick: (Double) -> Unit = {},
    val onEdit: (app.kalil.core.food.MealTray.Item) -> Unit = {},
    val onScanMore: () -> Unit = {},
)

/**
 * 011 T609 (FR-H31, ux §13.4): the meal tray above the keyboard — hidden until something was added. Collapsed:
 * „צהריים: נוספו 2 · 450 קק״ל“ + „סיום“, line 2 = the flow's last change with „בטל“. A tap expands it: the items with ✕
 * and the meal's whole total. It is not the change bar (the bar is hidden on this screen).
 */
@Composable
fun MealTray(tray: TrayUi, actions: TrayActions, modifier: Modifier = Modifier) {
    val summary = tray.summary
    if (summary == null && tray.last == null) return
    var open by rememberSaveable { mutableStateOf(false) }
    val meal = tray.slot?.let { stringResource(slotName(it)) }.orEmpty()
    // 014 T674 (FR-V31, §P MealTray amended): a floating 64 dp pill in ink above the keyboard / gesture inset, „סיום“
    // in mint; the same lines and actions as 1.9.3.
    val colors = MaterialTheme.colorScheme
    val reduced = app.kalil.ui.theme.rememberReduceMotion()
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
        color = colors.primary,
        contentColor = colors.onPrimary,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
            .windowInsetsPadding(
                androidx.compose.foundation.layout.WindowInsets.Companion.ime
                    .union(androidx.compose.foundation.layout.WindowInsets.Companion.navigationBars),
            )
            .padding(horizontal = 16.dp, vertical = 8.dp).testTag(TRAY_TAG),
    ) {
        Column(
            // SC-V3 (BUG-171): under reduce motion the tray takes its new size at once.
            Modifier.then(if (reduced) Modifier else Modifier.animateContentSize()).heightIn(min = 64.dp)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            // FR-W62: the tray's first action, on its own line (the meal's line stays whole at 200 %).
            if (summary != null) ScanMore(tray.scan, actions.onScanMore)
            if (summary != null) {
                val line = pluralStringResource(
                    R.plurals.tray_line,
                    summary.count,
                    meal,
                    summary.count,
                    formatNumber(summary.kcal),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).heightIn(min = 48.dp).clickable(
                            onClickLabel = stringResource(
                                if (open) R.string.tray_collapse_cd else R.string.tray_expand_cd,
                            ),
                        ) { open = !open }.semantics { liveRegion = LiveRegionMode.Polite },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (open) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess, null)
                        Text(
                            line,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            // 014 T671 (FR-V40): the tray count pulses on each save (the save moment inside Add).
                            modifier = Modifier.padding(start = 8.dp).countPulse(summary.count),
                        )
                    }
                    Button(
                        onClick = actions.onDone,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.tray_done))
                    }
                }
            }
            tray.last?.let { LastChange(it, actions) }
            if (open && summary != null) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                tray.items.forEach { item ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        // 012 T630 (FR-W60, A-32): one tap on the item edits it; ✕ stays.
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp).testTag(TRAY_ITEM_TAG).clickable(
                                onClickLabel = stringResource(R.string.action_edit),
                                role = androidx.compose.ui.semantics.Role.Button, // T634 R-10: TalkBack says "button"
                            ) { actions.onEdit(item) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                item.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${formatNumber(item.kcal.roundKcal())} ${stringResource(R.string.unit_kcal)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = trayQuiet(),
                            )
                        }
                        IconButton(onClick = { actions.onRemove(item.entryId) }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.tray_remove, item.name))
                        }
                    }
                }
                tray.mealKcal?.let { kcal ->
                    if (tray.slot != null && tray.slot != MealSlot.OTHER) {
                        Text(
                            stringResource(R.string.tray_meal_total, meal, formatNumber(kcal)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = trayQuiet(),
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 012 T630 (FR-W62): „סרוק עוד“ leads the tray for 10 s after each scan the flow logged ([scan] > 0 changed). T634 R-9
 * (WCAG 2.2.1): with TalkBack on it never times out — it stays until the flow ends or the next scan.
 */
@Composable
private fun ScanMore(scan: Int, onScanMore: () -> Unit) {
    if (scan <= 0) return
    var shown by androidx.compose.runtime.remember(scan) { mutableStateOf(true) }
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(scan) {
        if (app.kalil.ui.today.talkBackOn(context)) return@LaunchedEffect
        kotlinx.coroutines.delay(SCAN_MORE_MILLIS)
        shown = false
    }
    if (!shown) return
    androidx.compose.material3.FilledTonalButton(
        onClick = onScanMore,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(TRAY_SCAN_MORE_TAG),
    ) {
        Icon(Icons.Rounded.QrCodeScanner, null)
        Text(stringResource(R.string.tray_scan_more), maxLines = 1, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Line 2: „נוסף: <name> · בטל“, „הוסר: <name> · בטל“, or „נרשם 350 קק״ל · בטל · שמור לאוכל שלי“. */
@Composable
private fun LastChange(change: TrayChange, actions: TrayActions) {
    val quick = (change as? TrayChange.Added)?.quickKcal
    val text = when {
        quick != null -> stringResource(R.string.tray_quick, formatNumber(quick.roundKcal()))
        change is TrayChange.Removed -> stringResource(R.string.tray_removed, isolate(change.name))
        else -> stringResource(R.string.tray_added, isolate((change as TrayChange.Added).name))
    }
    Row(
        Modifier.fillMaxWidth().testTag(TRAY_LAST_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = trayQuiet(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (change.groupId != null) {
            TextButton(onClick = actions.onUndo, colors = onInk(), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_undo))
            }
        }
        if (quick != null) {
            TextButton(
                onClick = { actions.onSaveQuick(quick) },
                colors = onInk(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.quick_save_action))
            }
        }
    }
}

/** The tray's second-level text: its own content colour at 85 % (≥ 4.5:1 on ink in both themes). */
@Composable
private fun trayQuiet() = androidx.compose.material3.LocalContentColor.current.copy(alpha = QUIET_ALPHA)

/** Text buttons on the ink pill read in its content colour (the theme's text buttons are ink themselves). */
@Composable
private fun onInk() = androidx.compose.material3.ButtonDefaults.textButtonColors(
    contentColor = androidx.compose.material3.LocalContentColor.current,
)

private const val QUIET_ALPHA = 0.85f

const val TRAY_TAG = "meal_tray"
const val TRAY_LAST_TAG = "meal_tray_last"
const val TRAY_ITEM_TAG = "meal_tray_item"
const val TRAY_SCAN_MORE_TAG = "meal_tray_scan_more"

/** FR-W62: how long „סרוק עוד“ stays after a scan. */
const val SCAN_MORE_MILLIS = 10_000L
