package app.kalil

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import app.kalil.ui.KalilApp
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single activity. Extends [AppCompatActivity] so per-app language switching
 * (AppCompatDelegate.setApplicationLocales) works on every API level (design-system §11).
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            KalilTheme {
                KalilApp()
            }
        }
    }
}
