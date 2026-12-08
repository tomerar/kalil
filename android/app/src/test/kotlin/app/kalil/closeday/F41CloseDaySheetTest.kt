package app.kalil.closeday

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.SkippedSlots
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Sex
import app.kalil.core.today.SlotState
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.SnapRequest
import app.kalil.food.UndoEvent
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.qa.journalGroups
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
import org.robolectric.annotation.GraphicsMode

/**
 * T548 (FR-E03…E09, FR-E12, FR-E26, FR-E33, FR-E35, A-2, A-4, A-5): the close-day sheet on Today. TestDb: Sat
 * 2026-11-07 13:00 Bangkok, default windows (breakfast and lunch started), target 2,000 (no history → the target's
 * sizes: breakfast 350 · 500 · 700, lunch 490 · 700 · 980).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F41CloseDaySheetTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val days by lazy { DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock) }
    private val today = "2026-11-07"

    @After fun close() {
        compose.dismissOpenSheet()
        rig.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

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

    private fun show(food: Boolean = false) {
        profile()
        compose.setContent { rig.TodayWithCloseDay(food = food) }
        until { !rig.vm.state.value.loading }
    }

    private fun node(m: SemanticsMatcher): SemanticsNodeInteraction {
        until { compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
        return compose.onAllNodes(m)[0]
    }

    /** One performed action (P10), by its semantics (the sheet may hold it below the fold). */
    private fun tap(m: SemanticsMatcher) {
        rig.taps++
        node(m).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun text(t: String) = hasText(t)

    /**
     * B41: the sheet's own snackbar Undo. The change bar under Today says „Undo“ too; until the journal's flow
     * re-emits it can still be on an earlier change (the profile, the snapped photo), so `onAllNodes(Undo)[0]` could
     * revert that one instead — gate run 1 failed FR-E08 at „the row comes back“ this way.
     */
    private val sheetUndo = hasText("Undo") and !androidx.compose.ui.test.hasAnyAncestor(
        androidx.compose.ui.test.hasTestTag(app.kalil.ui.changes.CHANGE_BAR_TAG),
    )

    private fun cd(t: String) = hasContentDescription(t)

    /** A TalkBack text with its number's bidi marks removed (Hebrew wraps digits, §11). */
    private fun spoken(t: String) = SemanticsMatcher("spoken $t") { n ->
        n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty()
            .any { d: String -> d.filterNot { c -> c in BIDI } == t }
    }

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    /** The sheet's primary „סגור את היום“ (D8-08: the same words as its heading and Today's footer). */
    private val closeButton = text("Close the day") and !heading and
        androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog()) and
        androidx.compose.ui.test.hasClickAction()

    private fun openSheet() {
        compose.scrollTo("Close the day")
        tap(text("Close the day"))
        node(text("Close the day") and heading)
    }

    private fun exists(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()

    private fun state() = runBlocking { days.get(today) }

    private fun live() = rig.live().filter { it.entry.deletedAt == null }

    private fun minute(at: Long) = LogicalDay.minuteOfDay(at, runBlocking { rig.t.dayClock.stamp() }.tzOffsetMin)

    @Test
    fun `F41_G1 F43_U1 SC-E8 1 the footer opens the sheet - each row in 2 taps, close the day, Today says so, Undo`() {
        show()
        openSheet()
        node(text("Missing: Breakfast, Lunch"))
        // A row = one tap on its size (the footer tap opened the sheet: 2 taps for the first row, P10).
        tap(cd("Regular meal, 700 calories, log"))
        until { live().any { it.entry.mealSlot == MealSlot.LUNCH } }
        assertThat(rig.taps).isEqualTo(2)
        val lunch = live().single { it.entry.mealSlot == MealSlot.LUNCH }
        assertThat(lunch.entry.source).isEqualTo(FoodSource.ESTIMATE)
        assertThat(lunch.items.single().name).isEqualTo("Lunch · regular (estimate)")
        assertThat(lunch.kcal).isEqualTo(700.0)
        assertThat(lunch.entry.loggedAt).isAtMost(rig.t.clock.millis()) // A-2: the window's middle, never after now
        node(text("Logged: Lunch · Regular"))
        node(text("Missing: Breakfast"))
        tap(cd("Regular meal, 500 calories, log"))
        until { live().any { it.entry.mealSlot == MealSlot.BREAKFAST } }
        // A-2: the breakfast answered at 13:00 sits at its window's middle, 08:45.
        assertThat(minute(live().single { it.entry.mealSlot == MealSlot.BREAKFAST }.entry.loggedAt)).isEqualTo(
            8 * 60 + 45,
        )
        node(text("All logged"))
        tap(closeButton)
        until { state()?.state == DayStateKind.COMPLETE }
        until { !exists(text("Close the day") and heading) } // the sheet is gone
        compose.scrollTo("Reopen")
        until { rig.lastUndo() is UndoEvent.DayChanged }
        val undo = rig.lastUndo() as UndoEvent.DayChanged
        runBlocking { rig.food.undo(undo) }
        until { state()?.state == null }
        compose.scrollTo("Close the day")
    }

    /**
     * D07 (owner decision, R3): a skip in the close-day sheet shows its Undo row inside the sheet, and the change bar
     * holds the same change once — never a second Undo surface for it. The sheet's Undo reverts that journal group.
     */
    @Test
    fun `D07 a skip in the sheet - its Undo row in the sheet, the change once on the bar, Undo reverts it`() {
        show()
        openSheet()
        val before = rig.t.db.journalGroups().size
        tap(text("I didn't eat")) // breakfast's row
        until { SkippedSlots.decode(state()?.skippedSlots.orEmpty()) == setOf(MealSlot.BREAKFAST) }
        node(text("Marked: didn't eat Breakfast"))
        until { rig.barOnNewest() }
        val skip = rig.t.db.journalGroups().drop(before).single()
        assertThat(skip.kind).isNotEqualTo(Kind.REVERT)
        assertThat(rig.bar.state.value!!.group.groupId).isEqualTo(skip.groupId) // the bar: this change
        val bars = androidx.compose.ui.test.hasTestTag(app.kalil.ui.changes.CHANGE_BAR_TAG)
        assertThat(compose.onAllNodes(bars).fetchSemanticsNodes().size).isAtMost(1) // once, never twice
        assertThat(compose.onAllNodes(sheetUndo).fetchSemanticsNodes()).hasSize(1) // the sheet's own row
        tap(sheetUndo)
        until { state()?.skippedSlots == "" }
        val after = rig.t.db.journalGroups().drop(before)
        assertThat(after.map { it.kind }).containsExactly(skip.kind, Kind.REVERT).inOrder()
        assertThat(after.last().revertsGroupId).isEqualTo(skip.groupId)
        node(text("Missing: Breakfast, Lunch"))
    }

    @Test
    fun `F41_B4 F41_R1 A-5 no food today - I didn't eat at all - two taps, FASTED, every window skipped, Undo`() {
        show()
        openSheet()
        tap(text("I didn't eat at all today"))
        node(text("The day will count as 0 calories in the target"))
        assertThat(state()).isNull() // nothing before the second, explicit step
        tap(text("Yes, I didn't eat"))
        until { state()?.state == DayStateKind.FASTED }
        assertThat(rig.taps).isEqualTo(3) // the footer + A-5's two
        assertThat(SkippedSlots.decode(state()!!.skippedSlots))
            .containsExactly(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)
        compose.scrollTo("Closed · didn't eat")
        until { rig.lastUndo() is UndoEvent.DayChanged }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { state()?.state == null && state()?.skippedSlots == "" }
    }

    /** T687 F83 I1: the day is closed, then the app is killed — a new Today on the same data still shows it closed. */
    @Test
    fun `F83_I1 close the day, then kill the app - the day is still closed`() {
        show()
        openSheet()
        tap(text("I didn't eat at all today"))
        tap(text("Yes, I didn't eat"))
        until { state()?.state == DayStateKind.FASTED }
        until { !exists(text("Close the day") and heading) }
        rig.restart() // the process death: a new view model on the same database
        until { rig.restarted?.state?.value?.let { !it.loading && it.dayState == DayStateKind.FASTED } == true }
        compose.scrollTo("Closed · didn't eat")
        assertThat(state()?.state).isEqualTo(DayStateKind.FASTED)
    }

    @Test
    fun `F41_R1 F83_R1 Reopen on Today - no state, the skips kept, Undo of Reopen closes it again`() {
        runBlocking {
            days.skip(today, setOf(MealSlot.BREAKFAST))
            days.setState(today, DayStateKind.COMPLETE)
        }
        show()
        compose.scrollTo("Reopen")
        tap(text("Reopen"))
        until { state()?.state == null }
        assertThat(SkippedSlots.decode(state()!!.skippedSlots)).containsExactly(MealSlot.BREAKFAST)
        until { (rig.lastUndo() as? UndoEvent.DayChanged)?.change == app.kalil.food.DayChange.REOPENED }
        runBlocking { rig.food.undo(rig.lastUndo()!!) }
        until { state()?.state == DayStateKind.COMPLETE }
    }

    @Test
    fun `BUG-078 P5-04 D-94 a closed day - home's next step asks for no meal, Reopen brings it back`() {
        runBlocking { days.setState(today, DayStateKind.COMPLETE) }
        show()
        compose.scrollTo("Reopen")
        until { rig.vm.state.value.dayState == DayStateKind.COMPLETE }
        // Only food locks (D-94): water behind pace may still ask, a meal never.
        assertThat(rig.vm.state.value.nextAction).isEqualTo(app.kalil.core.today.NextAction.DrinkWater(0, 2500))
        tap(text("Reopen"))
        until { state()?.state == null }
        until { rig.vm.state.value.nextAction == app.kalil.core.today.NextAction.SnapFirstMeal }
    }

    @Test
    fun `FR-E08 A-4 Didn't eat - the row leaves with Undo, Today, the reminder and the widget read the skip`() {
        show(food = true) // 011 T611: the meal cards are in Food
        openSheet()
        tap(text("I didn't eat")) // the first row's (breakfast)
        until { SkippedSlots.decode(state()?.skippedSlots.orEmpty()) == setOf(MealSlot.BREAKFAST) }
        node(text("Marked: didn't eat Breakfast"))
        node(text("Missing: Lunch"))
        // Undo from the sheet's snackbar brings the row back.
        tap(sheetUndo)
        until { state()?.skippedSlots == "" }
        node(text("Missing: Breakfast, Lunch"))
        // Skip lunch: Today's lunch card shows the quiet line; no hero, no snap chip, no reminder, ticked widget row.
        node(cd("Lunch, not logged"))
        compose.onAllNodes(text("I didn't eat"))[1].performSemanticsAction(SemanticsActions.OnClick)
        until { MealSlot.LUNCH in SkippedSlots.decode(state()?.skippedSlots.orEmpty()) }
        until { rig.vm.state.value.meals.first { it.slot == MealSlot.LUNCH }.skipped }
        val lunch = rig.vm.state.value.meals.first { it.slot == MealSlot.LUNCH }
        assertThat(lunch.state).isEqualTo(SlotState.LOGGED)
        assertThat(exists(cd("Snap Lunch now, details later"))).isFalse()
        assertThat(rig.vm.state.value.nextAction).isNotInstanceOf(app.kalil.core.today.NextAction.LogMissed::class.java)
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val facts = runBlocking {
            ReminderScheduler(ctx, rig.t.db, ReminderRepository(rig.t.db, rig.t.dayClock), rig.t.dayClock).facts()
        }
        assertThat(facts.loggedSlots).contains(MealSlot.LUNCH)
        val widget = runBlocking {
            app.kalil.widget.WidgetData(
                rig.t.db,
                rig.food,
                app.kalil.data.repo.WaterRepository(rig.t.db.waterEntryDao(), rig.t.dayClock),
                rig.t.dayClock,
            ).snapshot()
        }
        assertThat(widget.loggedSlots).contains(MealSlot.LUNCH)
        compose.scrollTo("You didn't eat")
        // „לא אכלת · בטל“ on the card: the skip goes, with Undo.
        tap(cd("Undo didn't eat for Lunch"))
        until { MealSlot.LUNCH !in SkippedSlots.decode(state()?.skippedSlots.orEmpty()) }
        until { rig.lastUndo() is UndoEvent.DayChanged }
        val unskipped = rig.lastUndo() as UndoEvent.DayChanged
        assertThat(unskipped.change).isEqualTo(app.kalil.food.DayChange.UNSKIPPED)
        assertThat(runBlocking { rig.food.undo(unskipped) }).isTrue()
        until { MealSlot.LUNCH in SkippedSlots.decode(state()?.skippedSlots.orEmpty()) }
    }

    @Test
    fun `F43_M1 F42_G3 a pending photo in the sheet - its size makes it the estimate, Undo makes it PENDING again`() {
        val id = runBlocking {
            rig.food.snap(SnapRequest("snap-1", "photos/missing.jpg", MealSlot.LUNCH))
        }.entryId
        show()
        compose.scrollTo("+ 1 photo waiting")
        tap(text("+ 1 photo waiting")) // the line under the total opens the sheet too
        node(text("Missing: Breakfast · 1 photo waiting"))
        node(text("Photo not found")) // A-14: the file is gone — still sizes, ⋮
        tap(cd("Regular meal, 700 calories, log"))
        until { rig.food.let { f -> runBlocking { f.get(id) } }?.entry?.aiStatus == AiStatus.CONFIRMED }
        val e = runBlocking { rig.food.get(id) }!!
        assertThat(e.entry.source).isEqualTo(FoodSource.ESTIMATE)
        assertThat(e.entry.photoPath).isEqualTo("photos/missing.jpg")
        tap(sheetUndo)
        until { runBlocking { rig.food.get(id) }?.entry?.aiStatus == AiStatus.PENDING }
    }

    @Test
    fun `FR-E12 an earlier day - every window is open, a size is written on that day, the title names it`() {
        show()
        rig.vm.previousDay()
        until { rig.vm.state.value.day == "2026-11-06" }
        compose.scrollTo("Close yesterday")
        tap(text("Close yesterday"))
        node(text("Close yesterday") and heading)
        node(text("Missing: Breakfast, Lunch, Dinner"))
        tap(cd("Regular meal, 600 calories, log")) // dinner: 0.30 × 2,000
        until { rig.live("2026-11-06").any { it.entry.mealSlot == MealSlot.DINNER } }
        assertThat(rig.live("2026-11-06").single().entry.source).isEqualTo(FoodSource.ESTIMATE)
        assertThat(rig.live(today)).isEmpty()
    }

    @Test
    fun `F41_I1 F43_I1 rotation and process death keep the sheet, its day and the fasted confirm`() {
        profile()
        val tester = StateRestorationTester(compose)
        tester.setContent { rig.TodayWithCloseDay() }
        until { !rig.vm.state.value.loading }
        openSheet()
        tap(cd("Regular meal, 700 calories, log"))
        until { live().size == 1 }
        tester.emulateSavedInstanceStateRestore()
        node(text("Close the day") and heading)
        node(text("Missing: Breakfast"))
        assertThat(live()).hasSize(1) // one entry, never a second write
        // Process death: a new view model on the same saved state reads the same day.
        val again = rig.newCloseVm()
        until { again.state.value.data?.day == today }
    }

    /**
     * J20 (close-day half): a process death with the sheet open after one row was logged — the restored sheet on a
     * new view model finishes the job: Close the day writes one DAY group, the estimate is not written twice, and the
     * process death itself journaled nothing.
     */
    @Test
    fun `J20 F41_I1 process death with the sheet open - the new view model closes the day once, nothing doubled`() {
        profile()
        val tester = StateRestorationTester(compose)
        tester.setContent { rig.TodayWithCloseDay() }
        until { !rig.vm.state.value.loading }
        openSheet()
        tap(cd("Regular meal, 700 calories, log"))
        until { live().size == 1 }
        val groups = rig.t.db.journalGroups()
        tester.emulateSavedInstanceStateRestore()
        rig.restartClose() // the process came back: a new view model over the same saved state
        until { rig.closeRestarted?.state?.value?.data?.day == today }
        node(text("Close the day") and heading)
        node(text("Missing: Breakfast"))
        assertThat(rig.t.db.journalGroups()).isEqualTo(groups) // nothing written by the restore
        tap(cd("Regular meal, 500 calories, log"))
        until { live().size == 2 }
        node(text("All logged"))
        tap(closeButton)
        until { state()?.state == DayStateKind.COMPLETE }
        assertThat(live().map { it.entry.mealSlot }).containsExactly(MealSlot.LUNCH, MealSlot.BREAKFAST)
        assertThat(live().map { it.kcal }).containsExactly(700.0, 500.0)
        val added = rig.t.db.journalGroups().drop(groups.size)
        assertThat(added.map { it.kind }).containsExactly(Kind.ADD, Kind.DAY).inOrder()
        assertThat(added.map { it.source }.toSet()).containsExactly(Source.APP)
    }

    @Test
    fun `F43_M2 FR-E35 an estimate's kcal edited stays an estimate with its badge, a replaced item makes it MANUAL`() {
        val out = runBlocking {
            rig.food.logEstimate(
                app.kalil.data.repo.EstimateRequest(MealSlot.LUNCH, 700.0, "Lunch · regular (estimate)"),
            )
        } as app.kalil.data.repo.LogOutcome.Logged
        val e = runBlocking { rig.food.get(out.entryId) }!!
        val item = e.items.single()
        runBlocking {
            rig.food.saveIfUnchanged(
                e.entry.id,
                e.entry.updatedAt,
                app.kalil.data.repo.EntryEdit(MealSlot.LUNCH, listOf(item.copy(kcal = 650.0))),
            )
        }
        val kept = runBlocking { rig.food.get(e.entry.id) }!!
        assertThat(kept.entry.source).isEqualTo(FoodSource.ESTIMATE)
        show(food = true)
        compose.scrollTo("Estimate")
        val replaced = item.copy(id = "new-item", name = "Rice", kcal = 500.0)
        runBlocking {
            rig.food.saveIfUnchanged(
                kept.entry.id,
                kept.entry.updatedAt,
                app.kalil.data.repo.EntryEdit(MealSlot.LUNCH, listOf(replaced)),
            )
        }
        assertThat(runBlocking { rig.food.get(e.entry.id) }!!.entry.source).isEqualTo(FoodSource.MANUAL)
    }

    @Test
    fun `F43_B3 yesterday's lunch was only an estimate - no Same as yesterday in the sheet`() {
        runBlocking {
            rig.food.logEstimate(app.kalil.data.repo.EstimateRequest(MealSlot.LUNCH, 700.0, "x", day = "2026-11-06"))
        }
        rig.log("Eggs", 300.0, MealSlot.BREAKFAST, day = "2026-11-06")
        show()
        openSheet()
        node(text("Same as yesterday · 300")) // breakfast: a real meal yesterday
        assertThat(
            compose.onAllNodes(hasText("Same as yesterday · ", substring = true)).fetchSemanticsNodes(),
        ).hasSize(1)
        tap(text("Same as yesterday · 300"))
        until { live().any { it.entry.mealSlot == MealSlot.BREAKFAST } }
        assertThat(live().single().entry.copiedFromId).isNotNull()
    }

    @Test
    fun `F41_B5 R3 a day with no entries - Close never writes COMPLETE, it asks the A-5 fasted question`() {
        runBlocking { days.skip(today, setOf(MealSlot.BREAKFAST, MealSlot.LUNCH)) } // every started meal skipped
        show()
        openSheet()
        node(text("All logged"))
        tap(closeButton)
        node(text("The day will count as 0 calories in the target"))
        assertThat(state()?.state).isNull() // nothing written: no 0-kcal COMPLETE day for the target
        tap(text("Cancel"))
        until { !exists(text("The day will count as 0 calories in the target")) }
        assertThat(state()?.state).isNull()
    }

    @Test
    fun `F41_G3 D8-02 A-2 Same as yesterday from the sheet lands at the window's middle, not yesterday's clock time`() {
        // Yesterday's breakfast was logged late, at 21:30; today's copy (answered at 13:00) sits at 08:45.
        val late = java.time.LocalDateTime.of(2026, 11, 6, 21, 30).atZone(rig.t.dayClock.zone()).toInstant()
        runBlocking {
            rig.food.log(
                app.kalil.data.repo.LogRequest(
                    FoodSource.MANUAL,
                    listOf(
                        app.kalil.data.repo.NewItem(
                            "Eggs",
                            100.0,
                            300.0,
                            20.0,
                            5.0,
                            20.0,
                            app.kalil.core.model.ItemOrigin.MANUAL,
                        ),
                    ),
                    MealSlot.BREAKFAST,
                    eatenAt = late.toEpochMilli(),
                ),
            )
        }
        show()
        openSheet()
        tap(text("Same as yesterday · 300"))
        until { live().any { it.entry.mealSlot == MealSlot.BREAKFAST && it.entry.logicalDay == today } }
        val copy = live().single { it.entry.mealSlot == MealSlot.BREAKFAST && it.entry.logicalDay == today }
        assertThat(copy.entry.copiedFromId).isNotNull()
        assertThat(minute(copy.entry.loggedAt)).isEqualTo(8 * 60 + 45)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F41_U1 F43_U1 he 200 percent - the missing line, TalkBack rows and kcal, the name`() {
        show()
        compose.scrollTo("לסגור את היום")
        tap(text("לסגור את היום"))
        node(text("לסגור את היום") and heading)
        node(text("חסר: ארוחת בוקר, ארוחת צהריים"))
        node(cd("ארוחת צהריים, לא נרשם"))
        node(cd("פרטים לארוחת צהריים"))
        tap(spoken("ארוחה רגילה, 700 קלוריות, רשום"))
        until { live().any { it.entry.mealSlot == MealSlot.LUNCH } }
        assertThat(rig.taps).isEqualTo(2) // unchanged at 200 %
        assertThat(live().single().items.single().name).isEqualTo("ארוחת צהריים · רגילה (בערך)")
        node(text("נרשם: ארוחת צהריים · רגילה"))
    }

    private companion object {
        const val BIDI = "\u202A\u202B\u202C\u202D\u202E\u2066\u2067\u2068\u2069\u200E\u200F"
    }
}
