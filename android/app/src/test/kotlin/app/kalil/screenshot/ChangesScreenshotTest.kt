package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.GroupMeta
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.Kind
import app.kalil.core.journal.RowAction
import app.kalil.core.journal.RowKey
import app.kalil.core.journal.SheetRow
import app.kalil.core.journal.Source
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.WriteClock
import app.kalil.ui.changes.ChangeRowUi
import app.kalil.ui.changes.ChangesContent
import app.kalil.ui.changes.ChangesUi
import app.kalil.ui.changes.ChangesViewModel
import app.kalil.ui.deleted.DeletedKind
import app.kalil.ui.deleted.DeletedRow
import app.kalil.ui.deleted.RecentlyDeletedScreen
import app.kalil.ui.deleted.RecentlyDeletedUiState
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone

/**
 * P5-07 (BUG-084): the „שינויים“ sheet and „נמחקו לאחרונה“ had no goldens — light/dark × en/he × 100/200 %. Fixed
 * rows (an add from Claude, an edit with „(was …)“, a delete, an undone change, one changed since); the clock is UTC
 * so the times are the same on every machine.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ChangesScreenshotTest {
    private val zone = TimeZone.getDefault()
    private val t = TestDb()

    @Before fun utc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    /** QA-23: every view model this test builds, stopped before the database closes (TestDbCloseTest). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @After fun close() {
        TimeZone.setDefault(zone)
        app.kalil.ui.today.stopViewModels(made)
        t.close()
    }

    private val day = "2026-11-07"
    private val at = 1_762_502_400_000L // 2026-11-07 08:00 UTC

    private fun row(id: String, minutes: Int, kind: Kind, source: Source = Source.APP) =
        GroupMeta(id, at + minutes * 60_000L, day, day, Area.FOOD, kind, source)

    private val rows = listOf(
        ChangeRowUi(
            SheetRow(row("a", 0, Kind.ADD, Source.CLAUDE), RowAction.Remove, null),
            ChangeSummary(
                area = Area.FOOD,
                kind = Kind.ADD,
                names = listOf("Shakshuka + 2 slices bread"),
                kcal = 520,
                slot = MealSlot.BREAKFAST,
            ),
        ),
        ChangeRowUi(
            SheetRow(row("e", 95, Kind.EDIT), RowAction.RestoreValue, null),
            ChangeSummary(area = Area.FOOD, kind = Kind.EDIT, names = listOf("Rice"), kcal = 260, kcalBefore = 180),
        ),
        ChangeRowUi(
            SheetRow(row("d", 140, Kind.DELETE), RowAction.Restore, null),
            ChangeSummary(
                area = Area.FOOD,
                kind = Kind.DELETE,
                names = listOf("Greek yogurt 3% with honey and granola"),
                kcal = 320,
                slot = MealSlot.SNACK,
            ),
        ),
        ChangeRowUi(
            SheetRow(row("u", 200, Kind.ADD), RowAction.Redo(Kind.ADD), at + 205 * 60_000L),
            ChangeSummary(area = Area.FOOD, kind = Kind.ADD, names = listOf("Toast"), kcal = 160),
        ),
        ChangeRowUi(
            SheetRow(row("c", 230, Kind.ADD), RowAction.Remove, null),
            ChangeSummary(area = Area.FOOD, kind = Kind.ADD, names = listOf("Bagel"), kcal = 250),
            changedSince = listOf(RowKey(JournalTables.FOOD_ENTRY, "bagel")),
        ),
    )

    @Test
    fun changesSheet() {
        val stamps = WriteClock.forDatabase(t.dayClock, t.db)
        val vm = ChangesViewModel(ChangeJournalRepository(t.db, ChangeWriter(t.db, t.dayClock, stamps)), t.dayClock)
            .also { made += it }
        captureMatrix("changes_sheet") {
            ChangesContent(
                ChangesUi(day, day, rows, listOf(day to 5), deletedOnly = false, area = null, afterRestore = false),
                vm,
                onOpenRecentlyDeleted = {},
                onOpenRow = {},
            )
        }
    }

    /** „רק מחיקות“ on: the filters' third chip („נמחקו לאחרונה“) — the row that did not fit at 200 % Hebrew. */
    @Test
    fun changesSheetDeletedOnly() {
        val stamps = WriteClock.forDatabase(t.dayClock, t.db)
        val vm = ChangesViewModel(ChangeJournalRepository(t.db, ChangeWriter(t.db, t.dayClock, stamps)), t.dayClock)
            .also { made += it }
        captureMatrix("changes_sheet_deleted", MATRIX.filter { !it.dark }) {
            ChangesContent(
                ChangesUi(day, day, rows.filter { it.row.group.kind == Kind.DELETE }, emptyList(), true, null, false),
                vm,
                onOpenRecentlyDeleted = {},
            )
        }
    }

    /** 013 T645 (E8): a day with no changes — SETTINGS above the one calm line, light/dark × en/he at 100 %. */
    @Test
    fun changesSheetEmpty() {
        val stamps = WriteClock.forDatabase(t.dayClock, t.db)
        val vm = ChangesViewModel(ChangeJournalRepository(t.db, ChangeWriter(t.db, t.dayClock, stamps)), t.dayClock)
            .also { made += it }
        captureMatrix("changes_sheet_empty", MATRIX.filter { it.fontScale == 1f }) {
            ChangesContent(
                ChangesUi(day, day, emptyList(), emptyList(), deletedOnly = false, area = null, afterRestore = false),
                vm,
                onOpenRecentlyDeleted = {},
            )
        }
    }

    @Test
    fun recentlyDeleted() = captureMatrix("recently_deleted") {
        RecentlyDeletedScreen(
            RecentlyDeletedUiState(
                loading = false,
                rows = listOf(
                    DeletedRow(
                        DeletedKind.FOOD,
                        "f",
                        day,
                        at,
                        names = listOf("Greek yogurt 3% with honey and granola"),
                        kcal = 320,
                    ),
                    DeletedRow(DeletedKind.WATER, "w", day, at + 60_000L, ml = 250, drink = "coffee_milk"),
                    DeletedRow(DeletedKind.WEIGHT, "k", "2026-11-06", at + 120_000L, kg = 91.4),
                    DeletedRow(
                        DeletedKind.WORKOUT,
                        "o",
                        "2026-11-06",
                        at + 180_000L,
                        workout = app.kalil.core.model.WorkoutType.WALK,
                        minutes = 30,
                    ),
                ),
            ),
            onBack = {},
            onRestore = {},
        )
    }
}
