package app.kalil.ui.claudemeal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.claude.ClaudeApp

/** 003 T353: the three steps (open Claude → photo → Share → קליל → Confirm), whether Claude is here, the skill. */
@Composable
fun ClaudeSteps(modifier: Modifier = Modifier) {
    var skillHelp by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ClaudeInstalledLine()
        listOf(R.string.claude_guide_step1, R.string.claude_guide_step2, R.string.claude_guide_step3).forEach {
            Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            stringResource(R.string.claude_guide_skill),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { skillHelp = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.claude_guide_skill_button))
        }
    }
    if (skillHelp) ClaudeSkillHelpDialog(onDismiss = { skillHelp = false })
}

/** Re-audit C-01: is Claude on this phone? Checked again each time he comes back (e.g. from the Play Store). */
@Composable
fun ClaudeInstalledLine() {
    val context = LocalContext.current
    var installed by remember { mutableStateOf(ClaudeApp.installed(context)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        installed = ClaudeApp.installed(context)
    }
    if (installed) {
        Text(stringResource(R.string.claude_installed), style = MaterialTheme.typography.bodyLarge)
    } else {
        Text(stringResource(R.string.claude_not_installed), style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = { ClaudeApp.open(context) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.claude_install))
        }
    }
}

/** Re-audit C-02: how to check / turn on the skill — in Hebrew, on the phone, no developer page. */
@Composable
fun ClaudeSkillHelpDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.claude_skill_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.claude_skill_step1, R.string.claude_skill_step2, R.string.claude_skill_step3).forEach {
                    Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onDismiss()
                ClaudeApp.open(context)
            }) { Text(stringResource(R.string.claude_open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.claude_meal_close)) } },
    )
}

/** First tap on "צלם ב-Claude": the steps once, then Claude opens (later taps open Claude at once). */
@Composable
fun ClaudeGuideDialog(onGo: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.claude_guide_title)) },
        text = { ClaudeSteps() },
        confirmButton = { Button(onClick = onGo) { Text(stringResource(R.string.claude_guide_go)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Settings › "זיהוי אוכל" (T353): the same steps, Open Claude and Paste from Claude. */
@Composable
fun ClaudeFoodSettingsSection(onPaste: () -> Unit) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.claude_guide_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        ClaudeSteps()
        // C-15: this needs only the Claude app — the GitHub connection under Advanced is a separate, optional thing.
        Text(
            stringResource(R.string.claude_food_no_github),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = { failed = !ClaudeApp.open(context) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.claude_open)) }
        OutlinedButton(onClick = onPaste, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.capture_paste_claude))
        }
        if (failed) Text(stringResource(R.string.claude_guide_open_failed), color = MaterialTheme.colorScheme.error)
    }
}

/**
 * Last onboarding step (D-52, replaces the photo-key step): how food gets into Kalil — explained once, nothing to
 * set up. Opening the guide here also marks it seen, so the first "צלם ב-Claude" opens Claude at once.
 */
@Composable
fun ClaudeFoodStep(
    onDone: () -> Unit,
    viewModel: ClaudeFoodViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(),
) {
    androidx.compose.material3.Surface(
        Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.onb_claude_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.onb_claude_body), style = MaterialTheme.typography.bodyLarge)
            ClaudeSteps()
            Button(
                onClick = {
                    viewModel.guideDone()
                    onDone()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.action_continue)) }
        }
    }
}
