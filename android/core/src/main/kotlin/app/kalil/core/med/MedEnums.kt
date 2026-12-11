package app.kalil.core.med

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

// 009 (plan §1, D-81): the module's enums, stored by name (Room TEXT, backup JSON). Never rename or remove a
// constant; add new ones at the end only. Restore tolerance per enum lives in the app's EnumTolerance.

enum class MedForm { INJECTION, PILL, OTHER }

/** WEEKLY = ISO weekday + time; DAILY = time; NONE = log only, no reminder. */
enum class MedSchedule { WEEKLY, DAILY, NONE }

/** A dose row's answer. Unknown on restore → null („לא ידוע“), never TAKEN (a wrong "taken" is unsafe). */
enum class DoseStatus { TAKEN, SKIPPED }

/** Fixed order = the suggestion's tie order (FR-RX19). */
enum class InjectionSite { ABDOMEN_R, ABDOMEN_L, THIGH_R, THIGH_L, ARM_R, ARM_L }

enum class Symptom {
    NAUSEA,
    CONSTIPATION,
    DIARRHEA,
    VOMITING,
    LOW_APPETITE,
    HEARTBURN,
    FATIGUE,
    BLOATING,
    HEADACHE,
    DIZZINESS,
    STOMACH_PAIN,
    INJECTION_SITE,
    OTHER,
}

enum class Severity { MILD, MODERATE, SEVERE }

enum class MedTaskKind { BLOOD_TEST, DIETITIAN, FOLLOW_UP, RENEWAL, OTHER }

/**
 * 016 FR-MA102 (D-120, A-16): the active ingredient he chose — used only to decide whether the estimated-level curve
 * exists (FR-MA70). Null = other / not sure. Stored by name; an unknown name on restore becomes null.
 */
enum class Ingredient { TIRZEPATIDE, SEMAGLUTIDE }

/** The `medication.sitesOff` column: sorted site names, comma-separated; "" = every site on. */
object SitesOff {
    /** A-12: arms are present but off until he turns them on (the leaflet: when someone else injects). */
    val DEFAULT_OFF: Set<InjectionSite> = setOf(InjectionSite.ARM_R, InjectionSite.ARM_L)

    fun encode(sites: Set<InjectionSite>): String = sites.sortedBy { it.ordinal }.joinToString(",") { it.name }

    /** Unknown names (a later Kalil) and duplicates are dropped, never fail. */
    fun decode(text: String): Set<InjectionSite> = text.split(',')
        .mapNotNull { name -> InjectionSite.entries.firstOrNull { it.name == name.trim() } }
        .toSet()
}

/**
 * One entry on a medication's dose timeline (FR-RX11): from [fromDay] the dose text read [text]. 016 FR-MA106, A-17,
 * A-30: the [mg] he typed and the [ingredient] in effect from that day (null = none given). Never parsed from [text].
 */
data class DoseChange(
    val fromDay: LocalDate,
    val text: String,
    val mg: Double? = null,
    val ingredient: Ingredient? = null,
)

/**
 * 010 FR-L44 (A-12): a schedule change in the same column — the plan in force from [fromDay]. Never carries a text,
 * so 1.8.0 (which drops rows without a text) reads only the dose-text rows.
 */
data class ScheduleChange(val fromDay: LocalDate, val schedule: MedSchedule, val weekday: Int?, val timeMin: Int?)

/**
 * The `medication.doseChangesJson` column: dose-text rows `{fromDay, text}` (FR-RX11) and, since 1.8.1, schedule rows
 * `{fromDay, schedule, weekday, timeMin}` (A-12). Kalil never reads anything from the text.
 */
object DoseChanges {
    @Serializable
    private data class Row(
        val fromDay: String? = null,
        val text: String? = null,
        val schedule: String? = null,
        val weekday: Int? = null,
        val timeMin: Int? = null,
        /** 016: the mg and the ingredient of a text row; absent (not null-written) when not given. */
        val mg: Double? = null,
        val ing: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val list = kotlinx.serialization.builtins.ListSerializer(Row.serializer())

    /** Text rows first (byte-identical to 1.8.0 when there are no schedule rows), then the schedule rows. */
    fun encode(changes: List<DoseChange>, schedules: List<ScheduleChange> = emptyList()): String = json.encodeToString(
        list,
        changes.map { Row(it.fromDay.toString(), it.text, mg = it.mg, ing = it.ingredient?.name) } +
            schedules.map { Row(it.fromDay.toString(), null, it.schedule.name, it.weekday, it.timeMin) },
    )

    private fun rows(text: String): List<Row> =
        runCatching { json.decodeFromString(list, text) }.getOrDefault(emptyList())

    private fun day(r: Row) = r.fromDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** Bad rows (no day, no text, a bad date) and bad JSON are dropped, never fail. Schedule rows are not texts. */
    fun decode(text: String): List<DoseChange> = rows(text).mapNotNull { r ->
        DoseChange(
            day(r) ?: return@mapNotNull null,
            r.text ?: return@mapNotNull null,
            r.mg?.takeIf { it > 0 && it < MG_LIMIT },
            Ingredient.entries.firstOrNull { it.name == r.ing },
        )
    }

    /** FR-MA104: an mg number is > 0 and below this (never validated against a dose list, D-120). */
    const val MG_LIMIT = 1000.0

    /**
     * 016 A-17: the entry in effect on [date] — the latest with `fromDay ≤ date`, else the earliest (a due before the
     * first entry still belongs to the medication's first amount). Null when there are none.
     */
    fun inEffect(changes: List<DoseChange>, date: LocalDate): DoseChange? {
        val sorted = changes.sortedBy { it.fromDay }
        return sorted.lastOrNull { !it.fromDay.isAfter(date) } ?: sorted.firstOrNull()
    }

    /** 010 FR-L44: the schedule rows, oldest first; a row with a text or an unknown schedule is not one. */
    fun decodeSchedules(text: String): List<ScheduleChange> = rows(text).mapNotNull { r ->
        if (r.text != null) return@mapNotNull null
        val schedule = MedSchedule.entries.firstOrNull { it.name == r.schedule } ?: return@mapNotNull null
        ScheduleChange(day(r) ?: return@mapNotNull null, schedule, r.weekday, r.timeMin)
    }.sortedBy { it.fromDay }

    /** Re-encode with new [changes] and the schedule rows of [old] kept (every re-encode preserves them, A-12). */
    fun withTexts(old: String, changes: List<DoseChange>): String = encode(changes, decodeSchedules(old))
}

/** A-2: a scheduled answer's id = the medication and the local due date, so every device writes the same row. */
object DoseIds {
    private const val PREFIX = "dose-"

    fun scheduled(medicationId: String, dueDate: LocalDate): String = "$PREFIX$medicationId-$dueDate"

    /** The due date a scheduled answer's id stands for; null for an unscheduled log (a UUID) or another medication. */
    fun dueDate(id: String, medicationId: String): LocalDate? {
        val head = "$PREFIX$medicationId-"
        if (!id.startsWith(head)) return null
        return runCatching { LocalDate.parse(id.removePrefix(head)) }.getOrNull()
    }
}
