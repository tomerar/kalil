package app.kalil.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import app.kalil.core.health.SleepLine
import app.kalil.core.health.SleepNight
import app.kalil.core.logicalday.LogicalDay
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 012 FR-W30…W36 (P15, D-96): last night's sleep from the watch, for one quiet line on home. Optional, off by
 * default; with the switch off nothing is read. Read on foreground only, after 05:00, at most once per 30 minutes,
 * until a night is found for the day (A-16) — and, while that night is under 6 h, again until 14:00, since a watch may
 * sync the rest of the night later (T634 R-2, A-33). The night lives **only in memory** ([night]): never in Room, a
 * DataStore, a backup, the data repo, Claude's context or a log line (FR-W33, SC-W3, A-15 — a failure logs the
 * exception class only). The one thing written is the logical day the line was put away (✕), in [DeviceLocalStore].
 */
@Singleton
class HealthConnectSleep
    @Inject
    constructor(
        private val reader: HealthReader,
        private val settings: SettingsStore,
        private val local: DeviceLocalStore,
        private val clock: DayClock,
    ) {
        /** A known night: the logical day it belongs to and its sleep in minutes. */
        data class Night(val day: LocalDate, val minutes: Int)

        private val last = MutableStateFlow<Night?>(null)

        /** The last night read in this process (null = none yet, or the switch is off). */
        val night: StateFlow<Night?> = last.asStateFlow()

        private val hidden = MutableStateFlow<LocalDate?>(null)

        @Volatile private var hiddenLoaded = false

        /** The logical day the line was put away (✕) — loaded once from [DeviceLocalStore] by [loadDismissed]. */
        val dismissed: StateFlow<LocalDate?> = hidden.asStateFlow()

        private val lock = Mutex()

        @Volatile private var lastTry = Long.MIN_VALUE

        fun permissions(): Set<String> = setOf(SLEEP)

        fun available(): Boolean = reader.available()

        fun needsUpdate(): Boolean = reader.needsUpdate()

        /** A-12: `READ_SLEEP` is held (a flag on without the grant reads as not granted). */
        suspend fun granted(): Boolean = available() && SLEEP in grantedNow()

        private suspend fun grantedNow(): Set<String> =
            guarded(emptySet(), ::logFailure) { reader.grantedPermissions() }

        /**
         * FR-W32, A-16: Kalil came to the foreground. After 05:00 local, at most once per 30 minutes (in memory), and
         * not again once a night of 6 h or more is known for today's logical day — a shorter one is read again until
         * 14:00 (T634 R-2, `:core` `SleepLine.readAgain`). Returns whether Health Connect was read.
         */
        suspend fun onForeground(): Boolean {
            loadDismissed()
            if (!settings.healthConnectSleep.first()) return false
            val now = clock.nowMillis()
            if (!due(now, clock.stamp(now))) return false
            lastTry = now
            readNow()
            return true
        }

        private fun due(now: Long, stamp: app.kalil.data.repo.Stamp): Boolean {
            val minute = LogicalDay.minuteOfDay(now, stamp.tzOffsetMin)
            val known = last.value?.takeIf { it.day.toString() == stamp.logicalDay }?.minutes
            return minute >= READ_FROM_MINUTE &&
                SleepLine.readAgain(known, minute) &&
                (lastTry == Long.MIN_VALUE || now - lastTry !in 0 until EVERY_MS)
        }

        /** Reads today's night now (switch on and allowed); the result goes to [night] only. */
        suspend fun readNow(): Night? = lock.withLock {
            if (app.kalil.data.corrupt.CorruptionState.blocked()) return@withLock null // 012 A-2 (d)
            if (!settings.healthConnectSleep.first() || !granted()) return@withLock null
            val day = LocalDate.parse(clock.stamp().logicalDay)
            val zone = clock.zone()
            // The night's window is `:core`'s (PT-11), read one day wider so a session that began earlier is seen.
            val from = day.minusDays(2).atTime(SleepNight.WINDOW_START_HOUR, 0).atZone(zone).toInstant()
            val to = day.atTime(SleepNight.WINDOW_END_HOUR, 0).atZone(zone).toInstant()
            val reads = guarded(null, ::logFailure) { reader.sleepSessions(from, to) } ?: return@withLock null
            val minutes = SleepNight.of(
                reads.map { SleepNight.Interval(it.startMs, it.endMs) },
                reads.flatMap { r ->
                    r.stages.filter { SleepNight.isAwakeStage(it.type) }
                        .map { SleepNight.Interval(it.startMs, it.endMs) }
                },
                day,
                zone,
            )
            minutes?.let { Night(day, it) }?.also { last.value = it }
        }

        /** FR-W30: the permission dialog answered — on when sleep was allowed, then the first read. */
        suspend fun onPermissionResult(granted: Set<String>): Boolean {
            val ok = SLEEP in granted
            settings.setHealthSleepDenied(!ok)
            settings.setHealthConnectSleep(ok)
            if (ok) {
                lastTry = Long.MIN_VALUE // the first read now, by the same after-05:00 rule (A-16)
                onForeground()
            }
            return ok
        }

        /** FR-W36: off forgets the night (memory) and the dismissed day (the only value on disk). */
        suspend fun disable() {
            settings.setHealthConnectSleep(false)
            settings.setHealthSleepDenied(false)
            last.value = null
            lastTry = Long.MIN_VALUE
            withContext(Dispatchers.IO) { local.clearSleepLine() } // T634 R-6: file I/O (fsync) never on Main
            hidden.value = null
        }

        /** Back from Health Connect's own screen after a "no": allowed there now → on, and read. */
        suspend fun recheck() {
            if (settings.healthSleepDenied.first() && granted()) onPermissionResult(permissions())
        }

        suspend fun loadDismissed() {
            if (hiddenLoaded) return
            val day = runCatching {
                withContext(Dispatchers.IO) { local.sleepLineHiddenOn() }?.let(LocalDate::parse)
            }.getOrNull()
            if (!hiddenLoaded) hidden.value = day
            hiddenLoaded = true
        }

        /** ✕ on home: hidden for [day] (FR-W34); only the day is written. */
        suspend fun dismiss(day: LocalDate) {
            hidden.value = day
            hiddenLoaded = true
            withContext(Dispatchers.IO) { local.hideSleepLine(day.toString()) }
        }

        /** A-15: a Health Connect failure is logged by its exception class only — never a time or a minute. */
        private fun logFailure(e: Exception) {
            app.kalil.util.KLog.w(TAG, "Health Connect read failed: ${e.javaClass.simpleName}")
        }

        companion object {
            private const val TAG = "KalilHealth"
            private const val READ_FROM_MINUTE = 5 * 60
            private const val EVERY_MS = 30 * 60_000L

            /** A-12: the one permission the sleep switch asks for. */
            val SLEEP = HealthPermission.getReadPermission(SleepSessionRecord::class)
        }
    }

/** FR-W34: the minutes to show on home now, or null — `:core` [SleepLine.show] at the clock's day and minute. */
suspend fun sleepLineMinutes(night: HealthConnectSleep.Night?, hidden: LocalDate?, clock: DayClock): Int? {
    night ?: return null
    val now = clock.nowMillis()
    val stamp = clock.stamp(now)
    val shown = SleepLine.show(
        night.minutes,
        night.day,
        LocalDate.parse(stamp.logicalDay),
        LogicalDay.minuteOfDay(now, stamp.tzOffsetMin),
        hidden,
        clock.dayStartHour(),
    )
    return night.minutes.takeIf { shown }
}
