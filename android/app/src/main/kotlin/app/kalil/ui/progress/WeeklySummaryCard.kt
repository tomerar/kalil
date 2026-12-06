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
fun WeeklySummaryCard(weekStart: String, stats: WeeklyStats, narrative: String?) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val date = java.time.LocalDate.parse(weekStart)
        .format(
            java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale),
        )
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.weekly_review_title, date),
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
                val trend = app.kalil.ui.components.signedLtr(String.format(Locale.ROOT, "%+.1f", it))
                Text(stringResource(R.string.weekly_trend, trend), style = body)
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
