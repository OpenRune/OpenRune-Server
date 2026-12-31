package org.rsmod.tools.mcp.dumps

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import org.rsmod.tools.mcp.RepoPaths

class DumpStore(
    private val http: HttpClient,
    private val dataDir: Path = RepoPaths.appDataDir(),
    private val root: Path = RepoPaths.resolveRoot(),
) {
    private val mapper = jacksonObjectMapper()
    private val dumpsDir = dataDir.resolve("osrs-dumps")
    private val pinFile = dataDir.resolve("dump-pin.json")
    private val commitsFile = dataDir.resolve("dump-commits.json")
    private val parsed = ConcurrentHashMap<String, ParsedDump>()

    @Volatile var pin: DumpPin? = loadPin()
        private set

    @Volatile var gap: String? = null
        private set

    @Volatile var candidates: List<DumpCommit> = emptyList()
        private set

    suspend fun sync(force: Boolean = false) {
        Files.createDirectories(dataDir)
        val revision = RepoPaths.revision(root)
        val existing = pin
        if (
            !force &&
                existing != null &&
                existing.revision == revision &&
                dumpPresent(existing.path)
        ) {
            gap = null
            return
        }

        val commits = loadCommits(force)
        candidates = commits.filter { it.revision == revision }
        val matched = DumpCommit.latestForRevision(commits, revision)
        if (matched == null) {
            pin = null
            gap = "No Joshua-F/osrs-dumps commit names revision $revision."
            writeGap()
            return
        }

        val dest = dumpsDir.resolve("rev$revision")
        val needsDownload =
            force ||
                !dumpPresent(dest) ||
                existing?.sha != matched.sha ||
                existing.revision != revision
        if (needsDownload) {
            download(matched, dest)
        }
        val pinned =
            DumpPin(
                revision = revision,
                sha = matched.sha,
                label = matched.label,
                path = dest.toAbsolutePath().toString(),
                cacheId = matched.cacheId,
            )
        pin = pinned
        gap = null
        mapper.writerWithDefaultPrettyPrinter().writeValue(pinFile.toFile(), pinned)
        Files.deleteIfExists(dataDir.resolve("dump-gap.txt"))
    }

    fun pinReady(): Boolean {
        val current = pin ?: return false
        val revision =
            runCatching { RepoPaths.revision(root) }.getOrNull()
                ?: return dumpPresent(current.path)
        return current.revision == revision && dumpPresent(current.path)
    }

    fun downloadingMessage(): String =
        gap ?: "The pinned dump is still downloading. Call evidence_status."

    fun lookup(type: String, id: Int?, query: String?, limit: Int): String {
        val current = pin ?: return downloadingMessage()
        val file = dumpFile(type)
        val path = Path.of(current.path).resolve("config").resolve(file)
        if (!Files.isRegularFile(path)) {
            return "Pinned dump is missing $file at $path."
        }
        val text = readDump(path)
        val full = id != null
        return when (file) {
            "dump.param" -> lookupParam(current, text, id, query, limit)
            "dump.enum" -> lookupEnum(current, text, id, query, limit)
            "dump.seq" -> lookupSeq(current, text, id, query, limit, full)
            "dump.dbrow" ->
                lookupFormatted(current, file, text, id, query, limit, DumpTyped::formatDbRow)
            "dump.dbtable" ->
                lookupFormatted(current, file, text, id, query, limit, DumpTyped::formatDbTable)
            "dump.struct" ->
                lookupFormatted(current, file, text, id, query, limit, DumpTyped::formatStruct)
            "dump.inv" -> lookupFormatted(current, file, text, id, query, limit, DumpTyped::formatInv)
            else -> lookupIndexed(current, file, text, id, query, limit, full)
        }
    }

    fun lookupParam(id: Int?, query: String?, limit: Int): String =
        lookup("param", id, query, limit)

    fun lookupEnum(id: Int?, query: String?, limit: Int): String =
        lookup("enum", id, query, limit)

    fun lookupDbRow(id: Int?, query: String?, limit: Int): String =
        lookup("dbrow", id, query, limit)

    fun lookupDbTable(id: Int?, query: String?, limit: Int): String =
        lookup("dbtable", id, query, limit)

    fun lookupStruct(id: Int?, query: String?, limit: Int): String =
        lookup("struct", id, query, limit)

    fun lookupInv(id: Int?, query: String?, limit: Int): String =
        lookup("inv", id, query, limit)

    fun seqDuration(id: Int?, query: String?, limit: Int): String {
        val current = pin ?: return downloadingMessage()
        val path = Path.of(current.path).resolve("config").resolve("dump.seq")
        if (!Files.isRegularFile(path)) {
            return "Pinned dump is missing dump.seq at $path."
        }
        val entries = parseDump("dump.seq", readDump(path))
        val hits = DumpNpcIndex.search(entries, query, id, limit)
        if (hits.isEmpty()) {
            return "No dump.seq match" + (id?.let { " id=$it" } ?: "") + (query?.let { " '$it'" } ?: "")
        }
        return hits.joinToString("\n") { hit ->
            val seq = DumpTyped.seqDuration(hit)
            "${seq.id} ${seq.name} ${seq.ticks}t ${seq.frames}f"
        }
    }

    fun readFile(relative: String): String {
        val current = pin ?: return downloadingMessage()
        val cleaned = relative.replace('\\', '/').trimStart('/')
        require(!cleaned.contains("..")) { "path must stay inside the pinned dump." }
        val path = Path.of(current.path).resolve(cleaned)
        if (!Files.isRegularFile(path)) {
            return "No file $cleaned in pinned dump ${current.sha}."
        }
        val text = Files.readString(path)
        val clipped = if (text.length > 8_000) text.take(8_000) + "\n..." else text
        return "${current.citation(cleaned, current.sha.take(12))}\n$clipped"
    }

    fun status(): String = buildString {
        val current = pin
        if (current == null) {
            append(gap ?: "Dump pin downloading.")
        } else {
            append("dump ${current.label} rev ${current.revision} @ ${current.sha.take(12)}")
            val revision = runCatching { RepoPaths.revision(root) }.getOrNull()
            if (revision != null && current.revision != revision) {
                append(" game.yml=$revision")
            }
        }
    }

    private fun lookupFormatted(
        current: DumpPin,
        file: String,
        text: String,
        id: Int?,
        query: String?,
        limit: Int,
        format: (DumpPin, DumpEntry) -> String,
    ): String {
        val hits = DumpNpcIndex.search(parseDump(file, text), query, id, limit)
        if (hits.isEmpty()) {
            return "No $file match" + (id?.let { " id=$it" } ?: "") + (query?.let { " '$it'" } ?: "")
        }
        return hits.joinToString("\n\n") { format(current, it) }
    }

    private fun lookupIndexed(
        current: DumpPin,
        file: String,
        text: String,
        id: Int?,
        query: String?,
        limit: Int,
        full: Boolean,
    ): String {
        val hits = DumpNpcIndex.search(parseDump(file, text), query, id, limit)
        if (hits.isEmpty()) {
            return "No $file match" + (id?.let { " id=$it" } ?: "") + (query?.let { " '$it'" } ?: "")
        }
        return buildString {
            appendLine(current.citation("config/$file", current.sha.take(12)))
            hits.forEach { hit ->
                appendLine("${hit.id} ${hit.name}")
                appendLine(if (full) hit.body else clip(hit.body, 400))
            }
        }.trimEnd()
    }

    private fun lookupParam(
        current: DumpPin,
        text: String,
        id: Int?,
        query: String?,
        limit: Int,
    ): String {
        val params = DumpTyped.params(text)
        val hits =
            DumpNpcIndex.search(
                params.mapValues { DumpEntry(it.value.id, it.value.name, it.value.body) },
                query,
                id,
                limit,
            )
        if (hits.isEmpty()) {
            return "No dump.param match" + (id?.let { " id=$it" } ?: "") + (query?.let { " '$it'" } ?: "")
        }
        return hits.joinToString("\n") { DumpTyped.formatParam(current, params.getValue(it.id)) }
    }

    private fun lookupEnum(
        current: DumpPin,
        text: String,
        id: Int?,
        query: String?,
        limit: Int,
    ): String {
        val enums = DumpTyped.enums(text)
        val hits =
            DumpNpcIndex.search(
                enums.mapValues { DumpEntry(it.value.id, it.value.name, it.value.body) },
                query,
                id,
                limit,
            )
        if (hits.isEmpty()) {
            return "No dump.enum match" + (id?.let { " id=$it" } ?: "") + (query?.let { " '$it'" } ?: "")
        }
        return hits.joinToString("\n\n") { DumpTyped.formatEnum(current, enums.getValue(it.id)) }
    }

    private fun lookupSeq(
        current: DumpPin,
        text: String,
        id: Int?,
        query: String?,
        limit: Int,
        full: Boolean,
    ): String {
        val hits = DumpNpcIndex.search(parseDump("dump.seq", text), query, id, limit)
        if (hits.isEmpty()) {
            return "No dump.seq match" + (id?.let { " id=$it" } ?: "") + (query?.let { " '$it'" } ?: "")
        }
        return buildString {
            appendLine(current.citation("config/dump.seq", current.sha.take(12)))
            hits.forEach { hit ->
                val seq = DumpTyped.seqDuration(hit)
                appendLine("${seq.id} ${seq.name} ${seq.ticks}t ${seq.clientCycles}c ${seq.frames}f")
                if (full) {
                    appendLine(hit.body)
                }
            }
        }.trimEnd()
    }

    private fun readDump(path: Path): String = Files.readString(path)

    private fun parseDump(key: String, text: String): Map<Int, DumpEntry> {
        val pinPath = pin?.path.orEmpty()
        val cacheKey = "$pinPath/$key"
        val cached = parsed[cacheKey]
        if (cached != null && cached.textLength == text.length) {
            return cached.entries
        }
        val entries = DumpNpcIndex.parse(text)
        parsed[cacheKey] = ParsedDump(text.length, entries)
        return entries
    }

    private fun clip(text: String, max: Int): String =
        if (text.length <= max) text else text.take(max) + "..."

    private data class ParsedDump(val textLength: Int, val entries: Map<Int, DumpEntry>)

    private suspend fun loadCommits(force: Boolean): List<DumpCommit> {
        if (!force && Files.isRegularFile(commitsFile) && !stale(commitsFile)) {
            return readCommits(commitsFile)
        }
        if (RepoPaths.offline()) {
            return if (Files.isRegularFile(commitsFile)) readCommits(commitsFile) else emptyList()
        }
        val collected = mutableListOf<DumpCommit>()
        var page = 1
        while (page <= 10) {
            val body =
                http.get("https://api.github.com/repos/Joshua-F/osrs-dumps/commits") {
                        header("User-Agent", USER_AGENT)
                        header("Accept", "application/vnd.github+json")
                        url.parameters.append("per_page", "100")
                        url.parameters.append("page", page.toString())
                    }
                    .bodyAsText()
            val array = mapper.readTree(body)
            if (!array.isArray || array.size() == 0) {
                break
            }
            array.forEach { node ->
                val sha = node.path("sha").asText()
                val message = node.path("commit").path("message").asText()
                DumpCommit.parse(sha, message)?.let { collected += it }
            }
            if (array.size() < 100) {
                break
            }
            page++
        }
        Files.createDirectories(dataDir)
        mapper.writerWithDefaultPrettyPrinter().writeValue(commitsFile.toFile(), collected)
        return collected
    }

    private fun readCommits(path: Path): List<DumpCommit> {
        val node = mapper.readTree(path.toFile())
        return node.mapNotNull { item ->
            DumpCommit(
                sha = item.path("sha").asText(),
                message = item.path("message").asText(),
                revision = item.path("revision").asInt(),
                cacheId = item.path("cacheId").takeUnless { it.isMissingNode || it.isNull }?.asInt(),
                label = item.path("label").asText(),
            )
        }
    }

    private fun download(commit: DumpCommit, dest: Path) {
        Files.createDirectories(dest.parent)
        val tmp = dest.resolveSibling(dest.fileName.toString() + ".tmp")
        if (Files.exists(tmp)) {
            tmp.toFile().deleteRecursively()
        }
        val gitOk = runCatching { sparseCheckout(commit.sha, tmp) }.isSuccess &&
            Files.isRegularFile(tmp.resolve("config").resolve("dump.npc"))
        if (!gitOk) {
            if (Files.exists(tmp)) {
                tmp.toFile().deleteRecursively()
            }
            zipDownload(commit.sha, tmp)
        }
        if (Files.exists(dest)) {
            dest.toFile().deleteRecursively()
        }
        Files.move(tmp, dest)
    }

    private fun sparseCheckout(sha: String, dest: Path) {
        Files.createDirectories(dest)
        runGit(dest, "init")
        runGit(dest, "remote", "add", "origin", "https://github.com/Joshua-F/osrs-dumps.git")
        runGit(dest, "sparse-checkout", "init", "--cone")
        runGit(dest, "sparse-checkout", "set", "config", "interface", "script", "symbols")
        runGit(dest, "fetch", "--depth", "1", "origin", sha)
        runGit(dest, "checkout", "--force", "FETCH_HEAD")
    }

    private fun zipDownload(sha: String, dest: Path) {
        Files.createDirectories(dest)
        val zip = dest.resolve("dump.zip")
        val connection =
            java.net.URI("https://codeload.github.com/Joshua-F/osrs-dumps/zip/$sha").toURL()
                .openConnection() as java.net.HttpURLConnection
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.inputStream.use { input -> Files.copy(input, zip) }
        java.util.zip.ZipInputStream(Files.newInputStream(zip)).use { zin ->
            while (true) {
                val entry = zin.nextEntry ?: break
                val name = entry.name.substringAfter('/', missingDelimiterValue = "")
                if (name.isBlank() || entry.isDirectory) {
                    continue
                }
                val top = name.substringBefore('/')
                if (top !in DUMP_DIRS) {
                    continue
                }
                val out = dest.resolve(name)
                Files.createDirectories(out.parent)
                Files.copy(zin, out)
            }
        }
        Files.deleteIfExists(zip)
    }

    private fun runGit(dir: Path, vararg args: String) {
        val process =
            ProcessBuilder(listOf("git") + args)
                .directory(dir.toFile())
                .redirectErrorStream(true)
                .start()
        val output = process.inputStream.bufferedReader().readText()
        if (!process.waitFor(10, TimeUnit.MINUTES) || process.exitValue() != 0) {
            process.destroyForcibly()
            error("git ${args.joinToString(" ")} failed: $output")
        }
    }

    private fun loadPin(): DumpPin? {
        if (!Files.isRegularFile(pinFile)) {
            return null
        }
        return runCatching { mapper.readValue(pinFile.toFile(), DumpPin::class.java) }.getOrNull()
    }

    private fun writeGap() {
        Files.createDirectories(dataDir)
        Files.writeString(dataDir.resolve("dump-gap.txt"), gap.orEmpty())
    }

    private fun dumpPresent(path: Path): Boolean =
        Files.isRegularFile(path.resolve("config").resolve("dump.npc"))

    private fun dumpPresent(path: String): Boolean = dumpPresent(Path.of(path))

    private fun stale(path: Path): Boolean {
        val ageMs = Instant.now().toEpochMilli() - Files.getLastModifiedTime(path).toMillis()
        return ageMs > WEEK_MS
    }

    private fun dumpFile(type: String): String {
        val key = type.trim().lowercase()
        return when (key) {
            "npc" -> "dump.npc"
            "obj", "item" -> "dump.obj"
            "loc", "object" -> "dump.loc"
            "seq", "anim" -> "dump.seq"
            "varbit" -> "dump.varbit"
            "varp" -> "dump.varp"
            "enum" -> "dump.enum"
            "struct" -> "dump.struct"
            "dbrow" -> "dump.dbrow"
            "dbtable" -> "dump.dbtable"
            "param" -> "dump.param"
            "inv" -> "dump.inv"
            else -> if (key.startsWith("dump.")) key else "dump.$key"
        }
    }

    private companion object {
        private const val USER_AGENT = "OpenRune-osrs-mcp/0.2.0"
        private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
        private val DUMP_DIRS = setOf("config", "interface", "script", "symbols")
    }
}
