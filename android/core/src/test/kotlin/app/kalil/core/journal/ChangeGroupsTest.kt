package app.kalil.core.journal

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T601 (FR-H42, H43, A-3, A-12, round 5 Q1/Q8, ux §6.3, §13.7): groups, the bar's group and the sheet's count. */
class ChangeGroupsTest {
    private fun g(
        id: String,
        at: Long,
        made: String = "2026-12-04",
        kind: Kind = Kind.ADD,
        source: Source = Source.APP,
        reverts: String? = null,
        dismissed: Long? = null,
        day: String = made,
    ) = GroupMeta(
        groupId = id,
        at = at,
        madeDay = made,
        logicalDay = day,
        area = Area.FOOD,
        kind = kind,
        source = source,
        revertsGroupId = reverts,
        dismissedAt = dismissed,
    )

    @Test
    fun `T601 groups come newest first, one per groupId`() {
        val rows = listOf(g("a", 1), g("b", 3), g("a", 1), g("c", 2))
        assertThat(ChangeGroups.newestFirst(rows).map { it.groupId }).containsExactly("b", "c", "a").inOrder()
    }

    @Test
    fun `T601 A-3 the bar shows the newest group made today, whatever day it changed`() {
        val yesterdayEdit = g("y", 50, made = "2026-12-04", day = "2026-12-03")
        val older = g("o", 10)
        assertThat(ChangeGroups.bar(listOf(older, yesterdayEdit), today = "2026-12-04")?.groupId).isEqualTo("y")
    }

    @Test
    fun `T601 A-3 after close the bar hides - an older group never resurfaces`() {
        val groups = listOf(g("old", 10), g("new", 20, dismissed = 25))
        assertThat(ChangeGroups.bar(groups, today = "2026-12-04")).isNull()
    }

    @Test
    fun `T601 a new logical day hides the bar`() {
        assertThat(ChangeGroups.bar(listOf(g("x", 10, made = "2026-12-03")), today = "2026-12-04")).isNull()
    }

    @Test
    fun `T601 A-12 round 5 Q1 - background changes never replace the bar`() {
        val mine = g("mine", 10)
        val hc = g("hc", 20, source = Source.HEALTH_CONNECT)
        val notif = g("n", 30, source = Source.NOTIFICATION)
        val widget = g("w", 40, source = Source.WIDGET)
        assertThat(ChangeGroups.bar(listOf(mine, hc, notif, widget), today = "2026-12-04")?.groupId).isEqualTo("mine")
    }

    @Test
    fun `T601 round 5 Q8 - the sheet lists a day by when the change was made`() {
        val groups = listOf(g("a", 1, made = "2026-12-04", day = "2026-12-03"), g("b", 2, made = "2026-12-03"))
        assertThat(ChangeGroups.madeOn(groups, "2026-12-04").map { it.groupId }).containsExactly("a")
    }

    @Test
    fun `T601 reverted state follows the chain - undo, redo, undo`() {
        val orig = g("g", 1)
        val undo = g("r1", 2, kind = Kind.REVERT, reverts = "g")
        assertThat(ChangeGroups.isReverted("g", listOf(orig, undo))).isTrue()
        val redo = g("r2", 3, kind = Kind.REVERT, reverts = "r1")
        assertThat(ChangeGroups.isReverted("g", listOf(orig, undo, redo))).isFalse()
        assertThat(ChangeGroups.isReverted("r1", listOf(orig, undo, redo))).isTrue()
        val again = g("r3", 4, kind = Kind.REVERT, reverts = "r2")
        assertThat(ChangeGroups.isReverted("g", listOf(orig, undo, redo, again))).isTrue()
    }

    @Test
    fun `T601 ux 13-7 an undo never raises the count`() {
        val before = listOf(g("a", 1), g("b", 2))
        val after = before + g("r", 3, kind = Kind.REVERT, reverts = "b")
        assertThat(ChangeGroups.count(before)).isEqualTo(2)
        assertThat(ChangeGroups.count(after)).isEqualTo(2)
    }

    @Test
    fun `T601 the bar action - undo for a change, the effect verb for a revert`() {
        val orig = g("g", 1, kind = Kind.DELETE)
        assertThat(ChangeGroups.barAction(orig, listOf(orig))).isEqualTo(BarAction.Undo)
        val undo = g("r", 2, kind = Kind.REVERT, reverts = "g")
        assertThat(ChangeGroups.barAction(undo, listOf(orig, undo))).isEqualTo(BarAction.Redo(Kind.DELETE))
    }

    @Test
    fun `T605 D-80 a medication change never shows while the module is off - and no older change resurfaces`() {
        val food = g("food", 10)
        val med = g("med", 20).copy(area = Area.MED)
        assertThat(ChangeGroups.bar(listOf(food, med), today = "2026-12-04", medOn = true)?.groupId).isEqualTo("med")
        assertThat(ChangeGroups.bar(listOf(food, med), today = "2026-12-04", medOn = false)).isNull()
    }

