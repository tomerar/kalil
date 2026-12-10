package app.kalil.ui.more

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.backup.BackupLine
import app.kalil.data.TestDb
import app.kalil.data.settings.BackupLayer
import app.kalil.data.settings.SettingsStore
import app.kalil.habits.HabitsRepository
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 014 T678 (FR-V24, ux §10, A-1, A-8, A-25; F83_G5, F83_B2): More — the tiles (3 per row, 2 at large font), the list
 * with „צומות קודמים“ and the backup row, which reads Today's backup rule.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T678MoreTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t by lazy { TestDb() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var made = false

    @After fun close() {
        scope.cancel()
        if (made) t.close()
    }

    private val zone = ZoneId.systemDefault()
    private val at0310 = LocalDateTime.of(2026, 11, 7, 3, 10).atZone(zone).toInstant().toEpochMilli()

    private fun show(
        ui: MoreUi = MoreUi(),
        backup: BackupLine? = BackupLine.Today(
            at0310,
        ),
        onOpen: (MoreItem) -> Unit,
    ) =
        compose.setContent { KalilTheme { MoreScreen(ui, backup) { onOpen(it) } } }

    private fun tile(item: MoreItem) = compose.onNodeWithTag(moreTag(item)).performScrollTo()

    private fun top(item: MoreItem) = compose.onNodeWithTag(moreTag(item)).fetchSemanticsNode().boundsInRoot

    @Test
    fun `F83_G5 F84_G3 FR-V24 the tiles - 3 per row in order, one 48 dp tap each, then the list in its ux 10 order`() {
        var opened: MoreItem? = null
        show(MoreUi(claude = true, claudeUnread = true, med = true)) { opened = it }
        assertThat(moreTiles(MoreUi(claude = true, med = true))).containsExactly(
            MoreItem.WATER,
            MoreItem.WEIGHT,
            MoreItem.MOVEMENT,
            MoreItem.FASTING,
            MoreItem.MY_FOODS,
            MoreItem.CLAUDE,
            MoreItem.MED,
        ).inOrder()
        // Row 1: water, weight, movement side by side; row 2 starts with fasting.
        val (w, kg, mv) = listOf(MoreItem.WATER, MoreItem.WEIGHT, MoreItem.MOVEMENT).map(::top)
        val fast = top(MoreItem.FASTING)
        assertThat(kg.top).isEqualTo(w.top)
        assertThat(mv.top).isEqualTo(w.top)
        assertThat(fast.top).isGreaterThan(w.bottom)
        assertThat(kg.left).isGreaterThan(w.left) // LTR: water first, at the start
        // The list: changes, deleted, past fasts, settings, backup, about — each under the one before.
        val rows = MORE_ROWS.map {
            tile(it)
            top(it).top
        }
        assertThat(rows).isInOrder()
        assertThat(rows.first()).isGreaterThan(top(MoreItem.MED).bottom)
        (moreTiles(MoreUi(claude = true, med = true)) + MORE_ROWS).forEach {
            tile(it).assertHasClickAction().assertHeightIsAtLeast(48.dp)
        }
        compose.onNode(hasContentDescription("Claude, new message")).assertExists()
        tile(MoreItem.MOVEMENT).performClick()
        assertThat(opened).isEqualTo(MoreItem.MOVEMENT)
        tile(MoreItem.MY_FOODS).performClick()
        assertThat(opened).isEqualTo(MoreItem.MY_FOODS)
    }

    @Test
    fun `F83_G5 A-8 the fasting tile always shows - says Off when no plan is on, opens its place either way`() {
        var opened: MoreItem? = null
        var ui by androidx.compose.runtime.mutableStateOf(MoreUi(fasting = false))
        compose.setContent { KalilTheme { MoreScreen(ui) { opened = it } } }
        val off = hasTestTag(moreTag(MoreItem.FASTING)) and
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Off")
        compose.onNode(off, useUnmergedTree = false).assertExists()
        compose.onNode(hasText("Off")).assertDoesNotExist() // the words live in the tile's one TalkBack node
        tile(MoreItem.FASTING).performClick()
        assertThat(opened).isEqualTo(MoreItem.FASTING)
        ui = MoreUi(fasting = true)
        compose.waitForIdle()
        compose.onNode(off).assertDoesNotExist()
        opened = null
        tile(MoreItem.FASTING).performClick()
        assertThat(opened).isEqualTo(MoreItem.FASTING)
    }

    @Test
    fun `F83_G5 A-25 Past fasts opens the fast history over More in 1 tap, no navigation`() {
        var opened: MoreItem? = null
        show { opened = it }
        tile(MoreItem.PAST_FASTS).performClick()
        compose.eventually {
            compose.onAllNodes(hasText("Your fasts will show here.")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("Your fasts")).assertExists()
        assertThat(opened).isNull()
    }

    @Test
    fun `FR-V24 the backup row - when it ran, opens Settings Backup, no warning`() {
        var opened: MoreItem? = null
        show { opened = it }
        compose.onNode(hasContentDescription("Last backup, Today at ⁨" + time(at0310) + "⁩"))
            .performScrollTo().assertExists()
        compose.onNode(hasText("Back up now")).assertDoesNotExist()
        tile(MoreItem.BACKUP).performClick()
        assertThat(opened).isEqualTo(MoreItem.BACKUP)
    }

    @Test
    fun `F83_B2 A-25 backup broken - the BackupBanner style with Back up now, which does the banner's action`() {
        var opened: MoreItem? = null
        show(backup = BackupLine.Stale(3)) { opened = it }
        compose.onNode(hasContentDescription("Last backup, Last backup 3 days ago")).performScrollTo().assertExists()
        val now = hasText("Back up now") and hasClickAction() and hasAnyAncestor(hasTestTag(moreTag(MoreItem.BACKUP)))
        compose.onNode(now).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertThat(opened).isEqualTo(MoreItem.BACKUP)
    }

    @Test
    fun `F83_B2 paused (no folder or a failure) - the banner's words, and never backed up is no warning`() {
        var line by androidx.compose.runtime.mutableStateOf<BackupLine?>(BackupLine.Paused)
        compose.setContent { KalilTheme { MoreScreen(MoreUi(), line) {} } }
        compose.onNode(hasContentDescription("Last backup, Backup paused — the data on your phone is safe."))
            .performScrollTo().assertExists()
        compose.onNode(hasText("Back up now")).assertExists()
        line = BackupLine.Never
        compose.waitForIdle()
        compose.onNode(hasContentDescription("Last backup, No backup yet")).assertExists()
        compose.onNode(hasText("Back up now")).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `Hebrew RTL at 200 percent - two tiles per row, every tile and row reachable, plural days`() {
        compose.setContent { KalilTheme { MoreScreen(MoreUi(med = true), BackupLine.Stale(2)) {} } }
        val (w, kg, mv) = listOf(MoreItem.WATER, MoreItem.WEIGHT, MoreItem.MOVEMENT).map(::top)
        assertThat(kg.top).isEqualTo(w.top)
        assertThat(mv.top).isGreaterThan(w.bottom)
        assertThat(w.left).isGreaterThan(kg.left) // RTL: water at the start (right)
        listOf(
            "שתייה",
            "משקל",
            "תנועה",
            "צום",
            "האוכל שלי",
            "טיפול תרופתי",
            "שינויים",
            "נמחקו לאחרונה",
            "צומות קודמים",
            "הגדרות",
            "על קליל",
        )
            .forEach { compose.onNode(hasContentDescription(it)).performScrollTo().assertExists() }
        compose.onNode(hasContentDescription("גיבוי אחרון, הגיבוי האחרון לפני יומיים")).performScrollTo()
            .assertExists()
        compose.onNode(hasText("גבה עכשיו")).assertExists()
    }

    @Test
    fun `A-25 the view model - Today's rule over the stored settings, and the fast history rows`() {
        made = true
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") },
        )
        val vm = MoreExtrasViewModel(settings, HabitsRepository(t.db, t.dayClock), t.dayClock)
        val now = t.dayClock.nowMillis()

        fun line() = runBlocking { vm.observeBackup().first() }
        assertThat(line()).isEqualTo(BackupLine.Paused) // no folder yet: Today's banner shows too
        runBlocking { settings.setBackupFolder("content://folder") }
        assertThat(line()).isEqualTo(BackupLine.Never) // a folder, no backup yet: no warning
        runBlocking { settings.recordBackupSuccess(BackupLayer.FOLDER, now - 3 * 24 * 3_600_000L - 1) }
        assertThat(line()).isEqualTo(BackupLine.Stale(3))
        runBlocking { settings.recordBackupError("folder_unavailable") }
        assertThat(line()).isEqualTo(BackupLine.Paused)
        runBlocking { settings.recordBackupSuccess(BackupLayer.FOLDER, now - 60_000L) }
        assertThat(line()?.broken).isFalse()
    }

    private fun time(at: Long) =
        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, java.util.Locale.US).format(java.util.Date(at))
}
