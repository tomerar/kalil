package app.kalil.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayKind
import app.kalil.core.day.DayReading
import app.kalil.core.day.Lapse
import app.kalil.core.day.PendingPhoto
import app.kalil.core.day.Size
import app.kalil.core.day.SizeChip
import app.kalil.core.model.MealSlot
import app.kalil.core.today.NextAction
import app.kalil.day.CloseDayData
import app.kalil.day.KnownOption
import app.kalil.day.OpenMeal
import app.kalil.day.PendingItem
import app.kalil.ui.closeday.CloseDayActions
import app.kalil.ui.closeday.CloseDayContent
import app.kalil.ui.today.LapseCard
import app.kalil.ui.today.YesterdayCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 008 T554 (SC-E7, D-48 first-time audit): the close-day sheet's body and the morning cards across the matrix
 * (he/en, light/dark, 100/200 %) — the surfaces a first-time look has to understand without help.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CloseDayScreenshotTest {
    private fun sizes(light: Int, regular: Int, big: Int) =
        listOf(SizeChip(Size.LIGHT, light), SizeChip(Size.REGULAR, regular), SizeChip(Size.BIG, big))

    private val evening = CloseDayData(
        day = "2026-11-07",
        today = true,
        yesterday = false,
        reading = DayReading(
            DayKind.OPEN,
            null,
            listOf(MealSlot.LUNCH, MealSlot.DINNER),
            emptySet(),
            listOf(PendingPhoto("p1", MealSlot.SNACK, 0L, photoMissing = true)),
        ),
        open = listOf(
            OpenMeal(MealSlot.LUNCH, sizes(380, 560, 780), KnownOption.Yesterday(listOf("e1"), 520)),
            OpenMeal(MealSlot.DINNER, sizes(450, 650, 900), KnownOption.Usual("f1", "Shakshuka", 420)),
        ),
        pending = listOf(PendingItem("p1", MealSlot.SNACK, 16 * 60 + 40, null, missing = true, sizes(120, 200, 320))),
        hasEntries = true,
        windowSlots = setOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER),
    )

    @Test
    fun `F41_U1 F43_U1 the close-day sheet - two open meals, one photo waiting, the footer`() =
        captureMatrix("close_day_sheet") {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                CloseDayContent(evening, confirmFasted = false, actions = CloseDayActions())
            }
        }

    @Test
    fun `F44_U1 the morning - yesterday card with its line, the lapse line alone`() = captureMatrix("morning_cards") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                YesterdayCard(NextAction.Yesterday(listOf(MealSlot.DINNER), 1), Lapse.MISSED, {}, {})
                LapseCard(Lapse.BACK, {})
                LapseCard(Lapse.CALM, {})
            }
        }
    }
}
