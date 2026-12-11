package app.kalil.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val PACKAGE = "app.kalil.benchmark" // the benchmark build installs next to the real app
private const val ITERATIONS = 10
private const val WAIT_MS = 5_000L

/** SC-D2/SC-D3: cold start to Today and Today scrolling (jank < 1 %) with the Baseline Profile applied. */
@RunWith(AndroidJUnit4::class)
class TodayBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test
    fun startupToToday() = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = ITERATIONS,
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.Partial(),
    ) {
        pressHome()
        startActivityAndWait()
    }

    @Test
    fun scrollToday() = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = ITERATIONS,
        compilationMode = CompilationMode.Partial(),
        setupBlock = { startActivityAndWait() },
    ) {
        val list = device.findObject(By.scrollable(true)) ?: return@measureRepeated
        list.setGestureMargin(device.displayWidth / GESTURE_MARGIN)
        list.fling(Direction.DOWN)
        list.fling(Direction.UP)
    }

    private companion object {
        const val GESTURE_MARGIN = 5
    }
}

/**
 * 014 T685 (SC-V4): Food scrolling (the meal timeline, the "now" pulse) — < 5 % janky frames, no frozen frames, against
 * the 1.9.3 baseline (ops/manual-tests.md › "Performance 1.9.4"). Opens the Food tab by its label (English or Hebrew).
 */
@RunWith(AndroidJUnit4::class)
class FoodBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test
    fun scrollFood() = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = ITERATIONS,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            (device.findObject(By.text("Food")) ?: device.findObject(By.text("אוכל")))?.click()
            device.wait(Until.hasObject(By.scrollable(true)), WAIT_MS)
        },
    ) {
        val list = device.findObject(By.scrollable(true)) ?: return@measureRepeated
        list.setGestureMargin(device.displayWidth / GESTURE_MARGIN)
        list.fling(Direction.DOWN)
        list.fling(Direction.UP)
    }

    private companion object {
        const val GESTURE_MARGIN = 5
    }
}

/**
 * 015 T716 (SC-D5, F90 E1): scrub across weight YEAR in the full view, then across the calories-and-weight pair — < 5 %
 * janky frames, no frozen frames. Needs a year of weigh-ins in the benchmark build (questions #9): with none, the run
 * measures empty charts. Labels are found in English or Hebrew.
 */
@RunWith(AndroidJUnit4::class)
class ChartsBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test
    fun scrubWeightYear() = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = ITERATIONS,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            (device.findObject(By.text("Progress")) ?: device.findObject(By.text("התקדמות")))?.click()
            (device.findObject(By.text("Weight")) ?: device.findObject(By.text("משקל")))?.click()
            device.waitForIdle()
            val full = device.findObject(By.descContains("full screen"))
                ?: device.findObject(By.descContains("מסך מלא"))
            full?.click()
            (device.findObject(By.text("Year")) ?: device.findObject(By.text("שנה")))?.click()
            device.waitForIdle()
        },
    ) {
        scrubAcross()
        // The pair sits below the tiles: scroll to it and scrub it too.
        device.findObject(By.scrollable(true))?.fling(Direction.DOWN)
        scrubAcross()
        device.findObject(By.scrollable(true))?.fling(Direction.UP)
    }

    /** A slow sideways drag across the middle of the screen: one selected day after another. */
    private fun androidx.benchmark.macro.MacrobenchmarkScope.scrubAcross() {
        val y = device.displayHeight / 2
        device.swipe(device.displayWidth / EDGE, y, device.displayWidth - device.displayWidth / EDGE, y, STEPS)
    }

    private companion object {
        const val EDGE = 10
        const val STEPS = 120
    }
}

/**
 * 016 T736 (plan §9): open the medication area from More, beside opening the Weight area the same way — the area's
 * frames should be no slower than Weight's on the same phone. Needs the medication module on and one medication in the
 * benchmark build (an owner step, `ops/manual-tests.md` › "QA pass 1.9.7"); with it off, the tile is not there and the
 * run measures nothing. Labels are found in English or Hebrew.
 */
@RunWith(AndroidJUnit4::class)
class MedAreaOpen {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test
    fun openMedArea() = openFromMore("Medication", "טיפול תרופתי")

    @Test
    fun openWeightArea() = openFromMore("Weight", "משקל")

    private fun openFromMore(en: String, he: String) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = ITERATIONS,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            (device.findObject(By.text("More")) ?: device.findObject(By.text("עוד")))?.click()
            device.wait(Until.hasObject(By.text(en)), WAIT_MS) || device.wait(Until.hasObject(By.text(he)), WAIT_MS)
        },
    ) {
        (device.findObject(By.text(en)) ?: device.findObject(By.text(he)))?.click()
        device.waitForIdle()
        device.pressBack()
        device.waitForIdle()
    }
}

/**
 * Generates the Baseline Profile for Today and the capture path (owner action on a device:
 * `./gradlew :benchmark:connectedBenchmarkAndroidTest -P android.testInstrumentationRunnerArguments.class=
 * app.kalil.benchmark.BaselineProfileGenerator`, then copy the result to app/src/main/baseline-prof.txt).
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = PACKAGE) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.scrollable(true)), WAIT_MS)
        device.findObject(By.scrollable(true))?.fling(Direction.DOWN)
        device.findObject(By.descContains("Snap a meal"))?.longClick() // capture menu
        device.pressBack()
    }
}
