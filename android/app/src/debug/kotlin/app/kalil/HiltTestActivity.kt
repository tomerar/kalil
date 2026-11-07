package app.kalil

import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint

/** Debug-only host for Compose tests that need Hilt ViewModels (never in release builds). */
@AndroidEntryPoint
class HiltTestActivity : ComponentActivity()
