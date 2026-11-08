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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            applicationContext.widgetEntryPoint().water().add(ReminderScheduler.SMALL_ML)
            refresh()
            runCatching { Widgets.updateAll(applicationContext) }
        }
    }

    private fun refresh() = scope.launch {
        val s = applicationContext.widgetEntryPoint().widgetData().snapshot()
        qsTile?.apply {
            label = getString(R.string.widget_add_water, ReminderScheduler.SMALL_ML)
            subtitle = getString(R.string.widget_water, s.waterMl, s.waterGoalMl)
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
