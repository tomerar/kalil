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
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.KalilApp
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single activity. Extends [AppCompatActivity] so per-app language switching
 * (AppCompatDelegate.setApplicationLocales) works on every API level (design-system §11).
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var settings: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            KalilTheme {
                // Local DataStore read (no network) — decides restore-first onboarding vs Today.
                val onboardingDone by produceState<Boolean?>(null) { value = settings.current().onboardingDone }
                when (val done = onboardingDone) {
                    null -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    else -> KalilApp(startInOnboarding = !done)
                }
            }
        }
    }
}
