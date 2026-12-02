package app.kalil.backup

import app.kalil.core.food.DrinkCatalog
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * D4-02 (backup-format: "Unknown enum values map to a default, never fail the restore"): a backup written by a newer
 * Kalil may hold an enum value this one doesn't know (a new `FoodSource`, a new drink code). Before decoding, every
 * such value is replaced by its documented default — `FoodSource` → `TEXT`, `drink` → `other`, the rest below (else
 * the enum's first value). Runs after the checksum was verified on the file as written.
 *
 * 008 (FR-E44, A-10): two enums never take a default name — an unknown `DayStateKind` restores as JSON `null` (no
 * state, so a later Kalil's state is never read as COMPLETE), and a row with an unknown `ReminderType` is dropped (a
 * default would make it a second WATER row).
 */
@OptIn(ExperimentalSerializationApi::class)
object EnumTolerance {
    /** Documented defaults by enum (simple name). */
    private val DEFAULTS = mapOf(
        "FoodSource" to "TEXT",
        "MealSlot" to "OTHER",
        "AiStatus" to "NONE",
        "ItemOrigin" to "MANUAL",
        "MeasureSource" to "MANUAL",
        "WorkoutType" to "OTHER",
        "CheckInReason" to "OTHER",
        "FastingMode" to "OFF",
        "FastStatus" to "COMPLETED",
        "FastKind" to "PLANNED",
        "FoodOrigin" to "LEARNED",
        "MessagePriority" to "NORMAL",
        "MessageState" to "READ",
        "NotificationIntensity" to "INTENSE",
    )

    /** Nullable enums whose unknown value restores as `null` (A-10), never a default name. */
    private val TO_NULL = setOf("DayStateKind")

    /** Enums whose unknown value drops the whole row (FR-E44): there is no safe default for it. */
    private val DROP_ROW = setOf("ReminderType")

    /** The drink-code fields (claude-meal-share.md codes; unknown → `other`). */
    private const val DRINK_FIELD = "drink"

    fun sanitize(element: JsonElement, descriptor: SerialDescriptor): JsonElement = when {
        descriptor.kind == SerialKind.ENUM -> enumValue(element, descriptor)
        descriptor.kind == StructureKind.LIST && element is JsonArray -> {
            val row = descriptor.getElementDescriptor(0)
            JsonArray(element.filterNot { dropsRow(it, row) }.map { sanitize(it, row) })
        }
        descriptor.kind == StructureKind.CLASS && element is JsonObject -> sanitizeObject(element, descriptor)
        else -> element
    }

    private fun sanitizeObject(element: JsonObject, descriptor: SerialDescriptor): JsonObject {
        val fields = (0 until descriptor.elementsCount).associate {
            descriptor.getElementName(it) to descriptor.getElementDescriptor(it)
        }
        return JsonObject(
            element.mapValues { (name, value) ->
                val child = fields[name] ?: return@mapValues value
                if (name == DRINK_FIELD &&
                    child.kind == PrimitiveKind.STRING
                ) {
                    drinkCode(value)
                } else {
                    sanitize(value, child)
                }
            },
        )
    }

    private fun enumValue(element: JsonElement, descriptor: SerialDescriptor): JsonElement {
        if (!unknown(element, descriptor)) return element
        val name = simpleName(descriptor)
        if (name in TO_NULL) return JsonNull
        val names = names(descriptor)
        val default = DEFAULTS[name]?.takeIf { it in names } ?: names.first()
        return JsonPrimitive(default)
    }

    /** A row (an object) holding an unknown value of a [DROP_ROW] enum. */
    private fun dropsRow(element: JsonElement, descriptor: SerialDescriptor): Boolean {
        if (descriptor.kind != StructureKind.CLASS || element !is JsonObject) return false
        return (0 until descriptor.elementsCount).any { i ->
            val child = descriptor.getElementDescriptor(i)
            child.kind == SerialKind.ENUM &&
                simpleName(child) in DROP_ROW &&
                element[descriptor.getElementName(i)]?.let { unknown(it, child) } == true
        }
    }

    private fun unknown(element: JsonElement, descriptor: SerialDescriptor): Boolean {
        val value = (element as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return false
        return value !in names(descriptor)
    }

    private fun names(descriptor: SerialDescriptor) =
        (0 until descriptor.elementsCount).map { descriptor.getElementName(it) }

    private fun simpleName(descriptor: SerialDescriptor) =
        descriptor.serialName.removeSuffix("?").substringAfterLast('.')

    private fun drinkCode(element: JsonElement): JsonElement {
        val value = (element as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return element
        return JsonPrimitive(DrinkCatalog.code(value))
    }
}
