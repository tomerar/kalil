package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.core.brand.BubbleEvent
import app.kalil.core.brand.BubbleMood
import app.kalil.core.brand.BubbleMoods
import app.kalil.core.logicalday.LogicalDay
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 014 T665 (FR-V12, D-104): one header for the four tabs — the HEADER bubble (56 dp) at the start side, the title
 * (26/800, a heading) and a subtitle, with up to two actions (Today keeps its 1.9.3 controls, A-4) at the end. At a
 * font scale ≥ 1.5 the title gets its own full-width row under the bubble and the actions (nothing squeezed, P5).
 * [bubble] null = no bubble: medication, the low-intake line, another bubble on screen (FR-V12).
 */
@Composable
fun ScreenHeader(
    title: String,
    bubble: BubbleKind?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 4.dp, top = 8.dp),
    subtitle: (@Composable () -> Unit)? = null,
    /** Full-width rows under the title row (Today's day switch and chips, A-4). */
    below: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val large = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    val titleText: @Composable (Modifier) -> Unit = { m ->
        Text(
            title,
            style = KalilTheme.type.screenTitle.copy(lineBreak = LineBreak.Heading),
            modifier = m.semantics { heading() },
        )
    }
    val sub: @Composable () -> Unit = {
        if (subtitle != null) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(fontSize = SUBTITLE_SP)) { subtitle() }
        }
    }
    Column(modifier.fillMaxWidth().padding(contentPadding)) {
        if (large) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                bubble?.let { KalilBubble(it, BubbleSize.HEADER, Modifier.saveHop()) }
                Spacer(Modifier.weight(1f))
                actions()
            }
            titleText(Modifier.padding(top = 4.dp, end = 12.dp))
            sub()
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                bubble?.let { KalilBubble(it, BubbleSize.HEADER, Modifier.saveHop()) }
                Column(Modifier.weight(1f)) {
                    titleText(Modifier)
                    sub()
                }
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        }
        below?.invoke()
    }
}

/** What the header bubble's band reads (FR-V13): the local minute, the logical day's start, the close-day time. */
@Immutable
data class BubbleClock(
    val minuteOfDay: Int,
    val dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    val closeDayMinute: Int? = BubbleMoods.DEFAULT_CLOSE_MINUTE,
)

/**
 * The app provides the real clock ([ProvideBubbleClock]); previews, screenshots and screen tests read 12:30 — the
 * companion band — so goldens never depend on the hour they run at.
 */
val LocalBubbleClock = compositionLocalOf { BubbleClock(PREVIEW_MINUTE) }

/** FR-V13 / plan §5: COMPANION is the screen's own kind; every other mood is its own picture. */
fun BubbleMood.kind(companion: BubbleKind): BubbleKind = when (this) {
    BubbleMood.MORNING -> BubbleKind.MORNING
    BubbleMood.COMPANION -> companion
    BubbleMood.SLEEPY -> BubbleKind.SLEEPY
    BubbleMood.NICE_JOB -> BubbleKind.NICE_JOB
    BubbleMood.CLOSED -> BubbleKind.CLOSED
    BubbleMood.THINKING -> BubbleKind.THINKING
}

/**
 * A tab's header bubble now: the band of [LocalBubbleClock] with the tab's [companion], or [event] — by default the
 * save moment's one-shot (014 T671, FR-V40: NICE_JOB after a logging save, CLOSED after a closed day; none under
 * reduce motion). The bubble never reads a value (SC-V5).
 */
@Composable
fun tabBubble(companion: BubbleKind, event: BubbleEvent? = saveMomentBubble()): BubbleKind {
    val c = LocalBubbleClock.current
    return BubbleMoods.of(c.minuteOfDay, c.dayStartHour, c.closeDayMinute, event).kind(companion)
}

/**
 * The bands' inputs (FR-V13): the local minute, the logical day's start (profile) and the close-day minute
 * (reminders), read once a minute while a screen collects it (none in the background).
 */
@HiltViewModel
class BubbleClockViewModel
    @Inject
    constructor(
        private val clock: app.kalil.data.repo.DayClock,
        private val reminders: app.kalil.notify.ReminderRepository,
    ) : ViewModel() {
        private fun minuteNow(): Int = java.time.Instant.ofEpochMilli(clock.nowMillis()).atZone(clock.zone()).let {
            it.hour * MINUTES + it.minute
        }

        val clockState: StateFlow<BubbleClock> = flow {
            while (true) {
                emit(BubbleClock(minuteNow(), clock.dayStartHour(), reminders.closeDayMinute()))
                delay(TICK_MS)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), BubbleClock(minuteNow()))
    }

/** The app's bubble clock (the real one), handed to [KalilScaffold]; a screen alone (tests, previews) reads 12:30. */
@Composable
fun rememberBubbleClock(vm: BubbleClockViewModel = hiltViewModel()): BubbleClock {
    val now by vm.clockState.collectAsStateWithLifecycle()
    return now
}

private const val PREVIEW_MINUTE = 12 * 60 + 30
private const val MINUTES = 60
private const val TICK_MS = 60_000L
private const val STOP_MS = 5_000L
private val SUBTITLE_SP = 13.sp
