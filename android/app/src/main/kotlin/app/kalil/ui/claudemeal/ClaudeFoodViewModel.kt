package app.kalil.ui.claudemeal

import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.claude.ClaudeMealInbox
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** App-wide pieces of the Claude food flow (D-52): the one-time guide, "Paste from Claude", the Claude tab. */
@HiltViewModel
class ClaudeFoodViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val inbox: ClaudeMealInbox,
        private val clock: app.kalil.data.repo.DayClock,
        secrets: app.kalil.data.secrets.SecretStore,
    ) : ViewModel() {
        /** null until loaded — the first tap must not skip the guide by racing the read. */
        val guideSeen: StateFlow<Boolean?> = settings.claudeGuideSeen
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        /**
         * FR-E10 / DR-25 (P6): the Claude tab shows only when Claude really works — a repo, a key GitHub accepts, and
         * at least one review synced. Half set up = the setup card in Settings, never an empty tab.
         */
        val claudeConnected: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(
            settings.settings,
            secrets.observeIsSet(app.kalil.data.secrets.SecretKey.GITHUB_TOKEN),
            ::claudeTabVisible,
        ).stateIn(viewModelScope, SharingStarted.Eagerly, false)

        fun guideDone() = viewModelScope.launch { settings.setClaudeGuideSeen() }

        /** T460c: the instructions are in a Claude Project — Snap then only opens Claude (null until loaded). */
        val projectSetUp: StateFlow<Boolean?> = settings.claudeProjectSetUp
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        fun setProjectSetUp(on: Boolean) = viewModelScope.launch { settings.setClaudeProjectSetUp(on) }

        /** C-06: the meal he chose before leaving for Claude (null = by time). */
        fun mealHint(slot: String?, day: String? = null) {
            inbox.mealHint(slot, clock.nowMillis())
            inbox.dayHint(day, clock.nowMillis()) // T408: an earlier day from Today's ‹ day ›, else now
        }

        /** "הדבק מ-Claude": whatever is on the clipboard goes to the review screen, which says if it isn't a meal. */
        fun paste() {
            val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
            inbox.put(runCatching { clip?.getItemAt(0)?.coerceToText(context)?.toString() }.getOrNull().orEmpty())
        }
    }

/** DR-25: a repo, a stored key GitHub hasn't rejected, and at least one synced review. */
internal fun claudeTabVisible(s: app.kalil.data.settings.AppSettings, tokenSet: Boolean): Boolean =
    s.dataRepo != null &&
        tokenSet &&
        s.lastClaudeRunAt != null &&
        s.syncError != app.kalil.sync.SyncService.ERROR_UNAUTHORIZED
