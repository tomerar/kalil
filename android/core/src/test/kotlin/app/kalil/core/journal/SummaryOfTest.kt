package app.kalil.core.journal

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Test

/** T601 (data-model §2 examples): the summary of a group, derived from its rows (no write path is missed, R61). */
class SummaryOfTest {
    private fun row(vararg pairs: Pair<String, Any?>) = JsonObject(
        pairs.associate { (k, v) ->
            k to when (v) {
                null -> JsonNull
                is Number -> JsonPrimitive(v)
                is Boolean -> JsonPrimitive(v)
                else -> JsonPrimitive(v.toString())
            }
        },
    )

    private fun c(table: String, before: JsonObject?, after: JsonObject?) = RowChange(
        table,
        ((after ?: before)!!["id"] as JsonPrimitive).content,
        JournalTables.roleOf(table, before, after),
        before,
        after,
    )

    private fun entry(
        id: String,
        slot: String = "SNACK",
        day: String = "2026-12-04",
        del: Long? = null,
        copied: String? = null,
    ) =
        row(
            "id" to id,
            "updatedAt" to 1L,
            "deletedAt" to del,
            "mealSlot" to slot,
            "logicalDay" to day,
            "copiedFromId" to copied,
        )

    private fun item(id: String, entry: String, name: String, kcal: Double, del: Long? = null) =
        row("id" to id, "updatedAt" to 1L, "deletedAt" to del, "entryId" to entry, "name" to name, "kcal" to kcal)

    @Test
    fun `T601 log yogurt to snack`() {
        val s = SummaryOf.rows(
            listOf(
                c("food_entry", null, entry("e1")),
                c("food_item", null, item("i1", "e1", "יוגורט 3%", 150.0)),
                c("library_food", row("id" to "f", "useCount" to 1), row("id" to "f", "useCount" to 2)),
            ),
        )
        assertThat(s).isEqualTo(
            ChangeSummary(
                area = Area.FOOD,
                kind = Kind.ADD,
                names = listOf("יוגורט 3%"),
                count = 1,
                kcal = 150,
                slot = MealSlot.SNACK,
                day = "2026-12-04",
            ),
        )
    }

