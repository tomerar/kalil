package app.kalil.release

import com.google.common.truth.Truth.assertThat
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * F1-30 (H6-2, D-92): the public app is built, signed and published only by Actions › release. The old local path,
 * `scripts/publish_release.py` (D-50: a beta as **Latest**), refuses to run — whatever the arguments, it calls no API.
 */
class F130PublishScriptRetiredTest {
    private val script = listOf(File("../scripts/publish_release.py"), File("scripts/publish_release.py"))
        .first { it.exists() }

    // A host prerequisite: on Windows `python3` is often the Store stub (exit 9009) while `py -3` is the real one.
    private val python: List<String>? = listOf(listOf("python3"), listOf("python"), listOf("py", "-3")).firstOrNull {
        runCatching {
            val p = ProcessBuilder(it + "--version").redirectErrorStream(true).start()
            p.inputStream.readBytes()
            p.waitFor(30, TimeUnit.SECONDS) && p.exitValue() == 0
        }.getOrDefault(false)
    }

    private fun run(vararg args: String): Pair<Int, String> {
        assumeTrue("no Python 3 on this host", python != null)
        val p = ProcessBuilder(python!! + script.path + args)
            .redirectErrorStream(true)
            .apply {
                // Nothing may reach the network: a call would fail fast here instead of publishing.
                environment()["HTTPS_PROXY"] = "http://127.0.0.1:9"
                environment()["https_proxy"] = "http://127.0.0.1:9"
                environment().remove("GITHUB_TOKEN")
            }
            .start()
        val out = p.inputStream.bufferedReader().readText()
        check(p.waitFor(60, TimeUnit.SECONDS)) { "the script hung" }
        return p.exitValue() to out
    }

    @Test
    fun `F130 publish_release refuses - a dry run and a full publish both stop with D-92, no API call`() {
        for (args in listOf(arrayOf("--dry-run"), arrayOf("--version", "1.9.1", "--run", "115", "--sha", "abc"))) {
            val (code, out) = run(*args)
            assertThat(code).isEqualTo(RETIRED)
            assertThat(out).contains("D-92")
            assertThat(out).doesNotContain("API:")
        }
    }

    private companion object {
        const val RETIRED = 3
    }
}
