package app.kalil.ui.today

import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.food.collectLatestWhileResumed
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * T404 G20: an Undo snackbar lasts 6 s; with TalkBack on it stays until dismissed or acted on; a new action replaces
 * the shown one. Virtual time on the snackbar's state (what the host shows is [SnackbarHostState.currentSnackbarData]).
 */
class G20UndoSnackbarTest {
    /** repeatOnLifecycle runs on Main: runTest adopts this dispatcher's scheduler. */
    @Before fun main() = kotlinx.coroutines.Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = kotlinx.coroutines.Dispatchers.resetMain()

    @Test
    fun `F23_G2 T404 G20 an Undo snackbar lasts 6 s`() = runTest {
        val host = SnackbarHostState()
        val undone = async { host.showUndo("Meal deleted", "Undo", talkBack = false) }
        advanceTimeBy(5_900)
        assertThat(host.currentSnackbarData?.visuals?.message).isEqualTo("Meal deleted")
        advanceTimeBy(200)
        runCurrent()
        assertThat(host.currentSnackbarData).isNull()
        assertThat(undone.await()).isFalse()
    }

    @Test
    fun `F23_U2 T404 G20 with TalkBack on it stays until Undo is tapped`() = runTest {
        val host = SnackbarHostState()
        val undone = async { host.showUndo("Meal deleted", "Undo", talkBack = true) }
        advanceTimeBy(10 * 60_000)
        val shown = host.currentSnackbarData!!
        assertThat(shown.visuals.withDismissAction).isTrue() // he can close it without undoing
        shown.performAction()
        assertThat(undone.await()).isTrue()
    }

    @Test
    fun `F23_U2 T404 G20 with TalkBack on, closing it keeps the change`() = runTest {
        val host = SnackbarHostState()
        val undone = async { host.showUndo("Meal deleted", "Undo", talkBack = true) }
        advanceTimeBy(60_000)
        host.currentSnackbarData!!.dismiss()
        assertThat(undone.await()).isFalse()
    }

    @Test
    fun `F23_M1 T404 G20 a new action replaces the shown snackbar`() = runTest {
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }
        owner.registry.currentState = Lifecycle.State.RESUMED
        val host = SnackbarHostState()
        val events = UndoEvents()
        backgroundScope.launch {
            events.flow.collectLatestWhileResumed(owner.lifecycle) { e ->
                host.showUndo("Deleted ${e.entryId}", "Undo", talkBack = true)
            }
        }
        events.emit(UndoEvent.Deleted("a"))
        runCurrent()
        assertThat(host.currentSnackbarData?.visuals?.message).isEqualTo("Deleted a")
        events.emit(UndoEvent.Deleted("b"))
        runCurrent()
        assertThat(host.currentSnackbarData?.visuals?.message).isEqualTo("Deleted b")
    }
}
