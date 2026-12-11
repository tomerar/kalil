package app.kalil.med

import app.kalil.notify.MedAlarmPlanner
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 009 plan §5 (T563): the module's notification ids and request codes (8100–8399) are used by nothing else in the app,
 * and its own ids never overlap.
 */
class NotificationIdsTest {
    private val sources = File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.toList()

    @Test
    fun `no other source uses a constant in 8100-8399 as an id or a request code`() {
        val number = Regex("""(?<![\w.])8[1-3]\d\d(?![\w.])""")
        val outside = sources.filterNot { it.name.startsWith("Med") }.flatMap { f ->
            f.readLines().filter { l -> number.containsMatchIn(l) && "stepsWeek" !in l }.map { "${f.name}: $it" }
        }
        assertWithMessage("8100–8399 belong to the medication module").that(outside).isEmpty()
    }

    @Test
    fun `dose, answer, evening and task ids never overlap - a task's notification is its own tag (R3)`() {
        val dose = (0 until MedicationRepository.MAX_ACTIVE).map { MedAlarmPlanner.doseId(it) }
        val answer = (0 until MedicationRepository.MAX_ACTIVE).map { MedAlarmPlanner.answerId(it) }
        assertThat(dose.intersect(answer.toSet())).isEmpty()
        assertThat(MedAlarmPlanner.TASK_ID).isNotIn(dose + answer)
        assertThat(MedAlarmPlanner.TASK_ID).isIn(8150..8189)
        assertThat((dose + answer).all { it in 8100..8114 }).isTrue()
        // 016 FR-MA60: the evening notice has its own range; dose ids are unchanged (8100–8104).
        val eve = (0 until MedicationRepository.MAX_ACTIVE).map { MedAlarmPlanner.eveId(it) }
        assertThat(eve.intersect((dose + answer).toSet())).isEmpty()
        assertThat(eve.all { it in 8120..8124 }).isTrue()
        assertThat(dose).containsExactly(8100, 8101, 8102, 8103, 8104).inOrder()
        assertThat(MedAlarmPlanner.TASK_ID).isNotIn(eve)
        val tags = (0 until 500).map { MedAlarmPlanner.taskTag("task-$it") }
        assertThat(tags).containsNoDuplicates()
    }

    @Test
    fun `A-12 one request code per target - 8300 the area, 8301 the summary, 8302 the tasks`() {
        val codes = app.kalil.ui.navigation.MedTarget.entries.map { app.kalil.ui.navigation.MedLinks.requestCode(it) }
        assertThat(codes).containsExactly(8300, 8301, 8302).inOrder()
    }
}
