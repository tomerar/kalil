package app.kalil.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.kalil.R
import app.kalil.ui.components.EmptyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(onOpenSettings: () -> Unit) {
    Column {
        TopAppBar(
            title = { Text(stringResource(R.string.nav_today)) },
            actions = {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = stringResource(R.string.cd_open_settings))
                }
            },
        )
        EmptyState(
            title = stringResource(R.string.today_empty_title),
            body = stringResource(R.string.today_empty_body),
        )
    }
}
