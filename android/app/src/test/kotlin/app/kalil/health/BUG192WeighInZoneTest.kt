package app.kalil.health

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.repo.WeightRepository
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneOffset

/**
 * BUG-192 (acceptance #18, F4): a Health Connect weigh-in is filed on the logical day of the zone it was recorded in
 * (`WeightRecord.zoneOffset`), not the device's zone at import. The device here is in Bangkok (+07:00).
 */
@RunWith(AndroidJUnit4::class)
class BUG192WeighInZoneTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @After fun close() = t.close()

    @Test
    fun `BUG-192 a weigh-in at 03-30 in its own zone belongs to the day before, whatever the device zone`() = runTest {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock)
        val hc = HealthConnectWeights(app, t.db, weights, settings, t.dayClock)
        val at = Instant.parse("2026-11-07T00:30:00Z").toEpochMilli() // 03:30 at +03:00, 07:30 in Bangkok
        assertThat(hc.dayOf(at, ZoneOffset.ofHours(3))).isEqualTo("2026-11-06") // before its 04:00 day start
        assertThat(hc.dayOf(at, null)).isEqualTo("2026-11-07") // no zone on the record: the device's, as before
    }
}
