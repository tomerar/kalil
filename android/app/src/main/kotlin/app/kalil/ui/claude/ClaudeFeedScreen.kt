package app.kalil.ui.claude

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.kalil.R
import app.kalil.ui.components.EmptyState

@Composable
fun ClaudeFeedScreen() {
    EmptyState(
        title = stringResource(R.string.nav_claude),
        body = stringResource(R.string.coming_soon),
    )
}
