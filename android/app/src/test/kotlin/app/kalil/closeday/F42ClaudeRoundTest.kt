package app.kalil.closeday

import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeHandoff
import app.kalil.claude.ClaudeMealInbox
import app.kalil.claude.testSnapLoop
import app.kalil.core.claude.ClaudeRound
import app.kalil.core.claude.LoopEventType
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.SnapRequest
import app.kalil.data.settings.SettingsStore
import app.kalil.day.PendingItem
import app.kalil.food.UndoEvents
import app.kalil.ui.claudemeal.ClaudeMealViewModel
import app.kalil.ui.closeday.ClaudeRoundRow
import app.kalil.ui.closeday.ClaudeRoundViewModel
import app.kalil.ui.closeday.LocalRoundSend
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * T550 (FR-E27, FR-E28, A-3, A-14, D-77): the Claude round — refs on the pending photos, the text on the clipboard,
 * the photos one at a time (or in one share), and the answer completing each photo through a review queue.
 * TestDb: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class F42ClaudeRoundTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    @org.junit.Before fun roots() = app.kalil.clearFileProviderCache()

    @After fun close() {
        scope.cancel()
        t.close()
    }

    private fun settings() = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") },
    )

    /** A pending photo with a real file in the photo store (A-14: one without a file is never sent). */
    private fun snap(id: String, slot: MealSlot, file: Boolean = true, day: String? = null): String = runBlocking {
        val path = "photos/$id.jpg"
        if (file) File(ctx.filesDir, path).apply { parentFile!!.mkdirs() }.writeBytes(byteArrayOf(1, 2, 3))
        food.snap(SnapRequest(id, path, slot, day))
        id
    }

    private fun block(ref: String?, name: String, kcal: Int) =
        "```kalil\n{\"kalil\":\"meal\",\"v\":1,${ref?.let { "\"ref\":\"$it\"," }.orEmpty()}" +
            "\"items\":[{\"name\":\"$name\",\"grams\":200,\"kcal\":$kcal,\"proteinG\":10,\"carbsG\":20," +
            "\"fatG\":5,\"confidence\":0.8}]}\n```"

    private fun importVm(text: String, handle: SavedStateHandle = SavedStateHandle()): ClaudeMealViewModel {
        val inbox = ClaudeMealInbox().apply { put(text) }
        return ClaudeMealViewModel(handle, inbox, food, settings(), t.dayClock, UndoEvents(), testSnapLoop())
    }

    private fun ClaudeMealViewModel.ready() = until { !state.value.loading }

    /** Set once a test shows content: its effects run on the compose rule's clock. */
    private var content = false

    /** The view models run on the main looper; with no content set, it is idled here. */
    private fun until(check: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (content) compose.waitForIdle()
            if (check()) return
            check(System.currentTimeMillis() < end) { "condition still false after 10000 ms" }
            Thread.sleep(20)
        }
    }

    private fun live() = runBlocking { food.observeDay("2026-11-07").first() }

    private fun entry(id: String) = live().single { it.entry.id == id }

    private fun refs(vararg ids: String): List<String> = runBlocking {
        food.roundRefs(ids.toList()) { ClaudeRound.ref() }.let { m -> ids.map { m.getValue(it) } }
    }

    @Test
    fun `F42_G4 three photos - refs, then one review per photo, each Confirm completes its entry, no new meals`() {
        val ids = listOf(snap("p1", MealSlot.BREAKFAST), snap("p2", MealSlot.LUNCH), snap("p3", MealSlot.SNACK))
        val (r1, r2, r3) = refs(*ids.toTypedArray())
        listOf(r1, r2, r3).forEach { assertThat(it).matches("photo-[a-z0-9]{6}") }
        // A second round keeps the refs (a pending answer from Claude still matches).
        assertThat(refs(*ids.toTypedArray())).containsExactly(r1, r2, r3).inOrder()
        val vm =
            importVm(listOf(block(r1, "Eggs", 300), block(r2, "Rice", 600), block(r3, "Apple", 90)).joinToString("\n"))
        vm.ready()
        listOf("Eggs" to "p1", "Rice" to "p2", "Apple" to "p3").forEachIndexed { i, (name, id) ->
            until { vm.state.value.round?.index == i + 1 }
            val s = vm.state.value
            assertThat(s.round!!.total).isEqualTo(3)
            assertThat(s.review.photoPath).isEqualTo("photos/$id.jpg")
            assertThat(s.review.items.single().item.name).isEqualTo(name)
            assertThat(entry(id).entry.aiStatus).isEqualTo(AiStatus.PENDING) // nothing before Confirm
            vm.confirm("oil")
            until { entry(id).entry.aiStatus == AiStatus.CONFIRMED }
        }
        until { vm.state.value.review.done }
        assertThat(live()).hasSize(3)
        live().forEach {
            assertThat(it.entry.source).isEqualTo(FoodSource.CLAUDE)
            assertThat(it.entry.photoPath).isNotNull()
            assertThat(it.entry.importedAt).isEqualTo(it.entry.updatedAt)
        }
        assertThat(entry("p2").items.single().kcal).isEqualTo(600.0)
    }

    @Test
    fun `F42_M1 a correction in the same share - the last block for that ref is the one reviewed`() {
        snap("p1", MealSlot.LUNCH)
        val (r1) = refs("p1")
        val vm = importVm(block(r1, "Rice", 300) + "\n" + block(r1, "Rice and chicken", 520))
        vm.ready()
        assertThat(vm.state.value.round!!.total).isEqualTo(1)
        assertThat(vm.state.value.review.items.single().item.name).isEqualTo("Rice and chicken")
    }

    @Test
    fun `F42_B2 A-3 a block for a photo already finished - the normal review, never a silent overwrite`() {
        snap("p1", MealSlot.LUNCH)
        val (r1) = refs("p1")
        val first = importVm(block(r1, "Rice", 300))
        first.ready()
        first.confirm("oil")
        until { entry("p1").entry.aiStatus == AiStatus.CONFIRMED }
        val again = importVm(block(r1, "Rice and chicken", 520))
        again.ready()
        assertThat(again.state.value.round).isNull()
        assertThat(again.state.value.update?.entryId).isEqualTo("p1") // Replace / add as new / keep mine
        assertThat(entry("p1").items.single().name).isEqualTo("Rice")
    }

    @Test
    fun `F42_B2 a deleted pending photo - its block imports as a new meal`() {
        snap("p1", MealSlot.LUNCH)
        val (r1) = refs("p1")
        runBlocking { food.softDeleteMany(listOf("p1")) }
        val vm = importVm(block(r1, "Rice", 300))
        vm.ready()
        assertThat(vm.state.value.round).isNull()
        vm.confirm("oil")
        until { live().size == 1 }
        assertThat(live().single().entry.id).isNotEqualTo("p1")
    }

    @Test
    fun `F42_B4 A-3 a photo snapped yesterday 20-10 completes today - no 24 h window, never Replace`() {
        snap("p1", MealSlot.DINNER, day = "2026-11-06")
        val (r1) = refs("p1")
        assertThat(runBlocking { food.claudeMatch(r1) }.live).isNull() // update-by-ref ignores a pending entry
        t.advance(30L * 60 * 60_000) // the next evening
        val vm = importVm(block(r1, "Pasta", 700))
        vm.ready()
        assertThat(vm.state.value.round).isNotNull()
        vm.confirm("oil")
        until { vm.state.value.review.done }
        val done = runBlocking { food.observeDay("2026-11-06").first() }.single()
        assertThat(done.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(done.items.single().kcal).isEqualTo(700.0)
    }

    @Test
    fun `F42_B5 R4 a snap over 24 h old completed by a round - a correction updates it, a re-share is a duplicate`() {
        snap("p1", MealSlot.DINNER, day = "2026-11-06")
        val (r1) = refs("p1")
        t.advance(30L * 60 * 60_000) // completed the next evening: the snap is now > 24 h old
        val text = block(r1, "Pasta", 700)
        val vm = importVm(text)
        vm.ready()
        vm.confirm("oil")
        until { vm.state.value.review.done }
        t.advance(5L * 60_000)
        // A correction with the same ref: update-by-ref (Replace / keep), not a new meal.
        val fix = importVm(block(r1, "Pasta with cheese", 820))
        fix.ready()
        assertThat(fix.state.value.round).isNull()
        assertThat(fix.state.value.update?.entryId).isEqualTo("p1")
        // The very same round answer shared again: G9 sees it was imported (not a second dinner).
        val again = importVm(text)
        again.ready()
        assertThat(again.state.value.round).isNull()
        assertThat(runBlocking { food.observeDay("2026-11-06").first() }).hasSize(1)
        val fingerprint = runBlocking { food.observeDay("2026-11-06").first() }.single().entry.claudeFingerprint!!
        assertThat(runBlocking { food.importedEntry(fingerprint) }).isEqualTo("p1")
    }

    @Test
    fun `F42_R4 Undo of a completed photo - pending again, no import marks`() {
        snap("p1", MealSlot.LUNCH)
        val (r1) = refs("p1")
        val undo = UndoEvents()
        val vm = ClaudeMealViewModel(
            SavedStateHandle(),
            ClaudeMealInbox().apply { put(block(r1, "Rice", 300)) },
            food,
            settings(),
            t.dayClock,
            undo,
            testSnapLoop(),
        )
        vm.ready()
        vm.confirm("oil")
        until { undo.flow.replayCache.isNotEmpty() }
        runBlocking { food.undo(undo.flow.replayCache.last()) }
        val e = entry("p1")
        assertThat(e.entry.aiStatus).isEqualTo(AiStatus.PENDING)
        assertThat(e.entry.source).isEqualTo(FoodSource.PHOTO)
        assertThat(e.entry.claudeFingerprint).isNull()
        assertThat(e.entry.importedAt).isNull()
        assertThat(e.items).isEmpty()
    }

    @Test
    fun `F42_M3 a non-ref answer with exactly one pending lunch photo - the checked box completes it`() {
        snap("p1", MealSlot.LUNCH)
        val text = block(null, "Rice", 300).replace("\"v\":1,", "\"v\":1,\"slot\":\"lunch\",")
        val vm = importVm(text)
        vm.ready()
        val offer = vm.state.value.completes!!
        assertThat(offer.entryId).isEqualTo("p1")
        assertThat(offer.checked).isTrue()
        vm.confirm("oil")
        until { entry("p1").entry.aiStatus == AiStatus.CONFIRMED }
        assertThat(live()).hasSize(1)
        // Unticked: a second meal instead.
        snap("p2", MealSlot.LUNCH)
        val off = importVm(text.replace("Rice", "Soup"))
        off.ready()
        off.completePending(false)
        off.confirm("oil")
        until { live().size == 3 }
        assertThat(entry("p2").entry.aiStatus).isEqualTo(AiStatus.PENDING)
    }

    @Test
    fun `F42_G4 A-14 the row - text copied, photos one at a time, the missing file left out, round_sent counted`() {
        val loop = testSnapLoop()
        snap("p1", MealSlot.BREAKFAST)
        snap("p2", MealSlot.LUNCH)
        snap("p3", MealSlot.SNACK, file = false)
        val pending = listOf(
            PendingItem("p1", MealSlot.BREAKFAST, 8 * 60 + 10, "photos/p1.jpg", false, emptyList()),
            PendingItem("p2", MealSlot.LUNCH, 13 * 60 + 10, "photos/p2.jpg", false, emptyList()),
            PendingItem("p3", MealSlot.SNACK, 16 * 60, "photos/p3.jpg", true, emptyList()),
        )
        val sent = mutableListOf<Intent>()
        val vm = ClaudeRoundViewModel(SavedStateHandle(), food, settings(), loop)
        content = true
        compose.setContent {
            KalilTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalRoundSend provides { _, i ->
                        sent += i
                        ClaudeHandoff.Outcome.CLAUDE
                    },
                ) { ClaudeRoundRow("2026-11-07", pending, vm) }
            }
        }
        compose.onNode(hasText("Photos whose file is gone stay out")).assertExists()
        compose.onNode(hasText("Send all to Claude (2)")).performSemanticsAction(SemanticsActions.OnClick)
        until { sent.size == 1 }
        val clip = ctx.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString()
        val refs = runBlocking { food.pendingByRef() }.keys
        assertThat(refs).hasSize(2) // the photo without a file got no ref
        assertThat(clip).contains("1 · Breakfast · 08:10 · ref photo-")
        assertThat(clip).contains("2 · Lunch · 13:10 · ref photo-")
        assertThat(clip).endsWith("Answer with a separate kalil block for each photo, with its ref")
        assertThat(clip).startsWith("KALIL-INSTRUCTIONS") // his Project isn't set up
        assertThat(sent[0].action).isEqualTo(Intent.ACTION_SEND)
        assertThat(sent[0].getStringExtra(Intent.EXTRA_TEXT)).startsWith("1 · Breakfast")
        compose.onNode(hasText("Send photo 2 of 2")).performSemanticsAction(SemanticsActions.OnClick)
        until { sent.size == 2 }
        assertThat(sent[1].getStringExtra(Intent.EXTRA_TEXT)).startsWith("2 · Lunch")
        val events = runBlocking { loop.events() }.filter { it.type == LoopEventType.ROUND_SENT }
        assertThat(events.single().count).isEqualTo(2)
    }

    @Test
    fun `F42_I3 R6 a half-sent round from yesterday never drives today's button`() {
        snap("y1", MealSlot.DINNER, day = "2026-11-06")
        snap("y2", MealSlot.SNACK, day = "2026-11-06")
        snap("t1", MealSlot.LUNCH)
        val yesterday = listOf(
            PendingItem("y1", MealSlot.DINNER, 20 * 60, "photos/y1.jpg", false, emptyList()),
            PendingItem("y2", MealSlot.SNACK, 21 * 60, "photos/y2.jpg", false, emptyList()),
        )
        val vm = ClaudeRoundViewModel(SavedStateHandle(), food, settings(), testSnapLoop())
        runBlocking {
            vm.start("2026-11-06", yesterday.map { it to ("Dinner" to "20:00") }, null, "ask")
        }
        vm.sent(1) // 1 of 2 sent on the morning card
        val today = listOf(PendingItem("t1", MealSlot.LUNCH, 13 * 60, "photos/t1.jpg", false, emptyList()))
        val sent = mutableListOf<Intent>()
        content = true
        compose.setContent {
            KalilTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalRoundSend provides { _, i ->
                        sent += i
                        ClaudeHandoff.Outcome.CLAUDE
                    },
                ) { ClaudeRoundRow("2026-11-07", today, vm) }
            }
        }
        compose.onNode(hasText("Send all to Claude (1)")).performSemanticsAction(SemanticsActions.OnClick)
        until { sent.size == 1 }
        assertThat(sent.single().getStringExtra(Intent.EXTRA_TEXT)).startsWith("1 · Lunch")
        assertThat(vm.plan.value!!.photos.map { it.entryId }).containsExactly("t1")
    }

    @Test
    fun `F42_E1 with Send several at once on - one ACTION_SEND_MULTIPLE with every photo and the text`() {
        snap("p1", MealSlot.BREAKFAST)
        snap("p2", MealSlot.LUNCH)
        val s = settings()
        runBlocking { s.setRoundMultiShare(true) }
        val pending = listOf(
            PendingItem("p1", MealSlot.BREAKFAST, 8 * 60, "photos/p1.jpg", false, emptyList()),
            PendingItem("p2", MealSlot.LUNCH, 13 * 60, "photos/p2.jpg", false, emptyList()),
        )
        val sent = mutableListOf<Intent>()
        val vm = ClaudeRoundViewModel(SavedStateHandle(), food, s, testSnapLoop())
        until { vm.multiShare.value }
        content = true
        compose.setContent {
            KalilTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalRoundSend provides { _, i ->
                        sent += i
                        ClaudeHandoff.Outcome.CLAUDE
                    },
                ) { ClaudeRoundRow("2026-11-07", pending, vm) }
            }
        }
        compose.onNode(hasText("Send all to Claude (2)")).performSemanticsAction(SemanticsActions.OnClick)
        until { sent.size == 1 }
        val multi = sent.single()
        assertThat(multi.action).isEqualTo(Intent.ACTION_SEND_MULTIPLE)
        @Suppress("DEPRECATION")
        assertThat(multi.getParcelableArrayListExtra<android.net.Uri>(Intent.EXTRA_STREAM)).hasSize(2)
        assertThat(multi.clipData!!.itemCount).isEqualTo(2)
        assertThat(multi.getStringExtra(Intent.EXTRA_TEXT)).contains("2 · Lunch")
        until { vm.plan.value?.done == true }
    }

    @Test
    fun `F42_I2 process death after 1 of 3 - the first stays CONFIRMED, the queue resumes at photo 2`() {
        snap("p1", MealSlot.BREAKFAST)
        snap("p2", MealSlot.LUNCH)
        snap("p3", MealSlot.SNACK)
        val (r1, r2, r3) = refs("p1", "p2", "p3")
        val text = listOf(block(r1, "Eggs", 300), block(r2, "Rice", 600), block(r3, "Apple", 90)).joinToString("\n")
        val handle = SavedStateHandle()
        val vm = importVm(text, handle)
        vm.ready()
        vm.confirm("oil")
        until { vm.state.value.round?.index == 2 }
        // The process dies: a new view model from the saved state only (the answer and the step are in it).
        val again =
            ClaudeMealViewModel(handle, ClaudeMealInbox(), food, settings(), t.dayClock, UndoEvents(), testSnapLoop())
        again.ready()
        assertThat(again.state.value.round!!.index).isEqualTo(2)
        assertThat(again.state.value.review.items.single().item.name).isEqualTo("Rice")
        assertThat(entry("p1").entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
        assertThat(entry("p2").entry.aiStatus).isEqualTo(AiStatus.PENDING)
    }

    @Test
    fun `F42_B3 one merged block with no refs for three photos - the 1-6 rule, one meal, the photos stay pending`() {
        snap("p1", MealSlot.BREAKFAST)
        snap("p2", MealSlot.LUNCH)
        snap("p3", MealSlot.DINNER)
        refs("p1", "p2", "p3")
        val vm = importVm(block(null, "Everything", 1200).replace("\"v\":1,", "\"v\":1,\"slot\":\"snack\","))
        vm.ready()
        assertThat(vm.state.value.round).isNull()
        assertThat(vm.state.value.completes).isNull() // no pending photo in the snack
        vm.confirm("oil")
        until { live().size == 4 }
        assertThat(live().count { it.entry.aiStatus == AiStatus.PENDING }).isEqualTo(3)
    }
}
