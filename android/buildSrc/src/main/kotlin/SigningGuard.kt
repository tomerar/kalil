import java.io.File
import java.security.KeyStore
import java.security.MessageDigest

/**
 * F1-39 (H6-3, D-92 defense in depth): the public app (`KALIL_CHANNEL=release`, app.kalil) is never signed with the
 * committed alpha debug key (D-43) — the same cert release.yml's apksigner step refuses, checked here before the
 * build. Beta (app.kalil.beta, D-44) is signed with that key on purpose; a local / CI smoke release may be with the
 * experiments override; neither is the public app.
 */
object SigningGuard {
    /** SHA-256 of the alpha debug key's certificate (`android/app/alpha-debug.keystore`, D-43; release.yml). */
    const val DEBUG_CERT_SHA256 = "3f247ba32b60192f7a4483d46b4be2e2adae3a612fa2ab6011303eb013d11684"

    /** The lowercase hex SHA-256 of [alias]'s certificate in [keystore] (JKS or PKCS12). */
    fun certSha256(keystore: File, storePassword: String, alias: String): String {
        val store = listOf("PKCS12", "JKS").firstNotNullOf { type ->
            runCatching {
                KeyStore.getInstance(type).apply { keystore.inputStream().use { load(it, storePassword.toCharArray()) } }
            }.getOrNull()
        }
        val cert = requireNotNull(store.getCertificate(alias)) { "no certificate '$alias' in ${keystore.name}" }
        return MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) }
    }

    /** Why this release build must not run, or null. [certSha256] = the cert it would be signed with. */
    fun refusal(channel: String?, hasReleaseKey: Boolean, allowOverride: Boolean, certSha256: String): String? = when {
        channel == "release" && certSha256.equals(DEBUG_CERT_SHA256, ignoreCase = true) ->
            "KALIL_CHANNEL=release would be signed with the public debug key (D-92). Refusing to build app.kalil."
        channel == "beta" -> null
        !hasReleaseKey && !allowOverride ->
            "Release signing secrets are missing. Refusing to build a debug-signed release APK. " +
                "(Override for experiments only: -Pkalil.allowDebugSignedRelease=true)"
        else -> null
    }
}
