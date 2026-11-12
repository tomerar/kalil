package app.kalil

/**
 * FileProvider caches its roots per authority in a static map; each Robolectric test has its own cache dir, so a root
 * cached by one test breaks the next one that shares a photo (the F15PolishTest pattern, shared for 005).
 */
fun clearFileProviderCache() {
    runCatching {
        val f = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
        f.isAccessible = true
        (f.get(null) as MutableMap<*, *>).clear()
    }
}
