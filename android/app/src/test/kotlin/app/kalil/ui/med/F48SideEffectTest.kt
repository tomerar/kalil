package app.kalil.ui.med

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.data.entity.MedSideEffectEntity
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
import org.robolectric.annotation.Config

/**
 * 009 T569 (FR-RX25, RX30…RX34; P10 budgets), moved by 016 T733 (FR-MA84, MA85, MA88; A-2, A-7): side effects from
 * the area's feel sheet („קשה לי היום“), the help card and the fluids line. 1.9.6 logged them from Today's card; Today
 * shows none of it now (T733TodayWithoutMedTest). TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F48SideEffectTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val day = 24 * 60 * 60_000L

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag), true).fetchSemanticsNodes().isNotEmpty()

    private fun rows(): List<MedSideEffectEntity> = runBlocking { rig.med.sideEffectsSince("2026-01-01") }

    /** The module on with a weekly injection on Thursdays; the area, its rows in view. */
    private fun show() {
        runBlocking {
            rig.med.setEnabled(true)
            rig.med.saveMedication(
                MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, "x"),
            )
        }
        compose.setContent { rig.MedArea() }
        until {
            runCatching {
                compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                    .performScrollToNode(hasTestTag(app.kalil.ui.med.area.MED_FEEL_TAG))
            }.isSuccess
        }
    }

    /** „איך אתה מרגיש היום?“ › „קשה לי היום“ (the first time) › the chip › its severity. */
    private fun logFromArea(symptom: Symptom, severity: Severity) = with(rig) {
        if (!shown(app.kalil.ui.med.area.MED_FEEL_SHEET_TAG)) {
            compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                .performScrollToNode(hasTestTag(app.kalil.ui.med.area.MED_FEEL_TAG))
            compose.onNodeWithTag(app.kalil.ui.med.area.MED_FEEL_TAG).tap()
            until { shown(app.kalil.ui.med.area.MED_BODY_HARD_TAG) }
        }
        if (!shown("se_chip_${symptom.name}")) {
            compose.onNodeWithTag(app.kalil.ui.med.area.MED_BODY_HARD_TAG).tap()
            until { shown("se_chip_${symptom.name}") }
        }
        compose.onNodeWithTag("se_chip_${symptom.name}").performScrollTo()
        compose.onNodeWithTag("se_chip_${symptom.name}").tap()
        until { shown("se_sev_${severity.name}") }
        compose.onNodeWithTag("se_sev_${severity.name}").performScrollTo()
        compose.onNodeWithTag("se_sev_${severity.name}").tap()
    }

    @Test
    fun `F48_G2 FR-MA85 a side effect in 4 taps from the area - row, hard day, chip, severity`() {
        show()
        rig.taps = 0
        logFromArea(Symptom.CONSTIPATION, Severity.MODERATE)
        until { rows().size == 1 }
        assertThat(rows().single().symptom).isEqualTo(Symptom.CONSTIPATION)
        assertThat(rows().single().severity).isEqualTo(Severity.MODERATE)
        assertThat(rows().single().id).isEqualTo("se-2026-11-07-CONSTIPATION") // the 1.8 id, unchanged
        assertThat(rig.taps).isEqualTo(4)
        // 016 A-1: the area's bar offers its Undo (no snackbar).
        until { shown(app.kalil.ui.changes.CHANGE_BAR_TAG) }
        assertThat(shown(app.kalil.ui.med.area.MED_HELP_SHEET_TAG)).isFalse()
    }

    @Test
    fun `F48_B2 severe stomach pain opens the help card once, emergency block first - not again the same day`() {
        show()
        logFromArea(Symptom.STOMACH_PAIN, Severity.SEVERE)
        until { shown(app.kalil.ui.med.area.MED_HELP_SHEET_TAG) }
        val sheet = hasAnyAncestorTag(app.kalil.ui.med.area.MED_HELP_SHEET_TAG)
        val now = compose.onNode(hasTestTag("care_now") and sheet).fetchSemanticsNode().boundsInRoot.top
        val soon = compose.onNode(hasTestTag("care_soon") and sheet).fetchSemanticsNode().boundsInRoot.top
        assertThat(now).isLessThan(soon)
        compose.onNodeWithTag("care_ok").performScrollTo()
        compose.onNodeWithTag("care_ok").performClick()
        until { !shown(app.kalil.ui.med.area.MED_HELP_SHEET_TAG) }
        logFromArea(Symptom.STOMACH_PAIN, Severity.SEVERE)
        until { rows().size == 1 && shown(app.kalil.ui.changes.CHANGE_BAR_TAG) && rig.barOnNewest() }
        compose.waitForIdle()
        assertThat(shown(app.kalil.ui.med.area.MED_HELP_SHEET_TAG)).isFalse()
    }

    @Test
    fun `F48_E1 diarrhea on two days running opens the help card once on the second day`() {
        runBlocking { rig.med.logSymptom(Symptom.DIARRHEA, Severity.MILD, day = "2026-11-06") }
        show()
        logFromArea(Symptom.DIARRHEA, Severity.MILD)
        until { shown(app.kalil.ui.med.area.MED_HELP_SHEET_TAG) }
        compose.onNodeWithTag("care_ok").performScrollTo()
        compose.onNodeWithTag("care_ok").performClick()
        until { !shown(app.kalil.ui.med.area.MED_HELP_SHEET_TAG) }
    }

    @Test
    fun `FR-MA88 A-7 the hard-day help ends with the full help card - both tiers, the sources`() {
        show()
        with(rig) {
            compose.onNodeWithTag(app.kalil.ui.med.area.MED_FEEL_TAG).tap()
            until { shown(app.kalil.ui.med.area.MED_BODY_HARD_TAG) }
            compose.onNodeWithTag(app.kalil.ui.med.area.MED_BODY_HARD_TAG).tap()
        }
        until { shown("care_card") }
        listOf("care_now", "care_soon").forEach { assertThat(shown(it)).isTrue() }
        compose.onNode(hasText("Sources:", substring = true), true).assertExists()
        // A-14: the dial chip is Hebrew-only; this rig is English.
        assertThat(shown(app.kalil.ui.med.area.MED_DIAL_TAG)).isFalse()
    }

    @Test
    fun `F48_M2 F95_I1 A-2 vomiting - the fluids line in the feel sheet for that day only, the fluid goal unchanged`() {
        show()
        val goal = runBlocking { rig.t.db.profileDao().get()?.waterGoalMl }
        assertThat(shown(app.kalil.ui.med.area.MED_FLUIDS_TAG)).isFalse()
        logFromArea(Symptom.VOMITING, Severity.MILD)
        until { shown(app.kalil.ui.med.area.MED_FLUIDS_TAG) }
        assertThat(runBlocking { rig.t.db.profileDao().get()?.waterGoalMl }).isEqualTo(goal)
        rig.t.advance(day)
        rig.feelVm.refresh()
        until { !shown(app.kalil.ui.med.area.MED_FLUIDS_TAG) }
    }

    @Test
    fun `F48_M1 nausea mild then severe the same day - one row, the higher severity`() {
        show()
        logFromArea(Symptom.NAUSEA, Severity.MILD)
        until { rows().singleOrNull()?.severity == Severity.MILD }
        logFromArea(Symptom.NAUSEA, Severity.SEVERE)
        until { rows().singleOrNull()?.severity == Severity.SEVERE }
        assertThat(rows().single().id).isEqualTo("se-2026-11-07-NAUSEA")
    }

    @Test
    fun `F95_R1 a symptom saved in the feel sheet is the same row in Tools - Symptoms, editable there`() {
        var tools by androidx.compose.runtime.mutableStateOf(false)
        runBlocking {
            rig.med.setEnabled(true)
            rig.med.saveMedication(
                MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, "x"),
            )
        }
        compose.setContent { if (tools) rig.MedTools() else rig.MedArea() }
        until {
            runCatching {
                compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                    .performScrollToNode(hasTestTag(app.kalil.ui.med.area.MED_FEEL_TAG))
            }.isSuccess
        }
        logFromArea(Symptom.NAUSEA, Severity.MODERATE)
        until { rows().singleOrNull()?.id == "se-2026-11-07-NAUSEA" }
        compose.dismissOpenSheet()
        tools = true
        until { rig.toolsVm.ui.value.loaded }
        compose.onNodeWithTag(app.kalil.ui.med.area.toolsRowTag(app.kalil.ui.med.area.ToolsRow.SYMPTOMS)).performClick()
        val day = app.kalil.ui.med.area.symptomDayTag(java.time.LocalDate.of(2026, 11, 7))
        until { shown(day) }
        compose.onNodeWithTag(day).performClick()
        until { shown(app.kalil.ui.med.area.symptomRemoveTag("se-2026-11-07-NAUSEA")) }
        rig.toolsVm.setSeverity(rows().single(), Severity.MILD)
        until { rows().singleOrNull()?.severity == Severity.MILD }
        assertThat(rows().single().id).isEqualTo("se-2026-11-07-NAUSEA")
    }

    @Test
    fun `F48_R1 A-8 Undo of a logged symptom from the area's change bar - no row`() {
        show()
        val before = rig.bar.state.value?.group?.groupId
        logFromArea(Symptom.NAUSEA, Severity.MILD)
        until { rows().size == 1 }
        // Full-run race: Undo only once the bar shows this write's own group.
        until { rig.bar.state.value?.group?.groupId.let { it != null && it != before } }
        compose.waitForIdle()
        compose.onNode(hasText("Undo"), true).performClick()
        until { rows().isEmpty() }
    }

    private fun hasAnyAncestorTag(tag: String) = androidx.compose.ui.test.hasAnyAncestor(hasTestTag(tag))
}

