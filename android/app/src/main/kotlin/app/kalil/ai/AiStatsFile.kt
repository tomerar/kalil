package app.kalil.ai

import android.content.Context
import app.kalil.core.ai.AiStats
import java.io.File

/** R03: the 7-day AI success/failure counts, on this phone only (not backed up — just a health signal). */
object AiStatsFile {
    private const val NAME = "ai-stats.txt"

    private fun file(context: Context) = File(context.noBackupFilesDir, NAME)

    @Synchronized
    fun record(context: Context, day: String, ok: Boolean) {
        runCatching {
            val f = file(context)
            val lines = if (f.exists()) f.readLines() else emptyList()
            f.writeText(AiStats.record(lines, day, ok).joinToString("\n"))
        }
    }

    fun week(context: Context, today: String): AiStats.Week =
        runCatching { AiStats.week(file(context).takeIf { it.exists() }?.readLines().orEmpty(), today) }
            .getOrDefault(AiStats.Week(0, 0))
}
