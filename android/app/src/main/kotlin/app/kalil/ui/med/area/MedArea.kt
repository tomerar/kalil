package app.kalil.ui.med.area

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.med.DoseChange
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DosePeriods
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HeroKind
import app.kalil.core.med.HeroState
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedWeek
import app.kalil.core.med.OffRange
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.doseOn
import app.kalil.med.hero
import app.kalil.med.heroOf
import app.kalil.med.mark
import app.kalil.med.plan
import app.kalil.med.schedules
import app.kalil.med.suggestSite
import java.time.LocalDate
import java.time.ZoneId

/**
 * 016 FR-MA20…MA35: the hero — [med] in [state] on today's plan ([schedule], A-23), the amount in effect today
 * ([dose], the subtitle), the suggested site (injections only, FR-MA33), the previous mark's site, and for a daily
 * medication its last 7 days, oldest first (R-02: newest on the right).
 */
data class MedHeroUi(
    val med: MedicationEntity,
    val state: HeroState,
    val schedule: MedSchedule,
    val dose: DoseChange,
    val suggested: InjectionSite? = null,
    val lastSite: InjectionSite? = null,
    val dots: List<DoseStatus?> = emptyList(),
    /** A-17: the earliest time a mark for the state's target may have (null = nothing to mark). */
    val floor: Long? = null,
)

/** FR-MA31…MA34: another medication under the hero; [lastAt] the last time an as-needed one was logged. */
data class MedRowUi(
    val med: MedicationEntity,
    val state: HeroState,
    val schedule: MedSchedule,
    val lastAt: Long? = null,
    val suggested: InjectionSite? = null,
    val floor: Long? = null,
    val lastSite: InjectionSite? = null,
) {
    /** FR-MA34: the circle shows for a daily row, and for a weekly one only in DUE or LATE. */
    val markable: Boolean
        get() = state.dose != null &&
            (
                state.kind in setOf(HeroKind.DUE, HeroKind.LATE) ||
                    (schedule == MedSchedule.DAILY && state.kind !in setOf(HeroKind.TAKEN, HeroKind.SKIPPED))
            )
}

/** The area page, read-only (FR-MA11): null [hero] with no [asNeeded] = the FR-MA35 empty state. */
data class MedAreaUi(
    val loaded: Boolean = false,
    val on: Boolean = false,
    val introSeen: Boolean = true,
    val hero: MedHeroUi? = null,
    /** A-3: only as-needed medications → the first is the hero, in hero size. */
    val asNeeded: MedRowUi? = null,
    val rows: List<MedRowUi> = emptyList(),
    /** A-3: every medication has ended → FR-MA35 with „הטיפולים הסתיימו“. */
    val allEnded: Boolean = false,
    val medications: List<MedicationEntity> = emptyList(),
    /** FR-MA63: the quiet supply lines, only when due. */
    val supply: List<SupplyUi> = emptyList(),
    /** FR-MA70…MA80: the chart card's medications (empty = no card), the curve-eligible ones first. */
    val charts: List<MedChartUi> = emptyList(),
    /** plan §2.1: the one-time „הוסף חומר פעיל ומינון במ״ג“ row. */
    val levelHint: Boolean = false,
    /** FR-MA91/MA92: what picks the „ידע קצר“ card. */
    val learn: LearnInputs = LearnInputs(),
    /** A-2: the one-time „האזור התחדש“ line (assumed #8). */
    val areaNew: Boolean = false,
    val zone: ZoneId = ZoneId.systemDefault(),
    val now: Long = 0,
    val dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
)

/**
 * FR-MA91/MA92 (A-15): the cards he can see and the one the row names. [kind] is the hero's state, [lastChange] the
 * start of the latest dose period after the first; the medication in focus decides the form and the ingredient.
 */
data class LearnInputs(
    val kind: HeroKind? = null,
    val lastChange: LocalDate? = null,
    val injection: Boolean = false,
    val glp1: Boolean = false,
    val today: LocalDate = NO_DAY,
) {
    val cards: List<Int> get() = app.kalil.core.med.LearnPick.cards(injection, glp1)

    /** FR-MA92: the card for now; [gap] = the FR-MA86 protein-gap rule holds. */
    fun pick(gap: Boolean): Int = app.kalil.core.med.LearnPick.pick(kind, lastChange, gap, today, injection, glp1)
}

/** FR-MA63: [med] has [left] doses (never below 0); [canBuy] = it counts per pen / pack („קניתי עט“). */
data class SupplyUi(val med: MedicationEntity, val left: Int) {
    val canBuy: Boolean get() = med.supplyPerPack != null
}

/** 016 T730b: the page from the module's rows (A-32: all live dose rows, small data). */
object MedArea {
    private const val DOTS = 7

