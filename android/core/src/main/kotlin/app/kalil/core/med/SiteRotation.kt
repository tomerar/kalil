package app.kalil.core.med

/** One past injection: where and when (epoch millis). */
data class SiteUse(val site: InjectionSite, val at: Long)

/** The suggested site and when it was last used (null = never) — „מוצע: בטן ימין (פעם אחרונה לפני 3 שבועות)“. */
data class SiteSuggestion(val site: InjectionSite, val lastUsed: Long?)

/**
 * FR-RX19, A-12: the enabled site with the oldest last use; never used = oldest; ties in the fixed enum order. Only a
 * suggestion — any site can be chosen. Null when no site is enabled.
 */
object SiteRotation {
    fun next(history: List<SiteUse>, enabled: Set<InjectionSite>): SiteSuggestion? {
        val last = history.groupBy { it.site }.mapValues { (_, uses) -> uses.maxOf { it.at } }
        return InjectionSite.entries.filter { it in enabled }
            .minWithOrNull(compareBy<InjectionSite> { last[it] ?: Long.MIN_VALUE }.thenBy { it.ordinal })
            ?.let { SiteSuggestion(it, last[it]) }
    }
}

/**
 * FR-RX01, RX07 (P13): every place the module can show itself, listed once. A screen asks the gate before it shows
 * any of them; off hides all of them (the hidden-entry-point test walks this list).
 */
enum class ModuleEntry {
    /** Settings hub › the module's place (after „יעד“) and its deep link. */
    HUB_PLACE,

    /** Today › „התרופה שלי“ (and its collapsed one-line form, A-11). */
    TODAY_CARD,

    /** The `medication` channel: dose, follow-up and task reminders. */
    NOTIFICATIONS,

    /** The week-4 summary card and the pre-visit offer (NC-6). */
    SUMMARY_OFFER,

    /** Protein-gap chips on Today's protein card (FR-RX21). */
    PROTEIN_CHIPS,

    /** Protein first among the macros and the first-meal hint (FR-RX20). */
    PROTEIN_FIRST,

    /** The very-low-intake line on Today and in the close-day header (FR-RX23, RX24). */
    LOW_INTAKE_LINE,

    /** The fluids line on the water card after GI symptoms (FR-RX25). */
    FLUIDS_LINE,

    /** The walking bar on the medication screen (the general bar in Movement is not the module's, NC-2 (a)). */
    WALKING_IN_MODULE,

    /** What's new: the module line, only for users with it on. */
    WHATS_NEW_LINE,
}

/** P13: one rule — a module entry point is visible only while the module is on. */
object ModuleGate {
    @Suppress("UnusedParameter") // one list, one rule: every entry follows the switch (FR-RX01)
    fun visible(entry: ModuleEntry, enabled: Boolean): Boolean = enabled
}
