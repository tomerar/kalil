package app.kalil.ui.haptics

import android.view.HapticFeedbackConstants
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.closeday.CloseDayClosedHaptic
import app.kalil.ui.components.ConfirmMorphButton
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 014 T663 (FR-V04, plan §1.4, F80 G3): the haptic call sites. One CONFIRM per save — `ConfirmMorphButton` plays it
 * once and a recomposition never repeats it; closing the day plays CONFIRM once; the chart scrub ticks with
 * SEGMENT_FREQUENT_TICK. Everything goes through `View.performHapticFeedback`, which follows the phone's haptics
 * setting (no new vocabulary).
 */
@RunWith(AndroidJUnit4::class)
class T663HapticsTest {
    @get:Rule val compose = createComposeRule()

    private val played = mutableListOf<Int>()
    private var now = 0L
    private val haptics = KalilHaptics(sdk = 35, clock = { now }) { played.add(it) }

    private fun confirms() = played.count { it == HapticFeedbackConstants.CONFIRM }

    @Test
    fun `F80_G3 FR-V04 one CONFIRM per save - the morph button plays it once, recomposing never repeats it`() {
        var confirmed by mutableStateOf(false)
        var text by mutableStateOf("Save")
        var finished = 0
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                KalilTheme { ConfirmMorphButton(text, confirmed, onClick = {}, onFinished = { finished++ }) }
            }
        }
        compose.waitForIdle()
        assertThat(confirms()).isEqualTo(0)
        compose.runOnIdle { confirmed = true }
        compose.waitForIdle()
        compose.runOnIdle {
            now += 1_000
            text = "Saved"
        }
        compose.waitForIdle()
        assertThat(confirms()).isEqualTo(1)
        assertThat(finished).isEqualTo(1)
    }

    @Test
    fun `FR-V04 close day plays CONFIRM once, then the sheet goes`() {
        val closed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        var dismissed = 0
        compose.setContent {
            CompositionLocalProvider(LocalKalilHaptics provides haptics) {
                CloseDayClosedHaptic(closed) { dismissed++ }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle { closed.tryEmit(Unit) }
        compose.waitForIdle()
        assertThat(confirms()).isEqualTo(1)
        assertThat(played).hasSize(1)
        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun `FR-V04 a second CONFIRM in the same moment is dropped - never two for one save`() {
        haptics.perform(KalilHaptic.CONFIRM)
        now += 100
        haptics.perform(KalilHaptic.CONFIRM)
        assertThat(confirms()).isEqualTo(1)
    }

    @Test
    fun `FR-V04 the scrub tick is SEGMENT_FREQUENT_TICK, with its fallback below API 34`() {
        assertThat(KalilHaptics.constant(KalilHaptic.SEGMENT_FREQUENT_TICK, 34))
            .isEqualTo(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
        assertThat(KalilHaptics.constant(KalilHaptic.SEGMENT_FREQUENT_TICK, 33))
            .isEqualTo(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
        // 014 T669 (plan §3.2, FR-G05): the scrub moved from Progress's weight chart into the shared KalilChart.
        val chart = File("src/main/kotlin/app/kalil/ui/components/KalilChart.kt").readText()
        assertThat(chart).contains("KalilHaptic.SEGMENT_FREQUENT_TICK")
        assertThat(chart).doesNotContain("KalilHaptic.SEGMENT_TICK)")
    }

    /**
     * 015 F90 B1: Kalil has no haptics switch of its own — "haptics off" is the phone's (Settings › Sound & vibration).
     * Every chart tick (the scrub, the pair, the zoom limits) goes through [KalilHaptics] to the one-argument
     * `View.performHapticFeedback`, which plays nothing when that switch is off; nothing asks to ignore it, and nothing
     * reaches the vibrator another way.
     */
    @Test
    fun `F90 B1 haptics off on the phone - no chart tick can play, every one goes through the view`() {
        val main = File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.toList()
        val viaView = main.filter { "performHapticFeedback(" in it.readText() }.map { it.name }
        assertThat(viaView).containsExactly("KalilHaptics.kt")
        val haptics = File("src/main/kotlin/app/kalil/ui/haptics/KalilHaptics.kt").readText()
        assertThat(haptics).contains("view.performHapticFeedback(it)") // one argument: the system setting applies
        val bypass = listOf("FLAG_IGNORE_GLOBAL_SETTING", "FLAG_IGNORE_VIEW_SETTING", "LocalHapticFeedback", "Vibrator")
        main.forEach { f ->
            val text = f.readText()
            bypass.forEach { assertWithMessage("${f.name} uses $it").that(text).doesNotContain(it) }
        }
        // The chart, the pair and the zoom take their haptics from rememberKalilHaptics (or are handed it).
        listOf("KalilChart.kt", "KalilChartPair.kt").forEach { name ->
            assertThat(File("src/main/kotlin/app/kalil/ui/components/$name").readText())
                .contains("rememberKalilHaptics()")
        }
        assertThat(File("src/main/kotlin/app/kalil/ui/components/ChartZoom.kt").readText())
            .contains("val haptics: KalilHaptics")
        // When the phone says no (its switch off), a tick is asked once and never retried or replaced.
        val asked = mutableListOf<Int>()
        val off = KalilHaptics(sdk = 35, clock = { 0L }) { asked.add(it).let { false } }
        repeat(3) { off.perform(KalilHaptic.SEGMENT_FREQUENT_TICK) }
        off.perform(KalilHaptic.SEGMENT_TICK)
        assertThat(asked).containsExactly(
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
            HapticFeedbackConstants.SEGMENT_TICK,
        ).inOrder()
    }
}
