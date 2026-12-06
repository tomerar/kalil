package app.kalil.ui.today

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.health.SleepLine
import app.kalil.data.repo.DayClock
import app.kalil.health.HealthConnectSleep
import app.kalil.health.sleepLineMinutes
import app.kalil.ui.components.hoursMinutes
import app.kalil.ui.components.ltr
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * 012 FR-W34, W35 (T628): whether home shows the short-night line and with which minutes (null = no line). Driven by
 * `:core` `SleepLine.show`; the night comes from [HealthConnectSleep.night] (memory only). It changes nothing else.
 */
@HiltViewModel
class SleepLineViewModel
    @Inject
    constructor(
        private val sleep: HealthConnectSleep,
        private val clock: DayClock,
    ) : ViewModel() {
        /** Re-checks now and again at the next 14:00, when the line ends by itself. */
        private val ticks = flow {
            while (true) {
                emit(Unit)
                delay(msUntilNextEnd())
            }
        }

        private val dismissed = flow {
            sleep.loadDismissed()
            emitAll(sleep.dismissed)
        }

        val minutes: StateFlow<Int?> = combine(sleep.night, dismissed, ticks) { night, hidden, _ ->
            sleepLineMinutes(night, hidden, clock)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

        /** ✕: hidden for today's logical day (only the day is written, FR-W33). */
        fun dismiss() {
            viewModelScope.launch {
                runCatching { sleep.dismiss(LocalDate.parse(clock.stamp().logicalDay)) }
                    .onFailure { app.kalil.util.KLog.w("KalilHealth", "hide failed: ${it.javaClass.simpleName}") }
            }
        }

        private fun msUntilNextEnd(): Long {
            val zone = clock.zone()
            val now = Instant.ofEpochMilli(clock.nowMillis()).atZone(zone)
            var end = now.toLocalDate().atTime(SleepLine.UNTIL_MINUTE / MINUTES_PER_HOUR, 0).atZone(zone)
            if (!end.isAfter(now)) end = end.plusDays(1)
            return (end.toInstant().toEpochMilli() - now.toInstant().toEpochMilli()).coerceAtLeast(MIN_WAIT_MS)
        }

        private companion object {
            const val STOP_TIMEOUT = 5_000L
            const val MINUTES_PER_HOUR = 60
            const val MIN_WAIT_MS = 60_000L
        }
    }

/**
 * 012 FR-W34 (mockup 2): one quiet line under the header after a short night — a statement with ✕ „הסתר להיום“,
 * never a question, a grade or a number to fix. The time is one bidi-isolated run (P7); TalkBack reads the sentence,
 * then ✕.
 */
@Composable
fun SleepLineCard(minutes: Int, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.padding(horizontal = 16.dp).fillMaxWidth().testTag(SLEEP_LINE_TAG),
    ) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Bedtime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                stringResource(R.string.sleep_line, ltr(hoursMinutes(minutes))),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, stringResource(R.string.sleep_line_dismiss), Modifier.size(20.dp))
            }
        }
    }
}

const val SLEEP_LINE_TAG = "sleep_line"
