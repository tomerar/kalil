package app.kalil.ui.med

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.day.DayStateKind
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.Severity
import app.kalil.core.med.Symptom
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.ProfileRepository
import app.kalil.med.LowIntakeLine
import app.kalil.med.MedDraft
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 016 T733 (FR-MA01, FR-MA89, FR-MA90, A-2; SC-MA1): with the module on — a dose DUE today, protein behind, vomiting
 * logged and a low day — Today, the water sheet, the Water area and the close-day sheet show exactly what they show
 * with it off. Replaces the 1.9.6 Today card tests (F47DoseCardTest, D1104MedAreaCardTest): the marks they drove
 * now live in the area (T730b, T731). TestDb: Saturday 2026-11-07 13:00 Bangkok. Invented names only.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T733TodayWithoutMedTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val days by lazy { DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock) }
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val hour = 60 * 60_000L
    private val today = "2026-11-07"

    @After fun close() = rig.close()

    private fun until(check: () -> Boolean) =
        compose.eventually(timeoutMs = 30_000) { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag), true).fetchSemanticsNodes().isNotEmpty()

    private fun textShown(text: String) =
        compose.onAllNodes(hasText(text, substring = true), true).fetchSemanticsNodes().isNotEmpty()

    private fun profile() = runBlocking {
        val now = rig.t.clock.millis()
        ProfileRepository(rig.t.db.profileDao(), rig.t.dayClock).save(
            ProfileEntity(
                createdAt = now,
                updatedAt = now,
                sex = Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                manualTargetKcal = 2000,
                proteinTargetG = 140,
            ),
        )
    }

    private fun eat(name: String, kcal: Double, protein: Double, slot: MealSlot) = runBlocking {
        rig.food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(NewItem(name, null, kcal, protein, 0.0, 0.0, ItemOrigin.MANUAL)),
                slot,
            ),
        )
    }

    /** Every module part that 1.9.6 put on home has data behind it: a Saturday 14:00 dose (DUE now), vomiting today. */
    private fun everything() = runBlocking {
        rig.med.setEnabled(true)
        rig.med.saveMedication(
            MedDraft("Example injection", MedForm.INJECTION, MedSchedule.WEEKLY, 6, 14 * 60, "as prescribed"),
        )
        rig.med.logSymptom(Symptom.VOMITING, Severity.MILD, day = today)
    }

    /** The words that 1.9.6 showed on home for the module, in English. */
    private val medWords by lazy {
        listOf(
            "Example injection",
            ctx.getString(R.string.med_fluids_line),
            ctx.getString(R.string.med_low_day),
            "— start with protein",
        )
    }

    private val medTags = listOf("med_card", "protein_gap", "med_fluids", "drinks_fluids", "med_low_intake")

    private fun assertNoMedication() {
        compose.waitForIdle()
        medTags.forEach { assertThat(shown(it)).isFalse() }
        medWords.forEach { assertThat(textShown(it)).isFalse() }
    }

    private fun image() = compose.onRoot().captureToImage().asAndroidBitmap()

    @Test
    fun `F46_E2 F97_E1 SC-MA1 FR-MA01 Today with the module on is pixel for pixel Today with it off`() {
        profile()
        everything()
        runBlocking { rig.med.setEnabled(false) }
        compose.setContent { rig.Today() }
        until { rig.screenLoaded() }
        compose.waitForIdle()
        val off = image()
        val nextOff = rig.vm.state.value.nextAction
        runBlocking { rig.med.setEnabled(true) }
        until { runBlocking { rig.med.observeSettings().first()?.enabled == true } }
        compose.waitForIdle()
        assertNoMedication()
        assertThat(image().sameAs(off)).isTrue()
        // NC-8 (a), kept: the module is never a next step.
        assertThat(rig.vm.state.value.nextAction).isEqualTo(nextOff)
    }

    @Test
    fun `SC-MA1 A-2 the Water area with vomiting logged today - no fluids line, the goal unchanged`() {
        profile()
        everything()
        val goal = runBlocking { rig.t.db.profileDao().get()!!.waterGoalMl }
        compose.setContent {
            app.kalil.ui.theme.KalilTheme {
                app.kalil.ui.areas.WaterAreaRoute(onBack = {}, onOpenChanges = {}, viewModel = rig.vm)
            }
        }
        until { rig.screenLoaded() }
        assertNoMedication()
        assertThat(runBlocking { rig.t.db.profileDao().get()!!.waterGoalMl }).isEqualTo(goal)
        // The line itself now lives in the feel sheet (FR-MA85): the area's data still has it.
        val watch = rig.watchFeel()
        until { rig.feelVm.ui.value.fluids }
        watch.cancel()
    }

    @Test
    fun `SC-MA1 FR-MA90 a low finished day - no line on Today or in the close-day sheet, the area has it`() {
        profile()
        everything()
        eat("Small lunch", 400.0, 20.0, MealSlot.LUNCH)
        eat("Small dinner", 300.0, 15.0, MealSlot.DINNER)
        runBlocking { days.skip(today, setOf(MealSlot.BREAKFAST, MealSlot.SNACK)) }
        rig.t.advance(8 * hour) // 21:00
        compose.setContent { rig.TodayWithCloseDay() }
        until { rig.screenLoaded() }
        assertNoMedication()
        compose.scrollTo("Close the day")
        compose.onAllNodes(hasText("Close the day"))[0]
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        until { textShown("All logged") }
        assertNoMedication()
        // FR-MA90: the same rule, under the area's hero.
        rig.feelVm.refresh()
        val watch = rig.watchFeel()
        until { rig.feelVm.ui.value.lowIntake == LowIntakeLine.DAY }
        watch.cancel()
    }

    @Test
    fun `F46_E2 F97_E1 SC-MA1 nothing on home reads the module - Today, Water, Food, Progress, widgets, story`() {
        val roots = listOf("ui/today", "ui/food", "ui/progress", "ui/story", "widget")
            .map { File("src/main/kotlin/app/kalil/$it") }
        assertThat(roots.all { it.isDirectory }).isTrue()
        val banned = listOf(
            "MedCardViewModel",
            "MedFeelViewModel",
            "MedAreaViewModel",
            "ProteinGapChips",
            "LowIntakeText",
            "LowIntakeHeader",
            "med_fluids_line",
            "med_protein_first",
            "ModuleEntry.FLUIDS_LINE",
            "ModuleEntry.PROTEIN_FIRST",
            "ModuleEntry.TODAY_CARD",
            "app.kalil.med.",
        )
        roots.flatMap { r -> r.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }.forEach { f ->
            val text = f.readText()
            banned.forEach { com.google.common.truth.Truth.assertWithMessage(f.path).that(text).doesNotContain(it) }
        }
        // The Water area (in the shared areas file) reads no medication either.
        val areas = File("src/main/kotlin/app/kalil/ui/areas/AreaScreens.kt").readText()
        listOf("MedCardViewModel", "med_fluids_line", "FLUIDS_LINE").forEach { assertThat(areas).doesNotContain(it) }
    }

    @Test
    fun `A-2 the global What's new carries no medication line - the area has its own one-time line`() {
        listOf("en", "iw").forEach { lang ->
            val cfg = android.content.res.Configuration(ctx.resources.configuration)
            cfg.setLocale(java.util.Locale.forLanguageTag(lang))
            val res = ctx.createConfigurationContext(cfg).resources
            assertThat(res.getStringArray(R.array.whats_new_items_med).toList()).isEmpty()
            assertThat(res.getString(R.string.medx_area_new)).isNotEmpty()
        }
    }

    @Test
    fun `F46_B1 module on, then off after data - home stays the same and nothing is deleted`() {
        profile()
        everything()
        compose.setContent { rig.Today() }
        until { rig.screenLoaded() }
        assertNoMedication()
        runBlocking { rig.med.setEnabled(false) }
        compose.waitForIdle()
        assertNoMedication()
        assertThat(runBlocking { rig.med.medications() }.map { it.name }).containsExactly("Example injection")
        assertThat(runBlocking { rig.med.sideEffectsSince(today) }).hasSize(1)
        // A day already counted as low stays a rule of the area, never of home.
        runBlocking { days.setState(today, DayStateKind.COMPLETE) }
        compose.waitForIdle()
        assertNoMedication()
    }
}
