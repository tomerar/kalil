package app.kalil.health

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Source
import app.kalil.core.model.MeasureSource
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeSource
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/**
 * F1-29 (H5-3, P14): undoing a Health Connect weight *update* (the scale's second weigh-in of the day) stays undone —
 * the next sync reads the same record again and leaves the day as he put it back; a newer record still comes in.
 */
@RunWith(AndroidJUnit4::class)
class F129HealthUpdateUndoTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)

    @After fun close() = t.close()

    private fun now() = t.dayClock.nowMillis()

    private suspend fun reading(kg: Double) =
        HealthConnectWeights.Reading(t.dayClock.today(), kg, now() - MINUTE, now() - MINUTE / 2)

    @Test
    fun `F129 an undone scale update is not imported again - a newer weigh-in still is`() = runTest {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        val hc = HealthConnectWeights(app, t.db, weights, settings, t.dayClock)
        val day = t.dayClock.today()

        suspend fun sync(r: HealthConnectWeights.Reading): Map<String, Double> {
            val take = hc.toImport(mapOf(day to r))
            withContext(ChangeSource(Source.HEALTH_CONNECT)) { weights.logDays(take, MeasureSource.HEALTH_CONNECT) }
            return take
        }

        t.advance(HOUR)
        assertThat(sync(reading(80.0))).containsExactly(day, 80.0)
        t.advance(HOUR)
        val second = reading(79.5)
        assertThat(sync(second)).containsExactly(day, 79.5) // the update
        val row = t.db.weightEntryDao().forDay(day)!!
        t.advance(HOUR)
        val group = t.db.changeJournalDao().latestGroupOf("weight_entry", row.id)!!
        assertThat(changes.revert(group)).isInstanceOf(RevertResult.Reverted::class.java)
        assertThat(t.db.weightEntryDao().forDay(day)!!.kg).isEqualTo(80.0)

        t.advance(HOUR)
        assertThat(sync(second)).isEmpty() // the same record: his Undo stays
        assertThat(t.db.weightEntryDao().forDay(day)!!.kg).isEqualTo(80.0)

        t.advance(HOUR)
        assertThat(sync(reading(79.0))).containsExactly(day, 79.0) // a newer weigh-in comes in
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }
}
