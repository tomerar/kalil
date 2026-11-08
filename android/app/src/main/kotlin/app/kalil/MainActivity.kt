package app.kalil

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.KalilApp
import app.kalil.ui.theme.KalilTheme
import app.kalil.work.SyncScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Single activity. Extends [AppCompatActivity] so per-app language switching
 * (AppCompatDelegate.setApplicationLocales) works on every API level (design-system §11).
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var syncScheduler: SyncScheduler

    /**
     * Android Auto Backup can restore the settings (onboarding done + folder URI) but never the
     * folder permission. Then the newer folder backup must still be offered: route to restore-first
     * onboarding (Merge is the default with local data) instead of Today (review US2 #6).
     */
    private suspend fun folderAccessOk(): Boolean {
        val uri = settings.current().backupFolderUri ?: return true
        val granted = contentResolver.persistedUriPermissions.any { it.uri.toString() == uri && it.isWritePermission }
        if (!granted) settings.setBackupFolder(null)
        return granted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            KalilTheme {
                // Local DataStore read (no network) — decides restore-first onboarding vs Today.
                val onboardingDone by produceState<Boolean?>(null) {
                    value =
                        settings.current().onboardingDone &&
                        folderAccessOk()
                }
                when (val done = onboardingDone) {
                    null -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    else -> KalilApp(startInOnboarding = !done)
                }
            }
        }
    }

    private val notificationPermission =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}

    override fun onStart() {
        super.onStart()
        syncScheduler.pullNow() // fresh Claude messages on app open (no-op until sync is set up)
        lifecycleScope.launch { askForNotificationsOnce() }
    }

    /** Notifications are the core motivation tool: ask once, after onboarding (Android 13+). */
    private suspend fun askForNotificationsOnce() {
        val s = settings.current()
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
            !s.onboardingDone ||
            s.notificationsAsked
        ) {
            return
        }
        settings.setNotificationsAsked()
        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
}
