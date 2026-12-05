package app.kalil.habits

import app.kalil.core.layout.LifeMode
import app.kalil.core.lifemode.LifeModeRules
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import app.kalil.core.reminders.MealSample
import app.kalil.core.reminders.MealTimeLearner
import app.kalil.core.reminders.MealWindow
import app.kalil.core.reminders.MoveSuggestion
import app.kalil.core.reminders.SmartReminders
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.lifemode.LifeModeRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * T418 "להזיז?" (US-L9, G14, FR-L12): his real meal times ([MealTimeLearner], median of 14 days) against the meal
 * windows. Yes moves the window — and with it the meal reminder, which follows the windows (the coordinator re-arms
 * on the meal_window change). No is remembered per meal for 14 days ([SettingsStore.mealMoveDeclines]).
 */
@Singleton
class MealMoves
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        private val settings: SettingsStore,
        private val habits: HabitsRepository,
    ) {
        /** The one meal to ask about now (the earliest window first), or null. */
        suspend fun suggestion(): MoveSuggestion? {
            val now = clock.nowMillis()
            val since = now - (MealTimeLearner.LOOKBACK_DAYS + 1) * DAY_MS
            val periods = LifeModeRepository(db, clock).periods()
            val dayStart = clock.dayStartHour()
            val samples = db.foodEntryDao().all().filter { it.loggedAt >= since }.map { e ->
                val day = LogicalDay.of(e.loggedAt, e.tzOffsetMin, dayStart)
                MealSample(
                    slot = e.mealSlot,
                    loggedAt = e.loggedAt,
                    offsetMinutes = e.tzOffsetMin,
                    createdAt = e.createdAt,
                    copiedFromId = e.copiedFromId,
                    deleted = e.deletedAt != null,
                    normalMode = LifeModeRules.modeOn(day, periods) == LifeMode.NORMAL,
                    offSchedule = e.offSchedule, // CR-08: a late lunch still teaches lunch
                )
            }
            val windows = windows().map { MealWindow(it.mealSlot, it.startMin, it.endMin) }
            val declined = settings.mealMoveDeclines.first()
            // CR-16: the learner counts days with his day start, as the life-mode check above does.
            return SmartReminders.firstSuggestion(
                MealTimeLearner.suggestions(samples, windows, now, declined, dayStart),
            )
        }

        /** Yes: the meal's window starts at his usual time (same length); its reminder follows. */
        suspend fun accept(s: MoveSuggestion) {
            val w = windows().firstOrNull { it.mealSlot == s.slot } ?: return
            habits.moveWindow(w.copy(startMin = s.suggested.startMin, endMin = s.suggested.endMin))
        }

        /** No: not asked about this meal again for 14 days. */
        suspend fun decline(slot: MealSlot) = settings.declineMealMove(slot, clock.nowMillis())

        private suspend fun windows() = db.mealWindowDao().all().filter { it.deletedAt == null }

        private companion object {
            const val DAY_MS = 24L * 60 * 60_000
        }
    }
