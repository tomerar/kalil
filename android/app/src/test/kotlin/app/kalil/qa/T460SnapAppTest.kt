package app.kalil.qa

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.MealSlot
import app.kalil.data.KalilDatabase
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/** T460b / F29 (D-60, Goldfish #2): every Snap copies the bundled instructions first, then opens Claude. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T460SnapAppTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var settings: SettingsStore

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val clipboard = ctx.getSystemService(ClipboardManager::class.java)
    private val bundled = ctx.assets.open("kalil-instructions.txt").bufferedReader().use { it.readText() }
    private val opened = mutableListOf<String>()

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            BackupSeed.seed(db)
            db.fastingConfigDao().clear() // real clock: no "break the fast?" question at night
        }
    }

    private fun clip(): String? = clipboard.primaryClip?.getItemAt(0)?.text?.toString()

    /** V1-01: the window's focus as the test sets it (a widget / reminder cold start has none at first). */
    private class TestWindow(focused: Boolean) : androidx.compose.ui.platform.WindowInfo {
        override var isWindowFocused by androidx.compose.runtime.mutableStateOf(focused)
    }

    /** V2-02: Kalil's lifecycle as the test sets it (ON_STOP = he left for another app). */
    private class TestLifecycle : androidx.lifecycle.LifecycleOwner {
        val registry = androidx.lifecycle.LifecycleRegistry.createUnsafe(this).apply {
            currentState = androidx.lifecycle.Lifecycle.State.RESUMED
        }
        override val lifecycle: androidx.lifecycle.Lifecycle get() = registry
    }

    private fun app(
        guideSeen: Boolean = true,
        snap: Pair<Int, MealSlot?> = 0 to null,
        installed: Boolean = true,
        window: TestWindow? = null,
        copies: Boolean = true,
        lifecycle: TestLifecycle? = null,
        snapState: androidx.compose.runtime.MutableState<Pair<Int, MealSlot?>>? = null,
    ) {
        if (guideSeen) runBlocking { settings.setClaudeGuideSeen() }
        compose.setContent {
            val real = androidx.compose.ui.platform.LocalWindowInfo.current
            val realOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.lifecycle.compose.LocalLifecycleOwner provides (lifecycle ?: realOwner),
                app.kalil.claude.LocalOpenClaude provides {
                    opened += "claude"
                    installed
                },
                androidx.compose.ui.platform.LocalWindowInfo provides (window ?: real),
                app.kalil.ui.claudemeal.LocalCopyInstructions provides { c ->
                    copies && app.kalil.claude.ClaudeInstructions.copy(c)
                },
            ) { KalilTheme { KalilApp(startInOnboarding = false, snapRequest = snapState?.value ?: snap) } }
        }
    }

    /** True if [text] shows up within [ms]. */
    private fun showsUp(text: String, ms: Long = 3_000): Boolean = runCatching {
        compose.waitUntil(ms) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }.isSuccess

    private fun eventually(check: () -> Boolean) = compose.eventually(check = check)

    /** The paste hint shows for 1.5 s before Claude opens (virtual time in tests). */
    private fun afterHint() {
        eventually { clip() == bundled } // copied first (after the clipboard question, read off the main thread)
        eventually {
            compose.mainClock.advanceTimeBy(500) // then the hint shows for 1.5 s (virtual time)
            opened.isNotEmpty()
        }
    }

    @Test
    fun `T460b Snap copies the instructions even after the guide was seen`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("other", "something else"))
        app()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Paste from Claude"), 10_000)
        compose.waitForIdle()
        compose.onAllNodesWithText("Snap in Claude").onLast().performTouchInput { click() } // the one tap
        afterHint()
        eventually { opened.size == 1 }
        assertThat(clip()).isEqualTo(bundled)
        compose.onNodeWithText("Paste at the start of a new chat, attach the photo, send").assertExists()
    }

    @Test
    fun `T460b F29_G1 tap budget - long-press Log something copies and opens Claude in one gesture`() {
        app()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
        compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() } // 1 action
        afterHint()
        eventually { opened.size == 1 }
        assertThat(clip()).isEqualTo(bundled)
    }

    @Test
    fun `T460b F29_G2 the meal reminder action and the widget (snap request) copy, then open Claude`() {
        app(snap = 1 to MealSlot.LUNCH)
        afterHint()
        eventually { opened.size == 1 }
        assertThat(clip()).isEqualTo(bundled)
    }

    private fun longPressSnap() {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
        compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() }
    }

    @Test
    fun `T460c F29_G4 Project set up - Snap only opens Claude, clipboard untouched, no hint`() {
        runBlocking { settings.setClaudeProjectSetUp(true) }
        clipboard.setPrimaryClip(ClipData.newPlainText("other", "something else"))
        app()
        longPressSnap()
        eventually { opened.size == 1 } // at once: no hint to wait for
        assertThat(clip()).isEqualTo("something else")
        compose.onNodeWithText("Paste at the start of a new chat, attach the photo, send").assertDoesNotExist()
    }

    private val apples = "4 תפוחים — כ-380 קק״ל.\n```kalil\n{\"kalil\":\"meal\",\"v\":1,\"items\":[" +
        "{\"name\":\"תפוח\",\"kcal\":380,\"proteinG\":2,\"carbsG\":100,\"fatG\":1,\"confidence\":0.85}]," +
        "\"notes\":\"T460 apples\"}\n```"

    @Test
    fun `T460b F29_M1 a Claude meal not yet imported on the clipboard - Snap offers to add it first`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("Claude", apples))
        app()
        longPressSnap()
        compose.waitUntilAtLeastOneExists(hasText("Not now — open Claude"), 10_000)
        assertThat(opened).isEmpty()
        assertThat(clip()).isEqualTo(apples) // nothing copied over it
        compose.onNode(hasText("Add") and hasAnyAncestor(isDialog())).performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasText("Meal from Claude"), 10_000)
        assertThat(clip()).isEqualTo(apples)
        assertThat(opened).isEmpty()
    }

    @Test
    fun `T460b F29_M1 Not now - copies the instructions and opens Claude`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("Claude", apples))
        app()
        longPressSnap()
        compose.waitUntilAtLeastOneExists(hasText("Not now — open Claude"), 10_000)
        compose.onNodeWithText("Not now — open Claude").performTouchInput { click() }
        afterHint()
        eventually { opened.size == 1 }
        assertThat(clip()).isEqualTo(bundled)
    }

    @Test
    fun `T460b F29_M2 a meal he declined is not asked about - Snap copies at once`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("Claude", apples))
        val fp = (app.kalil.core.claude.ClaudeMealParser.parse(apples) as app.kalil.core.claude.ClaudeMealParse.Meal)
            .fingerprint
        runBlocking { settings.dismissClaudeMeal(fp, System.currentTimeMillis()) }
        app()
        longPressSnap()
        afterHint()
        eventually { opened.size == 1 }
        assertThat(clip()).isEqualTo(bundled)
        compose.onNodeWithText("Not now — open Claude").assertDoesNotExist()
    }

    @Test
    fun `T460b F29_U1 first Snap ever - the guide's one button copies, opens Claude and marks it seen`() {
        app(guideSeen = false)
        longPressSnap()
        compose.waitUntilAtLeastOneExists(hasText("Copy instructions & open Claude"), 10_000)
        compose.onNodeWithText("How to check the skill").assertDoesNotExist()
        compose.onNodeWithText("One-time setup (recommended)").assertExists()
        assertThat(opened).isEmpty()
        compose.onNodeWithText("Copy instructions & open Claude").performTouchInput { click() }
        afterHint()
        eventually { opened.size == 1 && runBlocking { settings.claudeGuideSeen.first() } }
        assertThat(clip()).isEqualTo(bundled)
    }

    @Test
    fun `T460b F29_B3 Claude not installed and no store - copied anyway, the existing message, no crash`() {
        app(installed = false)
        longPressSnap()
        afterHint()
        eventually { opened.size == 1 }
        assertThat(clip()).isEqualTo(bundled)
        compose.waitUntilAtLeastOneExists(hasText("Couldn’t open Claude", substring = true), 10_000)
    }

    @Test
    fun `T460c F29_U3 Settings - Copy instructions and open Claude, the one-time setup sets the device flag`() {
        compose.setContent {
            KalilTheme { app.kalil.ui.claudemeal.ClaudeFoodSettingsSection(onPaste = {}) }
        }
        compose.onNodeWithText("Copy instructions & open Claude").assertExists()
        compose.onNodeWithText("skill", substring = true).assertDoesNotExist() // no skill check on the phone
        compose.onNodeWithText("One-time setup (recommended)").performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasText("I set up the Project"), 10_000)
        compose.onNodeWithText("Already use Claude skills on a computer?", substring = true).assertExists()
        compose.onNodeWithText("I set up the Project").performScrollTo().performTouchInput { click() }
        eventually { runBlocking { settings.claudeProjectSetUp.first() } }
        // Goldfish #11: never in Kalil's backup file (Android Auto Backup may still carry the DataStore, V1-09).
        val portable = app.kalil.data.settings.PortableSettings::class.java.declaredFields.map { it.name.lowercase() }
        assertThat(portable.filter { "project" in it }).isEmpty()
    }

    @Test
    fun `T460c F29_R2 the way back - Copy the instructions on every Snap again`() {
        runBlocking { settings.setClaudeProjectSetUp(true) }
        compose.setContent { KalilTheme { app.kalil.ui.claudemeal.ClaudeFoodSettingsSection(onPaste = {}) } }
        compose.onNodeWithText("One-time setup (recommended)").performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasText("Copy the instructions on every Snap again"), 10_000)
        compose.onNodeWithText("Copy the instructions on every Snap again").performScrollTo()
            .performTouchInput { click() }
        eventually { !runBlocking { settings.claudeProjectSetUp.first() } }
    }

    @Test
    fun `T460b F29_U3 onboarding - Copy instructions and open Claude copies and marks the guide seen`() {
        compose.setContent { KalilTheme { app.kalil.ui.claudemeal.ClaudeFoodStep(onDone = {}) } }
        compose.onNodeWithText("Copy instructions & open Claude").performScrollTo().performTouchInput { click() }
        eventually { clip() == bundled && runBlocking { settings.claudeGuideSeen.first() } }
    }

    @Test
    fun `V1-01 a cold-start Snap waits for window focus before reading the clipboard`() {
        // Widget / meal reminder: Kalil starts without focus, and Android hides the clipboard until it has it — read
        // then, the meal looked absent and the instructions were copied over it without asking.
        clipboard.setPrimaryClip(ClipData.newPlainText("Claude", apples))
        val window = TestWindow(focused = false)
        app(snap = 1 to MealSlot.LUNCH, window = window)
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(2_000) // nothing decided before focus (V2-02: within the 3 s wait)
        compose.onNodeWithText("Not now — open Claude").assertDoesNotExist()
        compose.onNodeWithText("Copied a meal from Claude", substring = true).assertDoesNotExist()
        assertThat(opened).isEmpty()
        assertThat(clip()).isEqualTo(apples)
        compose.mainClock.autoAdvance = true
        window.isWindowFocused = true
        // R3-03: the question itself (both Snap dialogs share the "Not now" label), then asked as from Today.
        compose.waitUntilAtLeastOneExists(asksImportFirst, 10_000)
        compose.onNode(hasText(unsure, substring = true)).assertDoesNotExist()
        assertThat(clip()).isEqualTo(apples)
        assertThat(opened).isEmpty()
    }

    @Test
    fun `V1-03 a copy that fails says so - no paste hint, Claude still opens`() {
        app(copies = false)
        longPressSnap()
        compose.waitUntilAtLeastOneExists(hasText("Couldn’t copy the instructions", substring = true), 10_000)
        compose.onNodeWithText("Paste at the start of a new chat, attach the photo, send").assertDoesNotExist()
        eventually {
            compose.mainClock.advanceTimeBy(500)
            opened.size == 1
        }
        compose.onNodeWithText("Paste at the start of a new chat, attach the photo, send").assertDoesNotExist()
    }

    @Test
    fun `V1-12 with the Project set up Snap never asks about a meal on the clipboard - it only opens Claude`() {
        runBlocking { settings.setClaudeProjectSetUp(true) }
        clipboard.setPrimaryClip(ClipData.newPlainText("Claude", apples))
        app()
        longPressSnap()
        eventually { opened.size == 1 } // nothing is copied, so there is nothing to ask
        compose.onNodeWithText("Not now — open Claude").assertDoesNotExist()
        assertThat(clip()).isEqualTo(apples)
    }

    @Test
    fun `V1-12 a second Snap while the first is on its way opens Claude once`() {
        app()
        longPressSnap()
        longPressSnap() // an impatient second press while the paste hint shows
        afterHint()
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        assertThat(opened).hasSize(1)
    }

    private val unsure = "Copied a meal from Claude and haven’t added it yet?"

    @Test
    fun `V2-02 a Snap that never gets focus stops waiting after 3 s and asks - nothing is copied later`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("Claude", apples))
        val window = TestWindow(focused = false)
        app(snap = 1 to MealSlot.LUNCH, window = window)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(3_500) // no focus at all: Kalil can't tell what is on the clipboard
        compose.waitUntilAtLeastOneExists(hasText(unsure, substring = true), 5_000) // so it asks
        assertThat(opened).isEmpty()
        assertThat(clip()).isEqualTo(apples)
        window.isWindowFocused = true // focus much later never fires the old Snap
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertThat(opened).isEmpty()
        assertThat(clip()).isEqualTo(apples)
        compose.onNode(hasText("Add") and hasAnyAncestor(isDialog())).performTouchInput { click() } // he says yes
        compose.waitUntilAtLeastOneExists(hasText("Meal from Claude"), 10_000)
        assertThat(clip()).isEqualTo(apples)
        assertThat(opened).isEmpty()
    }

    @Test
    fun `V2-02 R3-04 leaving Kalil while a Snap waits for focus cancels it - back later, nothing fires`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("Claude", apples))
        val window = TestWindow(focused = false)
        val life = TestLifecycle()
        // 1.8.1 gate: a waitUntil auto-advances the virtual clock while it polls; under full-suite load that ran past
        // the 3 s focus wait before ON_STOP. Frame by frame, Today is up well inside the wait.
        compose.mainClock.autoAdvance = false
        app(snap = 1 to MealSlot.LUNCH, window = window, lifecycle = life)
        // R3-04: Today is up and the Snap is waiting for focus — nothing decided yet (within the 3 s wait).
        var frames = 0
        while (compose.onAllNodes(hasContentDescription("Log something")).fetchSemanticsNodes().isEmpty()) {
            check(++frames < 60) { "Today did not appear within 60 frames" }
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertThat(snapDialogs()).isEqualTo(0)
        assertThat(opened).isEmpty()
        compose.runOnIdle { life.registry.currentState = androidx.lifecycle.Lifecycle.State.CREATED } // ON_STOP
        compose.waitForIdle()
        compose.runOnIdle { life.registry.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
        window.isWindowFocused = true
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertThat(snapDialogs()).isEqualTo(0) // R3-03/04: neither question, counted at idle (no real-time wait)
        assertThat(opened).isEmpty()
        assertThat(clip()).isEqualTo(apples)
    }

    /** R3-03: the Snap questions by their text (both dialogs share the "Not now" label). */
    private val asksImportFirst
        get() = hasText("You copied a meal from Claude — add it?") and hasAnyAncestor(isDialog())

    private fun snapDialogs(): Int = compose.onAllNodes(asksImportFirst).fetchSemanticsNodes().size +
        compose.onAllNodesWithText(unsure, substring = true).fetchSemanticsNodes().size

    @Test
    fun `R3-01 a Snap that timed out never fires later - a non-meal clip stays, Claude is not opened`() {
        // A meal clip can't show this (a late Snap would ask, not copy): with plain text a late Snap copies + opens.
        clipboard.setPrimaryClip(ClipData.newPlainText("other", "something else"))
        val window = TestWindow(focused = false)
        app(snap = 1 to MealSlot.LUNCH, window = window)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(3_500)
        compose.waitUntilAtLeastOneExists(hasText(unsure, substring = true), 5_000)
        window.isWindowFocused = true // focus much later
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertThat(clip()).isEqualTo("something else")
        assertThat(opened).isEmpty()
    }

    @Test
    fun `R3-05 a second Snap while a Snap question is up is ignored - never two dialogs`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("Claude", apples))
        val window = TestWindow(focused = false)
        val snap = androidx.compose.runtime.mutableStateOf<Pair<Int, MealSlot?>>(1 to MealSlot.LUNCH)
        app(window = window, snapState = snap)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(3_500)
        compose.waitUntilAtLeastOneExists(hasText(unsure, substring = true), 5_000) // the first Snap asks
        window.isWindowFocused = true
        snap.value = 2 to MealSlot.DINNER // the widget again while the question is up
        compose.mainClock.advanceTimeBy(3_500)
        compose.waitForIdle()
        compose.onNodeWithText(unsure, substring = true).assertExists()
        assertThat(compose.onAllNodes(asksImportFirst).fetchSemanticsNodes()).isEmpty()
        assertThat(opened).isEmpty()
        assertThat(clip()).isEqualTo(apples)
    }

    @Test
    fun `R3-06 leaving Kalil while the paste hint shows - Claude never opens from the background`() {
        val life = TestLifecycle()
        app(lifecycle = life)
        longPressSnap()
        eventually { clip() == bundled } // copied; the hint shows for 1.5 s before Claude opens
        assertThat(opened).isEmpty()
        compose.runOnIdle { life.registry.currentState = androidx.lifecycle.Lifecycle.State.CREATED } // ON_STOP
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        assertThat(opened).isEmpty()
        compose.runOnIdle { life.registry.currentState = androidx.lifecycle.Lifecycle.State.RESUMED } // back
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        assertThat(opened).isEmpty()
        assertThat(clip()).isEqualTo(bundled) // the instructions stay for his next Snap
    }

    @Test
    fun `R3-08 Add in the unsure question never reads a clip marked sensitive`() {
        val sensitive = ClipData.newPlainText("Claude", apples).apply {
            description.extras = android.os.PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
        }
        clipboard.setPrimaryClip(sensitive)
        val window = TestWindow(focused = false)
        app(snap = 1 to MealSlot.LUNCH, window = window)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(3_500)
        compose.waitUntilAtLeastOneExists(hasText(unsure, substring = true), 5_000)
        window.isWindowFocused = true
        compose.onNode(hasText("Add") and hasAnyAncestor(isDialog())).performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasText("Nothing to import"), 10_000) // as the banner: never read
        compose.onNodeWithText("תפוח", substring = true).assertDoesNotExist()
        assertThat(opened).isEmpty()
    }

    @Test
    fun `F29_I1 back in Kalil after a Snap without pasting - no banner, no second hint, the instructions stay`() {
        val window = TestWindow(focused = true)
        app(window = window)
        longPressSnap()
        afterHint()
        eventually { opened.size == 1 }
        window.isWindowFocused = false // Claude in front
        compose.mainClock.advanceTimeBy(6_000) // the hint is gone by the time he is back
        compose.waitForIdle()
        window.isWindowFocused = true // back without pasting
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertThat(showsUp("You copied a meal from Claude", 1_000)).isFalse()
        compose.onNodeWithText("Paste at the start of a new chat, attach the photo, send").assertDoesNotExist()
        assertThat(clip()).isEqualTo(bundled)
        assertThat(opened).hasSize(1)
    }

    @Test
    fun `V2-05 Settings - a failed copy is said once, and before Claude opens over it`() {
        app(copies = false)
        compose.waitUntilAtLeastOneExists(hasContentDescription("Settings and life mode"), 10_000)
        compose.onNodeWithContentDescription("Settings and life mode").performTouchInput { click() }
        compose.onNodeWithText("Settings").performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasText("Food recognition"), 10_000)
        compose.onNodeWithText("Food recognition").performScrollTo().performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasText("Copy instructions & open Claude"), 10_000)
        compose.onNodeWithText("Copy instructions & open Claude").performScrollTo().performTouchInput { click() }
        compose.waitUntilAtLeastOneExists(hasText("Couldn’t copy the instructions", substring = true), 10_000)
        assertThat(opened).isEmpty() // he can read it before Claude covers Kalil
        val said = compose.onAllNodesWithText("Couldn’t copy the instructions", substring = true)
        assertThat(said.fetchSemanticsNodes()).hasSize(1)
        eventually {
            compose.mainClock.advanceTimeBy(500)
            opened.size == 1
        }
    }
}
