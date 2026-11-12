package app.kalil.ui.claudemeal

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.claude.ClaudeUpdate
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.SkillFixtures
import app.kalil.data.TestDb
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvent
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
import java.time.LocalDate

/**
 * T420b (US-L10, F05): the Claude review with update-by-ref (G10), duplicates (G9) and drinks (G13). Fixtures are the
 * SKILL.md examples with a real ref (the `ex-` ones are ignored, D-59).
 */
@RunWith(AndroidJUnit4::class)
class T420bClaudeImportTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok, no meal windows
    private val food = FoodRepository(t.db, t.dayClock)
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun TestScope.settings() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(ctx.cacheDir, "t420b-${System.nanoTime()}.preferences_pb")
        },
    )

    private suspend fun vm(text: String, settings: SettingsStore, handle: SavedStateHandle = SavedStateHandle()) =
        ClaudeMealViewModel(
            handle,
            ClaudeMealInbox().apply { put(text) },
            food,
            settings,
            t.dayClock,
            undo,
            app.kalil.claude.testSnapLoop(),
        )
            .also { vm -> real { vm.state.first { !it.loading } } }

    private suspend fun ClaudeMealViewModel.confirmAndWait() {
        confirm("Oil")
        real { state.first { it.review.done } }
    }

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { block() } }

    private suspend fun entries() = t.db.foodEntryDao().all().filter { it.deletedAt == null }

    private suspend fun dayKcal(day: String = "2026-11-07") = food.observeDay(day).first().sumOf { it.kcal }

    private suspend fun dayMl() = t.db.waterEntryDao().observeTotal("2026-11-07").first()

    private val apples = SkillFixtures.answer(SkillFixtures.apples)
    private val applesFixed = SkillFixtures.answer(SkillFixtures.applesFixed)

    @Test
    fun `F05_G5 T420b F05 phone checklist - import, correct it in Claude, share again - it updates, no duplicate`() =
        runTest {
            val s = settings()
            vm(apples, s).confirmAndWait()
            val first = entries().single()
            assertThat(first.source).isEqualTo(FoodSource.CLAUDE)
            assertThat(first.claudeRef).isEqualTo("apples-k7q2xz")
            val item = t.db.foodItemDao().forEntry(first.id).single()
            assertThat(item.qty).isEqualTo(4.0) // "4 תפוחים · 720 ג׳" (the owner asked: kept with the grams)
            assertThat(item.unit).isEqualTo("piece")
            assertThat(item.grams).isEqualTo(720.0)

            t.advance(5 * 60_000) // "היו רק 2 תפוחים" in Claude, then Share → Kalil again
            val again = vm(applesFixed, s)
            val u = again.state.value.update!!
            assertThat(again.state.value.problem).isNull()
            assertThat(u.entryId).isEqualTo(first.id)
            assertThat(u.default).isEqualTo(ClaudeUpdate.Action.REPLACE)
            assertThat(u.kcalBefore).isEqualTo(380) // the one-line diff: was 380 → now 190
            assertThat(again.state.value.review.totalKcal).isEqualTo(190)
            assertThat(u.otherDay).isNull()
            again.confirmAndWait()

            assertThat(entries().map { it.id }).containsExactly(first.id) // updated, not a second meal
            assertThat(dayKcal()).isEqualTo(190.0)
            val replaced = undo.flow.replayCache.last() as UndoEvent.Replaced // one Undo
            assertThat(food.undo(replaced)).isTrue()
            assertThat(dayKcal()).isEqualTo(380.0)
            assertThat(entries()).hasSize(1)
        }

    @Test
    fun `F05_E2 T420b G10 an identical re-share says nothing changed and writes nothing`() = runTest {
        val s = settings()
        vm(apples, s).confirmAndWait()
        val before = entries().single()
        val again = vm(apples, s)
        assertThat(again.state.value.problem).isEqualTo(ClaudeMealProblem.UNCHANGED)
        again.confirm("Oil") // nothing to confirm
        assertThat(entries().single()).isEqualTo(before)
    }

    @Test
    fun `F05_B6 T420b G9 the same meal under a different ref within 24 h asks already added`() = runTest {
        val s = settings()
        vm(apples, s).confirmAndWait()
        val other = vm(SkillFixtures.answer(SkillFixtures.apples, "apples-zz9911"), s)
        assertThat(other.state.value.problem).isEqualTo(ClaudeMealProblem.ALREADY_ADDED)
        assertThat(other.state.value.update).isNull()
        other.addAnyway() // "ייבא שוב": he really ate it twice
        other.confirmAndWait()
        assertThat(entries()).hasSize(2)
    }

    @Test
    fun `F05_M2 G10 edited after import - Keep mine is the default and keeps his meal, Replace replaces`() = runTest {
        val s = settings()
        vm(apples, s).confirmAndWait()
        val e = food.get(entries().single().id)!!
        // He changed it in Kalil (a note): edited after import.
        food.saveIfUnchanged(e.entry.id, e.entry.updatedAt, EntryEdit(e.entry.mealSlot, e.items, note = "שלי"))
        val keep = vm(applesFixed, s)
        assertThat(keep.state.value.update!!.default).isEqualTo(ClaudeUpdate.Action.KEEP_MINE)
        keep.confirmAndWait()
        assertThat(dayKcal()).isEqualTo(380.0) // his version stays
        assertThat(food.get(e.entry.id)!!.entry.note).isEqualTo("שלי")

        val replace = vm(applesFixed, s)
        replace.choose(ClaudeUpdate.Action.REPLACE)
        replace.confirmAndWait()
        assertThat(dayKcal()).isEqualTo(190.0)
        assertThat(entries()).hasSize(1)
    }

    @Test
    fun `F05_E3 G10 another meal under the same ref - add as new is the default, update is one tap away`() = runTest {
        val s = settings()
        vm(apples, s).confirmAndWait()
        val hummus = SkillFixtures.answer(SkillFixtures.hummus, "apples-k7q2xz") // Claude reused the ref by mistake
        val add = vm(hummus, s)
        assertThat(add.state.value.update!!.default).isEqualTo(ClaudeUpdate.Action.ADD_NEW)
        assertThat(add.state.value.update!!.time).isEqualTo("13:00") // "לעדכן את הארוחה מ-13:00?"
        add.confirmAndWait()
        assertThat(entries()).hasSize(2) // the apples stay
        assertThat(dayKcal()).isEqualTo(380.0 + 760.0)
    }

    @Test
    fun `F05_E3 T420b G10 the earlier version was deleted - added as new, and the review says so`() = runTest {
        val s = settings()
        vm(apples, s).confirmAndWait()
        food.softDelete(entries().single().id)
        val again = vm(applesFixed, s)
        assertThat(again.state.value.update).isNull()
        assertThat(again.state.value.earlierDeleted).isTrue()
        again.confirmAndWait()
        assertThat(dayKcal()).isEqualTo(190.0)
    }

    @Test
    fun `F05_E4 G10 a meal he moved to another day - the diff names that day and Replace keeps it there`() = runTest {
        val s = settings()
        vm(apples, s).confirmAndWait()
        val id = entries().single().id
        // Moved to yesterday is an edit too: Keep mine first; he picks Replace.
        food.move(listOf(id), CopyPlan.Target(LocalDate.of(2026, 11, 6)))
        val again = vm(applesFixed, s)
        assertThat(again.state.value.update!!.otherDay).isEqualTo("2026-11-06")
        again.choose(ClaudeUpdate.Action.REPLACE)
        again.confirmAndWait()
        assertThat(food.get(id)!!.entry.logicalDay).isEqualTo("2026-11-06")
        assertThat(dayKcal("2026-11-06")).isEqualTo(190.0)
    }

    @Test
    fun `F05_B7 T420b G13 F26_B1 a coffee he logged by hand - link is offered and on by default`() = runTest {
        val s = settings()
        food.logDrink(DrinkRequest("coffee_milk", 250, "קפה עם חלב")) as DrinkOutcome.Logged
        t.advance(10 * 60_000)
        val latte = vm(SkillFixtures.answer(SkillFixtures.latte, "latte-q8w2e1"), s)
        assertThat(latte.state.value.drinkLinks.keys).containsExactly("coffee_milk")
        assertThat(latte.state.value.linkDrinks).isTrue()
        latte.confirmAndWait()
        assertThat(t.db.waterEntryDao().all().filter { it.deletedAt == null }).hasSize(1) // linked, not doubled
        assertThat(dayKcal()).isEqualTo(190.0)
        assertThat(dayMl()).isEqualTo(450)
    }

    @Test
    fun `F05_B7 T420b G13 it is another drink - both are logged`() = runTest {
        val s = settings()
        food.logDrink(DrinkRequest("coffee_milk", 250, "קפה עם חלב")) as DrinkOutcome.Logged
        val latte = vm(SkillFixtures.answer(SkillFixtures.latte, "latte-q8w2e1"), s)
        latte.linkDrinks(false)
        latte.confirmAndWait()
        assertThat(dayMl()).isEqualTo(700)
        assertThat(dayKcal()).isEqualTo(100.0 + 190.0)
    }

    @Test
    fun `F05_G6 T420b DR-22 a block of water only goes to the drinks diary, not to food`() = runTest {
        val water = "```kalil\n{\"kalil\":\"meal\",\"v\":1,\"ref\":\"water-k1k1k1\",\"items\":[{\"name\":\"כוס מים\"," +
            "\"qty\":1,\"unit\":\"cup\",\"drink\":\"water\",\"ml\":300,\"kcal\":0,\"proteinG\":0,\"carbsG\":0," +
            "\"fatG\":0,\"confidence\":0.9}]}\n```"
        val vm = vm(water, settings())
        assertThat(vm.state.value.waterOnly).isTrue()
        vm.confirmAndWait()
        assertThat(entries()).isEmpty()
        assertThat(dayMl()).isEqualTo(300)
        assertThat(undo.flow.replayCache.last()).isInstanceOf(UndoEvent.WaterLogged::class.java)
    }

    @Test
    fun `F05_I2 T420b SM-F-10 his Replace or Keep choice survives a trip to Claude (process death)`() = runTest {
        val s = settings()
        vm(apples, s).confirmAndWait()
        val handle = SavedStateHandle()
        vm(applesFixed, s, handle).choose(ClaudeUpdate.Action.ADD_NEW)
        val back = vm(applesFixed, s, handle)
        assertThat(back.state.value.update!!.choice).isEqualTo(ClaudeUpdate.Action.ADD_NEW)
        back.confirmAndWait()
        assertThat(entries()).hasSize(2)
        assertThat(entries().map { it.mealSlot }.distinct()).containsExactly(MealSlot.SNACK)
    }
}
