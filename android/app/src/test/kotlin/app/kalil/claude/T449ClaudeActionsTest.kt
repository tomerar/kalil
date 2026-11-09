package app.kalil.claude

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MessageFeedback
import app.kalil.core.model.MessageState
import app.kalil.core.model.MessageType
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.HighWaterMark
import app.kalil.data.repo.WriteClock
import app.kalil.food.LibraryRepository
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T449 re-review #1: owner reactions to Claude messages (NEW-06, NEW-07 / SM-D-19, SM-D-13). Each was reproduced
 * against the unfixed code first.
 */
@RunWith(AndroidJUnit4::class)
class T449ClaudeActionsTest : FlowTest() {
    private val dao get() = t.db.claudeMessageDao()

    /** Runs once, inside the reaction's first WriteClock stamp: between its read and its write (a race, made exact). */
    private var meanwhile: (suspend () -> Unit)? = null

    private fun actions(): ClaudeActions {
        val clock = WriteClock(
            t.dayClock,
            HighWaterMark {
                meanwhile?.invoke()
                meanwhile = null
                Long.MIN_VALUE
            },
        )
        val food = FoodRepository(t.db, t.dayClock, writeClock = clock)
        return ClaudeActions(t.db, food, LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock), t.clock)
    }

    private fun message(
        state: MessageState = MessageState.NEW,
        updatedAt: Long = t.clock.millis(),
        json: String? = null,
    ) = ClaudeMessageEntity(
        id = "m1",
        createdAt = t.clock.millis(),
        updatedAt = updatedAt,
        remoteId = "r1",
        type = MessageType.CORRECTION,
        title = "Lunch",
        bodyMd = "Oil?",
        deliverAt = t.clock.millis(),
        dedupeKey = "k1",
        proposedChangeJson = json,
        state = state,
    )

    @Test
    fun `NEW-07 SM-D-19 an expired message can't be dismissed - closed states are final`() = runTest {
        dao.upsert(message(MessageState.EXPIRED))
        actions().dismiss("m1")
        assertThat(dao.byId("m1")!!.state).isEqualTo(MessageState.EXPIRED)
        actions().opened("m1")
        actions().feedback("m1", MessageFeedback.UP) // a thumb on a closed message is kept; the state is not
        val m = dao.byId("m1")!!
        assertThat(m.state).isEqualTo(MessageState.EXPIRED)
        assertThat(m.feedback).isEqualTo(MessageFeedback.UP)
    }

    @Test
    fun `NEW-07 guard - an open message is dismissed, an accepted one stays accepted`() = runTest {
        dao.upsert(message(MessageState.READ))
        actions().dismiss("m1")
        assertThat(dao.byId("m1")!!.state).isEqualTo(MessageState.DISMISSED)
        dao.upsert(message(MessageState.ACCEPTED))
        actions().dismiss("m1")
        assertThat(dao.byId("m1")!!.state).isEqualTo(MessageState.ACCEPTED)
    }

    @Test
    fun `SM-D-13 a reaction never overwrites a column written meanwhile`() = runTest {
        dao.upsert(message(MessageState.NEW))
        val actions = actions()
        // The notifier posts the message while the reply is being saved (its own single-column UPDATE).
        meanwhile = { dao.markNotified("m1", t.clock.millis(), t.clock.millis() + 1) }
        actions.reply("m1", "Yes, olive oil")
        val m = dao.byId("m1")!!
        assertThat(m.replyText).isEqualTo("Yes, olive oil")
        assertThat(m.notifiedAt).isNotNull() // not lost to a whole-row write of the row read before
        assertThat(m.state).isEqualTo(MessageState.READ)
    }

    @Test
    fun `SM-D-13 a reaction never brings back a message a restore removed`() = runTest {
        dao.upsert(message(MessageState.NEW))
        val actions = actions()
        meanwhile = { dao.clear() } // a Replace restore without this message runs meanwhile
        actions.feedback("m1", MessageFeedback.UP)
        assertThat(dao.byId("m1")).isNull()
    }

    @Test
    fun `NEW-06 the entry-gone expiry is stamped by the WriteClock - it is always pushed`() = runTest {
        val later = t.clock.millis() + 60 * 60_000L // stamped when the phone's clock was an hour ahead
        val json = """{"op":"ADD_ITEM","entryId":"gone","item":{"name":"Olive oil","grams":5,"kcal":40}}"""
        dao.upsert(message(MessageState.READ, updatedAt = later, json = json))
        assertThat(actions().accept("m1")).isEqualTo(AcceptResult.ENTRY_GONE)
        val m = dao.byId("m1")!!
        assertThat(m.state).isEqualTo(MessageState.EXPIRED)
        assertThat(m.updatedAt).isGreaterThan(later) // "updatedAt > lastPushed" still sees it (B1)
    }
}
