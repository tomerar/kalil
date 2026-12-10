package app.kalil.ui.med.area

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTile
import app.kalil.ui.areas.AreaScaffold
import app.kalil.ui.components.AreaAction
import app.kalil.ui.components.isolate
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilShapeScale
import app.kalil.ui.theme.KalilTheme
import java.time.Instant
import java.time.format.DateTimeFormatter

/** Everything the page can do (each callback opens or writes; the route wires them). */
class MedAreaActions(
    val onBack: () -> Unit = {},
    val onOpenChanges: () -> Unit = {},
    val hero: MedHeroActions = MedHeroActions(),
    /** FR-MA43: the DUE pill. */
    val onMarkNow: () -> Unit = {},
    /** FR-MA13: LATE / EVE / A-26 — the mark sheet. */
    val onSheet: () -> Unit = {},
    val onFeel: () -> Unit = {},
    val onLearn: () -> Unit = {},
    val onTools: () -> Unit = {},
    val onAdd: () -> Unit = {},
    /** FR-MA31: a row's circle marks now; a tap on the row opens its sheet. */
    val onRowMark: (String) -> Unit = {},
    val onRow: (String) -> Unit = {},
    /** FR-MA32: an as-needed medication's „רשום מנה“. */
    val onLog: (String) -> Unit = {},
    val onFixNotifications: () -> Unit = {},
    /** FR-MA64: „קניתי עט“ / „קניתי חבילה“. */
    val onBought: (String) -> Unit = {},
    /** FR-MA74 / FR-MA80: the two „איך חישבתי“ sheets; FR-MA72: the level's table. */
    val onHowLevel: (LevelUi) -> Unit = {},
    val onHowWeight: () -> Unit = {},
    val onOpenTable: (LevelUi) -> Unit = {},
    /** plan §2.1: „הבנתי“ on the one-time level hint. */
    val onHideHint: () -> Unit = {},
    /** A-2: „הבנתי“ on the one-time „האזור התחדש“ line. */
    val onHideAreaNew: () -> Unit = {},
)

/**
 * 016 T730b (FR-MA10…MA13, FR-MA35): the area, in its fixed order — the notifications-off line, the hero, the other
 * medications, [extras] (the supply, low-intake and chart slots, T731–T733), the three rows „איך אתה מרגיש היום?“ ·
 * „ידע קצר“ · „כלים“, and the one bottom pill. The header carries the hero medication in one line and the ⋮ [menu].
 * No bubble (FR-MA05). The empty state (FR-MA35) shows the empty hero, „ידע קצר“ and „הוסף תרופה“ only.
 */
