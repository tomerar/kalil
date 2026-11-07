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
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.ui.components.BackupBanner
import app.kalil.ui.components.EmptyState

@Composable
fun TodayRoute(onOpenSettings: () -> Unit, backupStatus: BackupStatusViewModel = hiltViewModel()) {
    val backupBroken by backupStatus.broken.collectAsStateWithLifecycle()
    TodayScreen(backupBroken = backupBroken, onOpenSettings = onOpenSettings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(backupBroken: Boolean, onOpenSettings: () -> Unit) {
    Column {
        TopAppBar(
            title = { Text(stringResource(R.string.nav_today)) },
            actions = {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = stringResource(R.string.cd_open_settings))
                }
            },
        )
        if (backupBroken) BackupBanner(onFix = onOpenSettings)
        EmptyState(
            title = stringResource(R.string.today_empty_title),
            body = stringResource(R.string.today_empty_body),
        )
    }
}
