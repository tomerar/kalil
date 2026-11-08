package app.kalil.qa

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/** R12 / F12 B1 (source side): app code logs only through KLog, which redacts secrets. */
class F12SecretsTest {
    @Test
    fun `F12_B1 no raw android Log calls outside KLog`() {
        val offenders = File("src/main/kotlin").walkTopDown().filter {
            it.isFile &&
                it.extension == "kt" &&
                it.name != "KLog.kt"
        }
            .filter { f -> Regex("""\b(android\.util\.)?Log\.[dwiev]\(""").containsMatchIn(f.readText()) }
            .map { it.path }.toList()
        assertWithMessage("use app.kalil.util.KLog (redacts secrets)").that(offenders).isEmpty()
    }
}
