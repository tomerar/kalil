package app.kalil.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.RestorePage
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.backup.BackupLine
import app.kalil.core.backup.BackupRow
import app.kalil.core.today.NoteRef
import app.kalil.core.today.TodayRules
import app.kalil.data.dao.ClaudeMessageDao
import app.kalil.data.repo.DayClock
import app.kalil.ui.components.isolate
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilShapeScale
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.FastHistoryRow
import app.kalil.ui.today.FastHistorySheet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

/** What More shows: Claude once it is set up (003 FR-E10), its unread mark, Medication while the module is on (P13). */
data class MoreUi(
    val claude: Boolean = false,
    val claudeUnread: Boolean = false,
    val med: Boolean = false,
    /** 014 T691 (A-8): a fasting plan is on → צום opens the fasting area (off → Settings › My day). */
    val fasting: Boolean = false,
)

/**
 * Every place More opens. The first eleven are the 1.9.3 rows in their 1.9.3 order ([moreItems], SC-V8 M1–M11); 014
 * T678 adds the backup row and „צומות קודמים“ (A-25, M12–M13).
 */
enum class MoreItem {
    CLAUDE,
    WATER,
    WEIGHT,
    MOVEMENT,
    MED,
    FASTING,
    CHANGES,
    DELETED,
    MY_FOODS,
    SETTINGS,
    ABOUT,
    BACKUP,
    PAST_FASTS,
}

/** The 1.9.3 places (ux §8 order): Claude once set up, Medication while the module is on. */
fun moreItems(ui: MoreUi): List<MoreItem> = MoreItem.entries.filter {
    when (it) {
        MoreItem.CLAUDE -> ui.claude
        MoreItem.MED -> ui.med
        MoreItem.BACKUP, MoreItem.PAST_FASTS -> false
        else -> true
    }
}

/**
 * 014 FR-V24 (ux §10): the tiles, 3×2 — שתייה, משקל, תנועה, צום (always, A-8), האוכל שלי, Claude (its 1.9.3
 * condition) — then „התרופה שלי“ while the module is on (P13, a neutral tile).
 */
fun moreTiles(ui: MoreUi): List<MoreItem> = listOfNotNull(
    MoreItem.WATER,
    MoreItem.WEIGHT,
    MoreItem.MOVEMENT,
    MoreItem.FASTING,
    MoreItem.MY_FOODS,
    MoreItem.CLAUDE.takeIf { ui.claude },
    MoreItem.MED.takeIf { ui.med },
)

/** 014 FR-V24 (ux §10): the list under the tiles. */
val MORE_ROWS = listOf(
    MoreItem.CHANGES,
    MoreItem.DELETED,
    MoreItem.PAST_FASTS,
    MoreItem.SETTINGS,
    MoreItem.BACKUP,
    MoreItem.ABOUT,
)

/** The Settings section a row opens: the backup row → Settings › Backup (A-25, Today's banner), הגדרות → the hub. */
fun settingsSection(item: MoreItem): String? =
    app.kalil.ui.navigation.SettingsSection.BACKUP.name.takeIf { item == MoreItem.BACKUP }

fun moreTag(item: MoreItem) = "more_${item.name.lowercase()}"

/**
 * 014 T683 (FR-V50): the tile → area shared element's key — the four areas and „התרופה שלי“; none for a place that is
 * not an area (צום while fasting is off opens Settings › My day, A-8).
 */
fun moreSharedKey(item: MoreItem, fastingOff: Boolean): String? = when (item) {
    MoreItem.WATER -> app.kalil.ui.navigation.SharedKeys.AREA_WATER
    MoreItem.WEIGHT -> app.kalil.ui.navigation.SharedKeys.AREA_WEIGHT
    MoreItem.MOVEMENT -> app.kalil.ui.navigation.SharedKeys.AREA_MOVEMENT
    MoreItem.FASTING -> app.kalil.ui.navigation.SharedKeys.AREA_FASTING.takeIf { !fastingOff }
    MoreItem.MED -> app.kalil.ui.navigation.SharedKeys.AREA_MED
    else -> null
}

private fun MoreItem.label(): Int = when (this) {
    MoreItem.CLAUDE -> R.string.more_claude
    MoreItem.WATER -> R.string.area_water
    MoreItem.WEIGHT -> R.string.area_weight
    MoreItem.MOVEMENT -> R.string.area_movement
    MoreItem.MED -> R.string.area_med
    MoreItem.FASTING -> R.string.more_fasting
    MoreItem.CHANGES -> R.string.more_recent_changes
    MoreItem.DELETED -> R.string.more_recently_deleted
    MoreItem.MY_FOODS -> R.string.more_my_foods
    MoreItem.SETTINGS -> R.string.more_settings
    MoreItem.ABOUT -> R.string.about_row
    MoreItem.BACKUP -> R.string.backup_row_title
    MoreItem.PAST_FASTS -> R.string.progress_past_fasts
}

