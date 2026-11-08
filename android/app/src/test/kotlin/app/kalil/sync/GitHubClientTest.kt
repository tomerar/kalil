package app.kalil.sync

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Test

class GitHubClientTest {
    private val fake = FakeGitHub()
    private val server = MockWebServer().apply {
        dispatcher = fake
        start()
    }
    private val client = GitHubClient(OkHttpClient(), "t0k", "o/r", baseUrl = server.url("/").toString())

    @After fun stop() = server.close()

    @Test
    fun `empty repo is bootstrapped, then a batch is one commit and deletes work`() = runTest {
        fake.empty = true
        val r = client.commit(
            listOf(
                RepoFile("days/2026/11/2026-11-07.json", "{}".toByteArray()),
                RepoFile("state/now.json", "{\"a\":1}".toByteArray()),
            ),
            "sync",
        )
        assertThat(r).isInstanceOf(GitHubResult.Ok::class.java)
        assertThat(fake.commits).hasSize(1)
        assertThat(fake.files.keys).containsAtLeast("README.md", "days/2026/11/2026-11-07.json", "state/now.json")
        client.commit(listOf(RepoFile("state/now.json", null)), "delete")
        assertThat(fake.files).doesNotContainKey("state/now.json")
        assertThat(server.takeRequest().headers["Authorization"]).isEqualTo("Bearer t0k")
    }

    @Test
    fun `F07_B4 concurrent Claude commit - batch is rebuilt on the new head, Claude's file survives`() = runTest {
        fake.externalCommit("README.md", "x")
        fake.racesLeft = 1
        val r = client.commit(listOf(RepoFile("state/now.json", "{}".toByteArray())), "sync")
        assertThat(r).isInstanceOf(GitHubResult.Ok::class.java)
        assertThat(fake.files.keys).containsAtLeast("outbox/race.json", "state/now.json")
    }

    @Test
    fun `read with ETag, list directories, not found, bad token`() = runTest {
        fake.externalCommit("memory/coach-notes.md", "# Focus")
        fake.externalCommit("outbox/2026-11-07/m1.json", "{}")
        val first = client.read("memory/coach-notes.md") as GitHubResult.Ok
        assertThat(String(first.value.first.bytes)).isEqualTo("# Focus")
        assertThat(client.read("memory/coach-notes.md", etag = first.value.second)).isEqualTo(GitHubResult.NotModified)
        assertThat((client.list("outbox") as GitHubResult.Ok).value).containsExactly("2026-11-07" to true)
        assertThat(client.read("nope.md")).isEqualTo(GitHubResult.NotFound)
        fake.tokenOk = false
        assertThat(client.read("memory/coach-notes.md")).isEqualTo(GitHubResult.Unauthorized)
    }
}
