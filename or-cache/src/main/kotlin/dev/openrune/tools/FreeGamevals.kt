package dev.openrune.tools

import dev.openrune.cache.CLIENTSCRIPT
import dev.openrune.cache.CONFIGS
import dev.openrune.cache.ENUM
import dev.openrune.cache.HEALTHBAR
import dev.openrune.cache.HITSPLAT
import dev.openrune.cache.MODELS
import dev.openrune.cache.PARAMS
import dev.openrune.cache.STRUCT
import dev.openrune.cache.tools.gameval.GameValAssigner
import dev.openrune.filesystem.Cache
import dev.openrune.gamevals.GameValProvider
import dev.openrune.rscm.RSCMType

/** Finds ids that no gameval source and no cache entry uses, from the top of each table down. */
public object FreeGamevals {
    private val PACKED_TABLES = setOf("component", "dbcol")

    /** Tables the cache does not name, so their entries are only visible in the cache itself. */
    private val CONFIG_ARCHIVES =
        mapOf(
            "enum" to ENUM,
            "headbar" to HEALTHBAR,
            "hitmark" to HITSPLAT,
            "param" to PARAMS,
            "struct" to STRUCT,
        )

    private val INDICES = mapOf("clientscript" to CLIENTSCRIPT, "models" to MODELS)

    /** Limits the server sets below the assigner's; `AreaIndex` stores area ids as shorts. */
    private val LOWER_LIMITS = mapOf("area" to 32_766)

    public fun report(
        provider: GameValProvider,
        cache: Cache,
        table: String,
        count: Int,
        consecutive: Boolean,
    ) {
        val tables = RSCMType.RSCM_PREFIXES - PACKED_TABLES
        if (table.isEmpty()) {
            println("%-14s %7s  %s".format("table", "free", "highest free"))
            for (name in tables.sorted()) {
                val free = freeIds(provider, cache, name)
                println("%-14s %7d  %s".format(name, free.size, free.firstOrNull() ?: "-"))
            }
            return
        }

        require(table in tables) { "Unknown table '$table'. Expected one of: ${tables.sorted()}" }
        require(count > 0) { "count must be at least 1, got $count" }

        val free = freeIds(provider, cache, table)
        val picked = if (consecutive) highestRun(free, count) else free.take(count)
        require(picked.size == count) {
            val kind = if (consecutive) "consecutive ids" else "ids"
            "Table '$table' does not have $count free $kind (${free.size} free in total)"
        }

        println("[gamevals.$table]")
        picked.sorted().forEachIndexed { index, id -> println("name_${index + 1} = $id") }
    }

    private fun freeIds(provider: GameValProvider, cache: Cache, table: String): List<Int> {
        val used = provider.mappings[table]?.values.orEmpty().toHashSet()
        CONFIG_ARCHIVES[table]?.let { used += cache.files(CONFIGS, it).asList() }
        INDICES[table]?.let { used += cache.archives(it).asList() }

        val limit =
            LOWER_LIMITS[table] ?: GameValAssigner.TABLE_MAX_IDS[table] ?: GameValAssigner.MAX_ID
        val ceiling = limit - GameValAssigner.RESERVED_TOP_IDS
        return (ceiling downTo provider.maxBaseId(table) + 1).filter { it !in used }
    }

    private fun highestRun(descending: List<Int>, count: Int): List<Int> =
        descending
            .windowed(count)
            .firstOrNull { it.first() - it.last() == count - 1 }
            .orEmpty()
}
