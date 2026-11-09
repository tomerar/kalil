package app.kalil.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.kalil.R
import java.text.NumberFormat

/**
 * T407 (owner, G5): how an item's amount reads — "2 slices · 60 g" / "2 פרוסות · 60 ג׳". [unit] is a code (slice,
 * piece, serving, cup, tbsp; their Hebrew names map to the same) with plurals, or any portion name he typed, shown as
 * is. Null when nothing is known.
 */
@Composable
fun itemAmountText(qty: Double?, unit: String?, grams: Double?): String? {
    val count = if (qty != null && unit != null && qty > 0) countText(qty, unit) else null
    val weight = grams?.takeIf { it > 0 }?.let { stringResource(R.string.amount_grams, amountNumber(it)) }
    return listOfNotNull(count, weight).joinToString(" · ").ifEmpty { null }
}

@Composable
private fun countText(qty: Double, unit: String): String {
    val n = amountNumber(qty)
    val plural = UNIT_PLURALS[UNIT_ALIASES[unit.trim().lowercase()] ?: unit.trim().lowercase()]
        ?: return stringResource(R.string.amount_count_named, n, unit.trim())
    // A whole count picks its plural form; a fraction ("1.5") reads with the general ("other") form.
    val quantity = if (qty % 1.0 == 0.0) qty.toInt() else FRACTION_QUANTITY
    return pluralStringResource(plural, quantity, n)
}

@Composable
private fun amountNumber(x: Double): String =
    NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0]).apply { maximumFractionDigits = 1 }
        .format(x)

private val UNIT_PLURALS = mapOf(
    "slice" to R.plurals.unit_slice,
    "piece" to R.plurals.unit_piece,
    "serving" to R.plurals.unit_serving,
    "cup" to R.plurals.unit_cup,
    "tbsp" to R.plurals.unit_tbsp,
)

/** Hebrew portion names he may type for the same units. */
private val UNIT_ALIASES = mapOf(
    "פרוסה" to "slice",
    "slices" to "slice",
    "יחידה" to "piece",
    "pieces" to "piece",
    "מנה" to "serving",
    "portion" to "serving",
    "כוס" to "cup",
    "כף" to "tbsp",
)

/** No language has a plural rule for 100 other than "other". */
private const val FRACTION_QUANTITY = 100
