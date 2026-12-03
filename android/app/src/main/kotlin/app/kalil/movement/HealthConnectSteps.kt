package app.kalil.movement

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.kalil.core.habits.WalkMinutes
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Steps from Health Connect (T086, FR-052): today's and yesterday's totals per logical day
 * (04:00–04:00), cached in step_day so Today, Progress and backups have them. Optional — without
 * permission the steps tile shows how to turn it on. 009 FR-RX40: also the brisk minutes per day (minute buckets).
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
                    val (start, end) = WalkMinutes.dayRange(day, clock.zone())
                    val range = TimeRangeFilter.between(start, end)
                    val total = client().aggregate(
                        AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), range),
                    )[StepsRecord.COUNT_TOTAL]?.toInt() ?: 0
                    movement.saveSteps(day.toString(), total, minuteBuckets(range))
                    result = total
                }
                result
            }.onFailure { app.kalil.util.KLog.w(TAG, "Health Connect steps failed", it) }.getOrNull()
        }

        /**
         * 009 FR-RX40: the day's steps per minute (≤ 1,500 buckets; a minute without steps is simply absent). A failure
         * reads as null, so the day keeps the minutes it had and the steps still save.
         */
        private suspend fun minuteBuckets(range: TimeRangeFilter): List<Long>? = runCatching {
            client().aggregateGroupByDuration(
                AggregateGroupByDurationRequest(setOf(StepsRecord.COUNT_TOTAL), range, Duration.ofMinutes(1)),
            ).map { it.result[StepsRecord.COUNT_TOTAL] ?: 0L }
        }.onFailure { app.kalil.util.KLog.w(TAG, "Health Connect minutes failed", it) }.getOrNull()

        private companion object {
            const val TAG = "KalilHealth"
        }
    }
