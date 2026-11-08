package app.kalil.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.coach.WeeklyStats
import app.kalil.ui.components.byContent
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.components.markdownLite
import app.kalil.ui.theme.CardShape
import java.util.Locale

/** The latest weekly summary (T090): numbers always, the narrative when there is one (US7 #1, #5). */
@Composable
fun WeeklySummaryCard(stats: WeeklyStats, narrative: String?) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.weekly_review_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            val body = MaterialTheme.typography.bodyMedium
            Text(stringResource(R.string.weekly_days_logged, formatNumber(stats.daysLogged)), style = body)
            stats.avgKcal?.let { Text(stringResource(R.string.weekly_avg_kcal, formatNumber(it)), style = body) }
            Text(stringResource(R.string.weekly_on_target, formatNumber(stats.daysOnTarget)), style = body)
            Text(stringResource(R.string.weekly_water, formatNumber(stats.waterDaysMet)), style = body)
            Text(stringResource(R.string.weekly_workouts, ltr(stats.workouts)), style = body)
            stats.avgSteps?.let { Text(stringResource(R.string.weekly_steps, formatNumber(it)), style = body) }
            stats.trendChangeKg?.let {
                Text(stringResource(R.string.weekly_trend, ltr(String.format(Locale.ROOT, "%+.1f", it))), style = body)
            }
            narrative?.let {
                Text(
                    markdownLite(it),
                    style = MaterialTheme.typography.bodyLarge.byContent(),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
