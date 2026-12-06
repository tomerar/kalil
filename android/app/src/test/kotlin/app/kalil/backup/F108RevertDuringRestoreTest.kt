package app.kalil.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.DayLockAsks
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * F1-08 (H1-5): an Undo that meets a restore (its reads done, the restore commits before its own transaction). Its
 * group is read inside its own transaction, so it finds the journal the restore left (emptied) and writes nothing —
 * never the old rows over the restored data. A restore also drops what pointed at the data before it: the questions
 * waiting for a closed day and the Undo offers.
 */
@RunWith(AndroidJUnit4::class)
class F108RevertDuringRestoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val phone = TestDb() // Sat 2026-11-07 13:00
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val food = FoodRepository(phone.db, phone.dayClock)

    @After fun close() {
        scope.cancel()
        phone.close()
    }

    private fun settings() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") },
    )

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    @Test
    fun `F1-08 a revert started during a restore writes nothing - journal empty, data as in the backup`() =
        runBlocking {
            val request = LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)
            val logged = (food.log(request) as LogOutcome.Logged).undo
            val settings = settings()
            val backup = BackupService(ctx, phone.db, phone.clock, phone.dayClock, settings, testLocal()) {
                error("no folder")
            }
            val parsed = backup.serializer().run { parse(export()) } // the meal is in the backup
            val asks = DayLockAsks()
            val undo = UndoEvents()
            val restore = RestoreService(
                phone.db,
                backup,
                settings,
                { error("no folder") },
                phone.clock,
                dayLockAsks = asks,
                undoEvents = undo,
            )
            asks.post(DayLockAsks.Ask("2026-11-06") {})
            undo.emit(logged)

            // The Undo has read its group and waits for the database (a restore holds it); the restore lands meanwhile.
            val readOutside = CompletableDeferred<Unit>()
            val restored = CompletableDeferred<Unit>()
            food.changes.onRevert("f108") {
                readOutside.complete(Unit)
                restored.await()
                null
            }
            val reverting = scope.async { food.changes.revert(logged.groupId!!) }
            withTimeout(10_000) { readOutside.await() }
            withTimeout(10_000) { restore.restore(parsed, RestoreMode.REPLACE) }
            restored.complete(Unit)
            val r = withTimeout(10_000) { reverting.await() }

            assertThat(r).isNotInstanceOf(RevertResult.Reverted::class.java)
            assertThat(phone.db.changeJournalDao().all()).isEmpty()
            assertThat(food.get(logged.entryId)!!.entry.deletedAt).isNull() // as in the backup
            assertThat(asks.ask.value).isNull()
            assertThat(undo.flow.replayCache).isEmpty()
        }
}
