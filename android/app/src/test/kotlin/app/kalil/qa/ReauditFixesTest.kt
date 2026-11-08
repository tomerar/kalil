package app.kalil.qa

import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
    fun `F04_M4 on yesterday, a meal's camera goes to that day and +250 water first returns to today`() {
        val addedTo = mutableListOf<String>()
        var toToday = 0
        var water = 0
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    TodaySamples.lunchtime.copy(dayOffset = 1, day = "2026-11-06"),
                    {},
                    onAddToDay = { day, slot -> addedTo += "$day/$slot" },
                    onToday = { toToday++ },
                    onAddWater = { water += it },
                )
            }
        }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("+250", substring = true))
        compose.onNodeWithText("+250", substring = true).performClick()
        assertThat(toToday).isEqualTo(1) // never quietly onto a day he isn't looking at
        assertThat(water).isEqualTo(250)
        // Re-audit E-10: on an earlier day the meal button says what it does.
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Add to this day"))
        compose.onAllNodesWithText("Add to this day").onFirst().performClick()
        assertThat(addedTo.single()).startsWith("2026-11-06/") // the tapped meal travels along (E-06)
    }

    @Test
    fun `F04_B5 manual entry - the message and the red mark name the wrong field`() {
        assertThat(itemProblem(ItemForm(kcal = "300"))).isEqualTo(ItemProblem.NAME)
        assertThat(itemProblem(ItemForm(name = "Rice"))).isEqualTo(ItemProblem.KCAL)
        assertThat(itemProblem(ItemForm(name = "Rice", kcal = "300", grams = "90000"))).isEqualTo(ItemProblem.GRAMS)
        assertThat(itemProblem(ItemForm(name = "Rice", kcal = "300", fat = "-1"))).isEqualTo(ItemProblem.MACROS)
        assertThat(itemProblem(ItemForm(name = "Rice", kcal = "300", grams = "150"))).isNull()
        compose.setContent {
            KalilTheme {
                ManualEntryScreen(
                    ManualEntryUiState(items = listOf(ItemForm(kcal = "300")), invalid = setOf(0)),
                    {},
                    { _, _ -> },
                    {},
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
                    ManualEntryUiState(items = listOf(ItemForm(kcal = "300")), invalid = setOf(0)),
                    {},
                    { _, _ -> },
                    {},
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
    fun `F02_R4 after such a restore the banner names both keys`() {
        compose.setContent {
            KalilTheme { TodayScreen(TodaySamples.lunchtime.copy(keysPrompt = true, claudeRepoRestored = true), {}) }
        }
        compose.onNodeWithText("Google (photo recognition) and GitHub (Claude)", substring = true).assertExists()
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
    fun `F05_B7 Google refused the key - Today says so with a Fix that opens photo recognition`() {
        var opened: app.kalil.ui.navigation.SettingsSection? = null
        compose.setContent {
            KalilTheme {
                TodayScreen(TodaySamples.lunchtime.copy(aiProblem = "BAD_KEY"), {}, onOpenSection = { opened = it })
            }
        }
        compose.onNodeWithText("Google isn't accepting your photo key", substring = true).assertExists()
        compose.onNodeWithText("Fix").performClick()
        assertThat(opened).isEqualTo(app.kalil.ui.navigation.SettingsSection.PHOTO_AI)
    }

    @Test
    fun `F07_U2 the coach is in Today's menu - no Claude connection needed`() {
        var coach = 0
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}, onOpenCoach = { coach++ }) } }
        compose.onNodeWithContentDescription("Settings and life mode", substring = true, useUnmergedTree = true)
            .performClick()
        compose.onNodeWithText("Ask the coach").performClick()
        assertThat(coach).isEqualTo(1)
    }

    @Test
    fun `F07_U2 the craving sheet offers ideas from the coach`() {
        var coach = 0
        compose.setContent {
            KalilTheme { app.kalil.ui.today.SnackContent(500, emptyList(), {}, {}, {}, {}, onAskCoach = { coach++ }) }
        }
        compose.onNodeWithText("Ideas from the coach").performClick()
        assertThat(coach).isEqualTo(1)
    }

    @Test
    fun `F15_U4 steps off - the tile opens the steps part of Workouts, shown first`() {
        var opened: app.kalil.ui.navigation.SettingsSection? = null
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    TodaySamples.lunchtime,
                    {},
                    movement = app.kalil.screenshot.MovementSamples.week.copy(stepsOn = false),
                    onOpenSection = { opened = it },
                )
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
