package app.kalil.qa

import android.Manifest
import android.os.Looper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.kalil.backup.BackupSeed
import app.kalil.backup.BackupService
import app.kalil.claude.ClaudeActions
import app.kalil.core.model.MessageFeedback
import app.kalil.core.model.MessageState
import app.kalil.data.entity.ClaudeMessageEntity
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.data.testLocal
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.notify.ClaudeNotifier
import app.kalil.sync.DataRepoExporter
import app.kalil.sync.FakeGitHub
import app.kalil.sync.GitHubClient
import app.kalil.sync.GitHubClientFactory
import app.kalil.sync.OutboxImporter
import app.kalil.sync.OutboxImporterTest
import app.kalil.sync.SyncOutcome
import app.kalil.sync.SyncService
import app.kalil.ui.claude.ClaudeFeedViewModel
import app.kalil.ui.claude.FeedMessage
import app.kalil.ui.components.ClaudeCardBody
import app.kalil.work.SyncScheduler
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog
import java.io.File

/**
 * QA F07 (Claude companion sync & messages, qa-flows.md) end to end: Room + SyncService + OutboxImporter
 * + ClaudeNotifier + Claude Feed against FakeGitHub. Clock: 2026-11-07 13:00 Bangkok.
 * Unit-level F07 cases live in GitHubClientTest (B4), SyncServiceTest (M2), ClaudeNotifierTest (G3, E2)
 * and core MessageDeliveryPolicyTest (E1, E2).
 */
