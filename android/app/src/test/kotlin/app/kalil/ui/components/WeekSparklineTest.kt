package app.kalil.ui.components

import androidx.compose.ui.geometry.Size
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** T461 (Goldfish #17): the shared sparkline — nulls skipped. 015 T715 (FR-D41, R-02): today on the right. */
class WeekSparklineTest {
    private val box = Size(600f, 100f)

    // 015 T715 replaces T461's "right→left in Hebrew": the layout direction no longer flips the line.
    @Test
    fun `T715 oldest day on the left, today on the right`() {
        val week = listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0)
        val pts = sparkPoints(week, box)
        assertThat(pts.first()!!.x).isEqualTo(0f)
        assertThat(pts.last()!!.x).isEqualTo(600f) // today on the right
        assertThat(pts.map { it!!.x }).isInOrder()
    }

    @Test
    fun `T461 a null day has no point and is not drawn as 0`() {
        val pts = sparkPoints(listOf(92.0, null, 91.0), box, fromZero = false)
        assertThat(pts[1]).isNull()
        assertThat(pts[0]!!.y).isEqualTo(0f) // the week's highest at the top
        assertThat(pts[2]!!.y).isEqualTo(100f) // the week's lowest at the bottom, not 0 kg
        assertThat(sparkPoints(listOf(null, null), box)).containsExactly(null, null)
    }
}
