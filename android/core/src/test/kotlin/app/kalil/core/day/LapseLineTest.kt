package app.kalil.core.day

import app.kalil.core.layout.LifeMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T546 (FR-E70, A-13): at most one kind line in the morning. */
class LapseLineTest {
    private val today = LocalDate.of(2026, 12, 2)

    private fun y(
        logged: Boolean = true,
        kcal: Int = 1800,
        target: Int = 2000,
        state: DayStateKind? = null,
        pending: Int = 0,
        mode: LifeMode = LifeMode.NORMAL,
    ) = LapseDay(logged, kcal, target, state, pending, mode)

    private fun of(day: LapseDay, missed: Int = 0, todayLogged: Boolean = false, lastCalm: LocalDate? = null) =
        LapseLine.of(day, missed, todayLogged, lastCalm, today)

    @Test
    fun `line A - yesterday not logged and not paused`() {
        assertThat(of(y(logged = false), missed = 1)).isEqualTo(Lapse.MISSED)
        assertThat(of(y(logged = false, mode = LifeMode.SICK), missed = 0)).isNull()
        assertThat(of(y(logged = false, mode = LifeMode.BREAK), missed = 0)).isNull()
    }

    @Test
    fun `line B - back after 2 or more missed days, on the first day something is logged`() {
        assertThat(of(y(logged = false), missed = 2, todayLogged = true)).isEqualTo(Lapse.BACK)
        assertThat(of(y(logged = false), missed = 1, todayLogged = true)).isEqualTo(Lapse.MISSED)
        assertThat(of(y(logged = false), missed = 3, todayLogged = false)).isNull()
    }

    @Test
    fun `F44_G5 A-12 line A shows once - on the first missed morning only, later mornings are the life-mode card's`() {
        assertThat(of(y(logged = false), missed = 1)).isEqualTo(Lapse.MISSED)
        assertThat(of(y(logged = false), missed = 2)).isNull()
        assertThat(of(y(logged = false, mode = LifeMode.TRAVEL), missed = 2)).isNull()
    }

    @Test
    fun `F44_E3 line C - 130 percent yes, 120 no, PARTIAL or pending no, paused or Travel no`() {
        assertThat(of(y(kcal = 2600))).isEqualTo(Lapse.CALM)
        assertThat(of(y(kcal = 2500))).isEqualTo(Lapse.CALM) // exactly 125 %
        assertThat(of(y(kcal = 2400))).isNull()
        assertThat(of(y(kcal = 2600, state = DayStateKind.PARTIAL))).isNull()
        assertThat(of(y(kcal = 2600, pending = 1))).isNull()
        assertThat(of(y(kcal = 2600, mode = LifeMode.SICK))).isNull()
        assertThat(of(y(kcal = 2600, mode = LifeMode.TRAVEL))).isNull()
        assertThat(of(y(kcal = 2600, target = 0))).isNull()
    }

    @Test
    fun `A-13 line C at most once per 7 days, never two days running`() {
        assertThat(of(y(kcal = 2600), lastCalm = today.minusDays(1))).isNull()
        assertThat(of(y(kcal = 2600), lastCalm = today.minusDays(6))).isNull()
        assertThat(of(y(kcal = 2600), lastCalm = today.minusDays(7))).isEqualTo(Lapse.CALM)
        // Shown already today (the same morning, after a restart): still today's line.
        assertThat(of(y(kcal = 2600), lastCalm = today)).isEqualTo(Lapse.CALM)
    }
}