    @Test
    fun `T601 delete a meal of two items`() {
        val s = SummaryOf.rows(
            listOf(
                c("food_entry", entry("e1", "LUNCH"), entry("e1", "LUNCH", del = 5)),
                c("food_item", item("i1", "e1", "סלט", 100.0), item("i1", "e1", "סלט", 100.0, del = 5)),
                c("food_item", item("i2", "e1", "עוף", 250.4), item("i2", "e1", "עוף", 250.4, del = 5)),
            ),
        )
        assertThat(s.kind).isEqualTo(Kind.DELETE)
        assertThat(s.names).containsExactly("סלט", "עוף").inOrder()
        assertThat(s.count).isEqualTo(2)
        assertThat(s.kcal).isEqualTo(350)
        assertThat(s.slot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `T601 move lunch to dinner`() {
        val s = SummaryOf.rows(listOf(c("food_entry", entry("e1", "LUNCH"), entry("e1", "DINNER"))))
        assertThat(s.kind).isEqualTo(Kind.MOVE)
        assertThat(s.slot).isEqualTo(MealSlot.LUNCH)
        assertThat(s.toSlot).isEqualTo(MealSlot.DINNER)
    }

    /**
     * BUG-076 (J15): a move from ⋮ or selection writes the meals as ROW and their items as TOUCH (only `updatedAt`
     * moves). The sentence still names what moved: „הועברו 2 פריטים לארוחת ערב“, not „הועבר  לארוחת ערב“.
     */
    @Test
    fun `BUG-076 a move of two meals names their items - items touched, not changed`() {
        fun touch(before: JsonObject, after: JsonObject) =
            RowChange("food_item", (after["id"] as JsonPrimitive).content, Role.TOUCH, before, after)
        val s = SummaryOf.rows(
            listOf(
                c("food_entry", entry("e1", "LUNCH"), entry("e1", "DINNER")),
                touch(item("i1", "e1", "Apple", 52.0), item("i1", "e1", "Apple", 52.0)),
                c("food_entry", entry("e2", "LUNCH"), entry("e2", "DINNER")),
                touch(item("i2", "e2", "Bread", 250.0), item("i2", "e2", "Bread", 250.0)),
            ),
        )
        assertThat(s.kind).isEqualTo(Kind.MOVE)
        assertThat(s.names).containsExactly("Apple", "Bread").inOrder()
        assertThat(s.count).isEqualTo(2)
        assertThat(s.kcal).isEqualTo(302)
        assertThat(s.toSlot).isEqualTo(MealSlot.DINNER)
    }

    @Test
    fun `T601 copy yesterday's meal`() {
        val s = SummaryOf.rows(
            listOf(
                c("food_entry", null, entry("e2", "LUNCH", copied = "e1")),
                c("food_item", null, item("i9", "e2", "סלט", 100.0)),
            ),
        )
        assertThat(s.kind).isEqualTo(Kind.COPY)
        assertThat(s.count).isEqualTo(1)
    }

    @Test
    fun `T601 edit an amount - kcal now and before`() {
        val s = SummaryOf.rows(
            listOf(
                c("food_entry", entry("e1"), entry("e1").withStamp(9)),
                c("food_item", item("i1", "e1", "אורז", 195.0), item("i1", "e1", "אורז", 260.0)),
            ),
        )
        assertThat(s.kind).isEqualTo(Kind.EDIT)
        assertThat(s.kcal).isEqualTo(260)
        assertThat(s.kcalBefore).isEqualTo(195)
    }

    @Test
    fun `T601 a drink, a weigh-in, a workout`() {
        val drink = SummaryOf.rows(
            listOf(
                c("water_entry", null, row("id" to "w", "ml" to 250, "drink" to "water", "logicalDay" to "2026-12-04")),
            ),
        )
        assertThat(drink.area).isEqualTo(Area.WATER)
        assertThat(drink.ml).isEqualTo(250)
        assertThat(drink.names).containsExactly("water")
        val weight = SummaryOf.rows(
            listOf(c("weight_entry", null, row("id" to "k", "kg" to 84.2, "logicalDay" to "2026-12-04"))),
        )
        assertThat(weight.area).isEqualTo(Area.WEIGHT)
        assertThat(weight.kg).isEqualTo(84.2)
        val workout = SummaryOf.rows(
            listOf(
                c("workout_log", null, row("id" to "x", "durationMin" to 30, "type" to "WALK", "logicalDay" to "d")),
            ),
        )
        assertThat(workout.area).isEqualTo(Area.MOVEMENT)
        assertThat(workout.minutes).isEqualTo(30)
    }

    @Test
    fun `T601 close the day, skip a meal`() {
        val close = SummaryOf.rows(
            listOf(
                c(
                    "day_status",
                    null,
                    row(
                        "id" to "d",
                        "state" to "COMPLETE",
                        "skippedSlots" to "",
                        "logicalDay" to "x",
                    ),
                ),
            ),
        )
        assertThat(close.area).isEqualTo(Area.DAY)
        assertThat(close.dayAction).isEqualTo(DayAction.CLOSE)
        val skip = SummaryOf.rows(
            listOf(
                c(
                    "day_status",
                    row("id" to "d", "state" to null, "skippedSlots" to ""),
                    row("id" to "d", "state" to null, "skippedSlots" to "LUNCH"),
                ),
            ),
        )
        assertThat(skip.dayAction).isEqualTo(DayAction.SKIP_MEAL)
        assertThat(skip.slot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `T601 D-80 a medication change carries no text from the rows`() {
        val s = SummaryOf.rows(
            listOf(c("med_dose", null, row("id" to "dose-1", "note" to "secret note", "logicalDay" to "x"))),
        )
        assertThat(s.area).isEqualTo(Area.MED)
        assertThat(s.names).isEmpty()
    }

    @Test
    fun `T601 a drink logged with its linked food stays a drink`() {
        val s = SummaryOf.rows(
            listOf(
                c("water_entry", null, row("id" to "w", "ml" to 330, "drink" to "cola", "foodEntryId" to "e1")),
                c("food_entry", null, entry("e1")),
                c("food_item", null, item("i1", "e1", "קולה", 139.0)),
            ),
            hint = Area.WATER,
        )
        assertThat(s.area).isEqualTo(Area.WATER)
        assertThat(s.ml).isEqualTo(330)
    }

    @Test
    fun `T603 a My foods edit alone is a FOOD edit named after the food`() {
        val before = row("id" to "f1", "updatedAt" to 1L, "deletedAt" to null, "name" to "Toast", "useCount" to 2)
        val after = row("id" to "f1", "updatedAt" to 2L, "deletedAt" to null, "name" to "Rye toast", "useCount" to 2)
        val s = SummaryOf.rows(listOf(c(JournalTables.LIBRARY_FOOD, before, after)))
        assertThat(s.area).isEqualTo(Area.FOOD)
        assertThat(s.kind).isEqualTo(Kind.EDIT)
        assertThat(s.names).containsExactly("Rye toast")
    }

    @Test
    fun `T603 A-24 the meal-move answer is a DAY edit of that meal`() {
        val before = row("id" to "w1", "updatedAt" to 1L, "deletedAt" to null, "mealSlot" to "LUNCH", "startMin" to 720)
        val after = row("id" to "w1", "updatedAt" to 2L, "deletedAt" to null, "mealSlot" to "LUNCH", "startMin" to 780)
        val s = SummaryOf.rows(listOf(c(JournalTables.MEAL_WINDOW, before, after)))
        assertThat(s.area).isEqualTo(Area.DAY)
        assertThat(s.kind).isEqualTo(Kind.EDIT)
        assertThat(s.slot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `T613 A-19 a medication change says which part - dose, side effect or task - and holds no dose`() {
        val at = row("id" to "x", "logicalDay" to "2026-11-07", "deletedAt" to null)

        fun part(table: String) = SummaryOf.rows(listOf(c(table, null, at))).medPart
        assertThat(part(JournalTables.MED_DOSE)).isEqualTo(MedPart.DOSE)
        assertThat(part(JournalTables.MED_SIDE_EFFECT)).isEqualTo(MedPart.SIDE_EFFECT)
        assertThat(part(JournalTables.MED_TASK)).isEqualTo(MedPart.TASK)
        val task = SummaryOf.rows(listOf(c(JournalTables.MED_TASK, null, at)))
        assertThat(ChangeSummary.decode(task.encode())).isEqualTo(task)
        assertThat(SummaryOf.rows(listOf(c(JournalTables.WEIGHT_ENTRY, null, at))).medPart).isNull()
    }

    @Test
    fun `T736 R-7 a dose written with its medication row says DOSE, whichever row was journaled first`() {
        val dose = row("id" to "d1", "logicalDay" to "2026-11-07", "deletedAt" to null, "status" to "TAKEN")
        val medBefore = row("id" to "m1", "updatedAt" to 1L, "deletedAt" to null, "name" to "Examplora")
        val medAfter = row("id" to "m1", "updatedAt" to 2L, "deletedAt" to null, "name" to "Examplora 2")
        val med = c(JournalTables.MEDICATION, medBefore, medAfter)
        val mark = c(JournalTables.MED_DOSE, null, dose)
        val first = SummaryOf.rows(listOf(med, mark))
        val second = SummaryOf.rows(listOf(mark, med))
        assertThat(first.medPart).isEqualTo(MedPart.DOSE)
        assertThat(first.medStatus).isEqualTo("TAKEN")
        assertThat(second.medPart).isEqualTo(MedPart.DOSE)
    }

    @Test
    fun `BUG-102 RR3 deleting a damaged meal whose kcal add up to NaN summarizes as 0, never throws`() {
        val s = SummaryOf.rows(
            listOf(
                c("food_entry", entry("e1"), entry("e1", del = 5L)),
                c(
                    "food_item",
                    item("i1", "e1", "Toast", Double.POSITIVE_INFINITY),
                    item("i1", "e1", "Toast", Double.POSITIVE_INFINITY, del = 5L),
                ),
                c(
                    "food_item",
                    item("i2", "e1", "Soup", Double.NEGATIVE_INFINITY),
                    item("i2", "e1", "Soup", Double.NEGATIVE_INFINITY, del = 5L),
                ),
            ),
        )
        assertThat(s.kcal ?: 0).isEqualTo(0)
    }
}
