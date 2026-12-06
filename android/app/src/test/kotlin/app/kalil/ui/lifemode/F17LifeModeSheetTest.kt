package app.kalil.ui.lifemode

import android.app.Application
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.layout.LifeMode
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * F17 U1 (added 1.9.1 finish): the first look at life modes — four choices, each one radio button that says in one
 * line what changes, Normal marked current, nothing to set for Normal; in his language.
 */
@RunWith(AndroidJUnit4::class)
class F17LifeModeSheetTest {
    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<Application>()

    private fun firstLook(normal: String) {
        compose.setContent { KalilTheme { LifeModeContent(LifeMode.NORMAL, onChoose = { _, _ -> }) } }
        val rows = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .fetchSemanticsNodes()
        val expected = listOf(
            R.string.life_mode_normal to R.string.life_mode_normal_effects,
            R.string.life_mode_sick to R.string.life_mode_sick_effects,
            R.string.life_mode_travel to R.string.life_mode_travel_effects,
            R.string.life_mode_break to R.string.life_mode_break_effects,
        ).map { (name, effects) -> listOf(ctx.getString(name), ctx.getString(effects)) }
        // One stop per mode: its name and what changes, read together.
        assertThat(rows.map { it.config[SemanticsProperties.Text].map { t -> t.text } })
            .containsExactlyElementsIn(expected).inOrder()
        val selected = rows.filter { it.config.getOrElse(SemanticsProperties.Selected) { false } }
        assertThat(selected.map { it.config[SemanticsProperties.Text].first().text }).containsExactly(normal)
        // Normal has no length to choose.
        assertThat(
            compose.onAllNodes(
                androidx.compose.ui.test.hasText(ctx.getString(R.string.life_mode_length)),
            ).fetchSemanticsNodes(),
        ).isEmpty()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `F17_U1 first look at life modes - four named modes with what each changes, Normal current`() =
        firstLook("Normal")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F17_U1 Hebrew - first look at life modes, Normal current`() = firstLook("רגיל")
}
