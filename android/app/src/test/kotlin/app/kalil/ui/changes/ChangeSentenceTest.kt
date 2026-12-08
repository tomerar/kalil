package app.kalil.ui.changes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.DayAction
import app.kalil.core.journal.Kind
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 011 T605 (data-model §2, copy.md): the bar's sentences in English and Hebrew, plurals and bidi isolation. */
@RunWith(AndroidJUnit4::class)
class ChangeSentenceTest {
    private val res get() = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    private fun say(s: ChangeSummary?) = ChangeSentence.of(res, s)

    private fun plain(s: ChangeSummary?) = say(s).filterNot { it in "⁦⁧⁨⁩" }

    private val yogurt = ChangeSummary(
        area = Area.FOOD,
        kind = Kind.ADD,
        names = listOf("Yogurt 3%"),
        kcal = 150,
        slot = MealSlot.SNACK,
    )

    @Test
    fun `T605 English - one sentence per kind`() {
        assertThat(plain(yogurt)).isEqualTo("Added: Yogurt 3% · 150 kcal")
        assertThat(plain(yogurt.copy(names = listOf("Salad", "Chicken"), count = 4, kcal = 640, slot = MealSlot.LUNCH)))
            .isEqualTo("Added 4 items to Lunch · 640 kcal")
        assertThat(plain(ChangeSummary(area = Area.WATER, kind = Kind.DELETE, names = listOf("water"), ml = 250)))
            .isEqualTo("Deleted: Water · 250 ml")
        assertThat(
            plain(
                ChangeSummary(area = Area.FOOD, kind = Kind.EDIT, names = listOf("Rice"), kcal = 260, kcalBefore = 180),
            ),
        )
            .isEqualTo("Changed: Rice · 260 kcal (was 180)")
        assertThat(plain(yogurt.copy(kind = Kind.MOVE, names = listOf("Rice"), toSlot = MealSlot.DINNER)))
            .isEqualTo("Moved Rice to Dinner")
        assertThat(
            plain(ChangeSummary(area = Area.DAY, kind = Kind.DAY, dayAction = DayAction.CLOSE)),
        ).isEqualTo("Day closed")
        // T613 A-19: a weigh-in and a workout have their own words.
        assertThat(plain(ChangeSummary(area = Area.WEIGHT, kind = Kind.ADD, kg = 84.2))).isEqualTo("Weight: 84.2 kg")
        assertThat(plain(ChangeSummary(area = Area.MOVEMENT, kind = Kind.ADD, names = listOf("WALK"), minutes = 30)))
            .isEqualTo("Workout: Walk · 30 min")
        assertThat(
            plain(yogurt.copy(names = listOf("A", "B"), count = 3, slot = null)),
        ).isEqualTo("Added: A, B +1 · 150 kcal")
    }

    @Test
    fun `T605 an undo names its effect, a redo reads as the change`() {
        assertThat(
            plain(yogurt.copy(kind = Kind.REVERT, revertsKind = Kind.DELETE)),
        ).isEqualTo("Back in Snack: Yogurt 3%")
        assertThat(plain(yogurt.copy(kind = Kind.REVERT, revertsKind = Kind.ADD))).isEqualTo("Removed again: Yogurt 3%")
        assertThat(
            plain(
                ChangeSummary(area = Area.DAY, kind = Kind.REVERT, revertsKind = Kind.DAY, dayAction = DayAction.CLOSE),
            ),
        )
            .isEqualTo("Day reopened")
    }

    @Test
    fun `T605 D-80 a medication sentence holds only the name - unknown data reads as a change`() {
        assertThat(
            plain(ChangeSummary(area = Area.MED, kind = Kind.ADD, names = listOf("Med A"))),
        ).isEqualTo("Logged: Med A")
        assertThat(plain(ChangeSummary(area = Area.MED, kind = Kind.ADD))).isEqualTo("A change was made")
        assertThat(plain(null)).isEqualTo("A change was made")
    }

    @Test
    @Config(qualifiers = "iw")
    fun `T605 Hebrew - masculine, plurals, names and amounts isolated`() {
        val he = yogurt.copy(names = listOf("יוגורט 3%"))
        assertThat(plain(he)).isEqualTo("נוסף: יוגורט 3% · 150 קק״ל")
        assertThat(say(he)).contains("⁨יוגורט 3%⁩")
        assertThat(plain(he.copy(count = 4, kcal = 640, slot = MealSlot.LUNCH, names = listOf("סלט", "עוף"))))
            .isEqualTo("נוספו 4 פריטים לארוחת צהריים · 640 קק״ל")
        assertThat(plain(he.copy(kind = Kind.REVERT, revertsKind = Kind.DELETE))).isEqualTo("הוחזר לנשנוש: יוגורט 3%")
        assertThat(plain(ChangeSummary(area = Area.WATER, kind = Kind.DELETE, names = listOf("water"), ml = 250)))
            .isEqualTo("נמחק: מים · 250 מ״ל")
    }