@Composable
fun MedAreaScreen(
    ui: MedAreaUi,
    actions: MedAreaActions,
    /** FR-MA81/MA90/MA92: today's answer (the row's subtitle), the low-intake line and the protein-gap rule. */
    feel: MedFeelUi = MedFeelUi(),
    notificationsOff: Boolean = false,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    menu: (@Composable () -> Unit)? = null,
    extras: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {},
    /** FR-MA45: the DUE pill's mark landed — it stays on screen, morphs and draws its ✓, then [onConfirmed]. */
    confirming: Boolean = false,
    onConfirmed: () -> Unit = {},
) {
    val roles = KalilTheme.area.med
    val pill = if (confirming) MedPill.MARK_NOW else ui.pill()
    val action = when (pill) {
        MedPill.MARK_NOW -> AreaAction(
            stringResource(R.string.medx_pp_due),
            roles,
            confirmed = confirming,
            onConfirmed = onConfirmed,
            onClick = actions.onMarkNow,
        )
        MedPill.SHEET_LATE -> AreaAction(stringResource(R.string.medx_pp_late), roles, onClick = actions.onSheet)
        MedPill.SHEET_EVE -> AreaAction(stringResource(R.string.medx_pp_eve), roles, onClick = actions.onSheet)
        MedPill.FEEL -> AreaAction(stringResource(R.string.medx_pp_feel), roles, tonal = true, onClick = actions.onFeel)
        MedPill.ADD -> AreaAction(stringResource(R.string.medx_empty_cta), roles, onClick = actions.onAdd)
    }
    AreaScaffold(
        R.string.area_med,
        actions.onBack,
        actions.onOpenChanges,
        snackbar,
        subtitle = subtitle(ui),
        action = action,
        menu = menu,
    ) {
        if (notificationsOff &&
            ui.hero != null
        ) {
            item(key = "notif_off") { NotificationsOff(actions.onFixNotifications) }
        }
        if (ui.areaNew) item(key = "area_new") { AreaNewLine(actions.onHideAreaNew) }
        val hero = ui.hero
        val asNeeded = ui.asNeeded
        item(key = "hero") {
            val shared = Modifier.padding(
                horizontal = 16.dp,
            ).kalilShared(app.kalil.ui.navigation.SharedKeys.AREA_MED, area = true)
            when {
                hero != null -> MedHero(hero, ui.now, ui.zone, ui.dayStartHour, actions.hero, shared)
                asNeeded != null -> AsNeededHero(asNeeded, ui, actions, shared)
                else -> EmptyHero(ui.allEnded, shared)
            }
        }
        if (hero != null || asNeeded != null) {
            if (ui.rows.isNotEmpty()) item(key = "rows") { MedRows(ui, actions) }
            if (ui.supply.isNotEmpty()) item(key = "supply") { SupplyLines(ui, actions.onBought) }
            feel.lowIntake?.let { line -> item(key = "low_intake") { LowIntakeLine(line) } }
            extras()
            if (ui.levelHint) {
                item(key = "level_hint") { LevelHintRow(actions.onHideHint, Modifier.padding(horizontal = 16.dp)) }
            }
            if (ui.charts.isNotEmpty()) {
                item(key = "chart") {
                    MedChartCard(
                        ui.charts,
                        ui.zone,
                        actions.onHowLevel,
                        actions.onHowWeight,
                        actions.onOpenTable,
                        Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
        item(key = "nav") {
            NavRows(
                empty = hero == null && asNeeded == null,
                feelSub = feel.hunger?.let { stringResource(R.string.medx_feel_row_done, it.toString()) }
                    ?: stringResource(R.string.medx_feel_row_sub),
                learnSub = stringResource(learnTitle(ui.learn.pick(feel.gap != null))),
                actions = actions,
            )
        }
    }
}

@Composable
private fun subtitle(ui: MedAreaUi): String? {
    val hero = ui.hero ?: return ui.asNeeded?.med?.let { isolate(it.name) }
    val f = HeroFormat(androidx.compose.ui.platform.LocalConfiguration.current.locales[0], ui.zone)
    val name = isolate(hero.med.name)
    val dose = isolate(hero.dose.text)
    val at = hero.state.dose?.at ?: hero.state.next?.at ?: return "$name · $dose"
    return if (hero.schedule == MedSchedule.DAILY) {
        stringResource(R.string.medx_sub_daily, name, dose, f.time(at))
    } else {
        stringResource(R.string.medx_sub_weekly, name, dose, f.day(at), f.time(at))
    }
}

/** FR-MA11 1: only while the phone blocks the reminders; „הפעל“ opens the system page. */
@Composable
internal fun NotificationsOff(onFix: () -> Unit, modifier: Modifier = Modifier.padding(horizontal = 16.dp)) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CardShape,
        modifier = modifier.fillMaxWidth().testTag(MED_NOTIF_OFF_TAG),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.NotificationsOff, null, Modifier.size(20.dp))
            Text(
                stringResource(R.string.medx_notif_off),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            TextButton(onClick = onFix, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.medx_notif_on))
            }
        }
    }
}

