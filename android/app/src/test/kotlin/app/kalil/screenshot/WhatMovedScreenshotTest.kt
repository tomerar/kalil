package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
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
}
