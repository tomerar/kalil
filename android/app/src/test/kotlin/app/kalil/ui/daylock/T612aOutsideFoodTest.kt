package app.kalil.ui.daylock

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.day.DayStateKind
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.DayClosedException
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.SnapRequest
import app.kalil.data.settings.SettingsStore
import app.kalil.food.UndoEvents
import app.kalil.ui.claudemeal.ClaudeMealViewModel
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import android.view.HapticFeedbackConstants as H

/**
 * 011 T612a (D-94): food from outside the Food area — a Claude answer, a „צלם לאחר כך“ photo, a notification's
 * „כמו אתמול“, „העתק להיום“ — is never saved silently on a closed day and never lost: nothing is written, the ask
 * waits, „פתח והוסף“ saves the same thing once, „ביטול“ leaves it where it came from (the review, the photo, the
 * source meal).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T612aOutsideFoodTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb() // Sat 2026-11-07 13:00
    private val food = FoodRepository(t.db, t.dayClock)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, changes = food.changes)
    private val asks = food.changes.dayLockAsks
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val today = "2026-11-07"

    @After fun close() {
        scope.cancel()
        t.close()
    }

    private fun live(day: String = today) =
        runBlocking { t.db.foodEntryDao().all() }.filter { it.logicalDay == day && it.deletedAt == null }

    private fun closeToday() = runBlocking { days.setState(today, DayStateKind.COMPLETE) }

    private fun answer() = runBlocking {
        val ask = asks.take()!!
        days.reopen(ask.day)
        ask.then()
    }

    private val eggs =
        "```kalil\n{\"kalil\":\"meal\",\"v\":1,\"slot\":\"breakfast\",\"time\":\"08:15\"," +
            "\"items\":[{\"name\":\"ביצה\",\"kcal\":144,\"proteinG\":12," +
            "\"carbsG\":1,\"fatG\":10,\"confidence\":0.9}]}\n```"

    private fun claudeVm(text: String = eggs) = ClaudeMealViewModel(
        SavedStateHandle(),
        ClaudeMealInbox().apply { put(text) },
        food,
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") }),
        t.dayClock,
        UndoEvents(),
        app.kalil.claude.testSnapLoop(),
    )

    @Test
    fun `F-D94 a Claude answer for a closed day - the review stays with its meal, Reopen and add saves it once`() {
        closeToday()
        val vm = claudeVm()
        compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        compose.runOnIdle { vm.confirm("Oil") }
        compose.eventually { asks.ask.value != null }
        assertThat(live()).isEmpty()
        assertThat(vm.state.value.review.saving).isFalse() // he can still read it, or save it later
        answer()
        compose.eventually { live().size == 1 }
        assertThat(runBlocking { days.get(today) }!!.state).isNull()
    }

    @Test
    fun `R7 a Claude answer for a waiting photo on a closed day - not stuck saving, Reopen and add completes it`() {
        val photo = "snap-r7"
        runBlocking { food.snap(SnapRequest(photo, "photos/r7.jpg", MealSlot.LUNCH)) }
        val ref = runBlocking { food.roundRefs(listOf("snap-r7")) { "photo-r7abcd" } }.getValue("snap-r7")
        closeToday()
        val block = "```kalil\n{\"kalil\":\"meal\",\"v\":1,\"ref\":\"$ref\"," +
            "\"items\":[{\"name\":\"Rice\",\"grams\":200,\"kcal\":260,\"proteinG\":5,\"carbsG\":56," +
            "\"fatG\":1,\"confidence\":0.8}]}\n```"
        val vm = claudeVm(block)
        compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        compose.eventually { !vm.state.value.loading }
        compose.runOnIdle { vm.confirm("Oil") }
        compose.eventually { asks.ask.value != null }
        compose.eventually { !vm.state.value.review.saving } // he can read it, cancel, or save it later
        assertThat(pending(photo)).isTrue()
        answer()
        compose.eventually { !pending(photo) }
        compose.eventually { vm.state.value.review.done }
    }

    private fun pending(id: String) =
        runBlocking { t.db.foodEntryDao().get(id) }!!.aiStatus == app.kalil.core.model.AiStatus.PENDING

    @Test
    fun `F-D94 a Claude answer - Cancel keeps the review and writes nothing`() {
        closeToday()
        val vm = claudeVm()
        compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        compose.runOnIdle { vm.confirm("Oil") }
        compose.eventually { asks.ask.value != null }
        asks.cancel()
        compose.waitForIdle()
        assertThat(live()).isEmpty()
        assertThat(vm.state.value.review.items).isNotEmpty()
    }

    @Test
    fun `F-D94 a snap-later photo, a same-as-yesterday copy and a copy to today wait for the reopen`() {
        val yesterday = runBlocking {
            food.log(
                app.kalil.core.model.FoodSource.MANUAL,
                listOf(
                    app.kalil.data.repo.NewItem(
                        "Soup",
                        300.0,
                        200.0,
                        8.0,
                        20.0,
                        6.0,
                        app.kalil.core.model.ItemOrigin.MANUAL,
                    ),
                ),
                slot = MealSlot.LUNCH,
                day = "2026-11-06",
            )
        }
        closeToday()
        val writes = listOf<suspend () -> Unit>(
            { food.snap(SnapRequest("snap-1", "photos/p.jpg", MealSlot.DINNER)) },
            { food.copyOnce("notify-1", listOf(yesterday), CopyPlan.Target(LocalDate.parse(today), MealSlot.LUNCH)) },
            { food.copy(listOf(yesterday), CopyPlan.Target(LocalDate.parse(today), MealSlot.LUNCH)) },
        )
        writes.forEachIndexed { i, write ->
            if (i > 0) closeToday()
            val thrown = runCatching { runBlocking { write() } }.exceptionOrNull()
            assertThat(thrown).isInstanceOf(DayClosedException::class.java)
            assertThat(live()).hasSize(i)
            answer()
            assertThat(live()).hasSize(i + 1)
        }
        // The source meal never moved.
        assertThat(live("2026-11-06")).hasSize(1)
    }

    /**
     * F16 R1 (added 1.9.1 finish): Confirm on a Claude review for a closed day — „ביטול“ in the ask keeps the review
     * open with its items, nothing written and no haptic; „פתח והוסף“ later saves it once with exactly one CONFIRM.
     */
    @Test
    fun `F16_R1 Confirm refused by a closed day - kept with no haptic, saved once later with one CONFIRM`() {
        closeToday()
        val vm = claudeVm()
        val played = mutableListOf<Int>()
        val haptics = app.kalil.ui.haptics.KalilHaptics(sdk = 35, clock = { System.nanoTime() / 1_000_000 }) {
            played += it
            true
        }
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                app.kalil.ui.haptics.LocalKalilHaptics provides haptics,
            ) {
                KalilTheme {
                    val ui by vm.state.collectAsState()
                    if (!ui.loading) {
                        app.kalil.ui.add.ReviewProposalScreen(ui.review, {}, { _, _ -> }, {}, {}, {}, {}, {
                            vm.confirm("Oil")
                        })
                    }
                }
            }
        }
        compose.eventually { !vm.state.value.loading }
        compose.onNodeWithText("Confirm", substring = true).performClick()
        compose.eventually { asks.ask.value != null }
        asks.cancel()
        compose.waitForIdle()
        assertThat(live()).isEmpty()
        assertThat(vm.state.value.review.items.map { it.item.name }).containsExactly("ביצה")
        compose.onNodeWithText("Confirm", substring = true).assertIsEnabled() // the review is still there
        assertThat(played.filter { it == H.CONFIRM }).isEmpty()
        compose.onNodeWithText("Confirm", substring = true).performClick() // later: Reopen and add
        compose.eventually { asks.ask.value != null }
        answer()
        compose.eventually { live().size == 1 && vm.state.value.review.done }
        compose.eventually { played.count { it == H.CONFIRM } == 1 }
        compose.mainClock.advanceTimeBy(2_000)
        assertThat(played.count { it == H.CONFIRM }).isEqualTo(1)
        assertThat(live()).hasSize(1)
    }
}
