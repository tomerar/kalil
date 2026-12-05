package app.kalil.ui.diary

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.history.DayMark
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.ui.eventually
import app.kalil.ui.food.MonthCalendar
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.SelectedDay
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * T416 History (US-L8, L9, P8, P10): the calendar to any past day (a dot per day: filled = complete, hollow = some
 * logging) from Today's calendar icon, and the Diary tab as the day list. The rig's today is 2026-11-07 (Bangkok).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T416HistoryTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val today = LocalDate.of(2026, 11, 7)

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun profile(targetKcal: Int = 2000) = runBlocking {
        val now = rig.t.clock.millis()
        ProfileRepository(rig.t.db.profileDao(), rig.t.dayClock).save(
            ProfileEntity(
                createdAt = now,
                updatedAt = now,
                sex = Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                manualTargetKcal = targetKcal,
                proteinTargetG = 140,
            ),
        )
    }

    private fun fullDate(day: LocalDate, locale: Locale = Locale.US) =
        day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))

    private fun dayNode(day: LocalDate, locale: Locale = Locale.US): SemanticsNodeInteraction =
        compose.onNode(hasContentDescription(fullDate(day, locale), substring = true))

    @Test
    fun `T416 L9 one query gives each day's counted kcal, meals, pending entries and days marked complete`() {
        rig.log("Oats", 900.0, MealSlot.BREAKFAST, day = "2026-11-01")
        rig.log("Rice", 900.0, MealSlot.LUNCH, day = "2026-11-01")
        rig.log("Soup", 400.0, MealSlot.LUNCH, day = "2026-11-02")
        val gone = rig.log("Cake", 600.0, MealSlot.SNACK, day = "2026-11-02")
        runBlocking {
            rig.food.softDelete(gone)
            val now = rig.t.clock.millis()
            // A photo still waiting for its numbers: logged, but not counted (Constitution II).
            rig.t.db.foodEntryDao().upsert(
                FoodEntryEntity(
                    "pending",
                    now,
                    now,
                    null,
                    now,
                    420,
                    "2026-11-03",
                    MealSlot.DINNER,
                    FoodSource.PHOTO,
                    aiStatus = AiStatus.PENDING,
                ),
            )
            DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock).setComplete("2026-11-04", true)
        }
        val totals = runBlocking { rig.food.observeDayTotals("2026-10-01").first() }
        assertThat(totals.map { it.day.toString() })
            .containsExactly("2026-11-04", "2026-11-03", "2026-11-02", "2026-11-01").inOrder()
        val byDay = totals.associateBy { it.day.toString() }
        // 008 FR-E60: the day's first entry time comes along (History's LOGGED reads it through LoggedDay).
        assertThat(byDay.getValue("2026-11-01").copy(firstAt = null)).isEqualTo(
            app.kalil.core.history.DayTotals(LocalDate.of(2026, 11, 1), 1800, 2, 2, false),
        )
        assertThat(byDay.getValue("2026-11-01").firstAt).isNotNull()
        assertThat(byDay.getValue("2026-11-02").kcal).isEqualTo(400) // the deleted cake is gone
        assertThat(byDay.getValue("2026-11-02").entries).isEqualTo(1)
        assertThat(
            byDay.getValue("2026-11-03").let {
                Triple(it.kcal, it.meals, it.entries)
            },
        ).isEqualTo(Triple(0, 0, 1))
        assertThat(byDay.getValue("2026-11-04").markedComplete).isTrue()
        assertThat(runBlocking { rig.food.observeDayTotals("2026-11-03").first() }.map { it.day.toString() })
            .containsExactly("2026-11-04", "2026-11-03")
    }

    @Test
    fun `T416 L9 P10 the calendar opens any past day on Today - a day 3 weeks ago in 3 taps`() {
        profile()
        rig.log("Soup", 300.0, MealSlot.LUNCH, day = "2026-10-17")
        compose.setContent { rig.TodayWithCalendar() }
        until { rig.screenLoaded() } // B41: tap once the screen is in
        with(rig) {
            compose.onNodeWithContentDescription("Calendar: go to any day").tap()
            until { compose.onNodeWithText("Go to a day").assertExists().let { true } }
            // The sheet's title can land a frame before its month controls; wait for the control itself.
            until { compose.onNodeWithContentDescription("Previous month").assertExists().let { true } }
            compose.onNodeWithContentDescription("Previous month").tap()
            val day = LocalDate.of(2026, 10, 17)
            until { dayNode(day).assertExists().let { true } }
            dayNode(day).assertExists()
            // B41: the month's dots come from History's read — the day reads „some logging“ once that read is in.
            val logged = hasContentDescription("${fullDate(day)}, some logging")
            until { compose.onAllNodes(logged).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(logged).tap()
        }
        until { rig.vm.state.value.day == "2026-10-17" }
        assertThat(rig.taps).isEqualTo(3) // P10: not in the spec's table → at most 3 (T416)
        compose.onNodeWithText("Go to a day").assertDoesNotExist() // the sheet closed on the tap
        // ‹ walks on from there (no more one-week wall that would jump back toward today).
        compose.onNodeWithContentDescription("Previous day").performClick()
        until { rig.vm.state.value.day == "2026-10-16" }
    }

    @Test
    fun `T416 L9 P8 the Diary tab lists days newest first with kcal vs target and a complete mark, a tap opens it`() {
        profile(2000)
        rig.log("Oats", 900.0, MealSlot.BREAKFAST, day = "2026-11-01")
        rig.log("Rice", 900.0, MealSlot.LUNCH, day = "2026-11-01")
        rig.log("Toast", 500.0, MealSlot.BREAKFAST, day = "2026-11-05")
        compose.setContent {
            val s by rig.history.state.collectAsStateWithLifecycle()
            KalilTheme { DiaryScreen(s, onOpen = rig.history::open) }
        }
        until { rig.history.state.value.rows.size == 2 }
        val newer = dayNode(LocalDate.of(2026, 11, 5))
        val older = dayNode(LocalDate.of(2026, 11, 1))
        assertThat(newer.getBoundsInRoot().top).isLessThan(older.getBoundsInRoot().top) // newest first
        // TalkBack: the date, its status, and kcal vs that day's target in one sentence.
        assertThat(cd(older)).contains("${fullDate(LocalDate.of(2026, 11, 1))}, complete day: ")
        assertThat(cd(older)).contains("of 2,000 kilocalories")
        assertThat(cd(newer)).contains("some logging: ")
        assertThat(rig.history.state.value.rows.map { it.mark }).containsExactly(DayMark.LOGGED, DayMark.COMPLETE)
            .inOrder()
        older.performClick()
        until { rig.selected.shown(today) == LocalDate.of(2026, 11, 1) }
    }

    @Test
    fun `owner 2026-12-05 SC-H4 Food's Past days shows the 1_8 day list under its title, a tap opens the day`() {
        profile(2000)
        rig.log("Toast", 500.0, MealSlot.BREAKFAST, day = "2026-11-05")
        var opened: LocalDate? = null
        compose.setContent {
            val s by rig.history.state.collectAsStateWithLifecycle()
            KalilTheme { DiaryScreen(s, title = "Past days", onOpen = { opened = it }) }
        }
        until { rig.history.state.value.rows.size == 1 }
        compose.onNodeWithText("Past days").assertIsDisplayed()
        compose.onNodeWithContentDescription("Calendar: go to any day").assertExists() // keeps its calendar
        dayNode(LocalDate.of(2026, 11, 5)).performClick() // 1.8: Diary tab, day = 2; 1.9: Food, 📅, day = 3
        until { opened == LocalDate.of(2026, 11, 5) }
    }

    @Test
    fun `T416 L9 the day list starts empty with a supportive hint`() {
        compose.setContent { KalilTheme { DiaryScreen(HistoryUiState(false, today, today), onOpen = {}) } }
        compose.onNodeWithText("Your days show up here").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `T416 L9 Hebrew RTL - weeks start on Sunday at the right, each day reads its full date and status`() {
        compose.setContent { Calendar(mapOf(LocalDate.of(2026, 11, 1) to DayMark.COMPLETE)) }
        val he = Locale.forLanguageTag("iw")
        val sunday = dayNode(LocalDate.of(2026, 11, 1), he) // 1 Nov 2026 is a Sunday
        val saturday = dayNode(LocalDate.of(2026, 11, 7), he)
        assertThat(cd(sunday)).isEqualTo("${fullDate(LocalDate.of(2026, 11, 1), he)}, יום מלא")
        assertThat(cd(saturday)).isEqualTo("${fullDate(LocalDate.of(2026, 11, 7), he)}, אין רישום, היום")
        val (s, sat) = sunday.getBoundsInRoot() to saturday.getBoundsInRoot()
        assertThat(s.top).isEqualTo(sat.top) // one week row: Sunday … Saturday
        assertThat(s.left).isGreaterThan(sat.left) // RTL: the week starts at the right
        compose.onNodeWithContentDescription("החודש הקודם").assertExists()
    }

    @Test
    fun `T416 L9 CR-07 English (US) - weeks start on Sunday at the left, a week ahead opens, later days do not`() {
        compose.setContent { Calendar(emptyMap()) }
        val s = dayNode(LocalDate.of(2026, 11, 1)).getBoundsInRoot()
        val sat = dayNode(LocalDate.of(2026, 11, 7)).getBoundsInRoot()
        assertThat(s.left).isLessThan(sat.left)
        assertThat(
            cd(dayNode(LocalDate.of(2026, 11, 8))),
        ).isEqualTo("${fullDate(LocalDate.of(2026, 11, 8))}, nothing logged, planned") // FT2-14
        val ahead = dayNode(LocalDate.of(2026, 11, 8)).fetchSemanticsNode() // CR-07: planned meals, up to +7
        assertThat(ahead.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick)).isTrue()
        val future = dayNode(LocalDate.of(2026, 11, 15)).fetchSemanticsNode()
        assertThat(future.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick)).isFalse()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `T416 L9 at 200 percent text the calendar icon by the date is on screen and 48 dp`() {
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        val node = compose.onNodeWithContentDescription("Calendar: go to any day").assertIsDisplayed()
        val touch = node.fetchSemanticsNode().touchBoundsInRoot // the 40 dp icon button's 48 dp touch target
        val density = node.fetchSemanticsNode().layoutInfo.density.density
        assertThat(touch.width / density).isAtLeast(48f)
        assertThat(touch.height / density).isAtLeast(48f)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `T416 L9 at 200 percent text in Hebrew every day of the month fits as a 48 dp target`() {
        compose.setContent { Calendar(emptyMap()) }
        val he = Locale.forLanguageTag("iw")
        (1..30).forEach { dayNode(LocalDate.of(2026, 11, it), he).assertIsDisplayed() }
        val cell = dayNode(LocalDate.of(2026, 11, 30), he).getBoundsInRoot()
        assertThat(cell.bottom - cell.top).isAtLeast(48.dp)
    }

    @Test
    fun `T416 L9 a day picked from History stays, arrows walk from it, today = today, CR-07 up to +7`() {
        val selected = SelectedDay(rig.t.dayClock)
        selected.jumpTo(today.minusDays(40), today)
        assertThat(selected.shown(today)).isEqualTo(today.minusDays(40))
        selected.previous(today)
        assertThat(selected.shown(today)).isEqualTo(today.minusDays(41))
        selected.next(today)
        selected.next(today)
        assertThat(selected.shown(today)).isEqualTo(today.minusDays(39))
        selected.jumpTo(today, today)
        assertThat(selected.shown(today)).isNull()
        selected.jumpTo(today.minusDays(3), today)
        selected.jumpTo(today.plusDays(2), today) // CR-07: a day ahead opens (planned meals)
        assertThat(selected.shown(today)).isEqualTo(today.plusDays(2))
        selected.jumpTo(today.plusDays(9), today) // past the week: the last day that can hold a planned meal
        assertThat(selected.shown(today)).isEqualTo(today.plusDays(7))
    }

    @androidx.compose.runtime.Composable
    private fun Calendar(marks: Map<LocalDate, DayMark>) = KalilTheme {
        androidx.compose.material3.Surface {
            MonthCalendar(
                month = YearMonth.of(2026, 11),
                marks = marks,
                today = today,
                oldest = today.minusYears(1),
                shown = null,
                onMonth = {},
                onOpen = {},
            )
        }
    }

    private fun cd(node: SemanticsNodeInteraction): String = node.fetchSemanticsNode().config
        .getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }
        .joinToString()
}