    @Suppress("LongParameterList")
    fun build(
        meds: List<MedicationEntity>,
        doses: List<MedDoseEntity>,
        off: List<OffRange>,
        now: Long,
        zone: ZoneId,
        dsh: Int,
        /** FR-MA77: his weigh-ins and trend by day (Progress's own). */
        weighIns: Map<LocalDate, Double> = emptyMap(),
        trend: Map<LocalDate, Double> = emptyMap(),
        hintHidden: Boolean = true,
    ): MedAreaUi {
        val today = LogicalDay.of(now, zone, dsh)
        val active = meds.filter { m -> m.endedDay?.let { !LocalDate.parse(it).isBefore(today) } ?: true }
        val found = heroOf(meds, doses, off, now, zone, dsh)?.takeIf { it.second.kind != HeroKind.NONE }
        val hero = found?.let { (med, state) -> heroUi(med, state, doses, today, now, zone, dsh) }
        // An ended scheduled medication stays while its last dose can still ask (A-23); an as-needed one while active.
        val rows = meds.filter { it.id != found?.first?.id }
            .map { rowUi(it, doses, off, now, zone, dsh) }
            .filter { if (it.schedule == MedSchedule.NONE) it.med in active else it.state.kind != HeroKind.NONE }
            .sortedBy { it.med.sortOrder }
        val asNeeded = rows.firstOrNull { it.schedule == MedSchedule.NONE }.takeIf { hero == null }
        val kinds =
            rows.associate { it.med.id to it.state.kind } + listOfNotNull(hero).associate { it.med.id to it.state.kind }
        return MedAreaUi(
            loaded = true,
            on = true,
            hero = hero,
            asNeeded = asNeeded,
            rows = rows.filter { it !== asNeeded },
            allEnded = hero == null && asNeeded == null && meds.isNotEmpty() && active.isEmpty(),
            medications = meds,
            supply = active.mapNotNull { supplyOf(it, doses, today) },
            charts = MedCharts.build(meds, doses, kinds, weighIns, trend, now, zone, dsh),
            levelHint = active.any { m ->
                app.kalil.core.med.MedChart.levelHint(m.form, m.schedule, m.ingredient, m.doseOn(today).mg, hintHidden)
            },
            learn = learnOf(
                hero?.med ?: asNeeded?.med ?: active.firstOrNull(),
                hero?.state?.kind,
                doses,
                today,
                zone,
                dsh,
            ),
            zone = zone,
            now = now,
            dayStartHour = dsh,
        )
    }

    /** FR-MA92 / A-15: the focus medication's form, ingredient and latest dose change. */
    private fun learnOf(
        med: MedicationEntity?,
        kind: HeroKind?,
        doses: List<MedDoseEntity>,
        today: LocalDate,
        zone: ZoneId,
        dsh: Int,
    ): LearnInputs {
        val marks = doses.filter { it.medicationId == med?.id && it.deletedAt == null }.map { it.mark() }
        return LearnInputs(
            kind = kind,
            lastChange = DosePeriods.lastChange(DosePeriods.periods(marks, zone, dsh, today)),
            injection = med?.form == MedForm.INJECTION,
            glp1 = med?.ingredient != null,
            today = today,
        )
    }

    @Suppress("LongParameterList")
    private fun heroUi(
        med: MedicationEntity,
        state: HeroState,
        doses: List<MedDoseEntity>,
        today: LocalDate,
        now: Long,
        zone: ZoneId,
        dsh: Int,
    ): MedHeroUi {
        val schedule = MedWeek.kindOn(med.plan(), med.schedules(), LogicalDay.of(now, zone, dsh))
        val own = doses.filter { it.medicationId == med.id && it.deletedAt == null }
        val injection = med.form == MedForm.INJECTION
        return MedHeroUi(
            med = med,
            state = state,
            schedule = schedule,
            dose = med.doseOn(today),
            suggested = suggestSite(med, own).takeIf { injection }?.site,
            lastSite = state.last?.site.takeIf { injection },
            dots = if (schedule == MedSchedule.DAILY) dots(med.id, own, today) else emptyList(),
            floor = floorOf(med, state.target, own, zone, dsh),
        )
    }

    /**
     * A-17: the picker's earliest time for [target] — after the previous due's `takenAt`, or that due itself when it
     * was never taken, and at most 6 days before [target].
     */
    private fun floorOf(
        med: MedicationEntity,
        target: app.kalil.core.med.DueDose?,
        own: List<MedDoseEntity>,
        zone: ZoneId,
        dsh: Int,
    ): Long? {
        target ?: return null
        val previous = app.kalil.core.med.DoseSchedule.previous(med.plan(), target.at - 1, zone, dsh)
        val previousAt = previous?.let { p ->
            own.firstOrNull { it.id == DoseIds.scheduled(med.id, p.date) }?.takenAt ?: p.at
        }
        return app.kalil.core.med.MarkTime.floor(target, previousAt)
    }

