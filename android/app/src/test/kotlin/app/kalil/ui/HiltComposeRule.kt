package app.kalil.ui

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.kalil.HiltTestActivity

/** Compose rule hosting content in a Hilt-enabled activity (use with @HiltAndroidTest). */
fun createHiltComposeRule() = createAndroidComposeRule<HiltTestActivity>()
