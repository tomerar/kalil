package app.kalil.ui.med

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.closeday.dismissOpenSheet
import app.kalil.core.day.DayStateKind
import app.kalil.core.med.ModuleEntry
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.SnapRequest
import app.kalil.med.LowIntakeLine
import app.kalil.ui.eventually
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 009 T570 (FR-RX20…RX24; A-9, NC-5 (a)): the protein chips, the first-meal hint and the low-intake lines on Today and
 * in the close-day sheet. TestDb: Saturday 2026-11-07 13:00 Bangkok; target 2,000 kcal, floor 1,500 (the line under
 * 900), protein 140 g; windows 08:00–09:30, 12:30–14:00, 16:30–17:30, 19:00–20:30. Invented food names only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F49ProteinLowIntakeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val days by lazy { DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock) }
    private val hour = 60 * 60_000L
    private val today = "2026-11-07"

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun shown(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun shownText(t: String, sub: Boolean = false) =
        compose.onAllNodes(hasText(t, substring = sub)).fetchSemanticsNodes().isNotEmpty()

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

    /** One of his foods (per serving), logged [times] on earlier days (uses in 28 days). */
    private fun ownFood(id: String, name: String, protein: Double, kcal: Double, times: Int = 2) = runBlocking {
        val now = rig.t.clock.millis()
        rig.t.db.libraryFoodDao().upsert(
            LibraryFoodEntity(
                id,
                now,
                now,
                name = name,
                kcalPerServing = kcal,
                proteinG = protein,
                carbsG = 0.0,
                fatG = 0.0,
            ),
        )
        repeat(times) { i ->
            eat(name, kcal, protein, MealSlot.LUNCH, day = "2026-11-0${5 - i}", foodId = id)
        }
    }

    private fun eat(
        name: String,
        kcal: Double,
        protein: Double,
        slot: MealSlot,
        day: String? = null,
        foodId: String? = null,
    ) = runBlocking {
        rig.food.log(
            LogRequest(
                FoodSource.MANUAL,
                listOf(NewItem(name, null, kcal, protein, 0.0, 0.0, ItemOrigin.MANUAL, libraryFoodId = foodId)),
                slot,
                day = day,
            ),
        )
    }

    private fun moduleOn() = runBlocking { rig.med.setEnabled(true) }

    /** Today (with the close-day sheet) as TodayRoute wires it; [med] = the module's slots. */
    private fun show(med: Boolean = true) {
        profile()
        if (med) moduleOn()
        rig.withMed = med
        compose.setContent { rig.TodayWithCloseDay() }
        until { !rig.vm.state.value.loading }
    }

    private fun scrollToTag(tag: String) = until {
        runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag)) }.isSuccess
    }

    private fun threeOwnFoods() {
        ownFood("f-yog", "Example yogurt", 20.0, 150.0)
        ownFood("f-tuna", "Example tuna", 25.0, 120.0)
        ownFood("f-egg", "Example eggs", 12.0, 140.0)
        ownFood("f-once", "Example shake", 30.0, 200.0, times = 1) // used once: never a chip
    }

    @Test
    fun `F49_G1 15-30 protein behind - the missing line and three of his foods, a chip logs in 1 tap with Undo`() {
        threeOwnFoods()
        eat("Lunch", 500.0, 30.0, MealSlot.LUNCH)
        rig.t.advance(2 * hour + 30 * 60_000L) // 15:30: breakfast and lunch over, pace 70 g, eaten 30 g
        show()
        until { shown("protein_gap") }
        assertThat(shownText("110 g more protein today")).isTrue()
        listOf("f-tuna", "f-yog", "f-egg").forEach { assertThat(shown("protein_chip_$it")).isTrue() }
        assertThat(shown("protein_chip_f-once")).isFalse()
        // U1: TalkBack reads the name and the protein; the click label is „Log“.
        assertThat(
            compose.onAllNodes(hasContentDescription(", 25 g protein", substring = true))
                .fetchSemanticsNodes(),
        ).isNotEmpty()
        val before = rig.live().size
        rig.taps = 0
        with(rig) { compose.onNodeWithTagSafe("protein_chip_f-tuna").tap() }
        until { rig.live().size == before + 1 }
        val logged = rig.live().first { e -> e.items.any { it.name == "Example tuna" } }
        val slot = runBlocking { rig.food.slotAt(rig.t.clock.millis()) }
        assertThat(logged.entry.mealSlot).isEqualTo(slot)
        assertThat(logged.items.single().proteinG).isEqualTo(25.0)
        assertThat(rig.taps).isEqualTo(1)
        until { rig.lastUndo() != null } // Today's snackbar offers Undo
        until { !shown("protein_chip_f-tuna") || rig.vm.state.value.proteinG == 55 } // the chips recompute
    }

    @Test
    fun `F49_R1 Undo of a chip log - no entry, the chips come back`() {
        threeOwnFoods()
        rig.t.advance(2 * hour + 30 * 60_000L)
        show()
        until { shown("protein_chip_f-tuna") }
        compose.onNodeWithTagSafe("protein_chip_f-tuna").performSemanticsAction(SemanticsActions.OnClick)
        until { rig.live().any { e -> e.items.any { it.name == "Example tuna" } } }
        until { rig.lastUndo() != null }
        val undo = rig.lastUndo()!!
        rig.vm.undo(undo)
        until { rig.live().none { e -> e.items.any { it.name == "Example tuna" } } }
        until { shown("protein_chip_f-tuna") }
    }

    @Test
    fun `F49_B1 at 16-00 with kcal already above target - no chips`() {
        threeOwnFoods()
        eat("Big lunch", 2100.0, 20.0, MealSlot.LUNCH)
        rig.t.advance(3 * hour)
        show()
        until { rig.vm.state.value.energy.eatenKcal == 2100 }
        compose.waitForIdle()
        assertThat(shown("protein_gap")).isFalse()
    }

    @Test
    fun `F49_M1 one own food - one own chip and two bank basics marked from the bank, a dismissed one never`() {
        ownFood("f-yog", "Example yogurt", 20.0, 150.0)
        ownFood("f-skip", "Example cheese", 40.0, 200.0)
        runBlocking { rig.local.setDismissed("f-skip", true) }
        rig.t.advance(2 * hour + 30 * 60_000L)
        show()
        until { shown("protein_gap") }
        assertThat(shown("protein_chip_f-yog")).isTrue()
        assertThat(shown("protein_chip_f-skip")).isFalse()
        val bank = compose.onAllNodes(hasContentDescription(", from the food bank", substring = true))
            .fetchSemanticsNodes()
        assertThat(bank).hasSize(2)
    }

    @Test
    fun `F49_E2 first-meal hint before anything is logged, gone after the first log, the targets unchanged`() {
        show()
        until { shownText("— start with protein", sub = true) }
        val target = rig.vm.state.value.energy.targetKcal
        val protein = rig.vm.state.value.proteinTargetG
        eat("Breakfast", 300.0, 15.0, MealSlot.BREAKFAST)
        until { !shownText("— start with protein", sub = true) }
        assertThat(rig.vm.state.value.energy.targetKcal).isEqualTo(target)
        assertThat(rig.vm.state.value.proteinTargetG).isEqualTo(protein)
    }

    @Test
    fun `F46_M1 module off - the 1-7-0 hero and close-day header, no chips, no hint, no line`() {
        threeOwnFoods()
        eat("Small", 400.0, 10.0, MealSlot.LUNCH)
        rig.t.advance(8 * hour) // 21:00
        runBlocking {
            days.skip(today, setOf(MealSlot.BREAKFAST, MealSlot.SNACK, MealSlot.DINNER))
        }
        show(med = false)
        compose.waitForIdle()
        assertThat(shown("protein_gap")).isFalse()
        assertThat(shownText("— start with protein", sub = true)).isFalse()
        assertThat(shown("med_low_intake")).isFalse()
        // 014 T666 (A-3): protein is the hero's protein ring, read as one sentence (the 1.7.0 line's numbers).
        assertThat(
            compose.onAllNodes(hasContentDescription("Protein 10 of 140 grams")).fetchSemanticsNodes(),
        ).hasSize(1)
    }

    /** 21:00, 700 kcal counted, every meal answered: the day line on Today's card and in the close-day header. */
    @Test
    fun `F49_G2 21-00 under the threshold on a finished day - the line on Today and in the close-day header`() {
        eat("Small lunch", 400.0, 20.0, MealSlot.LUNCH)
        eat("Small dinner", 300.0, 15.0, MealSlot.DINNER)
        runBlocking { days.skip(today, setOf(MealSlot.BREAKFAST, MealSlot.SNACK)) }
        rig.t.advance(8 * hour)
        show()
        scrollToTag("med_low_intake")
        assertThat(shownText("You ate little today", sub = true)).isTrue()
        val line = compose.onAllNodes(hasTestTag("med_low_intake")).fetchSemanticsNodes().single()
        // BUG-132: the shown words only — the config's toString carries object hashes („@9007300“),
        // which can contain 900.
        val shownWords = line.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }
        val described = line.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
        val words = (shownWords + described).joinToString(" ")
        assertThat(words).contains("You ate little today")
        listOf("900", "700", "2,000", "great", "well done").forEach { assertThat(words).doesNotContain(it) }
        compose.scrollTo("Close the day")
        compose.onAllNodes(hasText("Close the day"))[0].performSemanticsAction(SemanticsActions.OnClick)
        // The sheet's header (FR-RX23): the line next to the sheet's summary, inside the sheet.
        until {
            compose.onAllNodes(
                hasTestTag("med_low_intake") and
                    androidx.compose.ui.test.hasAnyAncestor(
                        androidx.compose.ui.test.hasAnyDescendant(hasText("All logged")),
                    ),
            ).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `A-9 21-00 with dinner still open - no line on Today or in the header`() {
        eat("Small lunch", 400.0, 20.0, MealSlot.LUNCH)
        runBlocking { days.skip(today, setOf(MealSlot.BREAKFAST, MealSlot.SNACK)) }
        rig.t.advance(8 * hour)
        show()
        scrollToTag("med_feel")
        compose.waitForIdle()
        assertThat(shown("med_low_intake")).isFalse()
        assertThat(runBlocking { rig.care.lowIntakeOn(today) }).isNull()
    }

    @Test
    fun `F49_B2 a pending photo on the day - no line (unknown is not low)`() {
        eat("Small lunch", 400.0, 20.0, MealSlot.LUNCH)
        runBlocking {
            rig.food.snap(SnapRequest("p1", "photos/p1.jpg", MealSlot.DINNER))
            days.skip(today, setOf(MealSlot.BREAKFAST, MealSlot.SNACK))
        }
        rig.t.advance(8 * hour)
        show()
        scrollToTag("med_feel")
        compose.waitForIdle()
        assertThat(shown("med_low_intake")).isFalse()
    }

    @Test
    fun `F49_G2 the next morning - yesterday's line, before the close-day time today's day gets none`() {
        eat("Small lunch", 400.0, 20.0, MealSlot.LUNCH)
        runBlocking { days.setState(today, DayStateKind.COMPLETE) }
        rig.t.advance(20 * hour) // Sunday 09:00
        profile()
        moduleOn()
        assertThat(runBlocking { rig.care.lowIntake() }).isEqualTo(LowIntakeLine.YESTERDAY)
        assertThat(runBlocking { rig.care.lowIntakeOn("2026-11-08") }).isNull()
    }

    @Test
    fun `F49_M2 three low days in seven - the repeated line once, not again for 7 days`() {
        profile()
        listOf("2026-11-03", "2026-11-05", "2026-11-06").forEach { d ->
            eat("Small", 500.0, 20.0, MealSlot.LUNCH, day = d)
            runBlocking { days.setState(d, DayStateKind.COMPLETE) }
        }
        assertThat(runBlocking { rig.care.lowIntake() }).isEqualTo(LowIntakeLine.REPEATED)
        assertThat(runBlocking { rig.care.lowIntake() }).isEqualTo(LowIntakeLine.REPEATED) // the same day: still
        rig.t.advance(24 * hour)
        assertThat(runBlocking { rig.care.lowIntake() }).isNotEqualTo(LowIntakeLine.REPEATED)
        rig.t.advance(6 * 24 * hour) // 7 days on: the three days are out of the window, nothing
        assertThat(runBlocking { rig.care.lowIntake() }).isNull()
    }

    @Test
    fun `F49_E1 a FASTED day - no day line, but it counts toward the 3-of-7 line`() {
        profile()
        runBlocking { days.setState("2026-11-06", DayStateKind.FASTED) }
        assertThat(runBlocking { rig.care.lowIntake() }).isNull() // yesterday fasted: no day line
        listOf("2026-11-03", "2026-11-04").forEach { d ->
            eat("Small", 500.0, 20.0, MealSlot.LUNCH, day = d)
            runBlocking { days.setState(d, DayStateKind.COMPLETE) }
        }
        assertThat(runBlocking { rig.care.lowIntake() }).isEqualTo(LowIntakeLine.REPEATED)
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onNodeWithTagSafe(tag: String) =
        onAllNodes(hasTestTag(tag))[0]

    @Test
    fun `F46_G3 module on - card, chips and the fluids line, off - all gone, on again - all back`() {
        threeOwnFoods()
        rig.t.advance(2 * hour + 30 * 60_000L) // 15:30, protein behind
        runBlocking {
            rig.med.saveMedication(
                app.kalil.med.MedDraft(
                    "Example injection",
                    app.kalil.core.med.MedForm.INJECTION,
                    app.kalil.core.med.MedSchedule.WEEKLY,
                    4,
                    18 * 60,
                    "as prescribed",
                ),
            )
            rig.med.logSymptom(app.kalil.core.med.Symptom.VOMITING, app.kalil.core.med.Severity.MILD, day = today)
        }
        show()
        val parts = listOf("med_card", "protein_gap", "med_fluids")
        parts.forEach { tag -> scrollToTag(tag) }
        runBlocking { rig.med.setEnabled(false) }
        until { parts.none { shown(it) } }
        runBlocking { rig.med.setEnabled(true) }
        parts.forEach { tag -> scrollToTag(tag) }
        assertThat(runBlocking { rig.med.medications() }.map { it.name }).containsExactly("Example injection")
    }

    /**
     * D9-01: the module's Today entry points, walked through [ModuleEntry] (a new entry fails the `when` until it is
     * checked somewhere). With data behind every one of them, on shows them; off (the rows kept) hides them all.
     */
    @Test
    fun `D9-01 module off after data - every Today entry point of the gate is hidden`() {
        threeOwnFoods()
        rig.t.advance(2 * hour + 30 * 60_000L) // 15:30, protein behind
        runBlocking {
            rig.med.saveMedication(
                app.kalil.med.MedDraft(
                    "Example injection",
                    app.kalil.core.med.MedForm.INJECTION,
                    app.kalil.core.med.MedSchedule.WEEKLY,
                    4,
                    18 * 60,
                    "as prescribed",
                    startDay = "2026-10-10", // four weeks in: the week-4 summary offer is due
                ),
            )
            rig.med.logSymptom(app.kalil.core.med.Symptom.VOMITING, app.kalil.core.med.Severity.MILD, day = today)
        }
        show()
        val onToday = ModuleEntry.entries.mapNotNull { e ->
            when (e) {
                ModuleEntry.TODAY_CARD -> "med_card"
                // 011 D11-04: in the Medication area now (F52Week4CardTest), never on home.
                ModuleEntry.SUMMARY_OFFER -> null
                ModuleEntry.PROTEIN_CHIPS -> "protein_gap"
                ModuleEntry.FLUIDS_LINE -> "med_fluids"
                // Checked by the low-intake and hero tests above (F46_M1) with the module off.
                ModuleEntry.LOW_INTAKE_LINE, ModuleEntry.PROTEIN_FIRST -> null
                // Not on Today: F46ModuleSwitchTest (hub), F47DoseReminderTest F46_B1 (nothing armed),
                // F46ModuleStateTest (each one gated in the code, the What's new list).
                ModuleEntry.HUB_PLACE, ModuleEntry.NOTIFICATIONS, ModuleEntry.WALKING_IN_MODULE,
                ModuleEntry.WHATS_NEW_LINE,
                -> null
            }
        }
        onToday.forEach { scrollToTag(it) }
        runBlocking { rig.med.setEnabled(false) }
        until { onToday.none { shown(it) } }
        compose.waitForIdle()
        onToday.forEach { assertThat(shown(it)).isFalse() }
        assertThat(shown("med_low_intake")).isFalse()
        assertThat(shownText("— start with protein", sub = true)).isFalse()
        assertThat(runBlocking { rig.med.medications() }).isNotEmpty() // off hides, never deletes
    }

    @Test
    fun `F49_I1 a chip tap, then a configuration change - one entry, Undo still offered`() {
        threeOwnFoods()
        rig.t.advance(2 * hour + 30 * 60_000L)
        profile()
        moduleOn()
        rig.withMed = true
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        restore.setContent { rig.TodayWithCloseDay() }
        until { shown("protein_chip_f-tuna") }
        compose.onNodeWithTagSafe("protein_chip_f-tuna").performSemanticsAction(SemanticsActions.OnClick)
        until { rig.live().any { e -> e.items.any { it.name == "Example tuna" } } }
        restore.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertThat(rig.live().count { e -> e.items.any { it.name == "Example tuna" } }).isEqualTo(1)
        until { rig.lastUndo() != null }
    }
}