    @Test
    fun `T613 A-19 sentences for weight, workout, check-in, side effect, task and a dose's status`() {
        val c = app.kalil.core.journal.Kind.ADD
        assertThat(plain(ChangeSummary(area = Area.WEIGHT, kind = c, kg = 84.2))).isEqualTo("Weight: 84.2 kg")
        assertThat(plain(ChangeSummary(area = Area.MOVEMENT, kind = c, names = listOf("WALK"), minutes = 20)))
            .startsWith("Workout: ")
        assertThat(
            plain(
                ChangeSummary(
                    area = Area.DAY,
                    kind = app.kalil.core.journal.Kind.DAY,
                    dayAction = app.kalil.core.journal.DayAction.CHECK_IN,
                ),
            ),
        ).isEqualTo("Noted what led to it")
        val part = app.kalil.core.journal.MedPart.SIDE_EFFECT
        assertThat(plain(ChangeSummary(area = Area.MED, kind = c, medPart = part))).isEqualTo("Side effect noted")
        val task = app.kalil.core.journal.MedPart.TASK
        assertThat(plain(ChangeSummary(area = Area.MED, kind = c, medPart = task))).isEqualTo("Medical task added")
        assertThat(plain(ChangeSummary(area = Area.MED, kind = app.kalil.core.journal.Kind.EDIT, medPart = task)))
            .isEqualTo("Medical task updated")
        val dose = ChangeSummary(
            area = Area.MED,
            kind = app.kalil.core.journal.Kind.EDIT,
            names = listOf("Med A"),
            medPart = app.kalil.core.journal.MedPart.DOSE,
        )
        assertThat(plain(dose)).isEqualTo("Dose updated: Med A") // D-80: the name only, never a dose
        // A no-meal undo of a delete: „הוחזר: …“ (no meal to name).
        val back = ChangeSummary(
            area = Area.WEIGHT,
            kind = app.kalil.core.journal.Kind.REVERT,
            kg = 84.2,
            revertsKind = app.kalil.core.journal.Kind.DELETE,
        )
        assertThat(plain(back)).isEqualTo("Back: 84.2 kg")
    }

    @Test
    @Config(qualifiers = "iw")
    fun `T613 A-19 Hebrew`() {
        val c = app.kalil.core.journal.Kind.ADD
        assertThat(plain(ChangeSummary(area = Area.WEIGHT, kind = c, kg = 84.2))).startsWith("משקל: ")
        val part = app.kalil.core.journal.MedPart.SIDE_EFFECT
        assertThat(plain(ChangeSummary(area = Area.MED, kind = c, medPart = part))).isEqualTo("תופעת לוואי נרשמה")
    }

    // 011 drift D11-02 (round 5 Q8, A-3, C1): a change made today to another day says which day.
    private val today = "2026-12-04"

    private fun on(s: ChangeSummary, made: String = today) = ChangeSentence.of(res, s, made).filterNot { it in "⁦⁧⁨⁩" }

    @Test
    fun `F61_E1 D11-02 English - another day is named, today's own change is not`() {
        val del = yogurt.copy(kind = Kind.DELETE, day = "2026-12-03")
        assertThat(on(del)).isEqualTo("Deleted: Yogurt 3% · 150 kcal · from yesterday")
        assertThat(on(del.copy(day = "2026-11-28"))).isEqualTo("Deleted: Yogurt 3% · 150 kcal · from 28.11")
        assertThat(on(del.copy(day = today))).isEqualTo("Deleted: Yogurt 3% · 150 kcal")
        assertThat(on(del.copy(day = null))).isEqualTo("Deleted: Yogurt 3% · 150 kcal")
        // Closing yesterday never reads as today.
        val close = ChangeSummary(area = Area.DAY, kind = Kind.DAY, dayAction = DayAction.CLOSE, day = "2026-12-03")
        assertThat(on(close)).isEqualTo("Closed: yesterday")
        assertThat(on(close.copy(dayAction = DayAction.REOPEN))).isEqualTo("Reopened: yesterday")
        assertThat(on(close.copy(day = today))).isEqualTo("Day closed")
        val undoClose = close.copy(kind = Kind.REVERT, revertsKind = Kind.DAY, day = "2026-11-28")
        assertThat(on(undoClose)).isEqualTo("Reopened: 28.11")
        // A copy into today: „to today“ and the meal.
        val copy = ChangeSummary(
            area = Area.FOOD,
            kind = Kind.COPY,
            count = 2,
            day = "2026-12-03",
            toDay = today,
            toSlot = MealSlot.LUNCH,
        )
        assertThat(on(copy)).isEqualTo("Copied 2 items to today · Lunch")
        assertThat(on(copy.copy(toSlot = null))).isEqualTo("Copied 2 items to today")
        // A move from yesterday into today's dinner.
        val move = yogurt.copy(
            kind = Kind.MOVE,
            names = listOf("Rice"),
            day = "2026-12-03",
            toDay = today,
            toSlot = MealSlot.DINNER,
        )
        assertThat(on(move)).isEqualTo("Moved Rice to Dinner · from yesterday")
    }

