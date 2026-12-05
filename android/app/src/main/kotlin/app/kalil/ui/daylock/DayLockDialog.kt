package app.kalil.ui.daylock

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.journal.DayLockAsks
import app.kalil.data.repo.DayStatusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * D-94 (011 T612a): asks before food goes to a closed day — `(day, then)`: [then] runs once the day is open again.
 * The app provides [DayLockViewModel.ask]; without it (previews, screen tests) the action just runs.
 */
val LocalDayLockAsk = staticCompositionLocalOf<(String, () -> Unit) -> Unit> { { _, then -> then() } }

@HiltViewModel
class DayLockViewModel
    @Inject
    constructor(
        private val asks: DayLockAsks,
        private val days: DayStatusRepository,
    ) : ViewModel() {
        val ask = asks.ask

        /** An in-app action (Add food, the camera) waiting for [day] to open. */
        fun ask(day: String, then: () -> Unit) = asks.post(DayLockAsks.Ask(day, inApp = true) { then() })

        /** 011 review R13: the activity whose navigation the in-app asks hold went away. */
        fun screenGone() = asks.dropInApp()

        private val failures = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        /** F1-07: the write „פתח והוסף“ ran again failed — a kind line in the app's snackbar, never a crash. */
        val failed: kotlinx.coroutines.flow.SharedFlow<Unit> = failures

        /**
         * „פתח והוסף“: the reopen is its own change (journaled, revertible); then the same write or screen. F1-07: a
         * write that fails for another reason (a refused save, a row gone meanwhile) rolled back in its writer; the day
         * stays open and he is told kindly. A closed day again (closed meanwhile) asks again (the writer's own ask).
         */
        @Suppress("TooGenericExceptionCaught")
        fun openAndAdd(): kotlinx.coroutines.Job? {
            val ask = asks.take() ?: return null
            return viewModelScope.launch {
                try {
                    days.reopen(ask.day)
                    ask.then()
                } catch (_: app.kalil.data.journal.DayClosedException) {
                    // asked again by the writer
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failures.tryEmit(Unit)
                }
            }
        }

        /** „ביטול“: nothing is written; what was being added stays where it came from. */
        fun cancel() = asks.cancel()
    }

/** „היום סגור. לפתוח ולהוסיף?“ — „פתח והוסף“ / „ביטול“, while a food write waits for a closed day. */
@Composable
fun DayLockDialogHost(vm: DayLockViewModel = hiltViewModel()) {
    val ask by vm.ask.collectAsStateWithLifecycle()
    if (ask == null) return
    AlertDialog(
        onDismissRequest = vm::cancel,
        modifier = Modifier.testTag(DAY_LOCK_DIALOG_TAG),
        text = { Text(stringResource(R.string.day_locked_ask)) },
        confirmButton = {
            TextButton(onClick = vm::openAndAdd) { Text(stringResource(R.string.day_locked_open_add)) }
        },
        dismissButton = { TextButton(onClick = vm::cancel) { Text(stringResource(R.string.day_locked_cancel)) } },
    )
}

const val DAY_LOCK_DIALOG_TAG = "day_lock_dialog"
