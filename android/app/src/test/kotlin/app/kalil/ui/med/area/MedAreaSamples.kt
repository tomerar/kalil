package app.kalil.ui.med.area

import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedicationEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 016 T730b: the area's states on a fixed clock, built through [MedArea.build] (the real rules). Asia/Jerusalem, day
 * start 04:00; a weekly Thursday 10:00 injection from 5.11.2026, taken every Thursday to 3.12 at 10:03 on rotating
 * sites. 10.12.2026 is a Thursday. Invented names only.
 */
object MedAreaSamples {
    val zone: ZoneId = ZoneId.of("Asia/Jerusalem")
    const val DSH = 4
    private val sites =
        listOf(InjectionSite.ABDOMEN_R, InjectionSite.ABDOMEN_L, InjectionSite.THIGH_R, InjectionSite.THIGH_L)

    fun at(m: Int, d: Int, h: Int, min: Int = 0): Long =
        LocalDateTime.of(2026, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    fun med(
        id: String = "w",
        name: String = "Example injection",
        form: MedForm = MedForm.INJECTION,
        schedule: MedSchedule = MedSchedule.WEEKLY,
        weekday: Int? = 4,
        timeMin: Int? = 10 * 60,
        dose: String = "2.5 mg",
        sortOrder: Int = 0,
        endedDay: String? = null,
        instructions: String? = "As my doctor wrote: take it on the usual day.",
    ) = MedicationEntity(
        id = id,
        createdAt = 0,
        updatedAt = 0,
        name = name,
        form = form,
        schedule = schedule,
        weekday = weekday,
        timeMin = timeMin,
        doseText = dose,
        instructions = instructions,
        startDay = "2026-11-05",
        endedDay = endedDay,
        reminderOn = true,
        notifSlot = sortOrder,
        sortOrder = sortOrder,
    )

    fun dose(
        medId: String,
        due: LocalDate,
        status: DoseStatus,
        takenAt: Long?,
        site: InjectionSite? = null,
    ) = MedDoseEntity(
        id = DoseIds.scheduled(medId, due),
        createdAt = takenAt ?: 0,
        updatedAt = takenAt ?: 0,
        medicationId = medId,
        logicalDay = due.toString(),
        dueAt = null,
        takenAt = takenAt,
        status = status,
        doseText = "2.5 mg",
        site = site,
    )

    /** Every Thursday 5.11–3.12 taken at 10:03, the sites in turn. */
    val history: List<MedDoseEntity> = (0..4).map { w ->
        val day = LocalDate.of(2026, 11, 5).plusWeeks(w.toLong())
        dose("w", day, DoseStatus.TAKEN, at(day.monthValue, day.dayOfMonth, 10, 3), sites[w % sites.size])
    }

    private val thursday = LocalDate.of(2026, 12, 10)

    fun build(now: Long, meds: List<MedicationEntity> = listOf(med()), doses: List<MedDoseEntity> = history) =
        MedArea.build(meds, doses, emptyList(), now, zone, DSH).copy(introSeen = true)

    val between get() = build(at(12, 7, 12))
    val eve get() = build(at(12, 9, 21))
    val due get() = build(at(12, 10, 9))
    val late get() = build(at(12, 10, 15))
    val taken get() = build(
        at(12, 10, 12),
        doses =
            history + dose("w", thursday, DoseStatus.TAKEN, at(12, 10, 10, 3), InjectionSite.THIGH_R),
    )
    val early get() = build(
        at(12, 8, 12),
        doses =
            history + dose("w", thursday, DoseStatus.TAKEN, at(12, 8, 9, 10), InjectionSite.THIGH_R),
    )
    val skipped get() = build(at(12, 11, 12), doses = history + dose("w", thursday, DoseStatus.SKIPPED, null))
    val empty get() = MedArea.build(
        emptyList(),
        emptyList(),
        emptyList(),
        at(12, 10, 9),
        zone,
        DSH,
    ).copy(introSeen = true)

    private val pill =
        med("d", "Example pill", MedForm.PILL, MedSchedule.DAILY, null, 8 * 60, "1 tablet", sortOrder = 1)

    /** A daily pill, taken on 4–9.12 except a „not taken“ on the 7th; due again on the 10th. */
    private val pillDays = (4..9).map { d ->
        val day = LocalDate.of(2026, 12, d)
        if (d == 7) dose("d", day, DoseStatus.SKIPPED, null) else dose("d", day, DoseStatus.TAKEN, at(12, d, 8, 5))
    }

    val daily get() = build(at(12, 10, 7), meds = listOf(pill.copy(sortOrder = 0)), doses = pillDays)

    /** The weekly DUE hero with the daily pill as a row. */
    val two get() = build(at(12, 10, 9), meds = listOf(med(), pill), doses = history + pillDays)

    /** 016 T732: 98.0 kg on 5.11, 0.1 kg less every other day (invented). */
    fun weighIns(
        from: LocalDate = LocalDate.of(2026, 11, 5),
        to: LocalDate = LocalDate.of(2026, 12, 7),
    ): Map<LocalDate, Double> = generateSequence(from) { it.plusDays(2) }.takeWhile { !it.isAfter(to) }
        .mapIndexed { i, d -> d to 98.0 - i * 0.1 }.toMap()

    /**
     * 016 T732: the weekly injection as tirzepatide [mg] (every Thursday 5.11–3.12 marked with mg), his weigh-ins and a
     * trend 0.2 kg above them — the chart card's inputs through [MedArea.build].
     */
    @Suppress("LongParameterList")
    fun charted(
        now: Long = at(12, 7, 12),
        ingredient: app.kalil.core.med.Ingredient? = app.kalil.core.med.Ingredient.TIRZEPATIDE,
        mg: Double? = 2.5,
        doses: List<MedDoseEntity> = history.map { it.copy(doseMg = mg) },
        weights: Map<LocalDate, Double> = weighIns(),
        hintHidden: Boolean = true,
        meds: List<MedicationEntity> = listOf(med().copy(ingredient = ingredient, doseMg = mg)),
    ): MedAreaUi {
        val trend = weights.mapValues { it.value + 0.2 }
        return MedArea.build(meds, doses, emptyList(), now, zone, DSH, weights, trend, hintHidden)
            .copy(introSeen = true)
    }
}
