package app.kalil.ai

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.ai.AiFailureKind
import app.kalil.core.ai.GeminiModels
import app.kalil.core.model.MealSlot
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit

/** 003 Phase 19 (gemini-review G1–G9) against a real HTTP server: every failure shape, every response shape. */
@RunWith(AndroidJUnit4::class)
class GeminiReliabilityTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer().apply { start() }
    private lateinit var settings: SettingsStore
    private lateinit var diagnostics: AiDiagnostics

    @After fun stop() = server.close()

    private val key = "AQ.Ab8" + "x".repeat(40)
    private val fixtures = File("src/test/resources/fixtures/gemini")

    private suspend fun TestScope.provider(
        model: String? = null,
        picked: Boolean = true,
        baseUrl: String = server.url(
            "/",
        ).toString(),
    ): GeminiProvider {
        val dir = tmp.newFolder()
        AeadConfig.register()
        val aead = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        val secrets =
            SecretStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(dir, "k.preferences_pb")
                },
                aead,
            )
        secrets.set(SecretKey.GEMINI_API_KEY, key)
        settings =
            SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "s.preferences_pb") })
        model?.let { settings.setGeminiModel(it, picked) }
        diagnostics = AiDiagnostics(File(dir, "ai-diagnostics.jsonl"))
        return GeminiProvider(OkHttpClient(), secrets, settings, baseUrl, diagnostics)
    }

    private val photo =
        FoodRequest(photoJpeg = byteArrayOf(1, 2, 3), locale = "he-IL", mealSlot = MealSlot.LUNCH, localTime = "13:05")

    private fun ok(fixture: String = "valid.json") =
        MockResponse.Builder().code(200).body(File(fixtures, fixture).readText()).build()

    private fun error(code: Int, status: String, message: String, details: String = ""): MockResponse {
        val extra = if (details.isEmpty()) "" else ",\"details\":[$details]"
        return MockResponse.Builder().code(code)
            .body("""{"error":{"code":$code,"message":"$message","status":"$status"$extra}}""")
            .build()
    }

    private fun AiResult<*>.failure(): AiFailure? = when (this) {
        is AiResult.Retryable -> failure
        is AiResult.Fatal -> failure
        else -> null
    }

    @Test
    fun `F05_B8 default model is the fast 3_x Flash-Lite - low thinking, capped output`() = runTest {
        server.enqueue(ok())
        provider().analyzeFood(photo)
        val r = server.takeRequest()
        assertThat(r.url.encodedPath).isEqualTo("/v1beta/models/gemini-3.5-flash-lite:generateContent")
        val body = r.body!!.utf8()
        assertThat(body).contains("\"thinkingLevel\":\"low\"")
        assertThat(body).doesNotContain("thinkingBudget")
        assertThat(body).contains("\"maxOutputTokens\"")
    }

    @Test
    fun `F05_B8 T340 the thinking level is really sent inside generationConfig for every 3_x and latest name`() {
        val names = GeminiModels.FALLBACKS + listOf("gemini-flash-latest", "models/gemini-3.8-flash")
        names.forEach { name ->
            val food = GeminiProvider.requestBody(photo, name)
            val chat = GeminiProvider.chatBody("rules", "data", listOf(ChatTurn(true, "q")), name)
            listOf(food, chat).forEach { body ->
                val level = body["generationConfig"]!!.jsonObject["thinkingConfig"]?.jsonObject
                    ?.get("thinkingLevel")?.jsonPrimitive?.content
                assertWithMessage(name).that(level).isEqualTo("low")
            }
        }
        // …and left out on the one retry after Google refuses it (G2).
        val off = GeminiProvider.requestBody(photo, GeminiModels.DEFAULT, thinking = false)
        assertThat(off["generationConfig"]!!.jsonObject).doesNotContainKey("thinkingConfig")
    }

    @Test
    fun `F05_B13 404 with Google's "use models_X" - X is tried next and kept (1_2_2 diagnostics)`() = runTest {
        server.enqueue(
            error(
                404,
                "NOT_FOUND",
                "This model models/gemini-3-flash is no longer available to new users. Please update your code " +
                    "to use models/gemini-3.8-flash for the latest features and improvements.",
            ),
        )
        server.enqueue(ok())
        val p = provider(model = "gemini-3-flash")
        assertThat(p.analyzeFood(photo)).isInstanceOf(AiResult.Ok::class.java)
        server.takeRequest()
        assertThat(server.takeRequest().url.encodedPath).contains("/gemini-3.8-flash:")
        assertThat(settings.current().geminiModel).isEqualTo("gemini-3.8-flash")
        assertThat(diagnostics.recent().map { it.kind }).containsExactly("MODEL_NOT_FOUND", "OK").inOrder()
    }

    @Test
    fun `F05_B13 a hint naming a model already tried - the list goes on, nothing loops`() = runTest {
        server.enqueue(error(404, "NOT_FOUND", "gone. Please update your code to use models/gemini-3.5-flash-lite."))
        server.enqueue(ok())
        val p = provider()
        assertThat(p.analyzeFood(photo)).isInstanceOf(AiResult.Ok::class.java)
        server.takeRequest()
        assertThat(server.takeRequest().url.encodedPath).contains("/gemini-flash-lite-latest:")
    }

    @Test
    fun `F05_B13 a stored 2_5 model (1_2_2 default or picked) reads as the 3_x default`() = runTest {
        provider(model = "gemini-2.5-flash")
        assertThat(settings.current().geminiModel).isEqualTo(GeminiModels.DEFAULT)
    }

    @Test
    fun `F20_B7 T341 test timeout on a slow model - one faster model inside the same budget, kept`() = runTest {
        server.enqueue(ok().newBuilder().headersDelay(5, TimeUnit.SECONDS).build())
        server.enqueue(ok())
        val p = provider(model = "gemini-3.8-flash", picked = false) // a fallback kept earlier
        val started = System.currentTimeMillis()
        val r = p.analyzeFood(photo.copy(timeoutMs = 2_000, fasterOnTimeout = true))
        assertThat(System.currentTimeMillis() - started).isLessThan(3_000L)
        assertThat(r).isInstanceOf(AiResult.Ok::class.java)
        assertThat(server.takeRequest().url.encodedPath).contains("/gemini-3.8-flash:")
        assertThat(server.takeRequest().url.encodedPath).contains("/gemini-3.5-flash-lite:")
        assertThat(settings.current().geminiModel).isEqualTo("gemini-3.5-flash-lite")
        assertThat(diagnostics.recent().map { it.kind }).containsExactly("TIMEOUT", "OK").inOrder()
        assertThat(diagnostics.recent().first().ms).isAtLeast(1_000L) // the slow one had 60 % of the budget
    }

    @Test
    fun `F20_B7 a model the owner picked keeps the whole test budget and is never swapped (review M1)`() = runTest {
        server.enqueue(ok().newBuilder().headersDelay(1_200, TimeUnit.MILLISECONDS).build())
        val p = provider(model = "gemini-3.8-flash", picked = true)
        val r = p.analyzeFood(photo.copy(timeoutMs = 2_000, fasterOnTimeout = true))
        assertThat(r).isInstanceOf(AiResult.Ok::class.java) // 1.2 s > 60 % of 2 s: no slicing for a pick
        assertThat(server.requestCount).isEqualTo(1)
        assertThat(settings.current().geminiModel).isEqualTo("gemini-3.8-flash")
        assertThat(settings.current().geminiModelPicked).isTrue()
    }

    @Test
    fun `F20_B7 T341 faster once only, and photos keep their whole budget (no switch)`() = runTest {
        repeat(2) { server.enqueue(ok().newBuilder().headersDelay(5, TimeUnit.SECONDS).build()) }
        val p = provider(model = "gemini-3.8-flash", picked = false)
        val test = p.analyzeFood(photo.copy(timeoutMs = 1_500, fasterOnTimeout = true))
        assertThat(test.failure()!!.kind).isEqualTo(AiFailureKind.TIMEOUT)
        assertThat(server.requestCount).isEqualTo(2)
        assertThat(settings.current().geminiModel).isEqualTo("gemini-3.8-flash")
        server.enqueue(ok().newBuilder().headersDelay(5, TimeUnit.SECONDS).build())
        val meal = p.analyzeFood(photo.copy(timeoutMs = 800))
        assertThat(meal.failure()!!.kind).isEqualTo(AiFailureKind.TIMEOUT)
        assertThat(server.requestCount).isEqualTo(3)
        assertThat(diagnostics.recent().last().ms).isAtLeast(700L)
    }

    @Test
    fun `F05_B8 Gemini 3 and latest aliases get thinkingLevel low, food and coach alike`() = runTest {
        server.enqueue(ok())
        server.enqueue(
            MockResponse.Builder().code(200).body("""{"candidates":[{"content":{"parts":[{"text":"hi"}]}}]}""").build(),
        )
        val p = provider(model = "gemini-3-flash")
        p.analyzeFood(photo)
        p.chat("rules", "data", listOf(ChatTurn(true, "q")))
        repeat(2) {
            val body = server.takeRequest().body!!.utf8()
            assertThat(body).contains("\"thinkingLevel\":\"low\"")
            assertThat(body).doesNotContain("thinkingBudget")
        }
    }

    @Test
    fun `F05_B9 Google refuses the thinking setting - one retry without it, remembered for that model`() = runTest {
        server.enqueue(error(400, "INVALID_ARGUMENT", "Thinking level is not supported for this model."))
        server.enqueue(ok())
        server.enqueue(ok())
        val p = provider(model = "gemini-3-flash")
        assertThat(p.analyzeFood(photo)).isInstanceOf(AiResult.Ok::class.java)
        assertThat(server.takeRequest().body!!.utf8()).contains("thinkingConfig")
        assertThat(server.takeRequest().body!!.utf8()).doesNotContain("thinkingConfig")
        p.analyzeFood(photo)
        assertThat(server.takeRequest().body!!.utf8()).doesNotContain("thinkingConfig") // remembered
    }

    @Test
    fun `F05_B10 not in the free tier - the next model is tried and kept`() = runTest {
        server.enqueue(
            error(
                429,
                "RESOURCE_EXHAUSTED",
                "Quota exceeded for metric: free_tier_requests, limit: 0, model: gemini-3.5-flash-lite",
            ),
        )
        server.enqueue(ok())
        val p = provider()
        assertThat(p.analyzeFood(photo)).isInstanceOf(AiResult.Ok::class.java)
        assertThat(server.takeRequest().url.encodedPath).contains("/gemini-3.5-flash-lite:")
        assertThat(server.takeRequest().url.encodedPath).contains("/gemini-flash-lite-latest:")
        assertThat(settings.current().geminiModel).isEqualTo("gemini-flash-lite-latest")
        assertThat(diagnostics.recent().map { it.kind }).containsExactly("NOT_IN_FREE_TIER", "OK").inOrder()
    }

    @Test
    fun `F05_B10 a retired model (404) falls back to the list from the start`() = runTest {
        server.enqueue(error(404, "NOT_FOUND", "models/gemini-old is not found for API version v1beta"))
        server.enqueue(ok())
        val p = provider(model = "gemini-old")
        assertThat(p.analyzeFood(photo)).isInstanceOf(AiResult.Ok::class.java)
        server.takeRequest()
        assertThat(server.takeRequest().url.encodedPath).contains("${GeminiModels.DEFAULT}:")
        assertThat(settings.current().geminiModel).isEqualTo(GeminiModels.DEFAULT)
    }

    @Test
    fun `F05_B10 every fallback refused - fatal with the last kind, nothing loops`() = runTest {
        repeat(GeminiModels.FALLBACKS.size) {
            server.enqueue(error(429, "RESOURCE_EXHAUSTED", "Quota exceeded, limit: 0"))
        }
        val r = provider().analyzeFood(photo)
        assertThat(r).isInstanceOf(AiResult.Fatal::class.java)
        assertThat((r as AiResult.Fatal).reason).isEqualTo(FatalReason.NOT_IN_FREE_TIER)
        assertThat(server.requestCount).isEqualTo(GeminiModels.FALLBACKS.size)
    }

    @Test
    fun `F05_B2 quota today and rate limit retry, server errors retry, all with Google's status kept`() = runTest {
        val p = provider()
        server.enqueue(
            error(
                429,
                "RESOURCE_EXHAUSTED",
                "Quota exceeded, limit: 250",
                """{"@type":"type.googleapis.com/google.rpc.QuotaFailure",""" +
                    """"violations":[{"quotaId":"GenerateRequestsPerDayPerProjectPerModel-FreeTier"}]}""",
            ),
        )
        val day = p.analyzeFood(photo)
        assertThat(day).isInstanceOf(AiResult.Retryable::class.java)
        assertThat(day.failure()!!.kind).isEqualTo(AiFailureKind.QUOTA_TODAY)
        assertThat(day.failure()!!.httpCode).isEqualTo(429)
        assertThat(day.failure()!!.status).isEqualTo("RESOURCE_EXHAUSTED")
        server.enqueue(error(503, "UNAVAILABLE", "The model is overloaded. Please try again later."))
        assertThat(p.analyzeFood(photo).failure()!!.kind).isEqualTo(AiFailureKind.SERVER)
    }

    @Test
    fun `F05_B6 a rejected key is fatal BAD_KEY, and the key never reaches the diagnostics`() = runTest {
        server.enqueue(
            error(
                400,
                "INVALID_ARGUMENT",
                "API key not valid. Please pass a valid API key.",
                """{"@type":"type.googleapis.com/google.rpc.ErrorInfo","reason":"API_KEY_INVALID"}""",
            ),
        )
        val p = provider()
        val r = p.analyzeFood(photo)
        assertThat((r as AiResult.Fatal).reason).isEqualTo(FatalReason.BAD_KEY)
        assertThat(r.failure!!.kind).isEqualTo(AiFailureKind.BAD_KEY)
        assertThat(diagnostics.file.readText()).doesNotContain(key)
        assertThat(diagnostics.file.readText()).doesNotContain("AQ.Ab8")
        assertThat(diagnostics.recent().single().details()).isEqualTo("BAD_KEY · HTTP 400 · INVALID_ARGUMENT")
    }

    @Test
    fun `F05_I2 no answer in time - TIMEOUT (retry), with the seconds recorded`() = runTest {
        server.enqueue(ok().newBuilder().headersDelay(3, TimeUnit.SECONDS).build())
        val r = provider().analyzeFood(photo.copy(timeoutMs = 500))
        assertThat(r).isInstanceOf(AiResult.Retryable::class.java)
        assertThat(r.failure()!!.kind).isEqualTo(AiFailureKind.TIMEOUT)
        assertThat(diagnostics.recent().single().ms).isAtLeast(400L)
    }

    @Test
    fun `F05_B1 nothing listening - NO_NETWORK (retry)`() = runTest {
        val r = provider(baseUrl = "http://127.0.0.1:1/").analyzeFood(photo.copy(timeoutMs = 3_000))
        assertThat(r).isInstanceOf(AiResult.Retryable::class.java)
        assertThat(r.failure()!!.kind).isEqualTo(AiFailureKind.NO_NETWORK)
    }

    @Test
    fun `F05_G2 Gemini 3 answer in several parts with a thought part - the proposal is read`() = runTest {
        server.enqueue(ok("valid-3x-thought-parts.json"))
        val r = provider(model = "gemini-3-flash").analyzeFood(photo)
        assertThat((r as AiResult.Ok).value).isInstanceOf(FoodAnalysis.Proposal::class.java)
    }

    @Test
    fun `F05_B3 truncated (MAX_TOKENS) and safety-blocked answers are named, not "invalid"`() = runTest {
        server.enqueue(ok("truncated.json"))
        server.enqueue(ok("finish-safety.json"))
        server.enqueue(ok("blocked.json"))
        val p = provider()
        assertThat(((p.analyzeFood(photo) as AiResult.Ok).value as FoodAnalysis.Invalid).reason).isEqualTo("truncated")
        assertThat(
            ((p.analyzeFood(photo) as AiResult.Ok).value as FoodAnalysis.Invalid).reason,
        ).isEqualTo("blocked: SAFETY")
        assertThat(
            ((p.analyzeFood(photo) as AiResult.Ok).value as FoodAnalysis.Invalid).reason,
        ).isEqualTo("blocked: SAFETY")
    }

    @Test
    fun `F20_G4 the model picker lists generateContent Flash models from Google`() = runTest {
        server.enqueue(ok("models.json"))
        val r = provider().listModels()
        assertThat((r as AiResult.Ok).value).containsExactly("gemini-3.5-flash-lite", "gemini-3.8-flash").inOrder()
        val req = server.takeRequest()
        assertThat(req.url.encodedPath).isEqualTo("/v1beta/models")
        assertThat(req.headers["x-goog-api-key"]).isEqualTo(key)
    }

    @Test
    fun `F05_E2 diagnostics keep the last 20 calls only`() = runTest {
        repeat(25) { server.enqueue(error(503, "UNAVAILABLE", "busy $it")) }
        val p = provider()
        repeat(25) { p.analyzeFood(photo) }
        assertThat(diagnostics.recent()).hasSize(20)
        assertThat(diagnostics.recent().last().message).contains("busy 24")
    }

    @Test
    fun `F05_B12 a fallback to an alias sticks - the old-default migration doesn't undo it (review H1)`() = runTest {
        server.enqueue(error(429, "RESOURCE_EXHAUSTED", "Quota exceeded, limit: 0"))
        server.enqueue(ok())
        server.enqueue(ok())
        val p = provider()
        assertThat(p.analyzeFood(photo)).isInstanceOf(AiResult.Ok::class.java)
        assertThat(settings.current().geminiModel).isEqualTo("gemini-flash-lite-latest")
        p.analyzeFood(photo) // the next meal goes straight to the model that works
        repeat(2) { server.takeRequest() }
        assertThat(server.takeRequest().url.encodedPath).contains("/gemini-flash-lite-latest:")
        assertThat(settings.current().geminiModelPicked).isFalse() // a fallback, not the owner's pick (review M2)
        // The slow ≤ 1.2.1 alias, even marked "chosen" by a 1.2.2 fallback, reads as the 3.x default.
        settings.setGeminiModel("gemini-flash-latest")
        assertThat(settings.current().geminiModel).isEqualTo(GeminiModels.DEFAULT)
    }

    @Test
    fun `F05_I3 one budget for the whole call - slow fallbacks never add up past it (review M2)`() = runTest {
        repeat(GeminiModels.FALLBACKS.size) {
            server.enqueue(
                error(429, "RESOURCE_EXHAUSTED", "Quota exceeded, limit: 0").newBuilder()
                    .headersDelay(400, TimeUnit.MILLISECONDS).build(),
            )
        }
        val started = System.currentTimeMillis()
        val r = provider().analyzeFood(photo.copy(timeoutMs = 1_000))
        assertThat(System.currentTimeMillis() - started).isLessThan(2_500L)
        assertThat(r.failure()!!.kind).isAnyOf(AiFailureKind.TIMEOUT, AiFailureKind.NOT_IN_FREE_TIER)
        assertThat(server.requestCount).isLessThan(GeminiModels.FALLBACKS.size)
    }
}
