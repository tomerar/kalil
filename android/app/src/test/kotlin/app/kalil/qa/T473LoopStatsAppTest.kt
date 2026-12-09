package app.kalil.qa

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.claude.ClaudeHandoff
import app.kalil.claude.ClaudeMealInbox
import app.kalil.claude.SnapLoop
import app.kalil.clearFileProviderCache
import app.kalil.core.claude.LoopEventType
import app.kalil.core.claude.LoopRecord
import app.kalil.core.claude.LoopRoute
import app.kalil.core.claude.SnapLoopStats
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.settings.SettingsStore
import app.kalil.food.HandoffPhoto
import app.kalil.ui.KalilApp
import app.kalil.ui.claudemeal.HandoffPhotoSource
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.eventually
import app.kalil.ui.settings.DiagnosticsSection
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.toFoodTab
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import javax.inject.Inject

/** 005 T473 / F33 (D-63, A-1, A-2, A-10): the loop measured on the phone, Diagnostics, the report, cravings. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T473LoopStatsAppTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var local: DeviceLocalStore

    /** BUG-205: Hilt tests hold the settings DataStore in memory; this is what the file would hold. */
    @Inject lateinit var store: app.kalil.di.InMemoryPreferencesDataStore

    @Inject lateinit var loop: SnapLoop

    @Inject lateinit var inbox: ClaudeMealInbox

    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val sent = mutableListOf<Uri>()
    private val opened = mutableListOf<String>()

    @Before fun setUp() {
        hilt.inject()
        clearFileProviderCache()
        runBlocking {
            BackupSeed.seed(db)
            db.fastingConfigDao().clear() // real clock: no "break the fast?" question at night
            settings.setClaudeGuideSeen()
        }
    }

    @After fun tearDown() = clearFileProviderCache()

    private fun events() = runBlocking { loop.events() }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)

    private fun gone(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isEmpty()

    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 10_000)
        compose.onNodeWithText(text).performTouchInput { click() }
    }

    private fun app(request: androidx.compose.runtime.MutableIntState) {
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                app.kalil.claude.LocalOpenClaude provides {
                    opened += "claude"
                    true
                },
                app.kalil.ui.claudemeal.LocalHandoffPhotoSource provides { photos, onPhoto ->
                    val photo = {
                        File(photos.newRawTarget().parentFile, "handoff-t473.jpg").apply { writeBytes(byteArrayOf(1)) }
                    }
                    HandoffPhotoSource(camera = { onPhoto(HandoffPhoto.Ready(photo())) }, gallery = {})
                },
                app.kalil.ui.claudemeal.LocalHandoffSend provides { _, uri, _ ->
                    sent += uri
                    ClaudeHandoff.Outcome.CLAUDE
                },
            ) { KalilTheme { KalilApp(startInOnboarding = false, claudeMealRequest = request.intValue) } }
        }
        compose.toFoodTab()
    }

    private fun snap() = compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() }

    /**
     * B41: the app reads the handoff flag on Dispatchers.IO (`ClaudeFoodViewModel.handoffEnabled`); waitForIdle does
     * not wait for that read. A Snap before the app has the flag goes down the other route (or, while it is still
     * null, is ignored by design — R1-06), so the test waited 10 s for a route that never came under full-run load.
     */
    private fun appSees(handoff: Boolean) {
        val claude = androidx.lifecycle.ViewModelProvider(compose.activity)[
            app.kalil.ui.claudemeal.ClaudeFoodViewModel::class.java,
        ]
        compose.eventually { claude.handoffEnabled.value == handoff }
    }

    private fun waitClock(done: () -> Boolean) = compose.eventually {
        compose.mainClock.advanceTimeBy(500)
        done()
    }

    private fun backFromClaude() {
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
    }

    private fun meal(note: String, kcal: Int) =
        "Apples — ~$kcal kcal.\n```kalil\n{\"kalil\":\"meal\",\"v\":1,\"items\":[" +
            "{\"name\":\"apple\",\"kcal\":$kcal,\"proteinG\":2,\"carbsG\":90,\"fatG\":1,\"confidence\":0.85}]," +
            "\"notes\":\"$note\"}\n```"

    /**
     * QA-21: [asks] = this import must ask "Did it work?" (A-15: the first import after a send). The test says which
     * import asks instead of reading the stored flag at that moment — the app stores the send off the main thread
     * (`SnapLoop.handoffSent`), so under load that read came too early, the question was skipped, the dialog then
     * opened on the import and stayed up, and the next Snap was (rightly) ignored behind it.
     */
    private fun importAndConfirm(
        request: androidx.compose.runtime.MutableIntState,
        note: String,
        kcal: Int,
        asks: Boolean,
    ) {
        backFromClaude()
        inbox.put(meal(note, kcal))
        compose.runOnIdle { request.intValue++ }
        if (asks) {
            waitFor("Did it work?")
            compose.onNodeWithText("Yes").performTouchInput { click() }
            compose.eventually { gone("Did it work?") }
        }
        val confirm = hasText("Confirm · $kcal kcal", substring = true)
        compose.waitUntilAtLeastOneExists(confirm, 10_000)
        compose.onNode(confirm).performTouchInput { click() }
        compose.eventually { runBlocking { db.foodEntryDao().all() }.any { it.note == note } }
        compose.eventually { gone("Meal from Claude") }
        if (!asks) assertThat(gone("Did it work?")).isTrue()
    }

    /**
     * QA-21: the send is stored (HANDOFF_SENT and "ask at the next import") on Dispatchers.IO after the share. He is
     * in Claude for far longer than that write takes; the test comes back at once, so it waits for the stored send.
     */
    private fun sendStored() = compose.eventually { runBlocking { local.handoffAskPending() } }

    @Test
    fun `T473 F33_G1 F30_G1 F30_G4 the loop is recorded - ON 5 Kalil events (handoff), OFF 3 (clipboard)`() {
        val request = androidx.compose.runtime.mutableIntStateOf(0)
        runBlocking { local.setHandoffEnabled(true) }
        app(request)
        appSees(handoff = true)
        snap()
        tap("Take a photo")
        tap("Send to Claude")
        waitClock { sent.size == 1 }
        sendStored()
        importAndConfirm(request, "T473 on", 380, asks = true)
        runBlocking { local.setHandoffEnabled(false) }
        appSees(handoff = false)
        snap()
        waitClock { opened.size == 1 }
        importAndConfirm(request, "T473 off", 300, asks = false)
        val loops = SnapLoopStats.loops(events())
        println(
            "A-16 recorded loops: " + loops.joinToString { "${it.route} ${it.kalilEvents} events ${it.durationMs} ms" },
        )
        assertThat(loops.map { it.route to it.kalilEvents })
            .containsExactly(LoopRoute.HANDOFF to 5, LoopRoute.CLIPBOARD to 3).inOrder()
        assertThat(loops.all { it.durationMs in 0..SnapLoopStats.WINDOW_MS }).isTrue()
    }

    @Test
    fun `T473 F33_M1 Diagnostics - Usually and the last loops per route, never mixed, and the answer`() {
        val t0 = System.currentTimeMillis() - 2 * 60 * 60_000L

        fun e(type: LoopEventType, sec: Long) = app.kalil.core.claude.LoopEvent(type, t0 + sec * 1_000)
        val events = listOf(
            e(LoopEventType.SNAP_TAP, 0),
            e(LoopEventType.SOURCE_PICK, 3),
            e(LoopEventType.HANDOFF_SENT, 21),
            e(LoopEventType.ANSWER_IMPORTED, 70),
            e(LoopEventType.SAVED, 95),
            e(LoopEventType.SNAP_TAP, 1_000),
            e(LoopEventType.ANSWER_IMPORTED, 1_130),
            e(LoopEventType.SAVED, 1_150),
        )
        runBlocking {
            local.updateLoopEvents { SnapLoopStats.encode(events) }
            local.answerHandoffWorked(true)
        }
        compose.setContent { KalilTheme { DiagnosticsSection() } }
        waitFor("Photo sent from Kalil")
        compose.onNodeWithText("Copied instructions").assertExists()
        compose.onNodeWithText("Usually: 1:35 min").assertExists() // handoff
        compose.onNodeWithText("Usually: 2:30 min").assertExists() // clipboard
        compose.onNodeWithText("1:35 min · 5 actions in Kalil").assertExists()
        compose.onNodeWithText("2:30 min · 3 actions in Kalil").assertExists()
        compose.onNodeWithText("Photo straight to Claude: it worked").assertExists()
    }

    @Test
    fun `T472 F30_I1 process death on the preview - the preview comes back, or closes when the photo was swept`() {
        runBlocking { local.setHandoffEnabled(true) }
        val restorer = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        restorer.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                app.kalil.ui.claudemeal.LocalHandoffPhotoSource provides { photos, onPhoto ->
                    val photo = {
                        File(photos.newRawTarget().parentFile, "handoff-i1.jpg").apply { writeBytes(byteArrayOf(1)) }
                    }
                    HandoffPhotoSource(camera = { onPhoto(HandoffPhoto.Ready(photo())) }, gallery = {})
                },
            ) { KalilTheme { KalilApp(startInOnboarding = false) } }
        }
        compose.toFoodTab()
        appSees(handoff = true)
        snap()
        tap("Take a photo")
        waitFor("Only this photo")
        restorer.emulateSavedInstanceStateRestore()
        waitFor("Only this photo") // restored from saved state
        File(ctx.cacheDir, "capture/handoff-i1.jpg").delete() // the start-up sweep took it
        restorer.emulateSavedInstanceStateRestore()
        compose.eventually { gone("Only this photo") }
        snap() // the preview state is cleared: a new Snap is accepted (the guard refuses one while a preview is open)
        waitFor("From the gallery")
        assertThat(sent).isEmpty()
    }

    @Test
    fun `T473 F33_U1 F33_R1 fresh install - Diagnostics is a calm empty line, nothing recorded until the first Snap`() {
        compose.setContent { KalilTheme { DiagnosticsSection() } }
        waitFor("No meals through Claude yet")
        assertThat(gone("Usually")).isTrue() // no zeros pretending to be data
        assertThat(gone("I want a snack")).isTrue() // no "0 times" either
        assertThat(events()).isEmpty()
    }

    @Test
    fun `T473 F33_G2 Share report - plain text through the chooser, only on the tap`() {
        runBlocking {
            loop.record(LoopEventType.SNAP_TAP)
            loop.record(LoopEventType.ANSWER_IMPORTED)
            loop.record(LoopEventType.SAVED)
            loop.record(LoopEventType.CRAVING_OPEN)
            local.answerHandoffWorked(false)
        }
        compose.setContent { KalilTheme { DiagnosticsSection() } }
        waitFor("Usually")
        assertThat(shadowOf(ctx).nextStartedActivity).isNull() // nothing leaves without his tap
        tap("Share report")
        val chooser = shadowOf(ctx).nextStartedActivity
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)

        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertThat(send.type).isEqualTo("text/plain")
        val text = send.getStringExtra(Intent.EXTRA_TEXT)!!
        assertThat(text).contains("clipboard: usually")
        assertThat(text).contains("craving opens, last 7 days: 1")
        assertThat(text).contains("did it work: no")
    }

    @Test
    fun `T473 F33_G3 craving - the + sheet tap is counted, the automatic check-in reopen is not`() {
        // The 10-minute wait ended while he was away: Today reopens the sheet by itself ("and now?").
        ctx.getSharedPreferences("craving_timer", android.content.Context.MODE_PRIVATE).edit()
            .putLong("ends_at", System.currentTimeMillis() - 60_000).commit()
        val request = androidx.compose.runtime.mutableIntStateOf(0)
        app(request)
        compose.waitForIdle()
        assertThat(events().count { it.type == LoopEventType.CRAVING_OPEN }).isEqualTo(0)
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.toFoodTab() // 011 FR-H05: the "+" lives in Food
        compose.onNodeWithContentDescription("Log something").performTouchInput { click() }
        // 007 FR-M28: Today's chip and the "+" sheet's row share the name „בא לי לנשנש“ — the sheet's row (last)
        compose.waitUntilAtLeastOneExists(hasText("I want a snack"), 10_000)
        compose.onAllNodesWithText("I want a snack").onLast().performTouchInput { click() }
        compose.eventually { events().count { it.type == LoopEventType.CRAVING_OPEN } == 1 }
    }

    @Test
    fun `T473 F33_I1 events persist - a process death between Snap and Confirm still completes the loop`() {
        val dir = app.kalil.data.testTempDir("loop")
        var now = 1_000_000L
        SnapLoop(DeviceLocalStore(dir)) { now }.let { runBlocking { it.record(LoopEventType.SNAP_TAP) } }
        now += 70_000
        val afterRestart = SnapLoop(DeviceLocalStore(dir)) { now } // a new process
        runBlocking {
            afterRestart.answerImported()
            now += 10_000
            afterRestart.record(LoopEventType.SAVED)
        }
        assertThat(SnapLoopStats.loops(runBlocking { afterRestart.events() }))
            .containsExactly(LoopRecord(1_000_000L, 80_000L, LoopRoute.CLIPBOARD, 3))
    }

    @Test
    fun `T473 F33_E4 A-2 privacy - DeviceLocalStore only, never PortableSettings, settings or the crash log`() {
        // R1-10: checked at run time — the real stores after the real calls, not the source text.
        runBlocking {
            loop.setEnabled(true)
            loop.record(LoopEventType.SNAP_TAP)
            loop.handoffSent()
            loop.answer(true)
            settings.setClaudeGuideSeen() // the settings DataStore is written after the loop, so it exists
        }
        // R2-02: the loop's own noBackup file — the install identity file never holds (or is rewritten by) it.
        val file = File(ctx.noBackupFilesDir, "snap-loop.properties").readText()
        val identity = File(ctx.noBackupFilesDir, "device-local.properties")
        if (identity.isFile) assertThat(identity.readText()).doesNotContain("handoff")
        if (identity.isFile) assertThat(identity.readText()).doesNotContain("snapLoop")
        assertThat(file).contains("snapLoopEvents")
        assertThat(file).contains("handoffEnabled")
        assertThat(file).contains("handoffWorked")
        val portable = app.kalil.data.settings.PortableSettings::class.java.declaredFields.map { it.name.lowercase() }
        assertThat(portable.filter { "loop" in it || "handoff" in it }).isEmpty()
        // The settings DataStore (it travels in Auto Backup): every key it holds (BUG-205: in memory in Hilt tests).
        val keys = runBlocking { store.data.first() }.asMap().keys.joinToString(" ") { it.name }.lowercase()
        assertThat(keys).contains("claude_meal_guide_seen") // the store really holds the keys
        assertThat(keys).doesNotContain("handoff")
        assertThat(keys).doesNotContain("loop")
        // The crash log a crash would write now (the handler's own report and save): no loop data in it.
        val crash = app.kalil.diagnostics.CrashLog.pendingDir(ctx)
        app.kalil.diagnostics.CrashLog.save(
            crash,
            "kalil-crash-test.txt",
            app.kalil.diagnostics.CrashLog.report("main", IllegalStateException("test"), "log"),
        )
        val written = crash.listFiles().orEmpty().joinToString("\n") { it.readText() }
        assertThat(written).contains("Kalil crash report")
        val encoded = runBlocking { local.loopEvents() }!!
        assertThat(written).doesNotContain(encoded)
        assertThat(written.lowercase()).doesNotContain("snaploop")
        assertThat(written.lowercase()).doesNotContain("handoff")
        crash.listFiles().orEmpty().forEach { it.delete() }
    }
}
