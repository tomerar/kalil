package app.kalil.core.messages

import app.kalil.core.model.MessageOutcome
import app.kalil.core.model.MessagePriority
import app.kalil.core.model.MessageType
import app.kalil.core.model.NotificationIntensity
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** T052: delivery rules (contracts/data-repo-layout.md › Delivery rules, FR-083, FR-086). Bangkok time. */
class MessageDeliveryPolicyTest {
    private val zone = ZoneId.of("Asia/Bangkok")
    private val config = DeliveryConfig(zone = zone)
    private val min = 60_000L
    private val hour = 60 * min

    private fun at(h: Int, m: Int = 0, day: Int = 7) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()

    private fun msg(
        id: String,
        deliverAt: Long,
        type: MessageType = MessageType.NUDGE,
        expiresAt: Long? = null,
        dedupeKey: String = id,
        createdAt: Long = deliverAt - 10 * min,
        priority: MessagePriority = MessagePriority.NORMAL,
        notifiedAt: Long? = null,
    ) = PendingMessage(id, type, priority, deliverAt, expiresAt, dedupeKey, createdAt, notifiedAt)

    private fun plan(
        messages: List<PendingMessage>,
        now: Long,
        sent: List<Long> = emptyList(),
        cfg: DeliveryConfig = config,
    ) =
        MessageDeliveryPolicy.plan(messages, sent, now, cfg)

    @Test
    fun `not before deliverAt - wake up exactly then`() {
        val p = plan(listOf(msg("a", at(18, 45))), now = at(14, 5))
        assertThat(p.notify).isEmpty()
        assertThat(p.nextWakeAt).isEqualTo(at(18, 45))
        assertThat(plan(listOf(msg("a", at(18, 45))), now = at(18, 45)).notify).containsExactly(Notify.Single("a"))
    }

    @Test
    fun `F07_E2 dropped after expiresAt, also while held`() {
        val p = plan(listOf(msg("a", at(14), expiresAt = at(15))), now = at(15))
        assertThat(p.notify).isEmpty()
        assertThat(p.expired).containsExactly("a")
    }

    @Test
    fun `F07_E1 quiet hours hold messages until 07 00 - nothing wakes the owner`() {
        val alert = msg("a", at(23, 30), type = MessageType.ALERT, priority = MessagePriority.HIGH)
        val p = plan(listOf(alert), now = at(23, 30))
        assertThat(p.notify).isEmpty()
        assertThat(p.nextWakeAt).isEqualTo(at(7, day = 8))
        assertThat(plan(listOf(alert), now = at(7, day = 8)).notify).containsExactly(Notify.Single("a"))
    }

    @Test
    fun `F07_E2 a held message that expires during the night is dropped, not shown in the morning`() {
        val p = plan(listOf(msg("a", at(23, 30), expiresAt = at(4, day = 8))), now = at(7, day = 8))
        assertThat(p.notify).isEmpty()
        assertThat(p.expired).containsExactly("a")
    }

    @Test
    fun `F07_E1 SUMMARY at 23 00 is always pushed - quiet hours and the limit don't apply`() {
        val sent = (1..6).map { at(22, 10 + it) }
        val p = plan(listOf(msg("s", at(23), type = MessageType.SUMMARY)), now = at(23), sent = sent)
        assertThat(p.notify).containsExactly(Notify.Single("s"))
    }

    @Test
    fun `F07_E1 hourly limit 6 - a bundle counts as one notification`() {
        val sent = (1..5).map { at(12, 20 + it) }
        val p = plan((1..3).map { msg("m$it", at(13)) }, now = at(13), sent = sent)
        assertThat(p.notify).containsExactly(Notify.Bundle(listOf("m1", "m2", "m3")))
    }

    @Test
    fun `F07_E1 eight messages in one hour - 6 notifications, the rest wait and go out as one bundle`() {
        val messages = (0 until 8).map { msg("m$it", at(13, it * 7)) } // 7 min apart: no 5-min bundling
        val shown = simulate(messages, from = at(13), until = at(15))
        assertThat(shown.filter { it.first < at(14) }.map { it.second })
            .containsExactlyElementsIn((0 until 6).map { Notify.Single("m$it") }).inOrder()
        // The rolling hour frees up at 14:00 (first notification 13:00): the two held ones as one bundle.
        assertThat(shown.drop(6)).containsExactly(at(14) to Notify.Bundle(listOf("m6", "m7")))
    }

    /** Runs the policy like the notifier does: at every wake-up, notify, record, sleep until nextWakeAt. */
    private fun simulate(messages: List<PendingMessage>, from: Long, until: Long): List<Pair<Long, Notify>> {
        val shown = mutableListOf<Pair<Long, Notify>>()
        val notifiedAt = mutableMapOf<String, Long>()
        var now = from
        repeat(MAX_WAKEUPS) {
            if (now >= until) return shown
            val pending = messages.map { m -> notifiedAt[m.id]?.let { m.copy(notifiedAt = it) } ?: m }
            val p = plan(pending, now = now, sent = shown.map { it.first })
            p.notify.forEach { n ->
                shown += now to n
                val ids = when (n) {
                    is Notify.Single -> listOf(n.id)
                    is Notify.Bundle -> n.ids
                }
                ids.forEach { notifiedAt[it] = now }
            }
            val next = p.nextWakeAt ?: return shown
            check(next > now) { "wake-up does not move forward at $now" }
            now = next
        }
        error("more than $MAX_WAKEUPS wake-ups")
    }

