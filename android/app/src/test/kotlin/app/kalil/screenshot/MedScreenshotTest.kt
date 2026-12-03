package app.kalil.screenshot

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.reminders.QuietHours
import app.kalil.ui.med.MedEmptyState
import app.kalil.ui.med.MedIntro
import app.kalil.ui.med.MedScreenActions
import app.kalil.ui.med.MedicationForm
import app.kalil.ui.med.MedicationScreen
import app.kalil.ui.med.ModulesContent
import app.kalil.ui.today.MedCardActions
import app.kalil.ui.today.MedicationCard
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

    /** T567 (FR-RX10, A-12): the form for a weekly injection at 23:00 — the quiet-hours line, arms off. */
    @Test
    fun `F47_M3 medication form`() = captureMatrix("med_form") {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MedicationForm(
                initial = MedSamples.injection.copy(timeMin = 23 * 60),
                today = LocalDate.of(2026, 11, 7),
                quiet = QuietHours(22 * 60 + 30, 7 * 60),
                onSave = {},
                onCancel = {},
            )
        }
    }

    /** T567 (FR-RX10, RX11, RX19): the medication screen — two medications, a dose change, doses with sites. */
    @Test
    fun `F47_M3 medication screen`() = captureMatrix("med_screen") {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MedicationScreen(MedSamples.state, MedScreenActions(), zone = MedSamples.zone)
        }
    }

    /** 010 T592 (FR-L32): the medication channel is off — the card on top of the screen. */
    @Test
    fun `F56_B2 medication reminders off card`() = captureMatrix("med_reminders_off") {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MedicationScreen(MedSamples.state, MedScreenActions(), zone = MedSamples.zone, remindersOff = true)
        }
    }

    /** T568 (FR-RX12, RX18, RX19, A-11): Today's card — unmarked + due, answered, the collapsed door, no medication. */
    @Test
    fun `F47_G1 today medication card`() = captureMatrix("med_card") {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            MedSamples.cards.forEach { MedicationCard(it, MedCardActions(), Modifier.padding(horizontal = 16.dp)) }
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
            app.kalil.ui.today.ProteinGapChips(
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
            app.kalil.ui.today.LowIntakeText(app.kalil.med.LowIntakeLine.DAY)
            app.kalil.ui.today.LowIntakeText(app.kalil.med.LowIntakeLine.REPEATED)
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
                val door = MedSamples.cards.first { it.model.collapsed }.copy(week4 = true)
                MedicationCard(door, MedCardActions(), Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                app.kalil.ui.med.VisitSummaryScreen(ui)
            } else {
                app.kalil.ui.med.SummaryPage(ui)
            }
        }
    }

    /** T562 (FR-RX03): the intro statement, then the empty place. */
    @Test
    fun `F46_G1 intro and empty state`() = captureMatrix("med_intro") {
        Column {
            MedIntro(onOk = {})
            MedEmptyState(onAdd = {}, onSkip = {})
        }
    }
}

/** Invented medications and doses for the module's screenshots and UI tests (no real person, no real prescription). */
object MedSamples {
    val zone: java.time.ZoneId = java.time.ZoneId.of("Asia/Jerusalem")

    private fun at(day: String, h: Int, m: Int = 0) =
        LocalDate.parse(day).atTime(h, m).atZone(zone).toInstant().toEpochMilli()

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
    private val tablet = injection.copy(
        id = "m2",
        name = "Sample tablet",
        form = app.kalil.core.med.MedForm.PILL,
        schedule = app.kalil.core.med.MedSchedule.DAILY,
        weekday = null,
        timeMin = 8 * 60,
        doseText = "1 tablet",
        doseChangesJson = "[]",
        instructions = null,
        notifSlot = 1,
        sortOrder = 1,
    )
    private val ended =
        tablet.copy(id = "m3", name = "Old sample", endedDay = "2026-10-20", notifSlot = 2, sortOrder = 2)

    private fun dose(
        med: String,
        day: String,
        h: Int,
        status: app.kalil.core.med.DoseStatus?,
        site: app.kalil.core.med.InjectionSite? = null,
    ) = app.kalil.data.entity.MedDoseEntity(
        id = "dose-$med-$day",
        createdAt = 0,
        updatedAt = 0,
        medicationId = med,
        logicalDay = day,
        dueAt = at(day, h),
        takenAt = if (status == app.kalil.core.med.DoseStatus.TAKEN) at(day, h, 4) else null,
        status = status,
        doseText = "x",
        site = site,
    )

