package app.kalil.notify

import app.kalil.core.day.CloseDay
import app.kalil.core.model.ReminderType
import app.kalil.core.reminders.MealWindow
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ReminderConfigEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.WriteClock
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/** One habit reminder as the owner configured it (defaults until changed). */
data class ReminderSetting(
    val type: ReminderType,
    val enabled: Boolean,
    /** Interval/Daily as stored; meal reminders follow the meal windows (null here). */
    val schedule: ReminderSchedule?,
    val quiet: QuietHours,
    /**
     * T418 (G14, one setting): water follows his pace — a nudge only when he is behind — instead of the fixed
     * [schedule], which stays for when he turns pace off. Stored in the water row's scheduleJson (`pace`, absent = on).
     */
    val pace: Boolean = type == ReminderType.WATER,
) {
    /**
     * T496 (owner 2026-11-30): the schedule that actually rings and that Settings shows — an untouched weigh-in
     * default follows the wake-up time (quiet end + 15 min); everything else is [schedule] as stored. Never saved.
     */
    val effectiveSchedule: ReminderSchedule?
        get() = (schedule as? ReminderSchedule.Daily)?.takeIf { type == ReminderType.WEIGH_IN }
            ?.let { ReminderRules.effectiveWeighIn(it, quiet) }
            ?: schedule
}

/**
 * reminder_config rows with defaults (US3): water every 90 min 08:00–21:00, meal log reminders,
 * weigh-in 07:30 — quiet hours 22:30–07:00. Rows are only written when the owner changes
 * something, so defaults can improve without a migration. Quiet hours are one setting shared
 * by every reminder (and Claude's delivery).
 */
