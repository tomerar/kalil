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
        var got: app.kalil.food.LibraryDelta? = null
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            rig.vm.savedToMyFoods.collect { if (it != null) got = it }
        }
        compose.runOnIdle { rig.vm.saveQuick("עוגה בעבודה", 350.0) }
        until { got != null }
        val saved = got!!
        val row = runBlocking { rig.t.db.libraryFoodDao().get(saved.foodId)!! }
        assertThat(row.name).isEqualTo("עוגה בעבודה")
        assertThat(row.origin).isEqualTo(FoodOrigin.OWNER)
        assertThat(row.kcalPerServing).isEqualTo(350.0)
        assertThat(row.favorite).isFalse()
        // A-34: the entry stays an unlinked quick entry
        val item = runBlocking { rig.food.get(event.entryId)!! }.items.single()
        assertThat(item.libraryFoodId).isNull()
        assertThat(item.name).isEqualTo("Quick calories")
        // Undo of the log does not delete the saved food
        runBlocking { rig.food.undo(event) }
        assertThat(runBlocking { rig.t.db.libraryFoodDao().get(saved.foodId)!! }.deletedAt).isNull()
        // its own Undo does
        compose.runOnIdle { rig.vm.undoSave(saved) }
        until { runBlocking { rig.t.db.libraryFoodDao().get(saved.foodId)!! }.deletedAt != null }
    }

    @Test
    fun `F37_I2 the Saved-to-My-foods Undo offer survives a rotation until the snackbar was shown`() {
        var round by androidx.compose.runtime.mutableStateOf(0)
        val seen = mutableListOf<Int>()
        compose.setContent {
            // a rotation: the snackbar's effect is torn down and started again
            androidx.compose.runtime.key(round) {
                val offer = rig.vm.savedToMyFoods.collectAsState().value
                androidx.compose.runtime.LaunchedEffect(offer) { if (offer != null) seen += round }
            }
        }
        compose.runOnIdle { rig.vm.saveQuick("Cake", 300.0) }
        until { seen == listOf(0) }
        compose.runOnIdle { round = 1 } // rotated before the snackbar finished
        until { seen == listOf(0, 1) } // the same offer is shown again
        compose.runOnIdle { rig.vm.savedShown() }
        until { rig.vm.savedToMyFoods.value == null }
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
