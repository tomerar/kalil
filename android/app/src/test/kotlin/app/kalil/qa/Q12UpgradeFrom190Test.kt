package app.kalil.qa

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.KalilDatabase
import app.kalil.data.KalilDatabaseFactory
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Q12 (1.9.1 finish, Phase 7): the update from 1.9.0 keeps everything. 1.9.0 and 1.9.1 share schema 6 (frozen:
 * `MigrationTest` FROZEN_V6_SHA256), so the update opens the same file with no migration: a file written with real-
 * shaped data — the seed, the medication module, journaled changes and a delete — reopens by the new version with
 * every row of every table, the schema hash of 6.json, and a 1.9.0 change still undoable.
 */
@RunWith(AndroidJUnit4::class)
class Q12UpgradeFrom190Test {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @After fun clean() {
        ctx.deleteDatabase(KalilDatabase.NAME)
    }

    private fun clock(db: KalilDatabase) = DayClock(
        Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), ZoneId.of("Asia/Bangkok")),
        db.profileDao(),
    ) { ZoneId.of("Asia/Bangkok") }

    /** Every table's row count, read straight from SQLite. */
    private suspend fun counts(db: KalilDatabase): Map<String, Int> = withContext(Dispatchers.IO) {
        val tables = db.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
                "AND name NOT IN ('android_metadata', 'room_master_table')",
            null,
        ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        tables.associateWith { t ->
            db.query("SELECT COUNT(*) FROM `$t`", null).use {
                it.moveToFirst()
                it.getInt(0)
            }
        }
    }

    private suspend fun identityHash(db: KalilDatabase) = withContext(Dispatchers.IO) {
        db.query("SELECT identity_hash FROM room_master_table", null).use {
            it.moveToFirst()
            it.getString(0)
        }
    }

    @Test
    fun `Q12 an update from 1_9_0 - schema 6 as frozen, every row of every table, a 1_9_0 change still undoable`() =
        runTest {
            val old = KalilDatabaseFactory.create(ctx) // 1.9.0 writes its file
            val dayClock = clock(old)
            val changes = ChangeWriter(old, dayClock, WriteClock.forDatabase(dayClock, old))
            val food = FoodRepository(old, dayClock, WriteClock.forDatabase(dayClock, old), changes = changes)
            BackupSeed.seed(old)
            BackupSeed.seedV4(old) // the medication module on, doses, a side effect, a task
            val soup = food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("מרק עדשים", 350.0, 320.0, 18.0, 40.0, 8.0, ItemOrigin.MANUAL)),
                    MealSlot.DINNER,
                ),
            ).entryId
            food.softDeleteMany(listOf(soup))
            val before = counts(old)
            assertThat(before.getValue("change_journal")).isAtLeast(2)
            old.close() // the update is installed

            val new = KalilDatabaseFactory.create(ctx) // 1.9.1 opens the same file
            try {
                // on purpose (016 T721): the reopened file carries the current frozen schema (7 since 1.9.7); the
                // 6 → 7 upgrade with module data is MigrationTest F97_G1.
                val schema = File("schemas/app.kalil.data.KalilDatabase/${KalilDatabase.VERSION}.json").readText()
                assertThat(schema).contains("\"identityHash\": \"${identityHash(new)}\"")
                assertThat(counts(new)).isEqualTo(before)
                assertThat(new.profileDao().get()).isNotNull()
                // The 1.9.0 delete is still in „שינויים“ and its Restore brings the soup back.
                val newClock = clock(new)
                val writer = ChangeWriter(new, newClock, WriteClock.forDatabase(newClock, new))
                val journal = ChangeJournalRepository(new, writer)
                val delete = new.journalGroups().last()
                assertThat(delete.rowIds).contains(soup)
                journal.revert(delete.groupId)
                assertThat(new.foodEntryDao().get(soup)!!.deletedAt).isNull()
            } finally {
                new.close()
            }
        }
}
