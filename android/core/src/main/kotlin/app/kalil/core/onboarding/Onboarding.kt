package app.kalil.core.onboarding

/** The onboarding steps, in order (003 U-O-17: "Step 3 of 6"). Stored by name: never rename, add at the end. */
enum class OnboardingStep { WELCOME, FOLDER, PROFILE, DAY, REMINDERS, PHOTO }

/** Which way through onboarding he took — a restored phone skips the steps it already has. Stored by name. */
enum class OnboardingPath(val steps: List<OnboardingStep>) {
    FRESH(OnboardingStep.entries),
    RESTORED(listOf(OnboardingStep.WELCOME, OnboardingStep.REMINDERS, OnboardingStep.PHOTO)),

    /** The folder already held a profile (e.g. Auto Backup restored it). */
    EXISTING(listOf(OnboardingStep.WELCOME, OnboardingStep.FOLDER, OnboardingStep.REMINDERS, OnboardingStep.PHOTO)),
    ;

    /** 1-based position and the total on this path; a step not on it counts as the next one (never "4 of 3"). */
    fun position(step: OnboardingStep): Pair<Int, Int> {
        val i = steps.indexOf(step).takeIf { it >= 0 } ?: steps.count { it.ordinal < step.ordinal }
        return (i + 1).coerceAtMost(steps.size) to steps.size
    }

    /** [step] if it is on this path, else the next step on it (the last one when nothing follows). */
    fun onPath(step: OnboardingStep): OnboardingStep = steps.firstOrNull { it.ordinal >= step.ordinal } ?: steps.last()
}

/**
 * Where onboarding stands, persisted so a swiped-away app resumes at the same screen (SM-F-01, G27).
 * "Done" is not a step: it is written only when he leaves the last step (T443 wires it).
 * [profileSubStep]: 0 = profile, 1 = goal; meaningful only at [OnboardingStep.PROFILE], otherwise 0.
 */
data class OnboardingProgress(
    val path: OnboardingPath = OnboardingPath.FRESH,
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val profileSubStep: Int = 0,
) {
    /** One string for DataStore, e.g. `FRESH/PROFILE/1`. */
    fun encode(): String = normalized().let { "${it.path.name}$SEP${it.step.name}$SEP${it.profileSubStep}" }

    /** The step kept on the path and the sub-step in range. */
    fun normalized(): OnboardingProgress {
        val s = path.onPath(step)
        val sub = if (s == OnboardingStep.PROFILE) profileSubStep.coerceIn(0, MAX_PROFILE_SUB_STEP) else 0
        return OnboardingProgress(path, s, sub)
    }

    companion object {
        const val MAX_PROFILE_SUB_STEP = 1
        private const val SEP = '/'

        /**
         * Never throws. Nothing saved → null (not started). An unknown path → FRESH; an unknown step → the first
         * step of the path; an unreadable sub-step → 0. A newer or damaged value restarts only the part it cannot
         * read.
         */
        fun decode(raw: String?): OnboardingProgress? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.trim().split(SEP)
            val path = OnboardingPath.entries.firstOrNull { it.name == parts.getOrNull(0) } ?: OnboardingPath.FRESH
            val step = OnboardingStep.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: path.steps.first()
            val sub = parts.getOrNull(2)?.toIntOrNull() ?: 0
            return OnboardingProgress(path, step, sub).normalized()
        }
    }
}
