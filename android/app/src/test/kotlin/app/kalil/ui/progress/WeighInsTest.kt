package app.kalil.ui.progress

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.repo.WeightRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** A-05: past weigh-ins can be fixed and removed, and a removal can be undone. */
@RunWith(AndroidJUnit4::class)
class WeighInsTest {
    private val t = TestDb()
    private val weights = WeightRepository(t.db.weightEntryDao(), t.dayClock)

    @After fun close() = t.close()

    @Test
    fun `A-05 fixing a past weigh-in changes that day only`() = runTest {
        weights.logForDay("2026-11-01", 93.0)
        weights.logForDay("2026-11-05", 92.0)
        weights.logForDay("2026-11-01", 92.8)
        val rows = weights.observeAll().first()
        assertThat(rows.map { it.logicalDay to it.kg }).containsExactly("2026-11-01" to 92.8, "2026-11-05" to 92.0)
    }

    @Test
    fun `A-05 remove then Undo brings it back, newer`() = runTest {
        val row = weights.logForDay("2026-11-01", 93.0)
        weights.deleteWeight(row.id)
        assertThat(weights.observeAll().first()).isEmpty()
        weights.restoreWeight(row.id)
        val back = weights.observeAll().first().single()
        assertThat(back.kg).isEqualTo(93.0)
        assertThat(back.updatedAt).isGreaterThan(row.updatedAt)
    }

    @Test
    fun `A-05 Undo after a new weigh-in that day keeps one live row`() = runTest {
        val row = weights.logForDay("2026-11-01", 93.0)
        weights.deleteWeight(row.id)
        weights.logForDay("2026-11-01", 92.5)
        weights.restoreWeight(row.id)
        assertThat(weights.observeAll().first().map { it.kg }).containsExactly(92.5)
    }
}
