package app.kalil.widget

import android.content.Context
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.WidgetEdges
import app.kalil.core.reminders.MealWindow
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmPlanner
import app.kalil.notify.FireContext
import app.kalil.notify.PlanContext
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SM-T-14 (T447c): widgets also refresh when their content changes with no data change — at the logical day start
 * (no "yesterday" after 04:00 until the 30-minute update) and at meal-window edges (the next action moves).
 */
@Singleton
class WidgetEdgeAlarm(
    private val context: Context,
    private val db: KalilDatabase,
    private val clock: DayClock,
    coordinator: AlarmCoordinator = AlarmCoordinator.local(context, db, clock),
    /** Tests count refreshes; the app updates every Glance widget. */
    private val refresh: suspend (Context) -> Unit = { Widgets.updateAll(it) },
) : AlarmPlanner {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        db: KalilDatabase,
        clock: DayClock,
        coordinator: AlarmCoordinator,
    ) : this(context, db, clock, coordinator, { Widgets.updateAll(it) })

    init {
        coordinator.attach(this)
    }

    override val channels = setOf(AlarmChannel.WIDGET_EDGE)

    override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
        val windows = db.mealWindowDao().all().filter { it.deletedAt == null }
            .map { MealWindow(it.mealSlot, it.startMin, it.endMin) }
        val next = WidgetEdges.next(ctx.now, ctx.zone, clock.dayStartHour(), windows)
        return listOf(ChannelInput(AlarmChannel.WIDGET_EDGE, Due.At(next)))
    }

    override suspend fun fire(channel: AlarmChannel, ctx: FireContext) {
        runCatching { refresh(context) }.onFailure { app.kalil.util.KLog.w("KalilWidgets", "edge refresh failed", it) }
    }
}