    val state = app.kalil.ui.med.MedPlaceState(
        loaded = true,
        on = true,
        introSeen = true,
        medications = listOf(injection, tablet, ended),
        doses = listOf(
            dose("m2", "2026-11-07", 8, app.kalil.core.med.DoseStatus.TAKEN),
            dose("m1", "2026-11-05", 18, app.kalil.core.med.DoseStatus.TAKEN, app.kalil.core.med.InjectionSite.THIGH_L),
            dose("m2", "2026-11-04", 8, app.kalil.core.med.DoseStatus.SKIPPED),
            dose(
                "m1",
                "2026-10-29",
                18,
                app.kalil.core.med.DoseStatus.TAKEN,
                app.kalil.core.med.InjectionSite.ABDOMEN_R,
            ),
            dose("m1", "2026-10-22", 18, null),
        ),
        walk = app.kalil.movement.WalkWeek(minutes = 70, goal = 90, target = 150),
        stepsOn = true,
        today = LocalDate.parse("2026-11-07"),
        sideEffects = listOf(
            symptom("2026-11-07", app.kalil.core.med.Symptom.NAUSEA, app.kalil.core.med.Severity.MILD),
            symptom("2026-11-05", app.kalil.core.med.Symptom.NAUSEA, app.kalil.core.med.Severity.MODERATE),
            symptom("2026-11-01", app.kalil.core.med.Symptom.NAUSEA, app.kalil.core.med.Severity.SEVERE),
            symptom("2026-10-29", app.kalil.core.med.Symptom.CONSTIPATION, app.kalil.core.med.Severity.MILD),
        ),
    )

    private fun symptom(day: String, s: app.kalil.core.med.Symptom, sev: app.kalil.core.med.Severity) =
        app.kalil.data.entity.MedSideEffectEntity("se-$day-$s", 0, 0, null, day, at(day, 12), s, sev)

    private fun due(med: String, day: String, h: Int) =
        app.kalil.core.med.DueDose(med, LocalDate.parse(day), at(day, h))

    private fun card(
        now: Long,
        model: app.kalil.core.med.MedCardModel,
        doses: List<app.kalil.data.entity.MedDoseEntity> = emptyList(),
    ) =
        app.kalil.ui.med.MedCardUi(
            on = true,
            model = model,
            medications = listOf(injection.copy(leafletUrl = "example.org/leaflet"), tablet).associateBy { it.id },
            doses = doses.associateBy { it.id },
            suggestions = mapOf(
                "m1" to
                    app.kalil.core.med.SiteSuggestion(app.kalil.core.med.InjectionSite.THIGH_R, at("2026-10-22", 18)),
            ),
            now = now,
            zone = zone,
        )

    /** Thursday 5.11: the pill unmarked since 08:00 and the injection due at 18:00; after it; Friday; empty. */
    val cards = listOf(
        card(
            at("2026-11-05", 13),
            app.kalil.core.med.MedCardModel(
                listOf(
                    app.kalil.core.med.MedCardLine.Unmarked("m2", due("m2", "2026-11-05", 8), at("2026-11-06", 4)),
                    app.kalil.core.med.MedCardLine.Due("m1", due("m1", "2026-11-05", 18)),
                ),
                next = null,
                noMedication = false,
            ),
        ),
        card(
            at("2026-11-05", 19),
            app.kalil.core.med.MedCardModel(
                listOf(
                    app.kalil.core.med.MedCardLine.Answered(
                        "m1",
                        due("m1", "2026-11-05", 18),
                        app.kalil.core.med.DoseStatus.TAKEN,
                        due("m1", "2026-11-12", 18),
                    ),
                ),
                next = null,
                noMedication = false,
            ),
            listOf(dose("m1", "2026-11-05", 18, app.kalil.core.med.DoseStatus.TAKEN)),
        ),
        card(
            at("2026-11-06", 10),
            app.kalil.core.med.MedCardModel(emptyList(), due("m1", "2026-11-12", 18), noMedication = false),
        ).copy(fluids = true),
        card(at("2026-11-06", 10), app.kalil.core.med.MedCardModel(emptyList(), null, noMedication = true)),
    )
}
