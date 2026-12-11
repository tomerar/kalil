package app.kalil.ui.med

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 016 FR-MA96 (screen-map row 7, owner round 5): the 1.8 week-4 summary offer (009 T572, F52_G2) is gone from the
 * area — no offer card anywhere in the app's screens; the summary is reached from Tools › „סיכום לביקור“ (T734b,
 * `T734bMedToolsPagesTest`). The stored `summaryOffers` field stays (backup format unchanged). Replaces the three 1.8
 * card tests on purpose (T734d).
 */
class F52Week4CardTest {
    private val ui = File("src/main/kotlin/app/kalil/ui")

    private fun sources() = ui.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    @Test
    fun `F52_G2 FR-MA96 no week-4 offer card is drawn - not in the area and not on home`() {
        assertThat(ui.isDirectory).isTrue()
        sources().forEach { f ->
            val text = f.readText()
            listOf("week4Offer", "\"med_week4\"", "med_week4_open", "med_week4_later").forEach {
                assertWithMessage(f.path).that(text).doesNotContain(it)
            }
        }
    }

    @Test
    fun `F52_G2 FR-MA96 the summary is still reachable from Tools`() {
        val tools = File(ui, "med/area/MedToolsScreen.kt").readText()
        assertThat(tools).contains("ToolsRow.SUMMARY")
    }
}
