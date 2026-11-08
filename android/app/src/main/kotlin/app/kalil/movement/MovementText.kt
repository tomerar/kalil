package app.kalil.movement

import android.content.Context
import androidx.annotation.StringRes
import app.kalil.R
import app.kalil.core.model.ExerciseUnit
import app.kalil.core.model.WorkoutType

@StringRes
fun workoutTypeName(type: WorkoutType): Int = when (type) {
    WorkoutType.RUN -> R.string.workout_run
    WorkoutType.GYM -> R.string.workout_gym
    WorkoutType.HOME -> R.string.workout_home
    WorkoutType.WALK -> R.string.workout_walk
    WorkoutType.OTHER -> R.string.workout_other
}

/** "10 push-ups", "30 s plank" — seeded names in the owner's language, custom names as typed. */
fun exerciseLabel(context: Context, name: String, amount: Int, unit: ExerciseUnit): String {
    val r = context.resources
    return when (name) {
        "@pushups" -> r.getQuantityString(R.plurals.micro_pushups, amount, amount)
        "@squats" -> r.getQuantityString(R.plurals.micro_squats, amount, amount)
        "@plank" -> r.getQuantityString(R.plurals.micro_plank, amount, amount)
        "@lunges" -> r.getQuantityString(R.plurals.micro_lunges, amount, amount)
        "@stairs" -> r.getQuantityString(R.plurals.micro_stairs, amount, amount)
        else -> when (unit) {
            ExerciseUnit.REPS -> context.getString(R.string.micro_custom_reps, amount, name)
            ExerciseUnit.SECONDS -> context.getString(R.string.micro_custom_seconds, amount, name)
        }
    }
}

/** Grouped integer for notifications ("8,000"), isolated so it stays LTR in Hebrew text. */
fun formatInt(context: Context, value: Int): String {
    val locale = context.resources.configuration.locales[0]
    return androidx.core.text.BidiFormatter.getInstance(locale)
        .unicodeWrap(android.icu.text.NumberFormat.getIntegerInstance(locale).format(value))
}
