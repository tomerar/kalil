package app.kalil.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.model.MealSlot
import app.kalil.core.today.SlotState
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.changes.forArea
import app.kalil.ui.components.EntryRow
import app.kalil.ui.components.EntryRowMenu
import app.kalil.ui.components.MealSlotSection
import app.kalil.ui.components.MealSlotState
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.itemAmountText
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.today.EntryUi
import app.kalil.ui.today.MealSectionUi
import app.kalil.ui.today.MoveCopyRequest
import app.kalil.ui.today.TodayEntryActions
import app.kalil.ui.today.UsualChip
import app.kalil.ui.today.UsualChipsUi
import app.kalil.ui.today.slotName
import coil3.compose.rememberAsyncImagePainter

/*
 * 011 T608 (FR-H20…H23, D-86): the meal sections, moved (not rewritten) out of Today — the Food area is their home.
 * Same behaviour and copy as 1.8: usual chips, „צלם לאחר כך“, „כמו אתמול“, the skipped line, the waiting-photo badge.
 */

@Composable
internal fun Meal(
    section: MealSectionUi,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    rows: MealRows,
    onCraving: (() -> Unit)? = null,
    pastDay: Boolean = false,
    highlightIds: Set<String> = emptySet(),
    /** FT2-02: a day ahead — no per-meal "+" (anything added from there goes to today, the card says so). */
    aheadDay: Boolean = false,
    usual: UsualChipsActions = UsualChipsActions(),
    /** 011 ux §13.6: on a past day, „העתק להיום“ copies this meal into the same meal today (one tap, journaled). */
    onCopyToToday: (() -> Unit)? = null,
    /** D-94 (T612a): a closed day — no „+ הוסף“, no chips; the list reads as it was closed. */
    locked: Boolean = false,
) {
    val context = LocalContext.current
    val undo = app.kalil.ui.changes.LocalUndoAction.current.forArea(app.kalil.core.journal.Area.FOOD)
    // 014 T673 (FR-V21, A-34): the meal now (today, open, nothing logged) is the timeline's now card — „צלם לאחר כך“,
    // „כרגיל · N“ and „+ הוסף“ in its body. Claude stays on the FAB's long-press and in Add.
    val nowCard = isNowCard(section, locked, pastDay, aheadDay, rows.selecting)
    val firstUsual = usual.ui?.chips?.firstOrNull()?.takeIf { nowCard }
    val addToMeal = { onCapture(CaptureMethod.FAVORITE, section.slot) }
    MealSlotSection(
        title = stringResource(slotName(section.slot)),
        // 014 T673: on the timeline the rail shows the meal's time; the heading keeps the name (never cut at 200 %).
        timeRange = "",
        kcal = section.kcal,
        state = if (locked) {
            MealSlotState.LOGGED
        } else if (nowCard) {
            MealSlotState.NOW
        } else {
            when (section.state) {
                SlotState.LOGGED -> MealSlotState.LOGGED
                SlotState.MISSED -> MealSlotState.MISSED
                // An open window without food offers "snap" right away, like a missed one.
                SlotState.NOW -> MealSlotState.MISSED
                SlotState.UPCOMING -> MealSlotState.UPCOMING
            }
        },
        badge = if (nowCard) ({ NowChip() }) else null,
        laterInline = true,
        now = {
            NowActions(
                section.slot,
                snap = rows.actions.onSnapNow,
                usual = firstUsual,
                usualActions = usual,
                onAdd = addToMeal,
            )
        },
        // An earlier day's "Add" stays manual entry for that day (re-audit E-10); today it is Claude.
        onSnap = { onCapture(if (pastDay) CaptureMethod.MANUAL else CaptureMethod.CLAUDE, section.slot) },
        // Re-audit E-10: on an earlier day the button adds a meal to that day — it says so.
        snapLabel = if (pastDay) stringResource(R.string.past_day_add_short) else null,
        footer = mealFooter(
            section,
            rows,
            if (locked) {
                null
            } else {
                mealChips(
                    section,
                    onCraving,
                    rows,
                    // The first usual food is the now card's „כרגיל · N“ (A-34); the others stay chips.
                    usual.ui?.chips.orEmpty().drop(if (firstUsual != null) 1 else 0),
                    usual,
                    snap = rows.actions.onSnapNow.takeIf {
                        !nowCard &&
                            !pastDay &&
                            !aheadDay &&
                            (section.state == SlotState.NOW || section.state == SlotState.MISSED)
                    },
                )
            },
        ),
        // T406: "+" adds to this meal (the add sheet with the meal chosen) — ≤ 2 taps with the row's "+" (P10).
        headerEnd = if (rows.selecting || aheadDay) {
            null
        } else {
            {
                val meal = stringResource(slotName(section.slot))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onCopyToToday != null && section.entries.isNotEmpty()) {
                        val copyCd = stringResource(R.string.copy_meal_today_cd, meal)
                        androidx.compose.material3.TextButton(
                            onClick = onCopyToToday,
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = copyCd },
                        ) { Text(stringResource(R.string.copy_meal_today)) }
                    }
                    // The now card's „+ הוסף“ carries the same label (one „Add to X“ per meal).
                    if (!locked && !nowCard) {
                        val cd = stringResource(R.string.add_to_meal_cd, meal)
                        IconButton(onClick = addToMeal) {
                            Icon(Icons.Rounded.Add, contentDescription = cd)
                        }
                    }
                }
            }
        },
        headerStart = if (rows.selecting && section.entries.isNotEmpty()) {
            {
                val name = stringResource(slotName(section.slot))
                val cd = stringResource(R.string.select_meal_cd, name)
                androidx.compose.material3.TriStateCheckbox(
                    state = rows.mealState(section),
                    onClick = { rows.actions.onToggleMeal(section.slot) },
                    modifier = Modifier.semantics { contentDescription = cd },
                )
            }
        } else {
            null
        },
    ) {
        section.entries.forEach { e ->
            if (e.itemRows) {
                // 012 T629 (FR-W50, FR-W54): a multi-item meal reads as its items under one light label.
                ItemRows(e, section.slot, rows, locked, undo, e.id in highlightIds)
                return@forEach
            }
            EntryRow(
                // 008 FR-E24: a photo without details reads „תמונה · 13:10“.
                name = e.name.ifBlank {
                    if (e.badge == app.kalil.ui.components.EntryBadge.PENDING) {
                        stringResource(R.string.pending_photo_name, e.time)
                    } else {
                        e.name
                    }
                },
                kcal = e.kcal,
                proteinG = e.proteinG,
                carbsG = e.carbsG,
                fatG = e.fatG,
                photo = app.kalil.food.PhotoStore.resolve(context.filesDir, e.photoPath)?.let {
                    rememberAsyncImagePainter(it)
                },
                badge = e.badge,
                onClick = { rows.click(e) },
                // The ⋮ or the TalkBack action (FR-H50: never a gesture); Undo in the change bar. D11-08: a closed
                // day's row has no delete — its ⋮ offers only reopen and, on a past day, copy to today.
                onDelete = if (locked) null else ({ rows.onDelete(e.id) }),
                menu = if (locked) rows.lockedMenu(e, section.slot) else rows.menuFor(e, section.slot),
                // T405: long-press = selection mode only (G22); a closed day's rows don't move or go (D-94).
                onLongClick = { if (!locked) rows.actions.onSelect(e.id) },
                selected = rows.selected(e),
                amount = if (e.qty != null) itemAmountText(e.qty, e.unit, e.grams) else null,
                undo = undo, // 011 A-29
                // Meal row → entry detail (shared element; reviews use the capture transform).
                modifier = if (e.needsReview) {
                    Modifier
                } else {
                    Modifier.kalilShared(
                        app.kalil.ui.navigation.SharedKeys.entry(e.id),
                    )
                }.highlighted(e.id in highlightIds),
            )
        }
    }
}

