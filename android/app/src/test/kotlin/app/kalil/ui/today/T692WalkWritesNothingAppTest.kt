package app.kalil.ui.today

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.MainActivity
import app.kalil.backup.BackupSeed
import app.kalil.data.KalilDatabase
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.settings.SettingsStore
import app.kalil.di.InMemoryPreferencesDataStore
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * 014 SC-V9 (FR-V51, T692; qa-flows F78 U1) in the real app: an existing user with data from before 1.9 sees „מה זז“;
 * „הראה לי“ walks the three steps (Today's Food part, the „אוכל“ nav item, the demo change bar) and ends. Before and
 * after, every Room table (the change journal included) holds exactly the same rows, and the settings DataStore — its
 * keys and every stored key (what its file holds; in memory in Hilt tests, BUG-205) — is unchanged. The one mark
 * left is the card's own "seen" in `DeviceLocalStore` (1.9.0's).
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class T692WalkWritesNothingAppTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var db: KalilDatabase

    @Inject lateinit var local: DeviceLocalStore

    @Inject lateinit var store: InMemoryPreferencesDataStore

    @get:Rule(order = 1)
    val existingUser = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking {
                settings.setOnboardingDone(true)
                // An updated install has already closed this version's notes (else What's new's dialog and its own
                // first-open write would land while the walk runs — What's new's, not the walk's). Read from the
                // resource, not a literal: with versionName 1.9.4 a "1.9.3" here opened the 1.9.4 dialog (BUG-172).
                settings.setWhatsNewSeen(
                    ApplicationProvider.getApplicationContext<android.content.Context>()
                        .getString(app.kalil.R.string.whats_new_version),
                )
                BackupSeed.seed(db) // rows from before 1.9, never journaled → „מה זז“ shows
                local.markSafetyCheckDone() // one card at a time
            }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private val ctx get() = compose.activity

    private fun s(id: Int) = ctx.getString(id)

    /** Every table's rows, in a stable order (the journal included). */
    private fun tables(): Map<String, List<String>> = runBlocking(kotlinx.coroutines.Dispatchers.IO) { dump() }

    private fun dump(): Map<String, List<String>> {
        val names = db.query(SimpleSQLiteQuery("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name"))
            .use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        return names.associateWith { t ->
            db.query(SimpleSQLiteQuery("SELECT * FROM `$t`")).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(
                            (0 until c.columnCount).joinToString("|") { i ->
                                if (c.getType(i) == android.database.Cursor.FIELD_TYPE_BLOB) {
                                    c.getBlob(i).contentToString()
                                } else {
                                    c.getString(i) ?: "null"
                                }
                            },
                        )
                    }
                }.sorted()
            }
        }
    }

    // BUG-205: Hilt tests keep the settings in memory (no file to rename on Windows); every stored key — what the
    // file held, byte for byte — is read from the store itself.
    private fun settingsFile() = runBlocking { store.data.first().asMap() }

    private fun next() = compose.onNodeWithText(s(app.kalil.R.string.coach_next_tip)).performClick()

    @Test
    fun `SC-V9 F78_U1 the walk writes nothing - every table, the journal and the settings keys are unchanged`() {
        compose.waitUntilAtLeastOneExists(hasTestTag(WHAT_MOVED_TAG), WAIT_MS)
        compose.waitForIdle()
        val rows = tables()
        val keys = runBlocking { settings.current() }
        val file = settingsFile()
        assertThat(rows).containsKey("change_journal")
        assertThat(rows.getValue("weight_entry")).isNotEmpty() // the seed is there to be kept

        compose.onNodeWithText(s(app.kalil.R.string.moved_show)).performClick()
        compose.waitUntilAtLeastOneExists(hasText(s(app.kalil.R.string.coach_1)), WAIT_MS)
        // Step 1 is anchored to the real hero's Food part (A-2), step 2 to the real nav item.
        compose.onNodeWithContentDescription(s(app.kalil.R.string.area_quick_add_cd)).assertExists()
        next()
        compose.onNodeWithText(s(app.kalil.R.string.coach_2)).assertExists()
        compose.onNodeWithContentDescription(s(app.kalil.R.string.nav_food)).assertExists()
        next()
        compose.onNodeWithText(s(app.kalil.R.string.walk_demo_bar)).assertExists()
        compose.onNodeWithText(s(app.kalil.R.string.coach_done)).performClick()
        compose.waitUntil(WAIT_MS) { runBlocking { local.whatMovedDone() } } // the card's own 1.9.0 mark
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasTestTag(WHAT_MOVED_TAG)).fetchSemanticsNodes().isEmpty()
        }
        compose.waitForIdle()

        val after = tables()
        rows.keys.forEach { t -> assertWithMessage("rows of $t").that(after[t]).isEqualTo(rows[t]) }
        assertThat(after.keys).isEqualTo(rows.keys)
        assertThat(runBlocking { settings.current() }).isEqualTo(keys)
        assertWithMessage("the settings DataStore file").that(settingsFile()).isEqualTo(file)
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
