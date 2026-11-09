package app.kalil.celebrate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import app.kalil.core.celebrate.Earned
import app.kalil.core.celebrate.MilestoneFacts
import app.kalil.core.celebrate.Milestones
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.model.FastStatus
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.SettingsStore
import app.kalil.domain.ConfirmedWeights
import app.kalil.movement.MovementRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Earned celebrations (002 US-D8 #3, T236): gathers today's facts, asks [Milestones] what's new, marks
 * everything due as celebrated (so nothing piles up for later) and returns the one to play.
 */
@Singleton
class Celebrations
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val movement: MovementRepository,
        private val settings: SettingsStore,
        private val clock: DayClock,
    ) {
        /** SM-F-18: one check at a time — "already celebrated?" and "mark it" never interleave. */
        private val lock = kotlinx.coroutines.sync.Mutex()

        /** [shownDay] is the day Today shows: only today celebrates (SM-F-03); an earlier day marks nothing. */
        suspend fun next(shownDay: String, rings: List<Float>): Earned? = lock.withLock {
            val day = LocalDate.parse(clock.today())
            if (shownDay != "$day") return@withLock null
            val due = Milestones.due(facts(day, rings), settings.celebrated())
            if (due.isNotEmpty()) settings.markCelebrated(due.map { it.key })
            due.firstOrNull()
        }

        private suspend fun facts(day: LocalDate, rings: List<Float>): MilestoneFacts {
            val fast = db.fastLogDao().all().filter {
                it.deletedAt == null && it.status == FastStatus.COMPLETED && it.actualEndAt != null
            }.firstOrNull { clock.stamp(it.actualEndAt!!).logicalDay == "$day" }
            val weights = db.weightEntryDao().all().filter { it.deletedAt == null }
            val trend = WeightTrend.compute(
                weights.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) },
                ConfirmedWeights.days(weights),
            )
            return MilestoneFacts(
                day = day,
                rings = rings,
                fastCompletedId = fast?.id,
                weekMet = WorkoutStats.weekStart(day).takeIf { movement.summary().week.met },
                newLowKg = Milestones.newLow(trend, day),
            )
        }
    }

@dagger.hilt.android.lifecycle.HiltViewModel
class CelebrationViewModel
    @Inject
    constructor(private val celebrations: Celebrations) : androidx.lifecycle.ViewModel() {
        /** The moment playing now, or null. */
        var playing by androidx.compose.runtime.mutableStateOf<app.kalil.core.celebrate.Milestone?>(null)
            private set

        fun check(day: String, rings: List<Float>) {
            if (playing != null) return
            viewModelScope.launch {
                runCatching { celebrations.next(day, rings) }.getOrNull()?.let { playing = it.kind }
            }
        }

        fun done() {
            playing = null
        }
    }
