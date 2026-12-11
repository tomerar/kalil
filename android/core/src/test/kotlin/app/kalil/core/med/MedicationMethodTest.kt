package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.api.Test
import java.io.File

/**
 * 016 T725 (A-34, A-37; plan §3.2): the Constants table of `docs/medication-method.md` equals `DoseLevel.PARAMS` —
 * half-life, F, ka and the model's peak (±1 h). The doc is a declared test input (`kalil.medMethodDoc`).
 */
class MedicationMethodTest {
    private val doc = File(System.getProperty("kalil.medMethodDoc") ?: "../../docs/medication-method.md")

    private val names = mapOf("Tirzepatide" to Ingredient.TIRZEPATIDE, "Semaglutide" to Ingredient.SEMAGLUTIDE)

    /** (ingredient, half-life h, F, ka /h, peak h) per row. */
    private fun rows(text: String): List<List<Any>> =
        text.substringAfter("## 3. Constants").substringBefore("\n## ").lines()
            .filter { it.startsWith("|") && !it.startsWith("| Ingredient") && !it.startsWith("|---") }
            .map { line ->
                val c = line.trim().trim('|').split('|').map { it.trim() }

                fun num(cell: String) = Regex("[0-9]+(\\.[0-9]+)?").find(cell)!!.value.toDouble()
                val ingredient = names.entries.first { c[0].startsWith(it.key) }.value
                listOf(ingredient, num(c[1]), num(c[2]), num(c[3]), num(c[4]))
            }

    @Test
    fun `every constant in docs medication-method equals DoseLevel PARAMS`() {
        val rows = rows(doc.readText())
        assertThat(rows.map { it[0] }).containsExactlyElementsIn(DoseLevel.PARAMS.keys)
        rows.forEach { r ->
            val p = DoseLevel.PARAMS.getValue(r[0] as Ingredient)
            assertWithMessage("${r[0]} half-life").that(r[1]).isEqualTo(p.halfLifeH)
            assertWithMessage("${r[0]} F").that(r[2]).isEqualTo(p.bioavailability)
            assertWithMessage("${r[0]} ka").that(r[3]).isEqualTo(p.kaPerH)
            assertWithMessage("${r[0]} peak").that(p.peakH).isWithin(1.0).of(r[4] as Double)
        }
    }

    @Test
    fun `the parser catches drift`() {
        val drifted = """
            ## 3. Constants
            | Ingredient | Half-life | F (bioavailability) | ka | Peak (model) |
            |---|---|---|---|---|
            | Semaglutide (subcutaneous) | 165 h (≈ 1 week) | 0.89 | 0.05 /h | ≈ 54 h |

            ## 4. What it is not
        """.trimIndent()
        val row = rows(drifted).single()
        assertThat(row[1]).isEqualTo(165.0)
        assertThat(row[1]).isNotEqualTo(DoseLevel.PARAMS.getValue(Ingredient.SEMAGLUTIDE).halfLifeH)
    }
}
