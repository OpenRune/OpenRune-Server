package org.rsmod.tools.mcp.recordings

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import org.rsmod.tools.mcp.RepoPaths

class RecordingStore(
    private val http: HttpClient,
    private val dataDir: Path = RepoPaths.appDataDir(),
    private val root: Path = RepoPaths.resolveRoot(),
) {
    private val mapper = jacksonObjectMapper()
    private val recordingsDir = dataDir.resolve("recordings")
    private val local = LocalRecordings(recordingsDir)
    private val transcriber = RecordingTranscriber(dataDir)
    private val indexFile = dataDir.resolve("recordings-index.json")
    private val stateFile = dataDir.resolve("recordings-state.json")

    suspend fun sync(downloadAll: Boolean = false, force: Boolean = false) {
        Files.createDirectories(recordingsDir)
        if (localOnly()) {
            writeState(downloadedAll = true)
            return
        }
        if (force || stale()) {
            refreshIndex()
        }
        if (downloadAll || RepoPaths.downloadRecordingsRequested(root)) {
            downloadAllBins()
        }
        writeState(downloadedAll = downloadedAll())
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
        if (localOnly()) {
            return formatLocalList(revision, world, text, page, size)
        }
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

    suspend fun search(query: String, kind: String?, page: Int): String =
        search(query, kind, page, provingOnly = false)

    /** Like [search], but local files only count if they prove normal-world behaviour. */
    suspend fun searchProof(query: String): String =
        search(query, kind = null, page = 1, provingOnly = true)

    private suspend fun search(
        query: String,
        kind: String?,
        page: Int,
        provingOnly: Boolean,
    ): String {
        val revision = RepoPaths.revision(root)
        val isTextSearch = kind.isNullOrBlank() || kind in TEXT_KINDS
        var localResult = ""
        if (isTextSearch && query.length >= MIN_TEXT_QUERY) {
            val found = local.search(query, revision)
            val matches =
                when (kind) {
                    "dialogue" -> found.hits.filter { it.kind == "dialogue" }
                    "message", "mesbox" -> found.hits.filter { it.kind == "text" }
                    else -> found.hits
                }
            val hits = if (provingOnly) matches.mapNotNull { it.proving(revision) } else matches
            if (hits.isNotEmpty()) {
                return formatTextSearch(found, hits, page)
            }
            localResult =
                if (matches.isEmpty()) {
                    " None of ${found.files()} has that text."
                } else {
                    " Local files have it only from other revisions or special worlds."
                }
        }
        if (localOnly()) {
            return if (localResult.isBlank()) {
                "No local recordings matched."
            } else {
                "source: local archive.$localResult"
            }
        }
        val url = buildString {
            append("https://rsprox.com/search?format=json&revision=$revision")
            append("&q=${encode(query)}&page=$page")
            if (!kind.isNullOrBlank()) append("&kind=${encode(kind)}")
        }
        val cacheKey = "$revision|$query|${kind.orEmpty()}|$page"
        val body =
            try {
                readApiCache("search", cacheKey)
                    ?: getJson(url).also { writeApiCache("search", cacheKey, it) }
            } catch (e: IllegalStateException) {
                error(e.message + localResult)
            }
        if (body.path("results").isEmpty) {
            return NO_SEARCH_HITS + localResult
        }
        return formatSearch(body)
    }

    suspend fun conditions(type: String, query: String, page: Int): String {
        val revision = RepoPaths.revision(root)
        if (localOnly()) {
            return localConditions(type, query, page, revision)
        }
        val url =
            "https://rsprox.com/database?format=json&type=${encode(type)}&query=${encode(query)}" +
                "&revision=$revision&page=$page"
        val key = "$revision|$type|$query|$page"
        val body =
            readApiCache("conditions", key)
                ?: getJson(url).also { writeApiCache("conditions", key, it) }
        return formatConditions(body, type, query)
    }

    suspend fun get(id: String, from: Int?, to: Int?): String =
        formatRecording(recording(id, from, to), from, to)

    /** Whether [recording], as [get] prints it, is a normal world of the configured revision. */
    fun provesNormalWorld(recording: String): Boolean {
        val (revision, world) = HEADER.find(recording)?.destructured ?: return false
        return revision.toInt() == RepoPaths.revision(root) && world == NORMAL_WORLD
    }

    suspend fun dialogue(id: String, from: Int?, to: Int?): String {
        val ranged = from != null && to != null
        return formatDialogue(recording(id, from, to), ranged)
    }

    suspend fun packets(id: String, from: Int, to: Int): String =
        formatPackets(recording(id, from, to))

    suspend fun timing(id: String, from: Int, to: Int, start: String, end: String): String {
        val body = recording(id, from, to)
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
        if (localOnly()) {
            return "Local archive already has ${local.binCount()} recording bins " +
                "under $recordingsDir."
        }
        val manifest = getJson("https://rsprox.com/updates")
        val recordings = manifest.path("recordings")
        var downloaded = 0
        var skipped = 0
        var failed = 0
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
            val response = http.get(url) { header("User-Agent", USER_AGENT) }
            check(response.status != HttpStatusCode.TooManyRequests) {
                "$TOO_MANY_REQUESTS Downloaded $downloaded recording bins before that."
            }
            if (!response.status.isSuccess()) {
                failed++
                return@forEach
            }
            writeAtomically(dest, response.bodyAsBytes())
            downloaded++
        }
        writeState(downloadedAll = failed == 0)
        return "Downloaded $downloaded recording bins, skipped $skipped already cached, $failed failed. " +
            "Stored under $recordingsDir by recording id."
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
        val decoder = RecordingTranscriber.VERSION
        return "recordings cached=$cachedDirs bins=$bins decoder=$decoder index=$total " +
            "checked=${lastCheck() ?: "never"}"
    }

    private suspend fun refreshIndex() {
        if (RepoPaths.offline() || localOnly()) {
            return
        }
        val revision = RepoPaths.revision(root)
        val url =
            "https://rsprox.com/?format=json&revision=$revision&world_type=normal&page=1&size=100&sort=newest"
        cacheIndex(getJson(url))
    }

    private suspend fun getJson(url: String): JsonNode {
        val response = http.get(url) { header("User-Agent", USER_AGENT) }
        check(response.status != HttpStatusCode.TooManyRequests) { TOO_MANY_REQUESTS }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            error("RSProx request failed (${response.status}): $text")
        }
        return mapper.readTree(text)
    }

    private fun cacheIndex(body: JsonNode) {
        Files.createDirectories(dataDir)
        writeJson(indexFile, body)
        body.path("recordings").forEach { rec ->
            val id = rec.path("name").asText(rec.path("id").asText())
            if (id.isNotBlank()) {
                val dir = recordingDir(id)
                Files.createDirectories(dir)
                writeJson(dir.resolve("list.json"), rec)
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

    private suspend fun recording(id: String, from: Int?, to: Int?): JsonNode {
        require(ID.matches(id)) { "recording id must be the RSProx hex id." }
        if (from != null && to != null) {
            require(to - from in 0..MAX_RANGE) { "The range must be 0 to $MAX_RANGE ticks." }
        }
        if (localOnly()) {
            val bin = local.bin(id) ?: error("Recording $id is not in the local archive.")
            return when (val result = transcriber.transcribe(id, bin)) {
                is Transcription.Ready -> transcribed(id, bin, result, from, to)
                is Transcription.Failed ->
                    error("Could not decode local recording $id: ${result.reason}")
            }
        }
        return try {
            online(id, from, to, "rsprox.com")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val bin = local.bin(id) ?: throw e
            when (val result = transcriber.transcribe(id, bin)) {
                is Transcription.Ready -> transcribed(id, bin, result, from, to)
                is Transcription.Failed -> throw e
            }
        }
    }

    private fun transcribed(
        id: String,
        bin: Path,
        transcript: Transcription.Ready,
        from: Int?,
        to: Int?,
    ): JsonNode {
        val header = local.header(bin)
        val recording =
            mapper.createObjectNode()
                .put("name", id)
                .put("revision", header.revision)
                .put("world_type", header.worldType)
        val body =
            if (from != null && to != null) {
                RecordingTranscript.range(recording, transcript.file, from, to)
            } else {
                RecordingTranscript.summary(recording, transcript.file)
            }
        return body.put("source", "local file")
    }

    private suspend fun online(id: String, from: Int?, to: Int?, source: String): JsonNode =
        onlineRecording(id, from, to).deepCopy<ObjectNode>().put("source", source)

    private suspend fun onlineRecording(id: String, from: Int?, to: Int?): JsonNode {
        val range = if (from != null && to != null) "&from=$from&to=$to" else ""
        val dir = recordingDir(id)
        val cached = dir.resolve(if (range.isEmpty()) "summary.json" else "range-$from-$to.json")
        if (Files.isRegularFile(cached) && !stale(cached)) {
            val body = runCatching { mapper.readTree(cached.toFile()) }.getOrNull()
            if (body != null && body.has("recording")) {
                return body
            }
        }
        val body = getJson("https://rsprox.com/recordings/$id/?format=json$range")
        check(body.has("recording")) { "RSProx answered without a recording for $id." }
        Files.createDirectories(dir)
        writeAtomically(cached, mapper.writeValueAsBytes(body))
        return body
    }

    private fun writeJson(target: Path, node: JsonNode) =
        writeAtomically(target, mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(node))

    private fun formatRecording(body: JsonNode, from: Int?, to: Int?): String = buildString {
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
            val leftOut = body.path("left_out").asInt()
            if (leftOut > 0) {
                appendLine("left out: $leftOut lines, like movement, clicks, sequences and sounds")
            }
        }
    }.trimEnd()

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
                    kind == "mesbox" ||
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

    private fun TextHit.proving(revision: Int): TextHit? =
        recordings.filter { it.proves(revision) }.takeIf { it.isNotEmpty() }?.let {
            copy(recordings = it)
        }

    private fun TextSearch.files(): String =
        "$searched local files" + if (unreadable > 0) " ($unreadable more unreadable)" else ""

    private fun formatTextSearch(found: TextSearch, hits: List<TextHit>, page: Int): String =
        buildString {
            appendLine(
                "source: ${found.files()}, matched as plain text. " +
                    "[nx] is the number of recordings with it. " +
                    "No ticks: get them with recording_dialogue or recording_timing.",
            )
            val shown = hits.drop((page - 1).coerceAtLeast(0) * TEXTS_PER_PAGE).take(TEXTS_PER_PAGE)
            shown.forEach { hit ->
                val ids =
                    hit.recordings.take(RECORDINGS_PER_TEXT).joinToString("; ") {
                        "${it.id} rev ${it.revision}" +
                            if (it.worldType == NORMAL_WORLD) "" else " ${it.worldType}, supplementary"
                    }
                appendLine("${hit.kind} ${hit.text} [${hit.recordings.size}x] $ids")
            }
            append("page $page of ${(hits.size + TEXTS_PER_PAGE - 1) / TEXTS_PER_PAGE}")
            if (found.capped) {
                append(", capped: use more words")
            }
        }

    private fun readApiCache(kind: String, key: String): JsonNode? {
        val file = apiCacheFile(kind, key)
        if (!Files.isRegularFile(file) || stale(file)) {
            return null
        }
        return runCatching { mapper.readTree(file.toFile()) }.getOrNull()
    }

    private fun writeApiCache(kind: String, key: String, body: JsonNode) {
        val file = apiCacheFile(kind, key)
        Files.createDirectories(file.parent)
        writeAtomically(file, mapper.writeValueAsBytes(body))
    }

    private fun apiCacheFile(kind: String, key: String): Path {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }
        return dataDir.resolve("api-cache").resolve("$kind-$name.json")
    }

    private fun formatSearch(body: JsonNode): String = buildString {
        appendLine("source: rsprox.com")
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
        val source = body.path("source").asText()
        val named = "${rec.path("name").asText()} rev ${rec.path("revision").asInt()} $world$extra"
        return if (source.isBlank()) named else "$named ($source)"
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

    private fun localOnly(): Boolean =
        local.hasLocalRecordings() && (downloadedAll() || local.hasFullArchive())

    private fun downloadedAll(): Boolean {
        if (!Files.isRegularFile(stateFile)) {
            return local.hasFullArchive()
        }
        return mapper.readTree(stateFile.toFile()).path("downloadedAll").asBoolean(false) ||
            local.hasFullArchive()
    }

    private fun formatLocalList(
        revision: Int,
        world: String,
        text: String?,
        page: Int,
        size: Int,
    ): String {
        val needle = text?.trim()?.lowercase().orEmpty()
        val matches =
            local.headers().filter { (id, header) ->
                header.revision == revision &&
                    header.worldType == world &&
                    (needle.isEmpty() || id.contains(needle))
            }
        val pageSize = size.coerceIn(25, 100)
        val from = ((page - 1).coerceAtLeast(0)) * pageSize
        val slice = matches.drop(from).take(pageSize)
        return buildString {
            appendLine("local archive total=${matches.size}")
            slice.forEach { (id, header) ->
                append(id)
                append(" ${header.worldType}")
                appendLine()
            }
        }.trimEnd()
    }

    private suspend fun localConditions(
        type: String,
        query: String,
        page: Int,
        revision: Int,
    ): String {
        val found = local.search(query, revision)
        val hits = found.hits
        val pageHits = hits.drop((page - 1).coerceAtLeast(0) * TEXTS_PER_PAGE).take(TEXTS_PER_PAGE)
        return buildString {
            appendLine("source: local archive, $type $query")
            if (pageHits.isEmpty()) {
                append("No local recordings matched.")
            } else {
                pageHits.forEach { hit ->
                    val ids =
                        hit.recordings.take(RECORDINGS_PER_TEXT).joinToString("; ") {
                            "${it.id} rev ${it.revision}"
                        }
                    appendLine("${hit.kind} ${hit.text} [${hit.recordings.size}x] $ids")
                }
            }
        }.trimEnd()
    }

    private fun writeState(downloadedAll: Boolean = downloadedAll()) {
        Files.createDirectories(dataDir)
        val node =
            mapper.createObjectNode()
                .put("checkedAt", Instant.now().toString())
                .put("checkedDate", LocalDate.now(ZoneOffset.UTC).toString())
                .put("downloadedAll", downloadedAll)
        writeJson(stateFile, node)
    }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8)

    companion object {
        internal const val NO_SEARCH_HITS = "No hits on rsprox.com."
        private val ID = Regex("^[0-9a-fA-F]{16,64}$")
        private val HEADER = Regex("""^\S+ rev (\d+) (\S+)""")
        private val TEXT_KINDS = setOf("dialogue", "message", "mesbox")
        private const val MIN_TEXT_QUERY = 3
        private const val TEXTS_PER_PAGE = 25
        private const val RECORDINGS_PER_TEXT = 3
        private const val MAX_RANGE = 200
        private const val USER_AGENT = "OpenRune-osrs-mcp/0.2.0"
        private const val TOO_MANY_REQUESTS =
            "rsprox.com is limiting requests (429), try again later."
        private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    }
}
