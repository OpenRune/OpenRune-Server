package org.rsmod.tools.mcp.dumps

import dev.openrune.OsrsCacheProvider
import dev.openrune.cache.MAPS
import dev.openrune.filesystem.Cache
import dev.openrune.map.loc.MapLocDefinition
import dev.openrune.map.loc.MapLocListDecoder
import dev.openrune.map.util.InlineByteBuf
import java.nio.file.Files
import java.nio.file.Path
import org.rsmod.tools.mcp.RepoPaths
import org.rsmod.tools.mcp.wiki.WikiTool

class LocPlacementDump(
    private val wiki: WikiTool,
    private val root: Path = RepoPaths.resolveRoot(),
) {
    fun dump(wanted: String, limit: Int): String {
        val tokens = wanted.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        require(tokens.isNotEmpty()) { "Pass loc symbols, ids, or one x1:z1:x2:z2 box." }
        val box = tokens.singleOrNull()?.let(::parseBox)
        val ids =
            if (box != null) {
                emptyMap()
            } else {
                tokens.associate { token -> resolveLoc(token) to token }
            }
        val livePath = root.resolve(".data").resolve("cache").resolve("LIVE")
        val serverPath = root.resolve(".data").resolve("cache").resolve("SERVER")
        require(Files.isDirectory(livePath)) { "Unable to find LIVE cache at $livePath." }
        val revision = RepoPaths.revision(root)
        val names = loadLocTypes(serverPath, revision)
        val hits = ArrayList<String>()
        var found = 0
        val cache = Cache.load(livePath)
        try {
            for (squareX in 0 until SQUARES) {
                for (squareZ in 0 until SQUARES) {
                    val encoded = cache.data(MAPS, (squareX shl 8) or squareZ, 1) ?: continue
                    val decoded =
                        runCatching { MapLocListDecoder.decode(InlineByteBuf(encoded)) }.getOrNull()
                            ?: continue
                    for (packed in decoded.spawns.longIterator()) {
                        val loc = MapLocDefinition(packed)
                        val x = squareX * SQUARE_SIZE + loc.localX
                        val z = squareZ * SQUARE_SIZE + loc.localZ
                        if (box != null && !box.holds(x, z)) {
                            continue
                        }
                        val symbol = if (box != null) "-" else ids[loc.id] ?: continue
                        val type = names[loc.id]
                        found++
                        if (hits.size < limit) {
                            hits +=
                                "$symbol\t${loc.id}\t$x\t$z\t${loc.level}\t${loc.angle}\t" +
                                    "${loc.shape}\t${type?.name ?: ""}\t${type?.ops ?: ""}"
                        }
                    }
                }
            }
        } finally {
            cache.close()
        }
        return buildString {
            appendLine("loc\tid\tx\tz\tlevel\tangle\tshape\tname\tops")
            hits.forEach { appendLine(it) }
            append("$found placements")
            if (found > hits.size) {
                append(" (showing ${hits.size})")
            }
        }
    }

    private fun resolveLoc(token: String): Int {
        token.toIntOrNull()?.let { return it }
        val symbol = if (token.startsWith("loc.")) token else "loc.$token"
        return wiki.gameValId(symbol)
            ?: throw IllegalArgumentException("No loc gameval for '$token'.")
    }

    @Volatile private var cachedTypes: Pair<Int, Map<Int, LocInfo>>? = null

    private fun loadLocTypes(serverPath: Path, revision: Int): Map<Int, LocInfo> {
        cachedTypes?.takeIf { it.first == revision }?.let { return it.second }
        if (!Files.isDirectory(serverPath)) {
            return emptyMap()
        }
        val cache = Cache.load(serverPath)
        try {
            val provider = OsrsCacheProvider(cache, revision)
            provider.init()
            val loaded =
                provider.objects.mapValues { (_, value) ->
                    LocInfo(name = readName(value), ops = readOps(value))
                }
            cachedTypes = revision to loaded
            return loaded
        } finally {
            cache.close()
        }
    }

    private fun readName(value: Any): String =
        runCatching { value.javaClass.getMethod("getName").invoke(value) as? String }
            .getOrNull()
            .orEmpty()

    private fun readOps(value: Any): String {
        val actions =
            runCatching { value.javaClass.getMethod("getActions").invoke(value) }.getOrNull()
                ?: return ""
        return (0 until 5)
            .mapNotNull { index ->
                runCatching {
                        actions.javaClass.methods
                            .firstOrNull { it.name == "getOpOrNull" && it.parameterCount == 1 }
                            ?.invoke(actions, index) as? String
                    }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
            }
            .joinToString("|")
    }

    private fun parseBox(text: String): Box? {
        val parts = text.split(':').mapNotNull(String::toIntOrNull)
        return if (parts.size == 4) Box(parts[0], parts[1], parts[2], parts[3]) else null
    }

    private data class Box(val x1: Int, val z1: Int, val x2: Int, val z2: Int) {
        fun holds(x: Int, z: Int): Boolean = x in x1..x2 && z in z1..z2
    }

    private data class LocInfo(val name: String, val ops: String)

    private companion object {
        private const val SQUARES = 256
        private const val SQUARE_SIZE = 64
    }
}
