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
    note = note,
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

/** 016 FR-MA34: one scheduled medication's hero state at [now] (A-32: from all of its live dose rows). */
@Suppress("LongParameterList") // the medication, its rows and the clock, as MedWeek.state's inputs
fun MedicationEntity.hero(
    doses: List<MedDoseEntity>,
    off: List<app.kalil.core.med.OffRange>,
    now: Long,
    zone: java.time.ZoneId,
    dayStartHour: Int,
): app.kalil.core.med.HeroState = app.kalil.core.med.MedWeek.state(
    plan(),
    schedules(),
    doses.filter { it.medicationId == id && it.deletedAt == null }.map { it.mark() },
    off,
    eveMin,
    now,
    zone,
    dayStartHour,
)

/**
 * 016 FR-MA34: the hero medication — the scheduled (weekly or daily) one whose state ranks first — and its state;
 * null when none is scheduled. The More tile and the area header follow it.
 */
@Suppress("LongParameterList")
fun heroOf(
    meds: List<MedicationEntity>,
    doses: List<MedDoseEntity>,
    off: List<app.kalil.core.med.OffRange>,
    now: Long,
    zone: java.time.ZoneId,
    dayStartHour: Int,
): Pair<MedicationEntity, app.kalil.core.med.HeroState>? {
    // An ended medication stays in: its last dose can still ask for 6 days (A-23); MedWeek says NONE after that.
    val states = meds.filter { it.schedule != app.kalil.core.med.MedSchedule.NONE }
        .associateWith { it.hero(doses, off, now, zone, dayStartHour) }
    val id = app.kalil.core.med.MedWeek.rank(
        states.map { (m, s) -> app.kalil.core.med.MedHero(m.id, s, m.sortOrder) },
        now,
    ) ?: return null
    return states.entries.first { it.key.id == id }.toPair()
}
