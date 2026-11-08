package app.kalil.core.layout

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T212 (US-D3, FR-D05, F15 G1/E1/R1): one hero, one spotlight, fixed anchors, columns by font scale. */
class TodayLayoutPolicyTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private val morning = TodayState(minuteOfDay = at(7, 30))

    private val fixedOrder = listOf(Slot.HEADER, Slot.HERO, Slot.NEXT_ACTION, Slot.ANCHORS)

    @Test
    fun `F15_G1 morning - ring hero, no spotlight, anchors in place`() {
        val l = TodayLayoutPolicy.layout(morning)
        assertThat(l.hero).isEqualTo(Hero.RING)
        assertThat(l.spotlight).isNull()
        assertThat(l.slots).containsExactlyElementsIn(fixedOrder + Slot.MEALS).inOrder()
        assertThat(l.columns).isEqualTo(2)
    }

    @Test
    fun `F15_G1 lunch window open and nothing logged - the meal window is the spotlight`() {
        val l = TodayLayoutPolicy.layout(morning.copy(minuteOfDay = at(13), openMealWindow = MealSlot.LUNCH))
        assertThat(l.spotlight).isEqualTo(Spotlight.MealWindow(MealSlot.LUNCH))
        assertThat(l.slots).containsExactlyElementsIn(fixedOrder + Slot.SPOTLIGHT + Slot.MEALS).inOrder()
    }

    @Test
    fun `F15_G1 active fast - fasting hero, anchors don't move`() {
        val l = TodayLayoutPolicy.layout(morning.copy(fastActive = true))
        assertThat(l.hero).isEqualTo(Hero.FASTING)
        assertThat(l.slots.take(4)).containsExactlyElementsIn(fixedOrder).inOrder()
    }

    @Test
    fun `F15_G1 workout evening - the planned workout beats a micro-workout and a Claude note`() {
        val s = morning.copy(minuteOfDay = at(18), workoutPlanned = true, microDue = true, claudeNote = true)
        assertThat(TodayLayoutPolicy.layout(s).spotlight).isEqualTo(Spotlight.Workout)
        assertThat(TodayLayoutPolicy.layout(s.copy(minuteOfDay = at(11))).spotlight).isEqualTo(Spotlight.MicroWorkout)
        assertThat(TodayLayoutPolicy.layout(s.copy(workoutDone = true, microDue = false)).spotlight)
            .isEqualTo(Spotlight.ClaudeNote)
    }

    @Test
    fun `F15_G1 all done - a calm day, no spotlight to chase`() {
        val l = TodayLayoutPolicy.layout(morning.copy(minuteOfDay = at(21), allDone = true, claudeNote = false))
        assertThat(l.spotlight).isNull()
        assertThat(l.hero).isEqualTo(Hero.RING)
    }

    @Test
    fun `life modes - Sick and Break show the calm hero and no workout or meal nags, Travel keeps targets`() {
        val busy = morning.copy(minuteOfDay = at(18), workoutPlanned = true, openMealWindow = MealSlot.DINNER)
        assertThat(TodayLayoutPolicy.layout(busy.copy(lifeMode = LifeMode.SICK)).hero).isEqualTo(Hero.CALM)
        assertThat(TodayLayoutPolicy.layout(busy.copy(lifeMode = LifeMode.SICK)).spotlight).isNull()
        assertThat(TodayLayoutPolicy.layout(busy.copy(lifeMode = LifeMode.BREAK)).hero).isEqualTo(Hero.CALM)
        val travel = TodayLayoutPolicy.layout(busy.copy(lifeMode = LifeMode.TRAVEL))
        assertThat(travel.hero).isEqualTo(Hero.RING)
        assertThat(travel.spotlight).isNull() // no meal-window nags, workouts optional
        assertThat(TodayLayoutPolicy.layout(busy.copy(lifeMode = LifeMode.TRAVEL, claudeNote = true)).spotlight)
            .isEqualTo(Spotlight.ClaudeNote)
    }

    @Test
    fun `F15_R1 back to Normal - hero and spotlight return`() {
        val s = morning.copy(minuteOfDay = at(18), workoutPlanned = true, lifeMode = LifeMode.SICK)
        val normal = TodayLayoutPolicy.layout(s.copy(lifeMode = LifeMode.NORMAL))
        assertThat(normal.hero).isEqualTo(Hero.RING)
        assertThat(normal.spotlight).isEqualTo(Spotlight.Workout)
    }

    @Test
    fun `F15_E1 font scale 1,5 and up - one column, same order`() {
        val s = morning.copy(openMealWindow = MealSlot.BREAKFAST)
        val two = TodayLayoutPolicy.layout(s)
        val one = TodayLayoutPolicy.layout(s.copy(fontScale = 1.5f))
        assertThat(one.columns).isEqualTo(1)
        assertThat(TodayLayoutPolicy.layout(s.copy(fontScale = 2f)).columns).isEqualTo(1)
        assertThat(one.slots).isEqualTo(two.slots)
    }

    @Test
    fun `a fast never shows a meal window spotlight (nothing to eat now)`() {
        val l = TodayLayoutPolicy.layout(morning.copy(fastActive = true, openMealWindow = MealSlot.BREAKFAST))
        assertThat(l.spotlight).isNull()
    }

    @Test
    fun `F15_I1 rotation or process death - the same state gives the same layout`() {
        val s = morning.copy(minuteOfDay = at(18), workoutPlanned = true, openMealWindow = MealSlot.DINNER)
        assertThat(TodayLayoutPolicy.layout(s)).isEqualTo(TodayLayoutPolicy.layout(s.copy()))
    }
}
