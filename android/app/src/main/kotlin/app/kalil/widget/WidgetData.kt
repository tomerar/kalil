package app.kalil.widget

import android.content.Context
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.domain.CurrentTarget
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** Glance widgets and the tile run outside Compose/Hilt screens: they reach the graph here. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun widgetData(): WidgetData

    fun water(): WaterRepository
}

fun Context.widgetEntryPoint(): WidgetEntryPoint = EntryPointAccessors.fromApplication(
    applicationContext,
    WidgetEntryPoint::class.java,
)

/** What the widgets show — the same numbers as Today (CurrentTarget, counted entries only). */
data class WidgetSnapshot(
    val kcalLeft: Int,
    val overKcal: Int,
    val waterMl: Int,
    val waterGoalMl: Int,
    val hasProfile: Boolean,
)

@Singleton
class WidgetData
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val water: WaterRepository,
        private val clock: DayClock,
    ) {
        suspend fun snapshot(): WidgetSnapshot {
            val day = clock.stamp().logicalDay
            val profile = db.profileDao().get() ?: return WidgetSnapshot(0, 0, 0, 0, hasProfile = false)
            val weight = db.weightEntryDao().all().filter {
                it.deletedAt == null && it.logicalDay <= day
            }.maxByOrNull { it.logicalDay }?.kg
            val target = CurrentTarget.kcal(profile, weight, day, db.targetHistoryDao().all())
            val eaten = food.observeDay(day).first().filter { it.counts }.sumOf { it.kcal }.roundToInt()
            return WidgetSnapshot(
                kcalLeft = (target - eaten).coerceAtLeast(0),
                overKcal = (eaten - target).coerceAtLeast(0),
                waterMl = water.observeTotal(day).first(),
                waterGoalMl = profile.waterGoalMl,
                hasProfile = true,
            )
        }

        /** Live snapshot for a running Glance session: re-read on every food/water/profile change. */
        fun observe(): kotlinx.coroutines.flow.Flow<WidgetSnapshot> =
            db.invalidationTracker.createFlow(*TABLES).map { snapshot() }

        /** Refresh widgets shortly after food/water/profile changes (no polling). */
        @OptIn(FlowPreview::class)
        fun start(context: Context, scope: CoroutineScope) {
            scope.launch {
                db.invalidationTracker.createFlow(*TABLES).debounce(DEBOUNCE_MILLIS).collect {
                    runCatching { Widgets.updateAll(context) }
                }
            }
        }

        private companion object {
            val TABLES = arrayOf("food_entry", "food_item", "water_entry", "weight_entry", "profile", "target_history")
            const val DEBOUNCE_MILLIS = 1_000L
        }
    }
