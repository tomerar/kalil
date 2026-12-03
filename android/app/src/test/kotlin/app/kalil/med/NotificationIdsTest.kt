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
    fun `dose, answer and task ids never overlap - a task's notification is its own tag (R3)`() {
        val dose = (0 until MedicationRepository.MAX_ACTIVE).map { MedAlarmPlanner.doseId(it) }
        val answer = (0 until MedicationRepository.MAX_ACTIVE).map { MedAlarmPlanner.answerId(it) }
        assertThat(dose.intersect(answer.toSet())).isEmpty()
        assertThat(MedAlarmPlanner.TASK_ID).isNotIn(dose + answer)
        assertThat(MedAlarmPlanner.TASK_ID).isIn(8150..8189)
        assertThat((dose + answer).all { it in 8100..8114 }).isTrue()
        val tags = (0 until 500).map { MedAlarmPlanner.taskTag("task-$it") }
        assertThat(tags).containsNoDuplicates()
    }
}
