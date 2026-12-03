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

/** One entry on a medication's dose timeline (FR-RX11): from [fromDay] the dose text read [text]. */
data class DoseChange(val fromDay: LocalDate, val text: String)

/** The `medication.doseChangesJson` column: `[{fromDay, text}]`. Kalil never reads anything from the text. */
object DoseChanges {
    @Serializable
    private data class Row(val fromDay: String? = null, val text: String? = null)

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(changes: List<DoseChange>): String = json.encodeToString(
        kotlinx.serialization.builtins.ListSerializer(Row.serializer()),
        changes.map { Row(it.fromDay.toString(), it.text) },
    )

    /** Bad rows (no day, no text, a bad date) and bad JSON are dropped, never fail. */
    fun decode(text: String): List<DoseChange> = runCatching {
        json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Row.serializer()), text)
    }.getOrDefault(emptyList()).mapNotNull { r ->
        val day = r.fromDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
        DoseChange(day, r.text ?: return@mapNotNull null)
    }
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
