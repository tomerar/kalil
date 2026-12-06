package app.kalil.food

import app.kalil.data.journal.DayClosedException
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.SnapRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * F1-02 (H2-1): a captured photo becomes a pending entry (the one snap writer, 008 FR-E21) and leaves
 * `cache/capture/` only once that entry is written. On a closed day (D-94) the copy is removed again and the ask
 * re-runs this whole step from [source]: „ביטול“ leaves the photo where it came from, „פתח והוסף“ writes it once.
 * Null = the photo could not be read (nothing written). [onLogged] runs after the write, also after a reopen.
 */
suspend fun FoodRepository.snapPhoto(
    store: PhotoStore,
    source: File,
    request: (photoPath: String) -> SnapRequest,
    onLogged: suspend (LogOutcome.Logged) -> Unit,
): LogOutcome? {
    val path = runCatching { store.copyIn(source) }.getOrNull() ?: return null
    val out = try {
        snap(request(path))
    } catch (e: DayClosedException) {
        // Replace the writer's ask before anything suspends, so its plain re-run (with this copy) is never shown.
        changes.dayLockAsks.instead(e) { snapPhoto(store, source, request, onLogged) }
        dropCopy(store, path)
        throw e
    }
    if (out is LogOutcome.Logged) {
        withContext(Dispatchers.IO) { source.delete() }
        onLogged(out)
    } else {
        dropCopy(store, path) // already logged (its own photo) or refused: the copy is not used
    }
    return out
}

private suspend fun dropCopy(store: PhotoStore, path: String) = withContext(Dispatchers.IO) {
    store.file(path)?.delete()
}
