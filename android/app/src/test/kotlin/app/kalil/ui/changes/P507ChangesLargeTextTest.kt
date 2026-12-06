package app.kalil.ui.changes

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** P5-07 (BUG-084): the „שינויים“ sheet at 200 % Hebrew — real text measuring (native graphics). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
class P507ChangesLargeTextTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val journal = ChangeJournalRepository(t.db, changes)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)

    /** QA-23: every view model this test builds, stopped before the database closes (TestDbCloseTest). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made)
        t.close()
    }

    private fun lines(text: String, substring: Boolean = false): Int {
        val out = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
        return out.single().lineCount
    }

    @Test
    fun `BUG-084 P5-07 at 200 percent Hebrew a row's sentence keeps its width beside a long button`() {
        val rice = runBlocking {
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("Rice", 100.0, 180.0, 5.0, 5.0, 5.0, ItemOrigin.MANUAL)),
                    MealSlot.LUNCH,
                ),
            ).entryId
        }
        runBlocking {
            val e = food.get(rice)!!
            food.saveIfUnchanged(
                rice,
                e.entry.updatedAt,
                EntryEdit(MealSlot.LUNCH, listOf(e.items.single().copy(kcal = 260.0))),
            )
        }
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
        compose.setContent {
            KalilTheme {
                val ui by vm.state.collectAsState()
                ui?.let { ChangesContent(it, vm, onOpenRecentlyDeleted = {}) }
            }
        }
        val edit = "(היה "
        compose.eventually { runCatching { compose.onNodeWithText(edit, substring = true).assertExists() }.isSuccess }
        // Beside „החזר ל-180 קק״ל“ the sentence „עודכן: Rice · 260 קק״ל (היה 180)“ took six lines.
        assertWithMessage("the edit's sentence").that(lines(edit, substring = true)).isAtMost(2)
        assertWithMessage("the filters").that(lines("רק מחיקות")).isEqualTo(1)
    }
}
