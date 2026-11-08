package app.kalil.core.claude

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T257 (A3): exact staleness from basedOn.entryUpdatedAt; the time-window rule only without it. */
class CorrectionStalenessTest {
    private val min = 60_000L
    private val logged = 1_000_000_000L

    private fun meal(updatedAt: Long, lastChange: Long = updatedAt) =
        CorrectionStaleness.Meal(createdAt = logged, updatedAt = updatedAt, lastChange = lastChange)

    @Test
    fun `basedOn matches the meal - not stale, however recent the change`() {
        val m = meal(updatedAt = logged + 30 * min)
        assertThat(CorrectionStaleness.isStale(m, basedOnUpdatedAt = logged + 30 * min, importedAt = logged + 35 * min))
            .isFalse()
    }

    @Test
    fun `basedOn differs - stale, even when the change is hours old`() {
        val m = meal(updatedAt = logged + 5 * min)
        assertThat(CorrectionStaleness.isStale(m, basedOnUpdatedAt = logged, importedAt = logged + 5 * 60 * min))
            .isTrue()
    }

    @Test
    fun `no basedOn - an edit within the review lag after the settle time is stale`() {
        val edited = meal(updatedAt = logged + 40 * min)
        assertThat(
            CorrectionStaleness.isStale(edited, basedOnUpdatedAt = null, importedAt = logged + 60 * min),
        ).isTrue()
    }

    @Test
    fun `no basedOn - AI analysis right after logging is the meal Claude saw`() {
        val analysed = meal(updatedAt = logged + 1 * min)
        assertThat(CorrectionStaleness.isStale(analysed, basedOnUpdatedAt = null, importedAt = logged + 60 * min))
            .isFalse()
    }

    @Test
    fun `no basedOn - an edit long before the import is not stale`() {
        val old = meal(updatedAt = logged + 20 * min)
        assertThat(CorrectionStaleness.isStale(old, basedOnUpdatedAt = null, importedAt = logged + 4 * 60 * min))
            .isFalse()
    }
}
