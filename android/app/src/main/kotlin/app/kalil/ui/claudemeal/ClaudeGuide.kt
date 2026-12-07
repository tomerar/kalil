package app.kalil.ui.claudemeal

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.claude.ClaudeApp
import app.kalil.claude.ClaudeInstructions

/** V1-03: puts the instructions on the clipboard; false = they couldn't be copied (a test can make it fail). */
val LocalCopyInstructions = staticCompositionLocalOf<(Context) -> Boolean> { { ClaudeInstructions.copy(it) } }

/**
 * T460b: "Copy instructions & open Claude" — the same action as Snap. KalilApp provides the one with the snackbar
 * hint (or, if the copy failed, a message saying so — V1-03); elsewhere (previews, tests) it copies and opens.
 * P-02: nothing reads a result, so it returns none.
 */
val LocalCopyAndOpenClaude = staticCompositionLocalOf<(Context) -> Unit> {
    { context ->
        ClaudeInstructions.copy(context)
        ClaudeApp.open(context)
    }
}

/**
 * 003 T353 / T460: the three steps (Snap copies the instructions → paste in a new chat with the photo → Share → קליל
 * → Confirm), whether Claude is here, and the one-time setup that makes the paste unnecessary (D-60).
 */
@Composable
fun ClaudeSteps(modifier: Modifier = Modifier) {
    var setup by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ClaudeInstalledLine()
        listOf(R.string.claude_guide_step1, R.string.claude_guide_step2, R.string.claude_guide_step3).forEach {
            Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
        }
        TextButton(onClick = { setup = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.claude_setup_title))
        }
    }
    if (setup) ClaudeProjectSetupDialog(onDismiss = { setup = false })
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

/** T460c: the one-time Claude Project setup, full screen; the flag lives on this phone only (Goldfish #11). */
@Composable
fun ClaudeProjectSetupDialog(onDismiss: () -> Unit, viewModel: ClaudeFoodViewModel = hiltViewModel()) {
    val setUp by viewModel.projectSetUp.collectAsStateWithLifecycle()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ClaudeProjectSetup(
            setUp = setUp == true,
            onSetUp = {
                viewModel.setProjectSetUp(it)
                if (it) onDismiss()
            },
            onClose = onDismiss,
        )
    }
}

/**
 * T460c/T460e: 1. a Project named Kalil 2. paste the instructions into its instructions 3. start meals there — easier
 * on a computer (Goldfish #5: not yet checked in the Claude Android app). "I set up the Project" turns Snap into
 * open-only; the way back is here too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaudeProjectSetup(setUp: Boolean, onSetUp: (Boolean) -> Unit, onClose: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.claude_setup_title),
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.claude_meal_close))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.claude_setup_body), style = MaterialTheme.typography.bodyLarge)
            listOf(R.string.claude_setup_step1, R.string.claude_setup_step2, R.string.claude_setup_step3).forEach {
                Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                stringResource(R.string.claude_setup_computer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CopyInstructionsButton(Modifier.fillMaxWidth())
            if (setUp) {
                Text(stringResource(R.string.claude_setup_on), style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(
                    onClick = { onSetUp(false) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.claude_setup_undo)) }
            } else {
                Button(
                    onClick = { onSetUp(true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.claude_setup_done)) }
            }
            Text(
                stringResource(R.string.claude_setup_skills),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * T460c/T460d: [Copy instructions] — copies only; "Instructions copied." is then said in words (a polite live region
 * for TalkBack), never a toast (Android 13+ shows its own copy notice, Goldfish #12).
 */
@Composable
fun CopyInstructionsButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var copied by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(
            onClick = { copied = ClaudeInstructions.copy(context) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.claude_copy)) }
        if (copied) {
            Text(
                stringResource(R.string.claude_copied),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** First tap on "צלם ב-Claude": the steps once; its one button copies the instructions and opens Claude (T460b). */
@Composable
fun ClaudeGuideDialog(onGo: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.claude_guide_title)) },
        text = { ClaudeSteps() },
        confirmButton = { Button(onClick = onGo) { Text(stringResource(R.string.claude_copy_open)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Settings › "זיהוי אוכל" (T353, T460b): the same steps, Copy instructions & open Claude, Paste from Claude. */
@Composable
fun ClaudeFoodSettingsSection(onPaste: () -> Unit) {
    val context = LocalContext.current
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
        val copyAndOpen = LocalCopyAndOpenClaude.current
        Button(
            onClick = { copyAndOpen(context) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.claude_copy_open)) }
        OutlinedButton(onClick = onPaste, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.capture_paste_claude))
        }
        // V1-03 / V2-05: a failed copy is said once, by KalilApp's snackbar (shown before Claude opens).
        HandoffSettings() // 005 T472 (A-17, D-64): the experiment, off by default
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
    ClaudeFoodStepContent(onGuideDone = viewModel::guideDone, onDone = onDone)
}

/** The step's body, stateless (013 T645: its NICE_JOB placement is walked by the SC-B3 test and a golden). */
@Composable
fun ClaudeFoodStepContent(onGuideDone: () -> Unit, onDone: () -> Unit) {
    androidx.compose.material3.Surface(
        Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 013 FR-B05, A-4: the last onboarding step — NICE_JOB fills the empty top (the step had no picture).
            app.kalil.ui.components.KalilBubble(
                app.kalil.ui.components.BubbleKind.NICE_JOB,
                app.kalil.ui.components.BubbleSize.LARGE,
                Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally),
            )
            Text(
                stringResource(R.string.onb_claude_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.onb_claude_body), style = MaterialTheme.typography.bodyLarge)
            ClaudeSteps()
            val context = LocalContext.current
            val copyAndOpen = LocalCopyAndOpenClaude.current
            OutlinedButton(
                onClick = {
                    onGuideDone()
                    copyAndOpen(context)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.claude_copy_open)) }
            Button(
                onClick = {
                    onGuideDone()
                    onDone()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.action_continue)) }
        }
    }
}
