package app.kalil.ui.corrupt

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.MainActivity
import app.kalil.data.corrupt.CorruptMover
import app.kalil.data.corrupt.CorruptionState
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import javax.inject.Inject

/**
 * 012 T631 (FR-W71, A-2 c, A-3, A-23; F70 G1, R1, M1): the marker alone decides — at start MainActivity shows the
 * recovery screen and never Today; mid-session it switches at once. Without a backup folder, restore is disabled
 * with its reason. „התחל מחדש“ asks twice (Cancel keeps the screen) and then opens the first-run restore offer; the
 * damaged copy stays.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class F70RecoveryScreenTest {
    @get:Rule(order = -1)
    val name = TestName()

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    private val files: File = ApplicationProvider.getApplicationContext<android.content.Context>().filesDir
    private val copy = File(files, "corrupt/20261206-081500/kalil.db")

    @get:Rule(order = 1)
    val setup = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            // FileProvider caches its roots per authority; each Robolectric test has its own files dir (F70_B1).
            app.kalil.clearFileProviderCache()
            runBlocking { settings.setOnboardingDone(true) }
            File(files, CorruptionState.DIR).deleteRecursively()
            CorruptionState.resetForTest()
            if (name.methodName.startsWith("at start")) {
                copy.parentFile!!.mkdirs()
                copy.writeBytes(byteArrayOf(9, 9, 9))
                // T634 R-1: a copy that can be read — the module off, or on ("module on" in the test's name).
                if (name.methodName.contains("start readable copy")) readableCopy(name.methodName.contains("module on"))
                CorruptionState.marker(files).writeText(CorruptMover.markerText(1L, copy.parentFile!!))
            }
            if (name.methodName.contains("newer data")) {
                val db = ApplicationProvider.getApplicationContext<android.content.Context>()
                    .getDatabasePath(app.kalil.data.KalilDatabase.NAME).apply { parentFile?.mkdirs() }
                android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(db, null).use {
                    it.version = app.kalil.data.KalilDatabase.VERSION + 1
                }
            }
        }

        // T634 (QA-23 family): after the activity rule (order 2) has closed the screen — deleting the file while its
        // view models still query Room failed a full run ("no such table: weight_entry" after a start over).
        override fun after() {
            ApplicationProvider.getApplicationContext<android.content.Context>()
                .deleteDatabase(app.kalil.data.KalilDatabase.NAME)
            File(files, CorruptionState.DIR).deleteRecursively()
            CorruptionState.resetForTest()
        }
    }

    private fun readableCopy(moduleOn: Boolean) {
        copy.delete()
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(copy, null).use {
            it.execSQL("CREATE TABLE med_settings (id TEXT, enabled INTEGER, deletedAt INTEGER)")
            it.execSQL("INSERT INTO med_settings VALUES ('med', ${if (moduleOn) 1 else 0}, NULL)")
        }
        File(copy.path + "-journal").delete()
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private val title =
        hasText("We couldn't open your data") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun inDialog(text: String) = hasText(text) and hasAnyAncestor(isDialog()) and hasClickAction()

    @Test
    fun `at start the marker shows recovery, not Today - start over asks twice, then the restore offer`() {
        compose.waitUntilAtLeastOneExists(title, WAIT_MS)
        assertThat(compose.onAllNodes(hasContentDescription("Previous day")).fetchSemanticsNodes()).isEmpty()
        compose.waitUntilAtLeastOneExists(hasText("No backup folder is set"), WAIT_MS)
        compose.onNodeWithText("Restore latest backup").assertIsNotEnabled()

        // First „התחל מחדש“, then Cancel: nothing changes.
        compose.onNodeWithText("Start fresh").performClick()
        compose.waitUntilAtLeastOneExists(
            hasText("Start with an empty app? The damaged copy stays on the phone."),
            WAIT_MS,
        )
        compose.onNode(inDialog("Cancel")).performClick()
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertThat(CorruptionState.marked(files)).isTrue()

        // The second confirmation: the first-run restore offer (Constitution I), the copy kept.
        compose.onNodeWithText("Start fresh").performClick()
        compose.waitUntilAtLeastOneExists(inDialog("Start fresh"), WAIT_MS)
        compose.onNode(inDialog("Start fresh")).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Welcome to Kalil"), WAIT_MS)
        assertThat(CorruptionState.marked(files)).isFalse()
        assertThat(copy.readBytes()).isEqualTo(byteArrayOf(9, 9, 9))
        assertThat(runBlocking { settings.current().onboardingDone }).isFalse()
    }

    @Test
    fun `at start F70_B1 R-1 no backup folder - restore disabled with its reason, an unreadable copy is not shared`() {
        compose.waitUntilAtLeastOneExists(title, WAIT_MS)
        compose.waitUntilAtLeastOneExists(hasText("No backup folder is set"), WAIT_MS)
        compose.onNodeWithText("Restore latest backup").assertIsNotEnabled()
        compose.waitForIdle()
        // T634 R-1 (D-79): a copy that can't be read may hold medication data — the share is not offered.
        assertThat(compose.onAllNodes(hasText("Share a copy for checking")).fetchSemanticsNodes()).isEmpty()
        assertThat(shadowOf(compose.activity).nextStartedActivity).isNull()
        assertThat(copy.readBytes()).isEqualTo(byteArrayOf(9, 9, 9))
    }

    @Test
    fun `at start readable copy, module on - R-1 the share is never offered`() {
        compose.waitUntilAtLeastOneExists(title, WAIT_MS)
        compose.waitUntilAtLeastOneExists(hasText("No backup folder is set"), WAIT_MS)
        compose.waitForIdle()
        assertThat(compose.onAllNodes(hasText("Share a copy for checking")).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `at start readable copy, module off - F70_B1 R-1 the share says what the file holds, then the chooser`() {
        compose.waitUntilAtLeastOneExists(title, WAIT_MS)
        compose.waitUntilAtLeastOneExists(hasText("Share a copy for checking"), WAIT_MS)
        val kept = copy.readBytes()
        compose.onNodeWithText("Share a copy for checking").assertIsEnabled().performClick()
        val holds = hasText("This copy holds all your data. Share it only with someone who helps you check it.")
        compose.waitUntilAtLeastOneExists(holds, WAIT_MS)
        compose.onNode(inDialog("Cancel")).performClick() // Cancel: nothing leaves the phone
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertThat(shadowOf(compose.activity).nextStartedActivity).isNull()
        compose.onNodeWithText("Share a copy for checking").performClick()
        compose.waitUntilAtLeastOneExists(inDialog("Share a copy for checking"), WAIT_MS)
        compose.onNode(inDialog("Share a copy for checking")).performClick()
        compose.waitUntilAtLeastOneExists(hasText("The copy is ready", substring = true), WAIT_MS)
        val chooser = shadowOf(compose.activity).nextStartedActivity
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertThat(send.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(copy.readBytes()).isEqualTo(kept) // shared, never moved or deleted
        assertThat(CorruptionState.marked(files)).isTrue()
    }

    @Test
    fun `mid-session the damage switches to the recovery screen at once`() {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Previous day"), WAIT_MS)
        compose.runOnUiThread { CorruptionState.flag(files) }
        compose.waitUntilAtLeastOneExists(title, WAIT_MS)
        assertThat(compose.onAllNodes(hasContentDescription("Previous day")).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `at start with newer data too - F70 M1 the recovery screen first, then the newer-data screen`() {
        compose.waitUntilAtLeastOneExists(title, WAIT_MS)
        assertThat(compose.onAllNodes(hasText("This data needs a newer Kalil")).fetchSemanticsNodes()).isEmpty()
        compose.onNodeWithText("Start fresh").performClick()
        compose.waitUntilAtLeastOneExists(inDialog("Start fresh"), WAIT_MS)
        compose.onNode(inDialog("Start fresh")).performClick()
        compose.waitUntilAtLeastOneExists(hasText("This data needs a newer Kalil"), WAIT_MS)
        assertThat(copy.readBytes()).isEqualTo(byteArrayOf(9, 9, 9))
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
