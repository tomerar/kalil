package app.kalil.screenshot

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.reminders.QuietHours
import app.kalil.ui.med.MedEmptyState
import app.kalil.ui.med.MedIntro
import app.kalil.ui.med.MedScreenActions
import app.kalil.ui.med.MedicationForm
import app.kalil.ui.med.MedicationScreen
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
    )
}
