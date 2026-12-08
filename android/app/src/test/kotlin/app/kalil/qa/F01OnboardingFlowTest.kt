package app.kalil.qa

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.MainActivity
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.target.Bmr
import app.kalil.core.target.SafeTarget
import app.kalil.core.target.Sex
import app.kalil.core.target.TargetCalculator
import app.kalil.core.target.TargetInput
import app.kalil.ui.clickOnScreen
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

/**
 * F01 First launch & onboarding (qa-flows.md), end to end on the real app: fresh install →
 * Welcome/Restore → Start fresh → folder → profile → goal → reminders → Today. The system folder
 * picker is answered through Robolectric (OK with a tree URI, or cancelled).
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = app.kalil.KalilApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class F01OnboardingFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val treeUri = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FKalil")

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = WAIT_MS)

    /** 013 A-5: the safety step after the goal — the default „None of these“, then Continue (nothing stored). */
    private fun passSafetyCheck() {
        waitFor("Does any of these apply to you?")
        tap("Continue")
    }

    /**
     * BUG-111: a step can still grow after it appears (Your day loads its meal list from the database), pushing the
     * button back under the fold after it was scrolled into view; the click then landed on a clipped 0×0 node and the
     * step never advanced. Scroll until the button is really on screen, then click.
     */
    private fun tap(text: String) {
        compose.waitUntil(WAIT_MS) {
            runCatching {
                compose.onNodeWithText(text).scrolled().fetchSemanticsNode().boundsInRoot.isEmpty.not()
            }.getOrDefault(false)
        }
        compose.onNodeWithText(text).scrolled().performClick()
    }

    /** Scrolls the node into view when it sits in a scrolling column (not every step scrolls). */
    private fun SemanticsNodeInteraction.scrolled() = apply { runCatching { performScrollTo() } }

    private fun field(label: String): SemanticsNodeInteraction =
        compose.onNode(hasSetTextAction() and hasText(label, substring = true))

    private fun type(label: String, value: String) = field(label).scrolled().performTextReplacement(value)

    /** Answers the pending system folder picker (OpenDocumentTree). */
    private fun answerFolderPicker(uri: Uri?) {
        compose.runOnUiThread {
            val shadow = shadowOf(compose.activity)
            val request = shadow.peekNextStartedActivityForResult()
            assertThat(request.intent.action).isEqualTo(Intent.ACTION_OPEN_DOCUMENT_TREE)
            if (uri == null) {
                shadow.receiveResult(request.intent, Activity.RESULT_CANCELED, null)
            } else {
                shadow.receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(uri))
            }
        }
        compose.waitForIdle()
    }

    private fun startFreshAndPickFolder() {
        waitFor("Start")
        tap("Start")
        waitFor("Choose a backup folder")
        tap("Choose folder")
        answerFolderPicker(treeUri)
        waitFor("Chosen: Documents/Kalil ✓")
        tap("Continue")
        waitFor("About you")
    }

    private fun fillProfile(year: String = "1988", height: String = "178", weight: String = "92") {
        type("Birth year", year)
        type("Height (cm)", height)
        type("Weight today (kg)", weight)
    }

    private fun fmt(n: Int) = NumberFormat.getNumberInstance(Locale.ENGLISH).format(n)

    private fun expectedTarget(goal: Double = 80.0, pace: Double = 0.5) = TargetCalculator.compute(
        TargetInput(
            Sex.MALE,
            TargetCalculator.ageFrom(1988, LocalDate.now().year),
            178.0,
            92.0,
            TargetCalculator.DEFAULT_ACTIVITY, // 013 FR-C02: an untouched choice is SEDENTARY now (was LIGHT)
            goal,
            pace,
            // 010 FR-L20: a new profile's floor is max(1,200, BMR) rounded to 50 — with the 013 SEDENTARY default
            // this owner-like profile sits on it (1,850), so the expectation uses the same floor as the app.
            calorieFloorKcal = SafeTarget.defaultFloor(
                Bmr.mifflinStJeor(Sex.MALE, 92.0, 178.0, TargetCalculator.ageFrom(1988, LocalDate.now().year)),
            ),
        ),
    ).targetKcal

    @Test
    fun `F01_G1 fresh install - start fresh, folder, profile, goal, reminders - Today shows the computed target`() {
        // Welcome first: language picker + restore choices, no bottom bar.
        waitFor("Welcome to Kalil")
        compose.onNodeWithText("English").assertIsDisplayed()
        compose.onNodeWithText("עברית").assertIsDisplayed()
        startFreshAndPickFolder()
        fillProfile()
        tap("Continue")
        waitFor("Your goal")
        type("Goal weight (kg)", "80")
        val target = fmt(expectedTarget())
        compose.onNodeWithText(target).performScrollTo().assertIsDisplayed() // live preview
        tap("Start using Kalil")
        passSafetyCheck() // 013 A-5: the safety step sits between the goal and „Your day“
        waitFor("Your day") // A8: wake-up, sleep (→ quiet hours) and meal times
        tap("Continue")
        waitFor("Reminders that actually arrive")
        tap("Skip — reminders might not arrive")
        waitFor("Claude recognizes food for you") // last step (D-52): how food gets in, nothing to set up
        tap("Continue")
        compose.waitUntilAtLeastOneExists(
            hasContentDescription("$target kilocalories left of $target"),
            timeoutMillis = WAIT_MS,
        )
        waitFor("Tip 1 of 3") // first Today: three tips, next to what they explain
        compose.onNodeWithContentDescription("Settings and life mode").assertIsDisplayed()
    }

    @Test
    fun `F01_G2 choosing Hebrew on Welcome - onboarding is Hebrew and RTL, numbers stay LTR`() {
        waitFor("Welcome to Kalil")
        tap("עברית")
        // The choice is stored app-wide; the system then recreates the activity in that locale.
        assertThat(AppCompatDelegate.getApplicationLocales().toLanguageTags()).isAnyOf("iw", "he")
        RuntimeEnvironment.setQualifiers("+iw")
        compose.activityRule.scenario.recreate()
        waitFor("ברוך הבא לקליל")
        var direction = -1
        compose.runOnUiThread { direction = compose.activity.resources.configuration.layoutDirection }
        assertThat(direction).isEqualTo(View.LAYOUT_DIRECTION_RTL)
        tap("התחל")
        waitFor("בחר תיקיית גיבוי")
        tap("בחר תיקייה")
        answerFolderPicker(treeUri)
        waitFor("נבחרה: Documents/Kalil ✓")
        tap("המשך")
        waitFor("קצת עליך")
        type("שנת לידה", "1988")
        type("גובה (ס״מ)", "178")
        type("המשקל היום (ק״ג)", "92")
        tap("המשך")
        waitFor("היעד שלך")
        // Numbers inside Hebrew sentences are wrapped LTR (U+202A … U+202C, BidiFormatter).
        val pace = compose.onNode(hasText("קצב:", substring = true)).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text)!!.joinToString { it.text }
        assertThat(pace).contains("\u20660.5\u2069")
    }

    @Test
    fun `F01_B1 folder picker cancelled - cannot continue, explanation shown, retry works`() {
        waitFor("Start")
        tap("Start")
        waitFor("Choose a backup folder")
        tap("Choose folder")
        answerFolderPicker(null)
        compose.onNodeWithText("Continue").assertIsNotEnabled()
        compose.onNodeWithText("so your data survives reinstalls", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Chosen: Documents/Kalil ✓").assertDoesNotExist()
        tap("Choose folder") // retry
        answerFolderPicker(treeUri)
        waitFor("Chosen: Documents/Kalil ✓")
        compose.onNodeWithText("Continue").assertIsEnabled().performClick()
        waitFor("About you")
    }

    @Test
    fun `impossible height and weight - inline validation, stays on the profile step (F01-B2, part)`() {
        startFreshAndPickFolder()
        fillProfile(height = "50", weight = "600")
        tap("Continue")
        compose.onNodeWithText("About you").assertIsDisplayed()
        field("Height (cm)").assertTextContains("Height in cm, between 120 and 230", substring = true)
        field("Weight today (kg)").assertTextContains("Weight in kg, between 25 and 350", substring = true)
        compose.onNodeWithText("Your goal").assertDoesNotExist()
        // Fixing the typos lets the owner continue.
        type("Height (cm)", "178")
        type("Weight today (kg)", "92")
        tap("Continue")
        waitFor("Your goal")
    }

    @Test
    fun `F01_E1 pace slider past max - capped at 1 percent a week, target never below the body floor (FR-L20)`() {
        startFreshAndPickFolder()
        // A small, older, sedentary owner: even the max pace must not undercut the floor.
        type("Birth year", "1960")
        type("Height (cm)", "160")
        type("Weight today (kg)", "60")
        compose.onNodeWithText("Sedentary — desk work, driving, little walking").performScrollTo().performClick()
        tap("Continue")
        waitFor("Your goal")
        type("Goal weight (kg)", "50")
        compose.onNode(hasSetProgressAction()).performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(5f) }
        compose.onNodeWithText("Pace: 0.6 kg per week", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Up to 0.6 kg/week (1% of your weight)").assertIsDisplayed()
        // 010 D-91: a new profile's floor is max(1,200, BMR) rounded to 50 — here BMR 1,275 → 1,300.
        compose.onNodeWithText("1,300").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kept at a safe level", substring = true).assertIsDisplayed()
    }

    @Test
    fun `F01_E2 manual target 1,200 - floored to the per-body 1,850 with an explanation, Today uses 1,850`() {
        startFreshAndPickFolder()
        fillProfile()
        tap("Continue")
        waitFor("Your goal")
        type("Goal weight (kg)", "80")
        tap("Use my own target (e.g. from a dietitian)")
        type("Daily target", "1200")
        // 010 D-91: this profile's floor is BMR 1,847.5 rounded to 50 = 1,850 (new profiles only, A-8).
        compose.onNodeWithText("1,850").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kept at a safe level", substring = true).assertIsDisplayed()
        tap("Start using Kalil")
        passSafetyCheck() // 013 A-5: the safety step sits between the goal and „Your day“
        waitFor("Your day")
        tap("Continue")
        waitFor("Reminders that actually arrive")
        tap("Skip — reminders might not arrive")
        waitFor("Claude recognizes food for you") // last step (D-52): how food gets in, nothing to set up
        tap("Continue")
        compose.waitUntilAtLeastOneExists(
            hasContentDescription("1,850 kilocalories left of 1,850"),
            timeoutMillis = WAIT_MS,
        )
    }

    @Test
    fun `F01_B3 notifications denied - onboarding continues, Settings shows reminders off with a fix`() {
        startFreshAndPickFolder()
        fillProfile()
        tap("Continue")
        waitFor("Your goal")
        type("Goal weight (kg)", "80")
        tap("Start using Kalil")
        passSafetyCheck() // 013 A-5: the safety step sits between the goal and „Your day“
        waitFor("Your day")
        tap("Continue")
        waitFor("Reminders that actually arrive")
        // Robolectric: POST_NOTIFICATIONS is not granted (= the owner denied it).
        compose.onNodeWithText("So water and meal reminders show up on your screen.").assertIsDisplayed()
        compose.onNodeWithText("Allow notifications").assertIsDisplayed()
        tap("Skip — reminders might not arrive")
        waitFor("Claude recognizes food for you") // last step (D-52): how food gets in, nothing to set up
        tap("Continue")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Settings and life mode"), timeoutMillis = WAIT_MS)
        compose.onNodeWithContentDescription("Settings and life mode").performClick() // avatar → menu
        compose.onNodeWithText("Settings").performClick()
        waitFor("Settings")
        // 003 FR-E11: six places with their state; Reminders shows how many are on.
        waitFor("Reminders")
        tap("Reminders")
        compose.onNodeWithText(
            "So water and meal reminders show up on your screen.",
        ).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Allow notifications").performScrollTo().assertIsDisplayed().assertIsEnabled()
    }

    /** The activity's own words (they follow the language he picked on Welcome). */
    private fun str(id: Int, vararg args: Any): String = compose.activity.getString(id, *args)

    /** Typed one character at a time (the 1.0.1 lesson), into an empty field. */
    private fun typeChars(label: String, value: String) {
        field(label).scrolled().performTextClearance()
        value.forEach { field(label).performTextInput(it.toString()) }
    }

    /**
     * QA-23 (J1 failed once in a full run at the card's `assertExists`, right after the scroll to it): home is a lazy
     * list fed by several flows; one that arrives late (the first-run tips, a banner, the status line) changes the
     * items above, and the card the test had just scrolled to left composition before the next check. Scroll and look
     * in one step, until the list has settled with exactly one such node composed — the same check, never weaker.
     */
    private fun scrollHomeTo(m: SemanticsMatcher) {
        compose.waitUntil(WAIT_MS) {
            runCatching { compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(m) }.isSuccess &&
                compose.onAllNodes(m).fetchSemanticsNodes().size == 1
        }
    }

    /**
     * J1: a fresh install with no Claude app, GitHub never touched and notifications denied at Android's dialog — from
     * Welcome to the 1.9 home, in [hebrew] or English. Home: the hero with the computed target, the area cards, no "+"
     * (it lives in Food), a status line whose sheet says reminders can't reach him with its fix; More has no Claude
     * row. The database: one profile with what he typed, one target, no food, no change in the journal, no water alarm.
     */
    private fun firstRun(hebrew: Boolean) {
        val application = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(application).denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        waitFor(str(app.kalil.R.string.onb_welcome_title))
        if (hebrew) {
            tap("עברית")
            RuntimeEnvironment.setQualifiers("+iw")
            compose.activityRule.scenario.recreate()
            waitFor("ברוך הבא לקליל")
        }
        tap(str(app.kalil.R.string.onb_start_fresh))
        waitFor(str(app.kalil.R.string.onb_folder_pick))
        tap(str(app.kalil.R.string.onb_folder_pick))
        answerFolderPicker(treeUri)
        waitFor(str(app.kalil.R.string.onb_folder_chosen_named, "Documents/Kalil"))
        tap(str(app.kalil.R.string.action_continue))
        waitFor(str(app.kalil.R.string.setup_profile_title))
        typeChars(str(app.kalil.R.string.setup_birth_year), "1988")
        typeChars(str(app.kalil.R.string.setup_height), "178")
        typeChars(str(app.kalil.R.string.setup_weight), "92")
        tap(str(app.kalil.R.string.action_continue))
        waitFor(str(app.kalil.R.string.setup_goal_title))
        typeChars(str(app.kalil.R.string.setup_goal_weight), "80")
        tap(str(app.kalil.R.string.setup_finish))
        waitFor(str(app.kalil.R.string.safety_q)) // 013 A-5: the safety step, default „none“
        tap(str(app.kalil.R.string.safety_continue))
        waitFor(str(app.kalil.R.string.onb_day_title))
        tap(str(app.kalil.R.string.action_continue))
        waitFor(str(app.kalil.R.string.onb_reminders_title))
        // „אפשר התראות“ → Android's dialog → he denies it
        tap(str(app.kalil.R.string.onb_notifications_allow))
        compose.runOnUiThread {
            val asked = shadowOf(compose.activity).lastRequestedPermission
            assertThat(asked.requestedPermissions).asList().contains(android.Manifest.permission.POST_NOTIFICATIONS)
            compose.activity.onRequestPermissionsResult(
                asked.requestCode,
                asked.requestedPermissions,
                IntArray(asked.requestedPermissions.size) { android.content.pm.PackageManager.PERMISSION_DENIED },
            )
        }
        compose.waitForIdle()
        tap(str(app.kalil.R.string.onb_reminders_later))
        waitFor(str(app.kalil.R.string.onb_claude_title))
        tap(str(app.kalil.R.string.action_continue))
        // The 1.9 home
        val target = expectedTarget()
        // „נשארו 1,990 קילוקלוריות מתוך 1,990“: the hero says the target he was promised, in his language (numbers
        // in LTR isolates inside Hebrew, so they're matched without the bidi marks).
        val hero = SemanticsMatcher("hero says $target") { n ->
            n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any {
                it.filterNot { c -> c in "\u200e\u200f\u202a\u202b\u202c\u2066\u2067\u2068\u2069" } ==
                    str(app.kalil.R.string.today_ring_cd, fmt(target), fmt(target))
            }
        }
        compose.waitUntilAtLeastOneExists(hero, timeoutMillis = WAIT_MS)
        listOf(
            app.kalil.R.string.area_food,
            app.kalil.R.string.area_water,
            app.kalil.R.string.area_weight,
        ).forEach {
            // QA-21: home is a lazy list — in a meal window („Breakfast time“ card) the area cards start below the
            // fold and are not composed yet, so each is scrolled to before it is checked (failed 08:14 UTC).
            scrollHomeTo(hasContentDescription(str(it) + ",", substring = true))
        }
        // 014 D-109 (replaces 1.9's "home has no „+“"): the frame's one „+“ is on every tab, home included — once.
        compose.onAllNodes(hasContentDescription(str(app.kalil.R.string.capture_open_menu))).assertCountEquals(1)
        // The status line sits below the area cards in home's lazy list: scroll the list to it.
        scrollHomeTo(androidx.compose.ui.test.hasTestTag(app.kalil.ui.today.STATUS_LINE_TAG))
        compose.onNodeWithTag(app.kalil.ui.today.STATUS_LINE_TAG).clickOnScreen()
        waitFor(str(app.kalil.R.string.reminders_blocked_banner))
        compose.onNodeWithText(str(app.kalil.R.string.action_fix)).assertExists()
        Espresso.pressBack() // the sheet
        compose.waitUntilDoesNotExist(hasText(str(app.kalil.R.string.reminders_blocked_banner)), WAIT_MS)
        compose.onNode(hasText(str(app.kalil.R.string.nav_more)) and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(
            androidx.compose.ui.test.hasTestTag(app.kalil.ui.more.moreTag(app.kalil.ui.more.MoreItem.SETTINGS)),
            WAIT_MS,
        )
        compose.onNodeWithTag(app.kalil.ui.more.moreTag(app.kalil.ui.more.MoreItem.CLAUDE)).assertDoesNotExist()
        // What was saved
        val db = app.kalil.data.KalilDatabaseFactory.create(application)
        try {
            kotlinx.coroutines.runBlocking {
                val profile = db.profileDao().all().single()
                assertThat(profile.birthYear).isEqualTo(1988)
                assertThat(profile.heightCm).isEqualTo(178.0)
                assertThat(profile.goalWeightKg).isEqualTo(80.0)
                assertThat(profile.manualTargetKcal).isNull() // the target is computed from what he typed
                assertThat(profile.paceKgPerWeek).isEqualTo(0.5)
                assertThat(db.foodEntryDao().all()).isEmpty()
                // The one change is the first weigh-in he typed (FR-H40: every write is journaled; WhatMoved A-16).
                assertThat(db.weightEntryDao().all().map { it.kg }).containsExactly(92.0)
                val journal = db.journalGroups()
                assertThat(journal.map { Triple(it.kind, it.area, it.source) })
                    .containsExactly(Triple(Kind.ADD, Area.WEIGHT, Source.APP))
            }
        } finally {
            db.close()
        }
        assertThat(FakeAlarms.keys()).doesNotContainKey("WATER")
    }

    @Test
    fun `J1 F20_M1 F01_G1 F01_B3 no Claude or GitHub, notifications denied - 1_9 home, one weigh-in journaled`() =
        firstRun(hebrew = false)

    @Test
    fun `J1 F01_M1 F01_G2 F01_B3 first run in Hebrew, no Claude, no GitHub, notifications denied - the 1_9 home`() =
        firstRun(hebrew = true)

    private fun hasSetProgressAction() = androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
        SemanticsActions.SetProgress,
    )

    private companion object {
        const val WAIT_MS = 10_000L
    }

    @Test
    fun `F01_R1 back navigation through every step keeps the entered values`() {
        startFreshAndPickFolder()
        fillProfile()
        tap("Continue")
        waitFor("Your goal")
        type("Goal weight (kg)", "80")
        // In-app Back from the goal step → profile with values.
        tap("Back")
        waitFor("About you")
        field("Birth year").assertTextContains("1988")
        field("Weight today (kg)").assertTextContains("92")
        // System back to the folder step and the Welcome screen, then forward again.
        Espresso.pressBack()
        waitFor("Choose a backup folder")
        compose.onNodeWithText("Chosen: Documents/Kalil ✓").assertIsDisplayed()
        Espresso.pressBack()
        waitFor("Start")
        tap("Start")
        waitFor("Chosen: Documents/Kalil ✓")
        tap("Continue")
        waitFor("About you")
        field("Birth year").assertTextContains("1988")
        field("Height (cm)").assertTextContains("178")
        field("Weight today (kg)").assertTextContains("92")
        tap("Continue")
        waitFor("Your goal")
        field("Goal weight (kg)").assertTextContains("80")
    }

    @Test
    fun `F01_I1 process death on the goal step - resumes on the goal step with the entered values`() {
        startFreshAndPickFolder()
        fillProfile()
        tap("Continue")
        waitFor("Your goal")
        type("Goal weight (kg)", "80")
        // Process death: saved state survives, every ViewModel does not.
        compose.activityRule.scenario.onActivity { it.viewModelStore.clear() }
        compose.activityRule.scenario.recreate()
        waitFor("Your goal")
        field("Goal weight (kg)").assertTextContains("80")
        tap("Back")
        waitFor("About you")
        field("Birth year").assertTextContains("1988")
        field("Weight today (kg)").assertTextContains("92")
    }

    @Test
    fun `F01_B2 goal above the current weight for a loss goal - inline validation, nothing saved`() {
        startFreshAndPickFolder()
        fillProfile() // 92 kg today
        tap("Continue")
        waitFor("Your goal")
        type("Goal weight (kg)", "95")
        tap("Start using Kalil")
        compose.waitForIdle()
        field("Goal weight (kg)").assertTextContains("Your goal should be below today's weight", substring = true)
        compose.onNodeWithText("Reminders that actually arrive").assertDoesNotExist()
    }
}
