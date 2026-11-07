package app.kalil.ui.progress

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.kalil.R
import app.kalil.ui.components.EmptyState

@Composable
fun ProgressScreen() {
    EmptyState(
        title = stringResource(R.string.nav_progress),
        body = stringResource(R.string.coming_soon),
    )
}
