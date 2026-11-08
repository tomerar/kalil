package app.kalil.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.kalil.data.repo.DayClock
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** In-memory database + a controllable clock (Asia/Bangkok) for data-layer tests. */
class TestDb(start: Instant = Instant.parse("2026-11-07T06:00:00Z")) {
    val db: KalilDatabase = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(),
        KalilDatabase::class.java,
    )
        .allowMainThreadQueries()
        .build()

    var clock: Clock = Clock.fixed(start, ZoneId.of("Asia/Bangkok"))
        private set

    fun advance(millis: Long) {
        clock = Clock.offset(clock, java.time.Duration.ofMillis(millis))
    }

    /** The traveller: same instant, another time zone (QA F13/F09 edge cases). */
    fun moveTo(zone: ZoneId) {
        clock = Clock.fixed(clock.instant(), zone)
    }

    val dayClock: DayClock = DayClock(MutableClock(), db.profileDao()) { clock.zone }

    /** Delegates to the current [clock], so tests can advance time after construction. */
    private inner class MutableClock : Clock() {
        override fun getZone(): ZoneId = clock.zone

        override fun withZone(zone: ZoneId?): Clock = clock.withZone(zone)

        override fun instant(): Instant = clock.instant()
    }

    fun close() = db.close()
}
