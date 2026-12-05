package app.kalil.qa

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.claude.AcceptResult
import app.kalil.claude.ClaudeActions
import app.kalil.core.model.Language
import app.kalil.data.KalilDatabase
import app.kalil.data.settings.SettingsStore
import app.kalil.food.LibraryRepository
import app.kalil.sync.OutboxImporter
import app.kalil.sync.OutboxImporterTest
import app.kalil.sync.SyncService
import app.kalil.ui.KalilApp
import app.kalil.ui.createHiltComposeRule
import app.kalil.ui.eventually
import app.kalil.ui.settings.SettingsScreen
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/** F07 M1: a correction written for an older version of a meal must not be applied silently. */
@RunWith(AndroidJUnit4::class)
class F07StaleCorrectionTest : FlowTest() {
    @Test
    fun `F07_M1 owner edited the meal after Claude's correction - accept is not applied silently`() = runTest {
        BackupSeed.seed(t.db)
        t.db.claudeMessageDao().clear()
        val m = OutboxImporter.parse(OutboxImporterTest.fixture("correction.json"), t.clock.millis())!!
            .copy(deliverAt = t.clock.millis(), expiresAt = null) // Claude saw lunch as it was at 13:00
        t.db.claudeMessageDao().upsert(m)
        hours(0.5)
        val lunch = food.get("e1")!! // 13:30: the owner fixes lunch himself (more oil in the shakshuka)
        food.save(lunch.entry, lunch.items.map { it.copy(kcal = it.kcal + 120, fatG = it.fatG + 14) })
        val actions = ClaudeActions(t.db, food, LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock), t.clock)

        val result = actions.accept(m.id)

        // Expected (qa-flows F07 M1): shown as stale, the owner chooses — never a silent double count.
        assertThat(result).isNotEqualTo(AcceptResult.APPLIED)
        assertThat(food.get("e1")!!.items.map { it.name }).doesNotContain("Oil (estimate)")
    }
}

/** F12 G1 + F07 B3 against the real Hilt graph. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsAndTodayRegressionTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createHiltComposeRule()

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var settings: SettingsStore

    @Before fun setUp() {
        hilt.inject()
        runBlocking { BackupSeed.seed(db) } // profile.language = HE
    }

    @Test
    fun `F12_G1 switching the language in Settings saves profile language (exported, used for AI)`() {
        runBlocking { db.profileDao().upsert(db.profileDao().get()!!.copy(language = Language.EN)) }
        compose.setContent {
            KalilTheme { SettingsScreen(onBack = {}, section = app.kalil.ui.navigation.SettingsSection.LANGUAGE) }
        }
        compose.onNodeWithText("עברית").performScrollTo().performClick()
        compose.waitForIdle()
        // Root cause of the old flake: waitUntil + runBlocking could starve the main looper the save resumes on.
        compose.eventually { runBlocking { db.profileDao().get()!!.language } == Language.HE }
        assertThat(runBlocking { db.profileDao().get()!!.language }).isEqualTo(Language.HE)
    }

    @Test
    fun `F07_B3 GitHub token rejected - Today shows a banner (risk R02)`() {
        runBlocking {
            settings.setDataRepo("owner/kalil-data") // sync is set up…
            settings.recordSyncError(SyncService.ERROR_UNAUTHORIZED) // …and GitHub rejected the token
        }
        compose.setContent { KalilTheme { KalilApp(startInOnboarding = false) } }
        // 011 T611 (ux §2.4): home's status line counts it; its sheet holds the 1.8 banner, same words.
        val line = androidx.compose.ui.test.hasTestTag(app.kalil.ui.today.STATUS_LINE_TAG)
        compose.waitUntil(10_000) {
            runCatching {
                compose.onNode(androidx.compose.ui.test.hasScrollAction()).performScrollToNode(line)
                // Home's top can still grow while it loads (T613's card); click once the line holds still.
                compose.onNode(line).performClick()
            }.isSuccess
        }
        compose.waitUntilAtLeastOneExists(hasText("isn't getting new data", substring = true), timeoutMillis = 10_000)
    }
}
