package app.kalil.core.habits

import app.kalil.core.logicalday.LogicalDay
import java.time.LocalDate
import java.time.ZoneId

/** One day of the fasting week (neutral words in the UI, D-57). */
enum class FastPill { FULL, SHORT, ACTIVE, NONE }

/**
 * 014 T690 (plan §3.5, A-17, ux §9): the fasting area's week — 7 pills for the logical days ending today, oldest
 * first, plus the counts for the plural line („5 צומות מלאים, אחד קצר יותר“).
 * - A fast belongs to the logical day it started (`dayStartHour`, never a hard-coded 04:00).
 * - FULL = COMPLETED; SHORT = BROKEN or ENDED; ACTIVE = RUNNING; a day with none is NONE.
 * - Several fasts on one day: the best outcome wins, FULL > ACTIVE > SHORT.
 */
data class FastWeek(val pills: List<FastPill>, val full: Int, val short: Int) {
    companion object {
        const val DAYS = 7

        fun of(items: List<FastHistoryItem>, today: LocalDate, zone: ZoneId, dayStartHour: Int): FastWeek {
            val first = today.minusDays((DAYS - 1).toLong())
            val best = HashMap<LocalDate, FastPill>()
            items.forEach { item ->
                val day = LogicalDay.of(item.startAt, zone, dayStartHour)
                if (day.isBefore(first) || day.isAfter(today)) return@forEach
                val pill = pill(item.outcome)
                val held = best[day]
                if (held == null || RANK.getValue(pill) > RANK.getValue(held)) best[day] = pill
            }
            val pills = (0 until DAYS).map { best[first.plusDays(it.toLong())] ?: FastPill.NONE }
            val full = pills.count { it == FastPill.FULL }
            return FastWeek(pills, full = full, short = pills.count { it == FastPill.SHORT })
        }

        private fun pill(outcome: FastResult) = when (outcome) {
            FastResult.COMPLETED -> FastPill.FULL
            FastResult.RUNNING -> FastPill.ACTIVE
            FastResult.BROKEN, FastResult.ENDED -> FastPill.SHORT
        }

        private val RANK = mapOf(FastPill.NONE to 0, FastPill.SHORT to 1, FastPill.ACTIVE to 2, FastPill.FULL to 3)
    }
}
