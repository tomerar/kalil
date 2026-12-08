package app.kalil.ui.theme

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 014 T661 (FR-V01, plan §1.1): over target is the same accent — the ring draws its over-lap in its own accent at
 * 40 %. No ring, bar or chart outside the theme files paints `caloriesOver`, and the ring's default over-lap is the
 * accent at 40 %.
 */
class NoCaloriesOverTest {
    private val root = File("src/main/kotlin/app/kalil")
    private val theme = setOf("ui/theme/KalilDataColors.kt")

    @Test
    fun `FR-V01 no ring or bar uses caloriesOver`() {
        val found = root.walkTopDown()
            .filter { it.extension == "kt" }
            .filter { it.relativeTo(root).invariantSeparatorsPath !in theme }
            .filter { it.readText().contains("caloriesOver") }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .toList()
        assertWithMessage("over target = the same accent at 40 %, never caloriesOver").that(found).isEmpty()
    }

    @Test
    fun `FR-V01 the ring's over-lap default is its own accent at 40 percent`() {
        val ring = File(root, "ui/components/KalilRing.kt").readText()
        assertWithMessage("default over-lap").that(ring).contains("color.copy(alpha = OVER_LAP_ALPHA)")
        assertWithMessage("alpha").that(app.kalil.ui.components.OVER_LAP_ALPHA).isEqualTo(0.4f)
    }
}
