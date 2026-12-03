package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T571 (009 FR-RX60, RX62): the list's order — dated by date, then undated (newest first), done last (the last 10). */
class MedTaskOrderTest {
    private fun row(id: String, due: String? = null, created: Long = 0, done: Long? = null) =
        TaskRow(id, due?.let(LocalDate::parse), created, done)

    @Test
    fun `F51_G1 dated by date, then undated newest first, done at the bottom newest first`() {
        val ordered = MedTasks.order(
            listOf(
                row("u-old", created = 1),
                row("d-15", due = "2026-12-15", created = 5),
                row("done-a", due = "2026-11-01", done = 100),
                row("d-10", due = "2026-12-10", created = 9),
                row("u-new", created = 7),
                row("done-b", done = 200),
            ),
        )
        assertThat(
            ordered.map {
                it.id
            },
        ).containsExactly("d-10", "d-15", "u-new", "u-old", "done-b", "done-a").inOrder()
    }

    @Test
    fun `only the last 10 done tasks are listed`() {
        val done = (1..12).map { row("done-$it", done = it.toLong()) }
        val ordered = MedTasks.order(done + row("open"))
        assertThat(ordered.first().id).isEqualTo("open")
        assertThat(ordered.drop(1).map { it.id }).containsExactlyElementsIn((12 downTo 3).map { "done-$it" }).inOrder()
    }

    @Test
    fun `F51_E1 a monthly repeat from the 31st lands on the shorter month's last day`() {
        assertThat(MedTasks.repeat(LocalDate.of(2027, 1, 31), 1)).isEqualTo(LocalDate.of(2027, 2, 28))
        assertThat(MedTasks.repeat(LocalDate.of(2026, 12, 15), 3)).isEqualTo(LocalDate.of(2027, 3, 15))
    }
}
