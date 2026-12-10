package app.kalil.med

import app.kalil.core.food.roundKcal
import app.kalil.core.lifemode.LifeModeRules
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.med.ProteinDay
import app.kalil.core.med.ProteinGapResult
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.day.CloseDaySource
import app.kalil.lifemode.LifeModeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** What today's food and drinks read now, for the feel sheet's numbers and the protein chips (read-only, FR-MA86). */
data class FeelIntake(
    val day: String = "",
    val proteinG: Int = 0,
    val proteinTargetG: Int = 0,
    val eatenKcal: Int = 0,
    val targetKcal: Int = 0,
    val waterMl: Int = 0,
    val waterGoalMl: Int = 0,
    /** Life modes that hide targets (Sick, Break) hide the first-meal hint and the chips, as on 1.9.6's Today. */
    val showTargets: Boolean = true,
    val nothingLogged: Boolean = false,
) {
    /** 1.9.6 FR-RX20, moved by 016 A-2: nothing logged yet today → „כדאי להתחיל בחלבון“ (same rule). */
    val firstMeal: Boolean get() = nothingLogged && showTargets
}

/**
 * 016 T733 (FR-MA85, MA86, MA90; A-2): today's numbers for the feel sheet, read from the same rows Today reads (its
 * counted entries, its drinks, the profile's goals, the day's target). It changes nothing (FR-RX22), and the rules
 * for the chips and the low-intake line stay `:core`'s, through [MedCareSource].
 */
@Singleton
class MedFeelSource
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val water: WaterRepository,
        private val clock: DayClock,
        private val closeDay: CloseDaySource,
        private val lifeModes: LifeModeRepository,
        private val care: MedCareSource,
    ) {
        /** Emits on every food or drink change of [day] (the numbers and the chips follow each log). */
        fun dayChanges(day: String): Flow<Unit> = combine(food.observeDay(day), water.observeDay(day)) { _, _ -> }

        suspend fun intake(): FeelIntake {
            val day = clock.today()
            val profile = db.profileDao().get()
            val entries = food.observeDay(day).first()
            val counted = entries.filter { it.counts }
            val eaten = counted.sumOf { it.kcal }.roundKcal()
            val mode = LifeModeRules.modeOn(LocalDate.parse(day), lifeModes.periods())
            return FeelIntake(
                day = day,
                proteinG = counted.sumOf { it.proteinG }.toInt(),
                proteinTargetG = profile?.proteinTargetG ?: 0,
                eatenKcal = eaten,
                targetKcal = closeDay.target(day),
                waterMl = water.observeDay(day).first().sumOf { it.ml },
                waterGoalMl = profile?.waterGoalMl ?: 0,
                showTargets = LifeModeRules.effects(mode).showTargets,
                nothingLogged = entries.isEmpty() && eaten == 0,
            )
        }

        /** FR-MA86: the 1.8 protein-gap chips for [i] (from 15:00, behind pace), or null. */
        suspend fun gap(i: FeelIntake, hebrew: Boolean): ProteinGapResult? {
            val nowMin = LogicalDay.minuteOfDay(clock.nowMillis(), clock.stamp().tzOffsetMin)
            return care.proteinGap(
                { windows ->
                    ProteinDay(
                        nowMin = nowMin,
                        windowEnds = windows,
                        proteinTargetG = i.proteinTargetG.toDouble(),
                        proteinEatenG = i.proteinG.toDouble(),
                        kcalEaten = i.eatenKcal.toDouble(),
                        kcalTarget = i.targetKcal.toDouble(),
                        showTargets = i.showTargets,
                    )
                },
                hebrew,
            )
        }
    }
