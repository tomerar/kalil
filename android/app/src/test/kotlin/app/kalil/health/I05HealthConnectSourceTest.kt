package app.kalil.health

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import app.kalil.qa.journalGroups
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * I05 (011 A-20, FR-H47): Health Connect's own write path journals one change per sync run with the source
 * HEALTH_CONNECT and the area WEIGHT; its Undo removes both days, and the same records read again are not imported a
 * second time. The client itself (permissions, the real app) is a device step (ops/manual-tests.md › QA pass 1.9.1
 * finish — integrations, I05).
 */
@RunWith(AndroidJUnit4::class)
class I05HealthConnectSourceTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock, stamps, changes)

    @After fun close() = t.close()

    @Test
    fun `I05 F64_G2 a Health Connect run is one HEALTH_CONNECT group - Undo removes it, a re-read adds nothing`() =
        runTest {
            val settings = SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    tmp.newFile("s.preferences_pb").also { it.delete() }
                },
            )
            val hc = HealthConnectWeights(app, t.db, weights, settings, t.dayClock)
            val today = t.dayClock.today()
            val yesterday = LocalDate.parse(today).minusDays(1).toString()
            val now = t.dayClock.nowMillis()
            val read = mapOf(
                yesterday to HealthConnectWeights.Reading(yesterday, 84.4, now - DAY, now - DAY),
                today to HealthConnectWeights.Reading(today, 84.0, now - MINUTE, now - MINUTE),
            )
            t.advance(MINUTE)
            assertThat(hc.importReadings(read)).containsExactly(yesterday, 84.4, today, 84.0)
            val groups = t.db.journalGroups()
            assertThat(groups).hasSize(1) // one run = one change
            val g = groups.single()
            assertThat(g.source).isEqualTo(Source.HEALTH_CONNECT)
            assertThat(g.area).isEqualTo(Area.WEIGHT)
            assertThat(g.kind).isEqualTo(Kind.ADD)
            assertThat(g.rowIds).hasSize(2)
            t.advance(MINUTE)
            assertThat(changes.revert(g.groupId)).isInstanceOf(RevertResult.Reverted::class.java)
            assertThat(t.db.weightEntryDao().all().filter { it.deletedAt == null }).isEmpty()
            t.advance(MINUTE)
            assertThat(hc.importReadings(read)).isEmpty() // his Undo stays: the same records are not read in again
            assertThat(t.db.weightEntryDao().all().filter { it.deletedAt == null }).isEmpty()
            assertThat(t.db.journalGroups()).hasSize(2) // the add and its revert, nothing new
        }

    private companion object {
        const val MINUTE = 60_000L
        const val DAY = 24 * 60 * MINUTE
    }
}
