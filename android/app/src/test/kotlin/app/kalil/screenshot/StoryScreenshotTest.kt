package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.coach.WeeklyStats
import app.kalil.core.story.StoryInput
import app.kalil.core.story.WeeklyStoryBuilder
import app.kalil.ui.story.StoryScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** 002 T235: the Weekly Story's first card across the matrix (RTL tap zones mirror, numbers isolated). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class StoryScreenshotTest {
    private val story = WeeklyStoryBuilder.build(
        StoryInput(LocalDate.of(2026, 11, 8), WeeklyStats(6, 1980, 5, 120, 3, "3/3", 8400, -0.4), 3, 3, 0),
    )

    @Test
    fun weeklyStory() = captureMatrix("weekly_story") { StoryScreen(story, null, onClose = {}) }
}
