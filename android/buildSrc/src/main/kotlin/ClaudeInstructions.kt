import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.security.MessageDigest

/** T460a (D-60): the marker on the first line; Kalil's parser never reads a meal from text that holds it (#1). */
const val CLAUDE_INSTRUCTIONS_MARKER = "KALIL-INSTRUCTIONS"

/** The asset's file name inside the app's assets. */
const val CLAUDE_INSTRUCTIONS_ASSET = "kalil-instructions.txt"

/** More than this pasted into a chat starts to read like a document, not instructions (Goldfish #3). */
const val CLAUDE_INSTRUCTIONS_MAX_CHARS = 6_000

/**
 * T582 (FR-L10, A-30): the instructions ship in every APK, so they are generic. Any of these words in the generated
 * text fails the build (case-insensitive): the owner's name, city/time zone and account.
 */
val CLAUDE_INSTRUCTIONS_BANNED = listOf("Tomer", "טומר", "Bangkok", "tomerar")

private const val START = "<!-- compact:start -->"
private const val END = "<!-- compact:end -->"
private const val SHA_CHARS = 8
private val FRONTMATTER = Regex("\\A---\\n.*?\\n---\\n", RegexOption.DOT_MATCHES_ALL)

/**
 * T460a: `skills/kalil-meal/SKILL.md` → the instructions the Snap action copies. The first line is
 * `KALIL-INSTRUCTIONS v<sha8 of SKILL.md>`; then only what lies between `<!-- compact:start -->` and
 * `<!-- compact:end -->` (never the frontmatter), the parts joined by one blank line. Pure and deterministic.
 */
fun generateClaudeInstructions(skillMd: String): String {
    val text = skillMd.replace("\r\n", "\n")
    val body = FRONTMATTER.replace(text, "")
    val parts = mutableListOf<String>()
    var from = body.indexOf(START)
    require(from >= 0) { "SKILL.md has no $START marker" }
    while (from >= 0) {
        val end = body.indexOf(END, from)
        require(end > from) { "SKILL.md: $START without $END" }
        val part = body.substring(from + START.length, end).trim('\n').trimEnd()
        require(!part.contains(START)) { "SKILL.md: $START inside another compact part" }
        parts += part
        from = body.indexOf(START, end)
    }
    val sha = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }.take(SHA_CHARS)
    val out = "$CLAUDE_INSTRUCTIONS_MARKER v$sha\n\n" + parts.joinToString("\n\n") + "\n"
    require(out.length <= CLAUDE_INSTRUCTIONS_MAX_CHARS) {
        "The bundled Claude instructions are ${out.length} characters (limit $CLAUDE_INSTRUCTIONS_MAX_CHARS): " +
            "keep less between the compact markers in SKILL.md"
    }
    CLAUDE_INSTRUCTIONS_BANNED.forEach { word ->
        require(!out.contains(word, ignoreCase = true)) {
            "The bundled Claude instructions contain owner text \"$word\" (FR-L10): keep SKILL.md generic"
        }
    }
    return out
}

/** The Gradle task: SKILL.md in, `kalil-instructions.txt` out (a generated asset, never checked in). */
@CacheableTask
abstract class GenerateClaudeInstructions : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val skillMd: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val out = outputDir.get().asFile
        out.mkdirs()
        out.resolve(CLAUDE_INSTRUCTIONS_ASSET)
            .writeText(generateClaudeInstructions(skillMd.get().asFile.readText()), Charsets.UTF_8)
    }
}
