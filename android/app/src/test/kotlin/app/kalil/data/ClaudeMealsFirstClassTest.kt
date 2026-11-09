package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.claude.ClaudeMealParse
import app.kalil.core.claude.ClaudeMealParser
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.ClaudeReplace
import app.kalil.data.repo.DrinkEdit
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.EditOutcome
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.ReplaceOutcome
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** The SKILL.md examples (skills/kalil-meal) as fixtures, with a real ref in place of the ignored `ex-` one. */
internal object SkillFixtures {
    private val blocks: List<String> by lazy {
        Regex("```kalil\\s*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("../../skills/kalil-meal/SKILL.md").readText()).map { it.groupValues[1] }.toList()
    }

    private fun block(marker: String, extra: String = "") = blocks.first { marker in it && extra in it }

    /** 4 Pink Lady apples, 380 kcal, and Claude's correction "only 2", 190 kcal — the same meal. */
    val apples get() = block("ex-apples-000001", "\"qty\":4")
    val applesFixed get() = block("ex-apples-000001", "\"qty\":2")
    val shakshuka get() = block("ex-shakshuka-000002")
    val hummus get() = block("ex-hummus-000003")
    val latte get() = block("ex-latte-000004")

    /** The answer as he shares it: a line of text and the block, the ex- ref swapped for [ref] (null = none). */
    fun answer(block: String, ref: String? = "apples-k7q2xz"): String {
        val swapped = if (ref == null) {
            block.replace(Regex(",\"ref\":\"ex-[a-z]+-\\d+\""), "")
        } else {
            block.replace(Regex("\"ex-[a-z]+-\\d+\""), "\"$ref\"")
        }
        return "כ-380 קק״ל.\n\n```kalil\n$swapped```"
    }

    fun meal(block: String, ref: String? = "apples-k7q2xz") =
        ClaudeMealParser.parse(answer(block, ref)) as ClaudeMealParse.Meal

    /** The review's mapping (ReviewUiState.toNewItems): Claude's values, count and drink, origin AI. */
    fun items(m: ClaudeMealParse.Meal) = m.items.map { i ->
        NewItem(
            i.item.name,
            i.item.grams,
            i.item.kcal,
            i.item.proteinG,
            i.item.carbsG,
            i.item.fatG,
            ItemOrigin.AI,
            i.item.confidence,
            qty = i.qty,
            unit = i.unit,
            drink = i.drink,
            ml = i.ml,
        )
    }
}

/**
 * T420b (US-L10, FR-L13): Claude meals are first-class — source CLAUDE with ref and fingerprint, update by ref (G10)
 * with one Undo, drinks into the drinks diary (G13), and every manual-meal action works on them.
 */
@RunWith(AndroidJUnit4::class)
class ClaudeMealsFirstClassTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok, no meal windows
    private val food = FoodRepository(t.db, t.dayClock)
    private val today = "2026-11-07"
    private val nov7 = LocalDate.of(2026, 11, 7)

    @After fun close() = t.close()

    private suspend fun import(block: String, ref: String? = "apples-k7q2xz", slot: MealSlot = MealSlot.SNACK): String {
        val m = SkillFixtures.meal(block, ref)
        val out = food.log(
            LogRequest(
                FoodSource.CLAUDE,
                SkillFixtures.items(m),
                slot,
                aiStatus = AiStatus.CONFIRMED,
                fingerprint = m.fingerprint,
                claudeRef = m.ref,
                learn = true,
            ),
        )
        return (out as LogOutcome.Logged).entryId
    }

    private suspend fun replace(entryId: String, block: String, ref: String = "apples-k7q2xz"): UndoEvent.Replaced {
        val m = SkillFixtures.meal(block, ref)
        val e = food.get(entryId)!!
        val out = food.replaceClaude(ClaudeReplace(entryId, e.entry.updatedAt, SkillFixtures.items(m), m.fingerprint))
        return (out as ReplaceOutcome.Replaced).undo
    }

    private suspend fun dayKcal(day: String = today) = food.observeDay(day).first().sumOf { it.kcal }

    private suspend fun dayMl(day: String = today) = t.db.waterEntryDao().observeTotal(day).first()

