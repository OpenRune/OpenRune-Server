package org.rsmod.tools.mcp.recordings

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.rsmod.tools.mcp.RepoPaths

class RecordingStore(
    private val http: HttpClient,
    private val dataDir: Path = RepoPaths.appDataDir(),
    private val root: Path = RepoPaths.resolveRoot(),
) {
    private val mapper = jacksonObjectMapper()
    private val recordingsDir = dataDir.resolve("recordings")
    private val indexFile = dataDir.resolve("recordings-index.json")
    private val stateFile = dataDir.resolve("recordings-state.json")

    suspend fun sync(downloadAll: Boolean = false, force: Boolean = false) {
        Files.createDirectories(recordingsDir)
        if (force || stale()) {
            refreshIndex()
        }
        if (downloadAll || RepoPaths.downloadRecordingsRequested(root)) {
            downloadAllBins()
        }
        writeState()
    }

    suspend fun list(
        text: String?,
        tag: String?,
        page: Int,
        size: Int,
        worldType: String? = null,
    ): String {
        val revision = RepoPaths.revision(root)
        val world = worldType?.trim()?.ifBlank { null } ?: "normal"
        val cached = readIndex()
        if (cached != null && world == "normal" && page == 1 && tag.isNullOrBlank()) {
            return formatList(filterIndex(cached, text), "cache")
        }
        val url = buildString {
            append("https://rsprox.com/?format=json&revision=$revision&world_type=${encode(world)}")
            append("&page=$page&size=${size.coerceIn(25, 100)}")
            if (!text.isNullOrBlank()) append("&text=${encode(text)}")
            if (!tag.isNullOrBlank()) append("&tag=${encode(tag)}")
        }
        val body = getJson(url)
        if (world == "normal") {
            cacheIndex(body)
        }
        return formatList(body, url)
    }

    suspend fun search(query: String, kind: String?, page: Int): String {
        val revision = RepoPaths.revision(root)
        val url = buildString {
            append("https://rsprox.com/search?format=json&revision=$revision")
            append("&q=${encode(query)}&page=$page")
            if (!kind.isNullOrBlank()) append("&kind=${encode(kind)}")
        }
        return formatSearch(getJson(url))
    }

    suspend fun conditions(type: String, query: String, page: Int): String {
        val revision = RepoPaths.revision(root)
        val url =
            "https://rsprox.com/database?format=json&type=${encode(type)}&query=${encode(query)}" +
                "&revision=$revision&page=$page"
        return formatConditions(getJson(url), type, query)
    }

    suspend fun get(id: String, from: Int?, to: Int?): String {
        require(ID.matches(id)) { "recording id must be the RSProx hex id." }
        val dir = recordingDir(id)
        Files.createDirectories(dir)
        val rangeKey =
            if (from != null && to != null) {
                "range-$from-$to.json"
            } else {
                "summary.json"
            }
        val cached = dir.resolve(rangeKey)
        if (Files.isRegularFile(cached) && !stale(cached)) {
            return formatRecording(Files.readString(cached), from, to)
        }
        val url = buildString {
            append("https://rsprox.com/recordings/$id/?format=json")
            if (from != null && to != null) {
                append("&from=$from&to=$to")
            }
        }
        val text = http.get(url) { header("User-Agent", USER_AGENT) }.bodyAsText()
        Files.writeString(cached, text)
        Files.writeString(dir.resolve("meta.json"), """{"id":"$id","fetchedAt":"${Instant.now()}"}""")
        return formatRecording(text, from, to)
    }

    suspend fun dialogue(id: String, from: Int?, to: Int?): String {
        require(ID.matches(id)) { "recording id must be the RSProx hex id." }
        if (from != null && to != null) {
            val body = mapper.readTree(rawRange(id, from, to))
            return formatDialogue(body, ranged = true)
        }
        val summary = get(id, from = null, to = null)
        val dir = recordingDir(id)
        val cached = dir.resolve("summary.json")
        val raw = if (Files.isRegularFile(cached)) Files.readString(cached) else summary
        val body = runCatching { mapper.readTree(raw) }.getOrNull() ?: return summary
        return formatDialogue(body, ranged = false)
    }

    suspend fun packets(id: String, from: Int, to: Int): String {
        val body = mapper.readTree(rawRange(id, from, to))
        return formatPackets(body)
    }

    suspend fun timing(id: String, from: Int, to: Int, start: String, end: String): String {
        val body = mapper.readTree(rawRange(id, from, to))
        val startTick = RecordingPackets.findTick(body, start)
        val endTick = RecordingPackets.findTick(body, end)
        val world = body.path("recording").path("world_type").asText("unknown")
        val revision = body.path("recording").path("revision").asInt()
        return buildString {
            append(header(body))
            if (world != "normal") {
                append(" supplementary")
            }
            if (revision != RepoPaths.revision(root)) {
                append(" rev-mismatch")
            }
            appendLine()
            if (startTick == null || endTick == null) {
                append("Not compared: missing start='$start' or end='$end' in $from-$to.")
                return@buildString
            }
            val ticks = endTick - startTick
            append("$startTick->$endTick = $ticks ticks (${ticks * 0.6}s)")
        }.trimEnd()
    }

    suspend fun downloadAllBins(): String {
        val manifest = getJson("https://rsprox.com/updates")
        val recordings = manifest.path("recordings")
        var downloaded = 0
        var skipped = 0
        recordings.forEach { entry ->
            val id = entry.path("id").asText()
            val url = entry.path("url").asText()
            if (id.isBlank() || url.isBlank()) {
                return@forEach
            }
            val dest = recordingDir(id).resolve("recording.bin")
            Files.createDirectories(dest.parent)
            if (Files.isRegularFile(dest) && Files.size(dest) == entry.path("bytes").asLong()) {
                skipped++
                return@forEach
            }
            val bytes = http.get(url) { header("User-Agent", USER_AGENT) }.bodyAsBytes()
            Files.write(dest, bytes)
            downloaded++
        }
        writeState(downloadedAll = true)
        return "Downloaded $downloaded recording bins, skipped $skipped already cached. Stored under $recordingsDir by recording id."
    }

    fun status(): String {
        val index = readIndex()
        val total = index?.path("total")?.asInt() ?: index?.path("recordings")?.size() ?: 0
        val cachedDirs =
            if (Files.isDirectory(recordingsDir)) {
                Files.list(recordingsDir).use { stream -> stream.filter { Files.isDirectory(it) }.count() }
            } else {
                0
            }
        val bins =
            if (Files.isDirectory(recordingsDir)) {
                Files.walk(recordingsDir).use { stream ->
                    stream.filter { it.fileName.toString() == "recording.bin" }.count()
                }
            } else {
                0
            }
        return "recordings cached=$cachedDirs bins=$bins index=$total checked=${lastCheck() ?: "never"}"
    }

    private suspend fun refreshIndex() {
        if (RepoPaths.offline()) {
            return
        }
        val revision = RepoPaths.revision(root)
        val url =
            "https://rsprox.com/?format=json&revision=$revision&world_type=normal&page=1&size=100&sort=newest"
        cacheIndex(getJson(url))
    }

    private suspend fun getJson(url: String): JsonNode {
        val response = http.get(url) { header("User-Agent", USER_AGENT) }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            error("RSProx request failed (${response.status}): $text")
        }
        return mapper.readTree(text)
    }

    private fun cacheIndex(body: JsonNode) {
        Files.createDirectories(dataDir)
        mapper.writerWithDefaultPrettyPrinter().writeValue(indexFile.toFile(), body)
        body.path("recordings").forEach { rec ->
            val id = rec.path("name").asText(rec.path("id").asText())
            if (id.isNotBlank()) {
                val dir = recordingDir(id)
                Files.createDirectories(dir)
                mapper.writerWithDefaultPrettyPrinter().writeValue(dir.resolve("list.json").toFile(), rec)
            }
        }
    }

    private fun readIndex(): JsonNode? =
        if (Files.isRegularFile(indexFile)) mapper.readTree(indexFile.toFile()) else null

    private fun filterIndex(body: JsonNode, text: String?): JsonNode {
        if (text.isNullOrBlank()) {
            return body
        }
        val needle = text.lowercase()
        val copy = body.deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
        val kept = mapper.createArrayNode()
        body.path("recordings").forEach { rec ->
            val desc =
                rec.path("description").asText().ifBlank { rec.path("auto_description").asText() }
            val id = rec.path("name").asText(rec.path("id").asText())
            if (desc.lowercase().contains(needle) || id.contains(needle)) {
                kept.add(rec)
            }
        }
        copy.set<JsonNode>("recordings", kept)
        copy.put("total", kept.size())
        return copy
    }

    private fun formatList(body: JsonNode, source: String): String = buildString {
        appendLine("$source total=${body.path("total").asInt(body.path("recordings").size())}")
        body.path("recordings").forEach { rec ->
            val id = rec.path("name").asText(rec.path("id").asText())
            val desc =
                rec.path("description").asText().ifBlank { rec.path("auto_description").asText() }
            append(id)
            append(" ${rec.path("duration_ticks").asInt()}t")
            if (desc.isNotBlank()) {
                append(" ")
                append(desc.take(80))
            }
            appendLine()
        }
    }.trimEnd()

    private suspend fun rawRange(id: String, from: Int, to: Int): String {
        require(ID.matches(id)) { "recording id must be the RSProx hex id." }
        val dir = recordingDir(id)
        Files.createDirectories(dir)
        val cached = dir.resolve("range-$from-$to.json")
        if (Files.isRegularFile(cached) && !stale(cached)) {
            return Files.readString(cached)
        }
        val url = "https://rsprox.com/recordings/$id/?format=json&from=$from&to=$to"
        val text = http.get(url) { header("User-Agent", USER_AGENT) }.bodyAsText()
        Files.writeString(cached, text)
        return text
    }

    private fun formatRecording(raw: String, from: Int?, to: Int?): String {
        val body = runCatching { mapper.readTree(raw) }.getOrNull() ?: return raw
        return buildString {
            appendLine(header(body))
            val highlights = body.path("highlights").path("conversations")
            if (from == null || to == null) {
                if (!highlights.isArray || highlights.size() == 0) {
                    append("no conversations")
                } else {
                    highlights.forEach { conv ->
                        appendLine(
                            "t${conv.path("from").asInt()}-${conv.path("to").asInt()} " +
                                conv.path("text").asText(),
                        )
                    }
                }
            } else {
                body.path("events").forEach { event ->
                    appendLine(
                        "t${event.path("tick").asInt()} ${event.path("kind").asText()} " +
                            event.path("text").asText(),
                    )
                }
            }
        }.trimEnd()
    }

    private fun formatDialogue(body: JsonNode, ranged: Boolean): String = buildString {
        appendLine(header(body))
        if (!ranged) {
            val highlights = body.path("highlights").path("conversations")
            if (!highlights.isArray || highlights.size() == 0) {
                append("no conversations")
                return@buildString
            }
            highlights.forEach { conv ->
                appendLine(
                    "t${conv.path("from").asInt()}-${conv.path("to").asInt()} " +
                        conv.path("text").asText(),
                )
            }
            return@buildString
        }
        val lines =
            body.path("events").filter { event ->
                val kind = event.path("kind").asText().lowercase()
                kind.contains("dialogue") ||
                    kind.contains("conversation") ||
                    kind == "message" ||
                    kind.contains("chat")
            }
        if (lines.isEmpty()) {
            append("no dialogue")
            return@buildString
        }
        lines.forEach { event ->
            appendLine("t${event.path("tick").asInt()} ${event.path("text").asText()}")
        }
    }.trimEnd()

    private fun formatPackets(body: JsonNode): String = buildString {
        appendLine(header(body))
        val range = body.path("range")
        appendLine("t${range.path("from").asInt()}-${range.path("to").asInt()}")
        if (body.path("context").path("truncated").asBoolean(false)) {
            appendLine("truncated")
        }
        append(RecordingPackets.formatActionGroups(RecordingPackets.parseLines(body.path("context"))))
    }.trimEnd()

    private fun formatSearch(body: JsonNode): String = buildString {
        body.path("results").forEach { hit ->
            appendLine(
                "${hit.path("recording").asText()} t${hit.path("tick").asInt()} " +
                    "${hit.path("kind").asText()} ${hit.path("text").asText()}",
            )
        }
        if (body.path("count_capped").asBoolean(false)) {
            append("capped")
        }
    }.trimEnd()

    private fun formatConditions(
        body: JsonNode,
        type: String,
        query: String,
    ): String = buildString {
        appendLine("$type $query total=${body.path("total").asInt(body.path("results").size())}")
        body.path("results").forEach { rec ->
            val id = rec.path("name").asText(rec.path("id").asText())
            val world = rec.path("world_type").asText("unknown")
            append(
                "$id rev ${rec.path("revision").asInt()} " +
                    "world ${rec.path("world").asInt()} $world " +
                    "matches ${rec.path("matches").asInt()} first t${rec.path("first_tick").asInt()}",
            )
            val desc =
                rec.path("description").asText().ifBlank { rec.path("auto_description").asText() }
            if (desc.isNotBlank()) {
                append(" ")
                append(desc.take(80))
            }
            appendLine()
        }
        if (body.path("has_next").asBoolean(false)) {
            append("more")
        }
    }.trimEnd()

    private fun header(body: JsonNode): String {
        val rec = body.path("recording")
        val world = rec.path("world_type").asText("unknown")
        val extra =
            if (world != "normal") {
                " supplementary world; cannot prove normal-world behavior"
            } else {
                ""
            }
        return "${rec.path("name").asText()} rev ${rec.path("revision").asInt()} $world$extra"
    }

    private fun recordingDir(id: String): Path = recordingsDir.resolve(id)

    private fun stale(path: Path = indexFile): Boolean {
        if (!Files.isRegularFile(path)) {
            return true
        }
        val ageMs = Instant.now().toEpochMilli() - Files.getLastModifiedTime(path).toMillis()
        return ageMs > WEEK_MS
    }

    private fun lastCheck(): String? {
        if (!Files.isRegularFile(stateFile)) {
            return null
        }
        return mapper.readTree(stateFile.toFile()).path("checkedAt").asText(null)
    }

    private fun writeState(downloadedAll: Boolean = false) {
        Files.createDirectories(dataDir)
        val node =
            mapper.createObjectNode()
                .put("checkedAt", Instant.now().toString())
                .put("checkedDate", LocalDate.now(ZoneOffset.UTC).toString())
                .put("downloadedAll", downloadedAll)
        mapper.writerWithDefaultPrettyPrinter().writeValue(stateFile.toFile(), node)
    }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8)

    private companion object {
        private val ID = Regex("^[0-9a-fA-F]{16,64}$")
        private const val USER_AGENT = "OpenRune-osrs-mcp/0.2.0"
        private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    }
}
