package app.kalil.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 012 A-30: the small seam over Health Connect for the watch readers (workouts, sleep), faked in tests.
 * Plain values only, so a test never builds a Health Connect record. `HealthConnectWeights` is not behind it (SC-W2).
 */
interface HealthReader {
    /** `HealthConnectClient.getSdkStatus`. */
    fun sdkStatus(): Int

    /** The Health Connect permissions Kalil holds now (empty when Health Connect is not available). */
    suspend fun grantedPermissions(): Set<String>

    /** A-12: whether this Health Connect can read in the background (the permission is optional either way). */
    fun backgroundReadSupported(): Boolean

    /** Exercise sessions that overlap [from]…[to]. */
    suspend fun exerciseSessions(from: Instant, to: Instant): List<ExerciseRead>

    /** The total distance in metres recorded inside [from]…[to], or null when none. */
    suspend fun distanceMeters(from: Instant, to: Instant): Double?

    /**
     * 012 FR-W31 (T627): sleep sessions that overlap [from]…[to], each with its stages (empty when the source writes
     * none). Plain values only; [HealthConnectSleep] keeps the result in memory and never stores or logs it (FR-W33).
     */
    suspend fun sleepSessions(from: Instant, to: Instant): List<SleepRead>

    /** One sleep session as read: [stages] = (startMs, endMs, `SleepSessionRecord.STAGE_TYPE_*`). */
    data class SleepRead(val startMs: Long, val endMs: Long, val stages: List<SleepStage> = emptyList())

    data class SleepStage(val startMs: Long, val endMs: Long, val type: Int)

    /** One exercise session as read: [pausedMs] = its pause and rest segments together (FR-W05). */
    data class ExerciseRead(
        val id: String,
        val start: Instant,
        val end: Instant,
        val exerciseType: Int,
        val pausedMs: Long,
        val title: String?,
    )
}

/** T634 PT-1: Health Connect is installed and ready (a status that fails to read counts as not available). */
fun HealthReader.available(): Boolean = sdkStatusOrNone() == HealthConnectClient.SDK_AVAILABLE

/** Installed but too old (003 U-O-19: an update link, not a dead switch). */
fun HealthReader.needsUpdate(): Boolean =
    sdkStatusOrNone() == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED

private fun HealthReader.sdkStatusOrNone(): Int =
    runCatching { sdkStatus() }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)

/**
 * T634 PT-1: one Health Connect call that never throws — cancellation passes through; any other failure goes to
 * [onError] (each reader keeps its own log line: sleep logs the exception class only, A-15) and [fallback] returns.
 */
@Suppress("TooGenericExceptionCaught") // Health Connect throws many kinds; none may break a reader
internal suspend inline fun <T> guarded(fallback: T, onError: (Exception) -> Unit, block: () -> T): T = try {
    block()
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    onError(e)
    fallback
}

/** The real [HealthReader]: every call goes to the Health Connect client; callers catch what it throws. */
@Singleton
class HealthConnectReader
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : HealthReader {
        private fun client() = HealthConnectClient.getOrCreate(context)

        override fun sdkStatus(): Int = HealthConnectClient.getSdkStatus(context)

        override suspend fun grantedPermissions(): Set<String> =
            if (sdkStatus() != HealthConnectClient.SDK_AVAILABLE) {
                emptySet()
            } else {
                client().permissionController.getGrantedPermissions()
            }

        override fun backgroundReadSupported(): Boolean = sdkStatus() == HealthConnectClient.SDK_AVAILABLE &&
            client().features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
            HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

        override suspend fun exerciseSessions(from: Instant, to: Instant): List<HealthReader.ExerciseRead> {
            val out = mutableListOf<HealthReader.ExerciseRead>()
            var page: String? = null
            do {
                val response = client().readRecords(
                    ReadRecordsRequest(
                        ExerciseSessionRecord::class,
                        TimeRangeFilter.between(from, to),
                        pageToken = page,
                    ),
                )
                response.records.mapTo(out) { r ->
                    HealthReader.ExerciseRead(
                        id = r.metadata.id,
                        start = r.startTime,
                        end = r.endTime,
                        exerciseType = r.exerciseType,
                        pausedMs = r.segments.filter { it.segmentType in PAUSES }
                            .sumOf { (it.endTime.toEpochMilli() - it.startTime.toEpochMilli()).coerceAtLeast(0) },
                        title = r.title,
                    )
                }
                page = response.pageToken
            } while (page != null && out.size < MAX_SESSIONS)
            return out
        }

        override suspend fun distanceMeters(from: Instant, to: Instant): Double? = client().aggregate(
            AggregateRequest(setOf(DistanceRecord.DISTANCE_TOTAL), TimeRangeFilter.between(from, to)),
        )[DistanceRecord.DISTANCE_TOTAL]?.inMeters

        override suspend fun sleepSessions(from: Instant, to: Instant): List<HealthReader.SleepRead> {
            val out = mutableListOf<HealthReader.SleepRead>()
            var page: String? = null
            do {
                val response = client().readRecords(
                    ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(from, to), pageToken = page),
                )
                response.records.mapTo(out) { r ->
                    HealthReader.SleepRead(
                        startMs = r.startTime.toEpochMilli(),
                        endMs = r.endTime.toEpochMilli(),
                        stages = r.stages.map {
                            HealthReader.SleepStage(it.startTime.toEpochMilli(), it.endTime.toEpochMilli(), it.stage)
                        },
                    )
                }
                page = response.pageToken
            } while (page != null && out.size < MAX_SESSIONS)
            return out
        }

        private companion object {
            val PAUSES = setOf(ExerciseSegment.EXERCISE_SEGMENT_TYPE_PAUSE, ExerciseSegment.EXERCISE_SEGMENT_TYPE_REST)

            /** Seven days of sessions never come near this; a runaway source can't loop forever. */
            const val MAX_SESSIONS = 2_000
        }
    }
