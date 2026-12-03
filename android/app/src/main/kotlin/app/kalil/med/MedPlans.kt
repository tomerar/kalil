package app.kalil.med

import app.kalil.core.med.DoseMark
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedPlan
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

fun MedDoseEntity.mark(): DoseMark = DoseMark(id, medicationId, status)

/** FR-RX19: the enabled sites (every site minus the ones he turned off, A-12). */
fun MedicationEntity.enabledSites(): Set<InjectionSite> = InjectionSite.entries.toSet() - SitesOff.decode(sitesOff)

/** The suggested next site for [med] from its live dose history. */
fun suggestSite(med: MedicationEntity, doses: List<MedDoseEntity>): SiteSuggestion? = SiteRotation.next(
    doses.filter { it.medicationId == med.id && it.deletedAt == null }
        .mapNotNull { d -> d.site?.let { SiteUse(it, d.takenAt ?: d.updatedAt) } },
    med.enabledSites(),
)
