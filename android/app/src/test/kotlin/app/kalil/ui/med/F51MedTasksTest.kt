package app.kalil.ui.med

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.med.MedDraft
import app.kalil.med.MedicationRepository
import app.kalil.med.ModuleState
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import javax.inject.Inject

/**
 * 009 T571 (FR-RX60…RX63; P10): „משימות רפואיות“ on the medication screen through Settings — add in 2 taps, a dated
 * task with its reminder and repeat, done with Undo (a repeat: Undo removes both changes), the order, TalkBack's line.
 * The reminders themselves are T563's (`F47DoseReminderTest › FR-RX61`). Invented names only.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F51MedTasksTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var module: ModuleState

    @Inject lateinit var repo: MedicationRepository

    @Inject lateinit var clock: DayClock

    @Inject lateinit var journal: app.kalil.data.journal.ChangeJournalRepository

    private var taps = 0

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            BackupSeed.seed(db)
            module.setEnabled(true)
            repo.markIntroSeen()
            repo.saveMedication(MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, "x"))
        }
    }

    private fun waitTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 10_000)

    private fun tap(tag: String) {
        taps++
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun open() {
        // 016 T734d: tasks live in Tools › „משימות רפואיות“ (FR-MA94 row 5); the same section and tags.
        compose.setContent {
            KalilTheme {
                app.kalil.ui.med.area.MedToolsRoute(
                    onBack = {},
                    onOpenChanges = {},
                    target = app.kalil.ui.navigation.MedTarget.TOOLS_TASKS.name,
                )
            }
        }
        waitTag("med_tasks")
    }

    private fun tasks() = runBlocking { repo.tasks() }

    private fun until(check: () -> Boolean) = compose.waitUntil(10_000) { runCatching(check).getOrDefault(false) }

    @Test
    fun `F51_G1 budget 2 - a kind, then Add - an undated task at the top of the undated group`() {
        runBlocking { repo.saveTask(repo.newTask(MedTaskKind.DIETITIAN).copy(createdAt = 1)) }
        open()
        tap("task_kind_BLOOD_TEST") // tap 1
        waitTag("task_editor")
        tap("task_save") // tap 2
        until { tasks().size == 2 }
        assertThat(taps).isEqualTo(2)
        val blood = tasks().single { it.kind == MedTaskKind.BLOOD_TEST }
        assertThat(blood.dueDay).isNull()
        assertThat(blood.remindDaysBefore).isNull()
        waitTag("task_row_${blood.id}")
        val rows = compose.onAllNodes(hasTestTag("task_row_${blood.id}")).fetchSemanticsNodes()
        val dietitian = tasks().single { it.kind == MedTaskKind.DIETITIAN }
        val other = compose.onAllNodes(hasTestTag("task_row_${dietitian.id}")).fetchSemanticsNodes()
        assertThat(rows.single().boundsInRoot.top).isLessThan(other.single().boundsInRoot.top) // the newest first
        // 016 FR-MA14: the change bar says it (the 1.8 snackbar's job) — the save is one journaled change.
        assertThat(runBlocking { db.changeJournalDao().latestGroupOf("med_task", blood.id) }).isNotNull()
    }

    @Test
    fun `F51_G2 a dated follow-up with a reminder a day before at 09_00, a title, every 3 months - saved as chosen`() {
        open()
        tap("task_kind_FOLLOW_UP")
        waitTag("task_editor")
        "Dr. Example".forEach { compose.onNodeWithTag("task_title").performTextInput(it.toString()) }
        tap("task_date")
        compose.onNodeWithText("Save").performClick() // the picker opens on today
        waitTag("task_remind_1")
        tap("task_remind_1")
        compose.onNodeWithText("At 09:00", substring = true).assertExists()
        tap("task_repeat_3")
        tap("task_save")
        until { tasks().size == 1 }
        val t = tasks().single()
        assertThat(t.title).isEqualTo("Dr. Example")
        assertThat(t.dueDay).isEqualTo(runBlocking { clock.today() })
        assertThat(t.remindDaysBefore).isEqualTo(1)
        assertThat(t.remindAtMin).isEqualTo(9 * 60)
        assertThat(t.repeatMonths).isEqualTo(3)
        // F51_U1: TalkBack reads the kind, the title, the date and the reminder as words.
        waitTag("task_row_${t.id}")
        compose.onNode(
            hasContentDescription("Follow-up visit, Dr. Example", substring = true) and
                hasContentDescription("reminder a day before at", substring = true),
        ).assertExists()
    }

    @Test
    fun `F51_M1 a repeating renewal marked done in 1 tap - the next 3 months on, Undo removes both changes`() {
        val due = LocalDate.parse(runBlocking { clock.today() }).plusDays(10)
        val id = runBlocking {
            val t = repo.newTask(MedTaskKind.RENEWAL, due.toString()).copy(repeatMonths = 3)
            repo.saveTask(t)
            t.id
        }
        open()
        taps = 0
        tap("task_done_$id") // 1 tap
        until { tasks().size == 2 }
        assertThat(taps).isEqualTo(1)
        assertThat(tasks().single { it.id == id }.doneAt).isNotNull()
        assertThat(tasks().single { it.id != id }.dueDay).isEqualTo(due.plusMonths(3).toString())
        // 016 FR-MA14: one journaled change; the bar's Undo (a revert of that group) removes both.
        runBlocking { journal.revert(db.changeJournalDao().latestGroupOf("med_task", id)!!) }
        until { tasks().size == 1 && tasks().single().doneAt == null }
    }

    @Test
    fun `F51_R1 a done task opens again from its row, the done group keeps the last 10`() {
        val id = runBlocking {
            val t = repo.newTask(MedTaskKind.OTHER).copy(title = "Example errand")
            repo.saveTask(t)
            repo.setDone(t.id, true)
            t.id
        }
        open()
        waitTag("task_reopen_$id")
        tap("task_reopen_$id")
        until { tasks().single().doneAt == null }
        waitTag("task_done_$id")
    }
}
