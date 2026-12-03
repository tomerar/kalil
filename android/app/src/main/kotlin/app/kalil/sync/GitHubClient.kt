package app.kalil.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64

/** A change to commit: [bytes] null = delete the path. */
data class RepoFile(val path: String, val bytes: ByteArray?)

/** A file read from the repo. */
data class RemoteFile(val path: String, val bytes: ByteArray, val sha: String)

sealed interface GitHubResult<out T> {
    data class Ok<T>(val value: T) : GitHubResult<T>

    /** 304 Not Modified (ETag matched) — nothing new. */
    data object NotModified : GitHubResult<Nothing>

    data object NotFound : GitHubResult<Nothing>

    /** Bad/expired token or no access to the repo: owner must fix Settings › Claude sync. */
    data object Unauthorized : GitHubResult<Nothing>

    /** Network, rate limit or server error — retry later. */
    data class Retry(val reason: String) : GitHubResult<Nothing>
}

class GitHubException(val result: GitHubResult<Nothing>) : Exception(result.toString())

/**
 * Minimal GitHub client for the private kalil-data repo (T048, contracts/data-repo-layout.md).
 * Writes use the Git Data API — blobs → tree → commit → ref — so one sync batch is ONE commit
 * and atomic. A concurrent writer (Claude's hourly run) makes the ref update fail; the batch is
 * then rebuilt on the new head (retries). Reads are ETag-aware.
 */
