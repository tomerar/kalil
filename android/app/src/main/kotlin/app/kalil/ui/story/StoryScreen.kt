package app.kalil.ui.story

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.story.Focus
import app.kalil.core.story.Habit
import app.kalil.core.story.StoryCard
import app.kalil.core.story.WeeklyStory
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 002 US-D8 #2 / FR-D10: the Weekly Story. Manual only (swipe or tap the start/end edge — mirrored in
 * Hebrew because Row follows the layout direction); never auto-advances. The pager state is saveable,
 * so a process death resumes on the same card (F18 I1).
 */
@Composable
fun StoryScreen(story: WeeklyStory, narrative: String?, onClose: () -> Unit) {
    val pages = story.cards.size + if (narrative != null) 1 else 0
    val pager = rememberPagerState { pages }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            repeat(pages) { i ->
                // Plain segments: seen = primary, ahead = outline variant (the position is read via semantics).
                Box(
                    Modifier.weight(1f).height(4.dp).clearAndSetSemantics { }.background(
                        if (i <=
                            pager.currentPage
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        RoundedCornerShape(2.dp),
                    ),
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.story_close))
            }
        }
        val position = stringResource(R.string.story_position, pager.currentPage + 1, pages)
        Box(Modifier.weight(1f).semantics { contentDescription = position }) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val card = story.cards.getOrNull(page)
                // Tap zones (no overlay — an overlay would swallow the swipes): the start third goes back,
                // the end third goes forward; "start" follows the layout direction, so Hebrew mirrors.
                val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
                    androidx.compose.ui.unit.LayoutDirection.Rtl
                StoryPage(
                    if (card != null) cardText(card, story.rough, story.rest) else narrativeText(narrative.orEmpty()),
                    Modifier.pointerInput(rtl, pages) {
                        detectTapGestures { offset ->
                            val third = size.width / TAP_ZONES
                            val fromStart = if (rtl) size.width - offset.x else offset.x
                            val target = when {
                                fromStart < third -> pager.currentPage - 1
                                fromStart > size.width - third -> pager.currentPage + 1
                                else -> return@detectTapGestures
                            }
                            scope.launch { pager.animateScrollToPage(target.coerceIn(0, pages - 1)) }
                        }
                    },
                )
            }
        }
        // Re-audit E-09: a visible way on — "Next", and "Done" on the last card (taps and swipes still work).
        val last = pager.currentPage >= pages - 1
        androidx.compose.material3.Button(
            onClick = { if (last) onClose() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(stringResource(if (last) R.string.story_done else R.string.story_next)) }
    }
}

private const val TAP_ZONES = 3

/** Headline first, numbers second (design-system v2 copy rules). */
data class StoryText(val headline: String, val detail: String)

@Composable
private fun StoryPage(text: StoryText, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxSize().padding(vertical = 16.dp),
        shape = app.kalil.ui.theme.HeroShape, // design-system v2 §F largeIncreased (28)
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)
                .semantics(mergeDescendants = true) { },
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text.headline,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text.detail,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun narrativeText(narrative: String) = StoryText(stringResource(R.string.story_claude_title), narrative)

@Composable
fun cardText(card: StoryCard, rough: Boolean, rest: Boolean = false): StoryText = when (card) {
    is StoryCard.BestHabit -> when (val habit = card.habit) {
        null -> StoryText(stringResource(R.string.story_best_none), stringResource(R.string.story_best_none_detail))
        else -> StoryText(
            stringResource(
                when (habit) {
                    Habit.LOGGING -> R.string.story_best_logging
                    Habit.WATER -> R.string.story_best_water
                    Habit.FASTING -> R.string.story_best_fasting
                },
            ),
            pluralStringResource(R.plurals.story_days_of_7, card.days, card.days),
        )
    }
    is StoryCard.Calories -> if (rest) {
        // A rest week (life modes): targets were paused, so no numbers about them.
        StoryText(stringResource(R.string.story_rest), stringResource(R.string.story_rest_detail))
    } else {
        StoryText(
            stringResource(if (rough) R.string.story_calories_rough else R.string.story_calories),
            if (card.daysLogged == 0) {
                stringResource(R.string.story_no_data)
            } else {
                stringResource(
                    R.string.story_calories_detail,
                    card.daysOnTarget,
                    card.daysLogged,
                    card.avgKcal?.let { app.kalil.ui.components.formatNumber(it) } ?: "—",
                )
            },
        )
    }
    is StoryCard.Movement -> StoryText(
        stringResource(R.string.story_movement),
        stringResource(
            R.string.story_movement_detail,
            card.workoutsDone,
            card.workoutsPlanned,
            card.avgSteps?.let { app.kalil.ui.components.formatNumber(it) } ?: "—",
        ),
    )
    is StoryCard.Weight -> {
        val change = card.changeKg
        StoryText(
            stringResource(
                when {
                    change == null -> R.string.story_weight_none
                    change < 0 -> R.string.story_weight_down
                    change > 0 -> R.string.story_weight_up
                    else -> R.string.story_weight_steady
                },
            ),
            weightDetail(change),
        )
    }
    is StoryCard.Focus -> StoryText(
        stringResource(R.string.story_focus_title),
        stringResource(
            when (card.focus) {
                Focus.ONE_MEAL_A_DAY -> R.string.story_focus_one_meal
                Focus.WATER -> R.string.story_focus_water
                Focus.WORKOUTS -> R.string.story_focus_workouts
                Focus.CALORIES -> R.string.story_focus_calories
                Focus.KEEP_GOING -> R.string.story_focus_keep
                Focus.REST -> R.string.story_focus_rest
            },
        ),
    )
}

@Composable
private fun weightDetail(change: Double?): String =
    change?.let { stringResource(R.string.story_weight_detail, app.kalil.ui.progress.signedKg(it)) }
        ?: stringResource(R.string.story_weight_none_detail)

@dagger.hilt.android.lifecycle.HiltViewModel
class StoryViewModel
    @javax.inject.Inject
    constructor(private val stories: app.kalil.coach.WeeklyStories) : androidx.lifecycle.ViewModel() {
        val all = stories.observe().stateIn(
            viewModelScope,
            kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(STOP_MS),
            null,
        )

        fun viewed(id: String) = viewModelScope.launch { stories.markViewed(id) }

        private companion object {
            const val STOP_MS = 5_000L
        }
    }

@Composable
fun StoryRoute(
    id: String,
    onClose: () -> Unit,
    viewModel: StoryViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(),
) {
    val all by viewModel.all.collectAsStateWithLifecycle()
    val story = all?.firstOrNull { it.row.id == id } ?: return
    androidx.compose.runtime.LaunchedEffect(id) { viewModel.viewed(id) }
    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
        StoryScreen(story.story, story.row.narrative, onClose)
    }
}
