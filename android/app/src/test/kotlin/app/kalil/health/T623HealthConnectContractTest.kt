package app.kalil.health

import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import app.kalil.HealthRationale
import app.kalil.core.health.SleepNight
import app.kalil.core.health.WatchWorkouts
import app.kalil.ui.navigation.SettingsSection
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 012 T623: what `:core` copied from Health Connect still matches the library (A-17), the manifest asks only what the
 * watch features need and never calories burned or routes (A-12, FR-W13, D-97), and Health Connect's "why" intents open
 * Settings › Health (A-13).
 */
class T623HealthConnectContractTest {
    @Test
    fun `A-17 the exercise-type ints in core equal ExerciseSessionRecord's constants`() {
        mapOf(
            WatchWorkouts.RUNNING to ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            WatchWorkouts.RUNNING_TREADMILL to ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
            WatchWorkouts.WALKING to ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
            WatchWorkouts.HIKING to ExerciseSessionRecord.EXERCISE_TYPE_HIKING,
            WatchWorkouts.STRENGTH_TRAINING to ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            WatchWorkouts.WEIGHTLIFTING to ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
            WatchWorkouts.HIGH_INTENSITY_INTERVAL_TRAINING to
                ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING,
            WatchWorkouts.YOGA to ExerciseSessionRecord.EXERCISE_TYPE_YOGA,
            WatchWorkouts.PILATES to ExerciseSessionRecord.EXERCISE_TYPE_PILATES,
            WatchWorkouts.STRETCHING to ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING,
            WatchWorkouts.CALISTHENICS to ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS,
        ).forEach { (copy, library) -> assertThat(copy).isEqualTo(library) }
    }

    @Test
    fun `A-17 the awake sleep stages in core are SleepSessionRecord's awake, out-of-bed and awake-in-bed`() {
        val awake = setOf(
            SleepSessionRecord.STAGE_TYPE_AWAKE,
            SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
            SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
        )
        val asleep = setOf(
            SleepSessionRecord.STAGE_TYPE_UNKNOWN,
            SleepSessionRecord.STAGE_TYPE_SLEEPING,
            SleepSessionRecord.STAGE_TYPE_LIGHT,
            SleepSessionRecord.STAGE_TYPE_DEEP,
            SleepSessionRecord.STAGE_TYPE_REM,
        )
        awake.forEach { assertWithMessage("stage $it").that(SleepNight.isAwakeStage(it)).isTrue() }
        asleep.forEach { assertWithMessage("stage $it").that(SleepNight.isAwakeStage(it)).isFalse() }
    }

    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val permissions = Regex("""uses-permission\s+android:name="([^"]+)"""").findAll(manifest)
        .map { it.groupValues[1] }.toList()

    @Test
    fun `A-12 A-13 the manifest asks exercise, distance, sleep and background reads`() {
        assertThat(permissions).containsAtLeast(
            "android.permission.health.READ_EXERCISE",
            "android.permission.health.READ_DISTANCE",
            "android.permission.health.READ_SLEEP",
            "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND",
        )
    }

    @Test
    fun `A-12 FR-W13 D-97 never calories burned, never exercise routes`() {
        val banned = permissions.filter { it.endsWith("_CALORIES_BURNED") || it.endsWith("READ_EXERCISE_ROUTES") }
        assertWithMessage("calories burned and routes are never asked (D-97, location)").that(banned).isEmpty()
        assertThat(manifest).doesNotContain("CALORIES_BURNED")
        assertThat(manifest).doesNotContain("EXERCISE_ROUTE")
    }

    @Test
    fun `A-13 Health Connect's rationale and usage intents open Settings - Health, nothing else does`() {
        assertThat(HealthRationale.section("androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"))
            .isEqualTo(SettingsSection.HEALTH)
        assertThat(HealthRationale.section("android.intent.action.VIEW_PERMISSION_USAGE"))
            .isEqualTo(SettingsSection.HEALTH)
        assertThat(HealthRationale.section(android.content.Intent.ACTION_SEND)).isNull()
        assertThat(HealthRationale.section(null)).isNull()
        // Both actions still reach MainActivity through the alias.
        assertThat(manifest).contains(HealthRationale.ACTION_RATIONALE)
        assertThat(manifest).contains(HealthRationale.ACTION_USAGE)
    }
}
