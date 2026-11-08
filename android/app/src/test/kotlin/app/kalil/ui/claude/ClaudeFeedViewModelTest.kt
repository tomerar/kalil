package app.kalil.ui.claude

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.backup.BackupSeed
import app.kalil.claude.ClaudeActions
import app.kalil.core.model.MessageOutcome
import app.kalil.core.model.MessageState
import app.kalil.core.model.MessageType
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.LibraryRepository
import app.kalil.sync.OutboxImporter
import app.kalil.sync.OutboxImporterTest
import app.kalil.ui.components.ClaudeCardBody
import app.kalil.ui.components.Feedback
import app.kalil.work.SyncScheduler
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/** T056: the feed shows delivered messages by day, pins open corrections, filters, and records reactions. */
@RunWith(AndroidJUnit4::class)
class ClaudeFeedViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val minute = 60_000L

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private suspend fun store(
        fixture: String,
        deliverIn: Long,
        change: (app.kalil.data.entity.ClaudeMessageEntity) -> app.kalil.data.entity.ClaudeMessageEntity = {
            it
        },
    ) {
        val now = t.clock.millis()
        val m = OutboxImporter.parse(OutboxImporterTest.fixture(fixture), now)!!
        t.db.claudeMessageDao().upsert(
            change(m.copy(remoteId = "x-" + m.remoteId, deliverAt = now + deliverIn, expiresAt = null)),
        )
    }

    @Test
    fun `pinned correction, cards by day, future and expired hidden, filters, reactions`() = runTest {
        BackupSeed.seed(t.db)
        t.db.claudeMessageDao().clear()
        store("correction.json", deliverIn = -5 * minute)
        store("nudge.json", deliverIn = -minute)
        store("summary.json", deliverIn = -26 * 60 * minute) // yesterday
        store("insight.json", deliverIn = 30 * minute) // not yet due → hidden
        store("alert.json", deliverIn = -2 * minute) { it.copy(state = MessageState.EXPIRED) }
        val settings =
            SettingsStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(tmp.newFolder(), "s.preferences_pb")
                },
            )
        val food = FoodRepository(t.db, t.dayClock)
        val actions = ClaudeActions(t.db, food, LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock), t.clock)
        val notifier = app.kalil.notify.ClaudeNotifier(context, t.db, settings, t.dayClock)
        val vm =
            ClaudeFeedViewModel(t.db, settings, actions, t.dayClock, SyncScheduler(context, t.db, t.dayClock), notifier)
        backgroundScope.launch { vm.state.collect {} }

        var s = await(vm.state) { it.pinned.isNotEmpty() }
        assertThat(s.pinned.single().proposal!!.rows.single().new).isEqualTo("760")
        val correctionId = s.pinned.single().id
        assertThat(s.days.map { it.day.toString() }).containsExactly("2026-11-07", "2026-11-06").inOrder()
        val nudge = s.days.first().items.single()
        assertThat(nudge.type).isEqualTo(MessageType.NUDGE)
        assertThat((nudge.card as ClaudeCardBody.Progress).rows.single().goal).isEqualTo(2500f)
        assertThat(nudge.quickReplies).containsExactly("Done", "Later")
        assertThat(s.nextRun).isEqualTo("14:00")

        vm.setFilter(FeedFilter.SUMMARIES)
        s = await(vm.state) { it.filter == FeedFilter.SUMMARIES }
        assertThat(s.pinned).isEmpty()
        assertThat(s.days.flatMap { it.items }.map { it.type }).containsExactly(MessageType.SUMMARY)
        assertThat(s.days.single().items.single().card).isInstanceOf(ClaudeCardBody.Table::class.java)

        vm.setFilter(FeedFilter.ALL)
        vm.reply(nudge.id, "Done")
        vm.feedback(nudge.id, Feedback.UP)
        val stored = await(t.db.claudeMessageDao().observeAll()) { all ->
            all.any { it.id == nudge.id && it.replyText != null && it.feedback != null }
        }.single { it.id == nudge.id }
        assertThat(stored.replyText).isEqualTo("Done")
        assertThat(stored.outcome).isEqualTo(MessageOutcome.ACTED)
        assertThat(stored.feedback).isEqualTo(app.kalil.core.model.MessageFeedback.UP)

        vm.dismiss(correctionId)
        s = await(vm.state) { it.pinned.isEmpty() && it.filter == FeedFilter.ALL }
        assertThat(s.days.first().items.map { it.type }).contains(MessageType.CORRECTION) // still in history, unpinned
    }

    /**
     * Polls in real time from the test (= Robolectric main) thread, draining the main looper between
     * checks: Room resumes from its own threads and WorkManager posts to the main looper, so neither
     * runTest's virtual clock nor a background wait sees progress reliably (CI flake).
     */
    private suspend fun <T> await(flow: kotlinx.coroutines.flow.Flow<T>, predicate: (T) -> Boolean): T {
        val deadline = System.currentTimeMillis() + WAIT_MILLIS
        while (true) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val value = kotlinx.coroutines.withContext(Dispatchers.Default) { flow.first() }
            if (predicate(value)) return value
            check(System.currentTimeMillis() < deadline) { "timed out waiting; last value: $value" }
            Thread.sleep(POLL_MILLIS)
        }
    }

    private companion object {
        const val WAIT_MILLIS = 20_000L
        const val POLL_MILLIS = 50L
    }
}
