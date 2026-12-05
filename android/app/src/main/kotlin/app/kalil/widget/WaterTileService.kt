package app.kalil.widget

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.kalil.R
import app.kalil.notify.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Quick-settings tile "+250 ml" (T101, ux-flows §11): logs water without opening the app. */
class WaterTileService : TileService() {
    /** 011 A-5: a cup from the tile is journaled with its source (FR-H47). */
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate +
            app.kalil.data.journal.ChangeSource(app.kalil.core.journal.Source.WIDGET),
    )

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            // The system may unbind the tile right after the tap: the write must still finish (review L8).
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                // T414e: his usual cup, logged like any drink, then "✓ saved" with Undo (B7).
                val graph = applicationContext.widgetEntryPoint()
                val cup = graph.quickDrink().usual().firstOrNull()
                val drink = cup?.drink ?: app.kalil.core.food.DrinkCatalog.WATER
                val ml = cup?.ml ?: ReminderScheduler.SMALL_ML
                graph.quickDrink().log(drink, ml, null)?.let { graph.scheduler().answerWater(ml, it, drink) }
            }
            refresh()
            runCatching { Widgets.updateAll(applicationContext) }
        }
    }

    private fun refresh() = scope.launch {
        val s = applicationContext.widgetEntryPoint().widgetData().snapshot()
        qsTile?.apply {
            label = s.cups.firstOrNull()?.let { cupLabel(applicationContext, it) }
                ?: getString(R.string.widget_add_water, num(ReminderScheduler.SMALL_ML))
            subtitle = getString(R.string.widget_water, num(s.waterMl), num(s.waterGoalMl))
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
