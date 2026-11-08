package app.kalil.core.backup

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T110 / R05: data that suddenly shrank (bad migration, wipe) must never overwrite the good backup. */
class DataIntegrityTest {
    private val before = mapOf("food_entry" to 120, "weight_entry" to 40, "water_entry" to 200, "library_food" to 15)

    @Test
    fun `normal growth and small deletions are fine`() {
        assertThat(DataIntegrity.suspicious(before, before + ("food_entry" to 125))).isFalse()
        assertThat(DataIntegrity.suspicious(before, before + ("food_entry" to 110))).isFalse()
    }

    @Test
    fun `a table emptied or the total halved is suspicious`() {
        assertThat(DataIntegrity.suspicious(before, before + ("food_entry" to 0))).isTrue()
        assertThat(DataIntegrity.suspicious(before, before.mapValues { it.value / 3 })).isTrue()
    }

    @Test
    fun `small or first backups never block`() {
        assertThat(DataIntegrity.suspicious(emptyMap(), mapOf("food_entry" to 0))).isFalse()
        assertThat(DataIntegrity.suspicious(mapOf("food_entry" to 4), mapOf("food_entry" to 0))).isFalse()
    }

    @Test
    fun `a backup older than 24 hours is stale, never-run is handled elsewhere`() {
        val now = 100 * 24 * 60 * 60_000L
        assertThat(BackupAge.stale(now - 23 * 60 * 60_000L, now)).isFalse()
        assertThat(BackupAge.stale(now - 25 * 60 * 60_000L, now)).isTrue()
        assertThat(BackupAge.stale(null, now)).isFalse()
    }

    @Test
    fun `R07 photos - kept forever by default, a limit removes only older ones, warning at 1 GB`() {
        val day = 24 * 60 * 60_000L
        val now = 1000 * day
        assertThat(PhotoRetention.expired(now - 400 * day, now, keepDays = null)).isFalse()
        assertThat(PhotoRetention.expired(now - 181 * day, now, keepDays = 180)).isTrue()
        assertThat(PhotoRetention.expired(now - 179 * day, now, keepDays = 180)).isFalse()
        assertThat(PhotoRetention.warn(900L * 1024 * 1024)).isFalse()
        assertThat(PhotoRetention.warn(1024L * 1024 * 1024)).isTrue()
    }
}
