package app.kalil.backup

import app.kalil.core.food.DrinkCatalog
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * D4-02 (backup-format: "Unknown enum values map to a default, never fail the restore"): a backup written by a newer
 * Kalil may hold an enum value this one doesn't know (a new `FoodSource`, a new drink code). Before decoding, every
 * such value is replaced by its documented default — `FoodSource` → `TEXT`, `drink` → `other`, the rest below (else
 * the enum's first value). Runs after the checksum was verified on the file as written.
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

    /** The drink-code fields (claude-meal-share.md codes; unknown → `other`). */
    private const val DRINK_FIELD = "drink"

    fun sanitize(element: JsonElement, descriptor: SerialDescriptor): JsonElement = when {
        descriptor.kind == SerialKind.ENUM -> enumValue(element, descriptor)
        descriptor.kind == StructureKind.LIST && element is JsonArray ->
            JsonArray(element.map { sanitize(it, descriptor.getElementDescriptor(0)) })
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
        val value = (element as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return element
        val names = (0 until descriptor.elementsCount).map { descriptor.getElementName(it) }
        if (value in names) return element
        val default = DEFAULTS[descriptor.serialName.removeSuffix("?").substringAfterLast('.')]
            ?.takeIf { it in names } ?: names.first()
        return JsonPrimitive(default)
    }

    private fun drinkCode(element: JsonElement): JsonElement {
        val value = (element as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return element
        return JsonPrimitive(DrinkCatalog.code(value))
    }
}
