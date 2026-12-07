package app.kalil.target

import androidx.room.withTransaction
import app.kalil.core.target.Mode
import app.kalil.core.target.ProfileSnapshot
import app.kalil.core.target.SafetyCheck
import app.kalil.core.target.SafetyOffer
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WriteClock
import app.kalil.domain.ConfirmedWeights
import java.time.LocalDate
import javax.inject.Inject

/** What the check reads: his profile's target settings and his weight (null = no weigh-in yet). */
data class SafetyBasis(val profile: ProfileSnapshot, val currentWeightKg: Double?, val trendKg: Double?)

/**
 * The in-memory before-snapshot of one apply (A-2): the profile row and the target rows as they were. It holds values,
 * never an answer, and is never stored, logged or put in a Bundle; [toString] shows nothing.
 */
class SafetyUndo internal constructor(
    internal val profile: ProfileEntity,
    internal val rowsBefore: Map<String, TargetHistoryEntity>,
    internal val rowsAfter: Map<String, TargetHistoryEntity>,
) {
    override fun toString(): String = "SafetyUndo"
}

/**
 * 013 FR-C03 (A-2): applies accepted safety offers with the existing writers — [ProfileRepository.save] for pace,
 * floor, protein and mode, and [WeeklyTarget.startMaintenance] for maintenance, as Progress does — in one transaction.
 * Not journaled (the profile is not a journaled table, and a journal line would reveal the answer): the result
 * screen's „בטל“ restores the before-snapshot ([undo]). The same code path for onboarding, Settings and the card.
 */
class SafetyApplier
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val profiles: ProfileRepository,
        private val weekly: WeeklyTarget,
        private val clock: DayClock,
        private val stamps: WriteClock,
    ) {
        suspend fun basis(): SafetyBasis? {
            val p = profiles.get() ?: return null
            val today = clock.stamp().logicalDay
            val rows = db.weightEntryDao().all().filter { it.deletedAt == null && it.logicalDay <= today }
            val latest = rows.maxByOrNull { it.logicalDay }?.kg
            val trend = WeightTrend.compute(
                rows.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) },
                ConfirmedWeights.days(rows),
            ).lastOrNull()?.trendKg
            return SafetyBasis(p.snapshot(), latest, trend ?: latest)
        }

        /** Applies [accepted] at once (F75 M1); null when nothing changed (no profile, or nothing to tighten). */
        suspend fun apply(accepted: Collection<SafetyOffer.Change>): SafetyUndo? = db.withTransaction {
            val before = profiles.get() ?: return@withTransaction null
            val after = SafetyCheck.apply(before.snapshot(), accepted)
            if (after == before.snapshot()) return@withTransaction null
            val rowsBefore = db.targetHistoryDao().all().associateBy { it.id }
            profiles.save(
                before.copy(
                    mode = after.mode,
                    paceKgPerWeek = after.paceKgPerWeek,
                    calorieFloorKcal = after.floorKcal,
                    proteinTargetG = after.proteinG,
                    manualTargetKcal = after.manualTargetKcal, // R-2: maintenance turns a manual target off
                ),
            )
            // The Progress maintenance path (US5 #5): from today the target is the estimated expenditure.
            if (before.mode == Mode.LOSS && after.mode == Mode.MAINTENANCE) weekly.startMaintenance()
            val rowsAfter = db.targetHistoryDao().all().filter { rowsBefore[it.id] != it }.associateBy { it.id }
            SafetyUndo(before, rowsBefore.filterKeys { it in rowsAfter }, rowsAfter)
        }

        /** „בטל“: the profile as it was; a target row that changed gets its old values back, a new one a tombstone. */
        suspend fun undo(token: SafetyUndo) = db.withTransaction {
            profiles.save(token.profile)
            val now = clock.nowMillis()
            token.rowsAfter.values.forEach { changed ->
                val current = db.targetHistoryDao().all().firstOrNull { it.id == changed.id } ?: return@forEach
                val stamp = stamps.stamp(current.updatedAt)
                val old = token.rowsBefore[changed.id]
                db.targetHistoryDao().upsert(
                    old?.copy(updatedAt = stamp) ?: current.copy(updatedAt = stamp, deletedAt = now),
                )
            }
        }

        private fun ProfileEntity.snapshot() =
            ProfileSnapshot(mode, paceKgPerWeek, calorieFloorKcal, proteinTargetG, goalWeightKg, manualTargetKcal)
    }
