package app.kalil.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.RestorePage
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.today.NoteRef
import app.kalil.core.today.TodayRules
import app.kalil.data.dao.ClaudeMessageDao
import app.kalil.data.repo.DayClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What More shows: Claude once it is set up (003 FR-E10), its unread mark, Medication while the module is on (P13). */
data class MoreUi(
    val claude: Boolean = false,
    val claudeUnread: Boolean = false,
    val med: Boolean = false,
    /** 014 T691 (A-8): a fasting plan is on → צום opens the fasting area (off → Settings › My day). */
    val fasting: Boolean = false,
)

/** ux §8, in order. */
enum class MoreItem { CLAUDE, WATER, WEIGHT, MOVEMENT, MED, FASTING, CHANGES, DELETED, MY_FOODS, SETTINGS, ABOUT }

fun moreItems(ui: MoreUi): List<MoreItem> = MoreItem.entries.filter {
    when (it) {
        MoreItem.CLAUDE -> ui.claude
        MoreItem.MED -> ui.med
        else -> true
    }
}

fun moreTag(item: MoreItem) = "more_${item.name.lowercase()}"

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
}

/** ux §8: a plain list with icons; every row is one 48 dp+ tap that opens its place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(ui: MoreUi, onOpen: (MoreItem) -> Unit) {
    // 014 FR-V12 (D-104, A-1): the header bubble — the band with More's companion, SETTINGS. „התרופה שלי“ is a neutral
    // link (no dose data), so More keeps it with the medication module on.
    val bubble = app.kalil.ui.components.tabBubble(app.kalil.ui.components.BubbleKind.SETTINGS)
    Scaffold(
        topBar = {
            app.kalil.ui.components.ScreenHeader(
                stringResource(R.string.more_title),
                bubble,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("more_list")) {
            items(moreItems(ui), key = { it.name }) { item ->
                MoreRow(item, unread = item == MoreItem.CLAUDE && ui.claudeUnread) { onOpen(item) }
            }
        }
    }
}

@Composable
private fun MoreRow(item: MoreItem, unread: Boolean, onClick: () -> Unit) {
    val label = stringResource(item.label())
    val spoken = if (unread) stringResource(R.string.more_claude_unread_cd) else label
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(moreTag(item))) {
        Row(
            Modifier
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Button
                },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgedBox(badge = { if (unread) Badge() }) {
                Icon(item.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The More tab with its data; 013 A-6: About opens „על קליל“ (AboutDest) like every other row. */
@Composable
fun MoreRoute(
    claudeVisible: Boolean,
    /** The item, and whether a fasting plan is on (A-8: צום's place depends on it). */
    onOpen: (MoreItem, Boolean) -> Unit,
    viewModel: MoreViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    MoreScreen(ui.copy(claude = claudeVisible)) { onOpen(it, ui.fasting) }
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
