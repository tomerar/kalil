package app.kalil.backup

import androidx.room.withTransaction
import app.kalil.core.backup.RecordMerger
import app.kalil.core.model.Versioned
import app.kalil.data.KalilDatabase
import app.kalil.data.dao.BaseDao
import app.kalil.data.settings.PortableSettings
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.time.Clock
import java.time.OffsetDateTime

enum class RestoreMode { REPLACE, MERGE }

data class BackupMeta(
    val formatVersion: Int,
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAt: String,
    val deviceId: String,
    /** Which Kalil wrote it (app.kalil, .beta, .dev) — optional, older files have none (U-S-18). */
    val appId: String = "",
    /** The writing install (G3); null = written by ≤ 1.3. */
    val installId: String? = null,
    /** The envelope checksum: adoptedFromChecksum compares it (G3). */
    val checksum: String = "",
    /**
     * 009 A-1: the file carries the medication module (format ≥ 4, not a REPO snapshot, `medSettings` present) — only
     * then does a Replace clear and write the module's tables; otherwise they stay exactly as they are.
     */
    val carriesModule: Boolean = false,
    /** 009 FR-RX52: "repo" for a data-repo snapshot (no module data), else "full". */
    val scope: String = SCOPE_FULL,
) {
    companion object {
        const val SCOPE_FULL = "full"
        const val SCOPE_REPO = "repo"
    }
}

/** [raw] = the file's text, kept so a restore can resume from its own copy (G7, SM-D-11). */
data class ParsedBackup(val meta: BackupMeta, val data: BackupData, val raw: String = "")

/** [skippedOrphans]: items whose meal entry is missing from both sides (cannot be stored). */
data class RestoreReport(val totalRecords: Int, val written: Int, val skippedOrphans: Int = 0)

class BackupException(val reason: Reason, message: String, cause: Throwable? = null) : Exception(message, cause) {
    enum class Reason {
        INVALID_JSON,
        NOT_KALIL,
        CHECKSUM_MISMATCH,
        NEWER_FORMAT,
        UNSUPPORTED_FORMAT,
        INVALID_DATA,

        /** 010 FR-L53 (K-32): larger than [BackupIo.MAX_IMPORT_BYTES]. */
        TOO_LARGE,
    }
}

/**
 * Backup format v4 (contracts/backup-format.md, G1): envelope + `data`, checksum = SHA-256 of the
 * canonical JSON of `data` (keys sorted, no whitespace), so formatting never breaks a backup.
 * A newer app restores every older formatVersion through [FormatConverters] (Constitution I).
 */
