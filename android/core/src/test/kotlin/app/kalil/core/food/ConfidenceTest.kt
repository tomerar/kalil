package app.kalil.core.food

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T217 (US-D4 #3): three confidence levels — shape and text are chosen from these. */
class ConfidenceTest {
    @Test
    fun `levels - high, medium (check portion), low (please edit), unknown is high`() {
        assertThat(Confidence.of(0.95)).isEqualTo(Confidence.HIGH)
        assertThat(Confidence.of(0.8)).isEqualTo(Confidence.HIGH)
        assertThat(Confidence.of(0.79)).isEqualTo(Confidence.MEDIUM)
        assertThat(Confidence.of(0.5)).isEqualTo(Confidence.MEDIUM)
        assertThat(Confidence.of(0.49)).isEqualTo(Confidence.LOW)
        assertThat(Confidence.of(null)).isEqualTo(Confidence.HIGH) // manual / library items
    }
}
