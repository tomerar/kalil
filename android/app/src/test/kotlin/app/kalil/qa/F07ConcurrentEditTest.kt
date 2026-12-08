package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.AcceptResult
import app.kalil.claude.ClaudeActions
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MessageState
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvents
import app.kalil.sync.OutboxImporter
import app.kalil.ui.edit.EditEntryViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** QA charter 3: Claude and the owner change the same meal within minutes. */
@RunWith(AndroidJUnit4::class)
class F07ConcurrentEditTest : FlowTest() {
    private val library by lazy { LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock) }

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun reset() = Dispatchers.resetMain()

    private fun actions() = ClaudeActions(t.db, food, library, t.clock)

    private fun editor(entryId: String) =
        EditEntryViewModel(SavedStateHandle(mapOf("entryId" to entryId)), food, UndoEvents(), t.dayClock)

    private suspend fun EditEntryViewModel.awaitLoaded() =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first { it.form != null } } }

    private suspend fun EditEntryViewModel.awaitDone() =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first { it.done } } }

    /**
     * QA-21: the conflict as the sheet shows it — flagged and the save finished. `conflict` and `saving = false` are
     * two state updates; with this test's Unconfined Main they run on Room's thread, so a "Keep mine" sent between
     * them found the save still running and did nothing (awaitDone timed out under load). In the app both run in
     * one main-thread pass, before the conflict dialog can be drawn.
     */
    private suspend fun EditEntryViewModel.awaitConflict(deleted: Boolean = false) = withContext(Dispatchers.Default) {
        withTimeout(10_000) { state.first { it.conflict && !it.saving && it.entryDeleted == deleted } }
    }

    private suspend fun claudeProposes(change: String): String {
        val text = """
            {"id":"c-${System.nanoTime()}","type":"CORRECTION","title":"Fix","bodyMd":"x",
             "deliverAt":"2026-11-07T13:00:00+07:00","proposedChange":$change}
        """.trimIndent()
        val m = OutboxImporter.parse(text, t.clock.millis())!!
        t.db.claudeMessageDao().upsert(m)
        return m.id
    }

    private suspend fun lunch(): String = food.log(
        FoodSource.MANUAL,
        listOf(NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)),
    )

    @Test
    fun `F07_M3 an accepted Claude item survives an edit form opened earlier (QA C3-1)`() = runTest {
        val id = lunch()
        val form = editor(id)
        form.awaitLoaded() // owner opened "Edit" on lunch
        val msg = claudeProposes(
            """{"op":"ADD_ITEM","entryId":"$id","item":{"name":"Oil (estimate)","grams":14,"kcal":120,"fatG":14}}""",
        )
        assertThat(actions().accept(msg)).isEqualTo(AcceptResult.APPLIED) // accepted from the notification
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Rice", "Oil (estimate)")

        form.onAmount(0, "150") // 200 g → 150 g: 260 → 195 kcal (live rescale)
        form.save() // the meal changed meanwhile → nothing written, the owner's draft is kept and he chooses
        form.awaitConflict()
        assertThat(form.state.value.form!!.items.single().amount).isEqualTo("150") // his typing is kept (A10)
        assertThat(form.state.value.done).isFalse()
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Rice", "Oil (estimate)")

        form.useLatest() // "Use latest": the meal as it is now, Claude's oil included
        withContext(Dispatchers.Default) {
            withTimeout(10_000) { form.state.first { !it.conflict && it.form!!.items.size == 2 } }
        }
        form.save()
        form.awaitDone()
        assertThat(t.db.claudeMessageDao().byId(msg)!!.state).isEqualTo(MessageState.ACCEPTED)
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Rice", "Oil (estimate)")
    }

    @Test
    fun `F07_M5 Keep mine - the owner's draft is saved over the newer meal, by his choice (A10)`() = runTest {
        val id = lunch()
        val form = editor(id)
        form.awaitLoaded()
        val msg = claudeProposes(
            """{"op":"ADD_ITEM","entryId":"$id","item":{"name":"Oil (estimate)","grams":14,"kcal":120,"fatG":14}}""",
        )
        actions().accept(msg)
        form.onAmount(0, "150")
        form.save()
        form.awaitConflict()

        form.keepMine()
        form.awaitDone()
        val items = food.get(id)!!.items
        assertThat(items.map { it.name }).containsExactly("Rice")
        assertThat(items.single().kcal).isEqualTo(195.0)
    }

    @Test
    fun `F07_M4 a stale UPDATE_ITEM never overwrites the owner's newer edit (QA C3-2)`() = runTest {
        val id = lunch()
        val riceId = food.get(id)!!.items.single().id
        hours(0.5)
        // Claude reviewed at :00 and proposes 180 g / 234 kcal for the rice it saw (200 g).
        val msg = claudeProposes(
            """{"op":"UPDATE_ITEM","entryId":"$id","itemId":"$riceId",
               "item":{"name":"Rice","grams":180,"kcal":234,"proteinG":4.5,"carbsG":50,"fatG":1}}""",
        )
        hours(0.1)
        // Minutes later the owner corrects the rice himself: 120 g / 156 kcal (same item id is kept).
        val form = editor(id)
        form.awaitLoaded()
        form.onAmount(0, "120") // 156 kcal
        form.save()
        form.awaitDone()
        assertThat(food.get(id)!!.items.single().kcal).isEqualTo(156.0)

        // Then he taps Accept on the (older) notification, which still shows Claude's old diff.
        val r = actions().accept(msg)
        // Expected: recognised as stale (the item changed after Claude saw it) → review in the feed.
        assertThat(r).isNotEqualTo(AcceptResult.APPLIED)
        assertThat(food.get(id)!!.items.single().kcal).isEqualTo(156.0)
    }

    @Test
    fun `F07_M4 a correction for a meal deleted meanwhile says the meal is gone, not changed`() = runTest {
        val id = lunch()
        hours(0.5)
        val msg =
            claudeProposes(
                """{"op":"ADD_ITEM","entryId":"$id","item":{"name":"Oil","grams":14,"kcal":120,"fatG":14}}""",
            )
        food.softDelete(id)
        assertThat(actions().accept(msg)).isEqualTo(AcceptResult.ENTRY_GONE)
    }

    private suspend fun claudeProposesBasedOn(change: String, entryId: String, entryUpdatedAt: Long): String {
        val text = """
            {"id":"c-${System.nanoTime()}","type":"CORRECTION","title":"Fix","bodyMd":"x",
             "deliverAt":"2026-11-07T13:00:00+07:00","proposedChange":$change,
             "basedOn":{"entryId":"$entryId","entryUpdatedAt":$entryUpdatedAt}}
        """.trimIndent()
        val m = OutboxImporter.parse(text, t.clock.millis())!!
        t.db.claudeMessageDao().upsert(m)
        return m.id
    }

    @Test
    fun `F07_M6 basedOn matches the meal - applied even right after an edit (A3)`() = runTest {
        val id = lunch()
        hours(0.5)
        val e = food.get(id)!!
        food.save(e.entry, e.items.map { it.copy(grams = 150.0) }) // edited at 13:30
        hours(0.25) // Claude read the 13:30 version and refers to it exactly
        val msg = claudeProposesBasedOn(
            """{"op":"ADD_ITEM","entryId":"$id","item":{"name":"Oil","grams":14,"kcal":120,"fatG":14}}""",
            id,
            food.get(id)!!.entry.updatedAt,
        )
        assertThat(actions().accept(msg)).isEqualTo(AcceptResult.APPLIED)
    }

    @Test
    fun `F07_M7 basedOn differs - stale even hours later (A3)`() = runTest {
        val id = lunch()
        val seen = food.get(id)!!.entry.updatedAt
        hours(3)
        val e = food.get(id)!!
        food.save(e.entry, e.items.map { it.copy(grams = 150.0) })
        hours(3)
        val msg = claudeProposesBasedOn(
            """{"op":"ADD_ITEM","entryId":"$id","item":{"name":"Oil","grams":14,"kcal":120,"fatG":14}}""",
            id,
            seen,
        )
        assertThat(actions().accept(msg)).isEqualTo(AcceptResult.STALE)
    }

    @Test
    fun `F83_M1 014 T681 the stale line - the Accept rule, with the time Claude's data was from`() = runTest {
        val id = lunch()
        val seen = food.get(id)!!.entry.updatedAt
        val change = """{"op":"ADD_ITEM","entryId":"$id","item":{"name":"Oil","grams":14,"kcal":120,"fatG":14}}"""
        val fresh = claudeProposesBasedOn(change, id, seen)
        assertThat(actions().staleSince(t.db.claudeMessageDao().byId(fresh)!!)).isNull()
        hours(1)
        val e = food.get(id)!!
        food.save(e.entry, e.items.map { it.copy(grams = 150.0) })
        val old = claudeProposesBasedOn(change, id, seen)
        assertThat(actions().staleSince(t.db.claudeMessageDao().byId(old)!!)).isEqualTo(seen)
        // a message with no proposal is never stale
        assertThat(actions().staleSince(t.db.claudeMessageDao().byId(fresh)!!.copy(proposedChangeJson = null)))
            .isNull()
    }

    @Test
    fun `F07_M5 meal deleted while editing - Keep mine brings it back with the draft (SM-F-11)`() = runTest {
        val id = lunch()
        val form = editor(id)
        form.awaitLoaded()
        food.softDelete(id) // deleted elsewhere (another screen, a restore)
        form.onAmount(0, "150")
        form.save()
        form.awaitConflict(deleted = true)
        form.keepMine()
        form.awaitDone()
        val live = t.db.foodEntryDao().all().filter { it.deletedAt == null }
        assertThat(live.map { it.id }).containsExactly(id) // the same meal, on its own day — not a new one
        assertThat(food.get(id)!!.items.single().kcal).isEqualTo(195.0)
    }
}
