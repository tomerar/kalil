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
}
