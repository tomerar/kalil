package app.kalil.ui

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 011 T604 (FR-H51, A-27): no gesture and no one-tap icon deletes data. `ui/` has no `SwipeToDismissBox`, and an
 * `IconButton` whose click deletes or removes something lives only inside an editor (its own draft's rows) or a
 * settings list — never on a data row.
 */
class NoSwipeDeleteTest {
    private val root = File("src/main/kotlin/app/kalil/ui")
    private val sources = root.walkTopDown().filter {
        it.extension == "kt"
    }.associateBy { it.relativeTo(root).invariantSeparatorsPath }

    private val swipe =
        Regex("""\bSwipeToDismissBox\b|rememberSwipeToDismissBoxState|\.swipeable\(|anchoredDraggable""")
    private val oneTapDelete = Regex("""IconButton\(\s*onClick\s*=\s*[^)]*(?i:delete|remove)""")

    /** Editors removing a row of their own unsaved draft, and a settings list (not journaled data). */
    private val editors = setOf(
        "components/ItemEditor.kt",
        "library/MyFoodEditScreen.kt",
        "add/ReviewProposalScreen.kt",
        "settings/MovementSettings.kt",
        // 011 ux §13.4: the add flow's tray lists only what this flow just added; ✕ is journaled, Undo on line 2
        "add/MealTray.kt",
    )

    @Test
    fun `F60_E4 FR-H51 no swipe-to-dismiss anywhere in ui`() {
        val found = sources.filterValues { swipe.containsMatchIn(it.readText()) }.keys
        assertWithMessage("delete from the editor or the menu, never by a gesture (FR-H50)").that(found).isEmpty()
    }

    @Test
    fun `A-27 no one-tap trash icon on a data row`() {
        val found = sources.filterKeys { it !in editors }.filterValues { oneTapDelete.containsMatchIn(it.readText()) }
        assertWithMessage("open the row's editor; its „מחק“ deletes (A-27)").that(found.keys).isEmpty()
    }

    @Test
    fun `the rules catch a swipe box and a trash icon`() {
        assertWithMessage("swipe").that(swipe.containsMatchIn("SwipeToDismissBox(state = s)")).isTrue()
        assertWithMessage("trash").that(oneTapDelete.containsMatchIn("IconButton(onClick = onDelete) {")).isTrue()
        assertWithMessage("trash lambda").that(oneTapDelete.containsMatchIn("IconButton(onClick = { vm.remove(id) })"))
            .isTrue()
        assertWithMessage("other icons").that(oneTapDelete.containsMatchIn("IconButton(onClick = onBack)")).isFalse()
    }
}
