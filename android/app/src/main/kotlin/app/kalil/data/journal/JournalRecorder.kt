package app.kalil.data.journal

import android.database.Cursor
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.RowKey
import app.kalil.data.KalilDatabase
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 011 T603 (FR-H40, R61, A-4): records every row a change group writes, so no write path can be missed.
 *
 * SQLite TEMP triggers on each journaled table (`JournalTables.ALL`) copy a row's pre-image into a TEMP shadow table on
 * its first UPDATE/DELETE and note each inserted id — only while a change is active (`cj_on` has a row), and only on
 * the connection of the change's transaction (TEMP objects are per connection; Room runs a transaction on one).
 * At commit, [touched] pairs each pre-image with the row as it is now. The TEMP objects are not part of the schema,
 * the backup or the data repo; they are re-created when a connection lacks them.
 */
internal object JournalRecorder {
    private const val ON = "cj_on"
    private const val TOUCHED = "cj_touched"

    private fun shadow(table: String) = "cj_b_$table"

    /** Inside the change's transaction: makes sure the triggers exist on this connection, then starts recording. */
    fun begin(db: KalilDatabase) {
        val sql = db.openHelper.writableDatabase
        if (!installed(sql)) install(sql)
        sql.execSQL("DELETE FROM $TOUCHED")
        JournalTables.ALL.forEach { sql.execSQL("DELETE FROM ${shadow(it)}") }
        sql.execSQL("INSERT INTO $ON (x) VALUES (1)")
    }

    /** Stops recording and returns each touched row: its pre-image (null = inserted) and the row now. */
    fun end(db: KalilDatabase): List<Touched> {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("DELETE FROM $ON")
        val keys = sql.query("SELECT tbl, rid FROM $TOUCHED ORDER BY seq").use { c ->
            buildList { while (c.moveToNext()) add(RowKey(c.getString(0), c.getString(1))) }
        }
        val out = keys.groupBy { it.table }.flatMap { (table, rows) ->
            val ids = rows.map { it.rowId }
            val before = read(sql, shadow(table), ids)
            val after = read(sql, table, ids)
            ids.map { id -> Touched(RowKey(table, id), before[id], after[id]) }
        }.sortedBy { keys.indexOf(it.key) }
        sql.execSQL("DELETE FROM $TOUCHED")
        keys.map { it.table }.distinct().forEach { sql.execSQL("DELETE FROM ${shadow(it)}") }
        return out
    }

    /** Rows of [table] (or its shadow) by id, each as a column → value map. */
    fun read(sql: SupportSQLiteDatabase, table: String, ids: List<String>): Map<String, JsonObject> {
        if (ids.isEmpty()) return emptyMap()
        val out = mutableMapOf<String, JsonObject>()
        ids.chunked(CHUNK).forEach { chunk ->
            val marks = chunk.joinToString(",") { "?" }
            sql.query(SimpleSQLiteQuery("SELECT * FROM `$table` WHERE id IN ($marks)", chunk.toTypedArray())).use { c ->
                while (c.moveToNext()) {
                    val row = rowOf(c)
                    out[(row["id"] as JsonPrimitive).content] = row
                }
            }
        }
        return out
    }

    private fun rowOf(c: Cursor): JsonObject = JsonObject(
        (0 until c.columnCount).associate { i ->
            c.getColumnName(i) to when (c.getType(i)) {
                Cursor.FIELD_TYPE_NULL -> JsonNull
                Cursor.FIELD_TYPE_INTEGER -> JsonPrimitive(c.getLong(i))
                Cursor.FIELD_TYPE_FLOAT -> JsonPrimitive(c.getDouble(i))
                else -> JsonPrimitive(c.getString(i))
            }
        },
    )

    private fun installed(sql: SupportSQLiteDatabase): Boolean =
        sql.query("SELECT COUNT(*) FROM sqlite_temp_master WHERE type = 'trigger' AND name LIKE 'cj_%'").use {
            it.moveToFirst() && it.getInt(0) == JournalTables.ALL.size * TRIGGERS_PER_TABLE
        }

    private fun install(sql: SupportSQLiteDatabase) {
        sql.execSQL("CREATE TEMP TABLE IF NOT EXISTS $ON (x INTEGER)")
        sql.execSQL(
            "CREATE TEMP TABLE IF NOT EXISTS $TOUCHED (seq INTEGER PRIMARY KEY AUTOINCREMENT, tbl TEXT NOT NULL, " +
                "rid TEXT NOT NULL, UNIQUE (tbl, rid))",
        )
        val active = "WHEN EXISTS (SELECT 1 FROM $ON)"
        JournalTables.ALL.forEach { t ->
            val b = shadow(t)
            sql.execSQL("CREATE TEMP TABLE IF NOT EXISTS $b AS SELECT * FROM main.`$t` WHERE 0")

            // The pre-image is kept only at a row's first touch in the change (a row the change inserted has none),
            // and also before an INSERT: an INSERT OR REPLACE / upsert over an existing id keeps what it replaced.
            fun keep(ref: String) = "INSERT INTO $b SELECT * FROM `$t` WHERE id = $ref " +
                "AND NOT EXISTS (SELECT 1 FROM $TOUCHED WHERE tbl = '$t' AND rid = $ref); " +
                "INSERT OR IGNORE INTO $TOUCHED (tbl, rid) VALUES ('$t', $ref);"
            sql.execSQL(
                "CREATE TEMP TRIGGER IF NOT EXISTS cj_u_$t BEFORE UPDATE ON `$t` $active BEGIN ${keep("OLD.id")} END",
            )
            sql.execSQL(
                "CREATE TEMP TRIGGER IF NOT EXISTS cj_d_$t BEFORE DELETE ON `$t` $active BEGIN ${keep("OLD.id")} END",
            )
            sql.execSQL(
                "CREATE TEMP TRIGGER IF NOT EXISTS cj_i_$t BEFORE INSERT ON `$t` $active BEGIN ${keep("NEW.id")} END",
            )
        }
    }

    /** One touched row. [before] null = the change inserted it; [after] null = it is gone (never for user data). */
    data class Touched(val key: RowKey, val before: JsonObject?, val after: JsonObject?)

    private const val CHUNK = 500
    private const val TRIGGERS_PER_TABLE = 3
}