    @Test
    fun `T605 the bar's count - today's changes, without undos and without hidden medication groups`() {
        val groups = listOf(
            g("a", 10),
            g("b", 20, day = "2026-12-01"), // made today about another day (C1)
            g("r", 30, kind = Kind.REVERT, reverts = "a"),
            g("m", 40).copy(area = Area.MED),
            g("old", 5, made = "2026-12-03"),
        )
        assertThat(ChangeGroups.barCount(groups, today = "2026-12-04", medOn = false)).isEqualTo(2)
        assertThat(ChangeGroups.barCount(groups, today = "2026-12-04", medOn = true)).isEqualTo(3)
    }

    @Test
    fun `T605 ux 6-3 after the effect verb the change is in effect again - the bar offers Undo`() {
        val orig = g("g", 1, kind = Kind.DELETE)
        val undo = g("r1", 2, kind = Kind.REVERT, reverts = "g")
        val redo = g("r2", 3, kind = Kind.REVERT, reverts = "r1")
        val again = g("r3", 4, kind = Kind.REVERT, reverts = "r2")
        val all = listOf(orig, undo, redo, again)
        assertThat(ChangeGroups.barAction(redo, all)).isEqualTo(BarAction.Undo)
        assertThat(ChangeGroups.barAction(again, all)).isEqualTo(BarAction.Redo(Kind.DELETE))
    }

    @Test
    fun `T605 groups written in the same millisecond keep the journal's order - never an order by id`() {
        val rows = listOf(g("zzz-last", 5), g("aaa-first", 5))
        assertThat(ChangeGroups.newestFirst(rows).map { it.groupId }).containsExactly("zzz-last", "aaa-first").inOrder()
        assertThat(ChangeGroups.bar(rows.reversed(), today = "2026-12-04")?.groupId).isEqualTo("aaa-first")
    }

    @Test
    fun `T606 C1 a change to a past day lists on the day it was made and on that day - once each`() {
        val pastEdit = g("p", 10, made = "2026-12-04", day = "2026-12-01")
        val moveFrom = g("m", 20, made = "2026-12-04", day = "2026-12-04").copy(fromDay = "2026-12-02")
        val today = g("t", 30)
        val all = listOf(pastEdit, moveFrom, today, pastEdit)
        assertThat(ChangeGroups.onDay(all, "2026-12-04").map { it.groupId }).containsExactly("t", "m", "p").inOrder()
        assertThat(ChangeGroups.onDay(all, "2026-12-01").map { it.groupId }).containsExactly("p")
        assertThat(ChangeGroups.onDay(all, "2026-12-02").map { it.groupId }).containsExactly("m")
    }

    @Test
    fun `T606 ux 13-7 sheet rows - the effect verb per kind, a reverted original shows when, deletes only`() {
        val add = g("a", 10)
        val del = g("d", 20, kind = Kind.DELETE)
        val edit = g("e", 30, kind = Kind.EDIT)
        val undoDel = g("r", 40, kind = Kind.REVERT, reverts = "d")
        val all = listOf(add, del, edit, undoDel)
        val rows = ChangeGroups.sheet(all, "2026-12-04").associateBy { it.group.groupId }
        assertThat(rows.getValue("a").action).isEqualTo(RowAction.Remove)
        assertThat(rows.getValue("e").action).isEqualTo(RowAction.RestoreValue)
        assertThat(rows.getValue("d").action).isNull()
        assertThat(rows.getValue("d").revertedAt).isEqualTo(40)
        assertThat(rows.getValue("r").action).isEqualTo(RowAction.Redo(Kind.DELETE))
        assertThat(ChangeGroups.sheet(all, "2026-12-04", deletedOnly = true).map { it.group.groupId })
            .containsExactly("r", "d").inOrder()
    }

    @Test
    fun `T606 P13 medication rows only while the module is on, an area filter keeps its area`() {
        val med = g("m", 10).copy(area = Area.MED)
        val water = g("w", 20).copy(area = Area.WATER)
        assertThat(ChangeGroups.sheet(listOf(med, water), "2026-12-04", medOn = false).map { it.group.groupId })
            .containsExactly("w")
        assertThat(ChangeGroups.sheet(listOf(med, water), "2026-12-04", area = Area.MED).map { it.group.groupId })
            .containsExactly("m")
    }

    @Test
    fun `T606 A-17 a 30-day journal of 600 groups lays out in under 50 ms`() {
        val groups = (0 until 600).map { i ->
            g(
                "g$i",
                i.toLong(),
                made = "2026-11-${(i % 30 + 1).toString().padStart(2, '0')}",
                kind = Kind.entries[i % 6],
            )
        } + (0 until 100).map { i -> g("r$i", 1_000L + i, kind = Kind.REVERT, reverts = "g${i * 6}") }
        ChangeGroups.sheet(groups, "2026-11-15") // warm up
        val start = System.nanoTime()
        repeat(10) {
            ChangeGroups.days(groups)
            ChangeGroups.sheet(groups, "2026-11-15")
        }
        assertThat((System.nanoTime() - start) / 10 / 1_000_000).isLessThan(50)
    }
}
