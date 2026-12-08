package app.kalil.ui.safety

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.Language
import app.kalil.core.target.Mode
import app.kalil.core.target.SafetyAnswer
import app.kalil.core.target.SafetyOffer
import app.kalil.data.TestDb
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import app.kalil.domain.CurrentTarget
import app.kalil.target.SafetyApplier
import app.kalil.target.WeeklyTarget
import app.kalil.ui.onboarding.SetupEvent
import app.kalil.ui.onboarding.SetupViewModel
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/**
 * 013 T647 (FR-C03, F75, A-2, A-5, A-11, questions #2–#6): the safety check's view model over a real database. Each
 * answer leads to its words and offer; an accepted offer goes through the existing writers in one apply; „בטל“ puts the
 * profile and its target row back; declining changes nothing; finishing writes only `safetyCheckDone`.
 */
@RunWith(AndroidJUnit4::class)
class T647SafetyCheckTest {
    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val profiles = ProfileRepository(t.db.profileDao(), t.dayClock, stamps)
    private val weekly = WeeklyTarget(t.db, FoodRepository(t.db, t.dayClock), t.dayClock, stamps)
    private val applier = SafetyApplier(t.db, profiles, weekly, t.dayClock, stamps)
    private lateinit var local: DeviceLocalStore
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        local = DeviceLocalStore(tmp.newFolder("local"))
        runBlocking { BackupSeed.seed(t.db) } // LOSS, pace 0.5, floor 1500, protein 140, goal 80, 92.4 kg today
    }

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made) // BUG-156: before Main is reset
        Dispatchers.resetMain()
        t.close()
    }

    private fun vm() = SafetyCheckViewModel(applier, local).also { made += it }

    private fun SafetyCheckViewModel.until(what: String, check: (SafetyUiState) -> Boolean) {
        val end = System.currentTimeMillis() + WAIT_MS
        while (!check(state.value) && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertWithMessage(what).that(check(state.value)).isTrue()
    }

    private fun SafetyCheckViewModel.answer(vararg answers: SafetyAnswer) {
        answers.forEach(::toggle)
        next()
        until("the explanations") { it.stage == SafetyStage.RESULT }
    }

    private fun SafetyCheckViewModel.acceptAll() =
        state.value.offers.filterIsInstance<SafetyOffer.Change>().forEach { accept(it, true) }

    private fun SafetyCheckViewModel.applyNow() {
        apply()
        until("applied") { it.stage == SafetyStage.APPLIED }
    }

    private fun SafetyCheckViewModel.undoNow() {
        undo()
        until("undone") { it.stage == SafetyStage.RESULT && !it.busy }
    }

    private fun SafetyCheckViewModel.finished() = until("finished") { it.finished }

    private fun profile(): ProfileEntity = runBlocking { t.db.profileDao().get()!! }

    private fun rows(): List<TargetHistoryEntity> = runBlocking { t.db.targetHistoryDao().all() }

    private fun target(): Int = CurrentTarget.kcal(profile(), 92.4, TODAY, rows())

    private fun done(): Boolean = runBlocking { local.safetyCheckDone() }

    /** Everything an undo must give back: the profile without its write stamp. */
    private fun ProfileEntity.values() = copy(updatedAt = 0)

    @Test
    fun `F75_G1 pregnant - maintenance offered, applied with the Progress path, undone to the row`() {
        val before = profile()
        val targetBefore = target()
        val vm = vm()
        vm.answer(SafetyAnswer.PREGNANT)
        assertThat(vm.state.value.offers).containsExactly(SafetyOffer.ToMaintenance)
        assertThat(vm.state.value.accepted).isEmpty() // D-102: an offer, never a default
        vm.acceptAll()
        assertThat(vm.state.value.after!!.mode).isEqualTo(Mode.MAINTENANCE) // before → after, nothing written yet
        assertThat(profile()).isEqualTo(before)
        vm.applyNow()
        assertThat(profile().mode).isEqualTo(Mode.MAINTENANCE)
        val today = rows().single { it.weekStart == TODAY && it.deletedAt == null }
        assertThat(today.reason).startsWith("MAINTENANCE")
        assertThat(target()).isEqualTo(2540) // the estimate, as Progress's „שמירה“

        vm.undoNow() // „בטל“: one apply, one undo
        assertThat(profile().values()).isEqualTo(before.values())
        assertThat(rows().filter { it.weekStart == TODAY && it.deletedAt == null }).isEmpty() // new row → tombstone
        assertThat(target()).isEqualTo(targetBefore)
        assertThat(done()).isFalse()
        vm.decline()
        vm.finished()
        assertThat(done()).isTrue()
    }

    /**
     * BUG-113 (fresh review R-2, S2 health safety): with a manual 1,600 target, „עבור/י לשמירה“ showed „נשמר“ but Today
     * still showed 1,600 — a deficit. The offer turns the manual target off (the day's target is maintenance) and
     * „בטל“ gives it back.
     */
    @Test
    fun `BUG-113 R-2 pregnant with a manual target - maintenance turns it off, undo gives it back`() {
        runBlocking { profiles.save(profile().copy(manualTargetKcal = 1600)) }
        val before = profile()
        assertThat(target()).isEqualTo(1600)
        val vm = vm()
        vm.answer(SafetyAnswer.PREGNANT)
        assertThat(vm.state.value.offers).containsExactly(SafetyOffer.ToMaintenance)
        vm.acceptAll()
        assertThat(vm.state.value.before!!.manualTargetKcal).isEqualTo(1600) // the screen shows it before → after
        assertThat(vm.state.value.after!!.manualTargetKcal).isNull()
        vm.applyNow()
        assertThat(profile().mode).isEqualTo(Mode.MAINTENANCE)
        assertThat(profile().manualTargetKcal).isNull()
        assertThat(target()).isEqualTo(2540) // maintenance, no deficit
        vm.undoNow()
        assertThat(profile().values()).isEqualTo(before.values())
        assertThat(target()).isEqualTo(1600)
    }

    /**
     * BUG-116 (fresh review R-14): a database error while applying or undoing crashed through `viewModelScope` and
     * left the buttons disabled. Now: a calm message, the buttons work again (one transaction: nothing half-written).
     */
    @Test
    fun `BUG-116 R-14 a database error while applying - a calm message, no crash, the buttons work again`() {
        val vm = vm()
        vm.answer(SafetyAnswer.KIDNEY)
        vm.acceptAll()
        t.db.close() // the next write fails
        vm.apply()
        vm.until("the calm message") { it.failed && !it.busy }
        assertThat(vm.state.value.stage).isEqualTo(SafetyStage.RESULT)
        assertThat(vm.state.value.accepted).containsExactly(SafetyOffer.Protein(75)) // he can try again
    }

    @Test
    fun `BUG-116 R-14 a database error while undoing - still applied, a calm message, no crash`() {
        val vm = vm()
        vm.answer(SafetyAnswer.KIDNEY)
        vm.acceptAll()
        vm.applyNow()
        t.db.close()
        vm.undo()
        vm.until("the calm message") { it.failed && !it.busy }
        assertThat(vm.state.value.stage).isEqualTo(SafetyStage.APPLIED)
    }

    @Test
    fun `F75_R1 undo gives an existing target row its old values back`() {
        val old = TargetHistoryEntity("wk", 1L, 2L, null, TODAY, 2500, 1950, 9, "UPDATED;x=1", 1)
        runBlocking { t.db.targetHistoryDao().upsert(old) }
        val vm = vm()
        vm.answer(SafetyAnswer.PREGNANT)
        vm.acceptAll()
        vm.applyNow()
        assertThat(rows().single { it.id == "wk" }.reason).startsWith("MAINTENANCE")
        vm.undoNow()
        val back = rows().single { it.id == "wk" }
        assertThat(back.copy(updatedAt = 2L)).isEqualTo(old)
        assertThat(back.updatedAt).isGreaterThan(old.updatedAt) // a newer write, so a merge keeps the undo
    }

    @Test
    fun `F75_G2 question 2 breastfeeding - floor to 1800 at pace 0_5, undo restores 1500`() {
        val before = profile()
        val vm = vm()
        vm.answer(SafetyAnswer.BREASTFEEDING)
        assertThat(vm.state.value.offers).containsExactly(SafetyOffer.CapPace(0.5, 1800))
        vm.acceptAll()
        vm.applyNow()
        assertThat(profile().calorieFloorKcal).isEqualTo(1800)
        assertThat(profile().paceKgPerWeek).isEqualTo(0.5)
        assertThat(profile().mode).isEqualTo(Mode.LOSS)
        assertThat(rows().filter { it.weekStart == TODAY }).isEmpty() // no target row for a pace/floor change
        vm.undoNow()
        assertThat(profile().values()).isEqualTo(before.values())
    }

    @Test
    fun `F75_G3 F75_G4 eating disorder and insulin - words only, Continue changes nothing`() {
        val before = profile()
        val vm = vm()
        vm.answer(SafetyAnswer.EATING_DISORDER, SafetyAnswer.LOW_SUGAR_MEDICINE)
        assertThat(vm.state.value.offers)
            .containsExactly(SafetyOffer.ProfessionalSupport, SafetyOffer.TalkToDoctor).inOrder()
        vm.apply() // „המשך“ with nothing to accept
        vm.finished()
        assertThat(profile()).isEqualTo(before) // not even a new write stamp
        assertThat(done()).isTrue()
    }

    @Test
    fun `F75_G5 kidney - protein 140 to 75 g (0_8 x 92_4 kg), undo back to 140`() {
        val vm = vm()
        vm.answer(SafetyAnswer.KIDNEY)
        assertThat(vm.state.value.offers).containsExactly(SafetyOffer.Protein(75))
        vm.acceptAll()
        vm.applyNow()
        assertThat(profile().proteinTargetG).isEqualTo(75)
        vm.undoNow()
        assertThat(profile().proteinTargetG).isEqualTo(140)
    }

    @Test
    fun `F75_M1 a combination - one apply changes all, maintenance wins over the pace, one undo restores all`() {
        val before = profile()
        val vm = vm()
        vm.answer(SafetyAnswer.KIDNEY, SafetyAnswer.PREGNANT, SafetyAnswer.BREASTFEEDING)
        assertThat(vm.state.value.offers).containsExactly(
            SafetyOffer.ToMaintenance,
            SafetyOffer.CapPace(0.5, 1800),
            SafetyOffer.Protein(75),
        ).inOrder()
        vm.acceptAll()
        vm.applyNow()
        profile().let {
            assertThat(it.mode).isEqualTo(Mode.MAINTENANCE)
            assertThat(it.proteinTargetG).isEqualTo(75)
            assertThat(it.calorieFloorKcal).isEqualTo(1500) // in maintenance a higher floor would lift the target
        }
        vm.undoNow()
        assertThat(profile().values()).isEqualTo(before.values())
        assertThat(rows().filter { it.weekStart == TODAY && it.deletedAt == null }).isEmpty()
    }

    @Test
    fun `F75_B1 decline - an accepted box, then „לא עכשיו“ - nothing changes`() {
        val before = profile()
        val vm = vm()
        vm.answer(SafetyAnswer.BREASTFEEDING, SafetyAnswer.KIDNEY)
        vm.acceptAll()
        vm.decline()
        vm.finished()
        assertThat(profile()).isEqualTo(before)
        assertThat(rows().filter { it.weekStart == TODAY }).isEmpty()
        assertThat(done()).isTrue()
    }

    @Test
    fun `F75_E2 none of these - straight on, only the done flag`() {
        val before = profile()
        val vm = vm()
        assertThat(vm.state.value.answers).isEmpty() // the default: none
        vm.toggle(SafetyAnswer.KIDNEY)
        vm.none() // „אף אחד מאלה“ clears the others
        assertThat(vm.state.value.answers).isEmpty()
        vm.next()
        vm.finished()
        assertThat(profile()).isEqualTo(before)
        assertThat(done()).isTrue()
    }

    @Test
    fun `F75_E1 stricter already - the words, no offer`() {
        runBlocking {
            profiles.save(profile().copy(paceKgPerWeek = 0.25, calorieFloorKcal = 2000, proteinTargetG = 70))
        }
        val vm = vm()
        vm.answer(SafetyAnswer.BREASTFEEDING, SafetyAnswer.KIDNEY)
        assertThat(vm.state.value.offers).isEmpty()
        assertThat(vm.state.value.answers).containsExactly(SafetyAnswer.BREASTFEEDING, SafetyAnswer.KIDNEY)
    }

    @Test
    fun `A-11 question 6 none of these in maintenance - back to losing, undo keeps maintenance`() {
        runBlocking { profiles.save(profile().copy(mode = Mode.MAINTENANCE)) }
        val vm = vm()
        vm.next()
        vm.until("the way back") { it.stage == SafetyStage.RESULT }
        assertThat(vm.state.value.offers).containsExactly(SafetyOffer.BackToLoss)
        vm.acceptAll()
        vm.applyNow()
        assertThat(profile().mode).isEqualTo(Mode.LOSS)
        vm.undoNow()
        assertThat(profile().mode).isEqualTo(Mode.MAINTENANCE)
    }

    @Test
    fun `Back - the explanations return to the question, the answers kept on screen, the offers dropped`() {
        val vm = vm()
        vm.answer(SafetyAnswer.KIDNEY)
        vm.acceptAll()
        assertThat(vm.back()).isTrue()
        assertThat(vm.state.value.stage).isEqualTo(SafetyStage.QUESTION)
        assertThat(vm.state.value.accepted).isEmpty()
        assertThat(vm.back()).isFalse() // the question: leave the check
    }

    @Test
    fun `F75_I1 process death - no saved state, a new view model starts clean, finishing forgets the answers`() {
        SafetyCheckViewModel::class.java.constructors.forEach { c ->
            assertThat(c.parameterTypes.toList()).doesNotContain(androidx.lifecycle.SavedStateHandle::class.java)
        }
        val first = vm()
        first.answer(SafetyAnswer.PREGNANT, SafetyAnswer.KIDNEY)
        val second = vm() // what a restarted process builds
        assertThat(second.state.value).isEqualTo(SafetyUiState())
        assertThat(done()).isFalse()
        first.decline()
        first.finished()
        assertThat(first.state.value.answers).isEmpty() // gone from memory, too
        first.restartIfFinished()
        assertThat(first.state.value).isEqualTo(SafetyUiState()) // Back into the step: a fresh question
    }

    @Test
    fun `A-12 the state and the undo snapshot print no answer`() {
        val vm = vm()
        vm.answer(*SafetyAnswer.entries.toTypedArray())
        val text = vm.state.value.toString() + vm.state.value.answers.toString() + vm.state.value.offers
        SafetyAnswer.entries.forEach { assertThat(text).doesNotContain(it.name) }
        assertThat(text.lowercase()).doesNotContain("kidney")
        val token = runBlocking { applier.apply(listOf(SafetyOffer.Protein(75))) }!!
        assertThat(token.toString()).isEqualTo("SafetyUndo")
    }

    @Test
    fun `A-2 Settings - an offer accepted from „היעד שלי“ shows there, so its Save can't undo it`() = runTest {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("s.preferences_pb").also { it.delete() }
            },
        )
        val setup = SetupViewModel(
            androidx.lifecycle.SavedStateHandle(),
            t.db,
            profiles,
            WeightRepository(t.db.weightEntryDao(), t.dayClock),
            settings,
            t.dayClock,
        ).also { made += it }
        setup.editExisting()
        withContext(Dispatchers.Default) {
            withTimeout(WAIT_MS) { while (!setup.state.value.editing) kotlinx.coroutines.delay(POLL_MS) }
        }
        assertThat(setup.state.value.floorKcal).isEqualTo(1500)
        val check = vm()
        check.answer(SafetyAnswer.BREASTFEEDING)
        check.acceptAll()
        check.applyNow()
        withContext(Dispatchers.Default) {
            withTimeout(WAIT_MS) { while (setup.state.value.floorKcal != 1800) kotlinx.coroutines.delay(POLL_MS) }
        }
        setup.onEvent(SetupEvent.Next)
        setup.onEvent(SetupEvent.Finish(Language.EN))
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { setup.done.first() } }
        assertThat(profile().calorieFloorKcal).isEqualTo(1800)
    }

    private fun TestScope.onboardingSetup(): SetupViewModel {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tmp.newFile("o.preferences_pb").also { it.delete() }
            },
        )
        return SetupViewModel(
            androidx.lifecycle.SavedStateHandle(),
            t.db,
            profiles,
            WeightRepository(t.db.weightEntryDao(), t.dayClock),
            settings,
            t.dayClock,
        ).also { made += it }
    }

    /** Onboarding's profile and goal steps, typed in and saved („סיום“) — the step stays on the back stack. */
    private suspend fun SetupViewModel.saveGoal(pace: Double, manual: Int? = null) {
        onEvent(SetupEvent.Field(SetupViewModel.BIRTH_YEAR, "1985"))
        onEvent(SetupEvent.Field(SetupViewModel.HEIGHT, "178"))
        onEvent(SetupEvent.Field(SetupViewModel.WEIGHT, "92.4"))
        onEvent(SetupEvent.Next)
        onEvent(SetupEvent.Field(SetupViewModel.GOAL, "80"))
        onEvent(SetupEvent.PaceChanged(pace))
        if (manual != null) {
            onEvent(SetupEvent.ManualTargetToggled(true))
            onEvent(SetupEvent.Field(SetupViewModel.MANUAL, manual.toString()))
        }
        finishAndWait()
    }

    private suspend fun SetupViewModel.finishAndWait() {
        onEvent(SetupEvent.Finish(Language.EN))
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { done.first() } }
    }

    private suspend fun waitFor(what: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(WAIT_MS) { while (!what()) kotlinx.coroutines.delay(POLL_MS) }
    }

    /**
     * BUG-115 (fresh review R-6): onboarding — accept „התאם/י קצב ורצפה“ (0.75 → 0.5), go on to „היום שלי“, Back to the
     * check, Back to the goal: the goal still showed 0.75 and „סיום“ wrote it back. The step now follows the stored
     * profile in onboarding too, as it does in Settings.
     */
    @Test
    fun `BUG-115 R-6 onboarding Back to the goal and „סיום“ keep an accepted pace`() = runTest {
        val setup = onboardingSetup()
        setup.saveGoal(pace = 0.75)
        assertThat(profile().paceKgPerWeek).isEqualTo(0.75)
        val check = vm()
        check.answer(SafetyAnswer.BREASTFEEDING)
        check.acceptAll()
        check.applyNow()
        check.continueAfterApply()
        check.finished()
        waitFor { setup.state.value.paceKgPerWeek == 0.5 } // Back to the goal shows the accepted pace
        setup.finishAndWait() // „סיום“ again
        assertThat(profile().paceKgPerWeek).isEqualTo(0.5)
        assertThat(profile().calorieFloorKcal).isEqualTo(1800)
    }

    /** BUG-115 with R-2: the pregnancy offer turned the manual target off; „סיום“ again must not turn it back on. */
    @Test
    fun `BUG-115 R-2 onboarding Back to the goal and „סיום“ keep the manual target off after maintenance`() = runTest {
        val setup = onboardingSetup()
        setup.saveGoal(pace = 0.5, manual = 1400)
        assertThat(profile().manualTargetKcal).isEqualTo(1400)
        val check = vm()
        check.answer(SafetyAnswer.PREGNANT)
        check.acceptAll()
        check.applyNow()
        check.continueAfterApply()
        check.finished()
        waitFor { !setup.state.value.manualTargetOn }
        setup.finishAndWait()
        assertThat(profile().manualTargetKcal).isNull()
        assertThat(profile().mode).isEqualTo(Mode.MAINTENANCE)
    }

    private companion object {
        const val TODAY = "2026-11-07"
        const val WAIT_MS = 10_000L
        const val POLL_MS = 10L
    }
}