private fun MoreItem.icon(): ImageVector = when (this) {
    MoreItem.CLAUDE -> Icons.Rounded.AutoAwesome
    MoreItem.WATER -> Icons.Rounded.WaterDrop
    MoreItem.WEIGHT -> Icons.Rounded.MonitorWeight
    MoreItem.MOVEMENT -> Icons.AutoMirrored.Rounded.DirectionsRun
    MoreItem.MED -> Icons.Rounded.Medication
    MoreItem.FASTING -> Icons.Rounded.Timer
    MoreItem.CHANGES -> Icons.Rounded.History
    MoreItem.DELETED -> Icons.Rounded.RestorePage
    MoreItem.MY_FOODS -> Icons.Rounded.Bookmarks
    MoreItem.SETTINGS -> Icons.Rounded.Settings
    MoreItem.ABOUT -> Icons.Rounded.Info
    MoreItem.BACKUP -> Icons.Rounded.VerifiedUser
    MoreItem.PAST_FASTS -> Icons.Rounded.DateRange
}

/** A tile's colours (FR-V24): the area roles; האוכל שלי the food roles; Claude brand mint; medication berry (016). */
private data class TileColors(val container: Color, val content: Color, val label: Color)

@Composable
private fun MoreItem.tileColors(): TileColors {
    val area = KalilTheme.area
    val roles = when (this) {
        MoreItem.WATER -> area.water
        MoreItem.WEIGHT -> area.weight
        MoreItem.MOVEMENT -> area.movement
        MoreItem.FASTING -> area.fasting
        MoreItem.MY_FOODS -> area.food
        MoreItem.MED -> area.med
        else -> null
    }
    val scheme = MaterialTheme.colorScheme
    return when {
        roles != null -> TileColors(roles.container, roles.onContainer, roles.text)
        this == MoreItem.CLAUDE -> TileColors(
            scheme.primaryContainer,
            scheme.onPrimaryContainer,
            scheme.onPrimaryContainer,
        )
        else -> TileColors(scheme.surfaceContainerHigh, scheme.onSurfaceVariant, scheme.onSurface)
    }
}

