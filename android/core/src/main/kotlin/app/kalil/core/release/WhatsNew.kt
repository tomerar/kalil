package app.kalil.core.release

/** T093: when to show "What's new" (once per new version, after setup, never on a fresh install). */
object WhatsNew {
    fun base(versionName: String): String = versionName.substringBefore('-')

    fun shouldShow(lastSeen: String?, current: String, onboardingDone: Boolean): Boolean =
        onboardingDone && lastSeen != null && lastSeen != base(current)
}
