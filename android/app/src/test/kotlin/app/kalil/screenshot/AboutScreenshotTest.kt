package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.about.AboutPage
import app.kalil.ui.about.AboutScreen
import app.kalil.ui.about.CalcExplain
import app.kalil.ui.about.CalcSection
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.settings.DataCredits
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 013 T648 (FR-I01, FR-I02, placement-map rows 21–23): the three pages of „על קליל“ across the matrix (page 1 with the
 * food-data credits standing in for the Hilt-bound About content), and the two new links on Today and Progress.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AboutScreenshotTest {
    private val normal = MATRIX.filter { it.fontScale == 1f }

    @Test
    fun `row 21 What Kalil is - WELCOME, wordmark, tagline`() = captureMatrix("about_what") {
        AboutScreen(AboutPage.WHAT, null) { DataCredits() }
    }

    @Test
    fun `row 22 How Kalil calculates - the example`() = captureMatrix("about_calc") {
        AboutScreen(AboutPage.CALC, CalcExplain.example())
    }

    @Test
    fun `FR-I02 How Kalil calculates - opened at the weekly learning`() = captureMatrix("about_calc_weekly", normal) {
        AboutScreen(AboutPage.CALC, CalcExplain.example().copy(example = false, learnedKcal = 2480), CalcSection.WEEKLY)
    }

    @Test
    fun `row 23 A-22 the brand - eight moods`() = captureMatrix("about_brand") { AboutScreen(AboutPage.BRAND, null) }

    @Test
    fun `FR-I02 Today - the link under the calorie line`() = captureMatrix("today_calc_link", normal) {
        TodayScreen(TodaySamples.lunchtime, {}, onHowCalculated = {})
    }

    @Test
    fun `FR-I02 Progress targets - the link`() = captureMatrix("progress_target_calc_link", normal) {
        // 014 T675 (D-110): the targets and their link are the Calories full view's „איך נקבע היעד“.
        app.kalil.ui.progress.ChartFullScreen(
            app.kalil.core.chart.ChartTopic.CALORIES,
            app.kalil.core.chart.ChartRange.MONTH,
            app.kalil.ui.navigation.ChartFullDest.TARGET,
            ProgressSamples.calories,
            ProgressSamples.sample,
            emptyList(),
            app.kalil.ui.progress.ChartFullActions(onHowCalculated = {}),
        )
    }
}
