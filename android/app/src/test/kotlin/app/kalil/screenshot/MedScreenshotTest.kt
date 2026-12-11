package app.kalil.screenshot

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.med.MedIntro
import app.kalil.ui.med.ModulesContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** 009: the medication module's screens, full matrix (he/en, light/dark, 100/200 %). Invented names only. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MedScreenshotTest {
    /** T562 (FR-RX02): Settings › מתקדם › „מודולים נוספים“ — off (what every 1.7 user sees) and on. */
    @Test
    fun `F46_G1 optional modules section`() = captureMatrix("med_modules") {
        Column {
            ModulesContent(on = false, highlighted = false, onChange = {})
            ModulesContent(on = true, highlighted = true, onChange = {})
        }
    }

    /** T569 (FR-RX33): „מתי לפנות לעזרה“ — the emergency block first, the sources, the leaflet link. */
    @Test
    fun `F48_U1 care card`() = captureMatrix("med_care") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            app.kalil.ui.med.CareCardContent(leafletUrl = "example.org/leaflet")
        }
    }

    /** T570 (FR-RX21, RX23, RX24): the protein chips (one from the bank) and the two low-intake lines. */
    @Test
    fun `F49_U1 protein chips and low-intake lines`() = captureMatrix("med_protein") {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
        ) {
            app.kalil.ui.med.area.ProteinGapChips(
                app.kalil.core.med.ProteinGapResult(
                    60,
                    listOf(
                        app.kalil.core.med.ProteinFood("a", "Protein yogurt", 20.0, 150.0, 4, false, false),
                        app.kalil.core.med.ProteinFood("b", "Tuna salad", 25.0, 220.0, 3, false, false),
                        app.kalil.core.med.ProteinFood("c", "Cottage cheese 5%", 11.0, 95.0, 0, false, false, true),
                    ),
                ),
                onChip = {},
            )
            app.kalil.ui.med.area.LowIntakeText(app.kalil.med.LowIntakeLine.DAY)
            app.kalil.ui.med.area.LowIntakeText(app.kalil.med.LowIntakeLine.REPEATED)
        }
    }

    /** T571 (FR-RX60…RX62): dated, undated and done tasks with their reminders and repeats. */
    @Test
    fun `F51_U1 medical tasks`() = captureMatrix("med_tasks") {
        val today = java.time.LocalDate.of(2026, 12, 3)

        fun task(id: String, kind: app.kalil.core.med.MedTaskKind, due: String?, created: Long = 0) =
            app.kalil.data.entity.MedTaskEntity(id, created, created, kind = kind, dueDay = due)
        val tasks = listOf(
            task("a", app.kalil.core.med.MedTaskKind.FOLLOW_UP, "2026-12-15")
                .copy(title = "Dr. Example", remindDaysBefore = 1, remindAtMin = 9 * 60),
            task("b", app.kalil.core.med.MedTaskKind.RENEWAL, "2027-01-02").copy(repeatMonths = 3),
            task("c", app.kalil.core.med.MedTaskKind.BLOOD_TEST, null, created = 5),
            task("d", app.kalil.core.med.MedTaskKind.DIETITIAN, "2026-11-20").copy(doneAt = 9),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
            app.kalil.ui.med.MedTasksSection(tasks, today, app.kalil.ui.med.MedTaskActions(), Modifier.padding(16.dp))
        }
    }

    /** T572 (FR-RX44…RX46): the summary screen with a real render in the shown language, and the week-4 line. */
    @Test
    fun `F52_U1 visit summary`() = captureMatrix("med_summary") { SummarySample(withControls = true) }

    /** T572: the page itself (what the PDF and the text share carry), in the shown language. */
    @Test
    fun `F52_U2 visit summary page`() = captureMatrix("med_summary_page") { SummarySample(withControls = false) }

    @androidx.compose.runtime.Composable
    private fun SummarySample(withControls: Boolean) {
        val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
        val hebrew = language == "iw" || language == "he"
        val zone = java.time.ZoneId.of("Asia/Bangkok")
        val d = { m: Int, day: Int -> java.time.LocalDate.of(2026, m, day) }
        val plan = app.kalil.core.med.MedPlan("m1", app.kalil.core.med.MedSchedule.WEEKLY, 4, 18 * 60, d(10, 1))
        val input = app.kalil.core.med.SummaryInput(
            from = d(11, 6),
            to = d(12, 3),
            now = 0,
            zone = zone,
            name = "Example Name",
            questions = app.kalil.ui.components.isolate("Example question?"),
            medications = listOf(
                app.kalil.core.med.SummaryMedInput(
                    plan,
                    "Example injection",
                    app.kalil.core.med.MedForm.INJECTION,
                    listOf(app.kalil.core.med.DoseChange(d(10, 1), "as prescribed")),
                ),
            ),
            trend = (0..27).associate { d(11, 6).plusDays(it.toLong()) to 92.0 - it * 0.05 },
            eating = (6..30).map { app.kalil.core.med.SummaryEatingDay(d(11, it), 1700, 110.0, true, true, false) },
            proteinTargetG = 140.0,
            waterGoalMl = 2500,
        )
        val text = app.kalil.core.med.VisitSummaryText.render(
            app.kalil.core.med.VisitSummary.build(input),
            app.kalil.med.ResSummaryStrings(
                androidx.compose.ui.platform.LocalResources.current,
                androidx.compose.ui.platform.LocalConfiguration.current.locales[0],
            ),
            zone,
        )
        val lang = if (hebrew) app.kalil.med.SummaryLanguage.HE else app.kalil.med.SummaryLanguage.EN
        val ui = app.kalil.ui.med.SummaryUi(
            app.kalil.med.SummaryRange.W4,
            lang,
            "Example Name",
            "Example question?",
            text,
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
            if (withControls) {
                app.kalil.ui.med.VisitSummaryScreen(ui)
            } else {
                app.kalil.ui.med.SummaryPage(ui)
            }
        }
    }

    /** T562 (FR-RX03): the intro statement (016 T734d: the 1.8 empty place is gone; the area's empty state: T730b). */
    @Test
    fun `F46_G1 intro and empty state`() = captureMatrix("med_intro") {
        Column {
            MedIntro(onOk = {})
        }
    }
}

/** Invented medications and doses for the module's screenshots and UI tests (no real person, no real prescription). */
object MedSamples {
    val zone: java.time.ZoneId = java.time.ZoneId.of("Asia/Jerusalem")

    val injection = app.kalil.data.entity.MedicationEntity(
        id = "m1",
        createdAt = 0,
        updatedAt = 0,
        name = "Example injection",
        form = app.kalil.core.med.MedForm.INJECTION,
        schedule = app.kalil.core.med.MedSchedule.WEEKLY,
        weekday = 4,
        timeMin = 18 * 60,
        doseText = "5 units as prescribed",
        doseChangesJson = app.kalil.core.med.DoseChanges.encode(
            listOf(
                app.kalil.core.med.DoseChange(LocalDate.parse("2026-10-01"), "2 units as prescribed"),
                app.kalil.core.med.DoseChange(LocalDate.parse("2026-10-29"), "5 units as prescribed"),
            ),
        ),
        instructions = "With or without food",
        startDay = "2026-10-01",
        sitesOff = app.kalil.core.med.SitesOff.encode(app.kalil.core.med.SitesOff.DEFAULT_OFF),
        reminderOn = true,
        notifSlot = 0,
        sortOrder = 0,
    )
}
