package app.kalil.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.BarAction
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.GroupMeta
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.MealSlot
import app.kalil.ui.changes.BarUi
import app.kalil.ui.changes.ChangeBar
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 011 T605 (design-system §P): the change bar — light/dark × en/he × 100/200 %, after a delete and after its Undo. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ChangeBarScreenshotTest {
    private val group = GroupMeta("g", 0, "2026-12-04", "2026-12-04", Area.FOOD, Kind.DELETE, Source.APP)
    private val deleted = ChangeSummary(
        area = Area.FOOD,
        kind = Kind.DELETE,
        names = listOf("Greek yogurt 3% with honey and granola"),
        kcal = 320,
        slot = MealSlot.SNACK,
    )

    @Test
    fun deleted() = captureMatrix("change_bar_deleted") {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            ChangeBar(BarUi(group, deleted, BarAction.Undo, count = 3), onAct = {}, onDismiss = {}, onOpenChanges = {})
        }
    }

    @Test
    fun undone() = captureMatrix("change_bar_undone", MATRIX.filter { it.fontScale == 1f }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            ChangeBar(
                BarUi(
                    group.copy(kind = Kind.REVERT),
                    deleted.copy(kind = Kind.REVERT, revertsKind = Kind.DELETE),
                    BarAction.Redo(Kind.DELETE),
                    count = 3,
                ),
                onAct = {},
                onDismiss = {},
                onOpenChanges = {},
            )
        }
    }

    /**
     * P5-07 (BUG-084): the bar as the app docks it — above the tab bar, under Food's list and its FAB (KalilApp's
     * bottomBar Column: ChangeBarHost, then the ShortNavigationBar).
     */
    @Test
    fun docked() = captureMatrix("change_bar_docked") {
        androidx.compose.material3.Scaffold(
            bottomBar = {
                androidx.compose.foundation.layout.Column {
                    ChangeBar(BarUi(group, deleted, BarAction.Undo, count = 3), {}, {}, {})
                    androidx.compose.material3.ShortNavigationBar {
                        app.kalil.ui.navigation.TopLevelDestination.entries.forEach { top ->
                            androidx.compose.material3.ShortNavigationBarItem(
                                selected = top == app.kalil.ui.navigation.TopLevelDestination.FOOD,
                                onClick = {},
                                icon = { androidx.compose.material3.Icon(top.icon, contentDescription = null) },
                                label = {
                                    androidx.compose.material3.Text(
                                        androidx.compose.ui.res.stringResource(top.label),
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                app.kalil.ui.food.FoodDayScreen(app.kalil.ui.today.TodaySamples.lunchtime)
            }
        }
    }
}
