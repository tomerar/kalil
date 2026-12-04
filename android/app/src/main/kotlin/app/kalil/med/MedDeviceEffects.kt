package app.kalil.med

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import app.kalil.data.local.DeviceLocalStore
import app.kalil.notify.MedAlarmPlanner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The phone-only side of the medication screen's writes: per-install flags and posted notifications. */
class MedDeviceEffects
    @Inject
    constructor(
        private val local: DeviceLocalStore,
        @ApplicationContext private val context: Context,
    ) {
        /** A task answered in the app: its „later“ is forgotten, and when done its notification goes (010 FR-L45). */
        suspend fun taskAnswered(id: String, done: Boolean) {
            local.snoozeMedTask(id, null)
            if (done) {
                runCatching {
                    NotificationManagerCompat.from(context).cancel(MedAlarmPlanner.taskTag(id), MedAlarmPlanner.TASK_ID)
                }
            }
        }

        suspend fun clearCareCardShown() {
            runCatching { local.clearCareCardShown() }
        }
    }
