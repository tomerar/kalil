package app.kalil.med

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.notify.AlarmChannel
import app.kalil.data.testLocal
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.MedActions
import app.kalil.notify.MedAlarmPlanner
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 013 T644 (FR-B02, A-27, F71 E2, P13): every medication notification — the dose reminder, the answer after „Taken“
 * and the task reminder — carries the plain glyph `ic_stat_plain` (no bubble face), on the private notification and on
 * its lock-screen public version alike. `T644NotificationIconsTest` proves no other builder uses it.
 */
@RunWith(AndroidJUnit4::class)
class F71MedicationGlyphTest : FlowTest() {
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val repo by lazy { MedicationRepository(t.db, t.dayClock) }
    private val local = testLocal()
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private lateinit var c: AlarmCoordinator

    @Before fun setUp() {
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        MedAlarmPlanner(ctx, t.db, t.dayClock, local, c)
        kotlinx.coroutines.runBlocking {
            testModuleState(ctx, t).setEnabled(true)
            repo.markIntroSeen()
        }
    }

    private fun goTo(day: Int, h: Int) =
        t.advance(LocalDateTime.of(2026, 11, day, h, 0).atZone(bangkok).toInstant().toEpochMilli() - t.clock.millis())

    private fun assertPlain(what: String, n: Notification) {
        assertWithMessage("$what: main icon").that(n.smallIcon.resId).isEqualTo(R.drawable.ic_stat_plain)
        assertWithMessage("$what: public version").that(n.publicVersion).isNotNull()
        val public = n.publicVersion.smallIcon.resId
        assertWithMessage("$what: public icon").that(public).isEqualTo(R.drawable.ic_stat_plain)
    }

    @Test
    fun `F71_E2 the dose reminder and its answer show the plain glyph, main and public`() = runTest {
        val draft = MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 4, 18 * 60, "as prescribed")
        repo.saveMedication(draft)
        c.recompute()
        goTo(12, 18)
        c.fireNow(AlarmChannel.MED_DOSE)
        val dose = nm.getNotification(MedAlarmPlanner.doseId(0))!!
        assertPlain("dose reminder", dose)
        MedActions(ctx, t.db, t.dayClock, c, local).handle(shadowOf(dose.actions[0].actionIntent).savedIntent)
        assertPlain("dose answer", nm.getNotification(MedAlarmPlanner.answerId(0))!!)
    }

    @Test
    fun `F71_E2 the medical task reminder shows the plain glyph, main and public`() = runTest {
        val task = repo.newTask(MedTaskKind.BLOOD_TEST, "2026-11-10").copy(remindDaysBefore = 0, remindAtMin = 9 * 60)
        repo.saveTask(task)
        c.recompute()
        goTo(10, 9)
        c.fireNow(AlarmChannel.MED_TASK)
        assertPlain("task reminder", nm.getNotification(MedAlarmPlanner.taskTag(task.id), MedAlarmPlanner.TASK_ID)!!)
    }
}
