package app.kalil.ui.med.area

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 016 T730c (FR-MA45; ux §3 "dose day, one tap"): the DUE pill marks, and once the write lands it stays on screen —
 * even though the hero is TAKEN by then — morphs to a circle, draws its ✓ (said „Saved“ to TalkBack) and hands back;
 * then the page's pill is the next job („How are you feeling?“). Nothing is written by the moment itself.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T730cConfirmTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `FR-MA45 the pill holds, draws the check, then becomes the next job`() {
        var marks = 0
        var ui by mutableStateOf(MedAreaSamples.due)
        var confirming by mutableStateOf(false)
        var finished = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            KalilTheme {
                MedAreaScreen(
                    ui,
                    MedAreaActions(onMarkNow = { marks++ }),
                    confirming = confirming,
                    onConfirmed = {
                        finished++
                        confirming = false
                    },
                )
            }
        }
        compose.mainClock.advanceTimeBy(FRAME)
        compose.onNode(hasText("I took it")).performClick()
        assertThat(marks).isEqualTo(1)
        // The write lands: the hero is TAKEN, the pill is still the one he tapped, now confirming.
        ui = MedAreaSamples.taken
        confirming = true
        compose.mainClock.advanceTimeBy(FRAME)
        val saved = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Saved")
        assertThat(compose.onAllNodes(saved).fetchSemanticsNodes()).hasSize(1)
        assertThat(compose.onAllNodes(hasText("How are you feeling?")).fetchSemanticsNodes()).isEmpty()
        compose.mainClock.advanceTimeBy(SETTLE)
        compose.waitForIdle()
        assertThat(finished).isEqualTo(1)
        compose.mainClock.advanceTimeBy(FRAME)
        assertThat(compose.onAllNodes(hasText("How are you feeling?")).fetchSemanticsNodes()).hasSize(1)
        assertThat(compose.onAllNodes(saved).fetchSemanticsNodes()).isEmpty()
        assertThat(marks).isEqualTo(1) // the moment writes nothing
    }

    private companion object {
        const val FRAME = 32L
        const val SETTLE = 2_000L
    }
}
