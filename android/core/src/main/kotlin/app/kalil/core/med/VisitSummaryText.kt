package app.kalil.core.med

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

enum class SummarySection { MEDICATIONS, DOSES, WEIGHT, EATING, WATER, ACTIVITY, SIDE_EFFECTS, TASKS, QUESTIONS }

/**
 * 009 FR-RX44/RX45: the summary's words, one language per implementation (the app reads them from its resources;
 * tests use fixed he/en). Values come in already formatted where they are not plain counts.
 */
@Suppress("TooManyFunctions") // one function per line of the page, so a translator sees every sentence
interface SummaryStrings {
    fun title(range: String): String

    val madeBy: String

    fun forName(name: String): String

    fun heading(section: SummarySection): String

    fun form(form: MedForm): String

    fun schedule(schedule: MedSchedule, weekday: Int?, time: String?): String

    val asWritten: String

    /** „הסתיים ב-<day>“ after an ended medication's line. */
    fun ended(day: String): String

    fun doseFrom(day: String, text: String): String

    fun dosesTaken(taken: Int, due: Int): String

    fun doseLine(kind: DoseLineKind, day: String, time: String?, site: InjectionSite?): String

    fun offRange(from: String, to: String?): String

    fun weight(first: String, last: String, changeKg: String, changePct: String): String

    fun weeklyChange(kg: String): String

    val fastLoss: String
    val noWeight: String

    fun eatingAverages(kcal: Int, protein: Int, days: Int): String

    val noCompleteDays: String

    fun proteinDays(n: Int, of: Int): String

    fun lowDays(n: Int): String

    fun loggedPerWeek(perWeek: String): String

    fun water(avg: Int, goal: Int?): String

    val noWater: String

    fun walking(avg: Int, goal: Int?): String

    val noWalking: String

    fun workouts(perWeek: String, strength: String): String

    fun steps(avg: Int): String

    val noSteps: String

    fun symptom(s: Symptom): String

    fun severity(s: Severity): String

    fun symptomRow(name: String, days: Int, worst: String): String

    val noSymptoms: String

    fun task(kind: MedTaskKind, title: String?): String

    fun taskDone(task: String, day: String): String

    fun taskOpen(task: String, day: String?): String

    val noTasks: String
    val footer: String
}

/**
 * 009 FR-RX45: the summary as plain text (share as text; the PDF draws the same lines). Dates d.M.yyyy, times HH:mm in
 * [zone], one decimal with a dot — the same in both languages, so a doctor reads the numbers the same way.
 */
object VisitSummaryText {
    private const val MINUTES_PER_HOUR = 60

    fun render(s: SummaryReport, t: SummaryStrings, zone: ZoneId): String = buildString {
        line(t.title(range(s.from, s.to)))
        line(t.madeBy)
        s.name?.let { line(t.forName(it)) }
        section(t, SummarySection.MEDICATIONS) { medications(s, t) }
        section(t, SummarySection.DOSES) { doses(s, t, zone) }
        section(t, SummarySection.WEIGHT) { weight(s, t) }
        section(t, SummarySection.EATING) { eating(s, t) }
        section(t, SummarySection.WATER) { line(s.water?.let { t.water(it.avgMl, it.goalMl) } ?: t.noWater) }
        section(t, SummarySection.ACTIVITY) { activity(s, t) }
        section(t, SummarySection.SIDE_EFFECTS) {
            if (s.symptoms.isEmpty()) line(t.noSymptoms)
            s.symptoms.forEach { line(t.symptomRow(t.symptom(it.symptom), it.days, t.severity(it.worst))) }
        }
        section(t, SummarySection.TASKS) {
            if (s.tasksDone.isEmpty() && s.tasksOpen.isEmpty()) line(t.noTasks)
            s.tasksDone.forEach { line(t.taskDone(t.task(it.kind, it.title), day(it.day!!))) }
            s.tasksOpen.forEach { line(t.taskOpen(t.task(it.kind, it.title), it.day?.let(::day))) }
        }
        s.questions?.let { q -> section(t, SummarySection.QUESTIONS) { line(q) } }
        append('\n')
        line(t.footer)
    }

