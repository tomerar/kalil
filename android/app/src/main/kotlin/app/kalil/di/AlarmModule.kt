package app.kalil.di

import app.kalil.data.settings.IntensitySource
import app.kalil.data.settings.SettingsStore
import app.kalil.habits.CravingTimer
import app.kalil.habits.FastingAlarms
import app.kalil.movement.MovementAlarms
import app.kalil.notify.AlarmPlanner
import app.kalil.notify.ClaudeNotifier
import app.kalil.notify.CloseDayPlanner
import app.kalil.notify.ReminderScheduler
import app.kalil.widget.WidgetEdgeAlarm
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** T446b: every planner the AlarmCoordinator asks (it reads them through a Provider, so the graph has no cycle). */
@Module
@InstallIn(SingletonComponent::class)
abstract class AlarmModule {
    @Binds @IntoSet
    abstract fun reminders(planner: ReminderScheduler): AlarmPlanner

    @Binds @IntoSet
    abstract fun fasting(planner: FastingAlarms): AlarmPlanner

    @Binds @IntoSet
    abstract fun movement(planner: MovementAlarms): AlarmPlanner

    @Binds @IntoSet
    abstract fun claude(planner: ClaudeNotifier): AlarmPlanner

    @Binds @IntoSet
    abstract fun craving(planner: CravingTimer): AlarmPlanner

    @Binds @IntoSet
    abstract fun closeDay(planner: CloseDayPlanner): AlarmPlanner

    @Binds @IntoSet
    abstract fun medication(planner: app.kalil.notify.MedAlarmPlanner): AlarmPlanner

    @Binds @IntoSet
    abstract fun widgets(planner: WidgetEdgeAlarm): AlarmPlanner

    companion object {
        /** DR-02: the planners read the intensity from the settings DataStore. */
        @Provides
        fun intensity(settings: SettingsStore): IntensitySource = settings
    }
}