    /**
     * BUG-077 (J15): a copy made today into tomorrow — its rows know only the day they landed on (`day` = `toDay`),
     * so the sentence names that day once: „Copied 2 items to 5.12“, never „… to 5.12 · from 5.12“.
     */
    @Test
    fun `BUG-077 a copy into another day names it once - no from the same day`() {
        val copy = ChangeSummary(
            area = Area.FOOD,
            kind = Kind.COPY,
            names = listOf("Apple", "Bread"),
            count = 2,
            day = "2026-12-05",
            toDay = "2026-12-05",
        )
        assertThat(on(copy)).isEqualTo("Copied 2 items to 5.12")
        // A revert of it keeps the day words: the copies came off 5.12.
        assertThat(on(copy.copy(kind = Kind.REVERT, revertsKind = Kind.COPY))).endsWith("· from 5.12")
    }

    @Test
    @Config(qualifiers = "iw")
    fun `D11-02 Hebrew - מאתמול, a short date, and closing yesterday is not היום נסגר`() {
        val del = yogurt.copy(kind = Kind.DELETE, names = listOf("יוגורט"), day = "2026-12-03")
        assertThat(on(del)).isEqualTo("נמחק: יוגורט · 150 קק״ל · מאתמול")
        assertThat(on(del.copy(day = "2026-11-28"))).isEqualTo("נמחק: יוגורט · 150 קק״ל · מ-28.11")
        val close = ChangeSummary(area = Area.DAY, kind = Kind.DAY, dayAction = DayAction.CLOSE, day = "2026-12-03")
        assertThat(on(close)).isEqualTo("נסגר: אתמול")
        assertThat(on(close)).doesNotContain("היום")
        val copy = ChangeSummary(
            area = Area.FOOD,
            kind = Kind.COPY,
            count = 2,
            day = "2026-12-03",
            toDay = today,
            toSlot = MealSlot.LUNCH,
        )
        assertThat(on(copy)).isEqualTo("הועתקו 2 פריטים להיום · לארוחת צהריים")
    }

    /** BUG-195 (acceptance #21): the bar writes a drink's amount as the water pill does — „+1,500“ → „1,500 ml“. */
    @Test
    fun `BUG-195 en - a water amount is grouped as on the pill`() {
        assertThat(plain(ChangeSummary(area = Area.WATER, kind = Kind.ADD, names = listOf("water"), ml = 1500)))
            .isEqualTo("Added: Water · 1,500 ml")
    }

    @Test
    @Config(qualifiers = "iw")
    fun `BUG-195 he - a water amount is grouped as on the pill`() {
        assertThat(plain(ChangeSummary(area = Area.WATER, kind = Kind.ADD, names = listOf("water"), ml = 1500)))
            .isEqualTo("נוסף: מים · 1,500 מ״ל")
    }

    /**
     * BUG-196 (acceptance #22): „צלם לאחר כך“ journals a meal entry with no items (FoodRepository.snap) — no names, no
     * kcal. Its sentence names the photo, never the generic „בוצע שינוי“.
     */
    private val snapRows = listOf(
        app.kalil.core.journal.RowChange(
            table = app.kalil.core.journal.JournalTables.FOOD_ENTRY,
            rowId = "e1",
            role = app.kalil.core.journal.Role.ROW,
            before = null,
            after = kotlinx.serialization.json.buildJsonObject {
                put("mealSlot", kotlinx.serialization.json.JsonPrimitive("LUNCH"))
                put("logicalDay", kotlinx.serialization.json.JsonPrimitive("2026-12-08"))
                put("source", kotlinx.serialization.json.JsonPrimitive("PHOTO"))
                put("aiStatus", kotlinx.serialization.json.JsonPrimitive("PENDING"))
            },
        ),
    )

    @Test
    fun `BUG-196 en - a snap-later photo reads as a photo, its undo too`() {
        val snap = app.kalil.core.journal.SummaryOf.rows(snapRows)
        assertThat(plain(snap)).isEqualTo("Added: photo")
        assertThat(plain(app.kalil.core.journal.SummaryOf.revertOf(snap))).isEqualTo("Removed again: photo")
    }

    @Test
    @Config(qualifiers = "iw")
    fun `BUG-196 he - a snap-later photo reads as a photo, its undo too`() {
        val snap = app.kalil.core.journal.SummaryOf.rows(snapRows)
        assertThat(plain(snap)).isEqualTo("נוסף: תמונה")
        assertThat(plain(app.kalil.core.journal.SummaryOf.revertOf(snap))).isEqualTo("הוסר שוב: תמונה")
    }
}
