package app.kalil.ui.progress

import app.kalil.core.model.MeasureSource
import app.kalil.core.target.Mode
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.entity.WeightEntryEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** T071: Progress shows weigh-ins (no outliers), the trend, 7-day change and weekly targets with reasons. */
class ProgressViewModelTest {
    private fun w(day: String, kg: Double, source: MeasureSource = MeasureSource.MANUAL) =
        WeightEntryEntity("w$day", 0, 0, null, day, kg, source)

    @Test
    fun `trend, weigh-ins, imported outlier waits for confirmation, maintenance proposal`() {
        val rows =
            (1..9).map { w("2026-11-0$it", 92.0 - it * 0.1) } + w("2026-11-10", 96.0, MeasureSource.HEALTH_CONNECT)
        val history = listOf(
            TargetHistoryEntity(
                "t1",
                0,
                0,
                null,
                "2026-11-01",
                1990,
                2400,
                12,
                "NOT_ENOUGH_DATA;complete=8;required=10;history=21",
                1,
            ),
            TargetHistoryEntity(
                "t2",
                0,
                0,
                null,
                "2026-11-08",
                1890,
                2410,
                12,
                "UPDATED;observed=2410;trend=-0.84;maintenance",
                1,
            ),
        )
        val s = ProgressViewModel.build(rows, goalKg = 80.0, mode = Mode.LOSS, history = history)
        assertThat(s.trend).hasSize(10)
        // Acceptance O-2 (owner 2026-12-08, BUG-174): every weigh-in is drawn — the imported 96.0 too, at the value
        // logged (was: not drawn until confirmed); the trend still leaves it out until he confirms it.
        assertThat(s.weighIns).hasSize(10)
        assertThat(s.weighIns.map { it.second }).contains(96.0)
        assertThat(s.unconfirmedDays.map { it.toString() }).containsExactly("2026-11-10")
        assertThat(s.change7Kg!!).isLessThan(0.0)
        assertThat(s.targets.map { it.weekStart }).containsExactly("2026-11-08", "2026-11-01").inOrder()
        assertThat(s.targets.first().values["observed"]).isEqualTo("2410")
        assertThat(s.proposeMaintenance).isTrue()

        val manual = ProgressViewModel.build(rows.dropLast(1) + w("2026-11-10", 96.0), 80.0, Mode.MAINTENANCE, history)
        assertThat(manual.weighIns).hasSize(10) // typed in the dialog = confirmed
        assertThat(manual.proposeMaintenance).isFalse()
    }
}
