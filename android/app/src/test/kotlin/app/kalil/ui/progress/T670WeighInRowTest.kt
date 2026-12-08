package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 014 T670 (plan §3.4): a weight row with a weigh-in opens that weigh-in's editor; other days open nothing. Its own
 * class without native graphics or screen qualifiers: under those Robolectric never idles with the dialog open (the
 * same dialog alone shows it), while T604/T610 open it fine in this setup.
 */
@RunWith(AndroidJUnit4::class)
class T670WeighInRowTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)

    @Test
    fun `F81_G4 a weight row with a weigh-in opens that weigh-in's editor, other days open nothing`() {
        val weight = ProgressUiState(
            loading = false,
            trend = (0 until 30).map { 93.0 - it * 0.05 },
            weighIns = (0 until 30).filter { it % 3 == 0 }.map { it to 93.1 - it * 0.05 },
            firstDay = today.minusDays(29),
            today = today,
        )
        val row = WeightEntryEntity("w1", 0, 0, logicalDay = today.minusDays(3).toString(), kg = 91.2)
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.WEIGHT,
                        ChartRange.WEEK,
                        null,
                        ChartFullData(loading = false, today = today),
                        weight,
                        listOf(row),
                        ChartFullActions(),
                    )
                }
            }
        }
        compose.onNodeWithTag(FULL_TAG).performScrollToKey("table")
        compose.waitForIdle()
        val rows = compose.onAllNodesWithTag(TABLE_ROW_TAG).fetchSemanticsNodes()
        assertThat(rows.map { it.config.getOrNull(SemanticsActions.OnClick) != null })
            .containsExactly(false, false, false, true, false, false, false).inOrder()
        compose.onAllNodesWithTag(TABLE_ROW_TAG)[3].performClick()
        compose.waitForIdle()
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithTag("weight_delete").assertExists()
    }
}
