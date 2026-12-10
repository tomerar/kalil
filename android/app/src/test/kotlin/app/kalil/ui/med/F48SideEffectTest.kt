package app.kalil.ui.med

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
 * 009 T569 (FR-RX25, RX30…RX34; A-11; P10 budgets): side effects from Today's card, the care card and the fluids line.
 * TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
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

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun rows(): List<MedSideEffectEntity> = runBlocking { rig.med.sideEffectsSince("2026-01-01") }

    /** The module on with a weekly injection on Thursdays: Saturday shows the collapsed door (A-11). */
    private fun show() {
        runBlocking {
            rig.med.setEnabled(true)
            rig.med.saveMedication(
                MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, "x"),
            )
        }
        rig.withMed = true
        compose.setContent { rig.Today() }
        until { rig.screenLoaded() } // B41: tap once the screen is in
        until {
            runCatching {
                compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                    .performScrollToNode(hasTestTag("med_feel"))
            }.isSuccess
        }
    }

    private fun logFromToday(symptom: Symptom, severity: Severity) = with(rig) {
        // 011 T611: the med card sits under the area cards — bring it into view before the tap.
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasTestTag("med_feel"))
        compose.onNodeWithTag("med_feel").tap()
        until { shown("se_chip_${symptom.name}") }
        compose.onNodeWithTag("se_chip_${symptom.name}").tap()
        until { shown("se_sev_${severity.name}") }
        compose.onNodeWithTag("se_sev_${severity.name}").tap()
    }

    @Test
    fun `F48_G2 A-11 a non-dose day - the door is there, a side effect in 3 taps from Today`() {
        show()
        assertThat(shown("med_card")).isTrue() // 011 D11-04: the one area card, with A-11's door under it
        logFromToday(Symptom.CONSTIPATION, Severity.MODERATE)
        until { rows().size == 1 }
        assertThat(rows().single().symptom).isEqualTo(Symptom.CONSTIPATION)
        assertThat(rows().single().severity).isEqualTo(Severity.MODERATE)
        assertThat(rig.taps).isEqualTo(3)
        // 016 A-1 (on purpose): not on Today's bar any more — the area's bar offers its Undo (no snackbar).
        compose.waitForIdle()
        assertThat(shown(app.kalil.ui.changes.CHANGE_BAR_TAG)).isFalse()
        rig.bar.medAreaShown(true)
        until { shown(app.kalil.ui.changes.CHANGE_BAR_TAG) }
        assertThat(shown("care_card")).isFalse() // not a red flag
    }

    @Test
    fun `F48_B2 severe stomach pain opens the care card once, emergency block first - not again the same day`() {
        show()
        logFromToday(Symptom.STOMACH_PAIN, Severity.SEVERE)
        until { shown("care_card") }
        val now = compose.onNodeWithTag("care_now").fetchSemanticsNode().boundsInRoot.top
        val soon = compose.onNodeWithTag("care_soon").fetchSemanticsNode().boundsInRoot.top
        assertThat(now).isLessThan(soon)
        compose.onNodeWithTag("care_ok").performClick()
        until { !shown("care_card") }
        rig.taps = 0
        rig.bar.medAreaShown(true) // 016 A-1 (on purpose): the bar that carries a MED change is the area's
        logFromToday(Symptom.STOMACH_PAIN, Severity.SEVERE)
        until {
            rows().size == 1 && shown(app.kalil.ui.changes.CHANGE_BAR_TAG) && rig.barOnNewest()
        }
        compose.waitForIdle()
        assertThat(shown("care_card")).isFalse()
    }

    @Test
    fun `F48_E1 diarrhea on two days running opens the card once on the second day`() {
        runBlocking { rig.med.logSymptom(Symptom.DIARRHEA, Severity.MILD, day = "2026-11-06") }
        show()
        logFromToday(Symptom.DIARRHEA, Severity.MILD)
        until { shown("care_card") }
        compose.onNodeWithTag("care_ok").performClick()
        until { !shown("care_card") }
    }

    @Test
    fun `A-11 the care card is 2 taps from Today - the card opens the Medication area, then its help`() {
        // 011 D11-04: the card's ⋮ is gone; „מתי לפנות לעזרה“ is the Medication area's (med_help), one tap in.
        show()
        assertThat(shown("med_card_menu")).isFalse()
        with(rig) { compose.onNode(hasTestTag("med_card_open"), true).tap() }
        assertThat(rig.medOpened).isEqualTo(1)
        assertThat(rig.taps).isEqualTo(1)
        // Tap 2, the area's „מתי לפנות לעזרה“ → the care card: F47MedicationScreenTest (med_help).
    }

    @Test
    fun `F48_M2 vomiting - the fluids line on the card for that day only, the fluid goal unchanged`() {
        show()
        val goal = rig.vm.state.value.waterGoalMl
        assertThat(shown("med_fluids")).isFalse()
        logFromToday(Symptom.VOMITING, Severity.MILD)
        until { shown("med_fluids") }
        assertThat(rig.vm.state.value.waterGoalMl).isEqualTo(goal)
        rig.t.advance(day)
        rig.medVm.refresh()
        until { !shown("med_fluids") }
    }

    @Test
    fun `F48_R1 Undo of a logged symptom from the snackbar - no row`() {
        show()
        rig.bar.medAreaShown(true) // 016 A-1 (on purpose): the Undo is the area's bar
        logFromToday(Symptom.NAUSEA, Severity.MILD)
        until { rows().size == 1 }
        until { compose.onAllNodes(hasText("Undo")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Undo")).performClick()
        until { rows().isEmpty() }
    }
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
    fun `F48_U1 a chip logged today shows its severity, each dot row is read as text`() {
        val today = java.time.LocalDate.of(2026, 11, 7)
        val row = MedSideEffectEntity("se", 0, 0, null, today.toString(), 0, Symptom.NAUSEA, Severity.MODERATE)
        compose.setContent {
            KalilTheme {
                androidx.compose.foundation.layout.Column {
                    SideEffectChips(listOf(row), { _, _, _ -> })
                    SymptomDots(
                        app.kalil.core.med.SideEffects.recent(
                            listOf(
                                app.kalil.core.med.SymptomLog(today, Symptom.NAUSEA, Severity.MODERATE),
                                app.kalil.core.med.SymptomLog(today.minusDays(2), Symptom.NAUSEA, Severity.MILD),
                            ),
                            today,
                        ),
                        today,
                    )
                }
            }
        }
        compose.onNode(hasText("Nausea · Moderate")).assertExists()
        compose.onNode(hasContentDescription("Nausea: 2 days in the last 4 weeks, strongest Moderate")).assertExists()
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