    private suspend fun drinks() = t.db.waterEntryDao().all().filter { it.deletedAt == null }

    private suspend fun library(name: String) =
        t.db.libraryFoodDao().all().firstOrNull { it.name == name && it.deletedAt == null }

    @Test
    fun `T420b FR-L13 an import is CLAUDE with its ref, fingerprint, import time and Claude's count`() = runTest {
        val id = import(SkillFixtures.apples)
        val e = food.get(id)!!
        assertThat(e.entry.source).isEqualTo(FoodSource.CLAUDE)
        assertThat(e.entry.claudeRef).isEqualTo("apples-k7q2xz")
        assertThat(e.entry.claudeFingerprint).isEqualTo(SkillFixtures.meal(SkillFixtures.apples).fingerprint)
        assertThat(e.entry.importedAt).isEqualTo(e.entry.updatedAt) // not edited since import
        val apple = e.items.single()
        assertThat(apple.qty).isEqualTo(4.0) // "4 תפוחים · 720 ג׳"
        assertThat(apple.unit).isEqualTo("piece")
        assertThat(apple.grams).isEqualTo(720.0)
        assertThat(apple.ml).isNull() // not a drink
        assertThat(drinks()).isEmpty()
    }

    @Test
    fun `T420b B13 a 1-3 import stays TEXT with no ref - never matched by a ref`() = runTest {
        val m = SkillFixtures.meal(SkillFixtures.apples, ref = null)
        food.log(LogRequest(FoodSource.TEXT, SkillFixtures.items(m), fingerprint = m.fingerprint))
        assertThat(t.db.foodEntryDao().all().single().source).isEqualTo(FoodSource.TEXT)
        assertThat(food.claudeMatch("apples-k7q2xz").live).isNull()
    }

    @Test
    fun `F05_G5 F05_R2 T420b G10 a re-share with the same ref updates the meal with one Undo`() = runTest {
        val id = import(SkillFixtures.apples)
        val before = food.get(id)!!
        assertThat(food.claudeMatch("apples-k7q2xz").live!!.entry.id).isEqualTo(id)
        t.advance(60_000)

        val undo = replace(id, SkillFixtures.applesFixed)
        assertThat(t.db.foodEntryDao().all()).hasSize(1) // updated, not a second meal
        val after = food.get(id)!!
        assertThat(after.kcal).isEqualTo(190.0)
        assertThat(after.items.single().qty).isEqualTo(2.0)
        assertThat(after.entry.claudeFingerprint).isEqualTo(SkillFixtures.meal(SkillFixtures.applesFixed).fingerprint)
        assertThat(after.entry.importedAt).isEqualTo(after.entry.updatedAt) // a replace isn't "his edit"
        assertThat(after.entry.mealSlot).isEqualTo(before.entry.mealSlot) // null slot/time in the block = kept
        assertThat(after.entry.loggedAt).isEqualTo(before.entry.loggedAt)
        assertThat(library("תפוח Pink Lady")!!.kcalPerServing).isEqualTo(190.0) // learned the correction
        assertThat(library("תפוח Pink Lady")!!.useCount).isEqualTo(1) // the earlier learn was reversed

        assertThat(food.undo(undo)).isTrue()
        val back = food.get(id)!!
        assertThat(back.kcal).isEqualTo(380.0)
        assertThat(back.items.map { it.copy(updatedAt = 0) })
            .containsExactlyElementsIn(before.items.map { it.copy(updatedAt = 0) })
        assertThat(back.entry.claudeFingerprint).isEqualTo(before.entry.claudeFingerprint)
        assertThat(back.entry.importedAt).isEqualTo(back.entry.updatedAt) // still "not edited since import"
        assertThat(library("תפוח Pink Lady")!!.kcalPerServing).isEqualTo(380.0)
        assertThat(library("תפוח Pink Lady")!!.useCount).isEqualTo(1)
        assertThat(food.undo(undo)).isFalse() // idempotent
        assertThat(library("תפוח Pink Lady")!!.useCount).isEqualTo(1)
    }

