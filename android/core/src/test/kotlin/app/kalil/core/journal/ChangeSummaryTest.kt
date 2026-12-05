package app.kalil.core.journal

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T601 (FR-H40, data-model §2): the locale-free sentence data of a change group. */
class ChangeSummaryTest {
    @Test
    fun `T601 a summary survives a JSON round trip`() {
        val s = ChangeSummary(
            area = Area.FOOD,
            kind = Kind.ADD,
            names = listOf("יוגורט 3%"),
            count = 1,
            kcal = 150,
            slot = MealSlot.SNACK,
            day = "2026-12-04",
        )
        assertThat(ChangeSummary.decode(s.encode())).isEqualTo(s)
    }

    @Test
    fun `T601 an unknown summary version reads as null - the UI shows the generic sentence`() {
        val future = """{"v":2,"area":"FOOD","kind":"ADD"}"""
        assertThat(ChangeSummary.decode(future)).isNull()
    }

    @Test
    fun `T601 unknown fields and unknown enum values never fail`() {
        assertThat(ChangeSummary.decode("""{"v":1,"area":"FOOD","kind":"ADD","sparkles":3}""")?.kind)
            .isEqualTo(Kind.ADD)
        assertThat(ChangeSummary.decode("""{"v":1,"area":"SPACE","kind":"ADD"}""")).isNull()
        assertThat(ChangeSummary.decode("not json")).isNull()
    }

    @Test
    fun `T601 names are capped at two, each at the input cap, and the count keeps the rest`() {
        val s = ChangeSummary.of(
            area = Area.FOOD,
            kind = Kind.ADD,
            names = listOf("a".repeat(500), "b", "c", "b"),
        )
        assertThat(s.names).hasSize(2)
        assertThat(s.names[0].length).isEqualTo(ChangeSummary.MAX_NAME)
        assertThat(s.names[1]).isEqualTo("b")
        assertThat(s.count).isEqualTo(3) // distinct names: a…, b, c
    }
}
