package app.kalil.ui.claudemeal

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.model.AiStatus
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 003 T351/T352: the Claude meal review — what it shows, what Confirm saves, and every way it can't. */
@RunWith(AndroidJUnit4::class)
class ClaudeMealViewModelTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun block(items: String, extra: String = "") =
        "כ-380 קק״ל.\n```kalil\n{\"kalil\":\"meal\",\"v\":1$extra,\"items\":[$items],\"notes\":\"הנחה\"}\n```"

    private val apples = block(
        """{"name":"תפוח","qty":4,"unit":"piece","grams":720,"kcal":380,""" +
            """"proteinG":2,"carbsG":100,"fatG":1,"confidence":0.85}""",
    )

    private fun TestScope.settings() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(ctx.cacheDir, "cm-${System.nanoTime()}.preferences_pb")
        },
    )

    private suspend fun vm(text: String?, settings: SettingsStore, handle: SavedStateHandle = SavedStateHandle()) =
        ClaudeMealViewModel(
            handle,
            ClaudeMealInbox().apply { text?.let(::put) },
            food,
            settings,
            t.dayClock,
            UndoEvents(),
            app.kalil.claude.testSnapLoop(),
        ).also { vm -> real { vm.state.first { !it.loading } } }

    /** Confirm runs on the view model's scope; wait until it's saved. */
    private suspend fun ClaudeMealViewModel.confirmAndWait() {
        confirm("Oil")
        real { state.first { it.review.done } }
    }

    /** Room and DataStore run on their own threads: wait in real time, not the test's virtual time. */
    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { block() } }

    @Test
    fun `F05_G2 F04_G2 F28_B7 review prefilled - slot, amount, note, app totals - Confirm saves once`() = runTest {
        val s = settings()
        val vm = vm(apples, s)
        val st = vm.state.value
        assertThat(st.problem).isNull()
        assertThat(st.review.slot).isEqualTo(MealSlot.SNACK) // no meal window at 13:00 here → a snack
        assertThat(st.review.items.single().amount?.qty).isEqualTo(4.0)
        assertThat(st.review.description).isEqualTo("הנחה")
        assertThat(st.review.totalKcal).isEqualTo(380)
        assertThat(t.db.foodEntryDao().all()).isEmpty() // nothing before Confirm (Constitution II)
        vm.confirm("oil") // a double tap saves once
        vm.confirmAndWait()
        val e = t.db.foodEntryDao().all().single()
        assertThat(e.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(e.note).isEqualTo("הנחה")
        assertThat(t.db.foodItemDao().forEntry(e.id).single().kcal).isEqualTo(380.0)
        assertThat(vm.state.value.review.done).isTrue()
        // T352: the same block again is recognised.
        assertThat(vm(apples, s).state.value.problem).isEqualTo(ClaudeMealProblem.ALREADY_ADDED)
    }

    @Test
    fun `F05_G3 Claude said when and which meal - the entry is at that time and slot`() = runTest {
        val text = block(
            """{"name":"ביצה","kcal":72,"proteinG":6,"carbsG":0.4,"fatG":5,"confidence":0.9}""",
            extra = ""","slot":"breakfast","time":"08:15"""",
        )
        val vm = vm(text, settings())
        assertThat(vm.state.value.eatenAtMinute).isEqualTo(8 * 60 + 15)
        assertThat(vm.state.value.review.slot).isEqualTo(MealSlot.BREAKFAST)
        vm.confirmAndWait()
        val e = t.db.foodEntryDao().all().single()
        assertThat(e.mealSlot).isEqualTo(MealSlot.BREAKFAST)
        assertThat(app.kalil.core.logicalday.LogicalDay.minuteOfDay(e.loggedAt, e.tzOffsetMin)).isEqualTo(8 * 60 + 15)
        assertThat(e.logicalDay).isEqualTo("2026-11-07")
    }

    @Test
    fun `F05_B1 every failure has its own plain reason and nothing is saved`() = runTest {
        val s = settings()
        mapOf(
            null to ClaudeMealProblem.NOTHING,
            "רואה חומוס. מה יש מעל?" to ClaudeMealProblem.NO_BLOCK,
            "https://claude.ai/share/abc" to ClaudeMealProblem.LINK_ONLY,
            "```kalil\n{\"kalil\":\"meal\",\"v\":1,\"items\":[{\"name\":" to ClaudeMealProblem.CUT_OFF,
            block("") to ClaudeMealProblem.NO_ITEMS,
            "{\"kalil\":\"meal\",\"v\":2,\"items\":[]}" to ClaudeMealProblem.NEWER_VERSION,
        ).forEach { (text, problem) -> assertThat(vm(text, s).state.value.problem).isEqualTo(problem) }
        assertThat(t.db.foodEntryDao().all()).isEmpty()
    }

    @Test
    fun `F29_B2 F29_E2 a pasted answer without a block or a whole shared chat - NoBlock, nothing saved`() = runTest {
        val s = settings()
        // Claude ignored the instructions (B2), or he shared the whole chat that still holds them (E2).
        val bundled = ctx.assets.open("kalil-instructions.txt").bufferedReader().use { it.readText() }
        listOf("ארוחה יפה! נראה כמו 400 קלוריות בערך.", "$bundled\n\n$apples").forEach { text ->
            val vm = vm(text, s)
            assertThat(vm.state.value.problem).isEqualTo(ClaudeMealProblem.NO_BLOCK)
            assertThat(vm.state.value.review.items).isEmpty()
        }
        assertThat(t.db.foodEntryDao().all()).isEmpty()
        assertThat(vm(apples, s).state.value.problem).isNull() // Claude's answer itself imports normally (E2)
    }

    @Test
    fun `F05_M1 F05_B5 edits before Confirm - remove, grams, hidden fat - what is saved is what he saw`() =
        runTest {
            val text = block(
                """{"name":"שקשוקה","grams":300,"kcal":300,"proteinG":15,"carbsG":14,"fatG":20,"confidence":0.7},""" +
                    """{"name":"לחם","qty":2,"unit":"slice","grams":60,"kcal":150,""" +
                    """"proteinG":5,"carbsG":28,"fatG":2,"confidence":0.8},""" +
                    """{"name":"x","kcal":9000,"proteinG":1,"carbsG":1,"fatG":1,"confidence":0.5}""",
            )
            val vm = vm(text, settings())
            assertThat(vm.state.value.droppedCount).isEqualTo(1) // 9000 kcal is left out and said
            vm.remove(1)
            vm.changeGrams(0, 150.0)
            vm.hiddenFat(app.kalil.core.food.HiddenFat.TABLESPOON)
            vm.confirmAndWait()
            val items = t.db.foodItemDao().forEntry(t.db.foodEntryDao().all().single().id)
            assertThat(items.map { it.name }).containsExactly("שקשוקה", "Oil")
            assertThat(items.first { it.name == "שקשוקה" }.kcal).isEqualTo(150.0)
        }

    @Test
    fun `F05_I1 F16_I1 process death - the answer comes back from the saved state, not the (empty) inbox`() = runTest {
        val s = settings()
        val handle = SavedStateHandle()
        vm(apples, s, handle)
        val again = vm(null, s, handle) // new process: the inbox is empty
        assertThat(again.state.value.problem).isNull()
        assertThat(again.state.value.review.items).hasSize(1)
    }

    @Test
    fun `review M2 a share and a copy of one answer, both confirmed - saved once, the second says so`() = runTest {
        val s = settings()
        val shared = vm(apples, s)
        val copied = vm(apples, s) // opened before the first was confirmed
        shared.confirmAndWait()
        copied.confirm("Oil")
        real { copied.state.first { it.problem == ClaudeMealProblem.ALREADY_ADDED } }
        assertThat(t.db.foodEntryDao().all()).hasSize(1)
        copied.addAnyway() // he really ate it twice
        copied.confirmAndWait()
        assertThat(t.db.foodEntryDao().all()).hasSize(2)
    }

    @Test
    fun `review M3 M4 a time still ahead is yesterday - said, can be set to now, created now either way`() = runTest {
        val text = block(
            """{"name":"ביצה","kcal":72,"proteinG":6,"carbsG":0.4,"fatG":5,"confidence":0.9}""",
            extra = ""","time":"20:00"""", // it's 13:00 now
        )
        val vm = vm(text, settings())
        assertThat(vm.state.value.eatenYesterday).isTrue()
        vm.confirmAndWait()
        val e = t.db.foodEntryDao().all().single()
        assertThat(e.logicalDay).isEqualTo("2026-11-06")
        assertThat(e.createdAt).isEqualTo(t.dayClock.nowMillis()) // not 20:00 yesterday
        val again = vm(text.replace("ביצה", "ביצה קשה"), settings())
        again.eatenNow()
        assertThat(again.state.value.eatenAtMinute).isNull()
        again.confirmAndWait()
        assertThat(t.db.foodEntryDao().all().map { it.logicalDay }).contains("2026-11-07")
    }

    private fun fingerprint(text: String) =
        (app.kalil.core.claude.ClaudeMealParser.parse(text) as app.kalil.core.claude.ClaudeMealParse.Meal).fingerprint

    @Test
    fun `SM-F-09 Confirm writes the meal, its fingerprint and the library in one write`() = runTest {
        vm(apples, settings()).confirmAndWait()
        val e = t.db.foodEntryDao().all().single()
        assertThat(e.claudeFingerprint).isEqualTo(fingerprint(apples)) // on the row, not in a later DataStore write
        assertThat(e.importedAt).isEqualTo(e.updatedAt)
        assertThat(t.db.libraryFoodDao().all().single { it.name == "תפוח" }.useCount).isEqualTo(1)
    }

    @Test
    fun `SM-D-12 start fresh forgets an imported meal - the fingerprint lived on the row`() = runTest {
        val s = settings()
        vm(apples, s).confirmAndWait()
        t.db.clearAllTables() // "start fresh"
        assertThat(vm(apples, s).state.value.problem).isNull()
    }

    @Test
    fun `G9 a deleted import or one older than 24 h is no duplicate - add again still writes the fingerprint`() =
        runTest {
            val s = settings()
            vm(apples, s).confirmAndWait()
            val first = t.db.foodEntryDao().all().single()
            food.softDelete(first.id)
            assertThat(vm(apples, s).state.value.problem).isNull() // deleted → import as new
            food.restore(first.id)
            val again = vm(apples, s)
            assertThat(again.state.value.problem).isEqualTo(ClaudeMealProblem.ALREADY_ADDED)
            again.addAnyway()
            again.confirmAndWait()
            assertThat(t.db.foodEntryDao().all().map { it.claudeFingerprint }.distinct())
                .containsExactly(fingerprint(apples))
            // T555 R4: the window runs from the import stamp (a few ms after the clock when writes share a millisecond).
            t.advance(24 * 3_600_000L + 1_000)
            assertThat(vm(apples, s).state.value.problem).isNull()
        }

    @Test
    fun `G9 a 1-3 import in the legacy set counts for 24 h, then the set is deleted`() = runTest {
        val s = settings()
        s.rememberLegacyClaudeImport(fingerprint(apples), t.clock.millis())
        assertThat(vm(apples, s).state.value.problem).isEqualTo(ClaudeMealProblem.ALREADY_ADDED)
        t.advance(24 * 3_600_000L + 1)
        assertThat(vm(apples, s).state.value.problem).isNull()
        assertThat(s.legacyClaudeImported(t.clock.millis())).isEmpty()
    }

    @Test
    fun `SM-F-10 review edits survive a trip to the Claude app (process death)`() = runTest {
        val s = settings()
        val handle = SavedStateHandle()
        val two = block(
            """{"name":"שקשוקה","grams":300,"kcal":300,"proteinG":15,"carbsG":14,"fatG":20,"confidence":0.7},""" +
                """{"name":"לחם","qty":2,"unit":"slice","grams":60,"kcal":150,""" +
                """"proteinG":5,"carbsG":28,"fatG":2,"confidence":0.8}""",
        )
        vm(two, s, handle).apply {
            remove(0)
            slot(MealSlot.DINNER)
            hiddenFat(app.kalil.core.food.HiddenFat.TABLESPOON)
            eatenNow()
        }
        val back = vm(null, s, handle).state.value // new process: the inbox is empty
        assertThat(back.review.items.map { it.item.name }).containsExactly("לחם")
        assertThat(back.review.items.single().amount?.qty).isEqualTo(2.0)
        assertThat(back.review.slot).isEqualTo(MealSlot.DINNER)
        assertThat(back.review.hiddenFat).isEqualTo(app.kalil.core.food.HiddenFat.TABLESPOON)
    }

    @Test
    fun `F28_I1 SM-F-05 a Confirm after process death logs the same meal once`() = runTest {
        val s = settings()
        val handle = SavedStateHandle()
        vm(apples, s, handle).confirmAndWait()
        vm(null, s, handle).apply { addAnyway() }.confirmAndWait() // the retry reuses the saved entry id
        assertThat(t.db.foodEntryDao().all()).hasSize(1)
    }
}
