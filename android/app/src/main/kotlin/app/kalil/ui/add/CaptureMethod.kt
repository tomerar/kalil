package app.kalil.ui.add

/**
 * Ways to log, from the CaptureFab (ux-flows §3) and Add Food hub (T037). D-52: photos and descriptions are
 * recognised in the Claude app ([CLAUDE]) and come back by Share or [PASTE].
 */
enum class CaptureMethod { CLAUDE, PASTE, FAVORITE, BARCODE, MANUAL, WATER, WEIGHT, WORKOUT, SNACK }
