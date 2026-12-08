package app.kalil.ui.changes

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.MainActivity
import app.kalil.data.repo.WaterRepository
import app.kalil.data.settings.SettingsStore
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * BUG-196 (acceptance #22, F64 interruption): after a configuration change (dark mode, font scale, rotation) the
 * change bar keeps its own sentence — never the generic „בוצע שינוי“.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class BUG196BarAfterRecreateTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var water: WaterRepository

    @Inject lateinit var food: app.kalil.data.repo.FoodRepository

    @get:Rule(order = 1)
    val onboarded = object : ExternalResource() {
        override fun before() {
            androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(
                ApplicationProvider.getApplicationContext(),
            )
            hilt.inject()
            runBlocking {
                settings.setOnboardingDone(true)
                water.add(1500)
            }
        }
    }

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun barText(): String {
        compose.waitUntilAtLeastOneExists(hasTestTag(CHANGE_BAR_TAG), WAIT_MS)
        compose.waitForIdle()
        return compose.onNode(hasTestTag(CHANGE_BAR_TAG)).fetchSemanticsNode().config[SemanticsProperties.PaneTitle]
    }

    @Test
    fun `BUG-196 the bar keeps its sentence after the activity is recreated`() {
        val before = barText()
        assertThat(before).contains("Water")
        compose.activityRule.scenario.recreate() // dark mode / font scale / rotation
        assertThat(barText()).isEqualTo(before)
    }

    @Test
    fun `BUG-196 an undone change keeps its sentence after a recreate`() {
        barText()
        compose.onNode(hasTestTag("change_bar_act")).performClick()
        compose.waitUntil(WAIT_MS) { barText().startsWith("Removed") || barText().contains("again") }
        val before = barText()
        compose.activityRule.scenario.recreate()
        assertThat(barText()).isEqualTo(before)
    }

    @Test
    fun `BUG-196 a two-item add keeps its sentence after a recreate`() {
        runBlocking {
            food.log(
                app.kalil.data.repo.LogRequest(
                    app.kalil.core.model.FoodSource.MANUAL,
                    listOf(
                        item("Toast", 120.0),
                        item("Egg", 62.0),
                    ),
                    app.kalil.core.model.MealSlot.SNACK,
                ),
            )
        }
        compose.waitUntil(WAIT_MS) { barText().contains("2") }
        val before = barText()
        compose.activityRule.scenario.recreate()
        assertThat(barText()).isEqualTo(before)
    }

    @Test
    fun `BUG-196 the bar keeps its sentence after a switch to dark mode`() {
        val before = barText()
        org.robolectric.RuntimeEnvironment.setQualifiers("+night")
        compose.activityRule.scenario.recreate()
        assertThat(barText()).isEqualTo(before)
    }

    @Test
    fun `BUG-196 the bar keeps its sentence after a font scale change`() {
        val before = barText()
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        compose.activityRule.scenario.recreate()
        assertThat(barText()).isEqualTo(before)
    }

    private fun item(name: String, kcal: Double) =
        app.kalil.data.repo.NewItem(name, null, kcal, 4.0, 20.0, 2.0, app.kalil.core.model.ItemOrigin.MANUAL)

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
