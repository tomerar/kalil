package app.kalil.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.kalil.MainActivity
import app.kalil.R
import app.kalil.claude.ClaudeActions
import app.kalil.core.messages.DeliveryConfig
import app.kalil.core.messages.MessageDeliveryPolicy
import app.kalil.core.messages.MessageLifecycle
import app.kalil.core.messages.Notify
import app.kalil.core.messages.PendingMessage
import app.kalil.core.model.MessageState
import app.kalil.core.model.MessageType
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.GateDecision
import app.kalil.core.notify.NotificationKind
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows Claude messages as notifications at the right moment (T055): every evaluation applies
 * [MessageDeliveryPolicy], posts what is due — through the gate (T447a) — and records outcomes (FR-086). As a
 * planner (T446b) it tells [AlarmCoordinator] when something becomes due next; the coordinator arms it, also after
 * a clock or zone change and a quiet-hours edit (SM-T-11). Runs after each pull, on the alarm and after boot.
 */
@Singleton
class ClaudeNotifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val settings: SettingsStore,
        private val clock: DayClock,
        private val writes: app.kalil.claude.ClaudeMessageLock = app.kalil.claude.ClaudeMessageLock(),
        private val coordinator: AlarmCoordinator = AlarmCoordinator.local(context, db, clock),
        /** B1: message updates are stamped by the one WriteClock. */
        private val stamps: WriteClock = WriteClock.unanchored(clock),
    ) : AlarmPlanner {
        init {
            coordinator.attach(this)
        }

        private val dao get() = db.claudeMessageDao()

        override val channels = setOf(AlarmChannel.CLAUDE)

        fun createChannels() {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_NORMAL,
                    context.getString(R.string.channel_claude),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SUMMARY,
                    context.getString(R.string.channel_claude_summary),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        }

        /**
         * One evaluation at a time (alarm, boot, app start and sync can all call this, review M2), and
         * never interleaved with an owner reaction (shared claude_message write lock).
         */
        suspend fun deliver() {
            deliverNow()
            coordinator.recompute()
        }

        /** The CLAUDE alarm: deliver what is due now; the coordinator re-arms afterwards. */
        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) = deliverNow()

        private suspend fun deliverNow() = writes.mutex.withLock { deliverLocked() }

        /**
         * The next moment something becomes due (read-only). Due now and allowed (quiet hours just ended or were
         * edited, a zone change — SM-T-11) → right away; held by the gate → when the hold ends.
         */
        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
            val (_, plan) = evaluate(dao.all().filter { it.deletedAt == null }, ctx.now)
            val gate = if (plan.notify.isEmpty()) null else coordinator.decide(NotificationKind.CLAUDE)
            val dueNow = (ctx.now + 1).takeIf { gate is GateDecision.Post && canNotify() }
            val next = listOfNotNull(plan.nextWakeAt, (gate as? GateDecision.HoldUntil)?.at, dueNow).minOrNull()
            return listOf(ChannelInput(AlarmChannel.CLAUDE, next?.let { Due.At(it) }))
        }

        private suspend fun evaluate(
            all: List<ClaudeMessageEntity>,
            now: Long,
        ): Pair<Map<String, ClaudeMessageEntity>, app.kalil.core.messages.DeliveryPlan> {
            // A correction for a meal deleted meanwhile has nothing left to act on (T254, A11).
            val gone = all.filter { it.isOpenState() && entryGone(it) }.map { it.id }.toSet()
            val byId = all.filter { it.id !in gone }.associateBy { it.id }
            val sent = all.filter { it.type != MessageType.SUMMARY }.mapNotNull { it.notifiedAt }.distinct()
            return byId to MessageDeliveryPolicy.plan(byId.values.map(::pending), sent, now, config())
        }

        private suspend fun deliverLocked() {
            val now = clock.nowMillis()
            val all = dao.all().filter { it.deletedAt == null }
            recordOutcomes(all, now)
            val (byId, plan) = evaluate(all, now)
            val gone = all.filter { it.isOpenState() && it.id !in byId }.map { it.id }.toSet()

            // Expired or superseded → closed even when already notified/read: no stale Accept (review H3).
            val stale = plan.superseded.toSet()
            all.filter { m ->
                m.isOpenState() &&
                    (m.id in stale || m.id in gone || MessageLifecycle.shouldExpire(lifecycleRow(m), now))
            }.forEach {
                dao.expire(it.id, stamps.stamp(it.updatedAt)) // SM-D-13: one column, never a stale row written back
                cancel(it.id)
            }
            // T447a: the gate decides (quiet hours → held: nothing is marked, the alarm wakes at their end).
            val open = plan.notify.isNotEmpty() && coordinator.decide(NotificationKind.CLAUDE) is GateDecision.Post
            if (canNotify() && open) {
                for (n in plan.notify) {
                    val messages = when (n) {
                        is Notify.Single -> listOfNotNull(byId[n.id])
                        is Notify.Bundle -> n.ids.mapNotNull { byId[it] }
                    }
                    // SM-T-17: NOTIFIED is saved first, and only the rows that really moved are posted — a run
                    // that dies after posting can never post the same message again.
                    val marked = messages.filter { dao.markNotified(it.id, now, stamps.stamp(it.updatedAt)) == 1 }
                    if (marked.isNotEmpty()) post(marked)
                }
            }
        }

        /** One quiet-hours setting for everything (reminder settings, T064) + the owner's limit/intensity. */
        private suspend fun config(): DeliveryConfig {
            // The shared value lives in the reminder rows (not the movement rows) — review M1 (v0.6.0).
            val quiet =
                db.reminderConfigDao().all().firstOrNull { it.deletedAt == null && it.type in ReminderRepository.TYPES }
                    ?.let { app.kalil.core.reminders.QuietHours(it.quietStartMin, it.quietEndMin) }
                    ?: ReminderRepository.DEFAULT_QUIET
            return DeliveryConfig(
                zone = clock.zone(),
                quietStartMin = quiet.startMin,
                quietEndMin = quiet.endMin,
                hourlyLimit = settings.current().claudeHourlyLimit,
                // DR-02: the Settings › Reminders intensity scales Claude's hourly limit too.
                intensity = coordinator.intensity(),
            )
        }

        /** Already handled (read in the feed, accepted, dismissed…) counts as notified: never shown again. */
        private fun pending(m: ClaudeMessageEntity) = PendingMessage(
            m.id,
            m.type,
            m.priority,
            m.deliverAt,
            m.expiresAt,
            m.dedupeKey,
            m.createdAt,
            notifiedAt = if (m.state == MessageState.NEW) null else m.notifiedAt ?: m.updatedAt,
        )

        private suspend fun recordOutcomes(all: List<ClaudeMessageEntity>, now: Long) {
            all.filter { it.outcome == null && it.notifiedAt != null }.forEach { m ->
                MessageDeliveryPolicy.outcome(m.notifiedAt, m.actedAt, m.expiresAt, now)?.let {
                    dao.recordOutcome(m.id, it.name, stamps.stamp(m.updatedAt))
                }
            }
        }

        private fun canNotify(): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                (
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
                )

        @android.annotation.SuppressLint("MissingPermission") // checked in canNotify()
        private suspend fun post(messages: List<ClaudeMessageEntity>) {
            val single = messages.singleOrNull()
            val summary = single?.type == MessageType.SUMMARY
            val builder = NotificationCompat.Builder(context, if (summary) CHANNEL_SUMMARY else CHANNEL_NORMAL)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setColor(context.getColor(R.color.data_claude)) // 002 T226: Claude's accent
                .setAutoCancel(true) // SM-T-04: every post is a new firing — it alerts
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setContentIntent(openIntent(single?.id))
            if (single != null) {
                // A correction shows the meal's photo, so the owner knows which meal it means (T226).
                mealPhoto(single)?.let { builder.setLargeIcon(it) }
                builder.setContentTitle(single.title).setContentText(plain(single.bodyMd))
                    .setStyle(NotificationCompat.BigTextStyle().bigText(plain(single.bodyMd)))
                if (single.proposedChangeJson != null &&
                    ClaudeActions.parseProposal(single.proposedChangeJson) != null
                ) {
                    // Changes data → only from an unlocked phone (review L7).
                    val accept = NotificationCompat.Action.Builder(
                        0,
                        context.getString(R.string.claude_accept),
                        actionIntent(single.id, ACTION_ACCEPT),
                    ).setAuthenticationRequired(true).build()
                    builder.addAction(accept)
                }
                builder.addAction(
                    0,
                    context.getString(R.string.claude_dismiss),
                    actionIntent(single.id, ACTION_DISMISS),
                )
                if (single.priority ==
                    app.kalil.core.model.MessagePriority.HIGH
                ) {
                    builder.priority = NotificationCompat.PRIORITY_HIGH
                }
            } else {
                val title = context.resources.getQuantityString(
                    R.plurals.claude_bundle_title,
                    messages.size,
                    messages.size,
                )
                val style = NotificationCompat.InboxStyle().setBigContentTitle(title)
                messages.forEach { style.addLine(it.title) }
                builder.setContentTitle(title).setContentText(messages.joinToString(" · ") { it.title }).setStyle(style)
                    .addExtras(
                        android.os.Bundle().apply {
                            putStringArray(EXTRA_BUNDLE_IDS, messages.map { it.id }.toTypedArray())
                        },
                    )
            }
            NotificationManagerCompat.from(context).notify(notificationId(messages), builder.build())
        }

        private fun openIntent(messageId: String?): PendingIntent {
            val intent = app.kalil.diagnostics.InternalIntents.stamp(context, Intent(context, MainActivity::class.java))
                .setAction(ACTION_OPEN_FEED)
                .putExtra(EXTRA_MESSAGE_ID, messageId)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
            return PendingIntent.getActivity(
                context,
                (messageId ?: "feed").hashCode(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        private fun actionIntent(messageId: String, action: String): PendingIntent {
            val intent = Intent(
                context,
                ClaudeActionReceiver::class.java,
            ).setAction(action).putExtra(EXTRA_MESSAGE_ID, messageId)
            return PendingIntent.getBroadcast(
                context,
                (action + messageId).hashCode(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        /** A proposal that can't be applied as-is (entry deleted, values out of range) → review in the feed. */
        @android.annotation.SuppressLint("MissingPermission") // checked in canNotify()
        fun postReviewNeeded(messageId: String) {
            if (!canNotify()) return
            val n = NotificationCompat.Builder(context, CHANNEL_NORMAL)
                .setSmallIcon(R.drawable.ic_stat_kalil)
                .setAutoCancel(true)
                .setContentTitle(context.getString(R.string.claude_review_needed))
                .setContentIntent(openIntent(messageId))
                .build()
            NotificationManagerCompat.from(context).notify(messageId.hashCode(), n)
        }

        /** SM-D-19 (G24, B12): what MessageLifecycle needs — STALE is derived here, never stored. */
        private suspend fun lifecycleRow(m: ClaudeMessageEntity): MessageLifecycle.Row {
            val entryId = ClaudeActions.parseProposal(m.proposedChangeJson)?.entryIdOrNull
            return MessageLifecycle.Row(
                state = m.state,
                deliverAt = m.deliverAt,
                expiresAt = m.expiresAt,
                proposesForEntry = entryId != null,
                mealChanged = entryId != null && mealChanged(m, entryId),
            )
        }

        /** The meal changed after Claude looked (same rule as Accept: CorrectionStaleness, A3). */
        private suspend fun mealChanged(m: ClaudeMessageEntity, entryId: String): Boolean {
            val e = db.foodEntryDao().get(entryId)?.takeIf { it.deletedAt == null } ?: return false
            val items = db.foodItemDao().forEntry(entryId)
            val lastChange = (listOf(e.updatedAt) + items.map { it.updatedAt }).max()
            val basedOn = ClaudeActions.basedOnUpdatedAt(m.proposedChangeJson, entryId)
            return app.kalil.core.claude.CorrectionStaleness.isStale(
                app.kalil.core.claude.CorrectionStaleness.Meal(e.createdAt, e.updatedAt, lastChange),
                basedOn,
                m.createdAt,
            )
        }

        private suspend fun entryGone(m: ClaudeMessageEntity): Boolean {
            val proposal = ClaudeActions.parseProposal(m.proposedChangeJson)
            val entryId = proposal?.entryIdOrNull ?: return false
            // Only a tombstone counts: rows are never hard-deleted, so a missing one isn't "deleted".
            val entry = db.foodEntryDao().get(entryId) ?: return false
            if (entry.deletedAt != null) return true
            // An item the owner removed from the meal (review): nothing left to update. Live items only.
            val itemId = (proposal as? app.kalil.claude.ProposedChange.UpdateItem)?.itemId
            return itemId != null && db.foodItemDao().forEntry(entryId).none { it.id == itemId }
        }

        private suspend fun mealPhoto(m: ClaudeMessageEntity): android.graphics.Bitmap? = runCatching {
            val entryId = ClaudeActions.parseProposal(m.proposedChangeJson)?.entryIdOrNull ?: return null
            val path = db.foodEntryDao().get(entryId)?.photoPath ?: return null
            val file = app.kalil.food.PhotoStore.resolve(context.filesDir, path)?.takeIf { it.isFile } ?: return null
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = PHOTO_SAMPLE }
            android.graphics.BitmapFactory.decodeFile(file.path, opts)
        }.getOrNull()

        private fun ClaudeMessageEntity.isOpenState() =
            state == MessageState.NEW || state == MessageState.NOTIFIED || state == MessageState.READ

        /** Clears the message's own notification and any bundle that listed it (T254, A11). */
        fun cancel(messageId: String) {
            val nm = NotificationManagerCompat.from(context)
            nm.cancel(messageId.hashCode())
            context.getSystemService(android.app.NotificationManager::class.java).activeNotifications
                .filter { messageId in it.notification.extras.getStringArray(EXTRA_BUNDLE_IDS).orEmpty() }
                .forEach { nm.cancel(it.id) }
        }

        companion object {
            const val CHANNEL_NORMAL = "claude"
            private const val PHOTO_SAMPLE = 4 // a large icon needs ~1/4 of a compressed meal photo
            const val CHANNEL_SUMMARY = "summary" // ids per design-system §10 (fixed once created on a device)
            const val ACTION_OPEN_FEED = "app.kalil.OPEN_CLAUDE_FEED"
            const val ACTION_DELIVER = "app.kalil.CLAUDE_DELIVER"
            const val ACTION_ACCEPT = "app.kalil.CLAUDE_ACCEPT"
            const val ACTION_DISMISS = "app.kalil.CLAUDE_DISMISS"
            const val EXTRA_MESSAGE_ID = "messageId"
            private const val EXTRA_BUNDLE_IDS = "app.kalil.bundleIds"

            /**
             * One id per single message (so actions can cancel it); a bundle's id comes from its messages (SM-T-04),
             * so a second bundle never silently replaces one still in the shade.
             */
            fun notificationId(messages: List<ClaudeMessageEntity>) =
                messages.singleOrNull()?.id?.hashCode()
                    ?: ("claude-bundle:" + messages.map { it.id }.sorted().joinToString(",")).hashCode()

            /** Notifications show plain text: strip the light Markdown Claude uses. */
            fun plain(md: String) = md.replace(Regex("[*_`#>]"), "").replace(Regex("\\[(.+?)]\\(.+?\\)"), "$1").trim()
        }
    }
