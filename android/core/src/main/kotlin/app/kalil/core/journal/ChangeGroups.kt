package app.kalil.core.journal

/** The group-level facts of a change (the same on every journal row of the group). */
data class GroupMeta(
    val groupId: String,
    val at: Long,
    /** The logical day the change was made (A-3): the bar and the sheet use it. */
    val madeDay: String,
    /** The logical day the change affects. */
    val logicalDay: String,
    val area: Area,
    val kind: Kind,
    val source: Source,
    val revertsGroupId: String? = null,
    val dismissedAt: Long? = null,
    /** C1 (2026-12-04): the day a move or copy came from, when it isn't [logicalDay] (the summary's `day`). */
    val fromDay: String? = null,
)

/** A changes-sheet row's button (ux §13.7): „הסר“, „החזר“, „החזר ל-…“, or the effect verb on an undo. */
sealed interface RowAction {
    data object Remove : RowAction

    data object Restore : RowAction

    data object RestoreValue : RowAction

    data class Redo(val originalKind: Kind?) : RowAction
}

/**
 * One row of the changes sheet: no [action] while the group is undone — then [revertedAt] says when („בוטל ב-“) — or
 * once it was reverted at all (F1-16: the chain's newest link carries the verb).
 */
data class SheetRow(val group: GroupMeta, val action: RowAction?, val revertedAt: Long?)

/** The bar's action (ux §6.3): Undo a change, or redo by its effect („מחק שוב“, „הוסף שוב“, „החזר את השינוי“). */
sealed interface BarAction {
    data object Undo : BarAction

    /** Reverting a revert; [originalKind] names the effect verb. */
    data class Redo(val originalKind: Kind?) : BarAction
}

/** FR-H42, H43, A-3, A-12, ux §6.3 and §13.7: which group the bar shows, the sheet's rows and its count. */
@Suppress("TooManyFunctions") // one home for the journal's group rules: bar, sheet and verbs read the same logic
object ChangeGroups {
    /**
     * One meta per group, newest first. Groups with the same `at` keep the given order (the journal lists the last
     * written first), never an order by id.
     */
    fun newestFirst(
        rows: List<GroupMeta>,
    ): List<GroupMeta> = rows.distinctBy { it.groupId }.sortedByDescending { it.at }

    /**
     * The bar's group: the newest group the user made in the app today (any affected day), shown only while that
     * group isn't dismissed. Background sources never replace it (round 5 Q1). A medication group shows only while
     * the module is on (D-80); then nothing shows, never an older group.
     */
    fun bar(groups: List<GroupMeta>, today: String, medOn: Boolean = true): GroupMeta? = newestFirst(groups)
        .firstOrNull { it.madeDay == today && it.source == Source.APP }
        ?.takeIf { it.dismissedAt == null && (medOn || it.area != Area.MED) }

    /** The bar's „שינויים (n)“: today's changes ([count]), medication groups only while the module is on. */
    fun barCount(groups: List<GroupMeta>, today: String, medOn: Boolean): Int =
        count(madeOn(groups, today).filter { medOn || it.area != Area.MED })

    /** The sheet's list for [day]: groups made that day (round 5 Q8), newest first. */
    fun madeOn(groups: List<GroupMeta>, day: String): List<GroupMeta> = newestFirst(groups).filter { it.madeDay == day }

    /** True while [groupId]'s effect is undone: its newest revert is itself not reverted (undo → redo → undo …). */
    fun isReverted(groupId: String, groups: List<GroupMeta>): Boolean {
        val byReverted = newestFirst(groups).filter { it.revertsGroupId != null }.groupBy { it.revertsGroupId }
        var id = groupId
        var reverted = false
        val seen = mutableSetOf<String>()
        // Walk the chain: g ← r1 ← r2 …; each live link flips the state.
        while (seen.add(id)) {
            val next = byReverted[id]?.firstOrNull() ?: break
            reverted = !reverted
            id = next.groupId
        }
        return reverted
    }

    /** „שינויים (n)“: changes the user made, not the undos and redos of them (an undo never raises it). */
    fun count(groups: List<GroupMeta>): Int = groups.distinctBy { it.groupId }.count { it.kind != Kind.REVERT }

    /** An odd link of a revert chain undid the change (the effect verb redoes it); an even one redid it („בטל“). */
    fun barAction(group: GroupMeta, groups: List<GroupMeta>): BarAction = barAction(group, byId(groups))

    /** The first non-revert group of a revert chain (what the effect verb names). */
    fun originalKindOf(group: GroupMeta, groups: List<GroupMeta>): Kind? = originalKindOf(group, byId(groups))

