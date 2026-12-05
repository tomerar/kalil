package app.kalil.med

import android.Manifest
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.MedActionReceiver
import app.kalil.notify.MedActions
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * 010 T587 (FR-L45, FR-L46, K-14, K-15, A-20): „בוצע“ twice (notification, or the app then the notification) marks
 * once and creates one next repeat; Undo of „סיום טיפול“ never gives two live medications the same notification slot,
 * and with 5 active the medication stays ended.
 */
@RunWith(AndroidJUnit4::class)
class T587TaskAndUndoTest : FlowTest() {
    private val repo by lazy { MedicationRepository(t.db, t.dayClock) }
    private val local = app.kalil.data.testLocal()
    private lateinit var c: AlarmCoordinator

    @Before fun setUp() {
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        kotlinx.coroutines.runBlocking { testModuleState(ctx, t).setEnabled(true) }
    }

    private fun draft(name: String) = MedDraft(name, MedForm.PILL, MedSchedule.DAILY, null, 9 * 60, "as prescribed")

    private fun done(id: String) = Intent(MedActionReceiver.ACTION_TASK_DONE).putExtra(MedActionReceiver.EXTRA_ID, id)

    @Test
    fun `FR-L45 done twice from the notification - one done stamp, one next repeat`() = runTest {
        val task = repo.newTask(MedTaskKind.RENEWAL, "2026-11-07").copy(repeatMonths = 3)
        repo.saveTask(task)
        val actions = MedActions(ctx, t.db, t.dayClock, c, local)
        actions.handle(done(task.id))
        val stamp = repo.tasks().single { it.id == task.id }.doneAt
        t.advance(60_000)
        actions.handle(done(task.id))
        assertThat(repo.tasks().single { it.id == task.id }.doneAt).isEqualTo(stamp)
        assertThat(repo.tasks()).hasSize(2) // the task + ONE next repeat
        // The repository is idempotent too: the app's „בוצע“ after the notification's writes nothing.
        assertThat(repo.setDone(task.id, true, repo.nextRepeat(task))).isEqualTo(MedUndo.Rows())
        assertThat(repo.tasks()).hasSize(2)
    }

    @Test
    fun `R6 the done answer's Undo reverts that change - never his later edit of the task`() = runTest {
        val task = repo.newTask(MedTaskKind.RENEWAL, "2026-11-07")
        repo.saveTask(task)
        MedActions(ctx, t.db, t.dayClock, c, local).handle(done(task.id))
        val nm = shadowOf(ctx.getSystemService(android.app.NotificationManager::class.java))
        val undo = nm.allNotifications.single().actions.single().actionIntent
        val intent = shadowOf(undo).savedIntent
        assertThat(intent.getStringExtra(app.kalil.data.journal.ChangeWriter.EXTRA_GROUP)).isNotNull()
        // In the app he adds a note to the done task (a later change of the same row).
        repo.saveTask(repo.tasks().single { it.id == task.id }.copy(note = "pharmacy closed on Sunday"))
        MedActions(ctx, t.db, t.dayClock, c, local).handle(intent)
        val after = repo.tasks().single { it.id == task.id }
        assertThat(after.note).isEqualTo("pharmacy closed on Sunday") // his edit is not what gets undone
        assertThat(after.doneAt).isNotNull() // changed since: nothing written (FR-H41), never the old inverse
    }

    @Test
    fun `A-20 save A, end A, save B, undo the end - distinct notification slots`() = runTest {
        val a = (repo.saveMedication(draft("Example A")) as MedSave.Saved).id
        val undo = repo.endMedication(a)
        val b = (repo.saveMedication(draft("Example B")) as MedSave.Saved).id
        assertThat(repo.undo(undo)).isTrue()
        val live = repo.medications().filter { it.endedDay == null }
        assertThat(live.map { it.id }).containsExactly(a, b)
        assertThat(live.map { it.notifSlot }.toSet()).hasSize(2)
    }

    @Test
    fun `A-20 with 5 active the undone end keeps the medication ended and says so`() = runTest {
        val a = (repo.saveMedication(draft("Example A")) as MedSave.Saved).id
        val undo = repo.endMedication(a)
        (1..5).forEach { repo.saveMedication(draft("Example $it")) }
        assertThat(repo.undo(undo)).isFalse()
        assertThat(repo.medications().single { it.id == a }.endedDay).isNotNull()
        assertThat(repo.medications().count { it.endedDay == null }).isEqualTo(5)
    }
}
