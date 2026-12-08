package app.kalil.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.kalil.core.journal.Source
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MeasureSource
import app.kalil.core.target.TargetCalculator
import app.kalil.data.KalilDatabase
import app.kalil.data.journal.ChangeSource
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.WeightRepository
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional weight import from Health Connect (T073, FR-040): a smart scale's weigh-ins become
 * Kalil weigh-ins. A weight the owner typed for a day always wins; imported values far off the
 * trend wait for confirmation (Progress). Never required — everything works without it.
 */
@Singleton
class HealthConnectWeights
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val db: KalilDatabase,
        private val weights: WeightRepository,
        private val settings: SettingsStore,
        private val clock: DayClock,
    ) {
        val permissions = setOf(HealthPermission.getReadPermission(WeightRecord::class))

        fun available(): Boolean = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

        /** Health Connect is installed but must be updated first (003 U-O-19: an update link, not a dead switch). */
        fun needsUpdate(): Boolean =
            HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED

        private fun client() = HealthConnectClient.getOrCreate(context)

        suspend fun granted(): Boolean = available() &&
            client().permissionController.getGrantedPermissions().containsAll(permissions)

        /**
         * 012 T633: Health Connect's two calls of an import — the grant and the read — as a seam, so a test proves the
         * A-2 (d) refusal without a Health Connect client. The app always uses the client ([granted], [readDays]).
         */
        internal interface WeightSource {
            suspend fun granted(): Boolean

            suspend fun read(days: Long): Map<String, Reading>
        }

        @androidx.annotation.VisibleForTesting
        internal var source: WeightSource = object : WeightSource {
            override suspend fun granted() = this@HealthConnectWeights.granted()

            override suspend fun read(days: Long) = readDays(days)
        }

        /** Imports the last [days] days when the owner turned it on. Returns how many days changed. */
        suspend fun importIfEnabled(days: Long = DAYS): Int {
            if (app.kalil.data.corrupt.CorruptionState.blocked()) return 0 // 012 A-2 (d): no import while damaged
            if (!settings.current().healthConnectWeight || !source.granted()) return 0
            return runCatching { importReadings(source.read(days)).size }
                .onFailure { app.kalil.util.KLog.w(TAG, "Health Connect import failed", it) }.getOrDefault(0)
        }

        /** The last weigh-in of each logical day of the last [days] days (same day rule as manual entries). */
        private suspend fun readDays(days: Long): Map<String, Reading> {
            val now = Instant.ofEpochMilli(clock.nowMillis())
            val records = client().readRecords(
                ReadRecordsRequest(WeightRecord::class, TimeRangeFilter.after(now.minus(days, ChronoUnit.DAYS))),
            ).records
            return records.map {
                Reading(
                    dayOf(it.time.toEpochMilli(), it.zoneOffset),
                    it.weight.inKilograms,
                    it.time.toEpochMilli(),
                    it.metadata.lastModifiedTime.toEpochMilli(),
                )
            }.groupBy { it.day }.mapValues { (_, rs) -> rs.maxBy { it.time } }
        }

        /** BUG-192: a weigh-in's logical day in the zone it was recorded in (a scale abroad), else the device's. */
        internal suspend fun dayOf(epochMillis: Long, offset: java.time.ZoneOffset?): String =
            offset?.let { LogicalDay.of(epochMillis, it, clock.dayStartHour()).toString() }
                ?: clock.stamp(epochMillis).logicalDay

        /** Writes the days of [byDay] that [toImport] takes, as one journaled change; returns them. */
        internal suspend fun importReadings(byDay: Map<String, Reading>): Map<String, Double> {
            val take = toImport(byDay)
            // 011 A-20: one change group per sync run, shown with its source (A-12).
            withContext(ChangeSource(Source.HEALTH_CONNECT)) { weights.logDays(take, MeasureSource.HEALTH_CONNECT) }
            return take
        }

        /** A weigh-in read from Health Connect: its logical day, kg, when measured and when HC last changed it. */
        internal data class Reading(val day: String, val kg: Double, val time: Long, val modified: Long)

        /** Which days [byDay] (the last weigh-in of each day) writes, and the kg. */
        internal suspend fun toImport(byDay: Map<String, Reading>): Map<String, Double> {
            val deleted = db.weightEntryDao().all().filter { it.deletedAt != null }
                .groupBy { it.logicalDay }.mapValues { (_, rows) -> rows.maxOf { it.deletedAt!! } }
            return byDay.filter { (day, r) ->
                val kg = r.kg
                val existing = db.weightEntryDao().forDay(day)?.takeIf { it.deletedAt == null }
                // A weigh-in the owner deleted after the scale wrote it stays deleted (review M2).
                val deletedLater = deleted[day]?.let { it >= r.time } == true
                // F1-29 (H5-3, P14): the day's row changed in Kalil after Health Connect last changed this record
                // (his Undo of the scale's update) — the same record never overwrites it again.
                val changedLater = existing != null && existing.updatedAt > r.modified
                // In range, never over a weight the owner typed, and only when it actually differs.
                kg in TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG &&
                    !deletedLater &&
                    !changedLater &&
                    existing?.source != MeasureSource.MANUAL &&
                    existing?.kg != kg
            }.mapValues { (_, r) -> r.kg }
        }

        companion object {
            private const val TAG = "KalilHealth"
            private const val DAYS = 30L
        }
    }
