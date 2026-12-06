package app.kalil.coach

import android.app.Application
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.habits.HabitsRepository
import app.kalil.habits.InsightsLoader
import app.kalil.movement.MovementRepository
import app.kalil.ui.progress.WeeklySummaryCard
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * F11 U1 (added 1.9.1 finish): the first Sunday after install, only Thursday to Saturday logged — the summary counts
 * those 3 days, averages over them (no zeros for the days before install), and the card says "3 of 7"; en + he.
 */
@RunWith(AndroidJUnit4::class)
class F11FirstWeekSummaryTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val ctx = ApplicationProvider.getApplicationContext<Application>()

    @After fun close() = t.close()

    private fun firstWeek(daysLogged: String, average: String) {
        val food = FoodRepository(t.db, t.dayClock)
        val row = runBlocking {
            BackupSeed.seed(t.db) // a profile, and 330 kcal on Saturday 11-07 (Sat = 1,200)
            t.db.weeklySummaryDao().clear()
            mapOf("2026-11-05" to 600.0, "2026-11-06" to 900.0, "2026-11-07" to 870.0).forEach { (day, kcal) ->
                food.log(
                    LogRequest(
                        FoodSource.MANUAL,
                        listOf(NewItem("Lunch", 300.0, kcal, 30.0, 60.0, 20.0, ItemOrigin.MANUAL)),
                        MealSlot.LUNCH,
                        day = day,
                    ),
                )
            }
            t.advance(32 * 60 * 60_000L) // Sun 11-08 21:00
            val loader = CoachContextLoader(
                t.db,
                food,
                HabitsRepository(t.db, t.dayClock),
                MovementRepository(t.db, t.dayClock),
                InsightsLoader(t.db, t.dayClock),
                FoodKnowledge(ctx),
                t.dayClock,
            )
            WeeklySummary(t.db, loader, t.dayClock).runIfDue()!!
        }
        val stats = WeeklySummary.parse(row)!!
        assertThat(row.weekStart).isEqualTo("2026-11-01")
        assertThat(stats.daysLogged).isEqualTo(3)
        assertThat(stats.avgKcal).isEqualTo(900) // over the 3 logged days, not 7
        compose.setContent { KalilTheme { WeeklySummaryCard(row.weekStart, stats, row.narrative) } }
        compose.onNode(shows(daysLogged)).assertExists()
        compose.onNode(shows(average)).assertExists()
    }

    private fun shows(text: String) = SemanticsMatcher("shows \"$text\"") { n ->
        n.config.getOrElse(SemanticsProperties.Text) { emptyList() }
            .any { it.text.filterNot { c -> c in BIDI }.contains(text) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `F11_U1 first week with 3 logged days - 3 of 7, the average over those 3`() =
        firstWeek("Days logged: 3 of 7", "Average on logged days: 900 kcal")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F11_U1 Hebrew - first week with 3 logged days`() =
        firstWeek("ימים שנרשמו: 3 מתוך 7", "ממוצע בימים שנרשמו: 900")

    private companion object {
        const val BIDI = "\u2066\u2067\u2068\u2069\u200E\u200F\u202A\u202B\u202C\u202D\u202E"
    }
}
