package app.kalil.core.med

import java.time.Instant
import java.time.ZoneId

/** 016 FR-MA02: the More tile's short line — a day word and a time, or a mark; never a name or a dose. */
enum class MedTileKind {
    /** „היום · {time}“. */
    TODAY,

    /** „מחר · {time}“ (A-21 `medx_tile_eve`). */
    TOMORROW,

    /** „{day} · {time}“. */
    ON_DAY,

    /** „נלקח ✓“ (TAKEN and EARLY, A-21). */
    TAKEN,

    /** „עוד לא סומן“. */
    LATE,

    /** „לא נלקח השבוע“ (weekly). */
    SKIPPED_WEEK,

    /** „היום לא נלקח“ (daily, A-21 `medx_tile_daily_skipped`). */
    SKIPPED_TODAY,
}

/** [at] = the due's instant for the day words and LATE, the time he took it for TAKEN. */
data class MedTileLine(val kind: MedTileKind, val at: Long? = null)

/**
 * 016 T730a (FR-MA02, FR-MA20, FR-MA23, FR-MA30, A-21): the More tile from the hero state. The day words compare
 * calendar dates, so a 01:30 dose still in EVE after midnight says „היום“ (A-24).
 */
object MedTile {
    private const val WEEK = 7

    fun line(state: HeroState, schedule: MedSchedule, now: Long, zone: ZoneId): MedTileLine? {
        val dose = state.dose ?: return null
        return when (state.kind) {
            HeroKind.NONE -> null
            HeroKind.LATE -> MedTileLine(MedTileKind.LATE, dose.at)
            HeroKind.TAKEN, HeroKind.EARLY -> MedTileLine(MedTileKind.TAKEN, state.mark?.takenAt)
            HeroKind.SKIPPED -> MedTileLine(
                if (schedule == MedSchedule.DAILY) MedTileKind.SKIPPED_TODAY else MedTileKind.SKIPPED_WEEK,
            )
            HeroKind.DUE, HeroKind.EVE, HeroKind.BETWEEN -> {
                val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                val on = Instant.ofEpochMilli(dose.at).atZone(zone).toLocalDate()
                val kind = when (on) {
                    today -> MedTileKind.TODAY
                    today.plusDays(1) -> MedTileKind.TOMORROW
                    else -> MedTileKind.ON_DAY
                }
                MedTileLine(kind, dose.at)
            }
        }
    }

    /** FR-MA20 / FR-MA23: DUE and LATE fill the ring, SKIPPED and no mark yet leave it empty, else day k of 7. */
    fun ringFill(state: HeroState): Int = when (state.kind) {
        HeroKind.DUE, HeroKind.LATE -> WEEK
        HeroKind.SKIPPED, HeroKind.NONE -> 0
        else -> (state.day ?: 0).coerceIn(0, WEEK)
    }

    /** Assumed #5: the small ring only for a weekly hero; a daily one has its dots in the area. */
    fun ringed(schedule: MedSchedule): Boolean = schedule == MedSchedule.WEEKLY
}
