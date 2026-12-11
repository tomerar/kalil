package app.kalil.ui.med.area

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.Ingredient
import app.kalil.core.med.LearnPick
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.med.MedDraft
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 016 T733 (FR-MA81…MA84, MA88, MA91…MA93; A-2, A-7, A-14, A-15): the feel sheet, „ידע קצר“, the help card and the
 * area's one-time line, on the real view models. TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T733FeelSheetTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val today = LocalDate.of(2026, 11, 7)

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag), true).fetchSemanticsNodes().isNotEmpty()

    private fun textShown(text: String) =
        compose.onAllNodes(hasText(text, substring = true), true).fetchSemanticsNodes().isNotEmpty()

    private fun medication(
        form: MedForm = MedForm.INJECTION,
        ingredient: Ingredient? = Ingredient.TIRZEPATIDE,
        /** False = an earlier user, who has not seen „האזור התחדש“ yet. */
        newSeen: Boolean = true,
    ) = runBlocking {
        rig.med.setEnabled(true)
        rig.med.markIntroSeen()
        if (newSeen) rig.local.markMedAreaNewSeen()
        rig.med.saveMedication(
            MedDraft(
                "Example injection",
                form,
                MedSchedule.WEEKLY,
                4,
                18 * 60,
                "as prescribed",
                ingredient = ingredient,
                doseMg = 2.5.takeIf { ingredient != null },
            ),
        )
    }

    private fun show() {
        compose.setContent { rig.MedArea() }
        until { rig.areaVm.ui.value.loaded && rig.feelVm.ui.value.loaded }
        scrollTo(MED_FEEL_TAG)
    }

    private fun scrollTo(tag: String) = until {
        runCatching {
            compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
        }.isSuccess
    }

    private fun openFeel() {
        compose.onNodeWithTag(MED_FEEL_TAG).performClick()
        until { shown(MED_HUNGER_TAG) }
    }

    private fun setHunger(v: Int) {
        compose.onNodeWithTag(MED_HUNGER_TAG).performSemanticsAction(SemanticsActions.SetProgress) { it(v.toFloat()) }
    }

    private fun save() {
        compose.onNodeWithTag(MED_FEEL_SAVE_TAG).performClick()
        until { !shown(MED_FEEL_SHEET_TAG) }
    }

    private fun hungers() = runBlocking { rig.med.hungers() }

    @Test
    fun `FR-MA82 hunger is unset until touched - Save untouched writes nothing, Skip writes nothing`() {
        medication()
        show()
        openFeel()
        compose.onNodeWithTag(MED_HUNGER_VALUE_TAG).assertTextEquals("—")
        val state = compose.onNodeWithTag(MED_HUNGER_TAG).fetchSemanticsNode()
            .config[SemanticsProperties.StateDescription]
        assertThat(state).isEqualTo("Not set")
        save()
        assertThat(hungers()).isEmpty()
        openFeel()
        setHunger(3)
        compose.onNodeWithTag(MED_FEEL_SKIP_TAG).performClick()
        until { !shown(MED_FEEL_SHEET_TAG) }
        compose.waitForIdle()
        assertThat(hungers()).isEmpty()
    }

    @Test
    fun `F95_G1 FR-MA82 FR-MA81 a saved answer - one row for today, journaled, the row says it, again replaces it`() {
        medication()
        show()
        openFeel()
        setHunger(4)
        compose.onNodeWithTag(MED_HUNGER_VALUE_TAG).assertTextEquals("4")
        save()
        until { hungers().singleOrNull()?.value == 4 }
        assertThat(hungers().single().id).isEqualTo("hunger-2026-11-07")
        until { textShown("Today: hunger 4 · saved") }
        until { shown(app.kalil.ui.changes.CHANGE_BAR_TAG) } // journaled (P14): the area's bar
        // „נשמר: רעב 4“ — the number sits in bidi isolates (ChangeSentence), so the words and the number apart.
        until { textShown("Saved: hunger") && textShown("4\u2069") }
        openFeel()
        compose.onNodeWithTag(MED_HUNGER_VALUE_TAG).assertTextEquals("4") // today's answer, back in the slider
        setHunger(6)
        save()
        until { hungers().singleOrNull()?.value == 6 }
        assertThat(hungers()).hasSize(1)
    }

    @Test
    fun `F95_M1 FR-MA83 the week's line - this week and the first week with 3 answers, whole numbers, else nothing`() {
        medication()
        runBlocking {
            listOf("2026-10-04" to 7, "2026-10-05" to 6, "2026-10-06" to 8)
                .forEach { (d, v) -> rig.med.saveHunger(d, v) }
            listOf("2026-11-01" to 4, "2026-11-02" to 5).forEach { (d, v) -> rig.med.saveHunger(d, v) }
        }
        show()
        openFeel()
        compose.waitForIdle()
        assertThat(shown(MED_HUNGER_LINE_TAG)).isFalse() // this week has 2 answers
        runBlocking { rig.med.saveHunger("2026-11-03", 4) }
        until { shown(MED_HUNGER_LINE_TAG) }
        assertThat(textShown("Hunger this week: 4 on average · first week: 7")).isTrue()
    }

    @Test
    fun `FR-MA84 Fine keeps the sheet short, Today is hard reveals the help - neither choice is stored`() {
        medication()
        show()
        openFeel()
        compose.onNodeWithTag(MED_BODY_OK_TAG).performClick()
        compose.waitForIdle()
        assertThat(shown(MED_HARD_DAY_TAG)).isFalse()
        compose.onNodeWithTag(MED_BODY_HARD_TAG).performClick()
        until { shown(MED_HARD_DAY_TAG) }
        listOf("se_chip_NAUSEA", MED_HELPS_TAG, MED_PASSES_TAG, "care_card").forEach { assertThat(shown(it)).isTrue() }
        save()
        assertThat(hungers()).isEmpty()
        assertThat(runBlocking { rig.med.sideEffectsSince("2026-01-01") }).isEmpty()
    }

    @Test
    fun `F95_B1 the sheet closed without Save writes no hunger - no notification ever asks about hunger`() {
        medication()
        show()
        openFeel()
        setHunger(6)
        androidx.test.espresso.Espresso.pressBack() // the sheet's own window has the focus: Back, no „שמור“
        until { !shown(MED_FEEL_SHEET_TAG) }
        assertThat(hungers()).isEmpty()
        val sources = listOf(java.io.File("src/main/kotlin"), java.io.File("app/src/main/kotlin"))
            .first { it.isDirectory }.resolve("app/kalil/notify")
        val notify = sources.walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertThat(notify.lowercase()).doesNotContain("hunger")
    }

    @Test
    fun `A-15 an ingredient other or unknown - no It usually passes, no nausea cards`() {
        medication(ingredient = null)
        show()
        openFeel()
        compose.onNodeWithTag(MED_BODY_HARD_TAG).performClick()
        until { shown(MED_HELPS_TAG) }
        assertThat(shown(MED_PASSES_TAG)).isFalse()
        assertThat(rig.areaVm.ui.value.learn.cards).doesNotContain(LearnPick.NAUSEA)
        assertThat(rig.areaVm.ui.value.learn.cards).doesNotContain(LearnPick.NO_NAUSEA)
    }

    @Test
    fun `FR-MA91 FR-MA92 the row names the card, the sheet opens on it - one per page, the page read as text`() {
        medication()
        show()
        val learn = rig.areaVm.ui.value.learn
        val card = learn.pick(gap = false)
        assertThat(card).isEqualTo(LearnPick.pick(null, null, false, today, injection = true, glp1 = true))
        val title = ctx.getString(learnTitle(card))
        scrollTo(MED_LEARN_TAG)
        until { textShown(title) } // the row's subtitle
        compose.onNodeWithTag(MED_LEARN_TAG).performClick()
        until { shown(learnCardTag(card)) }
        val index = learn.cards.indexOf(card) + 1
        assertThat(textShown("$index of ${learn.cards.size}")).isTrue()
        assertThat(learn.cards).hasSize(7)
    }

    @Test
    fun `A-15 FR-MA92 a pill - no site card, no nausea cards without an ingredient`() {
        medication(form = MedForm.PILL, ingredient = null)
        show()
        assertThat(rig.areaVm.ui.value.learn.cards).containsExactly(
            LearnPick.PROTEIN,
            LearnPick.SMALL_MEALS,
            LearnPick.CONSTIPATION,
            LearnPick.LATE_WEEK_HUNGER,
        ).inOrder()
    }

    @Test
    fun `F95_G3 A-7 FR-MA88 every 1_8 help line is in the help sheet - English has no dial (A-14)`() {
        compose.setContent { KalilTheme { MedHelpSheet("example.org/leaflet") {} } }
        until { shown(MED_HELP_SHEET_TAG) }
        val keys = R.string::class.java.fields.filter { it.name.startsWith("med_help") }
        assertThat(keys.map { it.name }).containsAtLeast(
            "med_help",
            "med_help_now_title",
            "med_help_now_1",
            "med_help_now_2",
            "med_help_soon_title",
            "med_help_soon_1",
            "med_help_soon_2",
            "med_help_soon_3",
            "med_help_soon_4",
            "med_help_soon_5",
            "med_help_soon_6",
            "med_help_surgery",
            "med_help_footer",
            "med_help_sources",
            "med_help_ok",
        )
        keys.forEach { f ->
            val text = ctx.getString(f.getInt(null))
            val node = compose.onNode(hasText(text, substring = true), true)
            node.performScrollTo()
            node.assertExists()
        }
        assertThat(shown(MED_DIAL_TAG)).isFalse()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F95_G3 FR-MA88 A-14 DS-5 in Hebrew the help card dials 101 from the now block - ACTION_DIAL, never a call`() {
        compose.setContent { KalilTheme { MedHelpSheet(null) {} } }
        until { shown(MED_DIAL_TAG) }
        compose.onNodeWithTag(MED_DIAL_TAG).performScrollTo()
        // Design review DS-5: the dial sits inside the „מיד“ block, under its lines — not after the whole card.
        val now = compose.onNode(hasTestTag("care_now"), true).fetchSemanticsNode().boundsInRoot
        val dial = compose.onNode(hasTestTag(MED_DIAL_TAG), true).fetchSemanticsNode().boundsInRoot
        assertThat(now.contains(dial.center)).isTrue()
        assertThat(
            dial.top,
        ).isLessThan(compose.onNode(hasTestTag("care_soon"), true).fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithTag(MED_DIAL_TAG).performClick()
        val intent = Shadows.shadowOf(compose.activity).nextStartedActivity
        assertThat(intent.action).isEqualTo(android.content.Intent.ACTION_DIAL)
        assertThat(intent.data.toString()).isEqualTo("tel:101")
    }

    @Test
    fun `A-2 the area's one-time line - shown to an earlier user, Got it hides it for good, not after a 1_9_7 intro`() {
        medication(newSeen = false)
        show()
        until { shown(MED_AREA_NEW_TAG) }
        compose.onNodeWithTag(MED_AREA_NEW_OK_TAG).performClick()
        until { !shown(MED_AREA_NEW_TAG) }
        assertThat(runBlocking { rig.local.medAreaNewSeen() }).isTrue()
    }

    @Test
    fun `A-2 a first open in 1_9_7 - the intro marks the line seen, so it never shows`() {
        runBlocking {
            rig.med.setEnabled(true)
            rig.med.saveMedication(
                MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, "x"),
            )
        }
        show()
        assertThat(rig.areaVm.ui.value.introSeen).isFalse()
        rig.areaVm.introSeen()
        until { rig.areaVm.ui.value.introSeen }
        compose.waitForIdle()
        assertThat(shown(MED_AREA_NEW_TAG)).isFalse()
        assertThat(rig.areaVm.ui.value.areaNew).isFalse()
    }
}
