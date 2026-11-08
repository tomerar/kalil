package app.kalil.core.layout

import app.kalil.core.model.MealSlot

/** Life modes (FR-D09). Normal is the default. */
enum class LifeMode { NORMAL, SICK, TRAVEL, BREAK }

/** What Today knows when it lays itself out (computed on resume only — never while visible). */
data class TodayState(
    val minuteOfDay: Int,
    val fastActive: Boolean = false,
    /** A meal window that is open now and has nothing logged yet. */
    val openMealWindow: MealSlot? = null,
    val workoutPlanned: Boolean = false,
    val workoutDone: Boolean = false,
    val microDue: Boolean = false,
    val claudeNote: Boolean = false,
    val allDone: Boolean = false,
    val lifeMode: LifeMode = LifeMode.NORMAL,
    val fontScale: Float = 1f,
)

enum class Hero { RING, FASTING, CALM }

sealed interface Spotlight {
    data object Workout : Spotlight

    data object MicroWorkout : Spotlight

    data object ClaudeNote : Spotlight

    data class MealWindow(val slot: MealSlot) : Spotlight
}

/** Fixed order; SPOTLIGHT is the only slot that comes and goes (US-D3 #1–#2). */
enum class Slot { HEADER, HERO, NEXT_ACTION, ANCHORS, SPOTLIGHT, MEALS }

data class TodayLayout(val hero: Hero, val spotlight: Spotlight?, val slots: List<Slot>, val columns: Int)

/**
 * Today's bento (002 US-D3, FR-D05): one hero (ring, fasting, or a calm status in Sick/Break), at most
 * one spotlight, anchors that never move, one column at font scale ≥ 1.5.
 * Spotlight priority: open meal window (not while fasting) → evening workout → micro-workout → Claude note.
 */
object TodayLayoutPolicy {
    private const val EVENING = 17 * 60
    private const val ONE_COLUMN_FROM = 1.5f

    fun layout(s: TodayState): TodayLayout {
        val calm = !app.kalil.core.lifemode.LifeModeRules.effects(s.lifeMode).showTargets // Sick, Break (FR-D09)
        val hero = when {
            calm -> Hero.CALM
            s.fastActive -> Hero.FASTING
            else -> Hero.RING
        }
        val spotlight = if (calm || s.allDone) null else spotlight(s)
        val slots = listOfNotNull(
            Slot.HEADER,
            Slot.HERO,
            Slot.NEXT_ACTION,
            Slot.ANCHORS,
            Slot.SPOTLIGHT.takeIf { spotlight != null },
            Slot.MEALS,
        )
        return TodayLayout(hero, spotlight, slots, if (s.fontScale >= ONE_COLUMN_FROM) 1 else 2)
    }

    private fun spotlight(s: TodayState): Spotlight? {
        val travel = s.lifeMode == LifeMode.TRAVEL // gentler: no meal-window nags, workouts optional
        val workoutOpen = s.workoutPlanned && !s.workoutDone
        return when {
            !travel && !s.fastActive && s.openMealWindow != null -> Spotlight.MealWindow(s.openMealWindow)
            !travel && workoutOpen && s.minuteOfDay >= EVENING -> Spotlight.Workout
            !travel && s.microDue -> Spotlight.MicroWorkout
            s.claudeNote -> Spotlight.ClaudeNote
            else -> null
        }
    }
}
