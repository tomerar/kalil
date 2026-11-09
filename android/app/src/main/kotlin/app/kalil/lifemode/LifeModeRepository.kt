package app.kalil.lifemode

import androidx.room.withTransaction
import app.kalil.core.layout.LifeMode
import app.kalil.core.lifemode.LifeModeEffects
import app.kalil.core.lifemode.LifeModePeriod
import app.kalil.core.lifemode.LifeModeRules
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.LifeModeEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.WriteClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Life modes (002 FR-D09): one open period at most; switching closes the previous one today. */
@Singleton
class LifeModeRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        /** B1 (BUG-023): every write is stamped by the one WriteClock, so a clock set back can't hide it from push. */
        private val stamps: WriteClock = WriteClock.forDatabase(clock, db),
    ) {
        private val dao get() = db.lifeModeDao()

        fun observePeriods(): Flow<List<LifeModePeriod>> = dao.observeAll().map { rows -> rows.periods() }

        suspend fun periods(): List<LifeModePeriod> = dao.all().periods()

        /** The mode today; a planned end that has passed is recorded as ended first (F17 B1). */
        suspend fun current(): LifeMode {
            expire()
            return LifeModeRules.current(periods(), LocalDate.parse(clock.today()))
        }

        suspend fun effects(): LifeModeEffects = LifeModeRules.effects(current())

        /** The open period (for the sheet: mode, planned end), or null in Normal. */
        suspend fun open(): LifeModeEntity? {
            expire()
            return dao.all().filter { it.deletedAt == null && it.endedDay == null }.maxByOrNull { it.startDay }
        }

        /**
         * The sheet's choice (SM-F-04): [days] counted from today's logical day (null = until switched back), so a
         * past day shown on Today can never put the planned end in the past.
         */
        suspend fun choose(mode: LifeMode, days: Long?) {
            val today = LocalDate.parse(clock.today())
            set(mode, days?.takeIf { it > 0 && mode != LifeMode.NORMAL }?.let { today.plusDays(it - 1) })
        }

        /**
         * Starts [mode] today (a mid-day start covers the whole day — F17 E1) with an optional planned last
         * day, or goes back to Normal. Any open period ends today.
         */
        suspend fun set(mode: LifeMode, plannedEnd: LocalDate? = null) = db.withTransaction {
            val now = clock.nowMillis()
            val today = clock.today()
            expire()
            // Every open period ends (a merge restore can bring a second one — review M6).
            dao.all().filter { it.deletedAt == null && it.endedDay == null }.forEach { o ->
                val at = stamps.stamp(o.updatedAt)
                if (o.startDay >= today) {
                    // Changed the same day: the earlier choice simply didn't happen.
                    dao.upsert(o.copy(deletedAt = at, updatedAt = at))
                } else {
                    dao.upsert(o.copy(endedDay = today, updatedAt = at))
                }
            }
            if (mode != LifeMode.NORMAL) {
                dao.upsert(
                    LifeModeEntity(
                        id = DayClock.newId(),
                        createdAt = now,
                        updatedAt = stamps.stamp(),
                        mode = mode,
                        startDay = today,
                        plannedEndDay = plannedEnd?.toString(),
                    ),
                )
            }
        }

        private suspend fun expire() {
            val today = LocalDate.parse(clock.today())
            dao.all().filter { it.deletedAt == null }.forEach { row ->
                val p = row.period()
                if (LifeModeRules.expired(p, today)) {
                    val ended = p.plannedEnd!!.plusDays(1).toString()
                    dao.upsert(row.copy(endedDay = ended, updatedAt = stamps.stamp(row.updatedAt)))
                }
            }
        }

        private fun List<LifeModeEntity>.periods() = filter { it.deletedAt == null }.map { it.period() }

        private fun LifeModeEntity.period() = LifeModePeriod(
            mode = mode,
            start = LocalDate.parse(startDay),
            plannedEnd = plannedEndDay?.let(LocalDate::parse),
            ended = endedDay?.let(LocalDate::parse),
        )
    }
