package app.kalil.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.components.KalilScaffold
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import app.kalil.ui.today.WalkState
import app.kalil.ui.today.WhatMovedCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 011 T613 (FR-H60, ux §11): the one-time „מה זז“ card at the top of home — light/dark × en/he × 100/200 %. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WhatMovedScreenshotTest {
    @Test
    fun whatMoved() = captureMatrix("home_what_moved") {
        TodayScreen(
            TodaySamples.lunchtime,
            {},
            movement = MovementSamples.week,
            whatMoved = { WhatMovedCard(onDone = {}) },
        )
    }

    /** 014 T692 (FR-V51, ux §15): the walk over Today in the frame — step 1 (the Food part) and step 3 (demo bar). */
    @Test
    fun walkFoodPart() = captureMatrix("home_walk_1") { WalkFrame(step = 1) }

    @Test
    fun walkDemoBar() = captureMatrix("home_walk_3", MATRIX.filter { !it.dark }) { WalkFrame(step = 3) }

    @Composable
    private fun WalkFrame(step: Int) {
        val walk = remember { WalkState().apply { start().also { repeat(step - 1) { next() } } } }
        KalilScaffold(selected = TopLevelDestination.TODAY, onSelect = {}, walk = walk) { padding ->
            Box(Modifier.padding(padding)) {
                TodayScreen(TodaySamples.lunchtime, {}, movement = MovementSamples.week)
            }
        }
    }
}
