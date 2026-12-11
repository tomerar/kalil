package app.kalil.core.journal

import app.kalil.core.model.MealSlot
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * The sentence data of one change group, locale-free (data-model §2). The app renders it at display time (plurals,
 * bidi isolation, copy.md). D-80: a medication summary never holds a dose or a note — only the medication's name, and
 * only when the caller gives it.
 */
@Serializable
data class ChangeSummary(
    /** Summary schema version; an unknown [v] reads as null → the generic sentence. */
    val v: Int = VERSION,
    val area: Area,
    val kind: Kind,
    /** Item, drink or medication names as written, at most [MAX_NAMES], each at most [MAX_NAME] chars. */
    val names: List<String> = emptyList(),
    /** Rows the user thinks of (items, drinks), not journal rows. */
    val count: Int = 1,
    val kcal: Int? = null,
    /** An edit's kcal before („היה“, ux §13.7). */
    val kcalBefore: Int? = null,
    val ml: Int? = null,
    val kg: Double? = null,
    val minutes: Int? = null,
    val slot: MealSlot? = null,
    val toSlot: MealSlot? = null,
    /** The affected logical day (ISO); the sheet names it when it isn't the day the change was made (A-3). */
    val day: String? = null,
    val toDay: String? = null,
    val dayAction: DayAction? = null,
    /** On a REVERT group: what was reverted. */
    val revertsKind: Kind? = null,
    /** 011 T613 (A-19): a medication change's part — never a dose value (D-80). */
    val medPart: MedPart? = null,
    /** 016 A-8: a DOSE answer's status (`TAKEN`·`SKIPPED`), real time and site — the bar's „נרשם 10:03 · ירך ימין“. */
    val medStatus: String? = null,
    val takenAt: Long? = null,
    val site: String? = null,
    /** 016 A-8: a HUNGER answer (0–10) or, for SUPPLY, the doses added; [medNow] the supply count after. */
    val medValue: Int? = null,
    val medNow: Int? = null,
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        const val VERSION = 1
        const val MAX_NAMES = 2

        /** The 1.8.1 input cap on names (T594). */
        const val MAX_NAME = 120

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
            explicitNulls = false
        }

        /** Null for anything this version can't read (a newer `v`, an unknown enum, broken JSON). */
        fun decode(text: String): ChangeSummary? = try {
            json.decodeFromString(serializer(), text).takeIf { it.v == VERSION }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

        /** Caps [names] (distinct, first [MAX_NAMES], each [MAX_NAME]); [count] defaults to the distinct names. */
        fun of(
            area: Area,
            kind: Kind,
            names: List<String> = emptyList(),
            count: Int? = null,
            kcal: Int? = null,
            slot: MealSlot? = null,
            day: String? = null,
        ): ChangeSummary {
            val distinct = names.map { it.trim().take(MAX_NAME) }.filter { it.isNotEmpty() }.distinct()
            return ChangeSummary(
                area = area,
                kind = kind,
                names = distinct.take(MAX_NAMES),
                count = count ?: distinct.size.coerceAtLeast(1),
                kcal = kcal,
                slot = slot,
                day = day,
            )
        }
    }
}
