package org.rsmod.tools.mcp.recordings

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.runBlocking

class RecordingStoreTest {
    @Test
    fun `caches a recording summary by id`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-cache")
        val root = Files.createTempDirectory("rsprox-root")
        Files.writeString(root.resolve("game.yml"), "revision: 243\n")
        var hits = 0
        val engine =
            MockEngine {
                hits++
                respond(
                    content = """{"recording":{"name":"abcdabcdabcdabcdabcdabcdabcdabcd","revision":243},"citation":"cite"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            val first = store.get("abcdabcdabcdabcdabcdabcdabcdabcd", from = null, to = null)
            val second = store.get("abcdabcdabcdabcdabcdabcdabcdabcd", from = null, to = null)
            assertContains(first, "abcdabcdabcdabcdabcdabcdabcdabcd")
            assertContains(first, "rev 243")
            assertEquals(first, second)
            assertEquals(1, hits)
            assertEquals(
                true,
                Files.isRegularFile(
                    dataDir.resolve("recordings").resolve("abcdabcdabcdabcdabcdabcdabcdabcd").resolve("summary.json"),
                ),
            )
        }
    }

    @Test
    fun `a refused request is reported and not cached`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-limit")
        val root = Files.createTempDirectory("rsprox-limit-root")
        val id = "abcdabcdabcdabcdabcdabcdabcdabcd"
        val status = ArrayDeque(listOf(HttpStatusCode.TooManyRequests, HttpStatusCode.OK))
        val engine =
            MockEngine {
                respond(
                    content = """{"recording":{"name":"$id","revision":243}}""",
                    status = status.removeFirst(),
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            val refused = assertFailsWith<IllegalStateException> { store.packets(id, 1, 2) }
            assertContains(refused.message.orEmpty(), "429")
            assertContains(store.packets(id, 1, 2), "rev 243")
        }
    }

    @Test
    fun `search hits include world type and revision`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-search")
        val root = Files.createTempDirectory("rsprox-search-root")
        Files.writeString(root.resolve("game.yml"), "revision: 243\n")
        val id = "abcdabcdabcdabcdabcdabcdabcdabcd"
        val engine =
            MockEngine { request ->
                val path = request.url.encodedPath
                val body =
                    if (path.contains("/search")) {
                        """{"results":[{"recording":"$id","tick":12,"kind":"dialogue",""" +
                            """"text":"Hans: Hello."}],"count_capped":false}"""
                    } else {
                        """{"recording":{"name":"$id","revision":243,""" +
                            """"world_type":"normal","world":301}}"""
                    }
                respond(
                    content = body,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            val output = store.search("hans", kind = null, page = 1)
            assertContains(output, id)
            assertContains(output, "t12")
            assertContains(output, "dialogue")
            assertContains(output, "Hans: Hello.")
        }
    }

    @Test
    fun `special worlds and other revisions are found but prove nothing`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-proof")
        val root = Files.createTempDirectory("rsprox-proof-root")
        Files.writeString(root.resolve("game.yml"), "revision: 243\n")
        val recordings = dataDir.resolve("recordings")
        writeRecording(recordings, "a", 243, "Hans|Hello.", worldFlags = DEADMAN_WORLD)
        writeRecording(recordings, "b", 242, "Hans|Hello.")
        val engine =
            MockEngine {
                respond(
                    content = """{"results":[]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            val all = store.search("hello", kind = null, page = 1)
            assertContains(all, "[2x] b rev 242; a rev 243 deadman, supplementary")
            assertContains(store.searchProof("hello"), RecordingStore.NO_SEARCH_HITS)
            writeRecording(recordings, "c", 243, "Hans|Hello.")
            assertContains(store.searchProof("hello"), "Hans: Hello. [1x] c rev 243")
            assertEquals(true, store.provesNormalWorld("c rev 243 normal"))
            assertEquals(false, store.provesNormalWorld("b rev 242 normal"))
            assertEquals(false, store.provesNormalWorld("a rev 243 deadman supplementary world"))
        }
    }

    @Test
    fun `dialogue extract lists conversation highlights`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-dialogue")
        val root = Files.createTempDirectory("rsprox-dialogue-root")
        Files.writeString(root.resolve("game.yml"), "revision: 243\n")
        val id = "abcdabcdabcdabcdabcdabcdabcdabcd"
        val engine =
            MockEngine {
                respond(
                    content =
                        """{"recording":{"name":"$id","revision":243,"world_type":"normal"},""" +
                            """"citation":"cite","highlights":{"conversations":[""" +
                            """{"from":10,"to":18,"text":"Hans: Hello there."}]}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            val output = store.dialogue(id, from = null, to = null)
            assertContains(output, "Hans: Hello there.")
            assertContains(output, "t10-18")
        }
    }

    @Test
    fun `incomplete archive still caches and reuses the recording api`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-partial")
        val root = Files.createTempDirectory("rsprox-partial-root")
        Files.writeString(root.resolve("game.yml"), "revision: 243\n")
        val id = "abcdabcdabcdabcdabcdabcdabcdabcd"
        val recordings = dataDir.resolve("recordings")
        Files.createDirectories(recordings.resolve(id))
        Files.write(
            recordings.resolve(id).resolve("recording.bin"),
            RecordingDecoderTest().sample243(),
        )
        var hits = 0
        val engine =
            MockEngine {
                hits++
                respond(
                    content =
                        """{"recording":{"name":"$id","revision":243,"world_type":"normal"},""" +
                            """"highlights":{"conversations":[""" +
                            """{"from":10,"to":18,"text":"Hans: Hello there."}]}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            val first = store.get(id, from = null, to = null)
            val second = store.get(id, from = null, to = null)
            assertContains(first, "Hans: Hello there.")
            assertContains(first, "rsprox.com")
            assertEquals(first, second)
            assertEquals(1, hits)
            assertEquals(true, Files.isRegularFile(recordings.resolve(id).resolve("summary.json")))
        }
    }

    @Test
    fun `incomplete archive caches search and conditions`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-api-cache")
        val root = Files.createTempDirectory("rsprox-api-cache-root")
        Files.writeString(root.resolve("game.yml"), "revision: 243\n")
        val id = "abcdabcdabcdabcdabcdabcdabcdabcd"
        var hits = 0
        val engine =
            MockEngine { request ->
                hits++
                val path = request.url.encodedPath
                val body =
                    if (path.contains("/search")) {
                        """{"results":[{"recording":"$id","tick":12,"kind":"quest_var",""" +
                            """"text":"Hans"}],"count_capped":false}"""
                    } else {
                        """
                        {"results":[{"name":"$id","revision":243,
                        "world":301,"world_type":"normal","duration_ticks":100,"matches":4,
                        "first_tick":12,"auto_description":"Talked to Hans."}],
                        "total":1,"has_next":false}
                        """.trimIndent()
                    }
                respond(
                    content = body,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            val search = store.search("hans", kind = "quest_var", page = 1)
            val conditions = store.conditions("npc", "hans", 1)
            assertEquals(search, store.search("hans", kind = "quest_var", page = 1))
            assertEquals(conditions, store.conditions("npc", "hans", 1))
            assertEquals(2, hits)
        }
    }

    @Test
    fun `full local archive never asks rsprox`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-local-only")
        val root = Files.createTempDirectory("rsprox-local-only-root")
        Files.writeString(root.resolve("game.yml"), "revision: 243\n")
        val recordings = dataDir.resolve("recordings")
        writeRecording(recordings, "abcdabcdabcdabcdabcdabcdabcdabcd", 243, "Hans|Hello.")
        Files.createDirectories(dataDir)
        Files.writeString(
            dataDir.resolve("recordings-state.json"),
            """{"checkedAt":"2026-01-01T00:00:00Z","downloadedAll":true}""",
        )
        var hits = 0
        val engine =
            MockEngine {
                hits++
                respond(
                    content = """{"results":[]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            store.sync(force = true)
            assertContains(store.list(null, null, 1, 25), "local archive")
            assertContains(store.search("hello", kind = null, page = 1), "Hans: Hello.")
            store.conditions("npc", "hans", 1)
            store.downloadAllBins()
            assertEquals(0, hits)
        }
    }

    @Test
    fun `conditions are formatted like a recording list`() = runBlocking {
        val dataDir = Files.createTempDirectory("rsprox-cond")
        val root = Files.createTempDirectory("rsprox-cond-root")
        Files.writeString(root.resolve("game.yml"), "revision: 243\n")
        val engine =
            MockEngine {
                respond(
                    content =
                        """
                        {"results":[{"name":"abcdabcdabcdabcdabcdabcdabcdabcd","revision":243,
                        "world":301,"world_type":"normal","duration_ticks":100,"matches":4,
                        "first_tick":12,"auto_description":"Talked to Hans."}],
                        "total":1,"has_next":false}
                        """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        HttpClient(engine).use { client ->
            val store = RecordingStore(client, dataDir, root)
            val output = store.conditions("npc", "hans", 1)
            assertContains(output, "npc hans")
            assertContains(output, "abcdabcdabcdabcdabcdabcdabcdabcd rev 243")
            assertContains(output, "world 301 normal")
            assertContains(output, "Talked to Hans.")
            assertContains(output, "first t12")
        }
    }
}
