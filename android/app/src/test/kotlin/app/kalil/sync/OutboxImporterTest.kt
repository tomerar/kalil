package app.kalil.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MessagePriority
import app.kalil.core.model.MessageType
import app.kalil.data.TestDb
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T054: outbox files → claude_message; invalid skipped; folders > 14 days deleted. Clock: 2026-11-07 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class OutboxImporterTest {
    private val t = TestDb()
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }
    private val client = GitHubClient(OkHttpClient(), "t0k", "o/r", baseUrl = server.url("/").toString())

    @After fun close() {
        t.close()
        server.close()
    }

    @Test
    fun `imports every valid fixture once, skips invalid, cleans old folders`() = runTest {
        FIXTURES.forEach { fake.externalCommit("outbox/2026-11-07/$it", fixture(it)) }
        fake.externalCommit("outbox/2026-10-01/old.json", fixture("nudge.json"))
        fake.externalCommit("memory/coach-notes.md", "keep")
        val importer = OutboxImporter(t.db, t.dayClock)

        assertThat(importer.run(client)).isEqualTo(GitHubResult.Ok(Unit))
        val stored = t.db.claudeMessageDao().all()
        assertThat(stored.map { it.remoteId }).containsExactly(
            "2026-11-07T14:02-lunch-oil",
            "2026-11-07T15:00-water",
            "2026-11-07T19:00-cutoff",
            "2026-11-07T23:00-summary",
            "2026-11-07T20:00-snacks",
            "2026-11-07T21:00-dinner",
        )
        val correction = stored.single { it.type == MessageType.CORRECTION }
        assertThat(correction.proposedChangeJson).contains("ADD_ITEM")
        assertThat(correction.cardJson).contains("diff")
        assertThat(correction.quickRepliesJson).isEqualTo("""["No oil","More oil"]""")
        assertThat(stored.single { it.type == MessageType.ALERT }.priority).isEqualTo(MessagePriority.HIGH)
        assertThat(fake.files.keys).doesNotContain("outbox/2026-10-01/old.json")
        assertThat(fake.files.keys).contains("memory/coach-notes.md")

        importer.run(client) // nothing new → no duplicates
        assertThat(t.db.claudeMessageDao().all()).hasSize(6)
    }

    @Test
    fun `F07_M6 basedOn (A3) is kept with the proposal - absent in older messages`() {
        val now = t.clock.millis()
        val m = OutboxImporter.parse(fixture("correction-basedon.json"), now)!!
        assertThat(
            app.kalil.claude.ClaudeActions.basedOnUpdatedAt(m.proposedChangeJson, "e1"),
        ).isEqualTo(1794100000000L)
        assertThat(app.kalil.claude.ClaudeActions.basedOnUpdatedAt(m.proposedChangeJson, "other")).isNull()
        assertThat(app.kalil.claude.ClaudeActions.parseProposal(m.proposedChangeJson)).isNotNull()
        val old = OutboxImporter.parse(fixture("correction.json"), now)!!
        assertThat(app.kalil.claude.ClaudeActions.basedOnUpdatedAt(old.proposedChangeJson, "e1")).isNull()
    }

    @Test
    fun `validation - bad enum, bad time, oversized title, expiry before delivery`() {
        val ok = fixture("nudge.json")
        assertThat(OutboxImporter.parse(ok, 1L)).isNotNull()
        assertThat(OutboxImporter.parse(ok.replace("\"NUDGE\"", "\"SHOUT\""), 1L)).isNull()
        assertThat(OutboxImporter.parse(ok.replace("2026-11-07T15:05:00+07:00", "15:05"), 1L)).isNull()
        assertThat(OutboxImporter.parse(ok.replace("Glass of water now", "x".repeat(300)), 1L)).isNull()
        assertThat(OutboxImporter.parse("not json", 1L)).isNull()
        assertThat(OutboxImporter.parse(ok.replace("2026-11-07T15:00-water", "../../profile"), 1L)).isNull()
        assertThat(OutboxImporter.parse(ok.replace("2026-11-07T15:00-water", "a/b"), 1L)).isNull()
        val earlyExpiry = ok.replace("2026-11-07T17:00:00+07:00", "2026-11-07T15:00:00+07:00")
        assertThat(OutboxImporter.parse(earlyExpiry, 1L)!!.expiresAt).isNull()
    }

    companion object {
        val FIXTURES = listOf(
            "correction.json",
            "nudge.json",
            "alert.json",
            "summary.json",
            "insight.json",
            "question.json",
            "invalid-missing-deliverAt.json",
        )

        fun fixture(name: String): String =
            OutboxImporterTest::class.java.getResource("/fixtures/outbox/$name")!!.readText()
    }
}
