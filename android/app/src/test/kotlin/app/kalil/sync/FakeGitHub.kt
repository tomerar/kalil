package app.kalil.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger

/**
 * In-memory fake of the GitHub REST endpoints GitHubClient uses (never the real API in tests).
 * [files] is the content of `main`; [racesLeft] simulates Claude committing between our
 * commit creation and ref update (ref PATCH answers 422); [failBlobsAfter] drops the connection
 * mid-batch (QA F07 I1).
 */
class FakeGitHub(var empty: Boolean = false) : Dispatcher() {
    val files = linkedMapOf<String, ByteArray>()
    val commits = mutableListOf<String>()
    var racesLeft = 0
    var tokenOk = true

    /** 010 FR-L12: what `GET /repos/o/r` says — true private, false public, null 404 (not found / not visible). */
    var isPrivate: Boolean? = true

    /** `GET /repos/o/r` calls seen (the privacy check). */
    val repoChecks = AtomicInteger()

    /** After this many more blob uploads, the next one fails once with 502 (-1 = never). */
    var failBlobsAfter = -1

    /** The paths each landed commit wrote (one set per commit on main, in order) — what a push sent (F28). */
    val pushed = mutableListOf<Set<String>>()

    /** Runs once on the server thread at the next blob upload: something happening mid-upload (F28 M1). */
    @Volatile var onBlob: (() -> Unit)? = null
    private val treePaths = mutableMapOf<String, Set<String>>()
    private val commitPaths = mutableMapOf<String, Set<String>>()
    private val blobs = mutableMapOf<String, ByteArray>()
    private val trees = mutableMapOf<String, Map<String, ByteArray>>()
    private val commitTrees = mutableMapOf<String, Map<String, ByteArray>>()
    private val ids = AtomicInteger()
    private var head: String? = null

    private fun id(p: String) = "$p${ids.incrementAndGet()}"

    private fun ok(body: String, code: Int = 200, etag: String? = null) =
        MockResponse.Builder().code(code).body(body).apply { if (etag != null) addHeader("ETag", etag) }.build()

    /** Simulates Claude writing a file directly on main. */
    fun externalCommit(path: String, content: String) {
        files[path] = content.toByteArray()
        val c = id("c")
        commitTrees[c] = files.toMap()
        head = c
    }

    override fun dispatch(request: RecordedRequest): MockResponse {
        if (!tokenOk) return ok("""{"message":"Bad credentials"}""", 401)
        val path = request.url.encodedPath.substringAfter("/repos/o/r")
        val body = request.body?.utf8()?.let { if (it.isBlank()) null else Json.parseToJsonElement(it).jsonObject }
        return when {
            request.method == "GET" && path.isEmpty() -> {
                repoChecks.incrementAndGet()
                isPrivate?.let { ok("""{"full_name":"o/r","private":$it}""") } ?: ok("""{"message":"Not Found"}""", 404)
            }
            request.method == "GET" && path == "/git/ref/heads/main" ->
                if (empty || head == null) {
                    ok("""{"message":"Git Repository is empty."}""", 409)
                } else {
                    ok("""{"object":{"sha":"$head"}}""")
                }
            request.method == "PUT" && path == "/contents/README.md" -> {
                empty = false
                files["README.md"] = Base64.getDecoder().decode(body!!["content"]!!.jsonPrimitive.content)
                val c = id("c")
                commitTrees[c] = files.toMap()
                head = c
                ok("""{"commit":{"sha":"$c"}}""", 201)
            }
            request.method == "GET" && path.startsWith("/git/commits/") -> {
                val c = path.substringAfterLast('/')
                val t = id("t")
                trees[t] = commitTrees.getValue(c)
                ok("""{"tree":{"sha":"$t"}}""")
            }
            request.method == "POST" && path == "/git/blobs" -> {
                onBlob?.also { onBlob = null }?.invoke()
                if (failBlobsAfter == 0) {
                    failBlobsAfter = -1
                    return ok("""{"message":"connection reset"}""", 502)
                }
                if (failBlobsAfter > 0) failBlobsAfter--
                val b = id("b")
                blobs[b] = Base64.getDecoder().decode(body!!["content"]!!.jsonPrimitive.content)
                ok("""{"sha":"$b"}""", 201)
            }
            request.method == "POST" && path == "/git/trees" -> {
                val base = trees.getValue(body!!["base_tree"]!!.jsonPrimitive.content).toMutableMap()
                body["tree"]!!.jsonArray.forEach { e ->
                    val o = e.jsonObject
                    val p = o["path"]!!.jsonPrimitive.content
                    if (o["sha"] is JsonNull) {
                        base.remove(p)
                    } else {
                        base[p] =
                            blobs.getValue(o["sha"]!!.jsonPrimitive.content)
                    }
                }
                val t = id("t")
                trees[t] = base
                treePaths[t] = body["tree"]!!.jsonArray.map { it.jsonObject["path"]!!.jsonPrimitive.content }.toSet()
                ok("""{"sha":"$t"}""", 201)
            }
            request.method == "POST" && path == "/git/commits" -> {
                val c = id("c")
                commitTrees[c] = trees.getValue(body!!["tree"]!!.jsonPrimitive.content)
                commitPaths[c] = treePaths[body["tree"]!!.jsonPrimitive.content].orEmpty()
                ok("""{"sha":"$c"}""", 201)
            }
            request.method == "PATCH" && path == "/git/refs/heads/main" -> {
                if (racesLeft > 0) {
                    racesLeft--
                    externalCommit("outbox/race.json", "{}")
                    return ok("""{"message":"Update is not a fast forward"}""", 422)
                }
                val c = body!!["sha"]!!.jsonPrimitive.content
                head = c
                commits += c
                pushed += commitPaths[c].orEmpty()
                files.clear()
                files.putAll(commitTrees.getValue(c))
                ok("""{"object":{"sha":"$c"}}""")
            }
            request.method == "GET" && path.startsWith("/contents/") -> {
                val p = path.removePrefix("/contents/").trimEnd('/')
                val content = files[p]
                val etag = "\"${content?.contentHashCode()}\""
                when {
                    content != null && request.headers["If-None-Match"] == etag -> ok("", 304)
                    content != null && request.headers["Accept"] == "application/vnd.github.raw+json" ->
                        MockResponse.Builder().code(200).body(okio.Buffer().write(content)).build()
                    content != null -> ok(
                        """{"sha":"s${content.contentHashCode()}","content":"${Base64.getMimeEncoder().encodeToString(
                            content,
                        ).replace("\r\n", "\\n")}"}""",
                        etag = etag,
                    )
                    else -> {
                        val children = files.keys.filter { it.startsWith("$p/") }.map { it.removePrefix("$p/") }
                        if (children.isEmpty()) {
                            ok("""{"message":"Not Found"}""", 404)
                        } else {
                            ok(
                                children.map { it.substringBefore('/') to it.contains('/') }.distinct()
                                    .joinToString(",", "[", "]") { (n, dir) ->
                                        """{"name":"$n","type":"${if (dir) "dir" else "file"}"}"""
                                    },
                            )
                        }
                    }
                }
            }
            else -> ok("""{"message":"unexpected ${request.method} $path"}""", 500)
        }
    }
}
