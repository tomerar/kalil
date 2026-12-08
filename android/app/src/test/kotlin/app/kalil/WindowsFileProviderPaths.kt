package app.kalil

import android.net.Uri
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.util.reflector.Accessor
import org.robolectric.util.reflector.Direct
import org.robolectric.util.reflector.ForType
import org.robolectric.util.reflector.Reflector.reflector
import java.io.File
import java.io.IOException

/**
 * BUG-201: androidx `FileProvider`'s path strategy matches a file to its root with `rootPath + '/'` (and strips a
 * trailing `'/'`). On Windows a canonical path uses `\`, so no file ever "belongs" to a root and every share fails with
 * "Failed to find configured root" — a host quirk, not the app (the photo paths were checked on an emulator). Where
 * the separator is `/` (Linux CI, Android) this shadow calls the library's own code unchanged. On Windows it runs the
 * same algorithm on `/`-separated paths, against the roots the library itself parsed from `file_paths.xml` — a file
 * outside them still fails exactly as on Android.
 *
 * Registered for every test in `src/test/resources/robolectric.properties`.
 */
@Implements(className = WindowsFileProviderPaths.STRATEGY, isInAndroidSdk = false)
class WindowsFileProviderPaths {
    @RealObject private lateinit var real: Any

    private val original get() = reflector(Strategy::class.java, real)

    @Implementation
    fun getUriForFile(file: File): Uri {
        if (File.separatorChar == '/') return original.getUriForFile(file)
        val path = try {
            file.canonicalFile.invariantSeparatorsPath
        } catch (e: IOException) {
            throw IllegalArgumentException("Failed to resolve canonical path for $file", e)
        }
        val root = original.getRoots().entries
            .filter { belongsToRoot(path, it.value.invariantSeparatorsPath) }
            .maxByOrNull { it.value.invariantSeparatorsPath.length }
            ?: throw IllegalArgumentException("Failed to find configured root that contains $path")
        val rootPath = root.value.invariantSeparatorsPath
        val rest = if (rootPath.endsWith("/")) path.substring(rootPath.length) else path.substring(rootPath.length + 1)
        return Uri.Builder().scheme("content").authority(original.getAuthority())
            .encodedPath(Uri.encode(root.key) + '/' + Uri.encode(rest, "/")).build()
    }

    @Implementation
    @Suppress("ThrowsCount") // mirrors androidx FileProvider's own getFileForUri, throw for throw
    fun getFileForUri(uri: Uri): File {
        if (File.separatorChar == '/') return original.getFileForUri(uri)
        val encoded = uri.encodedPath!!
        val split = encoded.indexOf('/', 1)
        val tag = Uri.decode(encoded.substring(1, split))
        val path = Uri.decode(encoded.substring(split + 1))
        val root = original.getRoots()[tag] ?: throw IllegalArgumentException("Unable to find configured root for $uri")
        val file = try {
            File(root, path).canonicalFile
        } catch (e: IOException) {
            throw IllegalArgumentException("Failed to resolve canonical path for ${File(root, path)}", e)
        }
        if (!belongsToRoot(file.invariantSeparatorsPath, root.invariantSeparatorsPath)) {
            throw SecurityException("Resolved path jumped beyond configured root")
        }
        return file
    }

    /** The library's rule, on `/`-separated paths. */
    private fun belongsToRoot(filePath: String, rootPath: String): Boolean {
        val f = filePath.removeSuffix("/")
        val r = rootPath.removeSuffix("/")
        return f == r || f.startsWith("$r/")
    }

    @ForType(className = STRATEGY)
    interface Strategy {
        @Direct fun getUriForFile(file: File): Uri

        @Direct fun getFileForUri(uri: Uri): File

        @Accessor("mAuthority")
        fun getAuthority(): String

        @Accessor("mRoots")
        fun getRoots(): HashMap<String, File>
    }

    companion object {
        const val STRATEGY = "androidx.core.content.FileProvider\$SimplePathStrategy"
    }
}
