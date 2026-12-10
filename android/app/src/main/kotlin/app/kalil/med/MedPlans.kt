package app.kalil.med

import app.kalil.core.med.DoseChange
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.DoseMark
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedPlan
import app.kalil.core.med.ScheduleChange
import app.kalil.core.med.SiteRotation
import app.kalil.core.med.SiteSuggestion
import app.kalil.core.med.SiteUse
import app.kalil.core.med.SitesOff
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedicationEntity
import java.time.LocalDate

/** The schedule's view of a medication row (the dose text is never part of it, FR-RX70). */
fun MedicationEntity.plan(): MedPlan = MedPlan(
    id = id,
    schedule = schedule,
    weekday = weekday,
    timeMin = timeMin,
    startDay = LocalDate.parse(startDay),
    endedDay = endedDay?.let { LocalDate.parse(it) },
)

/** 016 A-16: the row as `MedWeek`, the level and the dose periods read it (the time, amount, site and text). */
fun MedDoseEntity.mark(): DoseMark = DoseMark(
    id = id,
    medicationId = medicationId,
    status = status,
    takenAt = takenAt,
    doseMg = doseMg,
    site = site,
    doseText = doseText,
)

/** 016 A-23: the schedule timeline stored with the dose changes (empty = the current plan from the start day). */
fun MedicationEntity.schedules(): List<ScheduleChange> = DoseChanges.decodeSchedules(doseChangesJson)

/** 016 A-17: the amount (text and mg) in effect on [date]; the current values when there is no entry. */
fun MedicationEntity.doseOn(date: LocalDate): DoseChange =
    DoseChanges.inEffect(DoseChanges.decode(doseChangesJson), date) ?: DoseChange(date, doseText, doseMg, ingredient)

/** FR-RX19: the enabled sites (every site minus the ones he turned off, A-12). */
fun MedicationEntity.enabledSites(): Set<InjectionSite> = InjectionSite.entries.toSet() - SitesOff.decode(sitesOff)

/** The suggested next site for [med] from its live dose history. */
fun suggestSite(med: MedicationEntity, doses: List<MedDoseEntity>): SiteSuggestion? = SiteRotation.next(
    doses.filter { it.medicationId == med.id && it.deletedAt == null }
        .mapNotNull { d -> d.site?.let { SiteUse(it, d.takenAt ?: d.updatedAt) } },
    med.enabledSites(),
)