    @Test
    fun `F05_G5 T420b G10 replace takes explicit slot and time from the correction`() = runTest {
        val id = import(SkillFixtures.apples)
        val m = SkillFixtures.meal(SkillFixtures.applesFixed)
        val e = food.get(id)!!
        val out = food.replaceClaude(
            ClaudeReplace(id, e.entry.updatedAt, SkillFixtures.items(m), m.fingerprint, MealSlot.LUNCH, 12 * 60 + 5),
        )
        assertThat(out).isInstanceOf(ReplaceOutcome.Replaced::class.java)
        val after = food.get(id)!!.entry
        assertThat(after.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(app.kalil.core.logicalday.LogicalDay.minuteOfDay(after.loggedAt, after.tzOffsetMin))
            .isEqualTo(12 * 60 + 5)
        assertThat(after.logicalDay).isEqualTo(today)
    }

    @Test
    fun `F05_M2 G10 G21 replace writes nothing over a meal changed or deleted since the review loaded it`() = runTest {
        val id = import(SkillFixtures.apples)
        val loaded = food.get(id)!!.entry.updatedAt
        val m = SkillFixtures.meal(SkillFixtures.applesFixed)
        food.move(listOf(id), CopyPlan.Target(nov7, MealSlot.DINNER)) // he moved it meanwhile
        val changed = food.replaceClaude(ClaudeReplace(id, loaded, SkillFixtures.items(m), m.fingerprint))
        assertThat(changed).isInstanceOf(ReplaceOutcome.Changed::class.java)
        assertThat(food.get(id)!!.kcal).isEqualTo(380.0)
        // Moved = edited after import: Keep mine becomes the default (G10).
        val e = food.get(id)!!.entry
        assertThat(app.kalil.core.claude.ClaudeUpdate.editedAfterImport(e.updatedAt, e.importedAt)).isTrue()

        food.softDelete(id)
        val gone = food.replaceClaude(ClaudeReplace(id, e.updatedAt, SkillFixtures.items(m), m.fingerprint))
        assertThat(gone).isEqualTo(ReplaceOutcome.Gone)
    }

    @Test
    fun `F05_E3 T420b G10 a ref matches a live meal from the last 24 h, a deleted one is said, an older one is none`() =
        runTest {
            val id = import(SkillFixtures.apples)
            assertThat(food.claudeMatch("other-123456").live).isNull()
            food.softDelete(id)
            food.claudeMatch("apples-k7q2xz").let {
                assertThat(it.live).isNull()
                assertThat(it.deleted).isTrue() // "import as new and say so"
            }
            food.restore(id)
            t.advance(FoodRepository.DUPLICATE_WINDOW + 1)
            food.claudeMatch("apples-k7q2xz").let {
                assertThat(it.live).isNull()
                assertThat(it.deleted).isFalse()
            }
        }

    @Test
    fun `F26_G3 T420b G13 a Claude latte goes to the drinks diary linked to its item - Claude's kcal win`() = runTest {
        val id = import(SkillFixtures.latte, "latte-q8w2e1")
        val e = food.get(id)!!
        val item = e.items.single()
        assertThat(item.ml).isEqualTo(450.0)
        assertThat(item.qty).isEqualTo(1.0)
        assertThat(item.unit).isEqualTo("cup")
        val w = drinks().single()
        assertThat(w.drink).isEqualTo("coffee_milk")
        assertThat(w.ml).isEqualTo(450)
        assertThat(w.foodItemId).isEqualTo(item.id)
        assertThat(w.foodEntryId).isEqualTo(id)
        assertThat(w.logicalDay).isEqualTo(today)
        assertThat(dayKcal()).isEqualTo(190.0) // Claude's 190, never catalog 40/100 ml on top
        assertThat(dayMl()).isEqualTo(450)
    }

    @Test
    fun `F05_G6 T420b G13 phone checklist - add a coffee then delete it, its calories disappear too`() = runTest {
        // From the drinks diary (T414b): a coffee with milk.
        val coffee = food.logDrink(DrinkRequest("coffee_milk", 250, "קפה עם חלב")) as DrinkOutcome.Logged
        assertThat(dayKcal()).isEqualTo(100.0)
        food.deleteDrink(coffee.undo.entryId)
        assertThat(dayKcal()).isEqualTo(0.0)
        assertThat(dayMl()).isEqualTo(0)

        // From Claude: a latte, deleted from the drinks diary — its item (and kcal) go too; Undo brings both.
        import(SkillFixtures.latte, "latte-q8w2e1")
        val latte = drinks().single()
        val undo = food.deleteDrink(latte.id)!!
        assertThat(dayKcal()).isEqualTo(0.0)
        assertThat(dayMl()).isEqualTo(0)
        assertThat(food.undo(undo)).isTrue()
        assertThat(dayKcal()).isEqualTo(190.0)
        assertThat(dayMl()).isEqualTo(450)
    }

    @Test
    fun `T420b G13 deleting a drink item from either side takes only that item - the meal's food stays`() = runTest {
        val m = SkillFixtures.meal(SkillFixtures.shakshuka, "shakshuka-a1b2c3")
        val items = SkillFixtures.items(m) + SkillFixtures.items(SkillFixtures.meal(SkillFixtures.latte, "x-1"))
        val logged = food.log(LogRequest(FoodSource.CLAUDE, items, MealSlot.BREAKFAST, claudeRef = m.ref))
        val id = (logged as LogOutcome.Logged).entryId
        assertThat(dayKcal()).isEqualTo(640.0)
        val latte = drinks().single()

        // Drinks side: the latte item goes, shakshuka and bread stay; Undo brings the item and the drink.
        val undo = food.deleteDrink(latte.id)!!
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("שקשוקה", "לחם")
        assertThat(dayMl()).isEqualTo(0)
        assertThat(food.undo(undo)).isTrue()
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("שקשוקה", "לחם", "לאטה")
        assertThat(dayMl()).isEqualTo(450)

        // Food side (the edit sheet removes the item): the drink goes; the edit's Undo brings it back.
        val e = food.get(id)!!
        val out = food.saveIfUnchanged(
            id,
            e.entry.updatedAt,
            EntryEdit(e.entry.mealSlot, e.items.filter { it.name != "לאטה" }),
        ) as EditOutcome.Saved
        assertThat(dayMl()).isEqualTo(0)
        assertThat(dayKcal()).isEqualTo(450.0)
        assertThat(food.undo(out.undo)).isTrue()
        assertThat(dayMl()).isEqualTo(450)
        assertThat(dayKcal()).isEqualTo(640.0)

        // The whole meal deleted from Today: the drink too; Undo both.
        food.softDelete(id)
        assertThat(dayMl()).isEqualTo(0)
        food.undo(UndoEvent.Deleted(id))
        assertThat(dayMl()).isEqualTo(450)
    }

    @Test
    fun `F05_B7 G13 F26_B1 a coffee he already logged by hand is linked, not doubled - Undo unlinks it`() = runTest {
        val hand = food.logDrink(DrinkRequest("coffee_milk", 250, "קפה עם חלב")) as DrinkOutcome.Logged
        assertThat(dayKcal()).isEqualTo(100.0) // catalog kcal for the hand-logged one
        t.advance(10 * 60_000)
        val handId = hand.undo.entryId
        assertThat(food.linkableDrink("coffee_milk", t.dayClock.nowMillis())).isEqualTo(handId)
        assertThat(food.linkableDrink("juice", t.dayClock.nowMillis())).isNull()

        val m = SkillFixtures.meal(SkillFixtures.latte, "latte-q8w2e1")
        val items = SkillFixtures.items(m).map { it.copy(linkWaterId = handId) }
        val out = food.log(LogRequest(FoodSource.CLAUDE, items, claudeRef = m.ref, fingerprint = m.fingerprint))
        val id = (out as LogOutcome.Logged).entryId
        assertThat(drinks()).hasSize(1) // one coffee, not two
        assertThat(drinks().single().id).isEqualTo(handId)
        assertThat(drinks().single().foodItemId).isEqualTo(food.get(id)!!.items.single().id)
        assertThat(dayKcal()).isEqualTo(190.0) // Claude's kcal; the catalog food is gone
        assertThat(dayMl()).isEqualTo(450)
        // It is no longer offered for linking.
        assertThat(food.linkableDrink("coffee_milk", t.dayClock.nowMillis())).isNull()

        assertThat(food.undo(out.undo)).isTrue()
        assertThat(drinks().single().id).isEqualTo(handId)
        assertThat(drinks().single().foodItemId).isNull()
        assertThat(dayKcal()).isEqualTo(100.0)
        assertThat(dayMl()).isEqualTo(250)
    }

    @Test
    fun `T420b T414 follow-up editing a linked drink's amount on the food side keeps its ml in step`() = runTest {
        // A drinks-diary juice: the item counts in ml.
        val juice = food.logDrink(DrinkRequest("juice", 200, "מיץ")) as DrinkOutcome.Logged
        val j = food.get(juice.foodEntryId!!)!!
        food.saveIfUnchanged(
            j.entry.id,
            j.entry.updatedAt,
            EntryEdit(j.entry.mealSlot, j.items.map { it.copy(qty = 400.0, kcal = 180.0) }),
        ) as EditOutcome.Saved
        assertThat(t.db.waterEntryDao().get(juice.undo.entryId)!!.ml).isEqualTo(400)

        // A Claude latte: 1 cup → 2 cups doubles its 450 ml; the edit's Undo puts 450 back.
        val id = import(SkillFixtures.latte, "latte-q8w2e1")
        val e = food.get(id)!!
        val out = food.saveIfUnchanged(
            id,
            e.entry.updatedAt,
            EntryEdit(e.entry.mealSlot, e.items.map { it.copy(qty = 2.0, kcal = 380.0) }),
        ) as EditOutcome.Saved
        val latte = drinks().single { it.foodItemId != null }
        assertThat(latte.ml).isEqualTo(900)
        assertThat(food.get(id)!!.items.single().ml).isEqualTo(900.0)
        food.undo(out.undo)
        assertThat(t.db.waterEntryDao().get(latte.id)!!.ml).isEqualTo(450)
    }

    @Test
    fun `T420b G13 editing a Claude drink in the drinks diary rescales its item - Undo both`() = runTest {
        val id = import(SkillFixtures.latte, "latte-q8w2e1")
        val w = drinks().single()
        val undo = food.editDrink(w.id, DrinkEdit("coffee_milk", 225, "לאטה"))!!
        assertThat(t.db.waterEntryDao().get(w.id)!!.ml).isEqualTo(225)
        val item = food.get(id)!!.items.single()
        assertThat(item.kcal).isEqualTo(95.0) // Claude's 190 × ½, never the catalog's
        assertThat(item.ml).isEqualTo(225.0)
        assertThat(food.undo(undo)).isTrue()
        assertThat(t.db.waterEntryDao().get(w.id)!!.ml).isEqualTo(450)
        assertThat(food.get(id)!!.items.single().kcal).isEqualTo(190.0)
    }

    @Test
    fun `T420b T414 follow-up copying a meal with a linked drink copies the drink - Undo removes both`() = runTest {
        val id = import(SkillFixtures.latte, "latte-q8w2e1")
        val juice = food.logDrink(DrinkRequest("juice", 200, "מיץ")) as DrinkOutcome.Logged
        val tomorrow = nov7.plusDays(1)
        val undo = food.copy(listOf(id, juice.foodEntryId!!), CopyPlan.Target(tomorrow))!!
        assertThat(dayMl("2026-11-08")).isEqualTo(650)
        val copies = undo.newIds.map { food.get(it)!! }
        val latteCopy = copies.single { it.items.single().name == "לאטה" }
        assertThat(latteCopy.entry.claudeRef).isNull() // a copy never matches a re-share (G9)
        val copiedDrink = drinks().single { it.foodEntryId == latteCopy.entry.id }
        assertThat(copiedDrink.foodItemId).isEqualTo(latteCopy.items.single().id)
        assertThat(copiedDrink.logicalDay).isEqualTo("2026-11-08")
        assertThat(food.undo(undo)).isTrue()
        assertThat(dayMl("2026-11-08")).isEqualTo(0)
        assertThat(dayMl()).isEqualTo(650) // the originals stay
    }

    @Test
    fun `F05_R2 T420b G10 G13 replacing a meal with a drink swaps its drink - Undo swaps back`() = runTest {
        val id = import(SkillFixtures.latte, "latte-q8w2e1")
        val first = drinks().single()
        // Claude's correction: a smaller latte.
        val fixed = SkillFixtures.latte.replace("\"ml\":450", "\"ml\":300").replace("\"kcal\":190", "\"kcal\":130")
        val undo = replace(id, fixed, "latte-q8w2e1")
        assertThat(dayMl()).isEqualTo(300)
        assertThat(drinks().single().foodItemId).isEqualTo(food.get(id)!!.items.single().id)
        assertThat(dayKcal()).isEqualTo(130.0)
        food.undo(undo)
        assertThat(drinks().single().id).isEqualTo(first.id)
        assertThat(dayMl()).isEqualTo(450)
        assertThat(dayKcal()).isEqualTo(190.0)
    }

    @Test
    fun `T420b G11 moving a drink item to another meal takes its drink - Undo puts both back`() = runTest {
        val m = SkillFixtures.meal(SkillFixtures.shakshuka, "shakshuka-a1b2c3")
        val items = SkillFixtures.items(m) + SkillFixtures.items(SkillFixtures.meal(SkillFixtures.latte, "x-1"))
        val id = (food.log(LogRequest(FoodSource.CLAUDE, items, MealSlot.BREAKFAST)) as LogOutcome.Logged).entryId
        val latteItem = food.get(id)!!.items.single { it.name == "לאטה" }
        val undo = food.moveItem(id, latteItem.id, CopyPlan.Target(nov7, MealSlot.SNACK))!!
        val split = undo.createdIds.single()
        assertThat(drinks().single().foodEntryId).isEqualTo(split)
        assertThat(food.undo(undo)).isTrue()
        assertThat(drinks().single().foodEntryId).isEqualTo(id)
        assertThat(dayMl()).isEqualTo(450)
        assertThat(dayKcal()).isEqualTo(640.0)
    }

    @Test
    fun `T420b US-L10 first-class - edit sheet amount, move, copy, delete and Undo work on an imported meal`() =
        runTest {
            val id = import(SkillFixtures.apples)
            // Edit sheet: 4 → 3 apples rescales (the save path the sheet uses).
            val e = food.get(id)!!
            val apple = e.items.single()
            val edited = apple.copy(qty = 3.0, grams = 540.0, kcal = 285.0)
            food.saveIfUnchanged(id, e.entry.updatedAt, EntryEdit(e.entry.mealSlot, listOf(edited)))
            assertThat(food.get(id)!!.items.single().qty).isEqualTo(3.0)
            assertThat(food.get(id)!!.entry.source).isEqualTo(FoodSource.CLAUDE) // still a Claude meal (badge)
            // Move to dinner, copy to tomorrow, delete — each with its Undo.
            val moved = food.move(listOf(id), CopyPlan.Target(nov7, MealSlot.DINNER))!!
            assertThat(food.get(id)!!.entry.mealSlot).isEqualTo(MealSlot.DINNER)
            food.undo(moved)
            val copied = food.copy(listOf(id), CopyPlan.Target(nov7.plusDays(1)))!!
            assertThat(food.get(copied.newIds.single())!!.items.single().qty).isEqualTo(3.0) // count kept
            assertThat(food.get(copied.newIds.single())!!.entry.claudeFingerprint).isNull()
            assertThat(food.softDelete(id)).isTrue()
            assertThat(dayKcal()).isEqualTo(0.0)
            food.undo(UndoEvent.Deleted(id))
            assertThat(dayKcal()).isEqualTo(285.0)
        }

    @Test
    fun `T420b US-L10 F25_R1 save a Claude meal as My food - logs back with its count`() = runTest {
        val id = import(SkillFixtures.apples)
        val lib = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
        val saved = lib.saveMeal("תפוחים", food.get(id)!!.items.map(LibraryComponent::of))!!
        val again = (lib.log(saved.id) as LogOutcome.Logged).entryId
        val item = food.get(again)!!.items.single()
        assertThat(item.qty).isEqualTo(4.0)
        assertThat(item.unit).isEqualTo("piece")
        assertThat(item.kcal).isEqualTo(380.0)
    }
}