/**
 * 012 T629 (FR-W50…W54, ux §13.5, 011 mockup 4): a multi-item meal as one row per item under a light group label
 * („מ-Claude · 13:06“, A-20). Each row is keyed by its item id (A-9): a tap opens that item's editor, ⋮ and selection
 * act on the item. TalkBack reads the label, then each item („חומוס, 180 קלוריות, מ-Claude“). A closed day's rows
 * open read-only, as meal rows do (D-94).
 */
@Composable
private fun ItemRows(
    e: EntryUi,
    slot: MealSlot,
    rows: MealRows,
    locked: Boolean,
    undo: app.kalil.ui.changes.UndoAction?,
    highlight: Boolean,
) {
    val context = LocalContext.current
    val source = groupSource(e)
    Text(
        // P7: each part bidi-isolated — „מ-Claude“ must not take the time into its Latin run in Hebrew.
        if (source == null) {
            app.kalil.ui.components.isolate(e.time)
        } else {
            stringResource(
                R.string.entry_group_label,
                app.kalil.ui.components.isolate(source),
                app.kalil.ui.components.isolate(e.time),
            )
        },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp).testTag(GROUP_LABEL_TAG),
    )
    e.items.forEachIndexed { i, item ->
        val kcal = formatNumber(item.kcal)
        val spoken = if (source == null) {
            stringResource(R.string.item_row_cd_plain, item.name, kcal)
        } else {
            stringResource(R.string.item_row_cd, item.name, kcal, source)
        }
        EntryRow(
            name = item.name,
            kcal = item.kcal,
            proteinG = item.proteinG,
            carbsG = item.carbsG,
            fatG = item.fatG,
            // The meal's photo stays on its first row.
            photo = if (i == 0) {
                app.kalil.food.PhotoStore.resolve(context.filesDir, e.photoPath)?.let { rememberAsyncImagePainter(it) }
            } else {
                null
            },
            onClick = { rows.clickItem(e, item.id) },
            onDelete = if (locked) null else ({ rows.onDelete(item.id) }),
            menu = if (locked) rows.lockedMenu(e, slot, item.id) else rows.itemMenu(item.id, slot),
            onLongClick = { if (!locked) rows.actions.onSelect(item.id) },
            selected = rows.selectedItem(e, item.id),
            amount = itemAmountText(item.qty, item.unit, item.grams), // null when neither is known (PT-12)
            undo = undo,
            spoken = spoken,
            modifier = Modifier.testTag(ITEM_ROW_TAG).highlighted(highlight),
        )
    }
}

