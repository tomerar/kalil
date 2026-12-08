package app.kalil.core.habits

import app.kalil.core.model.FastingMode

/**
 * 014 T691 (ux §9, FR-V23): the fasting area's ring clock, from the live [FastState] and the plan — display only.
 * - [fasting]: inside the fast (or the closed kitchen) rather than the eating window (or the open kitchen).
 * - [progress]: how much of the current side has passed, 0–1 (a fast ended or started by hand never leaves 0–1).
 * - [remainingMin]: minutes until the side changes, by the minute of the day the state was built on.
 * - [opensMin] / [closesMin]: the window's (or the kitchen's) opening and closing minute of the day.
 */
data class FastDial(
    val fasting: Boolean,
    val progress: Float,
    val remainingMin: Int,
    val opensMin: Int?,
    val closesMin: Int?,
) {
    /** The countdown in seconds [secondOfMinute] seconds into the current minute, never below 0. */
    fun remainingSeconds(secondOfMinute: Int): Int = (remainingMin * SEC - secondOfMinute).coerceAtLeast(0)

    companion object {
        private const val DAY = 24 * 60
        private const val SEC = 60

        fun of(state: FastState, plan: FastingPlan): FastDial? {
            val cut = plan.mode == FastingMode.CUTOFF
            val opens = if (cut) plan.dayStartMin else plan.windowStartMin
            val closes = if (cut) plan.cutoffMin else plan.windowEndMin
            val openLength = span(opens, closes)
            val closedLength = span(closes, opens)
            return when (state) {
                FastState.Off -> null
                is FastState.Eating -> side(false, state.closesInMin, openLength, opens, closes)
                is FastState.Open -> side(false, state.closesInMin, openLength, opens, closes)
                is FastState.KitchenClosed -> side(true, state.opensInMin, closedLength, opens, closes)
                is FastState.Fasting -> {
                    val whole = state.fastedMin + state.opensInMin
                    val progress = if (whole <= 0) 1f else state.fastedMin.toFloat() / whole
                    FastDial(true, progress.coerceIn(0f, 1f), state.opensInMin, opens, closes)
                }
            }
        }

        /** „7:18:21“ — hours unpadded, minutes and seconds two digits (tabular in the UI); below 0 reads 0:00:00. */
        fun clock(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            val h = s / (SEC * SEC)
            val m = s / SEC % SEC
            return "$h:${two(m)}:${two(s % SEC)}"
        }

        private fun two(n: Int) = n.toString().padStart(2, '0')

        private fun span(from: Int?, to: Int?): Int? =
            if (from == null || to == null) null else Math.floorMod(to - from, DAY).takeIf { it > 0 } ?: DAY

        private fun side(fasting: Boolean, left: Int, length: Int?, opens: Int?, closes: Int?): FastDial {
            val progress = if (length == null || length <= 0) 0f else (length - left).toFloat() / length
            return FastDial(fasting, progress.coerceIn(0f, 1f), left, opens, closes)
        }
    }
}