    // 011 review R19: the chain walks take the id index built once per call (the sheet's rows share one).
    private fun byId(groups: List<GroupMeta>) = groups.associateBy { it.groupId }

    private fun barAction(group: GroupMeta, byId: Map<String, GroupMeta>): BarAction =
        if (revertDepth(group, byId) % 2 == 1) BarAction.Redo(originalKindOf(group, byId)) else BarAction.Undo

    private fun revertDepth(group: GroupMeta, byId: Map<String, GroupMeta>): Int {
        var g: GroupMeta? = group
        var depth = 0
        val seen = mutableSetOf<String>()
        while (g != null && g.kind == Kind.REVERT && seen.add(g.groupId)) {
            depth++
            g = g.revertsGroupId?.let(byId::get)
        }
        return depth
    }

    private fun originalKindOf(group: GroupMeta, byId: Map<String, GroupMeta>): Kind? {
        var g: GroupMeta? = group
        val seen = mutableSetOf<String>()
        while (g != null && g.kind == Kind.REVERT && seen.add(g.groupId)) g = g.revertsGroupId?.let(byId::get)
        return g?.kind?.takeIf { it != Kind.REVERT }
    }

    /**
     * Owner clarification 2026-12-04 #1 (C1): a day's list holds the changes made that day and the changes to that day
     * (a past day's edit lists today and on that day; a move also on the day it came from), each once, newest first.
     */
    fun onDay(groups: List<GroupMeta>, day: String): List<GroupMeta> =
        newestFirst(groups).filter { it.madeDay == day || it.logicalDay == day || it.fromDay == day }

    /** The days that have changes (the „עוד ימים“ list), newest first, with their count. */
    fun days(groups: List<GroupMeta>): List<Pair<String, Int>> = groups.distinctBy { it.groupId }
        .flatMap { g -> setOfNotNull(g.madeDay, g.logicalDay, g.fromDay).map { it to g } }
        .groupBy({ it.first }, { it.second })
        .map { (day, gs) -> day to count(gs) }
        .sortedByDescending { it.first }

    /** FR-H43, ux §7 and §13.7: the sheet's rows for [day] — filters, P13 gate, each row's verb or its undo time. */
    fun sheet(
        groups: List<GroupMeta>,
        day: String,
        deletedOnly: Boolean = false,
        area: Area? = null,
        medOn: Boolean = true,
    ): List<SheetRow> {
        val byId = byId(groups)
        val revertsOf = newestFirst(groups).filter { it.revertsGroupId != null }.groupBy { it.revertsGroupId!! }
        return onDay(groups, day)
            .filter { (medOn || it.area != Area.MED) && (area == null || it.area == area) }
            .filter { !deletedOnly || effectiveKind(it, byId) == Kind.DELETE }
            .map { g ->
                val revert = revertsOf[g.groupId]?.firstOrNull()
                val undoneBy = revert?.takeIf { live(it, revertsOf) }
                // F1-16 (H1-7): only a chain's newest link acts — an older one compares rows its later links rewrote.
                SheetRow(g, if (revert != null) null else actionOf(g, byId), undoneBy?.at)
            }
    }

    /** A revert is in effect while no newer revert of it is (undo → redo → undo …). */
    private fun live(revert: GroupMeta, revertsOf: Map<String, List<GroupMeta>>): Boolean {
        var g = revert
        var on = true
        val seen = mutableSetOf<String>()
        while (seen.add(g.groupId)) {
            g = revertsOf[g.groupId]?.firstOrNull() ?: break
            on = !on
        }
        return on
    }

    private fun effectiveKind(g: GroupMeta, byId: Map<String, GroupMeta>): Kind? {
        var cur: GroupMeta? = g
        val seen = mutableSetOf<String>()
        while (cur != null && cur.kind == Kind.REVERT && seen.add(cur.groupId)) cur = cur.revertsGroupId?.let(byId::get)
        return cur?.kind?.takeIf { it != Kind.REVERT }
    }

    private fun actionOf(g: GroupMeta, byId: Map<String, GroupMeta>): RowAction? {
        val kind = when (val a = barAction(g, byId)) {
            is BarAction.Redo -> return RowAction.Redo(a.originalKind)
            BarAction.Undo -> if (g.kind == Kind.REVERT) originalKindOf(g, byId) else g.kind
        }
        return when (kind) {
            Kind.ADD, Kind.COPY -> RowAction.Remove
            Kind.DELETE -> RowAction.Restore
            Kind.EDIT, Kind.MOVE, Kind.DAY -> RowAction.RestoreValue
            Kind.REVERT, null -> null
        }
    }
}
