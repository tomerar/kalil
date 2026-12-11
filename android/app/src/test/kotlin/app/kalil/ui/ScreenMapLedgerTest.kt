// The ledger's strings must match test names exactly (searched verbatim), so they cannot be wrapped.
@file:Suppress("MaxLineLength", "ktlint:standard:max-line-length")

package app.kalil.ui

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * BUG-193 (acceptance #19, 014 SC-V8): every row of `specs/014-pro-redesign/screen-map.md` §3 has a test that reaches
 * its 1.9.4 place at its tap count (or, for a 0-tap row, shows it) and asserts the outcome. This ledger names that test
 * for each row; it fails when the map gains a row without one, or a named test is renamed or removed. No row is
 * device-only. Rows whose place is reached through two tests name both (the count is their sum, said beside it).
 */
class ScreenMapLedgerTest {
    private val repo = listOf(File("../.."), File("..")).first { File(it, "specs/014-pro-redesign").isDirectory }
    private val tests = File(repo, "android/app/src/test/kotlin")

    @Test
    fun `BUG-193 SC-V8 every screen-map row names a test, and every named test exists`() {
        val map = File(repo, "specs/014-pro-redesign/screen-map.md").readText()
        val section = map.substringAfter("## 3. SC-V8 function table").substringBefore("**Totals:**")
        val rows = Regex("""^\| ([TFPMW]\d+) \|""", RegexOption.MULTILINE).findAll(section).map { it.groupValues[1] }
            .toList()
        assertThat(rows).hasSize(ROWS)
        assertThat(LEDGER.keys).containsExactlyElementsIn(rows)
        val sources = tests.walkTopDown().filter { it.extension == "kt" }.associateBy { it.nameWithoutExtension }
        LEDGER.forEach { (row, cited) ->
            cited.forEach { ref ->
                val (file, method) = ref.split("#", limit = 2)
                val text = sources[file]?.readText()
                assertWithMessage("$row: $file").that(text).isNotNull()
                assertWithMessage("$row: $ref").that(text!!.contains("`$method`") || text.contains("fun $method("))
                    .isTrue()
            }
        }
    }

    private companion object {
        const val ROWS = 111
        const val NEW = "BUG193ScreenMapTapsTest"
        const val HEADER = "T665ScreenHeaderTest#F84_G3 A-4 Today's header - one-tap gear, the menu, the calendar and the day arrows"
        const val RINGS = "T666RingClusterTest#A-2 F78_E2 F84_G3 the Food part in every hero variant - Opens Food and Add food at one tap"
        const val RING_TAP = "T672TodayTest#F78_G4 F84_G3 the ring - a tap opens the target, a long-press the day's timeline, CalcLink under the hero"
        const val TILES = "T667AreaTileTest#F78_G3 F84_G3 weigh-in and workout keep their words - Weigh in, + Workout"
        const val P_MORE = "T675ProgressTest#F84_G3 P10 P11 P12 P5 P6 A-7 A-36 the More rows on every topic, one tap each"
        const val P_WEIGHT = "T675ProgressTest#F84_G3 F82_E1 P4 P7 P8 P9 the Weight topic - Weigh in, maintenance, regain and the unconfirmed note"
        const val P_OPEN = "T675ProgressTest#F84_G3 P1 A-7 opens on Weight, the other topics one tap each, each topic loads its own days"
        const val P_INSIGHTS = "T675ProgressTest#F84_G3 P13 P14 P15 P16 D-110 consistency and patterns on every topic, the Story under Calories"
        const val MORE_ALL = "$NEW#M1 to M12 More - every tile and row opens its own place in one tap"
        const val FOOD_BAR = "T608FoodAreaTest#ux 3_1 the top bar has Changes and Past days"
        const val NOW_CARD = "T673FoodTimelineTest#F84_G3 F-V21 A-34 the now card - Now chip, Snap for later and Add to Lunch, each one tap"
        const val DAY_SUMMARY = "T673FoodTimelineTest#F-V21 the day summary - the day's words, the target, the macro grams and both arrows"
        const val CUPS = "T414DrinksTodayTest#F26_G1 T414a cups - a coffee cup, + last and the minus each take 1 tap in the sheet, minus has Undo"
        const val WATER_MORE = "T676AreasTest#F82_G1 FR-V23 Water - „עוד“ opens the amount and drink editor, „ערוך כוסות“ opens the cups editor"
        const val FASTING = "F09DailyComfortsTest#F09_U1 the card shows Start fast in the eating window and End fast (with a kind confirm) while fasting"

        val LEDGER: Map<String, List<String>> = mapOf(
            "T1" to
                listOf(
                    "F04TodayDaysTest#F04_M3 the previous-day arrow and the past-day card add a meal to that day",
                    HEADER,
                ),
            "T2" to
                listOf(
                    "TodayRound2FixesTest#FT2-09 a day ahead says Tomorrow, its ring says left as planned, and it can't be marked complete",
                    HEADER,
                ),
            "T3" to listOf("TodayPolishUiTest#DR32_headerShowsGreetingAndConsistency"),
            "T4" to listOf(HEADER),
            "T5" to
                listOf(
                    "T478StreakRingsWordsTest#F31_U1 F44_U1 tapping the chip says what counts - a button for TalkBack, no loss words",
                ),
            "T6" to listOf("$NEW#T6 T11 life mode - the header chip is one tap, the menu's Life mode two"),
            "T7" to
                listOf(
                    "T666RingClusterTest#A-4 F78_G5 F84_G3 the week chip in the ring and fasting heroes, the legend one tap in every variant",
                ),
            "T8" to
                listOf(
                    "T478StreakRingsWordsTest#F31_U1 F31_R1 fresh install - the tour first, then the rings hint once, never again after a restart",
                ),
            "T9" to listOf(HEADER),
            "T10" to
                listOf(
                    "F01OnboardingFlowTest#F01_B3 notifications denied - onboarding continues, Settings shows reminders off with a fix",
                    HEADER,
                ),
            "T11" to listOf("$NEW#T6 T11 life mode - the header chip is one tap, the menu's Life mode two"),
            "T12" to
                listOf("ReauditFixesTest#F07_U2 F11_G1 Ask Claude is in Today's menu - no Claude connection needed"),
            "T13" to listOf("DR04RecentlyDeletedFlowTest#DR04 tap restore and the meal is back on Today"),
            "T14" to listOf("T407AmountShownTest#T407 P8 My foods opens from Today's avatar menu too"),
            "T15" to listOf("AppShellTest#bottomBarShowsFourDestinations_andAvatarOpensSettings"),
            "T16" to
                listOf(
                    "T628SleepLineTest#F68_G1 a 5_10 night - the view model shows the line, ✕ hides it for the day and writes only the day",
                ),
            "T17" to
                listOf(
                    "BUG197OneFirstRunCardTest#BUG-197 after a restore the first-Today tip shows alone, then What moved",
                ),
            "T18" to
                listOf(
                    "T692WalkTest#F78_U1 FR-V51 A-11 Show me walks three steps at their anchors with the tips' words, then ends once",
                ),
            "T19" to listOf("T613WhatMovedTest#FR-H60 Hebrew copy"),
            "T20" to listOf("T647SafetyUiTest#the home card - its words, a ✕ that TalkBack names, both 48 dp"),
            "T21" to listOf(RING_TAP),
            "T22" to listOf(RING_TAP),
            "T23" to
                listOf(
                    "F41CloseDaySheetTest#F43_M1 F42_G3 a pending photo in the sheet - its size makes it the estimate, Undo makes it PENDING again",
                ),
            "T24" to
                listOf("T648AboutTest#F76_G2 FR-I02 Today - the link under the calorie line, none while targets rest"),
            "T25" to
                listOf(
                    "F49ProteinLowIntakeTest#F49_G1 15-30 protein behind - the missing line and three of his foods, a chip logs in 1 tap with Undo",
                ),
            "T26" to
                listOf(
                    "FastingHeroTest#DR-33 the hero splits into the fasting timer and the kcal ring, start and end are editable",
                    FASTING,
                ),
            "T27" to listOf(FASTING),
            "T28" to listOf(RINGS),
            "T29" to
                listOf(
                    "F65HomeBudgetTest#F65_G3 SC-H3 usual food for the current meal from home - 1 tap on the next-step card",
                ),
            "T30" to
                listOf(
                    "T611HomeTest#F65_G4 A-14 a meal is due with his usual - one tap logs it, Something else opens Add food for that meal",
                ),
            "T31" to
                listOf(
                    "F04TodayDaysTest#F04_M3 the previous-day arrow and the past-day card add a meal to that day",
                    "$NEW#T31 a day ahead - Back to today is one tap",
                ),
            "T32" to
                listOf(
                    "$NEW#T32 the spotlight - a meal's Snap, a workout's Log and the quick exercise's Done, one tap each",
                ),
            "T33" to listOf(RINGS),
            "T34" to
                listOf(
                    "F65HomeBudgetTest#F65_G3 F78_G6 SC-H3 see what I ate today - 1 tap from home, and the Food card says it at a glance",
                ),
            "T35" to listOf(RINGS),
            "T36" to
                listOf(
                    "T666RingClusterTest#A-2 F84_G3 a closed day - Day closed and Reopen in the Food part of every variant",
                ),
            "T37" to
                listOf(
                    "T612NavigationTest#F65_I1 ux 1 an area opened from More returns to More, one opened from Today returns to Today",
                ),
            "T38" to
                listOf(
                    "T667AreaTileTest#F78_G3 F84_G3 A-10 J16 the water tile repeats the last drink - +330 with the 1_9_3 label, one tap",
                ),
            "T39" to listOf("T461DetailSheetsTest#T461 T611 the Weight card opens the Weight area in 1 tap, no sheet"),
            "T40" to
                listOf(TILES, "F65HomeBudgetTest#F65_G3 SC-H3 a weigh-in from home - Weigh in, type, Save = 2 taps"),
            "T41" to
                listOf(
                    "T461DetailSheetsTest#T461 T611 the Movement card opens its area, its pill still logs a workout",
                ),
            "T42" to listOf(TILES),
            "T43" to
                listOf(
                    "T667AreaTileTest#A-17 a cut-off kitchen has no fast to start or end - its tile has no action",
                    "T667AreaTileTest#A-17 eating - the fasting tile says until when and starts the fast in one tap",
                ),
            // 016 FR-MA01 (D-119) supersedes T44: Today carries no medication; the area opens from More's tile in one tap.
            "T44" to
                listOf(
                    "T733TodayWithoutMedTest#F46_E2 F97_E1 SC-MA1 FR-MA01 Today with the module on is pixel for pixel Today with it off",
                    "T730aMedTileTest#FR-MA02 the tile - title, line and ring in one TalkBack sentence, one tap opens the area",
                ),
            "T45" to
                listOf(
                    "T611HomeTest#F65_G4 ux 2_4 the status line counts the banners, and each row keeps its 1_8 copy and action",
                ),
            "T46" to
                listOf(
                    "F41CloseDaySheetTest#F41_G1 F43_U1 SC-E8 1 the footer opens the sheet - each row in 2 taps, close the day, Today says so, Undo",
                ),
            "T47" to
                listOf(
                    "F37QuickSaveTest#A-16 the quick snackbar has Undo and Save to My foods, each at least 48 dp - Save is its own choice",
                ),
            "T48" to
                listOf(
                    "T612NavigationTest#D01 D02 F84_G3 the frame FAB on all four tabs opens the plus sheet - Food's Add to Lunch opens Add",
                ),
            "T49" to
                listOf(
                    "F39ClaudeSplitRowTest#F39_G1 the plus sheet has one Snap - Paste row (8 rows), each part opens its route",
                ),
            "T50" to listOf("F77FrameTest#F77_G2 the plus sheet in the 1_9_3 order on every tab, long-press is Claude"),
            "T51" to
                listOf(
                    "F65HomeBudgetTest#F61_G3 F65_G3 SC-H3 undo the last change - 1 tap on the bar, a minute later too",
                ),
            "F1" to listOf(FOOD_BAR),
            "F2" to listOf(FOOD_BAR),
            // F3, F11, F16, F17: counted from home (the Food card + 1), i.e. 1 from the Food tab.
            "F3" to
                listOf(
                    "T608FoodAreaTest#F65_G4 SC-H4 yesterday's food from home - Food card, previous day = 2 taps (1_8 Today 1)",
                ),
            "F4" to listOf(DAY_SUMMARY),
            "F5" to
                listOf(
                    "T612aDayLockUiTest#F79_R1 F-D94 the Food area of a closed day - the locked line, no per-meal add, no FAB - one tap reopens",
                ),
            "F6" to
                listOf(
                    NOW_CARD,
                    "T673FoodTimelineTest#F-V21 a later meal - a tap on its card opens Add for it, and it reads Later today",
                ),
            "F7" to
                listOf(
                    "T506UsualChipsTodayTest#F35_G3 SC-B3 a Today chip logs its usual amount into the current meal in 1 tap, Undo works",
                ),
            "F8" to
                listOf(
                    "T506UsualChipsTodayTest#T511 finding 4 dont suggest by long-press on the chip, or its own 48 dp More button outside the chip",
                ),
            "F9" to listOf(NOW_CARD),
            "F10" to
                listOf(
                    "F09DailyComfortsTest#F09_U2 afternoon - I want a snack in the Snack section opens the snack flow",
                ),
            "F11" to
                listOf(
                    "T608FoodAreaTest#F65_G4 SC-H4 same as yesterday from home - Food card, the chip = 2 taps (1_8 Today 1)",
                ),
            "F12" to
                listOf(
                    "T608FoodAreaTest#ux 13_6 on a past day - Copy to today copies the meal into today's same meal in one tap",
                ),
            "F13" to
                listOf(
                    "T629FoodRowsPinTest#SC-W2 pin - the meal checkbox selects every meal in it, whole meals deleted as one group of their items",
                ),
            "F14" to
                listOf(
                    "T404DeleteAnyWayTest#F23_U1 T404 P8 the row menu offers Edit, Move, Copy, Duplicate, Delete - Delete takes 2 actions with Undo",
                ),
            // F15: every item row is one tap (the row → its editor); A-35 shows all six rows of a six-item meal.
            "F15" to
                listOf(
                    "T629FoodItemRowsTest#FR-W51 the item editor - only that item, x half x1 x2, and Whole meal (4 items) opens the meal",
                    "T673FoodTimelineTest#F84_G3 A-35 every item row of a six-item meal is visible - no more fold in Food",
                ),
            "F16" to
                listOf(
                    "T608FoodAreaTest#F65_G4 SC-H4 a photo waiting for details from home - 2 taps to its review (1_8 Today 1)",
                ),
            "F17" to listOf("T608FoodAreaTest#F65_G4 SC-H4 a skipped meal's Undo from home - 2 taps (1_8 Today 1)"),
            "F18" to listOf("T680EmptyStatesTest#F83_G1 13-00 - the noon page, the Food companion, snap and add"),
            "F19" to listOf(DAY_SUMMARY),
            "F20" to
                listOf(
                    "F41CloseDaySheetTest#FR-E08 A-4 Didn't eat - the row leaves with Undo, Today, the reminder and the widget read the skip",
                ),
            "F21" to
                listOf(
                    "F16CaptureMotionTest#F16_G1 F16_U1 one tap on the main button lists every way to log, labelled (003 FR-E09)",
                ),
            "P1" to listOf(P_OPEN),
            "P2" to
                listOf(
                    "T675ProgressTest#FR-V22 the header says the dates in view, and the chart opens its full view at the topic and range",
                ),
            "P3" to listOf(P_OPEN),
            "P4" to listOf(P_WEIGHT),
            "P5" to listOf(P_MORE),
            "P6" to listOf(P_MORE),
            "P7" to listOf(P_WEIGHT),
            "P8" to
                listOf(
                    "$NEW#P8 P15 Progress - Switch to maintenance is one tap, the week's summary is one topic tap away",
                ),
            "P9" to listOf("T675ProgressTest#F84_G3 P9 maintenance - the regain note under the Weight topic"),
            // P10: 1 tap by the A-36 row (the map's 2 is the most). P11: that row + CalcLink in the target view = 2.
            "P10" to listOf(P_MORE),
            "P11" to listOf(P_MORE, "T648AboutTest#F76_G2 FR-I02 Progress targets - the link"),
            "P12" to listOf(P_MORE),
            "P13" to listOf(P_INSIGHTS),
            "P14" to listOf(P_INSIGHTS),
            "P15" to
                listOf(
                    "$NEW#P8 P15 Progress - Switch to maintenance is one tap, the week's summary is one topic tap away",
                ),
            "P16" to listOf(P_INSIGHTS),
            "P17" to
                listOf(
                    "T675ProgressTest#F81_B3 FR-V41 a bar topic with no days yet - the first-week line, no empty axes",
                ),
            "M1" to listOf(MORE_ALL),
            "M2" to listOf(MORE_ALL),
            "M3" to listOf(MORE_ALL),
            "M4" to listOf(MORE_ALL),
            "M5" to listOf(MORE_ALL),
            "M6" to
                listOf(
                    "T678MoreTest#F83_G5 A-8 the fasting tile always shows - says Off when no plan is on, opens its place either way",
                ),
            "M7" to listOf(MORE_ALL),
            "M8" to listOf(MORE_ALL),
            "M9" to listOf(MORE_ALL),
            "M10" to listOf(MORE_ALL),
            "M11" to listOf(MORE_ALL),
            "M12" to listOf(MORE_ALL),
            "M13" to
                listOf("T678MoreTest#F83_G5 A-25 Past fasts opens the fast history over More in 1 tap, no navigation"),
            "W1" to
                listOf(
                    "T676AreasTest#F82_G1 FR-V23 Water - the glass says the day against his goal, his cup logs in one tap",
                ),
            "W2" to listOf(CUPS),
            "W3" to listOf(WATER_MORE),
            "W4" to listOf(CUPS),
            "W5" to listOf(WATER_MORE),
            "W6" to
                listOf(
                    "T414DrinksTodayTest#F26_M1 T414c P10 edit a drink in 3 actions - open, row, amount with its check - kcal follow, Undo restores",
                ),
            "W7" to listOf("T676AreasTest#FR-V23 the Water chart opens the water full view at its range"),
            "W8" to listOf("T610WaterAreaTest#T610 the Water area's Changes is one tap, pre-filtered to its day"),
            "W9" to listOf("$NEW#W9 Water area - the header's previous and next day, one tap each"),
        )
    }
}