    private fun StringBuilder.medications(s: SummaryReport, t: SummaryStrings) {
        s.medications.forEach { m ->
            val ended = m.endedDay?.let { " · " + t.ended(day(it)) }.orEmpty()
            line("${m.name} · ${t.form(m.form)} · ${t.schedule(m.schedule, m.weekday, m.timeMin?.let(::clock))}$ended")
            line(t.asWritten)
            m.timeline.forEach { line("  " + t.doseFrom(day(it.fromDay), it.text)) }
        }
    }

    private fun StringBuilder.doses(s: SummaryReport, t: SummaryStrings, zone: ZoneId) {
        s.medications.forEach { m ->
            line("${m.name}: ${t.dosesTaken(m.taken, m.due)}")
            s.doses.filter { it.medicationId == m.id }.forEach { d ->
                line("  " + t.doseLine(d.kind, day(d.date), d.at?.let { time(it, zone) }, d.site))
            }
        }
        s.offRanges.forEach { (from, to) -> line(t.offRange(day(from), to?.let(::day))) }
    }

    private fun StringBuilder.weight(s: SummaryReport, t: SummaryStrings) {
        val w = s.weight ?: return line(t.noWeight)
        line(t.weight(one(w.first), one(w.last), signed(w.changeKg), signed(w.changePct)))
        w.weeklyKg?.let { line(t.weeklyChange(signed(it))) }
        if (w.fastLoss) line(t.fastLoss)
    }

    private fun StringBuilder.eating(s: SummaryReport, t: SummaryStrings) {
        val e = s.eating
        if (e.avgKcal != null && e.avgProteinG != null) {
            line(t.eatingAverages(e.avgKcal, e.avgProteinG, e.completeDays))
        } else {
            line(t.noCompleteDays)
        }
        e.proteinDays?.let { line(t.proteinDays(it, e.completeDays)) }
        line(t.lowDays(e.lowDays))
        line(t.loggedPerWeek(one(e.loggedPerWeek)))
    }

    private fun StringBuilder.activity(s: SummaryReport, t: SummaryStrings) {
        val a = s.activity
        line(a.walkAvgMin?.let { t.walking(it, a.walkGoal) } ?: t.noWalking)
        line(t.workouts(one(a.workoutsPerWeek), one(a.strengthPerWeek)))
        line(a.stepsAvg?.let(t::steps) ?: t.noSteps)
    }

    private fun StringBuilder.section(t: SummaryStrings, section: SummarySection, body: StringBuilder.() -> Unit) {
        append('\n')
        line(t.heading(section))
        body()
    }

    private fun StringBuilder.line(text: String) {
        append(text).append('\n')
    }

    /** „3.11–1.12.2026“; a range over a new year gives both years. */
    fun range(from: LocalDate, to: LocalDate): String =
        if (from.year == to.year) "${from.dayOfMonth}.${from.monthValue}–${day(to)}" else "${day(from)}–${day(to)}"

    fun day(d: LocalDate): String = "${d.dayOfMonth}.${d.monthValue}.${d.year}"

    private fun time(at: Long, zone: ZoneId): String = Instant.ofEpochMilli(at).atZone(zone).toLocalTime().let {
        clock(it.hour * MINUTES_PER_HOUR + it.minute)
    }

    private fun clock(min: Int) =
        String.format(Locale.ROOT, "%02d:%02d", min / MINUTES_PER_HOUR, min % MINUTES_PER_HOUR)

    private fun one(v: Double) = String.format(Locale.ROOT, "%.1f", v)

    /** A signed number as one left-to-right run (LRI…PDI): in Hebrew „-4.8“ never turns into „4.8-“. */
    private fun signed(v: Double) = "\u2066" + String.format(Locale.ROOT, "%+.1f", v) + "\u2069"
}
