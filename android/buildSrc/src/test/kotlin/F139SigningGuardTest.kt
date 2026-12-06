import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * F1-39 (H6-3, D-92 defense in depth): Gradle refuses to build the public app (`KALIL_CHANNEL=release`, app.kalil)
 * signed with the committed alpha debug key — whatever the secrets hold and even with the experiments override.
 * Beta (app.kalil.beta, D-44) and the local / CI smoke release keep the fixed debug key.
 */
class F139SigningGuardTest {
    private val appDir = File(System.getProperty("kalil.appDir") ?: "../app")

    @Test
    fun `F1-39 the committed alpha key is the debug cert the guard knows`() {
        val cert = SigningGuard.certSha256(appDir.resolve("alpha-debug.keystore"), "android", "androiddebugkey")
        assertEquals(SigningGuard.DEBUG_CERT_SHA256, cert)
    }

    @Test
    fun `F1-39 a release-channel build signed with the debug cert is refused, override or not`() {
        val debug = SigningGuard.DEBUG_CERT_SHA256
        assertNotNull(SigningGuard.refusal("release", hasReleaseKey = true, allowOverride = false, certSha256 = debug))
        assertNotNull(SigningGuard.refusal("release", hasReleaseKey = false, allowOverride = true, certSha256 = debug))
        assertNull(SigningGuard.refusal("release", hasReleaseKey = true, allowOverride = false, certSha256 = "ab12"))
    }

    @Test
    fun `F1-39 beta and the local smoke release keep the debug key`() {
        val debug = SigningGuard.DEBUG_CERT_SHA256
        assertNull(SigningGuard.refusal("beta", hasReleaseKey = false, allowOverride = false, certSha256 = debug))
        assertNull(SigningGuard.refusal("beta", hasReleaseKey = true, allowOverride = false, certSha256 = debug))
        assertNull(SigningGuard.refusal(null, hasReleaseKey = false, allowOverride = true, certSha256 = debug))
        assertNotNull(SigningGuard.refusal(null, hasReleaseKey = false, allowOverride = false, certSha256 = debug))
    }

    @Test
    fun `F1-39 the app build runs the guard before every release build`() {
        val script = appDir.resolve("build.gradle.kts").readText()
        assertTrue(script.contains("SigningGuard.refusal("))
        assertTrue(script.contains("SigningGuard.certSha256("))
    }
}