/** A-20: the label's source words — „מ-Claude“, „הועתק“, the My-foods meal's name — or null for the time only. */
@Composable
private fun groupSource(e: EntryUi): String? = when (e.group) {
    app.kalil.ui.today.GroupKind.CLAUDE -> stringResource(R.string.change_source_claude)
    app.kalil.ui.today.GroupKind.COPIED -> stringResource(R.string.group_copied)
    app.kalil.ui.today.GroupKind.MEAL -> e.groupName
    app.kalil.ui.today.GroupKind.TIME -> null
}

const val GROUP_LABEL_TAG = "food_group_label"
const val ITEM_ROW_TAG = "food_item_row"

/** 008 FR-E08: a skipped meal's quiet line above its chips. */
internal fun mealFooter(
    section: MealSectionUi,
    rows: MealRows,
    chips: (@Composable () -> Unit)?,
): (@Composable () -> Unit)? = if (section.skipped && !rows.selecting) {
    {
        SkippedLine(section.slot, rows.actions.onUnskip)
        chips?.invoke()
    }
} else {
    chips
}

/** The chips under a meal: "כמו אתמול" (T406, while yesterday's meal isn't copied yet) and "Craving something?". */
internal fun mealChips(
    section: MealSectionUi,
    onCraving: (() -> Unit)?,
    rows: MealRows,
    usualChips: List<UsualChip> = emptyList(),
    usual: UsualChipsActions = UsualChipsActions(),
    /** 008 FR-E20: the leading „צלם לאחר כך“ chip (today's NOW/MISSED meal); null = none. */
    snap: ((MealSlot) -> Unit)? = null,
): (@Composable () -> Unit)? {
    val again = section.yesterdayIds.isNotEmpty() && !rows.selecting
    val snapNow = snap.takeIf { !rows.selecting }
    val extra = onCraving != null || usualChips.isNotEmpty()
    if (!again && !extra && snapNow == null) return null
    return {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            snapNow?.let { SnapLaterChip(section.slot, it) }
            if (again) {
                val repeatCd = stringResource(R.string.repeat_add_cd)
                androidx.compose.material3.AssistChip(
                    onClick = { rows.actions.onSameAsYesterday(section.slot) },
                    label = {
                        val chip = if (rows.sameAsToday) R.string.same_as_today else R.string.same_as_yesterday
                        Text(stringResource(chip))
                    },
                    leadingIcon = { Icon(Icons.Rounded.Replay, null) },
                    // 007 FR-M28: TalkBack says what it does — „רשום כמו אתמול“
                    modifier = Modifier.heightIn(min = 48.dp).let { m ->
                        if (rows.sameAsToday) m else m.semantics { contentDescription = repeatCd }
                    },
                )
            }
            // 006 T506 (FR-B13): after "כמו אתמול", up to 3 usual foods — a tap logs the usual amount (Undo).
            usualChips.forEach { chip -> UsualFoodChip(chip, usual) }
            onCraving?.let { open ->
                androidx.compose.material3.AssistChip(
                    onClick = open,
                    label = { Text(stringResource(R.string.craving_chip)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

/** 008 FR-E08: a meal he said he didn't eat — a quiet „לא אכלת · בטל“ (the skip goes, with Undo). */
@Composable
internal fun SkippedLine(slot: MealSlot, onUnskip: (MealSlot) -> Unit) {
    val cd = stringResource(R.string.close_day_unskip_cd, stringResource(slotName(slot)))
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.close_day_skipped_line),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.material3.TextButton(
            onClick = { onUnskip(slot) },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
        ) { Text(stringResource(R.string.action_undo)) }
    }
}

/**
 * 008 FR-E20, A-8: „צלם לאחר כך“ — a photo now, details later. Its own icon (AddAPhoto), never the camera of
 * „צלם ב-Claude“; TalkBack says what happens: „צלם את ארוחת צהריים עכשיו, פרטים אחר כך“.
 */
@Composable
internal fun SnapLaterChip(slot: MealSlot, onSnap: (MealSlot) -> Unit) {
    val cd = stringResource(R.string.snap_later_cd, stringResource(slotName(slot)))
    androidx.compose.material3.AssistChip(
        onClick = { onSnap(slot) },
        label = { Text(stringResource(R.string.snap_later)) },
        leadingIcon = { Icon(Icons.Rounded.AddAPhoto, null) },
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
    )
}

/** 014 T673 (FR-V21): where a meal stands on the timeline (a closed day's empty meal reads as missed, D-94). */
internal fun timelineKind(
    section: MealSectionUi,
    locked: Boolean,
    pastDay: Boolean,
    aheadDay: Boolean,
    selecting: Boolean,
): TimelineKind = when {
    section.entries.isNotEmpty() -> TimelineKind.LOGGED
    isNowCard(section, locked, pastDay, aheadDay, selecting) -> TimelineKind.NOW
    !locked && section.state == SlotState.UPCOMING -> TimelineKind.LATER
    else -> TimelineKind.MISSED
}

/** 014 T673 (FR-V21): the meal now on today — open, nothing logged, not closed, not while selecting. */
internal fun isNowCard(
    section: MealSectionUi,
    locked: Boolean,
    pastDay: Boolean,
    aheadDay: Boolean,
    selecting: Boolean,
): Boolean = section.state == SlotState.NOW &&
    section.entries.isEmpty() &&
    !locked &&
    !pastDay &&
    !aheadDay &&
    !selecting

/**
 * 014 T673 (FR-V21, ux §2, A-34): the now card's three buttons, each 48 dp: „צלם לאחר כך“ (brand; the D-71 capture,
 * TalkBack `snap_later_cd`), „כרגיל · N“ (his first usual food for this meal, the usual chip's own label, menu and
 * TalkBack action) and „+ הוסף“ (Add for this meal, read „הוסף לצהריים“). At 200 % they wrap, never cut.
 */
@Composable
private fun NowActions(
    slot: MealSlot,
    snap: ((MealSlot) -> Unit)?,
    usual: UsualChip?,
    usualActions: UsualChipsActions,
    onAdd: () -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag(NOW_ACTIONS_TAG),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val meal = stringResource(slotName(slot))
        snap?.let { s ->
            val cd = stringResource(R.string.snap_later_cd, meal)
            androidx.compose.material3.Button(
                onClick = { s(slot) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
            ) {
                Icon(Icons.Rounded.AddAPhoto, null, Modifier.size(18.dp))
                Text(stringResource(R.string.snap_later), modifier = Modifier.padding(start = 8.dp))
            }
        }
        usual?.let { UsualFoodChip(it, usualActions, asButton = true) }
        val addCd = stringResource(R.string.add_to_meal_cd, meal)
        androidx.compose.material3.OutlinedButton(
            onClick = onAdd,
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = addCd },
        ) { Text(stringResource(R.string.area_quick_add)) }
    }
}

const val NOW_ACTIONS_TAG = "food_now_actions"

/** 006 T506: what Today shows and does with the usual-now chips. */
data class UsualChipsActions(
    val ui: UsualChipsUi? = null,
    val onLog: (UsualChip) -> Unit = {},
    val onDismiss: (UsualChip) -> Unit = {},
)

/**
 * "+ תפוח · 76" — a tap logs it; „אל תציע“ (A-10) by long-press, the TalkBack action, or the labelled ⋮ beside it
 * (T511: a 48 dp button of its own, never a small clickable inside the chip).
 */
@Composable
internal fun UsualFoodChip(
    chip: UsualChip,
    usual: UsualChipsActions,
    /** 014 T673: the now card's „כרגיל · N“ — a 48 dp track pill; the same label, menu and TalkBack action. */
    asButton: Boolean = false,
) {
    val kcal = "${app.kalil.ui.components.formatNumber(chip.kcal)} ${stringResource(R.string.unit_kcal)}"
    val spoken = stringResource(R.string.usual_chip_cd, chip.name, app.kalil.ui.components.formatNumber(chip.kcal))
    val dontSuggest = stringResource(R.string.add_food_dont_suggest)
    var menu by remember { mutableStateOf(false) }
    val shape = if (asButton) CircleShape else androidx.compose.material3.AssistChipDefaults.shape
    val fill = if (asButton) app.kalil.ui.theme.KalilTheme.area.food.track else MaterialTheme.colorScheme.surface
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
            // An assist chip's look (32 dp, outlined) with a long-press: AssistChip has no onLongClick.
            Surface(
                shape = shape,
                color = fill,
                border = if (asButton) {
                    null
                } else {
                    androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
                modifier = Modifier.minimumInteractiveComponentSize()
                    .clip(shape)
                    .combinedClickable(
                        onLongClickLabel = dontSuggest,
                        onLongClick = { menu = true },
                        onClick = { usual.onLog(chip) },
                    )
                    .semantics {
                        contentDescription = spoken
                        customActions = listOf(
                            androidx.compose.ui.semantics.CustomAccessibilityAction(dontSuggest) {
                                usual.onDismiss(chip)
                                true
                            },
                        )
                    },
            ) {
                Row(
                    Modifier.heightIn(min = if (asButton) 48.dp else 32.dp)
                        .padding(start = if (asButton) 16.dp else 8.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (asButton) {
                        Text(
                            stringResource(
                                R.string.usual_button,
                                app.kalil.ui.components.isolate(app.kalil.ui.components.formatNumber(chip.kcal)),
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                        )
                    } else {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("${chip.name} · $kcal", style = MaterialTheme.typography.labelLarge, maxLines = 2)
                    }
                }
            }
            androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(dontSuggest) },
                    onClick = {
                        menu = false
                        usual.onDismiss(chip)
                    },
                )
            }
        }
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Rounded.MoreVert, stringResource(R.string.pick_menu_cd, chip.name))
        }
    }
}

