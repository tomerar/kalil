package app.kalil.core.reminders

import app.kalil.core.target.TargetCalculator
import kotlin.math.roundToLong

/**
 * 003 T320 (U-D-08): the weigh-in notification's reply box. Lenient about how a number is written (a comma, a
 * unit), strict about what it is — and every outcome is answered in the notification ("Saved: 92.4 kg" or why not).
 */
object WeighInReply {
    sealed interface Result {
        data class Saved(val kg: Double) : Result

        data object NotANumber : Result

        data object OutOfRange : Result

        /**
         * A-05: far from the last weight (a typo like 82.4 for 92.4) — not saved; the app asks first, as its dialog
         * does.
         */
        data class Unusual(val kg: Double, val previousKg: Double) : Result
    }

    val MIN_KG = TargetCalculator.MIN_WEIGHT_KG.toInt()
    val MAX_KG = TargetCalculator.MAX_WEIGHT_KG.toInt()

    private val NUMBER = Regex("""^(\d{1,3}(?:[.,]\d+)?)\s*(kg|ק״ג|ק"ג|קג|קילו)?$""", RegexOption.IGNORE_CASE)

    fun parse(text: String?): Result {
        val match = NUMBER.matchEntire(text?.trim().orEmpty()) ?: return Result.NotANumber
        val kg = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return Result.NotANumber
        if (kg !in TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG) return Result.OutOfRange
        return Result.Saved((kg * TENTHS).roundToLong() / TENTHS)
    }

    /** A-05: the in-app "unusual, save anyway?" rule applied to a notification reply. */
    fun check(result: Result, previousKg: Double?): Result =
        if (result is Result.Saved &&
            previousKg != null &&
            app.kalil.core.trend.WeightTrend.needsConfirmation(result.kg, previousKg)
        ) {
            Result.Unusual(result.kg, previousKg)
        } else {
            result
        }

    private const val TENTHS = 10.0
}
