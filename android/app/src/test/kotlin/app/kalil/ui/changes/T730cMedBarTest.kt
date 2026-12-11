package app.kalil.ui.changes

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeHint
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.WriteClock
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 016 T730c (A-1, FR-MA14): a medication change reaches the change bar only while the medication area is on screen,
 * and „שינויים“ lists MED groups only when it was opened from the area's 🕒 — everywhere else it is as if the module
 * were off (no name, no sentence, no count). Over a real in-memory journal; invented names only.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class T730cMedBarTest {
    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val journal = ChangeJournalRepository(t.db, changes)
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    private fun <T> waitFor(read: () -> T, check: (T) -> Boolean): T {
        val end = System.currentTimeMillis() + WAIT_MS
        while (!check(read()) && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertWithMessage("${read()}").that(check(read())).isTrue()
        return read()
    }

    private fun moduleOnWithATask() = runBlocking {
        val now = t.dayClock.nowMillis()
        t.db.medSettingsDao().upsert(
            app.kalil.data.entity.MedSettingsEntity(createdAt = now, updatedAt = now, enabled = true),
        )
        changes.change(ChangeHint(area = Area.MED)) {
            t.db.medTaskDao().upsert(
                app.kalil.data.entity.MedTaskEntity(
                    id = "t1",
                    kind = app.kalil.core.med.MedTaskKind.BLOOD_TEST,
                    title = "Example lab",
                    dueDay = t.dayClock.today(),
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
    }

    @Test
    fun `A-1 SC-MA1 the bar shows a MED change only inside the area - back on Today it is gone`() {
        val bar = ChangeBarViewModel(journal, t.dayClock).also { made += it }
        moduleOnWithATask()
        // Outside the area (Today): nothing — and no older group resurfaces.
        Thread.sleep(SETTLE_MS)
        assertThat(bar.state.value).isNull()
        bar.medAreaShown(true)
        val shown = waitFor({ bar.state.value }) { it != null }!!
        assertThat(shown.group.area).isEqualTo(Area.MED)
        assertThat(shown.count).isEqualTo(1)
        // Back to Today.
        bar.medAreaShown(false)
        waitFor({ bar.state.value }) { it == null }
    }

    @Test
    fun `A-1 the changes sheet lists MED groups only when opened from the area's clock`() {
        moduleOnWithATask()
        val sheet = ChangesViewModel(journal, t.dayClock).also { made += it }
        sheet.area(null) // the bar's „שינויים“ or More › „שינויים“
        val all = waitFor({ sheet.state.value }) { it != null }!!
        Thread.sleep(SETTLE_MS)
        assertThat(sheet.state.value!!.rows).isEmpty()
        assertThat(all.days).isEmpty()
        sheet.area(Area.MED) // the area's 🕒
        val med = waitFor({ sheet.state.value }) { it != null && it.rows.isNotEmpty() }!!
        assertThat(med.rows.map { it.row.group.area }.distinct()).containsExactly(Area.MED)
        sheet.area(Area.FOOD) // another area's 🕒
        waitFor({ sheet.state.value }) { it != null && it.area == Area.FOOD && it.rows.isEmpty() }
    }
}

private const val WAIT_MS = 5_000L
private const val POLL_MS = 20L
private const val SETTLE_MS = 300L
