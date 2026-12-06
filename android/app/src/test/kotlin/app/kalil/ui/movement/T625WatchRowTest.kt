package app.kalil.ui.movement

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.Adherence
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.WorkoutType
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.movement.MovementSummary
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

/**
 * 012 T625 (FR-W12, A-6, A-18): a workout from the watch shows a watch mark and „מהשעון“ with its start time, TalkBack
 * reads it as one sentence, and „ערוך“ opens the ordinary workout editor prefilled; a typed row has no mark.
 */
@RunWith(AndroidJUnit4::class)
class T625WatchRowTest {
    @get:Rule val compose = createComposeRule()

    private val run = WorkoutLogEntity(
        "hc-a",
        Instant.parse("2026-11-07T00:10:00Z").toEpochMilli(),
        0,
        null,
        "2026-11-07",
        WorkoutType.RUN,
        32,
        5_100,
        null,
        MeasureSource.HEALTH_CONNECT,
    )
    private val gym = WorkoutLogEntity("g", 0, 0, null, "2026-11-06", WorkoutType.GYM, 45)

    private fun ui(vararg rows: WorkoutLogEntity) = MovementUi(
        summary = MovementSummary(Adherence(2, 3), 0, null, true, 0, null),
        recent = rows.toList(),
        zone = ZoneId.of("Asia/Bangkok"),
    )

    @Test
    fun `FR-W12 the watch row - mark, start time and one TalkBack sentence - a typed row has none`() {
        compose.setContent { KalilTheme { WorkoutsCard(ui(run, gym)) } }
        compose.onNode(hasContentDescription("Run, 32 minutes, 5.1 km, from the watch")).assertExists()
        compose.onNodeWithText("7:10", substring = true).assertExists() // A-18: the start, from createdAt
        compose.onNodeWithText("from the watch", useUnmergedTree = true).assertExists()
        assertThat(
            compose.onAllNodes(hasContentDescription("from the watch", substring = true)).fetchSemanticsNodes(),
        ).hasSize(1) // the gym row is not marked
    }

    @Test
    fun `F66_R2 A-6 Edit opens the ordinary editor prefilled and saves through onEdit`() {
        var saved: List<Any?>? = null
        compose.setContent {
            KalilTheme {
                WorkoutsCard(ui(run), onEdit = { id, type, min, km, note -> saved = listOf(id, type, min, km, note) })
            }
        }
        compose.onNode(hasContentDescription("Run, 32 minutes, 5.1 km, from the watch")).performClick()
        compose.onNodeWithTag("workout_edit").performClick()
        compose.onNodeWithText("5.1").assertExists() // the distance, prefilled
        val minutes = compose.onNodeWithText("Duration (min)")
        minutes.performTextClearance()
        "40".forEach { minutes.performTextInput(it.toString()) } // one character at a time
        compose.onNodeWithText("Save").performClick()
        assertThat(saved).containsExactly("hc-a", WorkoutType.RUN, 40, 5_100, null).inOrder()
    }
}
