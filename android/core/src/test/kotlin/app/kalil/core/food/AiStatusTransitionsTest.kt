package app.kalil.core.food

import app.kalil.core.model.AiStatus
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T432: the food entry's AiStatus machine (D-54). */
class AiStatusTransitionsTest {
    private fun legalFrom(from: AiStatus) =
        AiStatus.entries.filter { it != from && AiStatusTransitions.canMove(from, it) }

    @Test
    fun `SM-F-15 a PENDING entry from an old backup is swept to FAILED`() {
        assertThat(AiStatusTransitions.sweep(AiStatus.PENDING)).isEqualTo(AiStatus.FAILED)
        assertThat(AiStatusTransitions.canMove(AiStatus.PENDING, AiStatus.FAILED)).isTrue()
    }

    @Test
    fun `SM-F-15 the sweep is idempotent and leaves every other status alone`() {
        AiStatus.entries.forEach { s ->
            assertThat(AiStatusTransitions.sweep(AiStatusTransitions.sweep(s))).isEqualTo(AiStatusTransitions.sweep(s))
        }
        listOf(AiStatus.NONE, AiStatus.PROPOSED, AiStatus.CONFIRMED, AiStatus.FAILED).forEach {
            assertThat(AiStatusTransitions.sweep(it)).isEqualTo(it)
        }
    }

    @Test
    fun `SM-F-15 the legal transitions`() {
        assertThat(legalFrom(AiStatus.NONE)).isEmpty()
        assertThat(legalFrom(AiStatus.PENDING))
            .containsExactly(AiStatus.PROPOSED, AiStatus.CONFIRMED, AiStatus.FAILED)
        assertThat(legalFrom(AiStatus.PROPOSED)).containsExactly(AiStatus.CONFIRMED)
        assertThat(legalFrom(AiStatus.FAILED)).containsExactly(AiStatus.CONFIRMED)
        assertThat(legalFrom(AiStatus.CONFIRMED)).isEmpty()
    }

    @Test
    fun `SM-F-15 a confirmed or manual meal never goes back to waiting`() {
        assertThat(AiStatusTransitions.canMove(AiStatus.CONFIRMED, AiStatus.PENDING)).isFalse()
        assertThat(AiStatusTransitions.canMove(AiStatus.FAILED, AiStatus.PENDING)).isFalse()
        assertThat(AiStatusTransitions.canMove(AiStatus.NONE, AiStatus.CONFIRMED)).isFalse()
        assertThat(AiStatusTransitions.isFinal(AiStatus.CONFIRMED)).isTrue()
        assertThat(AiStatusTransitions.isFinal(AiStatus.NONE)).isTrue()
        assertThat(AiStatusTransitions.isFinal(AiStatus.PENDING)).isFalse()
    }

    @Test
    fun `saving the same status again is allowed`() {
        AiStatus.entries.forEach { assertThat(AiStatusTransitions.canMove(it, it)).isTrue() }
    }
}
