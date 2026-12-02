package app.kalil.core.day

import app.kalil.core.layout.LifeMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The kind lines of FR-E71: A missed, B back, C one day doesn't change the trend (A-13). */
enum class Lapse { MISSED, BACK, CALM }

/** Yesterday as the lapse line sees it: logged (FR-E60), counted kcal, its target, state, pending photos, life mode. */
data class LapseDay(
    val logged: Boolean,
    val kcal: Int,
    val targetKcal: Int,
    val state: DayStateKind?,
    val pendingPhotos: Int,
    val mode: LifeMode,
)

/**
 * 008 FR-E70 (A-13): at most one kind line on today's Today in the morning. [missedDays] = unlogged, unpaused days in a
 * row ending yesterday; [lastCalm] = the day line C was last shown (device-only). The caller checks the morning.
 */
object LapseLine {
    private const val PERCENT = 100
    private const val BIG_PERCENT = 125
    private const val CALM_EVERY_DAYS = 7L
    private const val BACK_AFTER = 2

    fun of(yesterday: LapseDay, missedDays: Int, todayLogged: Boolean, lastCalm: LocalDate?, today: LocalDate): Lapse? {
        val paused = yesterday.mode == LifeMode.SICK || yesterday.mode == LifeMode.BREAK
        return when {
            todayLogged && missedDays >= BACK_AFTER -> Lapse.BACK
            // A-12: line A once — the first missed morning; from the second the life-mode card speaks (FR-E52).
            !yesterday.logged -> Lapse.MISSED.takeIf { !paused && missedDays <= 1 }
            calm(yesterday) && calmAllowed(lastCalm, today) -> Lapse.CALM
            else -> null
        }
    }

    private fun calm(y: LapseDay) = y.mode == LifeMode.NORMAL &&
        y.targetKcal > 0 &&
        y.kcal * PERCENT >= y.targetKcal * BIG_PERCENT &&
        y.state != DayStateKind.PARTIAL &&
        y.pendingPhotos == 0

    /** A-13: at most once per 7 days, never two days running (today's own showing stays for the morning). */
    private fun calmAllowed(last: LocalDate?, today: LocalDate) =
        last == null || last == today || ChronoUnit.DAYS.between(last, today) >= CALM_EVERY_DAYS
}
