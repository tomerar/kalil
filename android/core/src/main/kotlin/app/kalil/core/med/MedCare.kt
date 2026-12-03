package app.kalil.core.med

import app.kalil.core.day.DayReading
import app.kalil.core.day.DayStateKind
import java.time.LocalDate
import kotlin.math.ceil

/**
 * A food the protein chips may offer (FR-RX21): one of his ([uses] in the last 28 days, [dismissed] „אל תציע“,
 * [estimate] a rough ESTIMATE entry) or a food-bank basic ([fromBank], shown „מהמאגר“). Per his usual portion.
 */
data class ProteinFood(
    val key: String,
    val name: String,
    val proteinG: Double,
    val kcal: Double,
    val uses: Int,
    val dismissed: Boolean,
    val estimate: Boolean,
    val fromBank: Boolean = false,
)

/** The day as the protein chips read it: minute of day, meal-window end minutes (sorted), targets and counts. */
data class ProteinDay(
    val nowMin: Int,
    val windowEnds: List<Int>,
    val proteinTargetG: Double,
    val proteinEatenG: Double,
    val kcalEaten: Double,
    val kcalTarget: Double,
    /** Sick / Break hide the targets (FR-D09): no pace, no chips. */
    val showTargets: Boolean = true,
)

/** „חסרים עוד 45 ג׳ חלבון היום“ ([missingG]) and up to three chips. */
data class ProteinGapResult(val missingG: Int, val chips: List<ProteinFood>)

/**
 * 009 FR-RX21: from 15:00 (or the second meal window's end, if later), when counted protein is under the pace
 * (target × the share of meal windows already ended), up to three chips — his foods first, then bank basics.
 * Never while the day's kcal already exceed the target. Targets are never changed (FR-RX22).
 */
object ProteinGap {
    const val FROM_MIN = 15 * 60
    const val MAX_CHIPS = 3
    const val MIN_USES = 2

    fun suggest(day: ProteinDay, own: List<ProteinFood>, bank: List<ProteinFood>): ProteinGapResult? {
        val start = maxOf(FROM_MIN, day.windowEnds.sorted().getOrNull(1) ?: 0)
        val share = if (day.windowEnds.isEmpty()) {
            1.0
        } else {
            day.windowEnds.count { it <= day.nowMin }.toDouble() /
                day.windowEnds.size
        }
        val due = day.showTargets &&
            day.nowMin >= start &&
            day.kcalEaten <= day.kcalTarget &&
            day.proteinTargetG > 0 &&
            day.proteinEatenG < day.proteinTargetG * share
        if (!due) return null
        val order = compareByDescending<ProteinFood> { it.proteinG }.thenByDescending {
            it.proteinG /
                maxOf(it.kcal, 1.0)
        }
        val mine = own.filter { it.uses >= MIN_USES && !it.dismissed && !it.estimate && it.proteinG > 0 }
            .sortedWith(order).take(MAX_CHIPS)
        val names = mine.map { it.name.lowercase() }.toSet()
        val basics = bank.filter { it.proteinG > 0 && it.name.lowercase() !in names }.sortedWith(order)
        val missing = ceil(day.proteinTargetG - day.proteinEatenG).toInt()
        return ProteinGapResult(missing, (mine + basics).take(MAX_CHIPS))
    }
}

/**
 * 009 FR-RX23/RX24 (A-9, NC-5 (a)): a very-low-intake day — under [SHARE] of the calorie floor, on a finished day
 * (no open meal and no waiting photo, or closed COMPLETE), never PARTIAL. A FASTED day gets no day line but counts.
 */
object LowIntake {
    private const val SHARE_PERCENT = 60
    private const val PERCENT = 100
    private const val WINDOW_DAYS = 7L
    const val REPEATED_DAYS = 3

    /** D9-04: yesterday's line shows until noon. */
    const val MORNING_END_MIN = 12 * 60
    private const val MINUTES_PER_HOUR = 60

    /** 010 A-8: the floor is user-set now (1,000–3,000); the reference stays sane — 1,200…1,500 (1.8.0's 1,500 → 900). */
    private const val REF_MIN = 1200
    private const val REF_MAX = 1500

    fun threshold(floorKcal: Int): Int = floorKcal.coerceIn(REF_MIN, REF_MAX) * SHARE_PERCENT / PERCENT

