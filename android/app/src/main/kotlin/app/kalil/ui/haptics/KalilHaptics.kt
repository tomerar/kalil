package app.kalil.ui.haptics

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.TimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.flow.drop

/** Kalil's haptic vocabulary (design-system v2 §D, FR-D03). */
enum class KalilHaptic { CONFIRM, REJECT, SEGMENT_TICK, SEGMENT_FREQUENT_TICK, CLOCK_TICK, LONG_PRESS, GESTURE_END }

/**
 * Plays [KalilHaptic]s through `View.performHapticFeedback` (it respects the system haptics setting),
 * with the API fallback table and a per-type rate limit (CONFIRM/REJECT 300 ms; ticks never debounced).
 */
class KalilHaptics(
    private val sdk: Int = Build.VERSION.SDK_INT,
    private val clock: () -> Long = { System.nanoTime() / NANOS_PER_MILLI },
    private val perform: (Int) -> Boolean,
) {
    private val last = mutableMapOf<KalilHaptic, Long>()

    fun perform(type: KalilHaptic) {
        val constant = constant(type, sdk) ?: return
        val limit = RATE_LIMIT[type]
        val now = clock()
        if (limit != null) {
            val previous = last[type]
            if (previous != null && now - previous < limit) return
            last[type] = now
        }
        perform(constant)
    }

    companion object {
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val API_R = 30 // CONFIRM, REJECT, GESTURE_END
        private const val API_U = 34 // SEGMENT_TICK, SEGMENT_FREQUENT_TICK
        private const val CONFIRM_LIMIT_MS = 300L
        private val RATE_LIMIT = mapOf(KalilHaptic.CONFIRM to CONFIRM_LIMIT_MS, KalilHaptic.REJECT to CONFIRM_LIMIT_MS)

        /** The constant for [type] on [sdk], or null when nothing should play (design-system v2 §D table). */
        @Suppress("InlinedApi") // the table only returns a constant on an API that has it
        fun constant(type: KalilHaptic, sdk: Int): Int? {
            fun pick(api: Int, primary: Int, fallback: Int?) = if (sdk >= api) primary else fallback
            return when (type) {
                KalilHaptic.CONFIRM -> pick(
                    API_R,
                    HapticFeedbackConstants.CONFIRM,
                    HapticFeedbackConstants.CONTEXT_CLICK,
                )
                KalilHaptic.REJECT -> pick(API_R, HapticFeedbackConstants.REJECT, HapticFeedbackConstants.LONG_PRESS)
                KalilHaptic.SEGMENT_TICK ->
                    pick(API_U, HapticFeedbackConstants.SEGMENT_TICK, HapticFeedbackConstants.CLOCK_TICK)
                KalilHaptic.SEGMENT_FREQUENT_TICK ->
                    pick(API_U, HapticFeedbackConstants.SEGMENT_FREQUENT_TICK, HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                KalilHaptic.CLOCK_TICK -> HapticFeedbackConstants.CLOCK_TICK
                KalilHaptic.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
                KalilHaptic.GESTURE_END -> pick(API_R, HapticFeedbackConstants.GESTURE_END, null)
            }
        }
    }
}

/** Tests (and previews) can provide recording haptics; the app uses the view's. */
val LocalKalilHaptics = androidx.compose.runtime.staticCompositionLocalOf<KalilHaptics?> { null }

/** Haptics for this composition's view. */
@Composable
fun rememberKalilHaptics(): KalilHaptics {
    LocalKalilHaptics.current?.let { return it }
    val view = LocalView.current
    return remember(view) { KalilHaptics { view.performHapticFeedback(it) } }
}

/**
 * DR-29: `GESTURE_END` each time an open sheet settles after a drag (expanded ↔ partial, or dragged away).
 * The opening animation (hidden → shown) stays silent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetSettleHaptics(state: SheetState) {
    val haptics = rememberKalilHaptics()
    LaunchedEffect(state) {
        var previous = state.currentValue
        snapshotFlow { state.currentValue }.collect { value ->
            if (value != previous && previous != SheetValue.Hidden) haptics.perform(KalilHaptic.GESTURE_END)
            previous = value
        }
    }
}

/** DR-29: `CLOCK_TICK` each time a time picker's value changes (not for the first value). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerTicks(state: TimePickerState) {
    val haptics = rememberKalilHaptics()
    LaunchedEffect(state) {
        snapshotFlow { state.hour to state.minute }.drop(1).collect { haptics.perform(KalilHaptic.CLOCK_TICK) }
    }
}
