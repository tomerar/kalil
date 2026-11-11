package app.kalil.core.food

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T464 (Goldfish #9): which unit a logged count is shown in — a code, a portion name of its food, or "serving". */
class PortionLabelTest {
    @Test
    fun `T464 a unit code is always shown as itself`() {
        PortionLabel.CODES.forEach { code -> assertThat(PortionLabel.shown(code, null)).isEqualTo(code) }
        assertThat(PortionLabel.shown("cup", emptySet())).isEqualTo("cup")
    }

    @Test
    fun `T464 a portion name shows while it is one of its food's portions`() {
        assertThat(PortionLabel.shown("פרוסה דקה", setOf("פרוסה דקה", "חצי"))).isEqualTo("פרוסה דקה")
    }

    @Test
    fun `T464 a renamed portion or no linked food shows as serving`() {
        assertThat(PortionLabel.shown("פרוסה דקה", setOf("slice of toast"))).isEqualTo("serving")
        assertThat(PortionLabel.shown("פרוסה דקה", null)).isEqualTo("serving")
    }

    @Test
    fun `T464 no unit stays none`() {
        assertThat(PortionLabel.shown(null, setOf("a"))).isNull()
    }
}
