package app.kalil.core.target

/** 013 FR-C02: onboarding defaults for NEW profiles only (an existing profile keeps its stored values). */
object Onboarding {
    /** Most people pick one level too high; the lower one is corrected by the weekly learning (D-102). */
    val DEFAULT_ACTIVITY: ActivityLevel = ActivityLevel.SEDENTARY
}
