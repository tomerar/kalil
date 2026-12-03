package app.kalil.ui.movement

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.habits.Adherence
import app.kalil.movement.MovementSettings
import app.kalil.movement.MovementSummary
import app.kalil.movement.WalkWeek
import app.kalil.ui.settings.MovementSettingsActions
import app.kalil.ui.settings.MovementSettingsContent
import app.kalil.ui.settings.MovementSettingsUi
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private val summary = MovementSummary(Adherence(1, 3), 0, null, false, 0, 4200)
private val walk = WalkWeek(minutes = 70, goal = 105, target = 150)
private val BANNED = listOf("cleared", "safe for you", "approved", "מאושר", "בטוח לך")

private fun described(text: String) = SemanticsMatcher("description contains $text") { node ->
    // Hebrew numbers carry bidi marks (formatNumber); the words and digits are what TalkBack reads.
    node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { text in it.filterNot(::isBidiMark) } == true
}

private fun isBidiMark(c: Char) = c in "\u200E\u200F\u202A\u202B\u202C\u202D\u202E\u2066\u2067\u2068\u2069"

/** 009 T564 (FR-RX42, RX43, NC-2 (a)): the walking bar in Progress › Workouts and the goal setting's words. */
@RunWith(AndroidJUnit4::class)
class F50WalkingBarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F50_B1 steps off or not granted - no number, the bar says how to turn steps on`() {
        compose.setContent { KalilTheme { WorkoutsCard(MovementUi(summary = summary, stepsOn = false, walk = walk)) } }
        compose.onNodeWithTag(TAG_WALK).assertDoesNotExist()
        compose.onNodeWithTag(TAG_WALK_OFF).assertExists()
        compose.onNodeWithText("Walking minutes show here once you turn on", substring = true).assertExists()
        compose.onNodeWithText("70", substring = true).assertDoesNotExist()
    }

    @Test
    fun `F50_M2 NC-2 a - the bar is part of Movement for everyone, module on or off`() {
        // WorkoutsCard reads no module state: the walking bar is a general Movement feature (P11, FR-RX43).
        compose.setContent { KalilTheme { WorkoutsCard(MovementUi(summary = summary, stepsOn = true, walk = walk)) } }
        compose.onNodeWithTag(TAG_WALK).assertExists()
        compose.onNodeWithText("Walking this week:", substring = true).assertExists()
    }

    @Test
    fun `F50_U1 the goal setting - WHO goal, ask the doctor, never cleared - TalkBack reads both numbers`() {
        var target: Int? = null
        compose.setContent {
            KalilTheme {
                androidx.compose.foundation.layout.Column {
                    WalkingBar(walk, stepsOn = true)
                    MovementSettingsContent(
                        MovementSettingsUi(settings = MovementSettings(walkTarget = 150), stepsOn = true),
                        stepsAvailable = true,
                        actions = MovementSettingsActions(onWalkTarget = { target = it }),
                        stepsFirst = true,
                    )
                }
            }
        }
        compose.onNodeWithTag(TAG_WALK).assert(described("Walking this week: 70 of 105 minutes"))
        compose.onNodeWithText("Weekly walking target: 150 min").assertExists()
        compose.onNodeWithText(
            "A general health goal (World Health Organization). What suits you — check with your doctor.",
        ).assertExists()
        compose.onNodeWithContentDescription("More: Weekly walking target: 150 min").performClick()
        assertThat(target).isEqualTo(160)
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val words = listOf(R.string.walk_target_note, R.string.walk_week, R.string.walk_steps_off)
            .joinToString(" ") { ctx.getString(it) }
        BANNED.forEach { assertThat(words.lowercase()).doesNotContain(it) }
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "iw")
class F50WalkingBarHebrewTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F50_U1 Hebrew - the bar and the goal note in Hebrew, numbers kept left-to-right`() {
        compose.setContent {
            KalilTheme {
                androidx.compose.foundation.layout.Column {
                    WalkingBar(walk, stepsOn = true)
                    MovementSettingsContent(
                        MovementSettingsUi(stepsOn = true),
                        stepsAvailable = true,
                        actions = MovementSettingsActions(),
                        stepsFirst = true,
                    )
                }
            }
        }
        compose.onNodeWithText("הליכה השבוע:", substring = true).assertExists()
        compose.onNodeWithTag(TAG_WALK).assert(described("הליכה השבוע: 70 מתוך 105 דקות"))
        compose.onNodeWithText("יעד כללי לבריאות (ארגון הבריאות העולמי). מה מתאים לך — בדוק עם הרופא.")
            .assertExists()
    }
}
