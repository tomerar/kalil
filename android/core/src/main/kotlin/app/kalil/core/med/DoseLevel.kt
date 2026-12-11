package app.kalil.core.med

import app.kalil.core.logicalday.LogicalDay
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.exp
import kotlin.math.ln

/**
 * D-120 (FR-MA71): one ingredient's average-model constants, from its US label §12.3 (`docs/medication-method.md` §3,
 * checked by `MedicationMethodTest`). [kaPerH] is the one fitted constant: it puts the peak inside the label's range.
 */
data class PkParams(val halfLifeH: Double, val bioavailability: Double, val kaPerH: Double) {
    /** The elimination rate, ln 2 / half-life, per hour. */
    val ke: Double get() = ln(2.0) / halfLifeH

    /** The model's time of peak after one dose, in hours: ln(ka/ke) / (ka − ke). */
    val peakH: Double get() = ln(kaPerH / ke) / (kaPerH - ke)

    /** „איך חישבתי“ (FR-MA74): the peak in whole hours and the availability in whole percent. */
    val peakHours: Int get() = kotlin.math.round(peakH).toInt()
    val bioavailabilityPercent: Int get() = kotlin.math.round(bioavailability * PERCENT).toInt()

    private companion object {
        const val PERCENT = 100
    }
}

/**
 * 016 T725 (FR-MA70…MA73, D-120 amends D-80, A-13, A-30, A-37): the estimated amount from his **marked** doses — an
 * average model, never a measurement. Nothing here is saved, and nothing in Kalil reads it to decide anything
 * (FR-MA73): it is drawn as a curve with „איך חישבתי“, and that is all.
 *
 * One compartment with first-order absorption: a dose D at t₀ gives D·F·ka/(ka−ke)·(e^(−ke·Δ) − e^(−ka·Δ))
 * at Δ = t − t₀
 * hours ≥ 0; the level is the sum over doses.
 */
object DoseLevel {
    /** FR-MA72: a point every 3 hours over the last 28 days, up to now. */
    const val STEP_HOURS = 3
    const val WINDOW_DAYS = 28
    private const val HOUR_MILLIS = 3_600_000.0

    /** FR-MA71, A-37 (re-read 2026-12-10): tirzepatide 120 h / 0.80 / 0.10; semaglutide 168 h / 0.89 / 0.05. */
    val PARAMS: Map<Ingredient, PkParams> = mapOf(
        Ingredient.TIRZEPATIDE to PkParams(halfLifeH = 120.0, bioavailability = 0.80, kaPerH = 0.10),
        Ingredient.SEMAGLUTIDE to PkParams(halfLifeH = 168.0, bioavailability = 0.89, kaPerH = 0.05),
    )

    /** FR-MA70: a weekly injection, a listed ingredient, and at least one TAKEN mark with an mg he typed. */
    fun eligible(form: MedForm, schedule: MedSchedule, ingredient: Ingredient?, marks: List<DoseMark>): Boolean =
        form == MedForm.INJECTION &&
            schedule == MedSchedule.WEEKLY &&
            ingredient != null &&
            ingredient in PARAMS &&
            marks.any { it.status == DoseStatus.TAKEN && it.doseMg != null && it.takenAt != null }

    /** The estimate at [t] from [doses] (taken instant → mg); a dose after [t] adds nothing. */
    fun at(t: Long, doses: List<Pair<Long, Double>>, p: PkParams): Double {
        val ka = p.kaPerH
        val ke = p.ke
        return doses.sumOf { (t0, mg) ->
            if (t < t0) {
                0.0
            } else {
                val dt = (t - t0) / HOUR_MILLIS
                mg * p.bioavailability * ka / (ka - ke) * (exp(-ke * dt) - exp(-ka * dt))
            }
        }
    }

    /** FR-MA72: a point every [STEP_HOURS] from [to] (now, the right edge) back to [from], oldest first. */
    fun series(from: Long, to: Long, doses: List<Pair<Long, Double>>, p: PkParams): List<Pair<Long, Double>> {
        val step = STEP_HOURS * HOUR_MILLIS.toLong()
        return generateSequence(to) { it - step }.takeWhile { it >= from }.toList().asReversed()
            .map { it to at(it, doses, p) }
    }

    /**
     * FR-MA71, A-30: the doses the model counts — [medicationId]'s TAKEN marks with a time and an mg whose dose-text
     * entry (in effect on the due's date; an extra's own day) has [current] as its ingredient — and, when older marks
     * with mg were left out (another or no ingredient), the date counting starts from („מאז {date}“), else null.
     */
    @Suppress("LongParameterList")
    fun dosesOf(
        medicationId: String,
        marks: List<DoseMark>,
        changes: List<DoseChange>,
        current: Ingredient,
        zone: ZoneId,
        dayStartHour: Int,
    ): Pair<List<Pair<Long, Double>>, LocalDate?> {
        val withMg = marks.filter {
            it.medicationId == medicationId && it.status == DoseStatus.TAKEN && it.takenAt != null && it.doseMg != null
        }.map { m -> m to (DoseIds.dueDate(m.id, medicationId) ?: LogicalDay.of(m.takenAt!!, zone, dayStartHour)) }
        val (counted, left) = withMg.partition { (_, date) ->
            DoseChanges.inEffect(changes, date)?.ingredient == current
        }
        val doses = counted.map { (m, _) -> m.takenAt!! to m.doseMg!! }.sortedBy { it.first }
        val since = counted.minOfOrNull { it.second }.takeIf { left.isNotEmpty() }
        return doses to since
    }
}
