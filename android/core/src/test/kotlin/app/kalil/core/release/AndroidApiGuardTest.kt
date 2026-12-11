package app.kalil.core.release

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 016 T736 fresh review R-1: `:core` is plain JVM, so Android lint never checks its calls against minSdk 29 — a
 * java.time method that exists on the JVM but only from a later Android API compiles, passes every test here, and then
 * crashes on the phone (NoSuchMethodError). This scan bans the calls Kalil could reach for; the app module has lint.
 */
class AndroidApiGuardTest {
    /** Call → the Android API it needs (min is 29). */
    private val banned = mapOf(
        "LocalDate.ofInstant(" to 34,
        "LocalTime.ofInstant(" to 34,
        ".datesUntil(" to 34,
        ".toEpochSecond(java.time.LocalTime" to 34,
        "toDaysPart()" to 31,
        "toHoursPart()" to 31,
        "toMinutesPart()" to 31,
        "toSecondsPart()" to 31,
        "toMillisPart()" to 31,
        ".dividedBy(java.time.Duration" to 31,
        "Duration.truncatedTo(" to 31,
    )

    @Test
    fun `R-1 core uses no java-time call newer than the app's minSdk 29`() {
        val main = File("src/main/kotlin")
        val files = main.walkTopDown().filter { it.extension == "kt" }.toList()
        assertWithMessage("core sources found").that(files.size).isGreaterThan(MIN_FILES)
        val bad = files.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                banned.entries.firstOrNull { it.key in line }?.let { "${f.name}:${i + 1} ${it.key} (API ${it.value})" }
            }
        }
        assertWithMessage("calls that crash on Android 10-13").that(bad).isEmpty()
    }

    @Test
    fun `the scan does catch a banned call - the check itself is real`() {
        val line = "val d = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)"
        assertWithMessage("caught").that(banned.keys.any { it in line }).isTrue()
    }

    private companion object {
        const val MIN_FILES = 50
    }
}
