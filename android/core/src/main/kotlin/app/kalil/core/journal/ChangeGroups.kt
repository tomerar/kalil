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
)

/** The bar's action (ux §6.3): Undo a change, or redo by its effect („מחק שוב“, „הוסף שוב“, „החזר את השינוי“). */
sealed interface BarAction {
    data object Undo : BarAction

    /** Reverting a revert; [originalKind] names the effect verb. */
    data class Redo(val originalKind: Kind?) : BarAction
}

/** FR-H42, H43, A-3, A-12, ux §6.3 and §13.7: which group the bar shows, the sheet's rows and its count. */
object ChangeGroups {
    /** One meta per group, newest first. */
    fun newestFirst(rows: List<GroupMeta>): List<GroupMeta> = rows.distinctBy { it.groupId }
        .sortedWith(compareByDescending<GroupMeta> { it.at }.thenByDescending { it.groupId })

    /**
     * The bar's group: the newest group the user made in the app today (any affected day), shown only while that
     * group isn't dismissed. Background sources never replace it (round 5 Q1).
     */
    fun bar(groups: List<GroupMeta>, today: String): GroupMeta? = newestFirst(groups)
        .firstOrNull { it.madeDay == today && it.source == Source.APP }
        ?.takeIf { it.dismissedAt == null }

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

    fun barAction(group: GroupMeta, groups: List<GroupMeta>): BarAction = if (group.kind == Kind.REVERT) {
        BarAction.Redo(originalKindOf(group, groups))
    } else {
        BarAction.Undo
    }

    /** The first non-revert group of a revert chain (what the effect verb names). */
    fun originalKindOf(group: GroupMeta, groups: List<GroupMeta>): Kind? {
        val byId = groups.associateBy { it.groupId }
        var g: GroupMeta? = group
        val seen = mutableSetOf<String>()
        while (g != null && g.kind == Kind.REVERT && seen.add(g.groupId)) g = g.revertsGroupId?.let(byId::get)
        return g?.kind?.takeIf { it != Kind.REVERT }
    }
}
