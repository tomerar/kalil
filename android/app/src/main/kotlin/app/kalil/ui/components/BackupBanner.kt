package app.kalil.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.KalilTheme

/**
 * Non-blocking banner on Today when the folder backup layer is broken (ux-flows §12, T033).
 * Error styling is allowed here: it is a real error, not eating more (design-system §3.1).
 */
@Composable
fun BackupBanner(onFix: () -> Unit, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CloudOff, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                stringResource(R.string.backup_banner),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp).weight(1f),
            )
            TextButton(onClick = onFix) { Text(stringResource(R.string.backup_fix)) }
        }
    }
}

@KalilPreviews
@Composable
private fun BackupBannerPreview() = KalilTheme { BackupBanner({}) }

/** A calm, non-error notice on Today with one action (e.g. "add your keys again" after a restore). */
@Composable
fun NoticeBanner(text: String, action: String, modifier: Modifier = Modifier, onAction: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp).weight(1f),
            )
            if (action.isNotEmpty()) TextButton(onClick = onAction) { Text(action) }
        }
    }
}
