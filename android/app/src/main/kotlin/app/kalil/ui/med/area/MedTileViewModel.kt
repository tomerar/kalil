package app.kalil.ui.med.area

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.med.HeroState
import app.kalil.core.med.MedTile
import app.kalil.core.med.MedTileLine
import app.kalil.core.med.MedWeek
import app.kalil.data.entity.MedicationEntity
import app.kalil.data.repo.DayClock
import app.kalil.med.MedicationRepository
import app.kalil.med.heroOf
import app.kalil.med.plan
import app.kalil.med.schedules
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import java.time.ZoneId
import javax.inject.Inject

/** 016 FR-MA02: the More tile — the hero's short line and, for a weekly hero, the ring (no name, no dose). */
data class MedTileUi(val line: MedTileLine? = null, val ring: Int? = null)

/**
 * 016 T730a (plan §4.3, A-31): the More tile's state without loading the area — the hero (FR-MA34) re-read at its next
 * state boundary, on every dose or medication change, and when More resumes ([refresh]: the clock, zone and day start
 * are read again). Null while the module is off.
 */
@HiltViewModel
class MedTileViewModel
    @Inject
    constructor(
        private val repo: MedicationRepository,
        private val clock: DayClock,
    ) : ViewModel() {
        private val resumed = MutableStateFlow(0)

        /** The zone the tile's times are shown in (the hero's own clock). */
        fun zone(): ZoneId = clock.zone()

        /** More came back to the front (A-31). */
        fun refresh() {
            resumed.value += 1
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val ui: StateFlow<MedTileUi?> = combine(
            repo.observeSettings(),
            repo.observeMedications(),
            repo.observeDoses(),
            resumed,
        ) { settings, meds, doses, _ -> Triple(settings, meds, doses) }
            .transformLatest { (settings, meds, doses) ->
                if (settings?.enabled != true) {
                    emit(null)
                    return@transformLatest
                }
                val off = repo.offRanges(settings)
                while (true) {
                    val now = clock.nowMillis()
                    val zone = clock.zone()
                    val dsh = clock.dayStartHour()
                    val hero = heroOf(meds, doses, off, now, zone, dsh)
                    emit(hero?.let { (med, state) -> tileOf(med, state, now, zone, dsh) } ?: MedTileUi())
                    val next = hero?.second?.nextChangeAt ?: break
                    delay((next - clock.nowMillis()).coerceIn(MIN_WAIT_MS, MAX_WAIT_MS))
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

        companion object {
            private const val STOP_MS = 5_000L
            private const val MIN_WAIT_MS = 1_000L

            /** A boundary further away is re-read within the hour (a zone or day-start change without a resume). */
            private const val MAX_WAIT_MS = 3_600_000L

            /** The tile for [med] in [state]: the ring only for a weekly hero on today's plan (assumed #5, A-23). */
            fun tileOf(med: MedicationEntity, state: HeroState, now: Long, zone: ZoneId, dsh: Int): MedTileUi {
                val kind = MedWeek.kindOn(med.plan(), med.schedules(), LogicalDay.of(now, zone, dsh))
                return MedTileUi(
                    line = MedTile.line(state, kind, now, zone),
                    ring = MedTile.ringFill(state).takeIf { MedTile.ringed(kind) },
                )
            }
        }
    }
