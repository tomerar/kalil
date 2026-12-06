package app.kalil.health

import androidx.health.connect.client.HealthConnectClient
import java.time.Instant

/** 012 A-30: Health Connect in tests — never the real client, never real data. */
class FakeHealthReader : HealthReader {
    var status = HealthConnectClient.SDK_AVAILABLE
    var granted: Set<String> = setOf(HealthConnectWorkouts.EXERCISE, HealthConnectWorkouts.DISTANCE)
    var background = true
    var sessions: List<HealthReader.ExerciseRead> = emptyList()

    /** 012 T627: the sleep sessions the watch has. */
    var nights: List<HealthReader.SleepRead> = emptyList()

    /** Distance per session window start (ms). */
    var distances: Map<Long, Double> = emptyMap()

    /** Thrown by the next reads (a Health Connect failure). */
    var failure: Exception? = null

    /** Each read waits this long first (a slow Health Connect). */
    var delayMs = 0L

    var sessionReads = 0
        private set
    var permissionReads = 0
        private set
    var sleepReads = 0
        private set

    override fun sdkStatus(): Int = status

    override suspend fun grantedPermissions(): Set<String> {
        permissionReads++
        return if (status == HealthConnectClient.SDK_AVAILABLE) granted else emptySet()
    }

    override fun backgroundReadSupported(): Boolean = background

    override suspend fun exerciseSessions(from: Instant, to: Instant): List<HealthReader.ExerciseRead> {
        sessionReads++
        if (delayMs > 0) kotlinx.coroutines.delay(delayMs)
        failure?.let { throw it }
        return sessions.filter { it.end > from && it.start < to }
    }

    override suspend fun sleepSessions(from: Instant, to: Instant): List<HealthReader.SleepRead> {
        sleepReads++
        failure?.let { throw it }
        return nights.filter { it.endMs > from.toEpochMilli() && it.startMs < to.toEpochMilli() }
    }

    override suspend fun distanceMeters(from: Instant, to: Instant): Double? {
        failure?.let { throw it }
        return distances[from.toEpochMilli()]
    }
}
