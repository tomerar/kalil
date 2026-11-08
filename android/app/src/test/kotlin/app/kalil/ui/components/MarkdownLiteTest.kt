package app.kalil.ui.components

import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MarkdownLiteTest {
    @Test
    fun `bold, italic, code, links, headings and list dashes become plain styled text`() {
        val s = markdownLite("# Plan\n- You're at **900 ml** — *one* glass `now`, see [notes](https://x)")
        assertThat(s.text).isEqualTo("Plan\n• You're at 900 ml — one glass now, see notes")
        val bold = s.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertThat(s.text.substring(bold.start, bold.end)).isEqualTo("900 ml")
        assertThat(markdownLite("2 * 3 = 6").text).isEqualTo("2 * 3 = 6")
    }
}
