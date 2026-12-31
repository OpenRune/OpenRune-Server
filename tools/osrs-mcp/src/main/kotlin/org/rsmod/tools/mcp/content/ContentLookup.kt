package org.rsmod.tools.mcp.content

import java.nio.file.Files
import java.nio.file.Path
import org.rsmod.tools.mcp.EvidenceRuntime
import org.rsmod.tools.mcp.RepoPaths
import org.rsmod.tools.mcp.wiki.WikiTool

class ContentLookup(
    private val wiki: WikiTool,
    private val runtime: EvidenceRuntime,
    private val root: Path = RepoPaths.resolveRoot(),
) {
    fun dropLookup(query: String, limit: Int): String {
        val needle = query.trim()
        require(needle.isNotEmpty()) { "query is required." }
        val hits = mutableListOf<String>()
        val drops = root.resolve("content").resolve("drops")
        if (Files.isDirectory(drops)) {
            Files.walk(drops).use { stream ->
                stream.filter { Files.isRegularFile(it) }.forEach { file ->
                    val text = Files.readString(file)
                    if (!text.contains(needle, ignoreCase = true)) {
                        return@forEach
                    }
                    if (file.fileName.toString().endsWith(".toml") ||
                        file.fileName.toString().endsWith(".kt")
                    ) {
                        hits += formatDropHit(file, text, needle)
                    }
                }
            }
        }
        if (hits.isEmpty()) {
            return "No drop tables matched '$needle'."
        }
        return hits.take(limit.coerceIn(1, 20)).joinToString("\n")
    }

    fun shopLookup(query: String, limit: Int): String {
        val needle = query.trim()
        require(needle.isNotEmpty()) { "query is required." }
        val hits = mutableListOf<String>()
        val content = root.resolve("content")
        if (Files.isDirectory(content)) {
            Files.walk(content).use { stream ->
                stream
                    .filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt") }
                    .forEach { file ->
                        val lines = Files.readAllLines(file)
                        lines.forEachIndexed { index, line ->
                            if (!line.contains("shops.open") && !line.contains("\"inv.")) {
                                return@forEachIndexed
                            }
                            if (!line.contains(needle, ignoreCase = true) &&
                                !file.fileName.toString().contains(needle, ignoreCase = true)
                            ) {
                                val nearby =
                                    lines.subList(
                                        (index - 3).coerceAtLeast(0),
                                        (index + 4).coerceAtMost(lines.size),
                                    )
                                if (nearby.none { it.contains(needle, ignoreCase = true) }) {
                                    return@forEachIndexed
                                }
                            }
                            hits +=
                                "${root.relativize(file)}:${index + 1} ${line.trim()}"
                        }
                    }
            }
        }
        val invHits = invDumpHits(needle)
        return buildString {
            if (hits.isEmpty() && invHits.isBlank()) {
                append("No shops matched '$needle'.")
            } else {
                if (hits.isNotEmpty()) {
                    appendLine("Source:")
                    hits.take(limit.coerceIn(1, 30)).forEach { appendLine("  $it") }
                }
                if (invHits.isNotBlank()) {
                    appendLine("Pinned dump.inv:")
                    append(invHits)
                }
            }
        }.trimEnd()
    }

    fun handlerLookup(symbol: String, limit: Int): String = handlerLookup(symbol, limit, root)

    companion object {
        private val QUOTED = Regex("\"([^\"\\\\]*)\"|'([^']*)'")
        private val NAME = Regex("[A-Za-z0-9_:\\-]+")
        private val HANDLER = Regex("""on(Op|Ap|UnimplementedOp)(Npc|Loc)""")
        private val TABLES =
            setOf(
                "obj",
                "npc",
                "loc",
                "seq",
                "inv",
                "varp",
                "varbit",
                "enum",
                "struct",
                "dbrow",
                "dbtable",
                "interface",
                "component",
                "param",
                "stat",
                "category",
                "content",
                "area",
                "midi",
                "currency",
            )


        fun handlerLookup(symbol: String, limit: Int, root: Path = RepoPaths.resolveRoot()): String {
            val needle = symbol.trim()
            require(needle.isNotEmpty()) { "symbol is required." }
            val hits = mutableListOf<String>()
            val content = root.resolve("content")
            if (Files.isDirectory(content)) {
                Files.walk(content).use { stream ->
                    stream
                        .filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt") }
                        .forEach { file ->
                            Files.readAllLines(file).forEachIndexed { index, line ->
                                if (!line.contains(needle)) {
                                    return@forEachIndexed
                                }
                                if (HANDLER.containsMatchIn(line) ||
                                    line.contains("onOp") ||
                                    line.contains("onAp")
                                ) {
                                    hits += "${root.relativize(file)}:${index + 1} ${line.trim()}"
                                }
                            }
                        }
                }
            }
            return if (hits.isEmpty()) {
                "no source hits"
            } else {
                hits.take(limit.coerceIn(1, 40)).joinToString("\n")
            }
        }
    }

    fun travelCoverage(query: String?, limit: Int): String {
        val dir = root.resolve("build").resolve("reports").resolve("travel-coverage")
        val summary = dir.resolve("travel-coverage.md")
        val csv = dir.resolve("unhandled-travel.csv")
        if (!Files.isRegularFile(summary) && !Files.isRegularFile(csv)) {
            return "No travel coverage report. Run gradlew travelReport first."
        }
        val needle = query?.trim()?.lowercase().orEmpty()
        return buildString {
            if (Files.isRegularFile(summary)) {
                val text = Files.readString(summary)
                appendLine(if (text.length > 6_000) text.take(6_000) + "\n... (truncated)" else text)
            }
            if (Files.isRegularFile(csv)) {
                appendLine("Unhandled placements:")
                Files.readAllLines(csv)
                    .drop(1)
                    .filter { needle.isBlank() || it.lowercase().contains(needle) }
                    .take(limit.coerceIn(1, 50))
                    .forEach { appendLine("  $it") }
            }
        }.trimEnd()
    }

    fun checkGamevals(path: String?, limit: Int): String {
        val scanRoot =
            if (path.isNullOrBlank()) {
                root.resolve("content")
            } else {
                val cleaned = path.replace('\\', '/').trimStart('/')
                require(!cleaned.contains("..")) { "path must stay inside the repository." }
                root.resolve(cleaned)
            }
        require(Files.exists(scanRoot)) { "Nothing to scan at $scanRoot." }
        val missing = linkedMapOf<String, MutableList<String>>()
        var scanned = 0
        var references = 0
        val files =
            if (Files.isRegularFile(scanRoot)) {
                listOf(scanRoot)
            } else {
                Files.walk(scanRoot).use { stream ->
                    stream.filter { Files.isRegularFile(it) }.toList()
                }
            }
        for (file in files) {
            val name = file.fileName.toString()
            if (name == "gamevals.toml") {
                continue
            }
            val ext = name.substringAfterLast('.', "")
            if (ext !in setOf("kt", "kts", "toml", "tsv")) {
                continue
            }
            scanned++
            val relative = root.relativize(file).toString().replace('\\', '/')
            Files.readAllLines(file).forEachIndexed { index, line ->
                if (line.trimStart().startsWith("#") || line.trimStart().startsWith("//")) {
                    return@forEachIndexed
                }
                QUOTED.findAll(line).forEach { match ->
                    val literal = match.groupValues[1].ifEmpty { match.groupValues[2] }
                    val key = parseReference(literal) ?: return@forEach
                    references++
                    if (!wiki.gameValDefined(key)) {
                        missing.getOrPut(key) { mutableListOf() } += "$relative:${index + 1}"
                    }
                }
            }
        }
        return buildString {
            appendLine("scanned $scanned refs $references")
            if (missing.isEmpty()) {
                append("ok")
            } else {
                missing.entries.take(limit.coerceIn(1, 50)).forEach { (key, uses) ->
                    appendLine("$key ${uses.take(3).joinToString(",")}")
                }
            }
        }.trimEnd()
    }

    private fun formatDropHit(file: Path, text: String, needle: String): String {
        val relative = root.relativize(file).toString().replace('\\', '/')
        val lines =
            text.lineSequence()
                .map { it.trim() }
                .filter {
                    it.contains(needle, ignoreCase = true) ||
                        it.startsWith("npcs") ||
                        it.startsWith("id =") ||
                        it.contains("npc.") ||
                        it.contains("obj.")
                }
                .take(12)
                .toList()
        return "$relative ${lines.joinToString(" | ")}"
    }

    private fun invDumpHits(needle: String): String {
        val pin = runtime.dumps.pin ?: return ""
        val path = Path.of(pin.path).resolve("config").resolve("dump.inv")
        if (!Files.isRegularFile(path)) {
            return ""
        }
        return runtime.dumps.lookupInv(id = needle.toIntOrNull(), query = needle, limit = 5)
    }

    private fun parseReference(literal: String): String? {
        val dot = literal.indexOf('.')
        if (dot <= 0 || dot == literal.lastIndex) {
            return null
        }
        if (literal.substring(0, dot) !in TABLES) {
            return null
        }
        val name = literal.substring(dot + 1)
        return literal.takeIf { NAME.matches(name) && !name.endsWith('_') }
    }
}