/**
 * FR-MA63…MA66: the quiet supply line(s) — counting only, never advice (no "order", no pharmacy, no link). The name
 * leads only when more than one medication is active.
 */
@Composable
private fun SupplyLines(ui: MedAreaUi, onBought: (String) -> Unit) {
    val roles = KalilTheme.area.med
    val named = ui.medications.count { it.endedDay == null } > 1
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag(MED_SUPPLY_TAG),
    ) {
        Column(Modifier.padding(vertical = 4.dp)) {
            ui.supply.forEach { s ->
                Row(
                    Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val line = supplyLine(s)
                    Text(
                        if (named) "${isolate(s.med.name)} · $line" else line,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                    )
                    if (s.canBuy) {
                        TextButton(
                            onClick = { onBought(s.med.id) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag(medBoughtTag(s.med.id)),
                        ) {
                            Text(
                                stringResource(
                                    if (s.med.form ==
                                        MedForm.INJECTION
                                    ) {
                                        R.string.medx_bought_pen
                                    } else {
                                        R.string.medx_bought_pack
                                    },
                                ),
                                color = roles.text,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A-15: a pen for an injection; pills or a pack otherwise. */
@Composable
internal fun supplyLine(s: SupplyUi): String = when {
    s.med.form == MedForm.INJECTION -> when (s.left) {
        0 -> stringResource(R.string.medx_supply_0)
        1 -> stringResource(R.string.medx_supply_1)
        else -> pluralStringResource(R.plurals.medx_supply_2, s.left, s.left)
    }
    s.left == 0 -> stringResource(R.string.medx_supply_pill_0)
    else -> pluralStringResource(R.plurals.medx_supply_pill_n, s.left, s.left)
}

/** FR-MA35 / A-3: no medication yet, or all ended. */
@Composable
private fun EmptyHero(ended: Boolean, modifier: Modifier) {
    val roles = KalilTheme.area.med
    Surface(
        color = roles.container,
        contentColor = roles.onContainer,
        shape = KalilShapeScale.extraLarge,
        modifier = modifier.fillMaxWidth().testTag(MED_HERO_TAG),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ended) Text(stringResource(R.string.medx_ended_all), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.medx_empty_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}

/** A-3: only as-needed medications — the first one as the hero, „רשום מנה“ and the last time. */
@Composable
private fun AsNeededHero(row: MedRowUi, ui: MedAreaUi, actions: MedAreaActions, modifier: Modifier) {
    val roles = KalilTheme.area.med
    Surface(
        color = roles.container,
        contentColor = roles.onContainer,
        shape = KalilShapeScale.extraLarge,
        modifier = modifier.fillMaxWidth().testTag(MED_HERO_TAG),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                isolate(row.med.name),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.semantics { heading() },
            )
            lastLine(row, ui)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Button(
                onClick = { actions.onLog(row.med.id) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = roles.button, contentColor = roles.onButton),
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.medx_row_log)) }
        }
    }
}

@Composable
private fun lastLine(row: MedRowUi, ui: MedAreaUi): String? = row.lastAt?.let { at ->
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val text = Instant.ofEpochMilli(at).atZone(ui.zone).format(DateTimeFormatter.ofPattern("EEEE d.M, HH:mm", locale))
    stringResource(R.string.medx_row_last, isolate(text))
}

/** FR-MA31…MA34: the other medications — name, its short line, and the 48 dp circle only when it can be marked now. */
@Composable
private fun MedRows(ui: MedAreaUi, actions: MedAreaActions) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag(MED_ROWS_TAG),
    ) {
        Column {
            ui.rows.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                MedRow(row, ui, actions)
            }
        }
    }
}

@Composable
private fun MedRow(row: MedRowUi, ui: MedAreaUi, actions: MedAreaActions) {
    val roles = KalilTheme.area.med
    val name = isolate(row.med.name)
    val line = if (row.schedule == MedSchedule.NONE) {
        lastLine(row, ui)
    } else {
        MedTile.line(row.state, row.schedule, ui.now, ui.zone)?.let { tileText(it, ui.zone) }
    }
    Surface(
        onClick = { actions.onRow(row.med.id) },
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().testTag(medRowTag(row.med.id)),
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.weight(1f).clearAndSetSemantics {
                    contentDescription = listOfNotNull(name, line).joinToString(", ")
                    role = Role.Button
                },
            ) {
                Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                line?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when {
                row.schedule == MedSchedule.NONE -> TextButton(
                    onClick = { actions.onLog(row.med.id) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.medx_row_log), color = roles.text) }
                row.markable -> {
                    val spoken = stringResource(R.string.medx_row_mark_a11y, name)
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .border(2.dp, roles.accent, CircleShape)
                            .testTag(medRowMarkTag(row.med.id))
                            .clickable { actions.onRowMark(row.med.id) }
                            .clearAndSetSemantics {
                                contentDescription = spoken
                                role = Role.Button
                            },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Check, null, tint = roles.accent) }
                }
            }
        }
    }
}

