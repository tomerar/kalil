package app.kalil.ui.changes

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.RowKey
import app.kalil.core.journal.Source
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeSource
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 011 T606 accept: a "changed since" row in the sheet says so, writes nothing, and „פתח“ opens the row. */
@RunWith(AndroidJUnit4::class)
class ChangesSheetUiTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val journal = ChangeJournalRepository(t.db, changes)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)

    @After fun close() = t.close()

    @Test
    fun `F62_B1 T606 a changed-since row offers Open, which opens that row`() {
        val id = runBlocking {
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("Bagel", 100.0, 250.0, 9.0, 48.0, 2.0, ItemOrigin.MANUAL)),
                    MealSlot.BREAKFAST,
                ),
            ).entryId
        }
        // Edited since, from the widget: the add can no longer be removed as it was.
        runBlocking { withContext(ChangeSource(Source.WIDGET)) { food.softDeleteMany(listOf(id)) } }
        val vm = ChangesViewModel(journal, t.dayClock)
        var opened: RowKey? = null
        compose.setContent {
            KalilTheme {
                val ui by vm.state.collectAsState()
                ui?.let { ChangesContent(it, vm, onOpenRecentlyDeleted = {}, onOpenRow = { k -> opened = k }) }
            }
        }
        compose.eventually { runCatching { compose.onNodeWithText("Remove").assertExists() }.isSuccess }
        val before = runBlocking { t.db.changeJournalDao().count() }
        // The add is the older row: its „הסר“ is refused, since the meal was deleted after it.
        val add = vm.state.value!!.rows.single { it.row.group.kind == app.kalil.core.journal.Kind.ADD }
        vm.revert(add.row.group.groupId)
        compose.eventually { runCatching { compose.onNodeWithText("Open").assertExists() }.isSuccess }
        assertThat(runBlocking { t.db.changeJournalDao().count() }).isEqualTo(before)
        compose.onNodeWithText("Open").performClick()
        assertThat(opened).isEqualTo(RowKey(JournalTables.FOOD_ENTRY, id))
    }
}
