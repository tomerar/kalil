package app.kalil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.repo.ProfileRepository
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** T414d (L7, US-L7): the daily drinks goal in "היום שלי" (My day) — profile.waterGoalMl, in 250 ml steps. */
@HiltViewModel
class FluidGoalViewModel
    @Inject
    constructor(private val profiles: ProfileRepository) : ViewModel() {
        /** Null until the profile is there (no goal to change before onboarding). */
        val goalMl: StateFlow<Int?> = profiles.observe().map { it?.waterGoalMl }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

        /** One step up or down, kept within [MIN_ML]…[MAX_ML]. */
        fun step(delta: Int) = viewModelScope.launch {
            val p = profiles.get() ?: return@launch
            val next = clamp(p.waterGoalMl + delta)
            if (next != p.waterGoalMl) profiles.save(p.copy(waterGoalMl = next))
        }

        companion object {
            const val STEP_ML = 250
            const val MIN_ML = 1000
            const val MAX_ML = 5000
            private const val STOP_TIMEOUT = 5_000L

            fun clamp(ml: Int) = ml.coerceIn(MIN_ML, MAX_ML)
        }
    }

@Composable
fun FluidGoalSection(viewModel: FluidGoalViewModel = hiltViewModel()) {
    val goal by viewModel.goalMl.collectAsStateWithLifecycle()
    goal?.let { FluidGoalContent(it, onStep = viewModel::step) }
}

/** The goal with − / + and a plain explanation of how drinks count (every drink 100 %, caloric ones also as food). */
@Composable
fun FluidGoalContent(goalMl: Int, onStep: (Int) -> Unit) {
    val step = FluidGoalViewModel.STEP_ML
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.fluid_goal_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val less = stringResource(R.string.fluid_goal_less_cd, formatNumber(step))
            val more = stringResource(R.string.fluid_goal_more_cd, formatNumber(step))
            OutlinedButton(
                onClick = { onStep(-step) },
                enabled = goalMl > FluidGoalViewModel.MIN_ML,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = less },
            ) { Text(ltr("−${formatNumber(step)}")) }
            Text(
                stringResource(R.string.fluid_goal_value, formatNumber(goalMl)),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            OutlinedButton(
                onClick = { onStep(step) },
                enabled = goalMl < FluidGoalViewModel.MAX_ML,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = more },
            ) { Text(ltr("+${formatNumber(step)}")) }
        }
        Text(
            stringResource(R.string.fluid_goal_explain),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@KalilPreviews
@Composable
private fun FluidGoalPreview() = KalilTheme { Surface { FluidGoalContent(2500) {} } }
