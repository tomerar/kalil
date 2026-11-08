package app.kalil.core.release

/**
 * T093: when to show "What's new". Notes are written for one version ([notesVersion]); they show
 * once, after setup, only on an install that was updated (never a fresh install), and only while
 * the running version is the one they describe (review M4/L4).
 */
object WhatsNew {
    fun base(versionName: String): String = versionName.substringBefore('-')

    fun shouldShow(
        lastSeen: String?,
        notesVersion: String,
        current: String,
        onboardingDone: Boolean,
        updatedInstall: Boolean,
    ): Boolean = onboardingDone &&
        base(current) == notesVersion &&
        lastSeen != notesVersion &&
        (lastSeen != null || updatedInstall)
}
