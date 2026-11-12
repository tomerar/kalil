package app.kalil.screenshot

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.claude.LoopRecord
import app.kalil.core.claude.LoopRoute
import app.kalil.ui.settings.DiagnosticsBlock
import app.kalil.ui.settings.DiagnosticsUiState
import app.kalil.ui.settings.RouteStats
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 005 T473 (A-1): Settings › About › Diagnostics — he/en, light/dark, 100/200 %, and the empty state. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DiagnosticsScreenshotTest {
    private val full = DiagnosticsUiState(
        routes = mapOf(
            LoopRoute.HANDOFF to RouteStats(
                92_000,
                listOf(LoopRecord(3, 95_000, LoopRoute.HANDOFF, 5), LoopRecord(2, 88_000, LoopRoute.HANDOFF, 5)),
            ),
            LoopRoute.CLIPBOARD to RouteStats(150_000, listOf(LoopRecord(1, 150_000, LoopRoute.CLIPBOARD, 3))),
        ),
        cravings = 2,
        handoffWorked = true,
    )

    @Test
    fun diagnostics() = captureMatrix("diagnostics") { DiagnosticsBlock(full, onShare = {}, Modifier.padding(16.dp)) }

    @Test
    fun diagnosticsEmpty() = captureMatrix("diagnostics_empty", MATRIX.filter { it.fontScale == 1f && !it.dark }) {
        DiagnosticsBlock(DiagnosticsUiState(), onShare = {}, Modifier.padding(16.dp))
    }
}
