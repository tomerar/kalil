package app.kalil.ui.handoff

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.kalil.R

/**
 * 003 FR-E05 (audit §4): every hand-off to a system screen goes through here — explain in-app, open the most
 * specific screen with a fallback chain (never a crash), detect the result on return, and confirm.
 */
@Suppress("TooManyFunctions") // one catalogue of every system screen Kalil opens
object SystemIntents {
    private fun pkg(context: Context) = Uri.parse("package:${context.packageName}")

    /** Kalil's own App info page — every chain ends here (better than a list of all apps, U-O-11). */
    fun appDetails(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(context))

    /** Notifications blocked (after two denials Android stops asking, U-O-08). */
    fun notifications(context: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        appDetails(context),
    )

    /** 010 FR-L32: one notification channel's own page (API 26+), then Kalil's notifications, then App info. */
    fun channel(context: Context, id: String): List<Intent> = listOf(
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, id),
    ) + notifications(context)

    /** The system "allow unrestricted battery?" dialog for Kalil, then App info. */
    @android.annotation.SuppressLint("BatteryLife") // reminders are the core function; documented in FR-024
    fun battery(context: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg(context)),
        appDetails(context),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    )

    /** OnePlus extras (background activity) live on App info; nothing more specific exists. */
    fun onePlus(context: Context): List<Intent> = listOf(appDetails(context))

    /** Android 12+ exact alarms (only when not already allowed). */
    fun exactAlarms(context: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg(context)),
        appDetails(context),
    )

    /** Health Connect's permissions for Kalil (Android 14+), then its app, then Kalil's app info (003 U-O-19). */
    fun healthPermissions(context: Context): List<Intent> = listOf(
        Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS")
            .putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName),
        Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"),
        appDetails(context),
    )

    /** The Play Store page that updates Health Connect (or the web page when there is no store). */
    fun healthUpdate(): List<Intent> = listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PACKAGE")),
    )

    private const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"

    /**
     * GitHub's fine-grained key page, pre-filled with a name, 90-day expiry and contents access (re-audit R-04);
     * GitHub ignores parameters it doesn't know, so the plain page is the worst case.
     */
    fun githubKeyPage(): List<Intent> = listOf(
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse(
                "https://github.com/settings/personal-access-tokens/new" +
                    "?name=Kalil&description=Kalil%20%E2%86%94%20Claude&expires_in=90&contents=write",
            ),
        ),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/personal-access-tokens/new")),
    )

    /**
     * T581 (FR-L02, A-15): the ONE place the newest public Kalil is downloaded — the Latest release page (notes,
     * `kalil.apk`, its SHA-256). Used by every "update Kalil" button (re-audit E-05, E-13, C-05).
     */
    const val UPDATE_URL = "https://github.com/tomerar/kalil/releases/latest"

    /** Where the newest Kalil is downloaded (a backup from a newer Kalil needs it first — re-audit E-05, E-13). */
    fun updateKalil(): List<Intent> = listOf(Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE_URL)))

    /** 010 FR-L11: the owner-run hourly Claude review is an advanced, optional setup — its guide. */
    const val REVIEW_GUIDE_URL = "https://github.com/tomerar/kalil/blob/main/ops/claude-scheduled-task.md"

    fun reviewGuide(): List<Intent> = listOf(Intent(Intent.ACTION_VIEW, Uri.parse(REVIEW_GUIDE_URL)))

    /** Google's free key page for photo recognition (FR-E08). */
    const val AI_KEY_URL = "https://aistudio.google.com/apikey"

    fun aiKeyPage(): List<Intent> = listOf(Intent(Intent.ACTION_VIEW, Uri.parse(AI_KEY_URL)))

    /**
     * Opens the first intent that works; returns its index in [chain], or -1 when nothing could open (the card
     * then keeps its steps on screen — the owner is never left with a dead button).
     */
    fun launch(context: Context, chain: List<Intent>, start: (Intent) -> Unit = { context.startActivity(it) }): Int {
        chain.forEachIndexed { i, intent ->
            // Missing screen (ActivityNotFoundException), OEM SecurityException, anything else: try the next one.
            if (runCatching { start(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return i
        }
        return -1
    }
}

/** Result of a hand-off check. UNKNOWN = the system can't tell us (OnePlus extras): ask "did it work?". */
enum class HandoffStatus { DONE, NOT_YET, UNKNOWN }

/**
 * The hand-off card (audit §4): why → numbered steps quoting the exact on-screen labels → [open] → on return
 * "✓ great, it's set" or "not yet · [try again] [show me how]"; for undetectable settings "did it work?".
 * [check] runs on every resume; [skipText] states the consequence of skipping.
 */
@Composable
fun SystemHandoffCard(
    title: String,
    why: String,
    steps: List<String>,
    openLabel: String,
    check: () -> HandoffStatus,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    skipText: String? = null,
    onSkip: () -> Unit = {},
    onConfirmed: () -> Unit = {},
    /** "Yes, done" on a setting we can't read back — the caller remembers it (review M9). */
    onUserConfirmed: () -> Unit = {},
) {
    var status by rememberSaveable { mutableStateOf(check()) }
    var opened by rememberSaveable { mutableStateOf(false) }
    var showSteps by rememberSaveable { mutableStateOf(true) }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { status = check() }
    }
    LaunchedEffect(status) { if (status == HandoffStatus.DONE) onConfirmed() }
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            if (status == HandoffStatus.DONE || confirmed) {
                ResultRow(ok = true, text = stringResource(R.string.handoff_done))
                return@Column
            }
            Text(why, style = MaterialTheme.typography.bodyMedium)
            if (opened && status == HandoffStatus.NOT_YET) {
                ResultRow(ok = false, text = stringResource(R.string.handoff_not_yet))
            }
            if (showSteps || !opened) {
                steps.forEachIndexed { i, step ->
                    Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (opened && status == HandoffStatus.UNKNOWN) {
                // OnePlus labels can't be read back: ask, and the missed-reminder check covers the rest.
                Text(stringResource(R.string.handoff_did_it_work), style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        confirmed = true
                        onUserConfirmed()
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.handoff_yes))
                    }
                    OutlinedButton(onClick = {
                        showSteps = true
                        onOpen()
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.handoff_show_again)) }
                }
            } else {
                Button(
                    onClick = {
                        opened = true
                        showSteps = false
                        onOpen()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (opened) stringResource(R.string.handoff_try_again) else openLabel) }
                if (opened && status == HandoffStatus.NOT_YET && !showSteps) {
                    TextButton(onClick = { showSteps = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.handoff_show_how))
                    }
                }
            }
            if (skipText != null) {
                TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) { Text(skipText) }
            }
        }
    }
}

@Composable
private fun ResultRow(ok: Boolean, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(
            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}
