package app.kalil.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.claude.ClaudeFeedScreen
import app.kalil.ui.claude.ClaudeFeedUiState
import app.kalil.ui.claude.FEED_NOT_CONNECTED_TAG
import app.kalil.ui.claude.FeedActions
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleSize
import app.kalil.ui.components.KalilBubble
import app.kalil.ui.components.LocalBubbleMotion
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 013 T651 part B: the design review's behaviour fixes (DS-2, DS-4, DS-5, DS-9), each red on the old code. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T651ReviewFixesTest {
    @get:Rule val compose = createComposeRule()

    /**
     * BUG-129 (DS-9): „בהמשך היום“ under each meal was onSurfaceVariant at 70 % — about 3.8:1 on cream, under
     * AA's 4.5:1
     * for small text. Measured on the colour the text is laid out with, composited over the cream.
     */
    @Test
    fun `BUG-129 DS-9 Later today meets AA contrast on cream`() {
        var background = Color.Unspecified
        compose.setContent {
            KalilTheme(darkTheme = false) {
                background = MaterialTheme.colorScheme.background
                app.kalil.ui.food.FoodDayScreen(TodaySamples.emptyDay)
            }
        }
        compose.waitForIdle()
        // The colour the text is drawn with (its layout's style), over the cream it sits on.
        val node = compose.onAllNodesWithText("Later today")[0].fetchSemanticsNode()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val ink = layouts.single().layoutInput.style.color
        val ratio = contrast(ink.compositeOver(background), background)
        assertWithMessage("Later today contrast ($ink)").that(ratio).isAtLeast(4.5)
    }

    /**
     * BUG-131 (DS-2, brand README): on a light surface the cream bubble had no outline (1.12:1 against cream).
     * It now has
     * a 1 dp ink outline at 12 %; on a dark surface it is drawn as it is.
     */
    @Test
    fun `BUG-131 DS-2 the bubble has its 1 dp ink outline on light surfaces only`() {
        val dark = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalBubbleMotion provides false) {
                KalilTheme(darkTheme = dark.value) {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Row {
                            KalilBubble(BubbleKind.WELCOME, BubbleSize.LARGE, Modifier.testTag("bubble"))
                            Image(
                                painterResource(BubbleKind.WELCOME.drawable),
                                null,
                                Modifier.size(BubbleSize.LARGE.size).testTag("plain"),
                            )
                        }
                    }
                }
            }
        }

        fun render(night: Boolean): Pair<Bitmap, Bitmap> {
            dark.value = night
            compose.waitForIdle()
            val art = compose.onNodeWithTag("bubble", useUnmergedTree = true).captureToImage().asAndroidBitmap()
            val plain = compose.onNodeWithTag("plain", useUnmergedTree = true).captureToImage().asAndroidBitmap()
            return art to plain
        }
        val (lightBubble, lightPlain) = render(night = false)
        val changed = lightBubble.pixels().zip(lightPlain.pixels()).count { (a, b) -> a != b }
        assertWithMessage("outlined pixels on light").that(changed).isAtLeast(100)
        // Only darker (ink), never lighter: an outline, not a glow.
        val lighter = lightBubble.pixels().zip(lightPlain.pixels())
            .count { (a, b) -> Color(a).luminance() > Color(b).luminance() + 0.01f }
        assertThat(lighter).isEqualTo(0)
        val (darkBubble, darkPlain) = render(night = true)
        assertThat(darkBubble.pixels().toList()).isEqualTo(darkPlain.pixels().toList())
    }

    /** DS-4: the not-connected feed shows what lands there (THINKING) under the banner; its link stays the action. */
    @Test
    fun `DS-4 the not-connected Claude feed - an empty state under the banner`() {
        compose.setContent {
            KalilTheme { ClaudeFeedScreen(ClaudeFeedUiState(syncConfigured = false), FeedActions()) }
        }
        compose.onNodeWithText("Claude isn't connected yet.", substring = true).assertExists()
        compose.onNodeWithTag(FEED_NOT_CONNECTED_TAG).assertIsDisplayed()
        compose.onNodeWithText("Connect Claude and its messages land here.").assertIsDisplayed()
    }

    /** DS-5: the empty Weight area says what it will show. */
    @Test
    fun `DS-5 the empty Weight area - a title and a line under the bubble`() {
        compose.setContent {
            KalilTheme {
                app.kalil.ui.areas.WeightAreaScreen(
                    ProgressSamples.sample.copy(trend = emptyList(), latestTrendKg = null),
                    emptyList(),
                    onBack = {},
                    onOpenChanges = {},
                    onWeigh = {},
                    onEdit = { _, _ -> },
                    onDelete = {},
                )
            }
        }
        compose.onNodeWithText("No weigh-ins yet").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Your weight trend shows here after your first weigh-in.").assertExists()
    }

    private fun Bitmap.pixels(): IntArray {
        val out = IntArray(width * height)
        getPixels(out, 0, width, 0, 0, width, height)
        return out
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
