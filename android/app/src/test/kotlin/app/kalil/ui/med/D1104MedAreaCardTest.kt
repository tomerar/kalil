package app.kalil.ui.med

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.entity.MedDoseEntity
import app.kalil.med.MedDraft
import app.kalil.med.MedSave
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

/**
 * 011 drift D11-04 (FR-H02, ux §2.2, the function table, A-10): home shows ONE medication area card — summary and a
 * „נלקח“ pill. No ⋮, no inline site chips (an injection's sites are a sheet: 1 → 2 taps), no week-4 offer and no own
 * „בטל“: a dose answer's Undo is the change bar's. D-80: the card never shows a dose amount.
 * TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class D1104MedAreaCardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) =
        compose.eventually(timeoutMs = 30_000) { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun anyTagStartsWith(prefix: String) = compose.onAllNodes(
        androidx.compose.ui.test.SemanticsMatcher("tag starts with $prefix") { n ->
            n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { "" }.startsWith(prefix)
        },
    ).fetchSemanticsNodes().isNotEmpty()

    private fun card() = until {
        runCatching {
            compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(hasTestTag("med_card"))
        }.isSuccess &&
            shown("med_card")
    }

    private fun medication(form: MedForm, schedule: MedSchedule, minute: Int = 11 * 60, startDay: String? = null) =
        runBlocking {
            rig.med.setEnabled(true)
            val draft = MedDraft(
                "Example med",
                form,
                schedule,
                6.takeIf { schedule == MedSchedule.WEEKLY },
                minute,
                "as prescribed",
                startDay = startDay,
            )
            (rig.med.saveMedication(draft) as MedSave.Saved).id
        }

    private fun rows(): List<MedDoseEntity> = runBlocking { rig.med.doses() }

    private fun show() {
        rig.withMed = true
        compose.setContent { rig.Today() }
        until { rig.screenLoaded() } // B41: tap once the screen is in
        card()
    }

    @Test
    fun `a tablet - one card, one Taken pill, one tap - Undo only in the change bar`() {
        val id = medication(MedForm.PILL, MedSchedule.DAILY)
        show()
        until { shown("med_taken_$id") }
        assertThat(shown("med_card_menu")).isFalse() // no ⋮ on home
        assertThat(anyTagStartsWith("med_site_")).isFalse()
        assertThat(shown("med_week4")).isFalse()
        with(rig) { compose.onNodeWithTag("med_taken_$id").tap() }
        until { rows().singleOrNull()?.status == DoseStatus.TAKEN }
        assertThat(rig.taps).isEqualTo(1)
        // The card reads as one node: „התרופה שלי, Example med · נלקח 13:00 · הבא: …“.
        until {
            compose.onAllNodes(
                androidx.compose.ui.test.hasContentDescription("Taken 13:00", substring = true),
                true,
            ).fetchSemanticsNodes().isNotEmpty()
        }
        assertThat(anyTagStartsWith("med_undo_")).isFalse() // never two Undo surfaces for one change
        // 016 A-1 (on purpose): Today's bar no longer carries a medication change; the same group's „בטל“ is the
        // area's bar (the frame shows MED groups only inside MedDest).
        compose.waitForIdle()
        assertThat(shown(app.kalil.ui.changes.CHANGE_BAR_TAG)).isFalse()
        rig.bar.medAreaShown(true)
        until { shown(app.kalil.ui.changes.CHANGE_BAR_TAG) && rig.barOnNewest() } // B41: the dose's own bar
        rig.bar.act()
        until { rows().isEmpty() }
        until { shown("med_taken_$id") }
    }

    @Test
    fun `an injection - Taken opens the site sheet with the suggestion chosen - two taps`() {
        val id = medication(MedForm.INJECTION, MedSchedule.WEEKLY)
        show()
        until { shown("med_taken_$id") }
        assertThat(anyTagStartsWith("med_site_")).isFalse()
        with(rig) {
            compose.onNodeWithTag("med_taken_$id").tap() // 1: the sheet
            until { shown("med_site_ABDOMEN_R") && shown("med_sheet_taken") }
            compose.onNodeWithTag("med_sheet_taken").tap() // 2
        }
        until { rows().size == 1 }
        assertThat(rows().single().site).isEqualTo(InjectionSite.ABDOMEN_R)
        assertThat(rig.taps).isEqualTo(2)
    }

    @Test
    fun `the week-4 summary offer is not on home - the card opens the medication area`() {
        medication(MedForm.INJECTION, MedSchedule.WEEKLY, startDay = "2026-10-10")
        show()
        compose.waitForIdle()
        assertThat(shown("med_week4")).isFalse()
        with(rig) { compose.onNode(hasTestTag("med_card_open"), true).tap() }
        assertThat(rig.medOpened).isEqualTo(1)
    }
}
