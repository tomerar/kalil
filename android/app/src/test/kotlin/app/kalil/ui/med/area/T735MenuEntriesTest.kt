package app.kalil.ui.med.area

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.med.MedDraft
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * 016 T735 (SC-MA2, screen-map rows 9, 12, 23, 25): the 1.9.6 row „ערוך“, „הוסף תרופה“ and the footer now live in the
 * area's ⋮ — each entry opens its place: „הוסף תרופה“ an empty form, „ערוך את {name}“ the form with his medication,
 * „על הליווי“ the intro, „מתי לפנות לעזרה“ the help sheet. And the walking bar stays out of the area (row 23).
 * TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T735MenuEntriesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag), true).fetchSemanticsNodes().isNotEmpty()

    private fun click(tag: String) {
        until { shown(tag) }
        compose.onNode(hasTestTag(tag), true).also { runCatching { it.performScrollTo() } }.performClick()
    }

    private fun nameField(): String? = compose.onAllNodes(hasTestTag(MED_FORM_NAME_TAG), true).fetchSemanticsNodes()
        .firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.EditableText)?.text }

    private fun showWithOne() {
        runBlocking {
            rig.med.setEnabled(true)
            rig.med.markIntroSeen()
            rig.local.markMedAreaNewSeen()
            rig.med.saveMedication(
                MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, "2.5 mg"),
            )
        }
        compose.setContent { rig.MedAreaHost() }
        until { rig.areaVm.ui.value.loaded && rig.areaVm.ui.value.hero != null }
    }

    @Test
    fun `row 12 - the menu's „Add a medication“ opens an empty form`() {
        showWithOne()
        click(MED_MENU_TAG)
        click("med_menu_add")
        until { shown(MED_FORM_TAG) }
        until { nameField() != null }
        assertThat(nameField()).isEmpty()
    }

    @Test
    fun `row 9 - the menu's „Edit {name}“ opens the form with his medication`() {
        showWithOne()
        click(MED_MENU_TAG)
        click("med_menu_edit")
        until { shown(MED_FORM_TAG) }
        until { nameField() == "Example injection" }
    }

    @Test
    fun `row 25 D16-03 - the menu's „About“ shows the intro with the 1-9-6 footer, its button returns to the area`() {
        showWithOne()
        click(MED_MENU_TAG)
        click("med_menu_about")
        until { shown("med_intro") }
        until { shown(MED_FOOTER_TAG) }
        assertThat(shown(MED_HERO_TAG)).isFalse()
        compose.onNode(hasText("Got it"), true).also { runCatching { it.performScrollTo() } }.performClick()
        until { shown(MED_HERO_TAG) }
    }

    @Test
    fun `the menu's „When to get help“ opens the help sheet`() {
        showWithOne()
        click(MED_MENU_TAG)
        click("med_menu_help")
        until { shown(MED_HELP_SHEET_TAG) }
        click("care_ok")
        until { !shown(MED_HELP_SHEET_TAG) }
    }

    @Test
    fun `row 23 G-18 - the medication area never draws the walking bar`() {
        val area = File("src/main/kotlin/app/kalil/ui/med").walkTopDown().filter { it.extension == "kt" }.toList()
        assertThat(area).isNotEmpty()
        val bad = area.filter { f -> f.readText().let { "WalkingBar" in it || "WALKING_IN_MODULE" in it } }
        assertThat(bad.map { it.name }).isEmpty()
    }
}
