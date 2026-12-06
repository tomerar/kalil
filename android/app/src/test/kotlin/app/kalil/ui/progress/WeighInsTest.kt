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

/** A-05: a past weigh-in can be fixed (its removal and Undo: T603ChangeWriterTest R4, T606). */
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
}
