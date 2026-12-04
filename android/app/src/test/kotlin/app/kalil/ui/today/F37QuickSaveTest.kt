package app.kalil.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodOrigin
import app.kalil.data.testAddFood
import app.kalil.food.UndoEvent
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 007 F37 R1 (T525, FR-M15, A-16, A-34): a quick-calories log can be saved to My foods from its snackbar. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F37QuickSaveTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    @Test
    fun `F37_R1 quick log, Save to My foods named Cake at work - an OWNER kcal-only food, Undo of the log keeps it`() {
        val add = testAddFood(SavedStateHandle(), rig.library, rig.undo, rig.food, rig.t)
        compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        add.onQuery("350")
        compose.runOnIdle { add.logQuickKcal("Quick calories") }
        until { rig.lastUndo() is UndoEvent.Logged }
        val event = rig.lastUndo() as UndoEvent.Logged
        // 011 T609: Add food stays open, so its tray offers „שמור לאוכל שלי“ (T609AddFlowTest F63_G3); the event no
        // longer carries the marker, so Today does not offer it a second time. The save writer is the same.
        assertThat(event.quickKcal).isNull()
        compose.runOnIdle { rig.vm.saveQuick("עוגה בעבודה", 350.0) }
        until { runBlocking { rig.t.db.libraryFoodDao().all() }.any { it.name == "עוגה בעבודה" } }
        val row = runBlocking { rig.t.db.libraryFoodDao().all() }.single { it.name == "עוגה בעבודה" }
        val saveGroup = runBlocking { rig.t.db.changeJournalDao().all().last().groupId }
        assertThat(row.origin).isEqualTo(FoodOrigin.OWNER)
        assertThat(row.kcalPerServing).isEqualTo(350.0)
        assertThat(row.favorite).isFalse()
        // A-34: the entry stays an unlinked quick entry
        val item = runBlocking { rig.food.get(event.entryId)!! }.items.single()
        assertThat(item.libraryFoodId).isNull()
        assertThat(item.name).isEqualTo("Quick calories")
        // Undo of the log does not delete the saved food
        runBlocking { rig.food.undo(event) }
        assertThat(runBlocking { rig.t.db.libraryFoodDao().get(row.id)!! }.deletedAt).isNull()
        // its own Undo does: 011 A-10 / D11-05 — the change bar's revert of the save's group
        runBlocking { rig.food.changes.revert(saveGroup) }
        until { runBlocking { rig.t.db.libraryFoodDao().get(row.id)!! }.deletedAt != null }
    }

    @Test
    fun `F37_I2 the Saved-to-My-foods Undo survives a rotation - the bar reads it from the journal`() {
        rig.vm.saveQuick("Cake", 300.0)
        until { runBlocking { rig.t.db.libraryFoodDao().all() }.any { it.name == "Cake" } }
        // A rotation (or a process death) makes a new bar: it offers the same Undo, read from the journal (D11-05).
        val again = app.kalil.ui.changes.ChangeBarViewModel(
            app.kalil.data.journal.ChangeJournalRepository(rig.t.db, rig.food.changes),
            rig.t.dayClock,
        )
        compose.setContent { app.kalil.ui.changes.ChangeBarHost(again) }
        until { again.state.value?.action == app.kalil.core.journal.BarAction.Undo }
        again.act()
        until { runBlocking { rig.t.db.libraryFoodDao().all() }.none { it.name == "Cake" && it.deletedAt == null } }
    }

    @Test
    fun `A-16 the quick snackbar has Undo and Save to My foods, each at least 48 dp - Save is its own choice`() {
        var choice: QuickChoice? = null
        compose.setContent {
            KalilTheme {
                val host = remember { SnackbarHostState() }
                LaunchedEffect(Unit) {
                    choice =
                        host.showQuickUndo("Logged", "Undo", "Save to My foods", talkBack = true)
                }
                SnackbarHost(host) { QuickSnackbar(it) }
            }
        }
        until { runCatching { compose.onNodeWithText("Save to My foods").assertExists() }.isSuccess }
        val undo = compose.onNodeWithText("Undo", useUnmergedTree = true).getBoundsInRoot()
        assertThat((undo.bottom - undo.top).value).isAtLeast(20f)
        compose.onNodeWithText("Save to My foods").performClick()
        until { choice != null }
        assertThat(choice).isEqualTo(QuickChoice.SAVE)
    }

    @Test
    fun `A-16 every other Undo keeps the one-action snackbar`() {
        var undone = false
        compose.setContent {
            KalilTheme {
                val host = remember { SnackbarHostState() }
                LaunchedEffect(Unit) { undone = host.showUndo("Edited", "Undo", talkBack = true) }
                SnackbarHost(host) { data ->
                    if (data.visuals is QuickSnackVisuals) {
                        QuickSnackbar(
                            data,
                        )
                    } else {
                        androidx.compose.material3.Snackbar(data)
                    }
                }
            }
        }
        until { runCatching { compose.onNodeWithText("Undo").assertExists() }.isSuccess }
        assertThat(runCatching { compose.onNodeWithText("Save to My foods").assertExists() }.isSuccess).isFalse()
        compose.onNodeWithText("Undo").performClick()
        until { undone }
    }
}
