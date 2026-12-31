package org.rsmod.tools.mcp.wiki

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest

class WikiSession(
    val tool: WikiTool,
    private val client: HttpClient,
) : AutoCloseable {
    override fun close() {
        client.close()
    }
}

class WikiTool(
    private val wikiProvider: () -> WikiClient,
    private val gameValToolProvider: () -> GameValTool = { GameValTool.load() },
    private val cacheTool: CacheTool = CacheTool(),
) {
    private val wiki: WikiClient by lazy(wikiProvider)

    @Volatile private var gameValsTool: GameValTool? = null
    private val gameValsLock = Any()

    private fun gameVals(): GameValTool {
        gameValsTool?.let { return it }
        synchronized(gameValsLock) {
            gameValsTool?.let { return it }
            return gameValToolProvider().also { gameValsTool = it }
        }
    }

    fun reloadGamevalsFromDisk(): String {
        val fresh = gameValToolProvider()
        synchronized(gameValsLock) {
            gameValsTool = fresh
        }
        return "gamevals ${fresh.totalMappingEntries()}"
    }

    fun reloadCacheSnapshotsFromDisk(): String {
        cacheTool.clearSnapshots()
        return "cache cleared"
    }

    fun reloadAllLocalData(): String =
        reloadGamevalsFromDisk() + "\n" + reloadCacheSnapshotsFromDisk()

    fun gameValDefined(fullKey: String): Boolean = gameVals().defined(fullKey)

    fun gameValId(fullKey: String): Int? = gameVals().idOf(fullKey)

    companion object {
        private const val DATA_TRUNCATE_CHARS = 800

        fun connect(): WikiSession {
            val mapper = jacksonObjectMapper()
            val client =
                HttpClient(CIO) {
                    install(HttpTimeout) {
                        requestTimeoutMillis = 20_000
                        connectTimeoutMillis = 10_000
                        socketTimeoutMillis = 20_000
                    }
                    defaultRequest { headers.append("User-Agent", "OpenRune-osrs-mcp/0.2.0") }
                }
            return WikiSession(WikiTool(wikiProvider = { WikiClient(client, mapper) }), client)
        }
    }

    private data class SpawnCoord(val x: Int, val y: Int)

    private data class LocEntry(
        val name: String,
        val location: String,
        val mapId: String?,
        val plane: String?,
        val members: String?,
        val levels: String?,
        val coords: List<SpawnCoord>,
    )

    suspend fun wikiSearch(query: String, limit: Int): String {
        val hits = wiki.search(query, limit)
        if (hits.isEmpty()) {
            return "No wiki matches found for '$query'."
        }

        return buildString {
            appendLine("wiki-only")
            hits.forEach { hit ->
                append(hit.title)
                if (hit.snippet.isNotBlank()) {
                    append(" — ")
                    append(hit.snippet.take(120))
                }
                appendLine()
            }
        }.trimEnd()
    }

    suspend fun wikiPage(title: String, maxChars: Int): String {
        val page = wiki.page(title, maxChars)
        return buildString {
            append("wiki-only ${page.title}")
            page.revisionId?.let { append(" rev $it") }
            appendLine()
            append(page.text)
        }.trimEnd()
    }

    suspend fun wikiHistory(title: String, limit: Int): String {
        val revisions = wiki.history(title, limit)
        if (revisions.isEmpty()) {
            return "No wiki revisions found for '$title'."
        }
        return buildString {
            appendLine("wiki-only $title")
            revisions.forEach { revision ->
                append("${revision.timestamp} rev ${revision.id} ${revision.user}")
                if (revision.comment.isNotBlank()) {
                    append(" ${revision.comment.take(80)}")
                }
                appendLine()
            }
        }.trimEnd()
    }

    suspend fun wikiTranscript(title: String): String {
        val page = wiki.transcript(title)
        return WikiTranscript.format(page.title, page.text, page.lastEdited, page.revisionId)
    }

    suspend fun wikiNpcSpawns(title: String, npcName: String?, location: String?): String {
        val source = wiki.rawPageSource(title)
        val infoboxSection = formatInfoboxNpcIdsResolved(source)
        val allEntries = parseLocEntries(source)
        if (allEntries.isEmpty()) {
            return buildString {
                append("wiki-only no LocLine on '$title'")
                if (infoboxSection.isNotBlank()) {
                    appendLine()
                    append(infoboxSection)
                }
            }.trimEnd()
        }

        val byNpc =
            if (npcName.isNullOrBlank()) {
                allEntries
            } else {
                allEntries.filter { it.name.equals(npcName, ignoreCase = true) }
            }

        val filtered =
            if (location.isNullOrBlank()) {
                byNpc
            } else {
                byNpc.filter { it.location.contains(location, ignoreCase = true) }
            }

        if (filtered.isEmpty()) {
            return buildString {
                append("No spawn entries matched")
                if (!npcName.isNullOrBlank()) append(" npc='$npcName'")
                if (!location.isNullOrBlank()) append(" location='$location'")
                append(" on '$title'.")
                if (infoboxSection.isNotBlank()) {
                    appendLine()
                    append(infoboxSection)
                }
            }.trimEnd()
        }

        return buildString {
            appendLine("wiki-only ${filtered.size} spawns on '$title'")
            filtered.forEach { entry ->
                append("${entry.name} @ ${entry.location}")
                entry.levels?.let { append(" lvl=$it") }
                entry.plane?.let { append(" plane=$it") }
                append(" n=${entry.coords.size} ")
                appendLine(entry.coords.joinToString("|") { "${it.x},${it.y}" })
            }
            if (infoboxSection.isNotBlank()) {
                append(infoboxSection)
            }
        }.trimEnd()
    }

    private fun formatInfoboxNpcIdsResolved(source: String): String {
        val lines = WikiInfoboxNpcIds.parseMonsterIdLines(source)
        if (lines.isEmpty()) {
            return ""
        }
        return buildString {
            for (line in lines) {
                for (id in line.npcIds) {
                    val keys = gameVals().reverseLookupNpc(id)
                    appendLine(
                        if (keys.isEmpty()) {
                            "${line.label} $id"
                        } else {
                            "${line.label} $id ${keys.joinToString(",")}"
                        },
                    )
                }
            }
        }.trimEnd()
    }

    fun gamevalSearch(query: String?, table: String?, id: Int?, limit: Int): String {
        val normalizedQuery = query?.trim().orEmpty().ifBlank { null }
        val normalizedTable = table?.trim().orEmpty().ifBlank { null }
        val result = gameVals().search(query = normalizedQuery, table = normalizedTable, id = id, limit = limit)
        if (result.totalMatches == 0) {
            return buildString {
                append("No gameval entries matched")
                if (normalizedQuery != null) append(" query='$normalizedQuery'")
                if (normalizedTable != null) append(" table='$normalizedTable'")
                if (id != null) append(" id=$id")
                append(".")
            }
        }

        return buildString {
            if (result.totalMatches > result.matches.size) {
                appendLine("${result.matches.size}/${result.totalMatches}")
            }
            result.matches.forEach { match ->
                appendLine("${match.fullKey}=${match.id}")
            }
        }.trimEnd()
    }

    fun cacheSearch(cache: CacheKind, type: CacheSearchType, query: String?, id: Int?, limit: Int): String {
        val normalizedQuery = query?.trim().orEmpty().ifBlank { null }
        val result = cacheTool.search(cacheKind = cache, type = type, query = normalizedQuery, id = id, limit = limit)
        if (result.totalMatches == 0) {
            return buildString {
                append("No cache entries matched")
                append(" cache='${cache.name}'")
                append(" type='${type.key}'")
                if (normalizedQuery != null) append(" query='$normalizedQuery'")
                if (id != null) append(" id=$id")
                append('.')
            }
        }

        return buildString {
            appendLine("${result.cache.name} ${result.matches.size}/${result.totalMatches}")
            result.matches.forEach { hit ->
                append("${hit.type} ${hit.id} ${hit.name} ${hit.summary}")
                if (id != null) {
                    val data =
                        if (hit.data.length <= DATA_TRUNCATE_CHARS) {
                            hit.data
                        } else {
                            hit.data.take(DATA_TRUNCATE_CHARS) + "..."
                        }
                    append(" ")
                    append(data)
                }
                appendLine()
            }
        }.trimEnd()
    }

    private fun parseLocEntries(source: String): List<LocEntry> {
        val blockRegex = Regex("\\{\\{LocLine\\b(.*?)\\}\\}", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return blockRegex
            .findAll(source)
            .mapNotNull { parseLocEntry(it.groupValues[1]) }
            .toList()
    }

    private fun parseLocEntry(block: String): LocEntry? {
        val coords =
            Regex("x:(\\d+),y:(\\d+)", RegexOption.IGNORE_CASE)
                .findAll(block)
                .mapNotNull {
                    val x = it.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                    val y = it.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                    SpawnCoord(x, y)
                }
                .toList()

        val name = readField(block, "name") ?: return null
        val location = readField(block, "location") ?: "Unknown"

        return LocEntry(
            name = sanitizeWikiMarkup(name),
            location = sanitizeWikiMarkup(location),
            mapId = readField(block, "mapID"),
            plane = readField(block, "plane"),
            members = readField(block, "members"),
            levels = readField(block, "levels"),
            coords = coords,
        )
    }

    private fun readField(block: String, key: String): String? {
        val regex = Regex("\\|\\s*${Regex.escape(key)}\\s*=\\s*([^\\n\\r]*)", RegexOption.IGNORE_CASE)
        val value = regex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return value.takeIf { it.isNotBlank() }
    }

    private fun sanitizeWikiMarkup(input: String): String =
        input
            .replace(Regex("\\[\\[([^|\\]]+)\\|([^\\]]+)\\]\\]"), "$2")
            .replace(Regex("\\[\\[([^\\]]+)\\]\\]"), "$1")
            .trim()
}
