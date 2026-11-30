package app.kalil.core.claude

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 007 T526 (FR-M17, A-22): when „הדבק“ is highlighted — the clip itself is never read. */
class PasteHintTest {
    private val min = 60_000L
    private val now = 1_800_000_000_000L
    private val opened = listOf(LoopEvent(LoopEventType.SNAP_TAP, now - 10 * min))

    private fun clip(at: Long = now - 5 * min, text: Boolean = true, sensitive: Boolean = false) =
        PasteHint.Clip(text, sensitive, at)

    @Test
    fun `F39_G2 Claude opened 10 min ago and a text clip copied after it - highlighted`() {
        assertThat(PasteHint.highlighted(opened, clip(), now)).isTrue()
    }

    @Test
    fun `F39_G2 40 min ago - not highlighted`() {
        val old = listOf(LoopEvent(LoopEventType.SNAP_TAP, now - 40 * min))
        assertThat(PasteHint.highlighted(old, clip(at = now - 35 * min), now)).isFalse()
    }

    @Test
    fun `A-22 a clip copied before Kalil opened Claude is not highlighted`() {
        assertThat(PasteHint.highlighted(opened, clip(at = now - 11 * min), now)).isFalse()
    }

    @Test
    fun `A-22 no clip, not text, or marked sensitive - not highlighted`() {
        assertThat(PasteHint.highlighted(opened, null, now)).isFalse()
        assertThat(PasteHint.highlighted(opened, clip(text = false), now)).isFalse()
        assertThat(PasteHint.highlighted(opened, clip(sensitive = true), now)).isFalse()
    }

    @Test
    fun `A-22 the handoff and copy-instructions events open Claude too, an import does not`() {
        val handoff = listOf(LoopEvent(LoopEventType.HANDOFF_SENT, now - 2 * min))
        assertThat(PasteHint.highlighted(handoff, clip(at = now - min), now)).isTrue()
        val copied = listOf(LoopEvent(LoopEventType.COPY_INSTRUCTIONS, now - 2 * min))
        assertThat(PasteHint.highlighted(copied, clip(at = now - min), now)).isTrue()
        val imported = listOf(LoopEvent(LoopEventType.ANSWER_IMPORTED, now - 2 * min))
        assertThat(PasteHint.highlighted(imported, clip(at = now - min), now)).isFalse()
        assertThat(PasteHint.highlighted(emptyList(), clip(), now)).isFalse()
    }

    @Test
    fun `the newest open counts - an old open then a fresh one`() {
        val events = listOf(
            LoopEvent(LoopEventType.SNAP_TAP, now - 50 * min),
            LoopEvent(LoopEventType.SNAP_TAP, now - 3 * min),
        )
        assertThat(PasteHint.highlighted(events, clip(at = now - 2 * min), now)).isTrue()
    }
}
