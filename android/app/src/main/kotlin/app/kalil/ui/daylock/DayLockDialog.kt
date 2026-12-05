package app.kalil.ui.daylock

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
 * D-94 (011 T612a): the app's [DayLockViewModel], which asks before food goes to a closed day ([rememberDayLockAsk]);
 * null in previews and screen tests, where the action just runs.
 */
val LocalDayLockHost = staticCompositionLocalOf<DayLockViewModel?> { null }

/**
 * F1-19 (H2-4): an in-app ask of [kind] that stays through a rotation — `(day, key)` asks; once the day is open,
 * [run] of the screen showing *then* gets `key` (what was tapped). Without the app's host the action just runs.
 */
@Composable
fun rememberDayLockAsk(kind: String, run: (String) -> Unit): (String, String) -> Unit {
    val host = LocalDayLockHost.current
    val current by rememberUpdatedState(run)
    if (host != null) {
        DisposableEffect(host, kind) {
            val handler: (String) -> Unit = { current(it) }
            host.bind(kind, handler)
            onDispose { host.unbind(kind, handler) }
        }
    }
    return remember(host, kind) {
        if (host == null) { _, key -> current(key) } else { day, key -> host.ask(day, kind, key) }
    }
}

@HiltViewModel
class DayLockViewModel
    @Inject
    constructor(
        private val asks: DayLockAsks,
        private val days: DayStatusRepository,
    ) : ViewModel() {
        val ask = asks.ask

        /** 011 review R13: the activity whose navigation the in-app asks hold went away. */
        fun screenGone() = asks.dropInApp()

        private val bound = java.util.concurrent.ConcurrentHashMap<String, (String) -> Unit>()

        /**
         * An in-app action (Add food, the camera) waiting for [day] to open. F1-19: run, once answered, by the screen
         * bound to [kind] then (never a lambda of a screen that went away). F1-37 (H2-8): with no such screen showing,
         * nothing is added and he is told so ([failed]) — never a silent no-op.
         */
        fun ask(day: String, kind: String, key: String) =
            asks.post(
                DayLockAsks.Ask(day, inApp = true, key = "$kind:$key") {
                    (bound[kind] ?: error("no screen shows $kind")).invoke(key)
                },
            )

        /** F1-19: the screen showing runs [kind]'s asks ([rememberDayLockAsk]). */
        fun bind(kind: String, handler: (String) -> Unit) {
            bound[kind] = handler
        }

        fun unbind(kind: String, handler: (String) -> Unit) {
            bound.remove(kind, handler)
        }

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

/**
 * „שבת · 7.11 סגור. לפתוח אותו ולהוסיף?“ — „פתח והוסף“ / „ביטול“, while a food write waits for a closed day. F1-37
 * (H2-9): the question names its day (weekday and date) — „היום סגור“ alone read as „today is closed“, and an ask for
 * an earlier day (Claude, a notification) would reopen a day he can't see.
 */
@Composable
fun DayLockDialogHost(vm: DayLockViewModel = hiltViewModel()) {
    val ask by vm.ask.collectAsStateWithLifecycle()
    val day = ask?.day ?: return
    AlertDialog(
        onDismissRequest = vm::cancel,
        modifier = Modifier.testTag(DAY_LOCK_DIALOG_TAG),
        text = { Text(stringResource(R.string.day_locked_ask, askedDay(day))) },
        confirmButton = {
            TextButton(onClick = vm::openAndAdd) { Text(stringResource(R.string.day_locked_open_add)) }
        },
        dismissButton = { TextButton(onClick = vm::cancel) { Text(stringResource(R.string.day_locked_cancel)) } },
    )
}

/** The asked day as „שבת · 7.11“ (the weekday always: „היום“ would be ambiguous here). */
@Composable
private fun askedDay(day: String): String {
    val date = runCatching { java.time.LocalDate.parse(day) }.getOrNull() ?: return day
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return stringResource(
        R.string.day_with_date,
        date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale),
        date.format(java.time.format.DateTimeFormatter.ofPattern("d.M", locale)),
    )
}

const val DAY_LOCK_DIALOG_TAG = "day_lock_dialog"
