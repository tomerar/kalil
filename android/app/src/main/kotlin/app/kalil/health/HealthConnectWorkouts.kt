package app.kalil.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import app.kalil.core.health.WatchWorkouts
import app.kalil.core.journal.Source
import app.kalil.core.model.WorkoutType
import app.kalil.data.journal.ChangeSource
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.movement.MovementRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * 012 FR-W01…W16 (P15, D-95): workouts from the watch. Health Connect's exercise sessions of the last 7 days become
 * ordinary `workout_log` rows (`hc-<id>`, source HEALTH_CONNECT) through [MovementRepository.importWatchWorkouts] —
 * one journaled change per run, shown in „שינויים“, never in the change bar. Optional and off by default: with the
 * switch off nothing is read (SC-W2). Only `READ_EXERCISE` is required (A-12); without distance a run has none,
 * without background reads a reminder posts as before. Calories burned are never asked for (D-97).
 */
@Singleton
class HealthConnectWorkouts
    @Inject
    constructor(
        private val reader: HealthReader,
        private val movement: MovementRepository,
        private val settings: SettingsStore,
        private val clock: DayClock,
    ) {
        /** What the switch asks for: exercise (required) + distance, and background reads where supported. */
        fun permissions(): Set<String> = buildSet {
            add(EXERCISE)
            add(DISTANCE)
            if (runCatching { reader.backgroundReadSupported() }.getOrDefault(false)) add(BACKGROUND)
        }

        fun available(): Boolean = status() == HealthConnectClient.SDK_AVAILABLE

        /** Installed but too old (003 U-O-19: an update link, not a dead switch). */
        fun needsUpdate(): Boolean = status() == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED

        private fun status() = runCatching { reader.sdkStatus() }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)

        /** A-12: the one required permission is held (a flag restored on without a grant reads as not granted). */
        suspend fun granted(): Boolean = available() && EXERCISE in grantedNow()

        private suspend fun grantedNow(): Set<String> = try {
            reader.grantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            app.kalil.util.KLog.w(TAG, "Health Connect permissions failed", e)
            emptySet()
        }

        /** A-10: one run at a time, from any of the four triggers (FR-W03). */
        private val lock = Mutex()

        @Volatile private var lastForeground = Long.MIN_VALUE

        /**
         * FR-W03 (a), A-7: Kalil came to the foreground — at most one run per 10 minutes (in memory; a new process
         * runs at once).
         */
        suspend fun onForeground(): Int {
            val now = clock.nowMillis()
            if (lastForeground != Long.MIN_VALUE && now - lastForeground in 0 until FOREGROUND_EVERY_MS) return 0
            lastForeground = now
            return importIfEnabled()
        }

        /**
         * Imports the last [days] days when the switch is on and exercise is allowed; returns how many workouts came
         * in. Never throws: a Health Connect failure logs (masked, D-93) and imports nothing.
         */
        suspend fun importIfEnabled(days: Long = DAYS): Int {
            // 012 A-2 (d): no import while the database is marked damaged — also the one before a workout reminder.
            if (app.kalil.data.corrupt.CorruptionState.blocked()) return 0
            if (!settings.healthConnectWorkouts.first()) return 0
            return lock.withLock {
                val granted = if (available()) grantedNow() else emptySet()
                if (EXERCISE !in granted) return@withLock 0
                try {
                    val now = Instant.ofEpochMilli(clock.nowMillis())
                    val reads = reader.exerciseSessions(now.minus(days, ChronoUnit.DAYS), now)
                    val sessions = reads.map { it.toSession(withDistance = DISTANCE in granted) }
                    withContext(ChangeSource(Source.HEALTH_CONNECT)) { movement.importWatchWorkouts(sessions) }.size
                } catch (e: CancellationException) {
                    throw e
                } catch (
                    @Suppress("TooGenericExceptionCaught") e: Exception,
                ) {
                    app.kalil.util.KLog.w(TAG, "Health Connect workouts failed", e)
                    0
                }
            }
        }

        /**
         * FR-W01 / FR-W02: the permission dialog answered. On when exercise was allowed (A-12: distance and background
         * are optional), then the first import runs (FR-W03 b); otherwise off with the denied line. Returns whether on.
         */
        suspend fun onPermissionResult(granted: Set<String>): Boolean {
            val ok = EXERCISE in granted
            settings.setHealthWorkoutsDenied(!ok)
            settings.setHealthConnectWorkouts(ok)
            if (ok) importIfEnabled()
            return ok
        }

        /** FR-W15: off stops future reads; what already came in stays. */
        suspend fun disable() {
            settings.setHealthConnectWorkouts(false)
            settings.setHealthWorkoutsDenied(false)
        }

        /** Back from Health Connect's own screen after a "no": allowed there now → on, and import. */
        suspend fun recheck() {
            if (settings.healthWorkoutsDenied.first() && granted()) onPermissionResult(setOf(EXERCISE))
        }

        /** FR-W05: distance only for runs and walks, and only when allowed (A-12). */
        private suspend fun HealthReader.ExerciseRead.toSession(withDistance: Boolean): WatchWorkouts.Session {
            val type = WatchWorkouts.typeOf(exerciseType)
            val distance = if (withDistance && (type == WorkoutType.RUN || type == WorkoutType.WALK)) {
                reader.distanceMeters(start, end)?.takeIf { it.isFinite() && it > 0 }?.roundToInt()
            } else {
                null
            }
            return WatchWorkouts.Session(
                id = id,
                startMs = start.toEpochMilli(),
                endMs = end.toEpochMilli(),
                exerciseType = exerciseType,
                pausedMs = pausedMs,
                distanceM = distance,
                title = title,
            )
        }

        companion object {
            private const val TAG = "KalilHealth"
            private const val DAYS = 7L
            private const val FOREGROUND_EVERY_MS = 10 * 60_000L

            /** A-12: the one required permission. */
            val EXERCISE = HealthPermission.getReadPermission(ExerciseSessionRecord::class)

            /** Optional: a run's or walk's distance. */
            val DISTANCE = HealthPermission.getReadPermission(DistanceRecord::class)

            /** Optional (FR-W14): the import before a reminder with Kalil closed. */
            const val BACKGROUND = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
        }
    }
