package app.kalil.core.health

import app.kalil.core.health.WatchWorkouts.Existing
import app.kalil.core.health.WatchWorkouts.Session
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.WorkoutType
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** T621 (FR-W04…W09, A-8, A-17, A-18): which Health Connect sessions become Kalil workouts. */
class WatchWorkoutsTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val day = LocalDate.of(2026, 12, 6)

    private fun at(h: Int, m: Int = 0, d: LocalDate = day, z: ZoneId = zone) =
        LocalDateTime.of(d, LocalTime.of(h, m)).atZone(z).toInstant().toEpochMilli()

    private fun s(
        id: String = "a",
        start: Long = at(7, 10),
        minutes: Int = 32,
        type: Int = WatchWorkouts.RUNNING,
        pausedMs: Long = 0,
        distanceM: Int? = null,
        title: String? = null,
    ) = Session(id, start, start + minutes * MIN, type, pausedMs, distanceM, title)

    private fun e(
        id: String,
        type: WorkoutType = WorkoutType.RUN,
        d: LocalDate = day,
        source: MeasureSource = MeasureSource.MANUAL,
        live: Boolean = true,
        startMs: Long = at(12),
    ) = Existing(id, d, type, source, live, startMs)

    private fun plan(sessions: List<Session>, existing: List<Existing> = emptyList(), z: ZoneId = zone) =
        WatchWorkouts.plan(sessions, existing, z)

    // --- FR-W06 / A-17: the type table ---

    @ParameterizedTest(name = "HC type {0} -> {1}")
    @CsvSource(
        "56, RUN",
        "57, RUN",
        "79, WALK",
        "37, WALK",
        "70, GYM",
        "81, GYM",
        "36, GYM",
        "83, HOME",
        "48, HOME",
        "71, HOME",
        "13, HOME",
        "8, OTHER",
        "74, OTHER",
        "76, OTHER",
        "0, OTHER",
        "999, OTHER",
        "-1, OTHER",
    )
    fun `F66_E4 typeOf maps the explicit Health Connect constants, anything else is OTHER`(hc: Int, type: WorkoutType) {
        assertThat(WatchWorkouts.typeOf(hc)).isEqualTo(type)
    }

    @Test
    fun `A-17 the copied constants carry the documented Health Connect values`() {
        assertThat(
            listOf(
                WatchWorkouts.RUNNING,
                WatchWorkouts.RUNNING_TREADMILL,
                WatchWorkouts.WALKING,
                WatchWorkouts.HIKING,
                WatchWorkouts.STRENGTH_TRAINING,
                WatchWorkouts.WEIGHTLIFTING,
                WatchWorkouts.HIGH_INTENSITY_INTERVAL_TRAINING,
                WatchWorkouts.YOGA,
                WatchWorkouts.PILATES,
                WatchWorkouts.STRETCHING,
                WatchWorkouts.CALISTHENICS,
            ),
        ).containsExactly(56, 57, 79, 37, 70, 81, 36, 83, 48, 71, 13).inOrder()
    }

    // --- FR-W04 / FR-W05: one row per session, fields ---

    @Test
    fun `F66_G1 a 32-min run with 5,1 km becomes one hc- row with createdAt at the session start`() {
        val start = at(7, 10)
        val out = plan(listOf(s(id = "x1", start = start, distanceM = 5100, title = "Morning run")))
        assertThat(out).containsExactly(
            WatchWorkouts.Planned("hc-x1", day, start, 32, WorkoutType.RUN, 5100, "Morning run"),
        )
    }

    @Test
    fun `duration is rounded down to whole minutes`() {
        val start = at(7)
        val session = Session("a", start, start + 32 * MIN + 59_999, WatchWorkouts.RUNNING, 0, null, null)
        assertThat(plan(listOf(session)).single().durationMin).isEqualTo(32)
    }

    @Test
    fun `pauses are subtracted from the span`() {
        assertThat(plan(listOf(s(minutes = 45, pausedMs = 5 * MIN))).single().durationMin).isEqualTo(40)
    }

    @Test
    fun `pauses longer than the span never make a negative duration - the session is skipped`() {
        assertThat(plan(listOf(s(minutes = 20, pausedMs = 30 * MIN)))).isEmpty()
    }

    @Test
    fun `distance is kept only for RUN and WALK`() {
        val out = plan(
            listOf(
                s(id = "run", start = at(7), distanceM = 5000),
                s(id = "walk", start = at(9), minutes = 40, type = WatchWorkouts.WALKING, distanceM = 3000),
                s(id = "gym", start = at(11), type = WatchWorkouts.STRENGTH_TRAINING, distanceM = 200),
                s(id = "bike", start = at(15), type = 8, distanceM = 20000),
            ),
        )
        assertThat(out.map { it.distanceM }).containsExactly(5000, 3000, null, null).inOrder()
    }

    @Test
    fun `a zero distance is no distance`() {
        assertThat(plan(listOf(s(distanceM = 0))).single().distanceM).isNull()
    }

    @Test
    fun `a blank title is no note, a title is trimmed`() {
        assertThat(plan(listOf(s(title = "  "))).single().note).isNull()
        assertThat(plan(listOf(s(title = " Evening run "))).single().note).isEqualTo("Evening run")
    }

    @Test
    fun `an end before the start is skipped`() {
        assertThat(plan(listOf(Session("a", at(8), at(7), WatchWorkouts.RUNNING, 0, null, null)))).isEmpty()
    }

    @Test
    fun `the result is ordered by start`() {
        val out = plan(listOf(s(id = "b", start = at(18)), s(id = "a", start = at(7), type = WatchWorkouts.YOGA)))
        assertThat(out.map { it.id }).containsExactly("hc-a", "hc-b").inOrder()
    }

    // --- FR-W07 / A-18: filters ---

    @Test
    fun `F66_E1 a 9-min session is skipped, 10 min is a workout`() {
        assertThat(plan(listOf(s(minutes = 9)))).isEmpty()
        assertThat(plan(listOf(s(minutes = 10))).single().durationMin).isEqualTo(10)
    }

    @Test
    fun `F66_E1 a 25-min walk is skipped, 29 skipped, 30 and 35 imported`() {
        fun walk(min: Int) = plan(listOf(s(minutes = min, type = WatchWorkouts.WALKING)))
        assertThat(walk(25)).isEmpty()
        assertThat(walk(29)).isEmpty()
        assertThat(walk(30).single().type).isEqualTo(WorkoutType.WALK)
        assertThat(walk(35).single().durationMin).isEqualTo(35)
    }

    @Test
    fun `a 25-min hike is a walk and is skipped, a 25-min yoga is imported`() {
        assertThat(plan(listOf(s(minutes = 25, type = WatchWorkouts.HIKING)))).isEmpty()
        assertThat(plan(listOf(s(minutes = 25, type = WatchWorkouts.YOGA))).single().type).isEqualTo(WorkoutType.HOME)
    }

    @Test
    fun `A-18 a session over 600 min is a watch left recording - skipped, 600 is kept`() {
        assertThat(plan(listOf(s(start = at(5), minutes = 601)))).isEmpty()
        assertThat(plan(listOf(s(start = at(5), minutes = 600))).single().durationMin).isEqualTo(600)
    }

    // --- FR-W05: the 04:00 day rule and DST ---

    @Test
    fun `F66_E2 a session starting 0350 belongs to the previous logical day, 0400 to today`() {
        assertThat(plan(listOf(s(start = at(3, 50)))).single().logicalDay).isEqualTo(day.minusDays(1))
        assertThat(plan(listOf(s(start = at(4, 0)))).single().logicalDay).isEqualTo(day)
    }

    @Test
    fun `the day comes from the start - a run over the 0400 line stays on the earlier day`() {
        assertThat(plan(listOf(s(start = at(3, 40), minutes = 50))).single().logicalDay).isEqualTo(day.minusDays(1))
    }

    @Test
    fun `F66_E2 DST spring forward - a run at 0330 local after the gap is the previous day, 0410 is that day`() {
        val ny = ZoneId.of("America/New_York")
        val dst = LocalDate.of(2026, 3, 8) // 02:00 → 03:00
        val early = plan(listOf(s(start = at(3, 30, dst, ny))), z = ny).single()
        val late = plan(listOf(s(start = at(4, 10, dst, ny))), z = ny).single()
        assertThat(early.logicalDay).isEqualTo(dst.minusDays(1))
        assertThat(late.logicalDay).isEqualTo(dst)
    }

    @Test
    fun `DST fall back - a run across the repeated hour counts real minutes`() {
        val ny = ZoneId.of("America/New_York")
        val dst = LocalDate.of(2026, 11, 1) // 02:00 → 01:00
        val start = at(0, 50, dst, ny)
        val end = at(2, 0, dst, ny) // 2 h 10 min of real time
        val out = plan(listOf(Session("a", start, end, WatchWorkouts.RUNNING, 0, null, null)), z = ny).single()
        assertThat(out.durationMin).isEqualTo(130)
        assertThat(out.logicalDay).isEqualTo(dst.minusDays(1))
    }

    // --- FR-W08: typed wins ---

    @Test
    fun `F66_M2 a typed run on the same day wins over the watch run`() {
        assertThat(plan(listOf(s()), listOf(e("m1")))).isEmpty()
    }

    @Test
    fun `F66_M1 a typed GYM and a watch RUN on the same day - both count`() {
        assertThat(plan(listOf(s()), listOf(e("m1", type = WorkoutType.GYM))).single().type)
            .isEqualTo(WorkoutType.RUN)
    }

    @Test
    fun `a typed run on another day does not block`() {
        assertThat(plan(listOf(s()), listOf(e("m1", d = day.minusDays(1))))).hasSize(1)
    }

    @Test
    fun `F66_R3 a deleted typed run does not block - the watch session imports`() {
        assertThat(plan(listOf(s()), listOf(e("m1", live = false)))).hasSize(1)
    }

    @Test
    fun `typed wins uses the 0400 day - a typed run yesterday blocks a watch run at 0330 today`() {
        assertThat(plan(listOf(s(start = at(3, 30))), listOf(e("m1", d = day.minusDays(1))))).isEmpty()
    }

    @Test
    fun `a live imported run at another time on the same day does not block a second watch run`() {
        val existing = e("hc-old", source = MeasureSource.HEALTH_CONNECT, startMs = at(7))
        assertThat(plan(listOf(s(id = "new", start = at(18))), listOf(existing)).single().id).isEqualTo("hc-new")
    }

    // --- FR-W04: insert-if-absent over live / edited / tombstoned ---

    @Test
    fun `F66_I1 re-import of an already imported session adds nothing`() {
        val existing = e("hc-a", source = MeasureSource.HEALTH_CONNECT, startMs = at(7, 10))
        assertThat(plan(listOf(s(id = "a")), listOf(existing))).isEmpty()
    }

    @Test
    fun `F66_R2 an edited import (type and time changed) is never overwritten`() {
        val edited = e("hc-a", type = WorkoutType.GYM, source = MeasureSource.HEALTH_CONNECT, startMs = at(7, 10))
        assertThat(plan(listOf(s(id = "a")), listOf(edited))).isEmpty()
    }

    @Test
    fun `F66_R1 a deleted import stays deleted`() {
        val tomb = e("hc-a", source = MeasureSource.HEALTH_CONNECT, live = false, startMs = at(7, 10))
        assertThat(plan(listOf(s(id = "a")), listOf(tomb))).isEmpty()
    }

    // --- A-8 (d): a re-issued id ---

    @Test
    fun `A-8 re-issued id after a delete - same day, type and start within 5 min stays deleted`() {
        val tomb = e("hc-old", source = MeasureSource.HEALTH_CONNECT, live = false, startMs = at(7, 10))
        assertThat(plan(listOf(s(id = "new", start = at(7, 14))), listOf(tomb))).isEmpty()
    }

    @Test
    fun `A-8 re-issued id of a live row - not imported twice`() {
        val live = e("hc-old", source = MeasureSource.HEALTH_CONNECT, startMs = at(7, 10))
        assertThat(plan(listOf(s(id = "new", start = at(7, 5))), listOf(live))).isEmpty()
    }

    @Test
    fun `A-8 exactly 5 min apart matches, 6 min apart is another workout`() {
        val tomb = e("hc-old", source = MeasureSource.HEALTH_CONNECT, live = false, startMs = at(7, 10))
        assertThat(plan(listOf(s(id = "n", start = at(7, 15))), listOf(tomb))).isEmpty()
        assertThat(plan(listOf(s(id = "n", start = at(7, 16))), listOf(tomb))).hasSize(1)
    }

    @Test
    fun `A-8 R-8 the re-issued match needs a HEALTH_CONNECT source - an edited type still matches`() {
        // T634 R-8 (A-33): he edited the imported run to GYM; the source re-issues the run under a new id.
        val edited = e("hc-old", type = WorkoutType.GYM, source = MeasureSource.HEALTH_CONNECT, startMs = at(7, 10))
        assertThat(plan(listOf(s(id = "n")), listOf(edited))).isEmpty()
        val editedDeleted = edited.copy(live = false)
        assertThat(plan(listOf(s(id = "n", start = at(7, 13))), listOf(editedDeleted))).isEmpty()
        // More than 5 min apart is another workout, whatever the type.
        assertThat(plan(listOf(s(id = "n", start = at(7, 16))), listOf(edited))).hasSize(1)
        // A MANUAL row near that time only blocks through typed wins (live, same day + type), never as a deleted match.
        val deletedTyped = e("m1", live = false, startMs = at(7, 10))
        assertThat(plan(listOf(s(id = "n")), listOf(deletedTyped))).hasSize(1)
    }

    // --- FR-W09 + A-8 (c): overlap ---

    @Test
    fun `F66_E3 two apps export the same run - one row, the longer`() {
        val out =
            plan(listOf(s(id = "a", start = at(7, 10), minutes = 30), s(id = "b", start = at(7, 11), minutes = 33)))
        assertThat(out.map { it.id }).containsExactly("hc-b")
    }

    @Test
    fun `overlap of exactly 50 percent of the shorter merges, less does not`() {
        // a 7:00–7:40, b 7:20–8:20: overlap 20 = 50 % of 40.
        val merged =
            plan(listOf(s(id = "a", start = at(7), minutes = 40), s(id = "b", start = at(7, 20), minutes = 60)))
        assertThat(merged.map { it.id }).containsExactly("hc-b")
        // c 7:21–8:21: overlap 19 < 20.
        val apart = plan(listOf(s(id = "a", start = at(7), minutes = 40), s(id = "c", start = at(7, 21), minutes = 60)))
        assertThat(apart).hasSize(2)
    }

    @Test
    fun `overlapping sessions of different types are two workouts`() {
        val out = plan(
            listOf(s(id = "a", start = at(7), minutes = 40), s(id = "b", start = at(7), type = WatchWorkouts.YOGA)),
        )
        assertThat(out).hasSize(2)
    }

    @Test
    fun `running and treadmill map to RUN and merge as one`() {
        val out = plan(
            listOf(
                s(id = "a", start = at(7), minutes = 30, type = WatchWorkouts.RUNNING_TREADMILL),
                s(id = "b", start = at(7), minutes = 31),
            ),
        )
        assertThat(out.map { it.id }).containsExactly("hc-b")
    }

    @Test
    fun `three copies of one run chain into one cluster`() {
        val out = plan(
            listOf(
                s(id = "a", start = at(7), minutes = 30),
                s(id = "b", start = at(7, 5), minutes = 30),
                s(id = "c", start = at(7, 10), minutes = 34),
            ),
        )
        assertThat(out.map { it.id }).containsExactly("hc-c")
    }

    @Test
    fun `equal length copies - the earlier start, then the smaller id, is kept (deterministic)`() {
        val earlier = plan(listOf(s(id = "z", start = at(7)), s(id = "a", start = at(7, 2))))
        assertThat(earlier.map { it.id }).containsExactly("hc-z")
        val sameStart = plan(listOf(s(id = "z", start = at(7)), s(id = "a", start = at(7))))
        assertThat(sameStart.map { it.id }).containsExactly("hc-a")
    }

    @Test
    fun `A-8 late second app - the shorter copy was imported, the longer one arriving later is skipped`() {
        val imported = e("hc-a", source = MeasureSource.HEALTH_CONNECT, startMs = at(7, 10))
        val sessions =
            listOf(s(id = "a", start = at(7, 10), minutes = 30), s(id = "b", start = at(7, 11), minutes = 33))
        assertThat(plan(sessions, listOf(imported))).isEmpty()
    }

    @Test
    fun `A-8 the whole group is skipped when any member is stored, even as a tombstone`() {
        val tomb = e("hc-b", source = MeasureSource.HEALTH_CONNECT, live = false, startMs = at(7, 11))
        val sessions =
            listOf(s(id = "a", start = at(7, 10), minutes = 30), s(id = "b", start = at(7, 11), minutes = 33))
        assertThat(plan(sessions, listOf(tomb))).isEmpty()
    }

    @Test
    fun `a skipped too-short copy does not take the place of the real workout`() {
        val out = plan(listOf(s(id = "a", start = at(7), minutes = 8), s(id = "b", start = at(7), minutes = 35)))
        assertThat(out.map { it.id }).containsExactly("hc-b")
    }

    @Test
    fun `typed wins also drops the merged group`() {
        val sessions = listOf(s(id = "a", start = at(7), minutes = 30), s(id = "b", start = at(7, 1), minutes = 31))
        assertThat(plan(sessions, listOf(e("m1")))).isEmpty()
    }

    @Test
    fun `FR-W16 closed days are not the plan's business - a past day imports like today`() {
        val out = plan(listOf(s(start = at(7, 0, day.minusDays(6)))))
        assertThat(out.single().logicalDay).isEqualTo(day.minusDays(6))
    }

    @Test
    fun `no sessions - nothing to write`() {
        assertThat(plan(emptyList(), listOf(e("m1")))).isEmpty()
    }

    private companion object {
        const val MIN = 60_000L
    }
}
