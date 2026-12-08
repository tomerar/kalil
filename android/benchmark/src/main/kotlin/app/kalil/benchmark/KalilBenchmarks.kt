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
