package app.kalil.core.messages

import app.kalil.core.messages.MessageLifecycle.Companion.STALE_TTL_MS
import app.kalil.core.messages.MessageLifecycle.Row
import app.kalil.core.model.MessageState
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T432: the Claude message lifecycle (D-54, G24, B12). */
class MessageLifecycleTest {
    private val deliverAt = 1_000_000L
    private val staleProposal =
        Row(MessageState.NOTIFIED, deliverAt, proposesForEntry = true, mealChanged = true)

    private fun legalFrom(from: MessageState) =
        MessageState.entries.filter { it != from && MessageLifecycle.canMove(from, it) }

    @Test
    fun `SM-D-19 NEW to NOTIFIED to READ to ACCEPTED or DISMISSED`() {
        assertThat(MessageLifecycle.canMove(MessageState.NEW, MessageState.NOTIFIED)).isTrue()
        assertThat(MessageLifecycle.canMove(MessageState.NOTIFIED, MessageState.READ)).isTrue()
        assertThat(MessageLifecycle.canMove(MessageState.READ, MessageState.ACCEPTED)).isTrue()
        assertThat(MessageLifecycle.canMove(MessageState.READ, MessageState.DISMISSED)).isTrue()
        assertThat(MessageLifecycle.canMove(MessageState.NEW, MessageState.READ)).isTrue() // seen in the feed first
    }

    @Test
    fun `SM-D-19 closed states are final and nothing goes backwards`() {
        assertThat(legalFrom(MessageState.ACCEPTED)).isEmpty()
        assertThat(legalFrom(MessageState.DISMISSED)).isEmpty()
        assertThat(legalFrom(MessageState.EXPIRED)).isEmpty()
        assertThat(MessageLifecycle.canMove(MessageState.READ, MessageState.NOTIFIED)).isFalse()
        assertThat(MessageLifecycle.canMove(MessageState.NOTIFIED, MessageState.NEW)).isFalse()
        MessageState.entries.forEach { assertThat(MessageLifecycle.canMove(it, it)).isTrue() }
    }

    @Test
    fun `SM-D-19 every open state may expire`() {
        listOf(MessageState.NEW, MessageState.NOTIFIED, MessageState.READ).forEach {
            assertThat(MessageLifecycle.canMove(it, MessageState.EXPIRED)).isTrue()
            assertThat(MessageLifecycle.isOpen(it)).isTrue()
        }
    }

    @Test
    fun `SM-D-19 G24 an edited accept is ACCEPTED plus acceptedEdited - no new stored state`() {
        assertThat(MessageLifecycle.of(Row(MessageState.ACCEPTED, deliverAt, acceptedEdited = true)))
            .isEqualTo(MessageLifecycle.Accepted(edited = true))
        assertThat(MessageLifecycle.of(Row(MessageState.ACCEPTED, deliverAt)))
            .isEqualTo(MessageLifecycle.Accepted(edited = false))
        assertThat(MessageLifecycle.ACCEPTED_EDITED).isEqualTo("acceptedEdited")
        assertThat(MessageState.entries.map { it.name })
            .containsExactly("NEW", "NOTIFIED", "READ", "ACCEPTED", "DISMISSED", "EXPIRED").inOrder()
    }

    @Test
    fun `SM-D-19 B12 STALE is derived - an open proposal whose meal changed`() {
        assertThat(MessageLifecycle.isStale(staleProposal)).isTrue()
        assertThat(MessageLifecycle.of(staleProposal)).isEqualTo(MessageLifecycle.Open(MessageState.NOTIFIED, true))
        assertThat(MessageLifecycle.isStale(staleProposal.copy(mealChanged = false))).isFalse()
        assertThat(MessageLifecycle.isStale(staleProposal.copy(proposesForEntry = false))).isFalse()
        assertThat(MessageLifecycle.isStale(staleProposal.copy(state = MessageState.ACCEPTED))).isFalse()
    }

    @Test
    fun `SM-D-19 G24 a stale proposal expires 24 h after deliverAt, not before`() {
        assertThat(MessageLifecycle.shouldExpire(staleProposal, deliverAt + STALE_TTL_MS - 1)).isFalse()
        assertThat(MessageLifecycle.shouldExpire(staleProposal, deliverAt + STALE_TTL_MS)).isTrue()
    }

    @Test
    fun `SM-D-19 a fresh proposal stays open after 24 h, an own expiresAt still closes it`() {
        val fresh = staleProposal.copy(mealChanged = false)
        assertThat(MessageLifecycle.shouldExpire(fresh, deliverAt + 2 * STALE_TTL_MS)).isFalse()
        val withExpiry = fresh.copy(expiresAt = deliverAt + 60_000)
        assertThat(MessageLifecycle.shouldExpire(withExpiry, deliverAt + 59_999)).isFalse()
        assertThat(MessageLifecycle.shouldExpire(withExpiry, deliverAt + 60_000)).isTrue()
    }

    @Test
    fun `SM-D-19 a closed message is never expired again`() {
        listOf(MessageState.ACCEPTED, MessageState.DISMISSED, MessageState.EXPIRED).forEach {
            assertThat(MessageLifecycle.shouldExpire(staleProposal.copy(state = it, expiresAt = 0), Long.MAX_VALUE))
                .isFalse()
        }
    }

    @Test
    fun `SM-D-19 a missing row is Gone`() {
        assertThat(MessageLifecycle.of(null)).isEqualTo(MessageLifecycle.Gone)
        assertThat(MessageLifecycle.of(Row(MessageState.DISMISSED, deliverAt))).isEqualTo(MessageLifecycle.Dismissed)
        assertThat(MessageLifecycle.of(Row(MessageState.EXPIRED, deliverAt))).isEqualTo(MessageLifecycle.Expired)
    }
}
