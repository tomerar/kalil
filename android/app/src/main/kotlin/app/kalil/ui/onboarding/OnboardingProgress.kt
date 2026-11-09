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
import app.kalil.core.onboarding.OnboardingPath
import app.kalil.core.onboarding.OnboardingProgress
import app.kalil.core.onboarding.OnboardingStep
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.navigation.OnboardingDayRoute
import app.kalil.ui.navigation.OnboardingFolderRoute
import app.kalil.ui.navigation.OnboardingPhotoRoute
import app.kalil.ui.navigation.OnboardingRemindersRoute
import app.kalil.ui.navigation.OnboardingRestoreRoute
import app.kalil.ui.navigation.OnboardingSetupRoute
import javax.inject.Inject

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

/**
 * Where the app opens (SM-F-01): null = Today; otherwise the onboarding step to resume. A saved step wins over
 * "done" (a restore marks done before Reminders and Photo); a backup folder whose permission is gone always
 * restarts at Welcome, so the newer folder backup is offered (review US2 #6).
 */
fun onboardingStart(done: Boolean, saved: OnboardingProgress?, folderAccessOk: Boolean): OnboardingProgress? =
    when {
        !folderAccessOk -> OnboardingProgress()
        saved != null -> saved.normalized()
        done -> null
        else -> OnboardingProgress()
    }

/** The screen of each step. */
fun OnboardingStep.route(): Any = when (this) {
    OnboardingStep.WELCOME -> OnboardingRestoreRoute
    OnboardingStep.FOLDER -> OnboardingFolderRoute
    OnboardingStep.PROFILE -> OnboardingSetupRoute
    OnboardingStep.DAY -> OnboardingDayRoute
    OnboardingStep.REMINDERS -> OnboardingRemindersRoute
    OnboardingStep.PHOTO -> OnboardingPhotoRoute
}

/** The screens to open on top of Welcome to resume at [progress] (Back then walks the same way, SM-F-02). */
fun resumeStack(progress: OnboardingProgress): List<OnboardingStep> =
    progress.path.steps.drop(1).filter { it.ordinal <= progress.step.ordinal }

/** Persists each step as it is reached; "done" only when he leaves the last step (T443, SM-F-01). */
@dagger.hilt.android.lifecycle.HiltViewModel
class OnboardingProgressViewModel
    @Inject
    constructor(private val settings: SettingsStore) : androidx.lifecycle.ViewModel() {
        /** The profile step keeps its saved sub-step when it is re-entered (resume after a swipe-away). */
        suspend fun reached(path: OnboardingPath, step: OnboardingStep) {
            val sub = settings.onboardingProgress()?.takeIf { it.step == step }?.profileSubStep ?: 0
            settings.setOnboardingProgress(OnboardingProgress(path, step, sub))
        }

        suspend fun finish() = settings.finishOnboarding()
    }
