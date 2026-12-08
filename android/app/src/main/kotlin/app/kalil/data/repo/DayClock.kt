package app.kalil.data.repo

import app.kalil.core.logicalday.LogicalDay
import app.kalil.data.dao.ProfileDao
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A moment as stored: UTC epoch ms + original offset + the owner's logical day. */
data class Stamp(val epochMillis: Long, val tzOffsetMin: Int, val logicalDay: String)

/** The device time zone at the moment of a write (it changes when travelling). */
fun interface ZoneProvider {
    fun zone(): ZoneId
}

/**
 * The single source of "now" for the data layer (stack.md: inject a Clock, never
 * System.currentTimeMillis in logic). Logical day uses the profile's day-start hour and the
 * zone read at each write.
 */
@Singleton
class DayClock
    @Inject
    constructor(
        private val clock: Clock,
        private val profileDao: ProfileDao,
        private val zoneProvider: ZoneProvider,
    ) {
        fun nowMillis(): Long = clock.millis()

        fun zone(): ZoneId = zoneProvider.zone()

        suspend fun dayStartHour(): Int = profileDao.get()?.dayStartHour ?: LogicalDay.DEFAULT_DAY_START_HOUR

        suspend fun stamp(epochMillis: Long = clock.millis()): Stamp {
            val offset = LogicalDay.offsetMinutes(epochMillis, zoneProvider.zone())
            return Stamp(epochMillis, offset, LogicalDay.of(epochMillis, offset, dayStartHour()).toString())
        }

        suspend fun today(): String = stamp().logicalDay

        /** BUG-167: [today], again each minute while collected (charts that stay open across the day start). */
        fun todays(): Flow<String> = dayTicks(::today)

        companion object {
            fun newId(): String = UUID.randomUUID().toString()
        }
    }

/**
 * BUG-167: the logical day, re-read every [tickMillis] and emitted when it changes — a screen open across the day start
 * (the profile's, default 04:00) moves to the new day, as Today's own ticker does.
 */
internal fun dayTicks(today: suspend () -> String, tickMillis: Long = DAY_TICK_MILLIS): Flow<String> = flow {
    while (true) {
        emit(today())
        delay(tickMillis)
    }
}.distinctUntilChanged()

private const val DAY_TICK_MILLIS = 60_000L
