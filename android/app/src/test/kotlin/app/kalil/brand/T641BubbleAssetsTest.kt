package app.kalil.brand

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * T641 (013 plan §1, FR-B01/B02, SC-B5, A-29, A-31): the committed bubble art is exactly what
 * `android/scripts/export_bubble.py` wrote from the approved ChatGPT sources. The script records the SHA-256 of every
 * input and output in `export_bubble.lock.json` (`--check` re-exports and compares bytes); this test holds the
 * committed files to that record, so a hand-edited asset, an edited source or a stray old drawable fails the build.
 */
class T641BubbleAssetsTest {
    private val repo = File("../..").canonicalFile
    private val lock = Json.parseToJsonElement(
        File(repo, "android/scripts/export_bubble.lock.json").readText(),
    ).jsonObject
    private val outputs = lock.getValue("outputs").jsonObject
    private val inputs = lock.getValue("inputs").jsonObject

    @Test
    fun `T641 the sources in docs-brand-bubble-chatgpt are unchanged since the export`() {
        assertThat(inputs).isNotEmpty()
        inputs.forEach { (path, sha) ->
            assertWithMessage(path).that(sha256(File(repo, path))).isEqualTo(sha.jsonPrimitive.content)
        }
    }

    @Test
    fun `T641 every exported file is committed byte for byte as the script wrote it`() {
        outputs.forEach { (path, entry) ->
            val file = File(repo, path)
            assertWithMessage("$path exists").that(file.isFile).isTrue()
            val o = entry.jsonObject
            assertWithMessage(
                "$path bytes",
            ).that(file.length()).isEqualTo(o.getValue("bytes").jsonPrimitive.int.toLong())
            assertWithMessage("$path sha256").that(sha256(file)).isEqualTo(o.getValue("sha256").jsonPrimitive.content)
        }
    }

    @Test
    fun `T641 no brand asset exists outside the export - the old vector mark and launcher colour are gone`() {
        val res = listOf("main", "debug", "benchmark", "release").map { File(repo, "android/app/src/$it/res") }
        val launcher = "ic_launcher_(foreground|foreground_blink|background|monochrome)"
        val brand = Regex("""^(bubble_.*|$launcher|ic_stat_(kalil|plain))\..+$""")
        val found = res.filter { it.isDirectory }.flatMap { dir ->
            dir.walkTopDown().filter {
                it.isFile && brand.matches(it.name)
            }.map { it.relativeTo(repo).invariantSeparatorsPath }
        }
        assertThat(found).containsExactlyElementsIn(outputs.keys)
        val values = res.filter { it.isDirectory }.flatMap { d -> d.walkTopDown().filter { it.extension == "xml" } }
        values.forEach { assertWithMessage(it.path).that(it.readText()).doesNotContain("kalil_launcher_background") }
        val icon = File(repo, "android/app/src/main/res/mipmap-anydpi/ic_launcher.xml").readText()
        listOf("background", "foreground", "monochrome").forEach {
            assertThat(icon).contains("@mipmap/ic_launcher_$it")
        }
    }

    @Test
    fun `F71_B1 F71_E1 T641 every density is exported, the alpha has its own background, the art is within budget`() {
        val densities = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
        densities.forEach { d ->
            // T644 (FR-B03): the blink frame of the cold-start overlay sits beside the foreground, at its scale.
            listOf("foreground", "foreground_blink", "background", "monochrome").forEach {
                assertThat(outputs.keys).contains("android/app/src/main/res/mipmap-$d/ic_launcher_$it.webp")
            }
            listOf("kalil", "plain").forEach {
                assertThat(outputs.keys).contains("android/app/src/main/res/drawable-$d/ic_stat_$it.webp")
            }
            val main = "android/app/src/main/res/mipmap-$d/ic_launcher_background.webp"
            val alpha = "android/app/src/debug/res/mipmap-$d/ic_launcher_background.webp"
            assertWithMessage("alpha background differs ($d)").that(sha(alpha)).isNotEqualTo(sha(main))
        }
        assertThat(lock.getValue("total_bytes").jsonPrimitive.int).isAtMost(BUDGET_BYTES)
    }

    @Test
    fun `T641 A-29 only placed kinds are exported - no REMINDERS, no suitcase, no draft 05 or 07`() {
        val kinds = outputs.keys.mapNotNull { Regex("""bubble_(\w+)\.webp$""").find(it)?.groupValues?.get(1) }
        assertThat(kinds).containsExactly(
            "welcome",
            "morning",
            "nice_job",
            "nudge",
            "oops",
            "closed",
            "glow",
            "sleepy",
            "thinking",
            "safe",
            "food",
            "water",
            "weight",
            "movement",
            "progress",
            "fasting",
            "photo",
            "backup",
            "watch",
            "craving",
            "sick_day",
            "settings",
        )
        listOf("companions/25.png", "companions/30.png", "moods/draft_05.png", "moods/draft_07.png").forEach { src ->
            assertThat(inputs.keys).doesNotContain("docs/brand/bubble/chatgpt/$src")
        }
    }

    private fun sha(path: String) = outputs.getValue(path).jsonObject.getValue("sha256").jsonPrimitive.content

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val BUDGET_BYTES = 1_500_000 // SC-B5
    }
}
