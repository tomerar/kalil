package app.kalil.core.health

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.WorkoutType
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * 012 FR-W04…W09 (A-8, A-17, A-18): which Health Connect exercise sessions become Kalil workouts. The watch fills in,
 * never decides (P15): a typed workout wins, an edit or a delete is final, two apps' copies of one run count once.
 * Pure — the app maps Health Connect records to [Session] and stored `workout_log` rows to [Existing].
 */
object WatchWorkouts {
    // A-17: Health Connect's ExerciseSessionRecord.EXERCISE_TYPE_* values, copied (:core has no Android deps).
    // An app test checks each copy against the library constant.
    const val RUNNING = 56
    const val RUNNING_TREADMILL = 57
    const val WALKING = 79
    const val HIKING = 37
    const val STRENGTH_TRAINING = 70
    const val WEIGHTLIFTING = 81
    const val HIGH_INTENSITY_INTERVAL_TRAINING = 36
    const val YOGA = 83
    const val PILATES = 48
    const val STRETCHING = 71
    const val CALISTHENICS = 13

    /** Row id prefix: `hc-<Health Connect metadata id>` (FR-W04), deterministic. */
    const val ID_PREFIX = "hc-"

    private const val MIN_MINUTES = 10 // FR-W07
    private const val MIN_WALK_MINUTES = 30 // FR-W07: shorter walks already count as walking minutes (D-83)
    private const val MAX_MINUTES = 600 // A-18: a watch left recording
    private const val REISSUE_WINDOW_MS = 5 * 60_000L // A-8 (d)
    private const val MS_PER_MINUTE = 60_000L

    private val TYPES: Map<Int, WorkoutType> = mapOf(
        RUNNING to WorkoutType.RUN,
        RUNNING_TREADMILL to WorkoutType.RUN,
        WALKING to WorkoutType.WALK,
        HIKING to WorkoutType.WALK,
        STRENGTH_TRAINING to WorkoutType.GYM,
        WEIGHTLIFTING to WorkoutType.GYM,
        HIGH_INTENSITY_INTERVAL_TRAINING to WorkoutType.GYM,
        YOGA to WorkoutType.HOME,
        PILATES to WorkoutType.HOME,
        STRETCHING to WorkoutType.HOME,
        CALISTHENICS to WorkoutType.HOME,
    )

    /** One Health Connect session; [pausedMs] = the pause/rest segments' total (0 when the record has none). */
    data class Session(
        val id: String,
        val startMs: Long,
        val endMs: Long,
        val exerciseType: Int,
        val pausedMs: Long,
        val distanceM: Int?,
        val title: String?,
    )

    /** A stored `workout_log` row in any state ([live] = false is a tombstone); [startMs] = its `createdAt`. */
    data class Existing(
        val id: String,
        val logicalDay: LocalDate,
        val type: WorkoutType,
        val source: MeasureSource,
        val live: Boolean,
        val startMs: Long,
    )

    /** A row to insert with `source = HEALTH_CONNECT` and `createdAt` = [startMs] (A-8 a). */
    data class Planned(
        val id: String,
        val logicalDay: LocalDate,
        val startMs: Long,
        val durationMin: Int,
        val type: WorkoutType,
        val distanceM: Int?,
        val note: String?,
    )

    /** FR-W06: unknown and future constants are OTHER. */
    fun typeOf(exerciseType: Int): WorkoutType = TYPES[exerciseType] ?: WorkoutType.OTHER

    /**
     * The rows to insert, ordered by start. Filters (FR-W07, A-18) → overlap groups of one type (FR-W09, keep the
     * longer) → a group with any member already stored, by id or as a re-issued id, imports nothing (FR-W04, A-8)
     * → typed wins on the same logical day and type (FR-W08). The logical day comes from the start (FR-W05).
     */
    fun plan(
        sessions: List<Session>,
        existing: List<Existing>,
        zone: ZoneId,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    ): List<Planned> {
        val candidates = sessions.mapNotNull { candidate(it, zone, dayStartHour) }
        val storedIds = existing.mapTo(HashSet()) { it.id }
        return groups(candidates)
            .filter { group -> group.none { stored(it.row, storedIds, existing) } }
            .map { group -> group.minWith(KEEP_ORDER).row }
            .filter { kept -> existing.none { it.typedTwin(kept) } }
            .sortedWith(compareBy({ it.startMs }, { it.id }))
    }

    private fun candidate(s: Session, zone: ZoneId, dayStartHour: Int): Candidate? {
        if (s.endMs <= s.startMs) return null
        val minutes = (s.endMs - s.startMs - s.pausedMs.coerceAtLeast(0)) / MS_PER_MINUTE
        val type = typeOf(s.exerciseType)
        val tooShort = minutes < MIN_MINUTES || (type == WorkoutType.WALK && minutes < MIN_WALK_MINUTES)
        if (tooShort || minutes > MAX_MINUTES) return null
        val withDistance = type == WorkoutType.RUN || type == WorkoutType.WALK
        val row = Planned(
            id = ID_PREFIX + s.id,
            logicalDay = LogicalDay.of(s.startMs, zone, dayStartHour),
            startMs = s.startMs,
            durationMin = minutes.toInt(),
            type = type,
            distanceM = s.distanceM?.takeIf { withDistance && it > 0 },
            note = s.title?.trim()?.takeIf { it.isNotEmpty() },
        )
        return Candidate(row, s.startMs, s.endMs)
    }

    /** A planned row with its raw span: pauses do not shrink the window two apps' copies share. */
    private class Candidate(val row: Planned, val startMs: Long, val endMs: Long)

    /** FR-W09: same type and overlap ≥ 50 % of the shorter span; chains join one group. */
    private fun groups(candidates: List<Candidate>): List<List<Candidate>> {
        val parent = IntArray(candidates.size) { it }

        fun root(i: Int): Int = if (parent[i] == i) i else root(parent[i]).also { parent[i] = it }
        for (i in candidates.indices) {
            for (j in i + 1 until candidates.size) {
                if (sameRun(candidates[i], candidates[j])) parent[root(i)] = root(j)
            }
        }
        return candidates.indices.groupBy(::root).values.map { ids -> ids.map { candidates[it] } }
    }

    private fun sameRun(a: Candidate, b: Candidate): Boolean {
        if (a.row.type != b.row.type) return false
        val overlap = minOf(a.endMs, b.endMs) - maxOf(a.startMs, b.startMs)
        return overlap > 0 && overlap * 2 >= minOf(a.endMs - a.startMs, b.endMs - b.startMs)
    }

    /** Longer first; then the earlier start; then the smaller id — deterministic across runs. */
    private val KEEP_ORDER = compareBy<Candidate>({ -it.row.durationMin }, { it.row.startMs }, { it.row.id })

    /**
     * FR-W04 (any state) + A-8 (d): a Health Connect row of the same day that started within 5 min. T634 R-8
     * (A-33): the type is not compared — he may have edited an imported RUN to GYM (A-6), and a re-issued id of that
     * session must still find it.
     */
    private fun stored(p: Planned, storedIds: Set<String>, existing: List<Existing>) = p.id in storedIds ||
        existing.any {
            it.source == MeasureSource.HEALTH_CONNECT &&
                it.logicalDay == p.logicalDay &&
                abs(it.startMs - p.startMs) <= REISSUE_WINDOW_MS
        }

    /** FR-W08: a live typed workout on the same logical day with the same type. */
    private fun Existing.typedTwin(p: Planned) =
        live && source == MeasureSource.MANUAL && logicalDay == p.logicalDay && type == p.type
}
