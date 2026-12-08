package app.kalil.qa

import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.settings.PortableSettings
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ItemProblem
import app.kalil.ui.add.ManualEntryScreen
import app.kalil.ui.add.ManualEntryUiState
import app.kalil.ui.add.itemProblem
import app.kalil.ui.onboarding.BackupFolderScreen
import app.kalil.ui.onboarding.BackupSummary
import app.kalil.ui.onboarding.RestorePhase
import app.kalil.ui.onboarding.RestoreScreen
import app.kalil.ui.onboarding.RestoreUiState
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 003 T323: fixes for the independent re-audit (R-xx) and the phase review (H/M). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ReauditFixesTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F04_M4 FT3-03 on yesterday, a meal's camera goes to that day and +250 water logs onto that day`() {
        val addedTo = mutableListOf<String>()
        var toToday = 0
        var water = ""
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    TodaySamples.lunchtime.copy(dayOffset = 1, day = "2026-11-06"),
                    {},
                    onAddToDay = { day, slot -> addedTo += "$day/$slot" },
                    onToday = { toToday++ },
                    onAddDrinkOnDay = { drink, ml, _, day -> water = "$drink $ml $day" },
                )
            }
        }
        // 011 T611 (ux §2.3): an earlier day's home is read-only — no water pill (the Water area logs onto that day,
        // T610); the Food card's „+ הוסף“ adds to the day on screen, never to today.
        compose.onAllNodesWithText("+250", substring = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Add food").performClick()
        assertThat(toToday).isEqualTo(0)
        assertThat(water).isEmpty()
        assertThat(addedTo.single()).startsWith("2026-11-06/")
    }

    @Test
    fun `F04_B5 manual entry - the message and the red mark name the wrong field`() {
        // 007 A-5 / FR-M09: kcal alone is quick calories; with more than kcal (or saving it) it needs a name
        assertThat(itemProblem(ItemForm(kcal = "300"))).isNull()
        assertThat(itemProblem(ItemForm(kcal = "300"), unnamedOk = false)).isEqualTo(ItemProblem.NAME)
        assertThat(itemProblem(ItemForm(kcal = "300", grams = "100"))).isEqualTo(ItemProblem.NAME)
        assertThat(itemProblem(ItemForm(name = "Rice"))).isEqualTo(ItemProblem.KCAL)
        assertThat(itemProblem(ItemForm(name = "Rice", kcal = "300", grams = "90000"))).isEqualTo(ItemProblem.GRAMS)
        assertThat(itemProblem(ItemForm(name = "Rice", kcal = "300", fat = "-1"))).isEqualTo(ItemProblem.MACROS)
        assertThat(itemProblem(ItemForm(name = "Rice", kcal = "300", grams = "150"))).isNull()
        compose.setContent {
            KalilTheme {
                ManualEntryScreen(
                    ManualEntryUiState(items = listOf(ItemForm(kcal = "300", grams = "100")), invalid = setOf(0)),
                    {},
                    { _, _ -> },
                    {},
                    {},
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithText("Write what you ate — for example “omelette”").performScrollTo().assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F04_B5 in Hebrew - the name error`() {
        compose.setContent {
            KalilTheme {
                ManualEntryScreen(
                    ManualEntryUiState(items = listOf(ItemForm(kcal = "300", grams = "100")), invalid = setOf(0)),
                    {},
                    { _, _ -> },
                    {},
                    {},
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithText("כתוב מה אכלת — למשל „חביתה“").performScrollTo().assertExists()
    }

    @Test
    fun `F01_U4 the folder already holds a backup - Restore this backup is a button`() {
        var restore = 0
        compose.setContent {
            KalilTheme {
                BackupFolderScreen(true, {
                }, {}, existingBackupAt = "2026-11-07T21:00:00Z", onRestoreExisting = { restore++ })
            }
        }
        compose.onNodeWithText("Restore this backup").performScrollTo().performClick()
        assertThat(restore).isEqualTo(1)
    }

    @Test
    fun `F02_U3 an older backup without appId never claims which Kalil wrote it`() {
        val summary = BackupSummary("2026-11-07T21:00:00Z", 3, 2, 1, false, appId = "", appVersion = "1.1.0")
        compose.setContent {
            KalilTheme { RestoreScreen(RestoreUiState(RestorePhase.Found(summary)), {}, {}, {}) }
        }
        compose.onNodeWithText("Saved by", substring = true).assertDoesNotExist()
    }

    @Test
    fun `F02_R4 the Claude repo name travels in backups (the key never does), older files keep the phone's`() {
        val json = Json { ignoreUnknownKeys = true }
        val p = PortableSettings(dataRepo = "tomer/kalil-data")
        assertThat(
            json.decodeFromString<PortableSettings>(json.encodeToString(PortableSettings.serializer(), p)).dataRepo,
        )
            .isEqualTo("tomer/kalil-data")
        assertThat(json.decodeFromString<PortableSettings>("""{"aiEnabled":true}""").dataRepo).isNull()
        assertThat(json.encodeToString(PortableSettings.serializer(), p)).doesNotContain("ghp_")
    }

    @Test
    fun `F02_R4 after such a restore the banner names the GitHub key (D-52 - no Google key any more)`() {
        compose.setContent {
            KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(keysPrompt = true, claudeRepoRestored = true), {}) }
        }
        // 011 T611 (ux §2.4): the banner waits in the status sheet, behind the status line.
        compose.onNode(androidx.compose.ui.test.hasScrollAction())
            .performScrollToNode(androidx.compose.ui.test.hasTestTag(app.kalil.ui.today.STATUS_LINE_TAG))
        compose.onNode(androidx.compose.ui.test.hasTestTag(app.kalil.ui.today.STATUS_LINE_TAG)).performClick()
        compose.onNodeWithText("paste your GitHub key for Claude again", substring = true).assertExists()
        // Still on Today: its header (014 T665: the shorter header scrolls out — back to the top).
        compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithContentDescription("Previous day").assertExists()
    }

    @Test
    fun `F20_U6 connecting Claude - GitHub opens pre-filled, Paste takes the copied key, plain words`() {
        compose.setContent {
            KalilTheme {
                androidx.compose.foundation.layout.Column(
                    androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                ) {
                    app.kalil.ui.settings.ClaudeSyncContent(
                        app.kalil.ui.settings.ClaudeSyncUiState(),
                        { _, _ -> },
                        {},
                        {},
                        {},
                    )
                }
            }
        }
        compose.onNodeWithText("Open GitHub").assertExists()
        compose.onNodeWithText("Paste the copied key").assertExists()
        compose.onNodeWithText("Update now").performScrollTo().assertExists()
        val url = app.kalil.ui.handoff.SystemIntents.githubKeyPage().first().data.toString()
        assertThat(url).contains("personal-access-tokens/new?name=Kalil")
    }

    @Test
    fun `F07_U2 F11_G1 Ask Claude is in Today's menu - no Claude connection needed`() {
        var coach = 0
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}, onOpenCoach = { coach++ }) } }
        compose.onNodeWithContentDescription("Settings and life mode", substring = true, useUnmergedTree = true)
            .performClick()
        compose.onNodeWithText("Ask Claude").performClick()
        assertThat(coach).isEqualTo(1)
    }

    @Test
    fun `F07_U2 F11_G1 the craving sheet offers ideas from Claude`() {
        var coach = 0
        compose.setContent {
            KalilTheme { app.kalil.ui.today.SnackContent(500, emptyList(), {}, {}, {}, {}, onAskCoach = { coach++ }) }
        }
        compose.onNodeWithText("Ideas from Claude").performClick()
        assertThat(coach).isEqualTo(1)
    }

    @Test
    fun `F15_U4 steps off - the tile opens the steps part of Workouts, shown first`() {
        var opened: app.kalil.ui.navigation.SettingsSection? = null
        compose.setContent {
            KalilTheme {
                // 011 T611: the steps part moved from home's tile to the Movement area.
                app.kalil.ui.areas.MovementAreaScreen(
                    app.kalil.screenshot.MovementSamples.week.copy(stepsOn = false),
                    onBack = {},
                    onOpenChanges = {},
                    onDeleteWorkout = {},
                    onOpenSteps = { opened = app.kalil.ui.navigation.SettingsSection.STEPS },
                ) { _, _, _, _ -> }
            }
        }
        compose.onNodeWithText("Connect steps from your phone").performScrollTo().performClick()
        assertThat(opened).isEqualTo(app.kalil.ui.navigation.SettingsSection.STEPS)
        assertThat(app.kalil.ui.settings.placeOf(opened!!)).isEqualTo(app.kalil.ui.settings.SettingsPlace.WORKOUTS)
    }

    @Test
    fun `F10_U1 steps permission declined - explained, Open permissions one tap away, steps shown first`() {
        var opened = 0
        compose.setContent {
            KalilTheme {
                androidx.compose.foundation.layout.Column(
                    androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                ) {
                    app.kalil.ui.settings.MovementSettingsContent(
                        app.kalil.ui.settings.MovementSettingsUi(),
                        stepsAvailable = true,
                        actions = app.kalil.ui.settings.MovementSettingsActions(),
                        stepsFirst = true,
                        stepsDenied = true,
                        onOpenStepsPermissions = { opened++ },
                    )
                }
            }
        }
        compose.onNodeWithText("Kalil didn't get access to your steps", substring = true).assertExists()
        compose.onNodeWithText("Open permissions").performClick()
        assertThat(opened).isEqualTo(1)
    }
}
