package app.kalil.movement

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.kalil.core.habits.FastingPlan
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Steps from Health Connect (T086, FR-052): today's and yesterday's totals per logical day
 * (04:00–04:00), cached in step_day so Today, Progress and backups have them. Optional — without
 * permission the steps tile shows how to turn it on.
 */
@Singleton
class HealthConnectSteps
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val movement: MovementRepository,
        private val settings: SettingsStore,
        private val clock: DayClock,
    ) {
        val permissions = setOf(HealthPermission.getReadPermission(StepsRecord::class))

        fun available(): Boolean = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

        private fun client() = HealthConnectClient.getOrCreate(context)

        suspend fun granted(): Boolean = available() &&
            client().permissionController.getGrantedPermissions().containsAll(permissions)

        /** Reads today and yesterday when the owner turned it on; returns today's steps or null. */
        suspend fun refresh(): Int? {
            if (!settings.current().healthConnectSteps || !granted()) return null
            return runCatching {
                val today = LocalDate.parse(clock.stamp().logicalDay)
                var result: Int? = null
                for (day in listOf(today.minusDays(1), today)) {
                    val start = day.atTime(DAY_START).atZone(clock.zone()).toInstant()
                    val end = day.plusDays(1).atTime(DAY_START).atZone(clock.zone()).toInstant()
                    val total = client().aggregate(
                        AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(start, end)),
                    )[StepsRecord.COUNT_TOTAL]?.toInt() ?: 0
                    movement.saveSteps(day.toString(), total)
                    result = total
                }
                result
            }.onFailure { Log.w(TAG, "Health Connect steps failed", it) }.getOrNull()
        }

        private companion object {
            const val TAG = "KalilHealth"
            val DAY_START: LocalTime = LocalTime.of(FastingPlan.DEFAULT_DAY_START / 60, 0)
        }
    }