@Singleton
class ReminderRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        /** B1: the one stamper (Hilt injects the app's singleton; hand-built ones use the unanchored default). */
        private val stamps: WriteClock = WriteClock.unanchored(clock),
    ) {
        private val dao get() = db.reminderConfigDao()

        /** For collaborators built by hand around this repository (a local AlarmCoordinator in tests). */
        val database: KalilDatabase get() = db

        /** Saves read then write: one at a time so taps can't duplicate rows or undo each other (review L7). */
        private val lock = kotlinx.coroutines.sync.Mutex()

        /**
         * T555 R1/D8-01: quiet hours are one shared value — the water row's (else any stored row's, else the default) —
         * on every setting, also a type with no row yet (CLOSE_DAY after a 1.6 upgrade or restore).
         */
        suspend fun all(): List<ReminderSetting> {
            val rows = dao.all().filter { it.deletedAt == null }.associateBy { it.type }
            val shared = (rows[ReminderType.WATER] ?: rows.values.firstOrNull())
                ?.let { QuietHours(it.quietStartMin, it.quietEndMin) } ?: DEFAULT_QUIET
            return TYPES.map { type ->
                rows[type]?.let { r ->
                    ReminderSetting(
                        type,
                        r.enabled,
                        decode(type, r.scheduleJson),
                        shared,
                        pace = type == ReminderType.WATER && decodePace(r.scheduleJson),
                    )
                }
                    ?: default(type).copy(quiet = shared)
            }
        }

        suspend fun quietHours(): QuietHours = all().first().quiet

        /** 008 A-6: the minute close-day really rings (30 min before quiet hours when set inside them); null = off. */
        suspend fun closeDayMinute(): Int? = all().firstOrNull { it.type == ReminderType.CLOSE_DAY && it.enabled }
            ?.let { s -> (s.schedule as? ReminderSchedule.Daily)?.let { CloseDay.fireMinute(it.atMin, s.quiet) } }

        suspend fun mealWindows(): List<MealWindow> =
            db.mealWindowDao().all().filter {
                it.deletedAt == null
            }.map { MealWindow(it.mealSlot, it.startMin, it.endMin) }

        /** Saves one type; quiet hours always stay the single shared value (never a stale copy). */
        suspend fun save(setting: ReminderSetting) = lock.withLock { write(setting.copy(quiet = quietHours())) }

        private suspend fun write(setting: ReminderSetting) {
            val now = clock.nowMillis()
            val existing = dao.all().firstOrNull { it.type == setting.type }
            val stamp = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE)
            dao.upsert(
                (
                    existing ?: ReminderConfigEntity(
                        DayClock.newId(),
                        now,
                        now,
                        null,
                        setting.type,
                        true,
                        "{}",
                        0,
                        0,
                    )
                ).copy(
                    updatedAt = stamp,
                    deletedAt = null,
                    enabled = setting.enabled,
                    scheduleJson = encode(setting.schedule, setting.pace.takeIf { setting.type == ReminderType.WATER }),
                    quietStartMin = setting.quiet.startMin,
                    quietEndMin = setting.quiet.endMin,
                ),
            )
        }

        /** Quiet hours apply to every reminder at once. */
        suspend fun saveQuietHours(
            quiet: QuietHours,
        ) = lock.withLock { all().forEach { write(it.copy(quiet = quiet)) } }

        companion object {
            /** Types with a reminder today; workouts/walks arrive with US6. */
            val TYPES = listOf(ReminderType.WATER, ReminderType.MEAL, ReminderType.WEIGH_IN, ReminderType.CLOSE_DAY)
            val DEFAULT_QUIET = QuietHours(22 * 60 + 30, 7 * 60)
            const val SNOOZE_MIN = 30
            private const val WATER_EVERY = 90
            private const val WATER_FROM = 8 * 60
            private const val WATER_UNTIL = 21 * 60
            private const val WEIGH_AT = ReminderRules.WEIGH_IN_DEFAULT_MIN
            const val CLOSE_DAY_AT = 21 * 60
            private val json = Json { ignoreUnknownKeys = true }

            fun default(type: ReminderType) = ReminderSetting(
                type,
                enabled = true,
                schedule = when (type) {
                    ReminderType.WATER -> ReminderSchedule.Interval(WATER_EVERY, WATER_FROM, WATER_UNTIL)
                    ReminderType.WEIGH_IN -> ReminderSchedule.Daily(WEIGH_AT)
                    // A-9 (008 FR-E10): the evening check, 21:00 by default.
                    ReminderType.CLOSE_DAY -> ReminderSchedule.Daily(CLOSE_DAY_AT)
                    else -> null
                },
                quiet = DEFAULT_QUIET,
            )

            fun encode(s: ReminderSchedule?, pace: Boolean? = null): String = when (s) {
                is ReminderSchedule.Interval -> buildJsonObject {
                    put("everyMin", s.everyMin)
                    put("startMin", s.startMin)
                    put("endMin", s.endMin)
                    pace?.let { put(PACE, it) }
                }
                is ReminderSchedule.Daily -> buildJsonObject { put("atMin", s.atMin) }
                else -> JsonObject(emptyMap())
            }.toString()

            private const val PACE = "pace"

            /** T418: water follows pace unless he turned it off (absent or unreadable = on). */
            fun decodePace(text: String): Boolean = runCatching {
                json.parseToJsonElement(text).jsonObject[PACE]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
            }.getOrNull() ?: true

            /** Unknown/broken JSON falls back to the default schedule — never a crash. */
            fun decode(type: ReminderType, text: String): ReminderSchedule? = runCatching {
                val o = json.parseToJsonElement(text).jsonObject
                when (type) {
                    ReminderType.WATER, ReminderType.WALK -> {
                        val d = default(ReminderType.WATER).schedule as ReminderSchedule.Interval
                        ReminderSchedule.Interval(
                            o["everyMin"]?.jsonPrimitive?.int ?: d.everyMin,
                            o["startMin"]?.jsonPrimitive?.int ?: d.startMin,
                            o["endMin"]?.jsonPrimitive?.int ?: d.endMin,
                        )
                    }
                    ReminderType.WEIGH_IN, ReminderType.WORKOUT ->
                        o["atMin"]?.jsonPrimitive?.int?.let { ReminderSchedule.Daily(it) }
                            ?: default(ReminderType.WEIGH_IN).schedule
                    ReminderType.CLOSE_DAY ->
                        o["atMin"]?.jsonPrimitive?.int?.let { ReminderSchedule.Daily(it) }
                            ?: default(ReminderType.CLOSE_DAY).schedule
                    ReminderType.MEAL -> null
                }
            }.getOrElse { default(type).schedule }
        }
    }
