package app.kalil.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseMark
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.HistoryLine
import app.kalil.core.med.HistoryLineKind
import app.kalil.core.med.HistoryWeek
import app.kalil.core.med.HungerWeek
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.ScheduleChange
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.core.med.SymptomDay
import app.kalil.core.med.SymptomEntry
import app.kalil.ui.med.area.HistoryMedUi
import app.kalil.ui.med.area.HungerContent
import app.kalil.ui.med.area.MedToolsUi
import app.kalil.ui.med.area.MedsActions
import app.kalil.ui.med.area.MedsContent
import app.kalil.ui.med.area.RemindersContent
import app.kalil.ui.med.area.SitesContent
import app.kalil.ui.med.area.SitesUi
import app.kalil.ui.med.area.SymptomsContent
import app.kalil.ui.med.area.ToolsRows
import app.kalil.ui.med.area.WeekCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 016 T734a (FR-MA94, FR-MA95; screens 18–20): Tools — the eight rows, History by week (taken, not taken, not marked,
 * still open, an extra, a schedule change), the Sites, Symptoms and Hunger sheets' bodies. Hebrew light at 100 / 200 %,
 * dark English at 100 %. T734b adds „התרופות שלי“ and „תזכורות“. Invented names only (`MedSamples`).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MedToolsScreenshotTest {
    private val variants = listOf(
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 1f),
        ScreenshotVariant(dark = false, hebrew = true, fontScale = 2f),
        ScreenshotVariant(dark = true, hebrew = false, fontScale = 1f),
    )

    private val med = MedSamples.injection
    private val zone = MedSamples.zone

    private fun at(day: String, h: Int, m: Int = 0) =
        LocalDate.parse(day).atTime(h, m).atZone(zone).toInstant().toEpochMilli()

    private fun due(day: String) = DueDose(med.id, LocalDate.parse(day), at(day, 18))

    private fun line(day: String, kind: HistoryLineKind, status: DoseStatus? = null, site: InjectionSite? = null) =
        HistoryLine(
            day = LocalDate.parse(day),
            at = if (status == DoseStatus.TAKEN) at(day, 18, 4) else at(day, 18),
            kind = kind,
            due = due(day),
            mark = status?.let {
                DoseMark(
                    "dose-${med.id}-$day",
                    med.id,
                    it,
                    takenAt = if (it == DoseStatus.TAKEN) at(day, 18, 4) else null,
                    site = site,
                    doseText = "2.5 mg",
                )
            },
        )

    private val weeks = listOf(
        HistoryWeek(
            LocalDate.parse("2026-11-01"),
            listOf(
                HistoryLine(
                    LocalDate.parse("2026-11-06"),
                    at("2026-11-06", 9, 30),
                    HistoryLineKind.EXTRA,
                    null,
                    DoseMark("extra-1", med.id, DoseStatus.TAKEN, takenAt = at("2026-11-06", 9, 30)),
                ),
                line("2026-11-05", HistoryLineKind.ASKING),
            ),
            listOf(ScheduleChange(LocalDate.parse("2026-11-02"), MedSchedule.WEEKLY, 4, 18 * 60)),
        ),
        HistoryWeek(LocalDate.parse("2026-10-25"), listOf(line("2026-10-29", HistoryLineKind.UNMARKED)), emptyList()),
        HistoryWeek(
            LocalDate.parse("2026-10-18"),
            listOf(line("2026-10-22", HistoryLineKind.SKIPPED, DoseStatus.SKIPPED)),
            emptyList(),
        ),
        HistoryWeek(
            LocalDate.parse("2026-10-11"),
            listOf(line("2026-10-15", HistoryLineKind.TAKEN, DoseStatus.TAKEN, InjectionSite.ABDOMEN_R)),
            emptyList(),
        ),
    )

    private val ui = MedToolsUi(
        loaded = true,
        on = true,
        today = LocalDate.parse("2026-11-07"),
        zone = zone,
        marked = 3,
        history = listOf(HistoryMedUi(med, weeks)),
        sites = listOf(
            SitesUi(
                med = med,
                suggested = InjectionSite.THIGH_L,
                last = listOf(
                    LocalDate.parse("2026-10-29") to InjectionSite.ABDOMEN_R,
                    LocalDate.parse("2026-10-15") to InjectionSite.ABDOMEN_L,
                ),
                enabled = InjectionSite.entries.toSet() - InjectionSite.ARM_R - InjectionSite.ARM_L,
            ),
        ),
        symptoms = listOf(
            SymptomDay(
                LocalDate.parse("2026-11-07"),
                listOf(
                    SymptomEntry("s1", LocalDate.parse("2026-11-07"), Symptom.NAUSEA, Severity.MILD),
                    SymptomEntry("s2", LocalDate.parse("2026-11-07"), Symptom.FATIGUE, Severity.MODERATE),
                ),
            ),
            SymptomDay(
                LocalDate.parse("2026-10-30"),
                listOf(SymptomEntry("s3", LocalDate.parse("2026-10-30"), Symptom.CONSTIPATION, Severity.SEVERE)),
            ),
        ),
        hunger = listOf(
            HungerWeek(LocalDate.parse("2026-11-01"), 4, 6),
            HungerWeek(LocalDate.parse("2026-10-25"), 6, 3),
        ),
    )

    private fun sheet(content: @androidx.compose.runtime.Composable () -> Unit) =
        @androidx.compose.runtime.Composable {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
                    content()
                }
            }
        }

    /** Design review DS-16: tall enough that the 200 % golden shows all eight rows, the last one not cut. */
    @Test
    @Config(qualifiers = "w411dp-h1400dp-xxhdpi")
    fun list() = captureMatrix("med_tools", variants) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(vertical = 16.dp)) { ToolsRows(ui) {} }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xxhdpi")
    fun history() = captureMatrix("med_tools_history", variants) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(vertical = 16.dp), Arrangement.spacedBy(12.dp)) {
                weeks.forEach { w -> WeekCard(med, w, names = false, zone = zone) {} }
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xxhdpi")
    fun sites() = captureMatrix("med_tools_sites", variants, sheet { SitesContent(ui.sites) { _, _, _ -> } })

    @Test fun symptoms() = captureMatrix("med_tools_symptoms", variants, sheet { SymptomsContent(ui) {} })

    @Test fun hunger() = captureMatrix("med_tools_hunger", variants, sheet { HungerContent(ui) })

    // T734b: „התרופות שלי“ (two active, one ended, a dose count) and „תזכורות“ (notifications off in Android).
    private val tablet = med.copy(
        id = "m2",
        name = "Sample tablet",
        form = app.kalil.core.med.MedForm.PILL,
        schedule = MedSchedule.DAILY,
        weekday = null,
        timeMin = 8 * 60,
        doseText = "1 tablet",
        instructions = null,
        sortOrder = 1,
    )
    private val pages = ui.copy(
        meds = listOf(
            med.copy(supplyPerPack = 4, supplyCount = 2),
            tablet,
            tablet.copy(id = "m3", name = "Old sample", endedDay = "2026-10-20", sortOrder = 2),
        ),
        supplyLeft = mapOf(med.id to 2),
    )

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xxhdpi")
    fun meds() = captureMatrix("med_tools_meds", variants) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(vertical = 16.dp)) { MedsContent(pages, MedsActions()) }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xxhdpi")
    fun reminders() = captureMatrix("med_tools_reminders", variants) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(vertical = 16.dp)) {
                RemindersContent(pages, notificationsOff = true, onFixNotifications = {}, onForm = {}) { _, _, _, _ -> }
            }
        }
    }
}
