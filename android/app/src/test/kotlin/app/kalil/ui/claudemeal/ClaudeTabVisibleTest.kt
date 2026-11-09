package app.kalil.ui.claudemeal

import app.kalil.data.settings.AppSettings
import app.kalil.sync.SyncService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** DR-25 / FR-E10: no empty Claude tab while Claude is only half set up. */
class ClaudeTabVisibleTest {
    private val working = AppSettings(dataRepo = "tomer/kalil-data", lastClaudeRunAt = 1L)

    @Test
    fun `DR-25 visible only with a repo, a working key and one synced review`() {
        assertTrue(claudeTabVisible(working, tokenSet = true))
        assertFalse(claudeTabVisible(working.copy(dataRepo = null), tokenSet = true))
        assertFalse(claudeTabVisible(working, tokenSet = false))
        assertFalse(claudeTabVisible(working.copy(lastClaudeRunAt = null), tokenSet = true))
        assertFalse(claudeTabVisible(working.copy(syncError = SyncService.ERROR_UNAUTHORIZED), tokenSet = true))
        assertTrue(claudeTabVisible(working.copy(syncError = "offline"), tokenSet = true))
    }
}