class BackupSerializer(
    private val db: KalilDatabase,
    private val clock: Clock,
    private val appVersion: String,
    private val deviceId: String,
    /** Adds non-secret app settings to exports (BackupService passes SettingsStore.portable). */
    private val portableSettings: (suspend () -> PortableSettings)? = null,
    private val appearance: (suspend () -> app.kalil.data.settings.AppearanceSettings)? = null,
    /** The writing app's id (beta and alpha can share a folder — the restore screen says which one wrote it). */
    private val appId: String = "",
    /** This install's random id (G3), stamped on every file it writes. */
    private val installId: String = "",
) {
    /** Reads every table in ONE transaction, so the snapshot is consistent (no orphan items). */
    suspend fun snapshot(): BackupData = db.withTransaction { readAll() }

    private suspend fun readAll(): BackupData = BackupData(
        profile = db.profileDao().all().firstOrNull(),
        foodEntries = db.foodEntryDao().all(),
        foodItems = db.foodItemDao().all(),
        libraryFoods = db.libraryFoodDao().all(),
        waterEntries = db.waterEntryDao().all(),
        weightEntries = db.weightEntryDao().all(),
        targetHistory = db.targetHistoryDao().all(),
        mealWindows = db.mealWindowDao().all(),
        workoutPlans = db.workoutPlanDao().all(),
        workoutLogs = db.workoutLogDao().all(),
        stepDays = db.stepDayDao().all(),
        reminderConfigs = db.reminderConfigDao().all(),
        checkIns = db.checkInDao().all(),
        dayStatuses = db.dayStatusDao().all(),
        weeklySummaries = db.weeklySummaryDao().all(),
        coachNotes = db.coachNoteDao().all(),
        microExercises = db.microExerciseDao().all(),
        microWorkoutLogs = db.microWorkoutLogDao().all(),
        fastingConfig = db.fastingConfigDao().all().firstOrNull(),
        fastLogs = db.fastLogDao().all(),
        claudeMessages = db.claudeMessageDao().all(),
        lifeModes = db.lifeModeDao().all(),
        weeklyStories = db.weeklyStoryDao().all(),
        medSettings = db.medSettingsDao().all().firstOrNull(),
        medications = db.medicationDao().all(),
        medDoses = db.medDoseDao().all(),
        medSideEffects = db.medSideEffectDao().all(),
        medTasks = db.medTaskDao().all(),
        medHunger = db.medHungerDao().all(),
    ).sorted()

    /** Full backup as compact JSON text. */
    suspend fun export(): String = export(snapshot())

    /**
     * [snapshot] read earlier (one read transaction, G7); settings are added now. 009 A-6: a [BackupScope.REPO] file
     * has none of the module's five keys (removed from `data` before the checksum) and says `"scope":"repo"`.
     */
    suspend fun export(snapshot: BackupData, scope: BackupScope = BackupScope.FULL): String {
        val data = snapshot.forScope(scope)
        val full = json.encodeToJsonElement(
            BackupData.serializer(),
            data.copy(settings = portableSettings?.invoke(), appearance = appearance?.invoke()),
        ) as JsonObject
        val encoded = if (scope == BackupScope.REPO) JsonObject(full - BackupData.MODULE_KEYS.toSet()) else full
        val envelope = buildJsonObject {
            put("app", APP)
            put("formatVersion", FormatConverters.CURRENT)
            put("schemaVersion", BACKUP_SCHEMA)
            put("appVersion", appVersion)
            put("exportedAt", OffsetDateTime.now(clock).withNano(0).toString())
            put("deviceId", deviceId)
            if (appId.isNotEmpty()) put("appId", appId)
            if (installId.isNotEmpty()) put("installId", installId)
            if (scope == BackupScope.REPO) put("scope", BackupMeta.SCOPE_REPO)
            put("writeSeq", data.maxStamp())
            put("checksum", checksum(encoded))
            put("data", encoded)
        }
        return json.encodeToString(JsonElement.serializer(), envelope)
    }

    /** Validates envelope + checksum and converts older formats. Throws [BackupException]. */
    fun parse(text: String): ParsedBackup {
        val root = parseRoot(text)
        if (root.string("app") != APP) fail(BackupException.Reason.NOT_KALIL, "not a Kalil backup")
        // 010 FR-L53 (K-32): a version that isn't a number (an object, a list) is an unsupported file, never a crash.
        val format = checkFormat((root["formatVersion"] as? JsonPrimitive)?.intOrNull)
        val schema = (root["schemaVersion"] as? JsonPrimitive)?.intOrNull ?: 0
        if (schema > BACKUP_SCHEMA) {
            // G1: a newer schema's columns would be dropped silently — refuse like a newer format.
            fail(BackupException.Reason.NEWER_FORMAT, "backup schema $schema is newer than this app")
        }
        val rawData = root["data"] as? JsonObject ?: fail(BackupException.Reason.INVALID_DATA, "missing data")
        if (root.string("checksum") != checksum(rawData)) {
            fail(BackupException.Reason.CHECKSUM_MISMATCH, "checksum mismatch — file is damaged")
        }
        val data = decodeData(FormatConverters.upgrade(rawData, from = format)).let { d ->
            // F1-01 (H6-1): a photo path from outside is only ever the shape the app writes; any other is dropped
            // (the meal stays, without a photo), so nothing outside files/photos is read, written or uploaded.
            d.copy(
                foodEntries = d.foodEntries.map {
                    if (it.photoPath == null ||
                        app.kalil.food.PhotoStore.isSafePath(it.photoPath)
                    ) {
                        it
                    } else {
                        it.copy(photoPath = null)
                    }
                },
            )
        }
        val scope = root.string("scope") ?: BackupMeta.SCOPE_FULL
        val meta = BackupMeta(
            formatVersion = format,
            schemaVersion = schema,
            appVersion = root.string("appVersion").orEmpty(),
            exportedAt = root.string("exportedAt").orEmpty(),
            deviceId = root.string("deviceId").orEmpty(),
            appId = root.string("appId").orEmpty(),
            installId = root.string("installId")?.takeIf { it.isNotEmpty() },
            checksum = root.string("checksum").orEmpty(),
            carriesModule = carriesModule(format, scope, rawData),
            scope = scope,
        )
        return ParsedBackup(meta, data, text)
    }

    /**
     * T462: what a file's envelope says about itself, without validating or converting it — for listing a file this
     * app can't restore (a newer format). Null = not a Kalil backup's envelope.
     */
    fun peek(text: String): BackupMeta? = runCatching { parseRoot(text) }.getOrNull()
        ?.takeIf { it.string("app") == APP }
        ?.let { root ->
            BackupMeta(
                formatVersion = (root["formatVersion"] as? JsonPrimitive)?.intOrNull ?: 0,
                schemaVersion = (root["schemaVersion"] as? JsonPrimitive)?.intOrNull ?: 0,
                appVersion = root.string("appVersion").orEmpty(),
                exportedAt = root.string("exportedAt").orEmpty(),
                deviceId = root.string("deviceId").orEmpty(),
                appId = root.string("appId").orEmpty(),
                checksum = root.string("checksum").orEmpty(),
                carriesModule = (root["data"] as? JsonObject)?.let { data ->
                    val format = (root["formatVersion"] as? JsonPrimitive)?.intOrNull ?: 0
                    carriesModule(format, root.string("scope") ?: BackupMeta.SCOPE_FULL, data)
                } == true,
                scope = root.string("scope") ?: BackupMeta.SCOPE_FULL,
            )
        }

    /** A-1: read from the raw envelope/data before conversion (a converter never invents module data). */
    private fun carriesModule(format: Int, scope: String, rawData: JsonObject): Boolean =
        format >= MODULE_FORMAT && scope != BackupMeta.SCOPE_REPO && rawData["medSettings"] is JsonObject

    private fun parseRoot(text: String): JsonObject {
        val element = try {
            Json.parseToJsonElement(text)
        } catch (e: SerializationException) {
            fail(BackupException.Reason.INVALID_JSON, e.message ?: "invalid JSON", e)
        }
        return element as? JsonObject ?: fail(BackupException.Reason.INVALID_JSON, "not a JSON object")
    }

    private fun checkFormat(format: Int?): Int = when {
        format == null || format < 1 -> fail(BackupException.Reason.UNSUPPORTED_FORMAT, "unsupported format $format")
        format > FormatConverters.CURRENT ->
            fail(BackupException.Reason.NEWER_FORMAT, "backup format $format is newer than this app")
        else -> format
    }

    private fun decodeData(data: JsonObject): BackupData = try {
        // D4-02: an enum value from a newer Kalil restores as its default, never fails the restore.
        val tolerant = EnumTolerance.sanitize(data, BackupData.serializer().descriptor)
        json.decodeFromJsonElement(BackupData.serializer(), tolerant)
    } catch (e: SerializationException) {
        fail(BackupException.Reason.INVALID_DATA, e.message ?: "invalid data", e)
    } catch (e: IllegalArgumentException) {
        fail(BackupException.Reason.INVALID_DATA, e.message ?: "invalid data", e)
    }

    /** Restores in ONE transaction: all or nothing. */
    suspend fun restore(backup: ParsedBackup, mode: RestoreMode, onlyModule: Boolean = false): RestoreReport {
        var written = 0
        var orphans = 0
        db.withTransaction {
            // Items must reference an entry from the backup (or, when merging, a local one);
            // otherwise the food_item → food_entry foreign key would abort the whole restore.
            val entryIds = backup.data.foodEntries.map { it.id }.toMutableSet()
            if (mode == RestoreMode.MERGE) entryIds += db.foodEntryDao().all().map { it.id }
            val items = backup.data.foodItems.partition { it.entryId in entryIds }
            orphans = items.second.size
            val data = backup.data.copy(foodItems = items.first)
            // Children first when clearing, parents first when writing (food_item → food_entry FK).
            // A-1: a Replace touches the module's tables only when the file carries the module; otherwise (an older
            // file, a REPO snapshot, a FULL file with the module never turned on) they stay exactly as they are.
            val keepModule = mode == RestoreMode.REPLACE && !backup.meta.carriesModule
            // A-13: the folder's module data after a GitHub restore — the module's tables only (always a Merge).
            val touched = tables.filter { !(keepModule && it.module) && (!onlyModule || it.module) }
            if (mode == RestoreMode.REPLACE) touched.asReversed().forEach { it.clear() }
            touched.forEach { written += it.restore(data, mode) }
            // 011 A-23 / round 5 Q5: the restore replaced the data, so the change history starts empty (a module-only
            // restore: only the medication groups go). Same transaction: no history ever points at replaced rows.
            if (onlyModule) db.changeJournalDao().deleteMedGroups() else db.changeJournalDao().clearAll()
        }
        return RestoreReport(totalRecords = backup.data.recordCount, written = written, skippedOrphans = orphans)
    }

    /** One table: how to read it from a backup, from the DB, write and clear it. */
    private class Table<T : Versioned>(
        private val dao: BaseDao<T>,
        private val pick: (BackupData) -> List<T>,
        private val local: suspend () -> List<T>,
        val clear: suspend () -> Unit,
        /** Natural key (e.g. logicalDay) for tables where two ids may describe the same thing. */
        private val naturalKey: NaturalKey<T>? = null,
        /** 009: one of the medication module's tables (A-1). */
        val module: Boolean = false,
    ) {
        suspend fun restore(data: BackupData, mode: RestoreMode): Int {
            val incoming = pick(data)
            val rows = if (mode == RestoreMode.REPLACE) {
                incoming
            } else {
                val localRows = local()
                RecordMerger.merge(localRows, naturalKey?.align(localRows, incoming) ?: incoming)
            }
            if (rows.isNotEmpty()) dao.upsertAll(rows)
            return rows.size
        }
    }

    /**
     * Merge on a natural key: an incoming row with the same key as a local row but a different id
     * is treated as a version of the local row (its id is rewritten), so unique indexes never make
     * Room's upsert silently skip it and per-day tables never get two live rows (P0-08).
     */
    private class NaturalKey<T : Versioned>(
        val key: (T) -> String,
        val withId: (T, String) -> T,
        /** Only rows that are not tombstones take part (weight: one LIVE row per day). */
        val liveOnly: Boolean = false,
    ) {
        fun align(local: List<T>, incoming: List<T>): List<T> {
            val byKey = local.filter { !liveOnly || it.deletedAt == null }.associateBy(key)
            return incoming.map { row ->
                val match = byKey[key(row)]
                val eligible = !liveOnly || row.deletedAt == null
                if (match != null && match.id != row.id && eligible) withId(row, match.id) else row
            }
        }
    }

    /** Every table, parents before children. A new table MUST be added here and to [BackupData]. */
    private val tables: List<Table<*>> = with(db) {
        listOf(
            Table(profileDao(), { listOfNotNull(it.profile) }, { profileDao().all() }, { profileDao().clear() }),
            Table(fastingConfigDao(), {
                listOfNotNull(it.fastingConfig)
            }, { fastingConfigDao().all() }, { fastingConfigDao().clear() }),
            Table(foodEntryDao(), { it.foodEntries }, { foodEntryDao().all() }, { foodEntryDao().clear() }),
            Table(foodItemDao(), { it.foodItems }, { foodItemDao().all() }, { foodItemDao().clear() }),
            Table(libraryFoodDao(), { it.libraryFoods }, { libraryFoodDao().all() }, { libraryFoodDao().clear() }),
            Table(waterEntryDao(), { it.waterEntries }, { waterEntryDao().all() }, { waterEntryDao().clear() }),
            Table(
                weightEntryDao(),
                { it.weightEntries },
                { weightEntryDao().all() },
                { weightEntryDao().clear() },
                NaturalKey({ it.logicalDay }, { r, id -> r.copy(id = id) }, liveOnly = true),
            ),
            Table(
                targetHistoryDao(),
                { it.targetHistory },
                { targetHistoryDao().all() },
                { targetHistoryDao().clear() },
                // One row per week: a merge never creates two (review H3).
                NaturalKey({ it.weekStart }, { r, id -> r.copy(id = id) }, liveOnly = true),
            ),
            Table(mealWindowDao(), { it.mealWindows }, { mealWindowDao().all() }, { mealWindowDao().clear() }),
            Table(workoutPlanDao(), { it.workoutPlans }, { workoutPlanDao().all() }, { workoutPlanDao().clear() }),
            Table(workoutLogDao(), { it.workoutLogs }, { workoutLogDao().all() }, { workoutLogDao().clear() }),
            Table(microExerciseDao(), {
                it.microExercises
            }, { microExerciseDao().all() }, { microExerciseDao().clear() }),
            Table(microWorkoutLogDao(), {
                it.microWorkoutLogs
            }, { microWorkoutLogDao().all() }, { microWorkoutLogDao().clear() }),
            Table(
                stepDayDao(),
                { it.stepDays },
                { stepDayDao().all() },
                { stepDayDao().clear() },
                NaturalKey({ it.logicalDay }, { r, id -> r.copy(id = id) }),
            ),
            Table(reminderConfigDao(), {
                it.reminderConfigs
            }, { reminderConfigDao().all() }, { reminderConfigDao().clear() }),
            Table(checkInDao(), { it.checkIns }, { checkInDao().all() }, { checkInDao().clear() }),
            Table(
                dayStatusDao(),
                { it.dayStatuses },
                { dayStatusDao().all() },
                { dayStatusDao().clear() },
                NaturalKey({ it.logicalDay }, { r, id -> r.copy(id = id) }),
            ),
            Table(fastLogDao(), { it.fastLogs }, { fastLogDao().all() }, { fastLogDao().clear() }),
            Table(
                claudeMessageDao(),
                { it.claudeMessages },
                { claudeMessageDao().all() },
                { claudeMessageDao().clear() },
                NaturalKey({ it.remoteId }, { r, id -> r.copy(id = id) }),
            ),
            Table(
                weeklySummaryDao(),
                { it.weeklySummaries },
                { weeklySummaryDao().all() },
                { weeklySummaryDao().clear() },
                // One summary per week: a merge never creates two (v0.7.0 review M2).
                NaturalKey({ it.weekStart }, { r, id -> r.copy(id = id) }, liveOnly = true),
            ),
            Table(coachNoteDao(), { it.coachNotes }, { coachNoteDao().all() }, { coachNoteDao().clear() }),
            Table(lifeModeDao(), { it.lifeModes }, { lifeModeDao().all() }, { lifeModeDao().clear() }),
            Table(
                weeklyStoryDao(),
                { it.weeklyStories },
                { weeklyStoryDao().all() },
                { weeklyStoryDao().clear() },
                // One story per week: a merge never creates two.
                NaturalKey({ it.weekStart }, { r, id -> r.copy(id = id) }, liveOnly = true),
            ),
            // 009 (format 4): the medication module — ids are deterministic (A-2, `se-<day>-<SYMPTOM>`), so a merge
            // never duplicates a dose or a symptom; last writer wins like every row.
            Table(medSettingsDao(), {
                listOfNotNull(it.medSettings)
            }, { medSettingsDao().all() }, { medSettingsDao().clear() }, module = true),
            Table(medicationDao(), { it.medications }, { medicationDao().all() }, {
                medicationDao().clear()
            }, module = true),
            Table(medDoseDao(), { it.medDoses }, { medDoseDao().all() }, { medDoseDao().clear() }, module = true),
            Table(medSideEffectDao(), { it.medSideEffects }, { medSideEffectDao().all() }, {
                medSideEffectDao().clear()
            }, module = true),
            Table(medTaskDao(), { it.medTasks }, { medTaskDao().all() }, { medTaskDao().clear() }, module = true),
            // 016 (format 5): one hunger answer per day (`hunger-<day>`), so a merge never duplicates one.
            Table(medHungerDao(), { it.medHunger }, { medHungerDao().all() }, {
                medHungerDao().clear()
            }, module = true),
        )
    }

    companion object {
        const val APP = "kalil"

        /**
         * 011 STEP 0 A-7: the schema a backup file describes — it moves only when a backup-visible column changes
         * (schema 6 adds the device-only journal only, so files stay 5). A 1.8.x app keeps restoring a 1.9 file
         * (rollback, R63); a file with a newer value is refused like a newer format. 016 A-9: schema 7 adds
         * backup-visible columns → 7 (format 5 is refused by ≤ 1.9.6 anyway).
         */
        const val BACKUP_SCHEMA = 7

        /** 009: the first format that can carry the medication module. */
        const val MODULE_FORMAT = 4

        /** encodeDefaults: every column is written, so a backup is a complete row copy. */
        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        fun checksum(data: JsonElement): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(canonical(data).toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        /** Compact JSON with object keys sorted recursively. */
        fun canonical(e: JsonElement): String = when (e) {
            is JsonObject -> e.keys.sorted().joinToString(",", "{", "}") {
                JsonPrimitive(it).toString() + ":" + canonical(e.getValue(it))
            }
            is JsonArray -> e.joinToString(",", "[", "]") { canonical(it) }
            else -> e.toString()
        }

        private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

        private fun fail(reason: BackupException.Reason, message: String, cause: Throwable? = null): Nothing =
            throw BackupException(reason, message, cause)
    }
}

/**
 * Registry of format converters n → n+1 operating on the raw `data` object. To add a format:
 * bump [CURRENT], add `n to { data -> ...n+1 data... }`, and commit fixture backup-v<n+1>.json
 * (skill kalil-migration). Old fixtures must keep restoring.
 */
object FormatConverters {
    /**
     * v2 (1.4.0, D-56): 1.3's guard refuses it, so an older app never drops the new fields.
     * v3 (1.7.0, 008 FR-E44): `dayStatuses[]` carry `state` and `skippedSlots`; `foodEntries[].source` may be
     * `ESTIMATE`, `reminderConfigs[].type` may be `CLOSE_DAY` — 1.6's guard refuses it for the same reason.
     * v4 (1.8.0, 009 FR-RX50): the medication module's five keys and `stepDays[].walkMinutes` — 1.7's guard refuses it
     * (it would drop them).
     * v5 (1.9.7, 016 FR-MA121): `medications[]` + `ingredient`, `doseMg`, `eveOn`, `eveMin`, `supplyPerPack`,
     * `supplyCount`, `supplySetAt`; `medDoses[]` + `doseMg`; the module key `medHunger` — 1.9.6's guard refuses it.
     */
    const val CURRENT = 5

    /** The schema-3 columns a v1 record lacks, with their defaults (data-model.md, G5). */
    private val V2_DEFAULTS: Map<String, Map<String, JsonElement>> = mapOf(
        "foodEntries" to nulls("claudeRef", "claudeFingerprint", "copiedFromId", "importedAt"),
        "foodItems" to nulls("qty", "unit", "ml"),
        "libraryFoods" to nulls("basis", "servingsJson", "archivedAt", "totalGrams", "lastQty", "lastGrams") +
            ("origin" to JsonPrimitive("LEARNED")),
        "waterEntries" to nulls("foodEntryId", "foodItemId") + ("drink" to JsonPrimitive("water")),
        "fastLogs" to mapOf("kind" to JsonPrimitive("PLANNED")),
        "weeklySummaries" to nulls("noticePostedAt"),
    )

    private fun nulls(vararg keys: String): Map<String, JsonElement> = keys.associateWith { JsonNull }

    /** 1 → 2 only fills defaults: a value the record already has always wins. */
    private fun v1ToV2(data: JsonObject): JsonObject = fill(data, V2_DEFAULTS)

    /** The schema-4 columns a v2 record lacks, with their defaults (data-model.md › Schema v4). */
    private val V3_DEFAULTS: Map<String, Map<String, JsonElement>> = mapOf(
        "dayStatuses" to nulls("state") + ("skippedSlots" to JsonPrimitive("")),
    )

    /** 2 → 3 only fills defaults (`state: null`, `skippedSlots: ""`): a value the record already has wins. */
    private fun v2ToV3(data: JsonObject): JsonObject = fill(data, V3_DEFAULTS)

    private fun fill(data: JsonObject, table: Map<String, Map<String, JsonElement>>): JsonObject = JsonObject(
        data.mapValues { (key, value) ->
            val defaults = table[key]
            if (defaults == null || value !is JsonArray) {
                value
            } else {
                JsonArray(value.map { row -> if (row is JsonObject) JsonObject(defaults + row) else row })
            }
        },
    )

    /** The schema-5 column a v3 record lacks (data-model.md › Schema v5). */
    private val V4_DEFAULTS: Map<String, Map<String, JsonElement>> = mapOf("stepDays" to nulls("walkMinutes"))

    /** 3 → 4 fills `walkMinutes: null` and the module's keys as empty (a value the file already has wins). */
    private fun v3ToV4(data: JsonObject): JsonObject {
        val module = mapOf(
            "medSettings" to JsonNull,
            "medications" to JsonArray(emptyList()),
            "medDoses" to JsonArray(emptyList()),
            "medSideEffects" to JsonArray(emptyList()),
            "medTasks" to JsonArray(emptyList()),
        )
        return JsonObject(module + fill(data, V4_DEFAULTS))
    }

    /** The schema-7 columns a v4 record lacks (data-model.md › Schema v7, 016 plan §2.2). */
    private val V5_DEFAULTS: Map<String, Map<String, JsonElement>> = mapOf(
        "medications" to nulls("ingredient", "doseMg", "supplyPerPack", "supplyCount", "supplySetAt") +
            mapOf("eveOn" to JsonPrimitive(true), "eveMin" to JsonPrimitive(EVE_MIN_DEFAULT)),
        "medDoses" to nulls("doseMg"),
    )
    private const val EVE_MIN_DEFAULT = 1200

    /**
     * 4 → 5 fills the v7 module columns (`eveOn = true`, `eveMin = 1200`, nulls) and `medHunger: []` (a value the file
     * already has wins). A file without the module keeps having none: `carriesModule` reads the raw file.
     */
    private fun v4ToV5(data: JsonObject): JsonObject =
        JsonObject(mapOf("medHunger" to JsonArray(emptyList())) + fill(data, V5_DEFAULTS))

    private val steps: Map<Int, (JsonObject) -> JsonObject> =
        mapOf(1 to ::v1ToV2, 2 to ::v2ToV3, 3 to ::v3ToV4, 4 to ::v4ToV5)

    fun upgrade(data: JsonObject, from: Int): JsonObject {
        var current = data
        for (version in from until CURRENT) {
            val step = steps[version]
                ?: throw BackupException(
                    BackupException.Reason.UNSUPPORTED_FORMAT,
                    "no converter $version→${version + 1}",
                )
            current = step(current)
        }
        return current
    }
}
