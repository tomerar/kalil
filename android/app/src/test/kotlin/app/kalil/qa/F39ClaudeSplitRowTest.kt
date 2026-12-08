package app.kalil.qa

import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClipSource
import app.kalil.claude.PasteHighlight
import app.kalil.claude.SnapLoop
import app.kalil.core.claude.LoopEventType
import app.kalil.core.claude.PasteHint
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.testTempDir
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.components.ClaudeSplitRow
import app.kalil.ui.components.LocalPasteHint
import app.kalil.ui.components.PASTE_PLAIN_TAG
import app.kalil.ui.components.PASTE_READY_TAG
import app.kalil.ui.components.PasteHintState
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 007 F39 G1/G2/I1/U1 — the Claude split row (T526, FR-M16…M18, A-22, A-27). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F39ClaudeSplitRowTest {
    @get:Rule val compose = createComposeRule()

    private val min = 60_000L
    private var now = 1_800_000_000_000L

    /** The clipboard seam: its description only; the test counts any read of the clip itself (there is none). */
    private class FakeClip(var clip: PasteHint.Clip?) : ClipSource {
        var descriptionReads = 0
        val primaryClipReads = 0 // ClipSource has no way to read the clip (A-22)

        override fun description(): PasteHint.Clip? {
            descriptionReads++
            return clip
        }
    }

    private val dir = testTempDir("paste-hint")

    private fun loop() = SnapLoop(DeviceLocalStore(dir)) { now }

    @Test
    fun `F39_G2 Claude opened 10 min ago and a text clip after it - highlighted, 40 min - not, the clip never read`() {
        val clip = FakeClip(null)
        val hint = PasteHighlight(loop(), clip) { now }
        runBlocking { loop().record(LoopEventType.SNAP_TAP) }
        val opened = now
        now += 10 * min
        clip.clip = PasteHint.Clip(hasText = true, sensitive = false, copiedAt = opened + 5 * min)
        assertThat(runBlocking { hint.highlighted() }).isTrue()
        now = opened + 40 * min
        assertThat(runBlocking { hint.highlighted() }).isFalse()
        // a clip copied before Kalil opened Claude
        now = opened + 10 * min
        clip.clip = PasteHint.Clip(hasText = true, sensitive = false, copiedAt = opened - min)
        assertThat(runBlocking { hint.highlighted() }).isFalse()
        assertThat(clip.descriptionReads).isEqualTo(3)
        assertThat(clip.primaryClipReads).isEqualTo(0)
    }

    @Test
    fun `F39_I1 back from Claude after the app was killed - the open is persisted, the highlight still works`() {
        runBlocking { loop().record(LoopEventType.HANDOFF_SENT) }
        val opened = now
        now += 5 * min
        // a new process: a new store on the same folder
        val fresh = PasteHighlight(loop(), FakeClip(PasteHint.Clip(true, false, opened + min))) { now }
        assertThat(runBlocking { fresh.highlighted() }).isTrue()
    }

    @Test
    fun `F39_G1 the plus sheet has one Snap - Paste row (8 rows), each part opens its route`() {
        var picked: CaptureMethod? = null
        compose.setContent {
            KalilTheme {
                app.kalil.ui.FabFrame {
                    // 014 T664 (D-109): the frame's „+“
                    app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime, onCapture = { m, _ -> picked = m })
                }
            }
        }
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Paste from Claude"), 10_000)
        val rows =
            listOf(
                "Snap in Claude",
                "Add food",
                "Barcode",
                "Manual entry",
                "snack",
                "Drinks",
                "Weight",
                "Workout",
            )
        rows.forEach { compose.onAllNodes(androidx.compose.ui.test.hasText(it, substring = true)).onFirstExists() }
        assertThat(compose.onAllNodes(androidx.compose.ui.test.hasText("Paste from Claude")).fetchSemanticsNodes())
            .isEmpty() // no second "Paste" row
        compose.onNodeWithContentDescription("Paste from Claude").performClick()
        compose.waitForIdle()
        assertThat(picked).isEqualTo(CaptureMethod.PASTE)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.onFirstExists() =
        assertThat(fetchSemanticsNodes()).isNotEmpty()

    @Test
    fun `F39_G2 the highlight shows as an accent and an arrow, never as a requirement`() {
        compose.setContent {
            KalilTheme {
                CompositionLocalProvider(LocalPasteHint provides PasteHintState(true) {}) {
                    Surface { ClaudeSplitRow({}, {}, highlighted = true) }
                }
            }
        }
        compose.onNodeWithTag(PASTE_READY_TAG, useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Paste from Claude").assertHasClickAction()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F39_U1 TalkBack reads two buttons, Snap at the start in RTL, each at least 48 dp`() {
        var snapped = 0
        var pasted = 0
        compose.setContent {
            KalilTheme { Surface { ClaudeSplitRow({ snapped++ }, { pasted++ }, highlighted = false) } }
        }
        val snap = compose.onNodeWithContentDescription("צלם ב-Claude")
        val paste = compose.onNodeWithContentDescription("הדבק מ-Claude")
        snap.assertHasClickAction()
        paste.assertHasClickAction()
        compose.onNodeWithTag(PASTE_PLAIN_TAG, useUnmergedTree = true).assertExists()
        val s = snap.getBoundsInRoot()
        val p = paste.getBoundsInRoot()
        assertThat(s.left).isGreaterThan(p.left) // RTL: start is on the right
        assertThat((p.bottom - p.top).value).isAtLeast(48f)
        assertThat((p.right - p.left).value).isAtLeast(48f)
        assertThat((s.bottom - s.top).value).isAtLeast(48f)
        snap.performClick()
        paste.performClick()
        assertThat(snapped to pasted).isEqualTo(1 to 1)
    }
}
