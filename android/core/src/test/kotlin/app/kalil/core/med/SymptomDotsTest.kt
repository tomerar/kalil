package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T569 (009 FR-RX32): the last 28 days as one row per symptom — a dot per day, the strongest that day. */
class SymptomDotsTest {
    private val today = LocalDate.of(2026, 12, 3)

    private fun log(daysAgo: Long, s: Symptom, sev: Severity) = SymptomLog(today.minusDays(daysAgo), s, sev)

    @Test
    fun `F48_G2 one row per symptom in the fixed order, a day keeps its strongest, the window is 28 days`() {
        val rows = SideEffects.recent(
            listOf(
                log(0, Symptom.NAUSEA, Severity.MILD),
                log(0, Symptom.NAUSEA, Severity.MODERATE),
                log(3, Symptom.NAUSEA, Severity.MILD),
                log(27, Symptom.CONSTIPATION, Severity.SEVERE),
                log(28, Symptom.HEADACHE, Severity.SEVERE), // outside the 28 days
            ),
            today,
        )
        assertThat(rows.map { it.symptom }).containsExactly(Symptom.NAUSEA, Symptom.CONSTIPATION).inOrder()
        val nausea = rows.first()
        assertThat(nausea.days).containsExactly(today, Severity.MODERATE, today.minusDays(3), Severity.MILD)
        assertThat(nausea.worst).isEqualTo(Severity.MODERATE)
        assertThat(rows[1].days.keys).containsExactly(today.minusDays(27))
    }

    @Test
    fun `nothing logged - no rows (the screen says so in words)`() {
        assertThat(SideEffects.recent(emptyList(), today)).isEmpty()
        assertThat(SideEffects.recent(listOf(log(40, Symptom.NAUSEA, Severity.MILD)), today)).isEmpty()
    }
}
