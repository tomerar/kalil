package app.kalil.widget

import android.content.Context
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.day.skippedWithout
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

    fun settings(): app.kalil.data.settings.SettingsStore

    /** T414e: a cup from the widget or the tile, with the "נשמר · בטל" confirmation. */
    fun quickDrink(): app.kalil.notify.QuickDrink

    fun scheduler(): app.kalil.notify.ReminderScheduler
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
    /** 002 T225: the next action (Text widget) and today's checklist (Checklist widget). */
    val nextAction: app.kalil.core.today.NextAction = app.kalil.core.today.NextAction.None,
    val loggedSlots: Set<app.kalil.core.model.MealSlot> = emptySet(),
    val weighedToday: Boolean = false,
    /** Sick/Break (FR-D09): no kcal numbers on the home screen either — a calm line instead. */
    val showTargets: Boolean = true,
    /** T414e: his two usual cups (the widget's one-tap buttons). */
    val cups: List<app.kalil.core.food.Cup> = app.kalil.core.food.DrinkCups.usual(null, emptyList()),
)

@Singleton
class WidgetData
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val water: WaterRepository,
        private val clock: DayClock,
        /** T414e: his cups; none = the default cups (built by hand in a test). */
        private val settings: app.kalil.data.settings.SettingsStore? = null,
    ) {
        suspend fun snapshot(): WidgetSnapshot {
            val day = clock.stamp().logicalDay
            val profile = db.profileDao().get() ?: return WidgetSnapshot(0, 0, 0, 0, hasProfile = false)
            val weight = db.weightEntryDao().all().filter {
                it.deletedAt == null && it.logicalDay <= day
            }.maxByOrNull { it.logicalDay }?.kg
            val target = CurrentTarget.kcal(profile, weight, day, db.targetHistoryDao().all())
            val entries = food.observeDay(day).first()
            val eaten = entries.filter { it.counts }.sumOf { it.kcal }.roundToInt()
            val stamp = clock.stamp()
            val minute = app.kalil.core.logicalday.LogicalDay.minuteOfDay(stamp.epochMillis, stamp.tzOffsetMin)
            val windows = db.mealWindowDao().all().filter { it.deletedAt == null }
                .map { app.kalil.core.habits.WindowSpec(it.mealSlot, it.startMin, it.endMin) }
            // 008 A-4: a skipped meal is ticked like a logged one; T555 R2: so is a photo snapped for later.
            val logged = entries.filter {
                it.counts || app.kalil.core.day.DayState.waitingPhoto(it.entry.aiStatus, it.entry.photoPath != null)
            }.map { it.entry.mealSlot }.toSet() +
                db.dayStatusDao().byDay(day).skippedWithout(entries.map { it.entry.mealSlot }.toSet())
            val life = app.kalil.lifemode.LifeModeRepository(db, clock).effects()
            return WidgetSnapshot(
                kcalLeft = (target - eaten).coerceAtLeast(0),
                overKcal = (eaten - target).coerceAtLeast(0),
                waterMl = water.observeTotal(day).first(),
                waterGoalMl = profile.waterGoalMl,
                hasProfile = true,
                nextAction = app.kalil.core.today.TodayRules.nextAction(
                    windows,
                    logged,
                    minute,
                    entries.isNotEmpty(),
                    mealNudges = life.mealNudges,
                ),
                loggedSlots = logged,
                weighedToday = db.weightEntryDao().all().any { it.deletedAt == null && it.logicalDay == day },
                showTargets = life.showTargets,
                cups = app.kalil.notify.usualCups(db, settings?.cups(), clock.nowMillis()),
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
            val TABLES = arrayOf(
                "food_entry",
                "food_item",
                "water_entry",
                "weight_entry",
                "profile",
                "target_history",
                "meal_window",
                "life_mode",
                "day_status", // 008 A-4: a skip ticks the checklist
            )
            const val DEBOUNCE_MILLIS = 1_000L
        }
    }
