package app.kalil.ui.med

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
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

/**
 * 009 T572 (FR-RX46; NC-6 (a)): the week-4 line on Today's medication card — once, from three weeks after the first
 * start; „פתח“ opens the summary and „לא עכשיו“ hides it for good (device-local, survives a restart). TestDb: Saturday
 * 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F52Week4CardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
        MedSummaryRequest.pending.value = false
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun show(startDay: String) {
        runBlocking {
            rig.med.setEnabled(true)
            rig.med.saveMedication(
                MedDraft(
                    "Example injection",
                    MedForm.INJECTION,
                    MedSchedule.WEEKLY,
                    4,
                    18 * 60,
                    "as prescribed",
                    startDay = startDay,
                ),
            )
        }
        rig.withMed = true
        compose.setContent { rig.Today() }
        until {
            runCatching {
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("med_feel"))
            }.isSuccess
        }
    }

    private fun scrollTo(tag: String) = until {
        runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag)) }.isSuccess
    }

    @Test
    fun `F52_G2 three weeks after the start - the line, Open opens the summary and hides it`() = with(rig) {
        show("2026-10-17")
        scrollTo("med_week4")
        compose.onNodeWithTag("med_week4_open").tap()
        until { MedSummaryRequest.pending.value && medOpened == 1 }
        until { !shown("med_week4") }
        // D9-05: „once“ is stored in med_settings (backed up), so a restore on a new phone keeps it.
        assertThat(runBlocking { med.settings()!!.summaryOffers.split(',') }).contains("week4")
    }

    @Test
    fun `F52_G2 Not now hides it for good - not after a restart either`() = with(rig) {
        show("2026-10-10")
        scrollTo("med_week4")
        compose.onNodeWithTag("med_week4_later").tap()
        until { !shown("med_week4") }
        assertThat(MedSummaryRequest.pending.value).isFalse()
        restartMed()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(shown("med_week4")).isFalse()
    }

    @Test
    fun `F52_G2 two weeks in - no line yet`() {
        show("2026-10-25")
        compose.waitForIdle()
        assertThat(shown("med_week4")).isFalse()
    }
}
