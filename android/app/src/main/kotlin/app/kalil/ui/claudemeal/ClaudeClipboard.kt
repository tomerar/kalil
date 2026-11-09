package app.kalil.ui.claudemeal

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.claude.ClaudeMealParse
import app.kalil.core.claude.ClaudeMealParser
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 003 T352: when Kalil comes to the front with a Claude meal on the clipboard that wasn't imported (or
 * declined) yet, a banner offers to import it. Never saves by itself. Only a new clip is read (its timestamp),
 * so Android's "Kalil pasted from your clipboard" note shows once per copy, not on every return.
 */
@HiltViewModel
class ClaudeClipboardViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val inbox: ClaudeMealInbox,
        private val clock: DayClock,
    ) : ViewModel() {
        private val _offer = MutableStateFlow<Offer?>(null)
        val offer: StateFlow<Offer?> = _offer.asStateFlow()
        private var lastClip: Long? = null

        data class Offer(val text: String, val fingerprint: String)

        private val clipboard get() = context.getSystemService(ClipboardManager::class.java)

        /** Called when the window gets focus (Android only lets a focused app read the clipboard). */
        fun check() = viewModelScope.launch {
            val clip = clipboard ?: return@launch
            val description = clip.primaryClipDescription ?: return@launch
            val stamp = description.timestamp
            if (stamp == lastClip) return@launch
            lastClip = stamp
            // Review M5: only plain text, never a clip another app marked sensitive (passwords, codes).
            if (!description.hasMimeType("text/*") || description.extras?.getBoolean(SENSITIVE) == true) return@launch
            val text = runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString() }.getOrNull()
                ?.takeIf { ClaudeMealParser.mayContain(it) } ?: return@launch
            val meal = ClaudeMealParser.parse(text) as? ClaudeMealParse.Meal ?: return@launch
            val known = settings.legacyClaudeImported(clock.nowMillis()) + settings.claudeDismissed()
            _offer.value = if (meal.fingerprint in known) null else Offer(text, meal.fingerprint)
        }

        private companion object {
            const val SENSITIVE = "android.content.extra.IS_SENSITIVE" // ClipDescription.EXTRA_IS_SENSITIVE (API 33)
        }

        /** "ייבא": hands the answer to the review screen. */
        fun accept(): Boolean {
            val o = _offer.value ?: return false
            inbox.put(o.text)
            _offer.value = null
            return true
        }

        /** "לא": never offered again for this meal. */
        fun decline() = viewModelScope.launch {
            val o = _offer.value ?: return@launch
            _offer.value = null
            settings.dismissClaudeMeal(o.fingerprint, clock.nowMillis())
        }

        /** The import came another way (Share, paste) — the banner for it goes away. */
        fun clear() {
            _offer.value = null
        }
    }

/** The banner above Today (T352): [ייבא] [לא]. Checks the clipboard each time Kalil gets focus. */
@Composable
fun ClaudeClipboardBanner(onImport: () -> Unit, viewModel: ClaudeClipboardViewModel = hiltViewModel()) {
    val window = LocalWindowInfo.current
    LaunchedEffect(window) {
        snapshotFlow { window.isWindowFocused }.filter { it }.collect { viewModel.check() }
    }
    val offer by viewModel.offer.collectAsStateWithLifecycle()
    if (offer == null) return
    ClipboardOffer(onImport = { if (viewModel.accept()) onImport() }, onDecline = { viewModel.decline() })
}

@Composable
fun ClipboardOffer(onImport: () -> Unit, onDecline: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.claude_clip_banner), style = MaterialTheme.typography.bodyLarge)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDecline, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.claude_clip_no))
                }
                Button(onClick = onImport, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.claude_clip_import))
                }
            }
        }
    }
}
