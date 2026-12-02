package app.kalil.core.food

import app.kalil.core.model.AiStatus
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T432: the food entry's AiStatus machine (D-54). */
class AiStatusTransitionsTest {
    private fun legalFrom(from: AiStatus) =
        AiStatus.entries.filter { it != from && AiStatusTransitions.canMove(from, it) }

    @Test
    fun `F42 008 D-75 a PENDING photo is finished by its details - PENDING to CONFIRMED, never back`() {
        assertThat(AiStatusTransitions.canMove(AiStatus.PENDING, AiStatus.CONFIRMED)).isTrue()
        assertThat(AiStatusTransitions.canMove(AiStatus.FAILED, AiStatus.CONFIRMED)).isTrue()
        assertThat(AiStatusTransitions.isFinal(AiStatus.PENDING)).isFalse()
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