    /** FR-MA63: the line when what is left covers 14 days or less (derived, never stored). */
    private fun supplyOf(med: MedicationEntity, doses: List<MedDoseEntity>, today: LocalDate): SupplyUi? {
        val count = med.supplyCount ?: return null
        val taken = doses.filter { it.medicationId == med.id && it.deletedAt == null && it.status == DoseStatus.TAKEN }
            .mapNotNull { it.takenAt }
        val left = app.kalil.core.med.Supply.left(count, med.supplySetAt, taken)
        val schedule = if (med.schedule == MedSchedule.NONE) {
            MedSchedule.NONE
        } else {
            MedWeek.kindOn(med.plan(), med.schedules(), today)
        }
        return SupplyUi(med, left).takeIf { app.kalil.core.med.Supply.showLine(left, schedule) }
    }

    @Suppress("LongParameterList")
    private fun rowUi(
        med: MedicationEntity,
        doses: List<MedDoseEntity>,
        off: List<OffRange>,
        now: Long,
        zone: ZoneId,
        dsh: Int,
    ): MedRowUi {
        val own = doses.filter { it.medicationId == med.id && it.deletedAt == null }
        val schedule = if (med.schedule == MedSchedule.NONE) {
            MedSchedule.NONE
        } else {
            MedWeek.kindOn(med.plan(), med.schedules(), LogicalDay.of(now, zone, dsh))
        }
        val state = if (schedule == MedSchedule.NONE) HeroState(HeroKind.NONE) else med.hero(doses, off, now, zone, dsh)
        return MedRowUi(
            med = med,
            state = state,
            schedule = schedule,
            lastAt = own.mapNotNull { it.takenAt }.maxOrNull(),
            suggested = suggestSite(med, own).takeIf { med.form == MedForm.INJECTION }?.site,
            floor = floorOf(med, state.target, own, zone, dsh),
            lastSite = state.last?.site.takeIf { med.form == MedForm.INJECTION },
        )
    }

    /** FR-MA30: one status per logical day for the last 7 days ending today, oldest first; null = not marked. */
    fun dots(medicationId: String, doses: List<MedDoseEntity>, today: LocalDate): List<DoseStatus?> {
        val byId = doses.associateBy { it.id }
        return (DOTS - 1 downTo 0).map { back ->
            byId[DoseIds.scheduled(medicationId, today.minusDays(back.toLong()))]?.status
        }
    }
}

/** FR-MA13: the bottom pill's one action. */
enum class MedPill {
    /** DUE: „סימנתי שלקחתי“ — one tap marks now (FR-MA43). */
    MARK_NOW,

    /** LATE, and DUE after a late previous mark (A-26): „לקחתי…“ opens the mark sheet. */
    SHEET_LATE,

    /** EVE: „כבר לקחתי“ opens the mark sheet (an early mark). */
    SHEET_EVE,

    /** Every other state: „איך אתה מרגיש?“, tonal. */
    FEEL,

    /** FR-MA35: no medication (or all ended) — „הוסף תרופה“. */
    ADD,
}

/** FR-MA40: the sheet for [medicationId] (null = the hero) — its target, LATE or not, the floor and the sites. */
fun MedAreaUi.sheetFor(medicationId: String? = null): MarkSheetUi? {
    val heroMatch = hero?.takeIf { medicationId == null || it.med.id == medicationId }
    val row = rows.firstOrNull { it.med.id == medicationId }
    val med = heroMatch?.med ?: row?.med
    val state = heroMatch?.state ?: row?.state
    val target = state?.target
    return if (med == null || state == null || target == null) {
        null
    } else {
        MarkSheetUi(
            med = med,
            target = target,
            late = state.kind == HeroKind.LATE,
            floor = (heroMatch?.floor ?: row?.floor) ?: target.at,
            suggested = heroMatch?.suggested ?: row?.suggested,
            lastSite = heroMatch?.lastSite ?: row?.lastSite,
        )
    }
}

/** FR-MA13 / A-26: the pill for the page. */
fun MedAreaUi.pill(): MedPill {
    val hero = hero ?: return if (asNeeded != null) MedPill.FEEL else MedPill.ADD
    return when (hero.state.kind) {
        HeroKind.DUE -> if (hero.state.previousLate != null) MedPill.SHEET_LATE else MedPill.MARK_NOW
        HeroKind.LATE -> MedPill.SHEET_LATE
        HeroKind.EVE -> MedPill.SHEET_EVE
        else -> MedPill.FEEL
    }
}

/** A placeholder day before the first read (`LocalDate.EPOCH` is API 34; min is 29). */
internal val NO_DAY: LocalDate = LocalDate.of(1970, 1, 1)