    @Test
    fun `limit already reached - held until the hour frees up, then one bundle`() {
        val sent = (0..5).map { at(12, 10 + it) }
        val due = listOf(msg("a", at(12, 40)), msg("b", at(12, 41)))
        val p = plan(due, now = at(12, 45), sent = sent)
        assertThat(p.notify).isEmpty()
        assertThat(p.nextWakeAt).isEqualTo(at(13, 10))
        assertThat(plan(due, now = at(13, 10), sent = sent).notify).containsExactly(Notify.Bundle(listOf("a", "b")))
    }

    @Test
    fun `limit is configurable 1 to 10 and scaled by intensity`() {
        assertThat(DeliveryConfig(zone = zone, hourlyLimit = 0).effectiveLimit).isEqualTo(1)
        assertThat(DeliveryConfig(zone = zone, hourlyLimit = 12).effectiveLimit).isEqualTo(10)
        assertThat(DeliveryConfig(zone = zone).effectiveLimit).isEqualTo(6) // default Intense
        assertThat(DeliveryConfig(zone = zone, intensity = NotificationIntensity.NORMAL).effectiveLimit).isEqualTo(4)
        assertThat(DeliveryConfig(zone = zone, intensity = NotificationIntensity.CALM).effectiveLimit).isEqualTo(2)
        val calm = DeliveryConfig(zone = zone, intensity = NotificationIntensity.CALM)
        val p = plan(listOf(msg("a", at(13))), now = at(13), sent = listOf(at(12, 30), at(12, 40)), cfg = calm)
        assertThat(p.notify).isEmpty()
        assertThat(p.nextWakeAt).isEqualTo(at(13, 30))
    }

    @Test
    fun `F07_E2 same dedupeKey within 24 h - only the newest is kept`() {
        val old = msg("old", at(13), dedupeKey = "water", createdAt = at(12))
        val new = msg("new", at(13, 30), dedupeKey = "water", createdAt = at(13))
        val otherDay = msg("x", at(13, day = 9), dedupeKey = "water", createdAt = at(13, day = 9))
        val p = plan(listOf(old, new, otherDay), now = at(13, 30))
        assertThat(p.superseded).containsExactly("old")
        assertThat(p.notify).containsExactly(Notify.Single("new"))
    }

    @Test
    fun `messages due within 5 min are bundled - wait for the later one, at most 5 min`() {
        val a = msg("a", at(18, 40))
        val b = msg("b", at(18, 43))
        val waiting = plan(listOf(a, b), now = at(18, 40))
        assertThat(waiting.notify).isEmpty()
        assertThat(waiting.nextWakeAt).isEqualTo(at(18, 43))
        assertThat(plan(listOf(a, b), now = at(18, 43)).notify).containsExactly(Notify.Bundle(listOf("a", "b")))
        val far = msg("c", at(18, 50))
        assertThat(plan(listOf(a, far), now = at(18, 40)).notify).containsExactly(Notify.Single("a"))
    }

    @Test
    fun `HIGH priority goes first and already-notified messages are not shown again`() {
        val low = msg("low", at(13), priority = MessagePriority.LOW)
        val high = msg("high", at(13, 1), priority = MessagePriority.HIGH)
        val done = msg("done", at(12), notifiedAt = at(12))
        val p = plan(listOf(low, high, done), now = at(13, 10))
        assertThat(p.notify).containsExactly(Notify.Bundle(listOf("high", "low")))
    }

    @Test
    fun `outcome - acted when the owner reacted, ignored after 3 h or at expiry without a reaction`() {
        assertThat(
            MessageDeliveryPolicy.outcome(notifiedAt = at(13), actedAt = at(13, 5), expiresAt = null, now = at(13, 6)),
        )
            .isEqualTo(MessageOutcome.ACTED)
        assertThat(MessageDeliveryPolicy.outcome(notifiedAt = at(13), actedAt = null, expiresAt = null, now = at(15)))
            .isNull()
        assertThat(MessageDeliveryPolicy.outcome(notifiedAt = at(13), actedAt = null, expiresAt = null, now = at(16)))
            .isEqualTo(MessageOutcome.IGNORED)
        assertThat(
            MessageDeliveryPolicy.outcome(
                notifiedAt = at(13),
                actedAt = null,
                expiresAt = at(13, 30),
                now = at(13, 30),
            ),
        )
            .isEqualTo(MessageOutcome.IGNORED)
        assertThat(
            MessageDeliveryPolicy.outcome(notifiedAt = null, actedAt = null, expiresAt = null, now = at(16)),
        ).isNull()
        assertThat(hour).isEqualTo(3_600_000L)
    }

    @Test
    fun `dedupe - newest by deliverAt even when both were imported together`() {
        val v1 = msg("v1", at(14), dedupeKey = "k", createdAt = at(16))
        val v2 = msg("v2", at(15), dedupeKey = "k", createdAt = at(16))
        val p = plan(listOf(v1, v2), now = at(16))
        assertThat(p.superseded).containsExactly("v1")
        assertThat(p.notify).containsExactly(Notify.Single("v2"))
    }

    @Test
    fun `a late SUMMARY never wakes the owner - held to the morning after a 60-min grace`() {
        val late = msg("s", at(23), type = MessageType.SUMMARY)
        assertThat(plan(listOf(late), now = at(23, 55)).notify).containsExactly(Notify.Single("s"))
        val p = plan(listOf(late), now = at(3, day = 8))
        assertThat(p.notify).isEmpty()
        assertThat(p.nextWakeAt).isEqualTo(at(7, day = 8))
    }

    private companion object {
        const val MAX_WAKEUPS = 100
    }
}
