package app.kalil.qa

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.claude.ClaudeHandoff
import app.kalil.claude.ClaudeMealInbox
import app.kalil.clearFileProviderCache
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.settings.SettingsStore
import app.kalil.food.HandoffPhoto
import app.kalil.food.HandoffPhotos
import app.kalil.ui.KalilApp
import app.kalil.ui.claudemeal.HandoffPhotoSource
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import javax.inject.Inject

/**
 * 005 T472 / F30 (A-4, A-9, A-11, A-12, A-14, A-15, A-16): Snap with the photo handoff ON — the sheet, the camera or
 * the gallery, the preview, one share — and OFF, exactly the 1.4.1 route.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T472SnapHandoffAppTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var local: DeviceLocalStore

    @Inject lateinit var inbox: ClaudeMealInbox

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val clipboard = ctx.getSystemService(ClipboardManager::class.java)
    private val bundled = ctx.assets.open("kalil-instructions.txt").bufferedReader().use { it.readText() }
    private val capture get() = File(ctx.cacheDir, "capture")

    /** What Kalil did, as the test saw it. */
    private val opened = mutableListOf<String>()
    private val sent = mutableListOf<Pair<Uri, String>>()
    private var cameras = 0
    private var galleries = 0

    /** What the next camera / gallery pick gives. */
    private var nextPhoto: (HandoffPhotos) -> HandoffPhoto = { HandoffPhoto.Ready(photoFile(it)) }
    private var outcome = ClaudeHandoff.Outcome.CLAUDE

    @Before fun setUp() {
        hilt.inject()
        clearFileProviderCache()
        runBlocking {
            BackupSeed.seed(db)
            db.fastingConfigDao().clear() // real clock: no "break the fast?" question at night
        }
    }

    @After fun tearDown() = clearFileProviderCache()

    private fun photoFile(photos: HandoffPhotos): File =
        File(photos.newRawTarget().parentFile, "handoff-${System.nanoTime()}.jpg").apply { writeBytes(byteArrayOf(1)) }

    private fun clip(): String? = clipboard.primaryClip?.getItemAt(0)?.text?.toString()

    /** Kalil's lifecycle as the test sets it (ON_STOP = he left for another app). */
    private class TestLifecycle : androidx.lifecycle.LifecycleOwner {
        val registry = androidx.lifecycle.LifecycleRegistry.createUnsafe(this).apply {
            currentState = androidx.lifecycle.Lifecycle.State.RESUMED
        }
        override val lifecycle: androidx.lifecycle.Lifecycle get() = registry
    }

    private fun app(
        handoff: Boolean,
        mealRequest: androidx.compose.runtime.MutableIntState? = null,
        guideSeen: Boolean = true,
        lifecycle: TestLifecycle? = null,
        snapRequest: androidx.compose.runtime.MutableIntState? = null,
    ) {
        runBlocking {
            if (guideSeen) settings.setClaudeGuideSeen()
            local.setHandoffEnabled(handoff)
        }
        compose.setContent {
            val realOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.lifecycle.compose.LocalLifecycleOwner provides (lifecycle ?: realOwner),
                app.kalil.claude.LocalOpenClaude provides {
                    opened += "claude"
                    true
                },
                app.kalil.ui.claudemeal.LocalHandoffPhotoSource provides { photos, onPhoto ->
                    HandoffPhotoSource(
                        camera = {
                            cameras++
                            onPhoto(nextPhoto(photos))
                        },
                        gallery = {
                            galleries++
                            onPhoto(nextPhoto(photos))
                        },
                    )
                },
                app.kalil.ui.claudemeal.LocalHandoffSend provides { _, uri, text ->
                    sent += uri to text
                    outcome
                },
            ) {
                KalilTheme {
                    KalilApp(
                        startInOnboarding = false,
                        claudeMealRequest = mealRequest?.intValue ?: 0,
                        snapRequest = (snapRequest?.intValue ?: 0) to null,
                    )
                }
            }
        }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log something"), 10_000)
    }

    private fun snap() {
        compose.onNodeWithContentDescription("Log something").performTouchInput { longClick() }
    }

    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 10_000)
        compose.onNodeWithText(text).performTouchInput { click() }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)

    private fun gone(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isEmpty()

    /** The hint shows for 1.5 s before the share (virtual time). */
    private fun afterHint(done: () -> Boolean) = compose.eventually {
        compose.mainClock.advanceTimeBy(500)
        done()
    }

    /** He is back from Claude: the hint snackbar is long gone (it would cover the + button and Confirm). */
    private fun backFromClaude() {
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
    }

    private val apples = "4 תפוחים — כ-380 קק״ל.\n```kalil\n{\"kalil\":\"meal\",\"v\":1,\"items\":[" +
        "{\"name\":\"תפוח\",\"kcal\":380,\"proteinG\":2,\"carbsG\":100,\"fatG\":1,\"confidence\":0.85}]," +
        "\"notes\":\"T472 apples\"}\n```"

    private fun captureFiles(): Set<String> = capture.listFiles().orEmpty().map { it.name }.toSet()

    @Test
    fun `T472 F30_E5 F30_G3 OFF - Snap is the 1_4_1 route - no camera, picker or image SEND, no new cache file`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("other", "something else"))
        val before = captureFiles()
        app(handoff = false)
        snap()
        compose.eventually { clip() == bundled }
        afterHint { opened.size == 1 }
        assertThat(cameras + galleries).isEqualTo(0)
        assertThat(sent).isEmpty()
        assertThat(gone("Send a meal photo to Claude")).isTrue()
        // R1-09: no image share = `sent` is empty (every share goes through LocalHandoffSend); the old
        // nextStartedActivity check could not fail, since the fake sender starts no activity.
        assertThat(captureFiles()).isEqualTo(before)
    }

    @Test
    fun `T472 F30_G1 ON - Snap, Take a photo, Send to Claude - one share with the instructions, the hint, no copy`() {
        clipboard.setPrimaryClip(ClipData.newPlainText("other", "something else"))
        app(handoff = true)
        snap()
        waitFor("Send a meal photo to Claude")
        assertThat(opened).isEmpty() // nothing opens before he picks
        tap("Take a photo")
        waitFor("Only this photo and the instructions go to Claude")
        assertThat(sent).isEmpty() // FR-P03: nothing leaves before his tap
        tap("Send to Claude")
        waitFor("Tap Send in Claude, then share the answer to Kalil")
        afterHint { sent.size == 1 }
        val (uri, text) = sent.single()
        assertThat(uri.scheme).isEqualTo("content")
        assertThat(uri.lastPathSegment).startsWith("handoff-")
        assertThat(text).isEqualTo(bundled)
        assertThat(clip()).isEqualTo("something else") // the 1.4.1 copy didn't run
        assertThat(opened).isEmpty()
        assertThat(cameras).isEqualTo(1)
        compose.eventually { runBlocking { local.handoffAskPending() } } // A-15: asked at the next import
    }

    @Test
    fun `T472 F30_G2 ON - From the gallery works like the camera`() {
        app(handoff = true)
        snap()
        tap("From the gallery")
        tap("Send to Claude")
        afterHint { sent.size == 1 }
        assertThat(galleries).isEqualTo(1)
        assertThat(cameras).isEqualTo(0)
    }

    @Test
    fun `T472 F30_B3 ON - a cancelled camera goes back to the sheet - no file, nothing sent`() {
        nextPhoto = { HandoffPhoto.Cancelled }
        val before = captureFiles()
        app(handoff = true)
        snap()
        tap("Take a photo")
        waitFor("Send a meal photo to Claude") // back to Snap
        assertThat(sent).isEmpty()
        assertThat(captureFiles()).isEqualTo(before)
        assertThat(runBlocking { db.foodEntryDao().all() }.none { it.note == "T472 apples" }).isTrue()
    }

    @Test
    fun `T472 F30_E1 ON - a photo that can't be used says so and offers the 1_4_1 route`() {
        nextPhoto = { HandoffPhoto.Failed }
        app(handoff = true)
        snap()
        tap("Take a photo")
        waitFor("Couldn’t use this photo")
        compose.onNodeWithText("Copy instructions").performTouchInput { click() } // the snackbar's action
        compose.eventually { clip() == bundled }
        afterHint { opened.size == 1 }
        assertThat(sent).isEmpty()
    }

    @Test
    fun `T472 FR-P03 Not now deletes the unsent photo - nothing sent`() {
        app(handoff = true)
        snap()
        tap("Take a photo")
        waitFor("Only this photo")
        val photo = capture.listFiles()!!.single { it.name.startsWith("handoff-") }
        tap("Not now")
        compose.eventually { !photo.exists() }
        assertThat(sent).isEmpty()
        assertThat(opened).isEmpty()
    }

    @Test
    fun `R1-01 F30_I2 Send, then leave within 1_5 s - nothing is sent and the photo is back on return`() {
        val life = TestLifecycle()
        app(handoff = true, lifecycle = life)
        snap()
        tap("Take a photo")
        waitFor("Only this photo")
        val photo = capture.listFiles()!!.single { it.name.startsWith("handoff-") }
        tap("Send to Claude")
        waitFor("Tap Send in Claude") // the hint shows; Claude would open after 1.5 s
        compose.runOnIdle { life.registry.currentState = androidx.lifecycle.Lifecycle.State.CREATED } // ON_STOP
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()
        assertThat(sent).isEmpty() // never from the background
        compose.runOnIdle { life.registry.currentState = androidx.lifecycle.Lifecycle.State.RESUMED } // back
        waitFor("Only this photo") // the preview is back, the photo with it
        assertThat(photo.exists()).isTrue()
        tap("Send to Claude") // and it still sends
        afterHint { sent.size == 1 }
    }

    @Test
    fun `R1-12 Back on the preview closes it and keeps the photo until the sweep (P9)`() {
        app(handoff = true)
        snap()
        tap("Take a photo")
        waitFor("Only this photo")
        val photo = capture.listFiles()!!.single { it.name.startsWith("handoff-") }
        androidx.test.espresso.Espresso.pressBack()
        compose.eventually { gone("Only this photo") }
        assertThat(photo.exists()).isTrue() // not deleted: the 24 h sweep takes it
        assertThat(sent).isEmpty()
    }

    @Test
    fun `R2-07 D5-01 a Snap before the slow first flag read is ignored - never the 1_4_1 route, then it works`() {
        val latch = java.util.concurrent.CountDownLatch(1)
        local.beforeLoopRead = { latch.await(10L, java.util.concurrent.TimeUnit.SECONDS) }
        app(handoff = true) // a cold start: the flag's first read hasn't returned yet
        snap()
        compose.waitForIdle()
        assertThat(opened).isEmpty() // not sent to Claude by the 1.4.1 route
        assertThat(clip()).isNotEqualTo(bundled) // nothing copied
        assertThat(gone("Send a meal photo to Claude")).isTrue()
        assertThat(cameras + galleries).isEqualTo(0)
        local.beforeLoopRead = null
        latch.countDown() // the flag arrives: the next Snap is the handoff
        compose.eventually {
            snap()
            compose.waitForIdle()
            !gone("Send a meal photo to Claude")
        }
        assertThat(opened).isEmpty()
    }

    @Test
    fun `R2-06 Back on the preview offers Photo closed - Undo for 6 s, Undo brings the preview back (P9)`() {
        app(handoff = true)
        snap()
        tap("Take a photo")
        waitFor("Only this photo")
        val photo = capture.listFiles()!!.single { it.name.startsWith("handoff-") }
        androidx.test.espresso.Espresso.pressBack()
        waitFor("Photo closed")
        tap("Undo")
        waitFor("Only this photo") // the same photo, still unsent
        androidx.test.espresso.Espresso.pressBack()
        waitFor("Photo closed")
        compose.mainClock.advanceTimeBy(7_000) // the Undo window passes
        compose.eventually { gone("Photo closed") }
        compose.waitForIdle()
        assertThat(gone("Only this photo")).isTrue()
        assertThat(photo.exists()).isTrue() // it waits for the 24 h sweep
        assertThat(sent).isEmpty()
    }

    @Test
    fun `R3-01 a held Photo closed Undo never delays the next Snap's hint - the hint shows before Claude opens`() {
        val reminderSnap = mutableIntStateOf(0)
        app(handoff = true, snapRequest = reminderSnap)
        snap()
        tap("Take a photo")
        waitFor("Only this photo")
        androidx.test.espresso.Espresso.pressBack()
        waitFor("Photo closed") // the Undo holds the shared snackbar queue
        compose.runOnIdle { reminderSnap.intValue = 1 } // a new Snap (meal reminder) while the Undo is offered
        tap("Take a photo")
        waitFor("Only this photo")
        tap("Send to Claude")
        compose.waitForIdle()
        assertThat(gone("Photo closed")).isTrue() // the old Undo is gone
        assertThat(gone("Tap Send in Claude")).isFalse() // the hint is said first
        assertThat(sent).isEmpty() // before Claude opens
        afterHint { sent.size == 1 }
    }

    @Test
    fun `R3-03 TalkBack - a held Undo is cancelled by a new Snap and never reopens an old photo`() {
        val a11y = ctx.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        org.robolectric.Shadows.shadowOf(a11y).setTouchExplorationEnabled(true)
        try {
            val reminderSnap = mutableIntStateOf(0)
            app(handoff = true, snapRequest = reminderSnap)
            snap()
            tap("Take a photo")
            waitFor("Only this photo")
            androidx.test.espresso.Espresso.pressBack()
            waitFor("Photo closed")
            compose.mainClock.advanceTimeBy(60_000) // TalkBack: the Undo stays offered
            compose.waitForIdle()
            assertThat(gone("Photo closed")).isFalse()
            compose.runOnIdle { reminderSnap.intValue = 1 } // a new Snap (meal reminder)
            waitFor("Send a meal photo to Claude")
            compose.waitForIdle()
            assertThat(gone("Photo closed")).isTrue() // the new Snap cancelled the old Undo
            assertThat(gone("Only this photo")).isTrue()
        } finally {
            org.robolectric.Shadows.shadowOf(a11y).setTouchExplorationEnabled(false)
        }
    }

    @Test
    fun `R3-04 Undo after the photo was swept keeps the preview closed`() {
        app(handoff = true)
        snap()
        tap("Take a photo")
        waitFor("Only this photo")
        val photo = capture.listFiles()!!.single { it.name.startsWith("handoff-") }
        androidx.test.espresso.Espresso.pressBack()
        waitFor("Photo closed")
        assertThat(photo.delete()).isTrue() // the 24 h sweep took it meanwhile
        tap("Undo")
        compose.waitForIdle()
        assertThat(gone("Only this photo")).isTrue()
        assertThat(sent).isEmpty()
    }

    @Test
    fun `R3-02 Undo while Did it work is showing keeps the preview closed`() {
        val request = mutableIntStateOf(0)
        app(handoff = true, mealRequest = request)
        snap()
        tap("Take a photo")
        waitFor("Only this photo")
        androidx.test.espresso.Espresso.pressBack()
        waitFor("Photo closed")
        runBlocking { local.setHandoffAskPending() } // an earlier photo was sent
        inbox.put(apples) // its answer is shared to Kalil while the Undo is offered
        compose.runOnIdle { request.intValue = 1 }
        waitFor("Did it work?")
        compose.onNodeWithText("Undo").performTouchInput { click() }
        compose.waitForIdle()
        assertThat(gone("Only this photo")).isTrue() // never a preview over the question
        assertThat(gone("Did it work?")).isFalse()
    }

    @Test
    fun `R1-07 every Snap also sweeps photos older than 24 h`() {
        val old = File(capture.apply { mkdirs() }, "share-old.jpg").apply {
            writeBytes(byteArrayOf(1))
            setLastModified(System.currentTimeMillis() - 25 * 60 * 60_000L)
        }
        app(handoff = true)
        snap()
        waitFor("Send a meal photo to Claude")
        compose.eventually { !old.exists() }
    }

    @Test
    fun `T472 F30_B1 ON - Claude not installed - the store opened, back here the photo waits with the 1_4_1 route`() {
        outcome = ClaudeHandoff.Outcome.STORE
        app(handoff = true)
        snap()
        tap("Take a photo")
        tap("Send to Claude")
        afterHint { sent.size == 1 }
        waitFor("Claude isn’t installed")
        val photo = capture.listFiles()!!.single { it.name.startsWith("handoff-") }
        assertThat(photo.exists()).isTrue() // kept (≤ 24 h)
        assertThat(runBlocking { local.handoffAskPending() }).isFalse() // nothing was sent
        tap("Didn’t work? Copy instructions")
        compose.eventually { clip() == bundled }
        afterHint { opened.size == 1 }
        assertThat(photo.exists()).isFalse() // unsent → deleted
    }

    @Test
    fun `T472 F30_B2 ON - neither Claude nor the chooser - the 1_4_1 route runs`() {
        outcome = ClaudeHandoff.Outcome.NONE
        app(handoff = true)
        snap()
        tap("Take a photo")
        tap("Send to Claude")
        afterHint { sent.size == 1 }
        compose.eventually { clip() == bundled }
        afterHint { opened.size == 1 }
    }

    @Test
    fun `T472 F30_R1 Did it work - asked once at the first import after a send, No puts Copy first next time`() {
        val request = mutableIntStateOf(0)
        app(handoff = true, mealRequest = request)
        snap()
        tap("Take a photo")
        tap("Send to Claude")
        afterHint { sent.size == 1 }
        backFromClaude()
        inbox.put(apples) // Share from Claude → Kalil
        compose.runOnIdle { request.intValue = 1 }
        waitFor("Did it work?")
        compose.onNodeWithText("No").performTouchInput { click() }
        compose.eventually { runBlocking { local.handoffWorked() } == false && gone("Did it work?") }
        assertThat(runBlocking { local.handoffAskPending() }).isFalse()
        compose.onNodeWithText("Confirm · 380 kcal", substring = true).performTouchInput { click() }
        compose.eventually { gone("Meal from Claude") }
        snap()
        waitFor("Send a meal photo to Claude")
        assertThat(gone("Did it work?")).isTrue() // once
        val copy = compose.onNodeWithText("Didn’t work? Copy instructions").fetchSemanticsNode().boundsInRoot.top
        val camera = compose.onNodeWithText("Take a photo").fetchSemanticsNode().boundsInRoot.top
        assertThat(copy).isLessThan(camera)
    }

    @Test
    fun `T472 A-15 no import after the send - Did it work is asked at the next Snap, then the sheet`() {
        app(handoff = true)
        snap()
        tap("Take a photo")
        tap("Send to Claude")
        afterHint { sent.size == 1 }
        compose.eventually { runBlocking { local.handoffAskPending() } }
        backFromClaude()
        snap()
        waitFor("Did it work?")
        compose.onNodeWithText("Yes").performTouchInput { click() }
        waitFor("Send a meal photo to Claude")
        compose.eventually { runBlocking { local.handoffWorked() } == true }
        val copy = compose.onNodeWithText("Didn’t work? Copy instructions").fetchSemanticsNode().boundsInRoot.top
        assertThat(copy).isGreaterThan(compose.onNodeWithText("Take a photo").fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun `T472 F30_E3 two Snaps - one sheet at a time, and a sent photo survives the second Snap`() {
        app(handoff = true)
        snap()
        snap() // an impatient second press while the sheet is up
        waitFor("Send a meal photo to Claude")
        assertThat(compose.onAllNodesWithText("Send a meal photo to Claude").fetchSemanticsNodes()).hasSize(1)
        tap("Take a photo")
        tap("Send to Claude")
        afterHint { sent.size == 1 }
        val first = File(sent.single().first.lastPathSegment!!).name.let { File(capture, it) }
        assertThat(first.exists()).isTrue()
        compose.eventually { runBlocking { local.handoffAskPending() } }
        runBlocking { local.answerHandoffWorked(true) } // not asked again: straight to the sheet
        backFromClaude()
        snap()
        tap("Take a photo")
        tap("Not now")
        compose.waitForIdle()
        assertThat(first.exists()).isTrue() // a sent photo is never deleted early (A-14)
    }

    @Test
    fun `T472 F30_R2 switched off in Settings mid-way - the next Snap is the 1_4_1 route`() {
        app(handoff = true)
        runBlocking { local.setHandoffEnabled(false) }
        compose.waitForIdle()
        snap()
        compose.eventually { clip() == bundled }
        afterHint { opened.size == 1 }
        assertThat(gone("Send a meal photo to Claude")).isTrue()
    }

    @Test
    fun `T472 F30_U1 handoff off on a fresh install - no mention of it on Snap, the first-time guide unchanged`() {
        app(handoff = false, guideSeen = false)
        snap()
        waitFor("Copy instructions & open Claude") // the 1.4.1 first-time guide
        assertThat(gone("Send a meal photo")).isTrue()
        assertThat(gone("Experiment")).isTrue()
    }

    @Test
    fun `T472 F30_U2 Settings - the experiment is off, and says what is sent, to whom and when`() {
        compose.setContent { KalilTheme { app.kalil.ui.claudemeal.ClaudeFoodSettingsSection(onPaste = {}) } }
        val switch = hasText("Experiment: send the photo straight to Claude") and isToggleable()
        compose.waitUntilAtLeastOneExists(switch, 10_000)
        compose.onNode(switch).assertIsOff() // D-64: off by default
        compose.onNodeWithText("that one photo and the instructions go to the Claude app", substring = true)
            .assertExists() // what, to whom
        compose.onNodeWithText("Only when you tap", substring = true).assertExists() // when
        compose.onNodeWithText("never by itself", substring = true).assertExists()
        compose.onNode(switch).performTouchInput { click() }
        compose.eventually { runBlocking { local.handoffEnabled() } }
    }
}