/** FR-MA90: the low-intake line, a quiet one-line card under the hero (never on Today or close-day). */
@Composable
private fun LowIntakeLine(line: app.kalil.med.LowIntakeLine) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
    ) {
        LowIntakeText(line, Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
    }
}

/** A-2 (assumed #8): the area's one-time line on its first 1.9.7 open, with „הבנתי“. */
@Composable
private fun AreaNewLine(onHide: () -> Unit) {
    Surface(
        color = KalilTheme.area.med.container,
        contentColor = KalilTheme.area.med.onContainer,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag(MED_AREA_NEW_TAG),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.medx_area_new),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            TextButton(onClick = onHide, modifier = Modifier.heightIn(min = 48.dp).testTag(MED_AREA_NEW_OK_TAG)) {
                Text(stringResource(R.string.medx_hint_ok))
            }
        }
    }
}

/** FR-MA11 7: the three rows (the empty state keeps only „ידע קצר“). */
@Composable
private fun NavRows(empty: Boolean, feelSub: String, learnSub: String, actions: MedAreaActions) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = CardShape,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
    ) {
        Column {
            if (!empty) {
                NavRow(
                    Icons.Rounded.SentimentSatisfied,
                    R.string.medx_feel_title,
                    feelSub,
                    MED_FEEL_TAG,
                    actions.onFeel,
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            NavRow(
                Icons.AutoMirrored.Rounded.MenuBook,
                R.string.medx_learn_title,
                learnSub,
                MED_LEARN_TAG,
                actions.onLearn,
            )
            if (!empty) {
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                NavRow(
                    Icons.Rounded.Apps,
                    R.string.medx_tools,
                    stringResource(R.string.medx_tools_sub),
                    MED_TOOLS_TAG,
                    actions.onTools,
                )
            }
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: Int, s: String, tag: String, onClick: () -> Unit) {
    val roles = KalilTheme.area.med
    val t = stringResource(title)
    Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp).clearAndSetSemantics {
                contentDescription = "$t, $s"
                role = Role.Button
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(44.dp).clip(KalilShapeScale.medium).background(roles.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = roles.onContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(t, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(s, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun medRowTag(id: String) = "med_row_$id"

fun medRowMarkTag(id: String) = "med_row_mark_$id"

const val MED_ROWS_TAG = "med_rows"
const val MED_NOTIF_OFF_TAG = "med_notif_off"
const val MED_FEEL_TAG = "med_row_feel"
const val MED_LEARN_TAG = "med_row_learn"
const val MED_TOOLS_TAG = "med_row_tools"
const val MED_AREA_NEW_TAG = "med_area_new"
const val MED_AREA_NEW_OK_TAG = "med_area_new_ok"

const val MED_SUPPLY_TAG = "med_supply"

fun medBoughtTag(id: String) = "med_bought_$id"
