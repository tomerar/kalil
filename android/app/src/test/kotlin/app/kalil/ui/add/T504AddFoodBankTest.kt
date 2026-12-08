package app.kalil.ui.add

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.testAddFood
import app.kalil.data.testLocal
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 006 T504 (FR-B04, FR-B05, FR-B09, FR-B10, A-2, A-10, A-12, A-27): Add food with the bank and "usual now". Tap
 * budgets (SC-B3, A-19) count from the meal header "+" (the tap that opened this sheet); typing is not counted.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T504AddFoodBankTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb() // 13:00 Bangkok: lunch
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()
    private val local = testLocal()

    @After fun close() = t.close()

    private var taps = 0

    private fun SemanticsNodeInteraction.tap() = also {
        taps++
        performClick()
    }

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    private fun vm(handle: SavedStateHandle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))) =
        testAddFood(handle, library, undo, food, t, local = local)

    private fun show(vm: AddFoodViewModel = vm(), onLogged: () -> Unit = {}): AddFoodViewModel {
        taps = 1 // the meal header "+" that opened Add food for Lunch (A-19)
        compose.setContent {
            KalilTheme { AddFoodRoute(onBack = {}, onLogged = onLogged, onMethod = { _, _ -> }, viewModel = vm) }
        }
        return vm
    }

    private fun type(text: String) {
        // the search field is the first text field (its placeholder goes once he types)
        text.forEach { compose.onAllNodes(hasSetTextAction())[0].performTextInput(it.toString()) } // 1.0.1 lesson
    }

    private fun String.unmarked() = replace(Regex("[\u200e\u200f\u202a-\u202e\u2066-\u2069]"), "")

    /** Hebrew numbers are wrapped in direction marks (P7); match the text without them. */
    private fun plain(text: String) = androidx.compose.ui.test.SemanticsMatcher("text $text") { n ->
        n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }.orEmpty()
            .any { it.text.unmarked() == text }
    }

    private fun plainCd(text: String) = androidx.compose.ui.test.SemanticsMatcher("cd $text") { n ->
        n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) {
            null
        }.orEmpty()
            .any { it.unmarked() == text }
    }

    private fun entries() = runBlocking { t.db.foodEntryDao().all().filter { it.deletedAt == null } }

    private fun bankBudget() {
        var logged = false
        show { logged = true }
        type("apple")
        until { compose.onNodeWithText("1 medium · 76 kcal").assertExists() }
        compose.onAllNodes(hasText("Apple"))[0].tap() // the row → its amount step (transient, nothing saved yet)
        until { compose.onNodeWithText("Log · 76 kcal").assertExists() }
        // T509 (FR-B11): a bank food's detail shows its source
        compose.onNodeWithText("Source: Israel's National Nutrition Database, Ministry of Health (data.gov.il)")
            .assertExists()
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).isEmpty()
        compose.onNodeWithText("Log · 76 kcal").tap()
        until { assertThat(logged).isTrue() }
        assertThat(taps).isEqualTo(3) // SC-B3: a bank food never logged before = 3
        val row = runBlocking { t.db.libraryFoodDao().get(BankFoods.promotedId("apple")) }!!
        assertThat(row.name).isEqualTo("Apple") // promoted in the language on screen (A-16)
    }

    @Test
    fun `F34_G1 SC-B3 a bank food never logged - meal +, the row, Log = 3 taps, promoted`() = bankBudget()

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F34_G1 SC-B3 at 200 percent - still 3 taps`() = bankBudget()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F34_G1 Hebrew - two letters find the apple with its usual amount, on a fresh install`() {
        show()
        type("תפ")
        until { compose.onNode(plain("1 יחידה בינונית · 76 קק״ל")).assertExists() }
        compose.onNode(hasText("בסיסי") and isHeading()).assertExists()
        compose.onAllNodes(hasText("תפוח"))[0].assertExists()
        // TalkBack reads the line as words, never "קק״ל"
        compose.onNode(plainCd("1 יחידה בינונית, 76 קלוריות")).assertExists()
    }

    @Test
    fun `F34_U1 fresh install, first Add food - bank results work offline from the bundled asset`() {
        show()
        type("banana")
        until { compose.onNode(hasText("Basics") and isHeading()).assertExists() }
        compose.onAllNodes(hasText("Banana"))[0].assertExists()
    }

    @Test
    fun `F34_B1 a query that matches nothing - one calm line, and the routes stay`() {
        show()
        type("zzqx")
        until {
            compose.onNodeWithText("No match. Snap it in Claude, scan its barcode or add it manually.").assertExists()
        }
        listOf("Snap in Claude", "Manual entry").forEach {
            compose.onNode(hasText(it)).performScrollTo().assertExists()
        }
        // 012 A-31 (FR-W61): the scanner is the search field's icon now, Add food's „ברקוד“ button went.
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Scan a barcode")).assertExists()
    }

    @Test
    fun `F34_M1 his foods first under Yours, then at most 8 basics and More`() {
        runBlocking { library.logBank(TestBank.food("feta"), false, FoodAmount.Grams(30.0)) }
        val vm = show()
        type("cheese")
        until { compose.onNode(hasText("Yours") and isHeading()).assertExists() }
        until { assertThat(vm.state.value.bank).hasSize(8) }
        assertThat(vm.state.value.results.map { it.name }).containsExactly("Feta cheese")
        assertThat(vm.state.value.bank.map { it.food.id }).doesNotContain("feta")
        val more = vm.state.value.moreBank
        // 014 FR-V31: the way tiles sit above the results now, so the row may not be composed yet — scroll the list.
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
            .performScrollToNode(hasText("More basics ($more)"))
        compose.onNodeWithText("More basics ($more)").performClick()
        until { assertThat(vm.state.value.bank.size).isEqualTo(8 + more) }
    }

    @Test
    fun `F34_I1 recreated during a search - the query and the results are kept`() {
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        vm(handle).onQuery("apple")
        val restored = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
        show(vm(restored))
        until { compose.onNodeWithText("1 medium · 76 kcal").assertExists() }
    }

    @Test
    fun `F36_I1 process death between the amount step and Log - nothing promoted, no half row`() {
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        val first = vm(handle)
        show(first)
        type("apple")
        until { compose.onNodeWithText("1 medium · 76 kcal").assertExists() }
        compose.onAllNodes(hasText("Apple"))[0].performClick()
        until { compose.onNodeWithText("Log · 76 kcal").assertExists() }
        // the process dies here: a new view model from the saved state
        vm(SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) }))
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).isEmpty()
        assertThat(entries()).isEmpty()
    }

    /** Apple logged three times at lunch today: "usual now" at 13:00 shows it first. */
    private fun appleUsual() = runBlocking {
        repeat(3) { library.logBank(TestBank.food("apple"), false, FoodAmount.Portion("medium", 1.0), MealSlot.LUNCH) }
    }

    private fun usualBudget() {
        appleUsual()
        val before = entries().map { it.id }.toSet()
        var logged = false
        show { logged = true }
        until { compose.onNode(hasText("Usual now") and isHeading()).assertIsDisplayed() }
        // A-12: visible without scrolling, at 100 and 200 % (F35_E3)
        val plus = compose.onAllNodes(hasContentDescription("Log Apple, the usual amount"))[0]
        plus.assertIsDisplayed()
        plus.tap()
        until { assertThat(logged).isTrue() }
        assertThat(taps).isEqualTo(2) // SC-B3: usual now from Add food = 2
        val e = entries().single { it.id !in before }
        assertThat(e.mealSlot).isEqualTo(MealSlot.LUNCH)
        val item = runBlocking { food.get(e.id)!!.items.single() }
        assertThat(item.unit).isEqualTo("medium")
        // P9: Undo removes it
        val event = undo.flow.replayCache.last() as UndoEvent.Logged
        assertThat(runBlocking { food.undo(event) }).isTrue()
        assertThat(entries().map { it.id }.toSet()).isEqualTo(before)
    }

    @Test
    fun `F35_G2 SC-B3 usual now + logs the usual amount - meal +, row + = 2 taps, Undo works`() = usualBudget()

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F35_E3 F35_G2 at 200 percent usual now is on screen without scrolling - still 2 taps`() = usualBudget()

    @Test
    fun `T504 A-12 recents leave out the foods usual now shows`() {
        appleUsual()
        val vm = show()
        until { assertThat(vm.state.value.usual.map { it.entity.name }).contains("Apple") }
        assertThat(vm.state.value.recents.map { it.name }).doesNotContain("Apple")
    }

    @Test
    fun `T504 A-10 dont suggest hides it with Undo, and logging it does not bring it back`() {
        appleUsual()
        val vm = show()
        until { compose.onAllNodes(hasContentDescription("More for Apple"))[0].assertExists() }
        compose.onAllNodes(hasContentDescription("More for Apple"))[0].performClick()
        compose.onNodeWithText("Don't suggest").performClick()
        until { compose.onNodeWithText("Apple won't be suggested").assertExists() }
        assertThat(vm.state.value.usual.map { it.entity.name }).doesNotContain("Apple")
        compose.onNodeWithText("Undo").performClick()
        until { assertThat(vm.state.value.usual.map { it.entity.name }).contains("Apple") }
        // dismissed again, then logged: still not suggested (A-10)
        val pick = vm.state.value.usual.first { it.entity.name == "Apple" }
        vm.dismiss(pick)
        until { assertThat(runBlocking { local.dismissedFoods() }).contains(pick.entity.id) }
        runBlocking { library.quickLog(pick.entity.id) }
        vm.refreshUsual()
        compose.waitForIdle()
        until { assertThat(vm.state.value.usual.map { it.entity.name }).doesNotContain("Apple") }
        settle()
    }

    @Test
    fun `T511 finding 3 the dismiss Undo stays 6 s like every Undo (P9, FR-B09) - not the 4 s short snackbar`() {
        appleUsual()
        show()
        until { compose.onAllNodes(hasContentDescription("More for Apple"))[0].assertExists() }
        compose.onAllNodes(hasContentDescription("More for Apple"))[0].performClick()
        compose.onNodeWithText("Don't suggest").performClick()
        until { compose.onNodeWithText("Apple won't be suggested").assertExists() }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithText("Apple won't be suggested").assertExists() // a short snackbar is gone after 4 s
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Apple won't be suggested").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        settle()
    }

    /** The last write's re-query (Room's executor) finishes before @After closes the database. */
    private fun settle() {
        repeat(3) {
            compose.waitForIdle()
            Thread.sleep(150)
        }
    }

    @Test
    fun `F35_U1 T504 fresh install - usual now shows bank basics for the meal`() {
        val vm = show()
        until { assertThat(vm.state.value.usual).hasSize(6) }
        assertThat(vm.state.value.usual.first()).isInstanceOf(FoodPick.Bank::class.java)
        val first = TestBank.foods.first { it.coldRank(MealSlot.LUNCH) == 1 }
        assertThat((vm.state.value.usual.first() as FoodPick.Bank).food.id).isEqualTo(first.id)
        compose.onNode(hasText("Usual now") and isHeading()).assertExists()
    }

    @Test
    fun `T504 A-27 the row text and its + use the same usual amount`() {
        runBlocking {
            val out = library.logBank(
                TestBank.food("apple"),
                false,
                FoodAmount.Portion("medium", 2.0),
            ) as LogOutcome.Logged
            out.entryId
        }
        show()
        type("apple")
        until { compose.onNodeWithText("2 medium · 153 kcal").assertExists() }
        compose.onAllNodes(hasContentDescription("Log Apple, the usual amount"))[0].performClick()
        until { assertThat(entries()).hasSize(2) }
        val logged = runBlocking { food.get(entries().maxBy { it.createdAt }.id)!!.items.single() }
        assertThat(logged.kcal).isWithin(0.5).of(153.0)
    }
}
