package app.kalil.ui.components

import androidx.compose.ui.geometry.Size
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** T461 (Goldfish #17): the shared sparkline — nulls skipped, time runs right→left in Hebrew. */
class WeekSparklineTest {
    private val box = Size(600f, 100f)

    @Test
    fun `T461 oldest day at the start - left in English, right in Hebrew`() {
        val week = listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0)
        val ltr = sparkPoints(week, box, rtl = false)
        val rtl = sparkPoints(week, box, rtl = true)
        assertThat(ltr.first()!!.x).isEqualTo(0f)
        assertThat(ltr.last()!!.x).isEqualTo(600f)
        assertThat(rtl.first()!!.x).isEqualTo(600f) // oldest on the right
        assertThat(rtl.last()!!.x).isEqualTo(0f) // today on the left
        assertThat(rtl.map { it!!.y }).isEqualTo(ltr.map { it!!.y })
    }

    @Test
    fun `T461 a null day has no point and is not drawn as 0`() {
        val pts = sparkPoints(listOf(92.0, null, 91.0), box, rtl = false, fromZero = false)
        assertThat(pts[1]).isNull()
        assertThat(pts[0]!!.y).isEqualTo(0f) // the week's highest at the top
        assertThat(pts[2]!!.y).isEqualTo(100f) // the week's lowest at the bottom, not 0 kg
        assertThat(sparkPoints(listOf(null, null), box, rtl = false)).containsExactly(null, null)
    }
}