/**
 * T404/T405: what a meal row does — open (edit sheet), delete, the ⋮ Move/Copy picker and Duplicate; in selection mode
 * a tap toggles it instead, and the meal header gets a checkbox.
 */
internal class MealRows(
    val onOpen: (EntryUi) -> Unit,
    val onDelete: (String) -> Unit,
    val onPick: (MoveCopyRequest) -> Unit,
    val actions: TodayEntryActions,
    val selection: Set<String>,
    /** FT3-02: on a day ahead the chip copies today's meal ("Same as today"). */
    val sameAsToday: Boolean = false,
    /** D-94 (D11-08): reopens the shown closed day. */
    val onReopen: () -> Unit = {},
    /** D11-08: copies these entries into the same meal today; null when the shown day is today. */
    val copyToToday: ((List<String>, MealSlot) -> Unit)? = null,
    /** 012 T629 (FR-W51): an item row of a multi-item meal opens that item's editor. */
    val onOpenItem: (EntryUi, String) -> Unit = { e, _ -> onOpen(e) },
) {
    val selecting: Boolean get() = selection.isNotEmpty()

    fun click(e: EntryUi) = if (selecting) actions.onToggle(e.id) else onOpen(e)

    /** 012 T629: an item row — toggles its item while selecting, else opens the item's editor. */
    fun clickItem(e: EntryUi, itemId: String) = if (selecting) actions.onToggle(itemId) else onOpenItem(e, itemId)

    fun selected(e: EntryUi): Boolean? = if (selecting) e.id in selection else null

    /** An item row is selected by its own id (or with its whole meal). */
    fun selectedItem(e: EntryUi, itemId: String): Boolean? =
        if (selecting) itemId in selection || e.id in selection else null

    /** The meal header's checkbox state: all, some or none of its rows selected (012 T629: item rows count each). */
    fun mealState(section: MealSectionUi): androidx.compose.ui.state.ToggleableState {
        val rowIds = section.entries.flatMap { e -> e.rowIds.map { it to e.id } }
        val n = rowIds.count { (row, entry) -> row in selection || entry in selection }
        return when (n) {
            0 -> androidx.compose.ui.state.ToggleableState.Off
            rowIds.size -> androidx.compose.ui.state.ToggleableState.On
            else -> androidx.compose.ui.state.ToggleableState.Indeterminate
        }
    }

    /**
     * D11-08: a closed day's row — „פתח מחדש כדי לערוך“ and, on a past day, „העתק להיום“ (a waiting photo: reopen).
     * [rowId] = the item of an item row (012 T629), else the meal.
     */
    fun lockedMenu(e: EntryUi, slot: MealSlot, rowId: String = e.id): EntryRowMenu = EntryRowMenu(
        locked = true,
        onReopen = onReopen,
        onCopyToToday = copyToToday?.takeIf { !e.needsReview }?.let { copy -> { copy(listOf(rowId), slot) } },
    )

    /** 012 T629 (FR-W52): an item row's ⋮ — move, copy, duplicate and select act on the item. */
    fun itemMenu(itemId: String, slot: MealSlot): EntryRowMenu = EntryRowMenu(
        onMove = { onPick(MoveCopyRequest(listOf(itemId), copy = false, setOf(slot))) },
        onCopy = { onPick(MoveCopyRequest(listOf(itemId), copy = true, setOf(slot))) },
        onDuplicate = { actions.onDuplicate(itemId) },
        onSelect = { actions.onSelect(itemId) },
    )

    /** A meal still waiting for review only opens, deletes or is selected (it isn't counted, so it isn't copied). */
    fun menuFor(e: EntryUi, slot: MealSlot): EntryRowMenu = if (e.needsReview) {
        EntryRowMenu(onSelect = { actions.onSelect(e.id) })
    } else {
        EntryRowMenu(
            onMove = { onPick(MoveCopyRequest(listOf(e.id), copy = false, setOf(slot))) },
            onCopy = { onPick(MoveCopyRequest(listOf(e.id), copy = true, setOf(slot))) },
            onDuplicate = { actions.onDuplicate(e.id) },
            onSelect = { actions.onSelect(e.id) },
        )
    }
}

/** DR-35: a soft tint behind the entry just logged; it fades in and out (012 A-11: static with reduce motion). */
@Composable
internal fun Modifier.highlighted(on: Boolean): Modifier {
    val reduced = app.kalil.ui.theme.rememberReduceMotion()
    val target = if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    // 012 A-11: reduce motion = a static tint for the 2 s, no fade in or out.
    val animated by androidx.compose.animation.animateColorAsState(
        target,
        app.kalil.ui.theme.KalilMotion.fade(reduced),
        label = "highlight",
    )
    return background(if (reduced) target else animated, app.kalil.ui.theme.KalilShapeScale.medium)
}

internal fun hhmm(min: Int) = "%02d:%02d".format(min / MINUTES_PER_HOUR, min % MINUTES_PER_HOUR)

private const val MINUTES_PER_HOUR = 60
