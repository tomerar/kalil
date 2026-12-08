package app.kalil.qa

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * Q07 (1.9.1 finish, Phase 5): with no network everything but sync works. Only three places reach the network — the
 * barcode lookup (Open Food Facts), the data-repo sync and its GitHub client — and each has its offline test: the
 * barcode „אין חיבור“ with Retry and the three other ways (F40_B2, F04_B1), the sync's Retry with the plain-words
 * error (SyncServiceTest T590 A-18), the bundled food bank offline (F34_U1); the Claude meal is parsed on the phone.
 * The whole unit-test suite runs with no network. A new network user fails here until it gets its offline case.
 */
class Q07OfflineRuleTest {
    private val main = File("src/main/kotlin/app/kalil")

    @Test
    fun `Q07 only the barcode lookup and the sync reach the network - each has its offline case`() {
        val net = Regex("""okhttp3|java\.net\.(URL|HttpURLConnection|Socket)|HttpsURLConnection|ktor|retrofit""")
        val users = main.walkTopDown().filter { it.extension == "kt" && net.containsMatchIn(it.readText()) }
            .map { it.relativeTo(main).invariantSeparatorsPath }.toSet()
        assertWithMessage("network users").that(users).containsExactly(
            "di/NetworkModule.kt",
            "food/barcode/OpenFoodFacts.kt",
            "sync/GitHubClient.kt",
            "sync/SyncService.kt",
        )
    }
}
