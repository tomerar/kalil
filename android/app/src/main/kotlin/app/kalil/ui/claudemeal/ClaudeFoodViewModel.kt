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
import kotlinx.coroutines.flow.map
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
    ) : ViewModel() {
        /** null until loaded — the first tap must not skip the guide by racing the read. */
        val guideSeen: StateFlow<Boolean?> = settings.claudeGuideSeen
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

        /** Claude's data repo is set up (FR-E10: the Claude tab shows only then). */
        val claudeConnected: StateFlow<Boolean> = settings.settings.map { it.dataRepo != null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

        fun guideDone() = viewModelScope.launch { settings.setClaudeGuideSeen() }

        /** C-06: the meal he chose before leaving for Claude (null = by time). */
        fun mealHint(slot: String?) = inbox.mealHint(slot, clock.nowMillis())

        /** "הדבק מ-Claude": whatever is on the clipboard goes to the review screen, which says if it isn't a meal. */
        fun paste() {
            val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
            inbox.put(runCatching { clip?.getItemAt(0)?.coerceToText(context)?.toString() }.getOrNull().orEmpty())
        }
    }