/** The chips and the dots on their own: Other's words, rotation, TalkBack's text. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F48SideEffectChipsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val logged = mutableListOf<Triple<Symptom, Severity, String?>>()

    @Test
    fun `F48_B1 Other with no words is not saved and asks for a few - with words it is`() {
        compose.setContent { KalilTheme { SideEffectChips(emptyList(), { s, sev, n -> logged += Triple(s, sev, n) }) } }
        compose.onNodeWithTag("se_chip_OTHER").performClick()
        compose.onNodeWithTag("se_sev_MILD").performClick()
        assertThat(logged).isEmpty()
        compose.onNode(hasText("Write a few words first")).assertExists()
        "itchy".forEach { compose.onNodeWithTag("se_other").performTextInput(it.toString()) }
        compose.onNodeWithTag("se_sev_MILD").performClick()
        assertThat(logged).containsExactly(Triple(Symptom.OTHER, Severity.MILD, "itchy"))
    }

    @Test
    fun `F48_G1 budget 2 - a chip and its severity, and F48_I1 rotation keeps the open row, one save`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { SideEffectChips(emptyList(), { s, sev, n -> logged += Triple(s, sev, n) }) } }
        compose.onNodeWithTag("se_chip_NAUSEA").performClick() // tap 1
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("se_sev_MILD").performClick() // tap 2
        assertThat(logged).containsExactly(Triple(Symptom.NAUSEA, Severity.MILD, null))
        assertThat(compose.onAllNodes(hasTestTag("se_sev_MILD")).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `F48_U1 a chip logged today shows its severity`() {
        // 016 T734d: the dot strip left with the 1.8 screen — the dated table is Tools › Symptoms (T734aMedToolsTest).
        val today = java.time.LocalDate.of(2026, 11, 7)
        val row = MedSideEffectEntity("se", 0, 0, null, today.toString(), 0, Symptom.NAUSEA, Severity.MODERATE)
        compose.setContent { KalilTheme { SideEffectChips(listOf(row), { _, _, _ -> }) } }
        compose.onNode(hasText("Nausea · Moderate")).assertExists()
    }

    @Test
    fun `F48_U1 the care card's words - no diagnosis, no stop or skip, the sources line is there`() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val ids = listOf(
            app.kalil.R.string.med_help_now_title,
            app.kalil.R.string.med_help_now_1,
            app.kalil.R.string.med_help_now_2,
            app.kalil.R.string.med_help_soon_title,
            app.kalil.R.string.med_help_soon_1,
            app.kalil.R.string.med_help_soon_2,
            app.kalil.R.string.med_help_soon_3,
            app.kalil.R.string.med_help_soon_4,
            app.kalil.R.string.med_help_soon_5,
            app.kalil.R.string.med_help_soon_6,
            app.kalil.R.string.med_help_surgery,
            app.kalil.R.string.med_help_footer,
            app.kalil.R.string.med_help_sources,
            app.kalil.R.string.med_fluids_line,
        )
        listOf("en", "iw").forEach { lang ->
            val cfg = android.content.res.Configuration(ctx.resources.configuration)
            cfg.setLocale(java.util.Locale.forLanguageTag(lang))
            val res = ctx.createConfigurationContext(cfg).resources
            val words = ids.joinToString("\n") { res.getString(it) }.lowercase()
            listOf(
                "pancreatitis",
                "stop taking",
                "skip",
                "this might be",
                "הפסק",
                "דלג",
                "דלקת הלבלב",
                "ייתכן שזה",
            ).forEach {
                assertThat(words).doesNotContain(it)
            }
        }
        compose.setContent { KalilTheme { CareCardContent(leafletUrl = "example.org/leaflet") } }
        compose.onNode(hasText("Sources:", substring = true)).assertExists()
        compose.onNode(hasText("Open the leaflet")).assertExists()
    }
}
