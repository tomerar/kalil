package app.kalil.core.backup

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 014 T678 (FR-V24, A-25, F83_B2): More's backup row reads Today's backup rule — one rule for both places
 * ([BackupAge.broken] = no folder, a failed backup or [BackupAge.stale]); never backed up is not a warning.
 */
class BackupRowTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private val hour = 60 * 60_000L
    private val now = LocalDateTime.of(2026, 11, 7, 13, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `broken is Today's rule - no folder, a failed backup or older than a day`() {
        assertThat(BackupAge.broken(folderChosen = true, failed = false, lastBackupAt = now - hour, nowMillis = now))
            .isFalse()
        assertThat(BackupAge.broken(folderChosen = false, failed = false, lastBackupAt = now - hour, nowMillis = now))
            .isTrue()
        assertThat(BackupAge.broken(folderChosen = true, failed = true, lastBackupAt = now - hour, nowMillis = now))
            .isTrue()
        assertThat(BackupAge.broken(true, false, now - 25 * hour, now)).isTrue()
        // Never backed up (a folder, no backup yet) is not a warning (1.9.3 rule).
        assertThat(BackupAge.broken(true, false, null, now)).isFalse()
    }

    @Test
    fun `today at a time, earlier within the day, never`() {
        val at0310 = LocalDateTime.of(2026, 11, 7, 3, 10).atZone(zone).toInstant().toEpochMilli()
        assertThat(BackupRow.line(true, false, at0310, now, zone)).isEqualTo(BackupLine.Today(at0310))
        val yesterday = LocalDateTime.of(2026, 11, 6, 22, 0).atZone(zone).toInstant().toEpochMilli()
        assertThat(BackupRow.line(true, false, yesterday, now, zone)).isEqualTo(BackupLine.Earlier(yesterday))
        assertThat(BackupRow.line(true, false, null, now, zone)).isEqualTo(BackupLine.Never)
        listOf(BackupLine.Today(at0310), BackupLine.Earlier(yesterday), BackupLine.Never).forEach {
            assertThat(it.broken).isFalse()
        }
    }

    @Test
    fun `broken lines - paused without a folder or after a failure, stale counts whole days, at least one`() {
        assertThat(BackupRow.line(false, false, now - hour, now, zone)).isEqualTo(BackupLine.Paused)
        assertThat(BackupRow.line(true, true, now - hour, now, zone)).isEqualTo(BackupLine.Paused)
        assertThat(BackupRow.line(true, false, now - 25 * hour, now, zone)).isEqualTo(BackupLine.Stale(1))
        assertThat(BackupRow.line(true, false, now - 72 * hour - 1, now, zone)).isEqualTo(BackupLine.Stale(3))
        listOf(BackupLine.Paused, BackupLine.Stale(1)).forEach { assertThat(it.broken).isTrue() }
    }

    @Test
    fun `every broken line is exactly when Today's rule says broken`() {
        val lasts = listOf(null, now - hour, now - 24 * hour, now - 24 * hour - 1, now - 100 * hour)
        for (folder in listOf(true, false)) {
            for (failed in listOf(true, false)) {
                lasts.forEach { last ->
                    assertThat(BackupRow.line(folder, failed, last, now, zone).broken)
                        .isEqualTo(BackupAge.broken(folder, failed, last, now))
                }
            }
        }
    }
}