/**
 * 014 T678 (FR-V24, ux §10, A-1, A-8, A-25): the header with More's SETTINGS bubble, the tiles (3 per row; 2 from
 * font scale 1.5, A-20), then the list with „צומות קודמים“ (→ [FastHistorySheet] over More) and the backup row
 * ([backup]: Today's rule — broken → the `BackupBanner` style with „גבה עכשיו“; null = not read yet). Every tile and
 * row keeps its `more_<item>` tag and is one 48 dp+ tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    ui: MoreUi,
    backup: BackupLine? = null,
    fastHistory: List<FastHistoryRow> = emptyList(),
    /** 016 FR-MA02: the medication tile's live state (null = not read yet or the module is off). */
    medTile: app.kalil.ui.med.area.MedTileUi? = null,
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    onOpen: (MoreItem) -> Unit,
) {
    // 014 FR-V12 (D-104, A-1): the header bubble — the band with More's companion, SETTINGS. „התרופה שלי“ is a neutral
    // link (no dose data), so More keeps it with the medication module on.
    val bubble = app.kalil.ui.components.tabBubble(app.kalil.ui.components.BubbleKind.SETTINGS)
    var pastFasts by rememberSaveable { mutableStateOf(false) }
    if (pastFasts) FastHistorySheet(fastHistory, onDismiss = { pastFasts = false })
    val open: (MoreItem) -> Unit = { if (it == MoreItem.PAST_FASTS) pastFasts = true else onOpen(it) }
    val columns = if (LocalDensity.current.fontScale >= app.kalil.ui.components.STACK_FONT_SCALE) 2 else 3
    Scaffold(
        topBar = {
            app.kalil.ui.components.ScreenHeader(
                stringResource(R.string.more_title),
                bubble,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).testTag("more_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(TILE_GAP),
        ) {
            // 016 FR-MA02: the medication tile keeps its place after the others, as one full-width berry row.
            val tiles = moreTiles(ui)
            val grid = tiles.filter { it != MoreItem.MED }.chunked(columns)
            items(grid, key = { row -> row.joinToString { it.name } }) { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(TILE_GAP)) {
                    row.forEach { item ->
                        MoreTile(
                            item,
                            unread = item == MoreItem.CLAUDE && ui.claudeUnread,
                            off = item == MoreItem.FASTING && !ui.fasting,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) { open(item) }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (MoreItem.MED in tiles) {
                item(key = MoreItem.MED.name) {
                    app.kalil.ui.med.area.MedMoreTile(
                        medTile,
                        zone,
                        Modifier
                            .kalilShared(app.kalil.ui.navigation.SharedKeys.AREA_MED, area = true)
                            .testTag(moreTag(MoreItem.MED)),
                    ) { open(MoreItem.MED) }
                }
            }
            item(key = "rows") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = CardShape,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                ) {
                    Column {
                        MORE_ROWS.forEachIndexed { i, item ->
                            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            if (item ==
                                MoreItem.BACKUP
                            ) {
                                BackupRow(backup) { open(item) }
                            } else {
                                MoreRow(item) { open(item) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreTile(item: MoreItem, unread: Boolean, off: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(item.label())
    val spoken = if (unread) stringResource(R.string.more_claude_unread_cd) else label
    // A-8: fasting off → the tile still opens Settings › My day, and says „כבוי“.
    val state = if (off) stringResource(R.string.fasting_off) else null
    val colors = item.tileColors()
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = colors.container,
        modifier = modifier
            .let { m -> moreSharedKey(item, off)?.let { m.kalilShared(it, area = true) } ?: m }
            .heightIn(min = TILE_MIN)
            .testTag(moreTag(item)),
    ) {
        Column(
            Modifier
                .padding(14.dp)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    state?.let { stateDescription = it }
                    role = Role.Button
                },
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            BadgedBox(badge = { if (unread) Badge() }) {
                Icon(item.icon(), contentDescription = null, tint = colors.content, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.padding(top = 12.dp)) {
                app.kalil.ui.components.WholeWordText(
                    label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.label,
                )
                state?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.content) }
            }
        }
    }
}

/** A list row: the icon on a tonal square, the name, the forward chevron (About's icon in brand mint). */
@Composable
private fun MoreRow(item: MoreItem, onClick: () -> Unit) {
    val label = stringResource(item.label())
    Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.fillMaxWidth().testTag(moreTag(item))) {
        Row(
            Modifier
                .heightIn(min = ROW_MIN)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clearAndSetSemantics {
                    contentDescription = label
                    role = Role.Button
                },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIcon(item.icon(), mint = item == MoreItem.ABOUT)
            Text(
                label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            Chevron()
        }
    }
}

/**
 * FR-V24 / A-25: „גיבוי אחרון“ and when it ran; opens Settings › BACKUP. When Today's banner would show
 * ([BackupLine.broken]) the row takes the `BackupBanner` style with „גבה עכשיו“, which does the banner's action.
 */
@Composable
private fun BackupRow(line: BackupLine?, onOpen: () -> Unit) {
    val broken = line?.broken == true
    val scheme = MaterialTheme.colorScheme
    val title = stringResource(R.string.backup_row_title)
    val sub = line?.let { backupText(it) }
    Surface(
        onClick = onOpen,
        color = if (broken) scheme.errorContainer else Color.Transparent,
        contentColor = if (broken) scheme.onErrorContainer else scheme.onSurface,
        modifier = Modifier.fillMaxWidth().testTag(moreTag(MoreItem.BACKUP)),
    ) {
        val text: @Composable (Modifier) -> Unit = { m ->
            Row(
                m.clearAndSetSemantics {
                    contentDescription = listOfNotNull(title, sub).joinToString(", ")
                    role = Role.Button
                },
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (broken) {
                    Box(Modifier.size(ICON_BOX), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CloudOff, null, tint = scheme.onErrorContainer)
                    }
                } else {
                    RowIcon(MoreItem.BACKUP.icon(), mint = false)
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    sub?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (broken) scheme.onErrorContainer else scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (broken) {
            // The banner's words can be long (and 200 % text): „גבה עכשיו“ sits under them, at the end.
            Column(Modifier.heightIn(min = ROW_MIN).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp)) {
                text(Modifier.fillMaxWidth().padding(end = 8.dp))
                TextButton(onClick = onOpen, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.backup_now))
                }
            }
        } else {
            Row(
                Modifier.heightIn(min = ROW_MIN).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                text(Modifier.weight(1f))
                Chevron()
            }
        }
    }
}

@Composable
private fun backupText(line: BackupLine): String {
    val locale = LocalConfiguration.current.locales[0]
    return when (line) {
        BackupLine.Paused -> stringResource(R.string.backup_banner)
        is BackupLine.Stale -> pluralStringResource(R.plurals.backup_row_age, line.days, line.days)
        BackupLine.Never -> stringResource(R.string.backup_row_never)
        is BackupLine.Today -> stringResource(
            R.string.backup_last,
            isolate(DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(line.at))),
        )
        is BackupLine.Earlier ->
            isolate(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale).format(Date(line.at)))
    }
}

@Composable
private fun RowIcon(icon: ImageVector, mint: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(ICON_BOX).clip(KalilShapeScale.medium)
            .background(if (mint) scheme.primaryContainer else scheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (mint) scheme.onPrimaryContainer else scheme.onSurfaceVariant)
    }
}

@Composable
private fun Chevron() = Icon(
    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
    contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
)

private val TILE_GAP = 10.dp
private val TILE_MIN = 104.dp
private val ROW_MIN = 64.dp
private val ICON_BOX = 44.dp

/** The More tab with its data; 013 A-6: About opens „על קליל“ (AboutDest) like every other row. */
@Composable
fun MoreRoute(
    claudeVisible: Boolean,
    /** The item, and whether a fasting plan is on (A-8: צום's place depends on it). */
    onOpen: (MoreItem, Boolean) -> Unit,
    viewModel: MoreViewModel = hiltViewModel(),
    extras: MoreExtrasViewModel = hiltViewModel(),
    medTile: app.kalil.ui.med.area.MedTileViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val backup by extras.backup.collectAsStateWithLifecycle()
    val history by extras.fastHistory.collectAsStateWithLifecycle()
    val med by medTile.ui.collectAsStateWithLifecycle()
    // 016 A-31: the clock, zone and day start are read again when More comes back.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        medTile.refresh()
        onPauseOrDispose {}
    }
    MoreScreen(ui.copy(claude = claudeVisible), backup, history, med, medTile.zone()) { onOpen(it, ui.fasting) }
}

/**
 * 014 T678 (A-25): the backup row's line (Today's rule, [BackupAge.broken] via [BackupRow]) and the fast history
 * behind „צומות קודמים“ (the same rows as Progress and the fasting area). Read-only.
 */
@HiltViewModel
class MoreExtrasViewModel
    @Inject
    constructor(
        private val settings: app.kalil.data.settings.SettingsStore,
        habits: app.kalil.habits.HabitsRepository,
        private val clock: DayClock,
    ) : ViewModel() {
        /** Read again each time More shows (a stale backup is a matter of time, not of a change). */
        fun observeBackup(): Flow<BackupLine> = settings.settings.map { s ->
            BackupRow.line(
                folderChosen = s.backupFolderUri != null,
                failed = s.lastBackupError != null,
                lastBackupAt = s.lastBackupAt[app.kalil.data.settings.BackupLayer.FOLDER],
                nowMillis = clock.nowMillis(),
                zone = clock.zone(),
            )
        }

        val backup: StateFlow<BackupLine?> =
            observeBackup().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

        val fastHistory: StateFlow<List<FastHistoryRow>> =
            combine(habits.observePlan(), habits.observeFastLog()) { plan, logs ->
                app.kalil.ui.today.fastHistoryRows(plan, logs, clock.zone(), clock.nowMillis())
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

        private companion object {
            const val STOP_MS = 5_000L
        }
    }

@HiltViewModel
class MoreViewModel
    @Inject
    constructor(
        private val claudeMessages: ClaudeMessageDao,
        private val db: app.kalil.data.KalilDatabase,
        private val clock: DayClock,
    ) : ViewModel() {
        /** Claude's unread mark (the Today note's rule, DR-28) and the module switch; `claude` comes from the app. */
        fun observe(): Flow<MoreUi> = combine(
            claudeMessages.observeAll(),
            db.medSettingsDao().observe(),
            db.fastingConfigDao().observe(),
        ) { all, med, fasting ->
            val refs = all.map { NoteRef(it.id, it.type, it.state, it.deliverAt, it.expiresAt, it.title) }
            MoreUi(
                claudeUnread = TodayRules.latestUnread(refs, clock.nowMillis()) != null,
                med = med?.takeIf { it.deletedAt == null }?.enabled == true,
                // The plan's own rule (HabitsRepository.toPlan): a live row whose mode is not OFF.
                fasting = fasting?.takeIf { it.deletedAt == null }?.mode.let {
                    it != null && it != app.kalil.core.model.FastingMode.OFF
                },
            )
        }.distinctUntilChanged()

        val ui: StateFlow<MoreUi> = observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), MoreUi())

        private companion object {
            const val STOP_MS = 5_000L
        }
    }
