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
        assertThat(plain(ChangeSummary(area = Area.WEIGHT, kind = Kind.ADD, kg = 84.2))).isEqualTo("Added: 84.2 kg")
        assertThat(plain(ChangeSummary(area = Area.MOVEMENT, kind = Kind.ADD, names = listOf("WALK"), minutes = 30)))
            .isEqualTo("Added: Walk · 30 min")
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
}
