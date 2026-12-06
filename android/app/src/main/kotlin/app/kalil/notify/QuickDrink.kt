package app.kalil.notify

import android.content.Context
import app.kalil.core.food.Cup
import app.kalil.core.food.DrinkCups
import app.kalil.core.food.DrinkLogRef
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** T414e: his two most-used shown cups (the last 14 days of drinks; his cups, or the defaults). */
suspend fun usualCups(db: KalilDatabase, cups: List<Cup>?, nowMillis: Long): List<Cup> {
    val since = nowMillis - DrinkCups.USUAL_DAYS * DAY_MS
    val recent = db.waterEntryDao().liveSince(since).map { DrinkLogRef(it.drink, it.ml, it.loggedAt) }
    return DrinkCups.usual(cups, recent)
}

private const val DAY_MS = 24L * 60 * 60_000

/** "+250 ml" for water; "Coffee +200 ml" for any other drink (his own cup name first). */
fun cupLabel(context: Context, cup: Cup): String = if (cup.drink == app.kalil.core.food.DrinkCatalog.WATER &&
    cup.name.isBlank()
) {
    context.getString(app.kalil.R.string.reminder_add_ml, app.kalil.widget.num(cup.ml))
} else {
    val name = cup.name.ifBlank { context.getString(app.kalil.ui.today.drinkNameRes(cup.drink)) }
    context.getString(app.kalil.R.string.reminder_add_cup, app.kalil.widget.num(cup.ml), name)
}

/**
 * T414e (US-L7): one cup from outside the app — the notification, the widget, the quick-settings tile. It goes through
 * [FoodRepository.logDrink] (a caloric drink logs its calories too, G13); with an action id (one per notification
 * firing, NEW-13) a repeated tap or a redelivered broadcast logs nothing. The confirmation "נשמר · בטל" carries the
 * row id, so its Undo needs nothing in memory (B7).
 */
@Singleton
class QuickDrink
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val settings: SettingsStore,
        private val clock: DayClock,
    ) {
        suspend fun usual(): List<Cup> = usualCups(db, settings.cups(), clock.nowMillis())

        /**
         * Logs [drink] [ml] once per [actionId] (null = a new drink); returns its row id, null = already saved.
         * CR3-01: with [sameWithinMs] a cup like it logged that recently (a double tap that reached a re-posted
         * notification) is not logged again.
         */
        suspend fun log(drink: String, ml: Int, actionId: String?, sameWithinMs: Long = 0): String? {
            val id = actionId?.let { idFor(it) } ?: DayClock.newId()
            if (sameWithinMs > 0 && justLogged(drink, ml, sameWithinMs)) return null
            val name = context.getString(app.kalil.ui.today.drinkNameRes(drink))
            val out = food.logDrink(DrinkRequest(drink, ml, name, id, catalog = settings.drinkCatalog()))
            return id.takeIf { out is DrinkOutcome.Logged }
        }

        private suspend fun justLogged(drink: String, ml: Int, windowMs: Long): Boolean {
            val now = clock.nowMillis()
            return db.waterEntryDao().liveSince(now - windowMs)
                .any { it.drink == drink && it.ml == ml && it.loggedAt <= now }
        }

        /**
         * B7: the Undo of exactly that drink and its linked food — idempotent (a second tap changes nothing). 011
         * review R6: [group] (the change the answer made) is reverted, never a later edit; an answer posted before
         * 1.9 carries none and takes the old inverse.
         */
        suspend fun undo(id: String, group: String? = null) {
            food.changes.undoNotification(group) { food.deleteDrink(id) }
        }

        companion object {
            /**
             * NEW-13: the row id of a firing's drink — one row per firing, so a double tap or a broadcast delivered
             * again adds nothing (`FoodRepository.logDrink` writes an id once).
             */
            fun idFor(actionId: String): String =
                java.util.UUID.nameUUIDFromBytes("water-action:$actionId".toByteArray()).toString()
        }
    }