    /** A low day for the 3-of-7 count (FASTED included). */
    fun lowDay(countedKcal: Int, floorKcal: Int, reading: DayReading): Boolean {
        if (reading.pendingPhotos.isNotEmpty() || reading.state == DayStateKind.PARTIAL) return false
        val finished = reading.state == DayStateKind.COMPLETE ||
            reading.state == DayStateKind.FASTED ||
            reading.open.isEmpty()
        return finished && countedKcal < threshold(floorKcal)
    }

    /**
     * The day line for [day]: today at/after the close-day time, or yesterday the next morning only — from the day
     * start until noon (D9-04, FR-RX23).
     */
    fun of(
        day: LocalDate,
        today: LocalDate,
        nowMin: Int,
        closeDayMin: Int,
        countedKcal: Int,
        floorKcal: Int,
        reading: DayReading,
        dayStartHour: Int = app.kalil.core.logicalday.LogicalDay.DEFAULT_DAY_START_HOUR,
    ): Boolean {
        val morning = nowMin >= dayStartHour * MINUTES_PER_HOUR && nowMin < MORNING_END_MIN
        val time = (day == today.minusDays(1) && morning) || (day == today && nowMin >= closeDayMin)
        return time && reading.state != DayStateKind.FASTED && lowDay(countedKcal, floorKcal, reading)
    }

    /** 3 low days in the 7 ending [today], and not shown in the last 7 days. */
    fun repeated(lowDays: Set<LocalDate>, today: LocalDate, lastShown: LocalDate?): Boolean {
        val recent = lowDays.count { !it.isAfter(today) && it.isAfter(today.minusDays(WINDOW_DAYS)) }
        val rested = lastShown == null || !lastShown.isAfter(today.minusDays(WINDOW_DAYS))
        return recent >= REPEATED_DAYS && rested
    }
}

/** One symptom log as the rules read it (FR-RX31). */
data class SymptomLog(val day: LocalDate, val symptom: Symptom, val severity: Severity)

/** 009 FR-RX34, RX25: when the „מתי לפנות לעזרה“ card opens by itself, and the fluids line on the water card. */
object SideEffects {
    private val SEVERE_OPENS = setOf(Symptom.STOMACH_PAIN, Symptom.VOMITING)
    private val RUNS = setOf(Symptom.VOMITING, Symptom.DIARRHEA)

    /**
     * The trigger key when [new] opens the card, or null — at most once per trigger ([shown] = keys already shown).
     * Severe stomach pain or vomiting → `severe:<SYMPTOM>:<day>`; vomiting or diarrhea on two days running →
     * `run:<SYMPTOM>:<first day>`.
     */
    fun careCardDue(logs: List<SymptomLog>, new: SymptomLog, shown: Set<String>): String? {
        val severe = "severe:${new.symptom.name}:${new.day}"
            .takeIf { new.symptom in SEVERE_OPENS && new.severity == Severity.SEVERE }
        val run = if (new.symptom in RUNS) {
            val days = logs.filter { it.symptom == new.symptom }.map { it.day }.toSet() + new.day
            when {
                new.day.minusDays(1) in days -> "run:${new.symptom.name}:${new.day.minusDays(1)}"
                new.day.plusDays(1) in days -> "run:${new.symptom.name}:${new.day}"
                else -> null
            }
        } else {
            null
        }
        return listOfNotNull(severe, run).firstOrNull { it !in shown }
    }

    fun fluidsLine(logs: List<SymptomLog>, day: LocalDate): Boolean = logs.any { it.day == day && it.symptom in RUNS }

    const val RECENT_DAYS = 28

    /** FR-RX32: the last [window] days up to [today], one row per symptom (enum order), each day's strongest. */
    fun recent(logs: List<SymptomLog>, today: LocalDate, window: Int = RECENT_DAYS): List<RecentSymptom> {
        val from = today.minusDays(window - 1L)
        val inside = logs.filter { !it.day.isBefore(from) && !it.day.isAfter(today) }
        return Symptom.entries.mapNotNull { s ->
            val days = inside.filter { it.symptom == s }.groupBy { it.day }
                .mapValues { (_, l) -> l.maxOf { it.severity } }
            if (days.isEmpty()) null else RecentSymptom(s, days, days.values.max())
        }
    }
}

/** One symptom's row of dots: day → the strongest severity that day; [worst] over the window. */
data class RecentSymptom(val symptom: Symptom, val days: Map<LocalDate, Severity>, val worst: Severity)
