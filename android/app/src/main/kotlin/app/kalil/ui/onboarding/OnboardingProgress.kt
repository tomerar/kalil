package app.kalil.ui.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalil.R

/** The onboarding steps, in order (003 U-O-17: "Step 3 of 6"). */
enum class OnboardingStep { WELCOME, FOLDER, PROFILE, DAY, REMINDERS, PHOTO }

/** Which way through onboarding he took — a restored phone skips the steps it already has. */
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
}

/** "Step X of Y" and a thin bar above an onboarding screen; the screen keeps the rest of the space. */
@Composable
fun OnboardingFrame(step: OnboardingStep, path: OnboardingPath, content: @Composable () -> Unit) {
    val (n, total) = path.position(step)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                Text(
                    stringResource(R.string.onb_step, n, total),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { n / total.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Column(Modifier.weight(1f)) { content() }
        }
    }
}
