package app.kalil.core.messages

import app.kalil.core.model.MessageOutcome
import app.kalil.core.model.MessagePriority
import app.kalil.core.model.MessageType
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.notify.NotificationGate
import app.kalil.core.notify.NotificationIntensityRules
import app.kalil.core.reminders.QuietHours
import java.time.ZoneId

/** What the policy needs to know about one Claude message (claude_message row). */
data class PendingMessage(
    val id: String,
    val type: MessageType,
    val priority: MessagePriority,
    val deliverAt: Long,
    val expiresAt: Long?,
    val dedupeKey: String,
    val createdAt: Long,
    val notifiedAt: Long?,
)

data class DeliveryConfig(
    val zone: ZoneId,
    /** Minutes of day; the default matches the reminder quiet hours (22:30–07:00). */
    val quietStartMin: Int = DEFAULT_QUIET_START,
    val quietEndMin: Int = DEFAULT_QUIET_END,
    /** Claude notifications per rolling hour, 1–10 (default 6). */
    val hourlyLimit: Int = DEFAULT_LIMIT,
    val intensity: NotificationIntensity = NotificationIntensity.INTENSE,
) {
    /** FR-086: the owner's limit scaled by intensity ([NotificationIntensityRules]). */
    val effectiveLimit: Int get() = NotificationIntensityRules.claudeHourlyLimit(hourlyLimit, intensity)

    companion object {
        const val DEFAULT_LIMIT = NotificationIntensityRules.DEFAULT_CLAUDE_LIMIT
        const val MAX_LIMIT = NotificationIntensityRules.MAX_CLAUDE_LIMIT
        const val DEFAULT_QUIET_START = 22 * 60 + 30
        const val DEFAULT_QUIET_END = 7 * 60
    }
}

sealed interface Notify {
    data class Single(val id: String) : Notify

    data class Bundle(val ids: List<String>) : Notify
}

data class DeliveryPlan(
    val notify: List<Notify>,
    /** Expired before being shown: never notify (they stay in the feed as expired). */
    val expired: List<String>,
    /** A newer message with the same dedupeKey arrived within 24 h. */
    val superseded: List<String>,
    /** When to evaluate again (exact alarm), or null when nothing is waiting. */
    val nextWakeAt: Long?,
)

/**
 * Deterministic Claude delivery rules (contracts/data-repo-layout.md › Delivery rules, FR-083):
 * not before deliverAt, dropped after expiresAt; quiet hours hold everything except the daily
 * SUMMARY (due 22:00 or 30 min before quiet hours — [DailySummaryTime]); at most N notifications
 * per rolling hour (a bundle counts once, SUMMARY exempt),
 * overflow waits and then goes out as one bundle; same dedupeKey within 24 h → newest only;
 * messages becoming due within 5 min of each other are shown as one bundle.
 */
object MessageDeliveryPolicy {
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR
    private const val BUNDLE_WINDOW = 5 * MINUTE
    private const val SUMMARY_GRACE = 60 * MINUTE
    private const val IGNORED_AFTER = 3 * HOUR

    fun plan(messages: List<PendingMessage>, sentAt: List<Long>, now: Long, config: DeliveryConfig): DeliveryPlan {
        val expired = messages.filter { it.notifiedAt == null && it.expiresAt != null && it.expiresAt <= now }
        val live = messages - expired.toSet()
        val superseded = live.filter { m ->
            live.any { o -> o.dedupeKey == m.dedupeKey && newer(o, m) && o.deliverAt - m.deliverAt < DAY }
        }
        val waiting = (live - superseded.toSet()).filter { it.notifiedAt == null }
        val (due, future) = waiting.partition { it.deliverAt <= now }
        val wakes = future.map { it.deliverAt }.toMutableList()
        val quiet = isQuiet(now, config)
        // The daily summary is always pushed — but one that arrives late never wakes the owner at night.
        val (summaries, heldSummaries) = due.filter { it.type == MessageType.SUMMARY }
            .partition { !quiet || now - it.deliverAt <= SUMMARY_GRACE }
        if (heldSummaries.isNotEmpty()) wakes += quietEnd(now, config)
        val notify: MutableList<Notify> = summaries.map { Notify.Single(it.id) }.toMutableList()
        val others = due.filter { it.type != MessageType.SUMMARY }
            .sortedWith(compareByDescending<PendingMessage> { it.priority.ordinal }.thenBy { it.deliverAt })
        if (others.isNotEmpty()) {
            val earliest = others.minOf { it.deliverAt }
            val bundleSoon = future.any { it.type != MessageType.SUMMARY && it.deliverAt <= earliest + BUNDLE_WINDOW }
            val recent = sentAt.filter { it > now - HOUR }.sorted()
            val limit = config.effectiveLimit
            when {
                quiet -> wakes += quietEnd(now, config)
                bundleSoon -> Unit // the later message's deliverAt is already a wake-up (≤ 5 min)
                recent.size >= limit -> wakes += recent[recent.size - limit] + HOUR
                else ->
                    notify +=
                        if (others.size == 1) Notify.Single(others.single().id) else Notify.Bundle(others.map { it.id })
            }
        }
        return DeliveryPlan(notify, expired.map { it.id }, superseded.map { it.id }, wakes.minOrNull())
    }

    /** Same dedupeKey: the later deliverAt wins (then the later import, then the id) — import time alone can tie. */
    private fun newer(o: PendingMessage, m: PendingMessage): Boolean =
        compareValuesBy(o, m, { it.deliverAt }, { it.createdAt }, { it.id }) > 0

    /** FR-086: acted when the owner reacted; ignored 3 h after the notification (or at expiry) without one. */
    fun outcome(notifiedAt: Long?, actedAt: Long?, expiresAt: Long?, now: Long): MessageOutcome? {
        if (actedAt != null) return MessageOutcome.ACTED
        if (notifiedAt == null) return null
        val windowEnd = minOf(notifiedAt + IGNORED_AFTER, expiresAt ?: Long.MAX_VALUE)
        return if (now >= windowEnd) MessageOutcome.IGNORED else null
    }

    /** Quiet hours via the shared [NotificationGate] (T431); kept for callers until T447a. */
    fun isQuiet(now: Long, c: DeliveryConfig): Boolean = NotificationGate.isQuiet(now, c.zone, c.quiet)

    /** DST-correct end of quiet hours (SM-T-05), from [NotificationGate]. */
    private fun quietEnd(now: Long, c: DeliveryConfig): Long = NotificationGate.quietEnd(now, c.zone, c.quiet)

    private val DeliveryConfig.quiet get() = QuietHours(quietStartMin, quietEndMin)
}
