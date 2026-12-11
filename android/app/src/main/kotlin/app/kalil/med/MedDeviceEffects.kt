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

        /** 016 T732: the one-time level hint (device-local, never backed up). */
        suspend fun levelHintHidden(): Boolean = runCatching { local.levelHintHidden() }.getOrDefault(false)

        suspend fun hideLevelHint() {
            runCatching { local.hideLevelHint() }
        }

        /** 016 T733 (A-2): the area's one-time line (device-local; it names nothing). */
        suspend fun areaNewSeen(): Boolean = runCatching { local.medAreaNewSeen() }.getOrDefault(true)

        suspend fun markAreaNewSeen() {
            runCatching { local.markMedAreaNewSeen() }
        }

        suspend fun clearCareCardShown() {
            runCatching { local.clearCareCardShown() }
        }
    }
