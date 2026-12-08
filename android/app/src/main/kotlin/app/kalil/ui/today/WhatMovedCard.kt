package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.sqlite.db.SimpleSQLiteQuery
import app.kalil.R
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.ui.components.formatNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * 011 T613 (FR-H60, A-16): whether home shows „מסך „היום“ התחדש“. Data is "from before 1.9" when a food, water, weight
 * or workout row is older than the moment this install first asked (an in-place update) — or than the last restore
 * (A-23 empties the journal) — and was never written through 1.9's journal. An empty fresh install has none: its first
 * writes are journaled. A "no" is remembered, so the first days' journal being pruned (30 days) can't turn it into a
 * "yes"; only a later restore asks again.
 */
class WhatMovedSource(
    private val db: KalilDatabase,
    private val local: DeviceLocalStore,
    private val clock: DayClock,
) {
    suspend fun shouldShow(): Boolean {
        if (local.whatMovedDone()) return false
        val now = clock.nowMillis()
        val from = local.whatMovedFrom(now)
        val restoredAt = local.journalResetAt()
        val none = local.whatMovedNoneAt()
        if (none != null && (restoredAt == null || restoredAt <= none)) return false
        val before = maxOf(from, restoredAt ?: 0L)
        return olderData(before).also { if (!it) local.markWhatMovedNone(now) }
    }

    suspend fun done() = local.markWhatMovedDone()

    // 011 review R5: Room refuses a query on the main thread (the view model starts this from Main).
    private suspend fun olderData(before: Long): Boolean = withContext(Dispatchers.IO) {
        val rows = USER_TABLES.joinToString(" UNION ALL ") { "SELECT id, createdAt, '$it' AS t FROM `$it`" }
        val sql = "SELECT 1 FROM ($rows) r WHERE r.createdAt < ? AND NOT EXISTS " +
            "(SELECT 1 FROM change_journal j WHERE j.tableName = r.t AND j.rowId = r.id) LIMIT 1"
        db.query(SimpleSQLiteQuery(sql, arrayOf(before))).use { it.moveToFirst() }
    }

    private companion object {
        val USER_TABLES = listOf("food_entry", "water_entry", "weight_entry", "workout_log")
    }
}

@HiltViewModel
class WhatMovedViewModel
    @Inject
    constructor(db: KalilDatabase, local: DeviceLocalStore, clock: DayClock) : ViewModel() {
        private val source = WhatMovedSource(db, local, clock)
        private val shown = MutableStateFlow(false)
        val show: StateFlow<Boolean> = shown.asStateFlow()

        init {
            viewModelScope.launch {
                shown.value = runCatching { source.shouldShow() }
                    .onFailure { app.kalil.util.KLog.w("WhatMoved", "what-moved check failed", it) }
                    .getOrDefault(false)
            }
        }

        fun done() {
            shown.value = false
            viewModelScope.launch { source.done() }
        }
    }

/**
 * ux §11: the one-time card at the top of home. „הבנתי“ ends it; „הראה לי“ turns it into three tips in place
 * (the area cards → the Food tab → the change bar), then ends it.
 * 014 T692 (FR-V51, A-11): in the frame [onShowMe] is given and „הראה לי“ starts the walk instead (the same three
 * tips, at their anchors); alone (no frame) the card keeps the in-place tips.
 */
@Composable
fun WhatMovedCard(onDone: () -> Unit, modifier: Modifier = Modifier, onShowMe: (() -> Unit)? = null) {
    var tip by rememberSaveable { mutableIntStateOf(0) } // 0 = the card, 1…3 = the tips
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag(WHAT_MOVED_TAG).semantics {
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val color = MaterialTheme.colorScheme.onTertiaryContainer
            if (tip == 0) {
                Text(
                    stringResource(R.string.moved_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(R.string.moved_body), style = MaterialTheme.typography.bodyMedium, color = color)
            } else {
                Text(
                    stringResource(R.string.coach_step, formatNumber(tip), formatNumber(TIPS)),
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                )
                Text(stringResource(TIP_TEXT[tip - 1]), style = MaterialTheme.typography.bodyMedium, color = color)
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
            ) {
                when {
                    tip == 0 -> {
                        TextButton(
                            onClick = { onShowMe?.invoke() ?: run { tip = 1 } },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.moved_show))
                        }
                        Button(onClick = onDone, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.moved_ok))
                        }
                    }
                    tip < TIPS -> Button(onClick = { tip++ }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.coach_next_tip))
                    }
                    else -> Button(onClick = onDone, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.coach_done))
                    }
                }
            }
        }
    }
}

const val WHAT_MOVED_TAG = "what_moved"
private const val TIPS = 3
private val TIP_TEXT = listOf(R.string.coach_1, R.string.coach_2, R.string.coach_3)