class GitHubClient(
    private val http: OkHttpClient,
    private val token: String,
    /** "owner/repo" */
    private val repo: String,
    private val branch: String = "main",
    private val baseUrl: String = BASE_URL,
) {
    private val api = "${baseUrl.trimEnd('/')}/repos/$repo"

    /**
     * 010 FR-L12 (A-18): `GET /repos/{repo}` — Ok(true) only for a private repo; 404 = not found or the token can't
     * see it; 401/403 = the token; anything else is a retry (never taken for "public"). Needs only Metadata:read.
     */
    suspend fun isPrivate(): GitHubResult<Boolean> = withContext(Dispatchers.IO) {
        guard {
            val repoJson = call("GET", api).jsonObject
            val private = repoJson["private"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
                ?: throw GitHubException(GitHubResult.Retry("no visibility in the reply"))
            GitHubResult.Ok(private)
        }
    }

    /** Commits all [files] in one commit. Returns the new commit sha. */
    suspend fun commit(files: List<RepoFile>, message: String): GitHubResult<String> = withContext(Dispatchers.IO) {
        guard {
            var attempt = 0
            while (true) {
                attempt++
                val head = headCommit() ?: run {
                    bootstrap()
                    headCommit() ?: throw GitHubException(GitHubResult.Retry("empty repo"))
                }
                val baseTree = call(
                    "GET",
                    "$api/git/commits/$head",
                ).jsonObject["tree"]!!.jsonObject["sha"]!!.jsonPrimitive.content
                val tree = buildJsonObject {
                    put("base_tree", baseTree)
                    putJsonArray("tree") {
                        files.forEach { f ->
                            addJsonObject {
                                put("path", f.path)
                                put("mode", "100644")
                                put("type", "blob")
                                if (f.bytes == null) put("sha", JsonNull) else put("sha", blob(f.bytes))
                            }
                        }
                    }
                }
                val treeSha = call("POST", "$api/git/trees", tree).jsonObject["sha"]!!.jsonPrimitive.content
                val commit = buildJsonObject {
                    put("message", message)
                    put("tree", treeSha)
                    putJsonArray("parents") { add(kotlinx.serialization.json.JsonPrimitive(head)) }
                }
                val commitSha = call("POST", "$api/git/commits", commit).jsonObject["sha"]!!.jsonPrimitive.content
                val moved = runCatching {
                    call(
                        "PATCH",
                        "$api/git/refs/heads/$branch",
                        buildJsonObject {
                            put("sha", commitSha)
                            put("force", false)
                        },
                    )
                }.exceptionOrNull()
                if (moved == null) return@guard GitHubResult.Ok(commitSha)
                // 422 = not a fast-forward: Claude committed meanwhile → rebuild on the new head.
                if (attempt >= MAX_ATTEMPTS || (moved as? HttpException)?.code != HTTP_UNPROCESSABLE) throw moved
            }
            @Suppress("UNREACHABLE_CODE")
            GitHubResult.Retry("unreachable")
        }
    }

    /** Reads one file. [etag] from a previous read → NotModified when unchanged. */
    suspend fun read(
        path: String,
        etag: String? = null,
    ): GitHubResult<Pair<RemoteFile, String?>> = withContext(Dispatchers.IO) {
        guard {
            val req = Request.Builder().url("$api/contents/$path?ref=$branch").headers()
                .apply { if (etag != null) header("If-None-Match", etag) }.build()
            http.newCall(req).execute().use { r ->
                when {
                    r.code == HTTP_NOT_MODIFIED -> GitHubResult.NotModified
                    r.code == HTTP_NOT_FOUND -> GitHubResult.NotFound
                    else -> {
                        val body = r.check()
                        val o = json.parseToJsonElement(body).jsonObject
                        val content = o["content"]!!.jsonPrimitive.content.replace("\n", "")
                        GitHubResult.Ok(
                            RemoteFile(path, Base64.getDecoder().decode(content), o["sha"]!!.jsonPrimitive.content) to
                                r.header("ETag"),
                        )
                    }
                }
            }
        }
    }

    /** Reads a file's raw bytes — works above the Contents API's 1 MB JSON limit (the snapshot, photos). */
    suspend fun readRaw(path: String): GitHubResult<ByteArray> = withContext(Dispatchers.IO) {
        guard {
            val req = Request.Builder().url("$api/contents/$path?ref=$branch").headers()
                .header("Accept", "application/vnd.github.raw+json").build()
            http.newCall(req).execute().use { r ->
                if (r.code == HTTP_NOT_FOUND) return@use GitHubResult.NotFound
                val bytes = r.body.bytes()
                if (!r.isSuccessful) throw HttpException(r.effectiveCode(), "HTTP ${r.code}")
                GitHubResult.Ok(bytes)
            }
        }
    }

    /** Lists a directory: names of files and sub-directories. NotFound when it doesn't exist. */
    suspend fun list(path: String): GitHubResult<List<Pair<String, Boolean>>> = withContext(Dispatchers.IO) {
        guard {
            val req = Request.Builder().url("$api/contents/$path?ref=$branch").headers().build()
            http.newCall(req).execute().use { r ->
                if (r.code == HTTP_NOT_FOUND) return@use GitHubResult.NotFound
                val arr = json.parseToJsonElement(r.check()) as? JsonArray ?: return@use GitHubResult.NotFound
                GitHubResult.Ok(
                    arr.map {
                        it.jsonObject["name"]!!.jsonPrimitive.content to
                            (it.jsonObject["type"]!!.jsonPrimitive.content == "dir")
                    },
                )
            }
        }
    }

    private fun headCommit(): String? = try {
        call("GET", "$api/git/ref/heads/$branch").jsonObject["object"]!!.jsonObject["sha"]!!.jsonPrimitive.content
    } catch (e: HttpException) {
        // 404/409: the repo is empty (no commits yet).
        if (e.code == HTTP_NOT_FOUND || e.code == HTTP_CONFLICT) null else throw e
    }

    /** The Git Data API refuses an empty repo; the Contents API creates the first commit. */
    private fun bootstrap() {
        val readme = Base64.getEncoder().encodeToString(
            "# kalil-data\n\nKalil's data and Claude's memory. See README in the app repo.\n".toByteArray(),
        )
        call(
            "PUT",
            "$api/contents/README.md",
            buildJsonObject {
                put("message", "init")
                put("content", readme)
                put("branch", branch)
            },
        )
    }

    private fun blob(bytes: ByteArray): String = call(
        "POST",
        "$api/git/blobs",
        buildJsonObject {
            put("content", Base64.getEncoder().encodeToString(bytes))
            put("encoding", "base64")
        },
    ).jsonObject["sha"]!!.jsonPrimitive.content

    private class HttpException(val code: Int, message: String) : IOException(message)

    private fun call(method: String, url: String, body: JsonObject? = null): JsonElement {
        val rb = body?.toString()?.toRequestBody(JSON_TYPE)
        val req = Request.Builder().url(url).headers().method(method, rb).build()
        return http.newCall(req).execute().use { json.parseToJsonElement(it.check()) }
    }

    private fun okhttp3.Response.check(): String {
        val text = body.string()
        if (!isSuccessful) throw HttpException(effectiveCode(), "HTTP $code")
        return text
    }

    /** GitHub rate limits answer 403/429 with these headers: retry later, it's not a bad token (review L1). */
    private fun okhttp3.Response.effectiveCode(): Int {
        val limited = header("x-ratelimit-remaining") == "0" || header("retry-after") != null
        return if ((code == HTTP_FORBIDDEN || code == HTTP_TOO_MANY) && limited) HTTP_TOO_MANY else code
    }

    private fun Request.Builder.headers() = header("Authorization", "Bearer $token")
        .header("Accept", "application/vnd.github+json")
        .header("X-GitHub-Api-Version", "2022-11-28")

    private inline fun <T> guard(block: () -> GitHubResult<T>): GitHubResult<T> = try {
        block()
    } catch (e: GitHubException) {
        e.result
    } catch (e: HttpException) {
        when (e.code) {
            HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> GitHubResult.Unauthorized
            HTTP_NOT_FOUND -> GitHubResult.NotFound
            else -> GitHubResult.Retry(e.message ?: "HTTP")
        }
    } catch (e: IOException) {
        GitHubResult.Retry(e.javaClass.simpleName)
    } catch (e: IllegalArgumentException) {
        GitHubResult.Retry("bad response: ${e.message}")
    } catch (
        // A response missing an expected JSON field (`!!`) is treated as a transient bad reply.
        @Suppress("TooGenericExceptionCaught") e: NullPointerException,
    ) {
        GitHubResult.Retry("bad response: ${e.message}")
    }

    companion object {
        const val BASE_URL = "https://api.github.com"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
        private val json = Json { ignoreUnknownKeys = true }
        private const val MAX_ATTEMPTS = 3
        private const val HTTP_NOT_MODIFIED = 304
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403
        private const val HTTP_TOO_MANY = 429
        private const val HTTP_NOT_FOUND = 404
        private const val HTTP_CONFLICT = 409
        private const val HTTP_UNPROCESSABLE = 422
    }
}
