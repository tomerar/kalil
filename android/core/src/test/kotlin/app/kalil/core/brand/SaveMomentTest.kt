package app.kalil.core.brand

import app.kalil.core.journal.Area
import app.kalil.core.journal.DayAction
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * 014 T671 (FR-V40, A-5, D-105): which save moment a change gets — the spec's write-kind table, one row per test. The
 * moment never reads a value (SC-V5): its only inputs are the change's kind, area, source and day action.
 */
class SaveMomentTest {
    private fun of(kind: Kind, area: Area, source: Source = Source.APP, action: DayAction? = null) =
        SaveMoments.of(kind, area, source, action)

    @Test
    fun `FR-V40 logging - food, water, weigh-in, workout - the FAB check and the NICE_JOB hop`() {
        listOf(Area.FOOD, Area.WATER, Area.WEIGHT, Area.MOVEMENT).forEach { area ->
            assertThat(of(Kind.ADD, area)).isEqualTo(SaveMoments.LOGGED)
        }
        // „כרגיל“ and repeat-yesterday copy items in: a logging save too.
        assertThat(of(Kind.COPY, Area.FOOD)).isEqualTo(SaveMoments.LOGGED)
        assertThat(SaveMoments.LOGGED.fab).isTrue()
        assertThat(SaveMoments.LOGGED.bubble).isEqualTo(BubbleEvent.Saved)
    }

    @Test
    fun `FR-V40 close day - the CLOSED bubble, no FAB check`() {
        val closed = of(Kind.DAY, Area.DAY, action = DayAction.CLOSE)
        assertThat(closed).isEqualTo(SaveMoments.CLOSED)
        assertThat(closed!!.fab).isFalse()
        assertThat(closed.bubble).isEqualTo(BubbleEvent.DayClosed)
    }

    @Test
    fun `A-5 fast start and end - the hop only (unjournaled, D-88)`() {
        assertThat(SaveMoments.FAST.fab).isFalse()
        assertThat(SaveMoments.FAST.bubble).isEqualTo(BubbleEvent.Saved)
    }

    @Test
    fun `FR-V40 edits, moves, deletes, undo and redo - only the count-ups the data already plays`() {
        listOf(Kind.EDIT, Kind.MOVE, Kind.DELETE, Kind.REVERT).forEach { kind ->
            Area.entries.forEach { area -> assertThat(of(kind, area)).isNull() }
        }
        // Reopen, a skipped meal, a check-in, a fast recomputed from food: no moment.
        DayAction.entries.filter { it != DayAction.CLOSE }.forEach {
            assertThat(of(Kind.DAY, Area.DAY, action = it)).isNull()
        }
        assertThat(of(Kind.DAY, Area.DAY, action = null)).isNull()
    }

    @Test
    fun `FR-V40 P13 medication writes - no moment`() {
        Kind.entries.forEach { assertThat(of(it, Area.MED)).isNull() }
    }

    @Test
    fun `A-12 only his own saves in the app - never a notification, widget, Claude, Health Connect or shortcut`() {
        Source.entries.filter { it != Source.APP }.forEach { source ->
            assertThat(of(Kind.ADD, Area.FOOD, source)).isNull()
            assertThat(of(Kind.DAY, Area.DAY, source, DayAction.CLOSE)).isNull()
        }
    }
}
