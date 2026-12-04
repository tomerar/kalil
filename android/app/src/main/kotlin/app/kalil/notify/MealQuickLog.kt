package app.kalil.notify

import app.kalil.core.food.CopyPlan
import app.kalil.core.model.AiStatus
import app.kalil.core.model.MealSlot
import app.kalil.core.reminders.SmartReminders
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * T418 (US-L9, DR-B10): yesterday's [slot] entries that count and have no live copy today yet — what "כמו אתמול"
 * copies (the same rule as Today's chip, T406).
 */
suspend fun yesterdayMealIds(db: KalilDatabase, clock: DayClock, slot: MealSlot): List<String> {
    val today = clock.today()
    val yesterday = LocalDate.parse(today).minusDays(1).toString()
    val all = db.foodEntryDao().liveOnDays(listOf(yesterday, today)) // CR-15: two days, not every row
    val copied = all.filter { it.logicalDay == today }.mapNotNull { it.copiedFromId }.toSet()
    return all.filter {
        it.logicalDay == yesterday &&
            it.mealSlot == slot &&
            it.id !in copied &&
            // 008 FR-E34 (A-12): an estimate-only meal offers no „כמו אתמול“.
            it.source != app.kalil.core.model.FoodSource.ESTIMATE &&
            (it.aiStatus == AiStatus.NONE || it.aiStatus == AiStatus.CONFIRMED)
    }.sortedBy { it.loggedAt }.map { it.id }
}

/** DR-B10: the favorite he logs most in [slot] over the last 14 days (else his first favorite); null = none. */
suspend fun favoriteFor(db: KalilDatabase, clock: DayClock, slot: MealSlot): app.kalil.data.entity.LibraryFoodEntity? {
    val favorites = db.libraryFoodDao().observeFavorites().first()
    if (favorites.isEmpty()) return null
    val since = clock.nowMillis() - USED_DAYS * DAY_MS
    // CR-15: the last 14 days only, from day-bounded queries.
    val slots = db.foodEntryDao().liveLoggedSince(since).associate { it.id to it.mealSlot }
    val used = db.foodItemDao().libraryItemsSince(since)
        .mapNotNull { item -> slots[item.entryId]?.let { slot -> item.libraryFoodId?.let { slot to it } } }
    val id = SmartReminders.favoriteFor(slot, favorites.map { it.id }, used)
    return favorites.firstOrNull { it.id == id }
}

private const val USED_DAYS = 14L
private const val DAY_MS = 24L * 60 * 60_000

/**
 * T418 meal reminder actions that log without opening the app (US-L9, DR-B10, B7): "כמו אתמול" and "Log favorite".
 * Each is idempotent per notification firing — the row ids come from the action id, so a double tap or a redelivered
 * broadcast logs once — and returns the row ids its "נשמר · בטל" Undo needs (nothing in memory).
 */
@Singleton
class MealQuickLog
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        private val food: FoodRepository,
        private val library: LibraryRepository,
    ) {
        /** Yesterday's [slot] copied into today's [slot] (CopyPlan, as the chip); empty = nothing new (repeat tap). */
        suspend fun sameAsYesterday(slot: MealSlot, actionId: String): List<String> {
            val ids = yesterdayMealIds(db, clock, slot).ifEmpty { return emptyList() }
            val today = LocalDate.parse(clock.today())
            return food.copyOnce(actionId, ids, CopyPlan.Target(today, slot))?.newIds.orEmpty()
        }

        /** [foodId] at its usual amount into [slot], now; empty = already logged by this firing (or gone). */
        suspend fun logFavorite(foodId: String, slot: MealSlot, actionId: String): List<String> {
            val id = java.util.UUID.nameUUIDFromBytes("favorite-action:$actionId".toByteArray()).toString()
            val out = library.quickLog(foodId, slot, entryId = id)
            return if (out is LogOutcome.Logged) listOf(id) else emptyList()
        }

        /**
         * B7: the Undo of exactly those rows — idempotent (a second tap changes nothing). 011 review R6: [group] (the
         * change that logged them) is reverted, never a later edit; an answer posted before 1.9 has none and takes
         * the old inverse.
         */
        suspend fun undo(ids: List<String>, group: String? = null) {
            food.changes.undoNotification(group) { food.undo(UndoEvent.Copied(ids)) }
        }
    }
