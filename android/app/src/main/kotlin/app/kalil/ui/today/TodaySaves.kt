package app.kalil.ui.today

import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryDelta
import app.kalil.food.LibraryRepository
import app.kalil.food.OwnerSave
import app.kalil.food.SaveMode
import app.kalil.ui.library.ClashAnswer
import app.kalil.ui.library.ClashPrompt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 007 T520 / T525 (FR-M11, FR-M12, FR-M15, A-9): the saves to My foods Today starts — the selection's „שמור לאוכל
 * שלי“ (a meal stays starred, 1.5.0) and the quick-calories snackbar's. Both go through the one writer; a taken name
 * asks „עדכן אותו / שמור כחדש“ first (nothing is written while it shows).
 */
class TodaySaves(
    private val library: LibraryRepository,
    private val scope: CoroutineScope,
    private val onSelectionSaved: () -> Unit,
) {
    private val pending = MutableStateFlow<SelectionClash?>(null)
    val clash: StateFlow<SelectionClash?> = pending

    private val savedOffer = MutableStateFlow<LibraryDelta?>(null)

    /**
     * A quick entry saved — „נשמר לאוכל שלי · בטל“ (its own Undo, A-8 / F37 R1). Review R12: state, not an event, so
     * a rotation while the snackbar shows offers it again; [shown] clears it once the snackbar finished.
     */
    val saved: StateFlow<LibraryDelta?> = savedOffer

    fun shown() {
        savedOffer.value = null
    }

    suspend fun selection(name: String, items: List<LibraryComponent>) =
        ask(OwnerSave(name.trim(), items, star = items.size > 1), quick = false)

    /** FR-M15: a kcal-only food named [name]; the logged entry is not changed (A-34). */
    fun quick(name: String, kcal: Double) = scope.launch {
        val n = name.trim().takeIf { it.isNotEmpty() } ?: return@launch
        ask(OwnerSave(n, listOf(LibraryComponent(n, null, kcal, 0.0, 0.0, 0.0))), quick = true)
    }

    fun answer(answer: ClashAnswer) = scope.launch {
        val p = pending.value ?: return@launch
        pending.value = null
        val mode = when (answer) {
            ClashAnswer.CANCEL -> return@launch
            ClashAnswer.UPDATE -> if (p.prompt.canUpdate) SaveMode.Update(p.prompt.rowId) else return@launch
            ClashAnswer.NEW -> SaveMode.New
        }
        write(p.save.copy(mode = mode), p.quick)
    }

    /** Undo of a quick save: the new food goes, an updated one gets its values back. */
    fun undo(delta: LibraryDelta) = scope.launch { library.revertSave(delta) }

    private suspend fun ask(save: OwnerSave, quick: Boolean) {
        val c = library.clash(save.name, save.shape)
        if (c == null) {
            write(save, quick)
        } else {
            pending.value = SelectionClash(ClashPrompt(c.row.name, c.canUpdate, c.row.id), save, quick)
        }
    }

    private suspend fun write(save: OwnerSave, quick: Boolean) {
        val delta = library.saveOwner(save) ?: return
        if (quick) savedOffer.value = delta else onSelectionSaved()
    }
}
