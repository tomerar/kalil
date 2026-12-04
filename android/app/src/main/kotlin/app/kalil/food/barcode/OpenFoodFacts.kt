package app.kalil.food.barcode

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** Per-100 g nutrition from Open Food Facts (free, no key — research D6). */
data class Product(
    val barcode: String,
    val name: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val servingGrams: Double?,
)

sealed interface LookupResult {
    data class Found(val product: Product) : LookupResult

    /** Unknown product or no nutrition data → manual add, saved to the library (FR-007). */
    data object NotFound : LookupResult

    data object Offline : LookupResult
}

class OpenFoodFacts(private val http: OkHttpClient, private val baseUrl: String = BASE_URL) {
    suspend fun lookup(barcode: String, hebrew: Boolean): LookupResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/api/v2/product/$barcode.json?fields=$FIELDS")
            .header("User-Agent", USER_AGENT)
            .build()
        try {
            http.newCall(request).execute().use { r ->
                if (r.code == HTTP_NOT_FOUND) return@use LookupResult.NotFound
                if (!r.isSuccessful) return@use LookupResult.Offline
                parse(barcode, r.body.string(), hebrew)
            }
        } catch (_: IOException) {
            LookupResult.Offline
        }
    }

    companion object {
        const val BASE_URL = "https://world.openfoodfacts.org"
        private const val FIELDS = "product_name,product_name_he,product_name_en,serving_size,nutriments"

        /** Generic client name with the real version — no personal data (OFF asks apps to identify themselves). */
        internal val USER_AGENT = "Kalil/${app.kalil.BuildConfig.VERSION_NAME} (Android)"
        private const val HTTP_NOT_FOUND = 404
        private val json = Json { ignoreUnknownKeys = true }
        private val SERVING = Regex("""(\d+(?:[.,]\d+)?)\s*g""", RegexOption.IGNORE_CASE)

        fun parse(barcode: String, body: String, hebrew: Boolean): LookupResult {
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            val product = root?.takeIf { it["status"]?.jsonPrimitive?.intOrNull == 1 }?.get("product") as? JsonObject
            val nutriments = product?.get("nutriments") as? JsonObject
            val kcal = nutriments?.number("energy-kcal_100g")
            if (product == null || nutriments == null || kcal == null) return LookupResult.NotFound
            val name = (if (hebrew) product.text("product_name_he") else product.text("product_name_en"))
                ?: product.text("product_name") ?: barcode
            val serving = product.text("serving_size")
                ?.let { SERVING.find(it)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull() }
            return LookupResult.Found(
                Product(
                    barcode,
                    name,
                    kcal,
                    nutriments.number("proteins_100g") ?: 0.0,
                    nutriments.number("carbohydrates_100g") ?: 0.0,
                    nutriments.number("fat_100g") ?: 0.0,
                    serving,
                ),
            )
        }

        private fun JsonObject.number(key: String) = this[key]?.jsonPrimitive?.doubleOrNull

        private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
    }
}