@RunWith(AndroidJUnit4::class)
class F07ClaudeFlowTest : FlowTest() {
    @get:Rule val tmp = TemporaryFolder()
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }

    @Before fun setUp() {
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Dispatchers.setMain(UnconfinedTestDispatcher())
        WorkManagerTestInitHelper.initializeTestWorkManager(
            ctx,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    @After fun tearDown() {
        Dispatchers.resetMain()
        server.close()
    }

    private class Sync(val service: SyncService, val settings: SettingsStore)

    /** The production sync stack, configured (repo + token), talking to [fake]. */
    private suspend fun TestScope.sync(): Sync {
        val dir = tmp.newFolder()
        AeadConfig.register()
        val aead = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        val secrets = SecretStore(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "k.preferences_pb") },
            aead,
        )
        val settings = settings(backgroundScope)
        val local = testLocal()
        val exporter = DataRepoExporter(
            t.db,
            food,
            BackupService(ctx, t.db, t.clock, t.dayClock, settings, local) { error("no folder") },
            PhotoStore(ctx, t.dayClock),
            settings,
            t.dayClock,
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
        )
        val clients = GitHubClientFactory { token, repo ->
            GitHubClient(OkHttpClient(), token, repo, baseUrl = server.url("/").toString())
        }
        val service = SyncService(
            t.db,
            exporter,
            settings,
            secrets,
            t.dayClock,
            clients,
            setOf(OutboxImporter(t.db, t.dayClock)),
            local,
        )
        secrets.set(SecretKey.GITHUB_TOKEN, "t0k")
        settings.setDataRepo("o/r")
        local.adopt("o/r") // a phone that set up sync (SM-D-16: only an adopted phone imports and cleans up)
        return Sync(service, settings)
    }

    private fun actions() =
        ClaudeActions(t.db, food, LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock), t.clock)

    private fun notifier(settings: SettingsStore) =
        ClaudeNotifier(ctx, t.db, settings, t.dayClock).apply { createChannels() }

    private fun TestScope.feed(settings: SettingsStore, notifier: ClaudeNotifier): ClaudeFeedViewModel {
        val vm =
            ClaudeFeedViewModel(t.db, settings, actions(), t.dayClock, SyncScheduler(ctx, t.db, t.dayClock), notifier)
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    /** A fixture message as the importer stores it, due [deliverIn] ms from now (never expiring). */
    private suspend fun store(fixture: String, deliverIn: Long, remoteId: String? = null): ClaudeMessageEntity {
        val now = t.clock.millis()
        val m = OutboxImporter.parse(OutboxImporterTest.fixture(fixture), now)!!
        val stored = m.copy(remoteId = remoteId ?: m.remoteId, deliverAt = now + deliverIn, expiresAt = null)
        t.db.claudeMessageDao().upsert(stored)
        return stored
    }

    private fun json(path: String) = Json.parseToJsonElement(String(fake.files.getValue(path))).jsonObject

    @Test
    fun `F07_G1 push - day file, profile, now and the meal photo land in the data repo, contract-valid`() = runTest {
        BackupSeed.seed(t.db) // lunch e1 with photos/2026/11/e1.jpg, 250 ml water, 92.4 kg
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())
        PhotoStore(ctx, t.dayClock).file("photos/2026/11/e1.jpg")!!.apply { parentFile!!.mkdirs() }.writeBytes(jpeg)
        val s = sync()
        s.settings.setSharePhotos(true) // 010 A-16: photo sharing is his choice (off by default)

        assertThat(s.service.push()).isEqualTo(SyncOutcome.Done)

        assertThat(fake.commits).hasSize(1)
        assertThat(fake.files.keys).containsAtLeast("profile.json", "state/now.json", "snapshot/latest.json")
        val day = json("days/2026/11/2026-11-07.json")
        assertThat(day.keys).containsAtLeast(
            "day",
            "targetKcal",
            "eatenKcal",
            "proteinG",
            "meals",
            "waterMl",
            "waterGoalMl",
            "weightKg",
            "complete",
        )
        assertThat(day["day"]!!.jsonPrimitive.content).isEqualTo("2026-11-07")
        assertThat(day["waterMl"]!!.jsonPrimitive.content).isEqualTo("250")
        val photo = day["meals"]!!.jsonArray.single().jsonObject["photo"]!!.jsonPrimitive.content
        assertThat(fake.files.getValue(photo)).isEqualTo(jpeg) // the referenced photo is in the same commit
        fake.files.filterKeys { it.endsWith(".json") }.keys.forEach { json(it) } // every JSON file parses
        // Ownership rules: the app never writes Claude's paths.
        assertThat(fake.files.keys.filter { it.startsWith("outbox/") || it.startsWith("memory/") }).isEmpty()
    }

    @Test
    fun `F07_G2 outbox message - imported on pull, notified at deliverAt, then shown as a card in the feed`() =
        runTest {
            fake.externalCommit(
                "outbox/2026-11-07/2026-11-07T15:00-water.json",
                OutboxImporterTest.fixture("nudge.json"),
            )
            val s = sync()
            val n = notifier(s.settings)

            assertThat(s.service.pull()).isEqualTo(SyncOutcome.Done)
            assertThat(t.db.claudeMessageDao().all().map { it.remoteId }).containsExactly("2026-11-07T15:00-water")
            n.deliver() // 13:00 — deliverAt is 15:05
            assertThat(notifications()).isEmpty()

            hours(125 / 60.0) // 15:05
            n.deliver()
            val posted = notifications().single()
            assertThat(shadowOf(posted).contentTitle.toString()).isEqualTo("Glass of water now")
            assertThat(t.db.claudeMessageDao().all().single().state).isEqualTo(MessageState.NOTIFIED)

            val card = await(feed(s.settings, n).state) { it.days.isNotEmpty() }.days.single().items.single()
            assertThat(card.title).isEqualTo("Glass of water now")
            assertThat((card.card as ClaudeCardBody.Progress).rows.single().goal).isEqualTo(2500f)
        }

    @Test
    fun `F07_B1 broken JSON and unknown type are skipped and logged, the valid message is still imported`() =
        runTest {
            val nudge = OutboxImporterTest.fixture("nudge.json")
            fake.externalCommit("outbox/2026-11-07/a-broken.json", "{ \"id\": \"a-broken\", ")
            fake.externalCommit(
                "outbox/2026-11-07/b-unknown.json",
                nudge.replace("\"NUDGE\"", "\"SHOUT\"").replace("2026-11-07T15:00-water", "b-unknown"),
            )
            fake.externalCommit("outbox/2026-11-07/2026-11-07T15:00-water.json", nudge)
            val s = sync()
            ShadowLog.clear()

            assertThat(s.service.pull()).isEqualTo(SyncOutcome.Done)

            assertThat(t.db.claudeMessageDao().all().map { it.remoteId }).containsExactly("2026-11-07T15:00-water")
            assertThat(ShadowLog.getLogsForTag("KalilOutbox").map { it.msg }).containsAtLeast(
                "skipped invalid outbox file 2026-11-07/a-broken.json",
                "skipped invalid outbox file 2026-11-07/b-unknown.json",
            )
            assertThat(s.service.pull()).isEqualTo(SyncOutcome.Done) // a bad file never blocks later pulls
            assertThat(t.db.claudeMessageDao().all()).hasSize(1)
        }

    @Test
    fun `F07_B2 a proposal that fails validation shows can't apply and changes nothing`() = runTest {
        BackupSeed.seed(t.db)
        t.db.claudeMessageDao().clear()
        val m = store("correction.json", deliverIn = -MINUTE)
        t.db.claudeMessageDao().upsert(
            m.copy(proposedChangeJson = m.proposedChangeJson!!.replace("\"kcal\":120", "\"kcal\":99999")),
        )
        val itemsBefore = food.get("e1")!!.items
        val libraryBefore = t.db.libraryFoodDao().all()
        val s = sync()
        val vm = feed(s.settings, notifier(s.settings))
        await(vm.state) { it.pinned.isNotEmpty() }

        vm.accept(m.id)
        val shown = withContext(Dispatchers.Default) { withTimeout(WAIT_MILLIS) { vm.messages.first() } }

        assertThat(shown).isEqualTo(FeedMessage.INVALID) // snackbar: "Those values look off — tap Edit…"
        assertThat(food.get("e1")!!.items).isEqualTo(itemsBefore)
        assertThat(t.db.libraryFoodDao().all()).isEqualTo(libraryBefore)
        assertThat(t.db.claudeMessageDao().byId(m.id)!!.state).isNotEqualTo(MessageState.ACCEPTED)
        assertThat(await(vm.state) { true }.pinned.map { it.id }).containsExactly(m.id) // still there to edit
    }

    @Test
    fun `F07_B4 Claude commits during our push - commit rebuilt on the new head, Claude paths untouched`() =
        runTest {
            BackupSeed.seed(t.db)
            fake.externalCommit("memory/coach-notes.md", "# Focus: protein at breakfast")
            val s = sync()
            fake.racesLeft = 1 // Claude writes outbox/race.json between our commit and the ref update

            assertThat(s.service.push()).isEqualTo(SyncOutcome.Done)

            assertThat(fake.commits).hasSize(1)
            assertThat(String(fake.files.getValue("outbox/race.json"))).isEqualTo("{}")
            assertThat(String(fake.files.getValue("memory/coach-notes.md"))).isEqualTo("# Focus: protein at breakfast")
            assertThat(fake.files.keys).containsAtLeast("profile.json", "days/2026/11/2026-11-07.json")
        }

    @Test
    fun `F07_I1 connection drops mid-batch - nothing committed, the retry pushes the whole batch once`() = runTest {
        BackupSeed.seed(t.db)
        fake.externalCommit("memory/coach-notes.md", "# Focus")
        val before = fake.files.keys.toSet()
        val s = sync()
        fake.failBlobsAfter = 3 // 3 blobs uploaded, then the connection drops

        assertThat(s.service.push()).isEqualTo(SyncOutcome.Retry)
        assertThat(fake.commits).isEmpty() // no partial commit on main
        assertThat(fake.files.keys).isEqualTo(before)
        assertThat(s.settings.current().lastPushAt).isNull() // nothing marked as pushed → all resent
        assertThat(s.settings.current().syncError).isEqualTo(SyncService.ERROR_OFFLINE)

        assertThat(s.service.push()).isEqualTo(SyncOutcome.Done)
        assertThat(fake.commits).hasSize(1)
        assertThat(fake.files.keys).containsAtLeast(
            "profile.json",
            "state/now.json",
            "days/2026/11/2026-11-07.json",
            "snapshot/latest.json",
            "memory/coach-notes.md",
        )
        assertThat(s.settings.current().lastPushAt).isEqualTo(t.clock.millis())
    }

    @Test
    fun `F07_R1 reply, feedback and outcomes (acted and ignored) are exported to replies`() = runTest {
        BackupSeed.seed(t.db)
        t.db.claudeMessageDao().clear()
        val nudge = store("nudge.json", deliverIn = 0)
        val question = store("question.json", deliverIn = 0)
        val s = sync()
        val n = notifier(s.settings)
        n.deliver() // both notified (one bundle)
        actions().reply(nudge.id, "Done")
        actions().feedback(nudge.id, MessageFeedback.UP)
        hours(3)
        n.deliver() // the question got no reaction for 3 h → IGNORED

        assertThat(s.service.push()).isEqualTo(SyncOutcome.Done)

        val acted = json("replies/${nudge.remoteId}.json")
        assertThat(acted["replyText"]!!.jsonPrimitive.content).isEqualTo("Done")
        assertThat(acted["feedback"]!!.jsonPrimitive.content).isEqualTo("UP")
        assertThat(acted["outcome"]!!.jsonPrimitive.content).isEqualTo("ACTED")
        assertThat(acted.keys).contains("actedAt")
        val ignored = json("replies/${question.remoteId}.json")
        assertThat(ignored["outcome"]!!.jsonPrimitive.content).isEqualTo("IGNORED")
        assertThat(ignored.keys).contains("notifiedAt")
    }

    /** Real-time poll from the Robolectric main thread (Room and WorkManager resume on their own threads). */
    private suspend fun <T> await(flow: Flow<T>, predicate: (T) -> Boolean): T {
        val deadline = System.currentTimeMillis() + WAIT_MILLIS
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val value = withContext(Dispatchers.Default) { flow.first() }
            if (predicate(value)) return value
            check(System.currentTimeMillis() < deadline) { "timed out waiting; last value: $value" }
            Thread.sleep(POLL_MILLIS)
        }
    }

    private companion object {
        const val MINUTE = 60_000L
        const val WAIT_MILLIS = 20_000L
        const val POLL_MILLIS = 50L
    }
}
