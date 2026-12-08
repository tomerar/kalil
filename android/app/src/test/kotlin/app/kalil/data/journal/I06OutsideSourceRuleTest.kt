package app.kalil.data.journal

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * I06 / I08 (011 A-5, FR-H47): every entry point outside the app that writes runs its writes under the source it is —
 * the notification receivers (meals, water, close-day, weigh-in, dose, Claude, micro-workouts, fasting) under
 * NOTIFICATION, the widget's cup and the Quick Settings tile under WIDGET, the Health Connect sync under
 * HEALTH_CONNECT. A new receiver without its source fails here (runtime proof: T418 I06, F06ReminderReceiversTest J16,
 * T414e I08, I05HealthConnectSourceTest).
 */
class I06OutsideSourceRuleTest {
    private val main = File("src/main/kotlin/app/kalil")

    private fun source(path: String) = File(main, path).readText()

    private fun assertSource(path: String, source: String) {
        val text = source(path)
        assertWithMessage("$path writes under ChangeSource(Source.$source)")
            .that(
                Regex("""ChangeSource\(\s*(?:$JOURNAL)?Source\.$source\s*\)""").containsMatchIn(text),
            )
            .isTrue()
    }

    @Test
    fun `I06 every notification receiver writes under NOTIFICATION`() {
        listOf(
            "notify/ReminderActionReceiver.kt",
            "notify/MedActionReceiver.kt",
            "notify/ClaudeActionReceiver.kt",
            "movement/MovementAlarms.kt",
            "habits/FastingAlarms.kt",
        ).forEach { assertSource(it, "NOTIFICATION") }
        // Every BroadcastReceiver that can write is one of the above (AlarmTriggers only re-arms and posts).
        val receivers = main.walkTopDown().filter { it.extension == "kt" && "BroadcastReceiver()" in it.readText() }
            .map { it.relativeTo(main).invariantSeparatorsPath }.toSet()
        assertWithMessage("receivers").that(receivers).containsExactly(
            "notify/AlarmTriggers.kt",
            "notify/ReminderActionReceiver.kt",
            "notify/MedActionReceiver.kt",
            "notify/ClaudeActionReceiver.kt",
            "movement/MovementAlarms.kt",
            "habits/FastingAlarms.kt",
        )
    }

    @Test
    fun `I08 the widget cup and the Quick Settings tile write under WIDGET, Health Connect under HEALTH_CONNECT`() {
        assertSource("widget/Widgets.kt", "WIDGET")
        assertSource("widget/WaterTileService.kt", "WIDGET")
        assertSource("health/HealthConnectWeights.kt", "HEALTH_CONNECT")
    }
}

private const val JOURNAL = """app\.kalil\.core\.journal\."""
