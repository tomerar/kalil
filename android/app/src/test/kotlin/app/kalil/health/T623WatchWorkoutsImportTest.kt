package app.kalil.health

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.health.connect.client.HealthConnectClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.ChangeGroups
import app.kalil.core.journal.GroupMeta
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.WorkoutType
import app.kalil.data.TestDb
import app.kalil.data.entity.DayStatusEntity
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import app.kalil.movement.MovementRepository
import app.kalil.qa.journalGroups
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.Instant

/**
 * 012 T623 (FR-W03…W16, A-7, A-8, A-10, A-12, A-14): workouts from the watch through a fake Health Connect. One run =
 * one HEALTH_CONNECT change in „שינויים“ (never the bar); re-reads add nothing; his edit and his delete are final; a
 * typed workout of the same day and type wins; a closed day still takes a workout (FR-W16). With the switch off
 * nothing is read at all (SC-W2).
 */
@RunWith(AndroidJUnit4::class)
class T623WatchWorkoutsImportTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb() // 2026-11-07 13:00 in Bangkok (UTC+7)
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val movement = MovementRepository(t.db, t.dayClock, stamps, changes)
    private val reader = FakeHealthReader()

    @After fun close() = t.close()

    private fun CoroutineScope.settings() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = this) { tmp.newFile("s.preferences_pb").also { it.delete() } },
    )

    private suspend fun CoroutineScope.watch(on: Boolean = true): HealthConnectWorkouts {
        val s = settings()
        if (on) s.setHealthConnectWorkouts(true)
        return HealthConnectWorkouts(reader, movement, s, t.dayClock)
    }

    /** A 32-min run this morning at 07:10 local with 5.1 km. */
    private fun run(id: String = "a", start: String = RUN_START, minutes: Long = 32, type: Int = RUNNING) =
        HealthReader.ExerciseRead(
            id,
            Instant.parse(start),
            Instant.parse(start).plusSeconds(minutes * 60),
            type,
            0,
            null,
        )

    private suspend fun rows() = t.db.workoutLogDao().all()

    @Test
    fun `F66_G1 a 32-min run comes in as one HEALTH_CONNECT row and one change outside the bar`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run())
        reader.distances = mapOf(Instant.parse(RUN_START).toEpochMilli() to 5_100.4)
        assertThat(hc.importIfEnabled()).isEqualTo(1)
        val row = rows().single()
        assertThat(row.id).isEqualTo("hc-a")
        assertThat(row.type).isEqualTo(WorkoutType.RUN)
        assertThat(row.durationMin).isEqualTo(32)
        assertThat(row.distanceM).isEqualTo(5_100)
        assertThat(row.source).isEqualTo(MeasureSource.HEALTH_CONNECT)
        assertThat(row.logicalDay).isEqualTo("2026-11-07")
        assertThat(row.createdAt).isEqualTo(Instant.parse(RUN_START).toEpochMilli()) // A-8 (a)
        val group = t.db.journalGroups().single()
        assertThat(group.source).isEqualTo(Source.HEALTH_CONNECT)
        assertThat(group.area).isEqualTo(Area.MOVEMENT)
        assertThat(group.kind).isEqualTo(Kind.ADD)
        val meta = GroupMeta(group.groupId, t.dayClock.nowMillis(), TODAY, TODAY, group.area, group.kind, group.source)
        assertThat(ChangeGroups.bar(listOf(meta), TODAY)).isNull() // round 5 Q1: „שינויים“ only
        assertThat(ChangeGroups.madeOn(listOf(meta), TODAY)).hasSize(1)
    }

    @Test
    fun `F66 re-import adds nothing and writes no change`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run())
        hc.importIfEnabled()
        val before = rows()
        t.advance(MINUTE)
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(rows()).isEqualTo(before)
        assertThat(t.db.journalGroups()).hasSize(1) // A-10: an empty run writes no group
    }

    @Test
    fun `F66_R2 an edited watch workout keeps the edit after a re-import`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run())
        hc.importIfEnabled()
        t.advance(MINUTE)
        assertThat(movement.updateWorkout("hc-a", WorkoutType.RUN, 40, 5_000, null)).isTrue()
        t.advance(MINUTE)
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        val row = rows().single()
        assertThat(row.durationMin).isEqualTo(40)
        assertThat(row.source).isEqualTo(MeasureSource.HEALTH_CONNECT) // FR-W12: still from the watch
        assertThat(row.createdAt).isEqualTo(Instant.parse(RUN_START).toEpochMilli())
    }

    @Test
    fun `F66_R1 a deleted watch workout stays deleted after a re-import`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run())
        hc.importIfEnabled()
        t.advance(MINUTE)
        movement.deleteWorkout("hc-a")
        t.advance(MINUTE)
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(rows().single().deletedAt).isNotNull()
        // A-8 (d): the same run re-issued under a new id (a Samsung re-export) stays gone too.
        reader.sessions = listOf(run(id = "b", start = "2026-11-07T00:12:00Z"))
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(rows().filter { it.deletedAt == null }).isEmpty()
    }

    @Test
    fun `F66_M2 F82_M1 a typed run of the same day wins - the watch run is skipped`() = runTest {
        val hc = watch()
        movement.logWorkout(WorkoutType.RUN, 30, null, null)
        reader.sessions = listOf(run())
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(rows().map { it.source }).containsExactly(MeasureSource.MANUAL)
    }

    @Test
    fun `F66_M1 a typed gym and a watch run on one day - both`() = runTest {
        val hc = watch()
        movement.logWorkout(WorkoutType.GYM, 45, null, null)
        reader.sessions = listOf(run())
        assertThat(hc.importIfEnabled()).isEqualTo(1)
        assertThat(rows().filter { it.deletedAt == null }).hasSize(2)
    }

    /** A-24 pin (assumed, ops/questions.md): typed wins only before the import; an imported run is never taken back. */
    @Test
    fun `F66_M3 F82_M2 A-24 a watch run imported, then the same run typed - both rows stay and both count`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run())
        assertThat(hc.importIfEnabled()).isEqualTo(1)
        val weekBefore = movement.summary().week.done
        t.advance(MINUTE)
        movement.logWorkout(WorkoutType.RUN, 32, null, null)
        t.advance(MINUTE)
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        val live = rows().filter { it.deletedAt == null }
        assertThat(live.map { it.source })
            .containsExactly(MeasureSource.HEALTH_CONNECT, MeasureSource.MANUAL)
        // The week counts workout days: the same day stays one day, nothing is taken back (FR-W11).
        assertThat(movement.summary().week.done).isEqualTo(weekBefore)
        assertThat(movement.summary().doneToday).isTrue()
    }

    /** A-24 pin (assumed, ops/questions.md): the skipped session is not remembered — the next read imports it. */
    @Test
    fun `F66_R3 A-24 a typed run deleted - the skipped watch session imports on the next run`() = runTest {
        val hc = watch()
        movement.logWorkout(WorkoutType.RUN, 30, null, null)
        reader.sessions = listOf(run())
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        t.advance(MINUTE)
        movement.deleteWorkout(rows().single().id)
        t.advance(MINUTE)
        assertThat(hc.importIfEnabled()).isEqualTo(1)
        assertThat(rows().filter { it.deletedAt == null }.map { it.id }).containsExactly("hc-a")
    }

    @Test
    fun `FR-W16 a closed day still takes a watch workout - no question`() = runTest {
        val hc = watch()
        val now = t.dayClock.nowMillis()
        t.db.dayStatusDao().upsert(DayStatusEntity("closed", now, now, null, TODAY, true))
        t.advance(MINUTE)
        reader.sessions = listOf(run())
        assertThat(hc.importIfEnabled()).isEqualTo(1)
        assertThat(rows().single().logicalDay).isEqualTo(TODAY)
    }

    @Test
    fun `SC-W2 with the switch off nothing is read and nothing is written`() = runTest {
        val hc = watch(on = false)
        reader.sessions = listOf(run())
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(hc.onForeground()).isEqualTo(0)
        assertThat(reader.sessionReads).isEqualTo(0)
        assertThat(reader.permissionReads).isEqualTo(0)
        assertThat(rows()).isEmpty()
        assertThat(t.db.journalGroups()).isEmpty()
    }

    @Test
    fun `F66_B1 A-12 switch on without the exercise grant - nothing read, granted is false`() = runTest {
        val hc = watch()
        reader.granted = setOf(HealthConnectWorkouts.DISTANCE)
        reader.sessions = listOf(run())
        assertThat(hc.granted()).isFalse()
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(reader.sessionReads).isEqualTo(0)
    }

    @Test
    fun `F66_B2 Health Connect outdated - needs update, nothing read`() = runTest {
        val hc = watch()
        reader.status = HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED
        reader.sessions = listOf(run())
        assertThat(hc.available()).isFalse()
        assertThat(hc.needsUpdate()).isTrue()
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(reader.sessionReads).isEqualTo(0)
    }

    @Test
    fun `F66_B3 Health Connect throws - no row, no crash`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run())
        reader.failure = IllegalStateException("busy")
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(rows()).isEmpty()
        reader.failure = null
        assertThat(hc.importIfEnabled()).isEqualTo(1) // I1: the next run imports once
    }

    @Test
    fun `A-12 without the distance grant a run comes in without distance`() = runTest {
        val hc = watch()
        reader.granted = setOf(HealthConnectWorkouts.EXERCISE)
        reader.sessions = listOf(run())
        reader.distances = mapOf(Instant.parse(RUN_START).toEpochMilli() to 5_100.0)
        assertThat(hc.importIfEnabled()).isEqualTo(1)
        assertThat(rows().single().distanceM).isNull()
    }

    @Test
    fun `A-12 the switch asks exercise and distance, background only where supported, never calories`() = runTest {
        val hc = watch()
        assertThat(hc.permissions()).containsExactly(
            HealthConnectWorkouts.EXERCISE,
            HealthConnectWorkouts.DISTANCE,
            HealthConnectWorkouts.BACKGROUND,
        )
        reader.background = false
        assertThat(hc.permissions()).containsExactly(HealthConnectWorkouts.EXERCISE, HealthConnectWorkouts.DISTANCE)
        assertThat(HealthConnectWorkouts.EXERCISE).isEqualTo("android.permission.health.READ_EXERCISE")
        assertThat(HealthConnectWorkouts.DISTANCE).isEqualTo("android.permission.health.READ_DISTANCE")
    }

    @Test
    fun `A-10 two runs at once write one row and one change`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run())
        val counts = listOf(async { hc.importIfEnabled() }, async { hc.importIfEnabled() }).awaitAll()
        assertThat(counts.sum()).isEqualTo(1)
        assertThat(rows()).hasSize(1)
        assertThat(t.db.journalGroups()).hasSize(1)
    }

    @Test
    fun `A-7 the foreground runs at most once per 10 minutes`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run())
        assertThat(hc.onForeground()).isEqualTo(1)
        reader.sessions = listOf(run(), run(id = "gym", start = "2026-11-07T04:00:00Z", minutes = 45, type = GYM))
        t.advance(5 * MINUTE)
        assertThat(hc.onForeground()).isEqualTo(0)
        assertThat(reader.sessionReads).isEqualTo(1)
        t.advance(6 * MINUTE)
        assertThat(hc.onForeground()).isEqualTo(1)
        assertThat(rows()).hasSize(2)
    }

    @Test
    fun `FR-W03 only the last 7 days are read and a session before them never comes in`() = runTest {
        val hc = watch()
        reader.sessions = listOf(run(id = "old", start = "2026-10-30T00:10:00Z"))
        assertThat(hc.importIfEnabled()).isEqualTo(0)
        assertThat(rows()).isEmpty()
    }

    @Test
    fun `A-14 the switch stays out of the backup's portable settings`() = runTest {
        val s = settings()
        val before = s.portable()
        s.setHealthConnectWorkouts(true)
        s.setHealthWorkoutsDenied(true)
        assertThat(s.portable()).isEqualTo(before)
    }

    private companion object {
        const val TODAY = "2026-11-07"
        const val RUN_START = "2026-11-07T00:10:00Z" // 07:10 in Bangkok
        const val RUNNING = 56
        const val GYM = 70
        const val MINUTE = 60_000L
    }
}
