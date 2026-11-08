package app.kalil.core.ai

import java.time.LocalDate

/** R03: AI successes and failures per logical day ("yyyy-MM-dd,ok,failed"), 7 days kept. */
object AiStats {
    data class Week(val ok: Int, val failed: Int)

    private const val DAYS = 7L
    private const val FIELDS = 3

    fun record(lines: List<String>, day: String, ok: Boolean): List<String> {
        val parsed = parse(lines).toMutableMap()
        val (o, f) = parsed[day] ?: (0 to 0)
        parsed[day] = if (ok) (o + 1) to f else o to (f + 1)
        val from = LocalDate.parse(day).minusDays(DAYS - 1).toString()
        return parsed.filterKeys { it >= from }.toSortedMap().map { (d, c) -> "$d,${c.first},${c.second}" }
    }

    fun week(lines: List<String>, today: String): Week {
        val from = LocalDate.parse(today).minusDays(DAYS - 1).toString()
        val days = parse(lines).filterKeys { it in from..today }.values
        return Week(days.sumOf { it.first }, days.sumOf { it.second })
    }

    private fun parse(lines: List<String>): Map<String, Pair<Int, Int>> = lines.mapNotNull { line ->
        val p = line.split(',')
        val ok = p.getOrNull(1)?.toIntOrNull()
        val failed = p.getOrNull(2)?.toIntOrNull()
        if (p.size == FIELDS && ok != null && failed != null) p[0] to (ok to failed) else null
    }.toMap()
}
