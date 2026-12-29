package org.rsmod.tools.wiki.dumping

import dev.openrune.OsrsCacheProvider
import dev.openrune.definition.type.NpcType
import dev.openrune.filesystem.Cache
import dev.openrune.revision
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.toml.model.TomlValue
import dev.openrune.toml.rsconfig.decodeRuneScapeBlocks
import dev.openrune.toml.rsconfig.rsconfig
import dev.openrune.toml.tomlMapper
import java.nio.file.Path
import kotlin.io.path.writeText
import kotlinx.coroutines.runBlocking
import org.rsmod.tools.wiki.dumping.wiki.bucket.BucketSource
import org.rsmod.tools.wiki.dumping.wiki.bucket.monsterInfoboxes

private const val SERVER_CONFIGS = ".data/raw-cache/server"
private const val OUTPUT = "npc_combat_stats.toml"
private const val LIVE_CACHE = ".data/cache/LIVE"

/**
 * Writes the npc combat stats the client cache does not ship to `npc_combat_stats.toml`, from the
 * wiki's monster infoboxes. A stat another config already sets for an npc is left to that config.
 *
 *     ./gradlew :tools:wiki-dumping:dumpNpcCombatStats
 *
 * Flags: --offline (use the wiki responses cached by an earlier run)
 */
fun main(args: Array<String>) {
    val root = GameValLoader.resolveRoot(null)
    GameValLoader.ensureLoaded(root.toString())

    val infoboxes = runBlocking {
        BucketSource(bucketCacheDir(root.toString()), offline = "--offline" in args)
            .monsterInfoboxes(MissingCombatStats.WIKI_FIELDS, cacheKey = "combat-stats")
    }
    val versions =
        infoboxes.flatMap { box -> box.ids.map { it to box } }.groupBy({ it.first }, { it.second })
    val npcs = mutableMapOf<Int, NpcType>()
    OsrsCacheProvider.NPCDecoder(revision.first).load(Cache.load(root.resolve(LIVE_CACHE)), npcs)
    val symbols = NpcRscmLookup()
    val configured = configuredProperties(root)

    val entries =
        npcs.values
            .filter { npc -> npc.id in versions && npc.canFight() }
            .sortedBy { it.id }
            .mapNotNull { npc ->
                val symbol = symbols.toRscm(npc.id) ?: return@mapNotNull null
                val stats = MissingCombatStats.of(cachedStats(npc), versions.getValue(npc.id))
                val missing = stats.filterKeys { configKey(it) !in configured[npc.id].orEmpty() }
                if (missing.isEmpty()) null else symbol to missing
            }
    val output = root.resolve(SERVER_CONFIGS).resolve(OUTPUT)
    output.writeText(toml(entries))
    println("Wrote the combat stats of ${entries.size} npcs to $output")
}

/** Some forms have stats but no attack option, like the exposed wardens and the kraken whirlpools. */
private fun NpcType.canFight(): Boolean =
    (0 until 5).any { actions.getOpOrNull(it) == "Attack" } || cachedStats(this).isNotEmpty()

private fun cachedStats(npc: NpcType): Map<String, Int> {
    val levels =
        mapOf(
            "hitpoints" to npc.hitpoints,
            "attack_level" to npc.attack,
            "strength_level" to npc.strength,
            "defence_level" to npc.defence,
            "ranged_level" to npc.ranged,
            "magic_level" to npc.magic,
        )
    val bonuses =
        MissingCombatStats.CACHED_BONUSES.mapValues { (_, param) ->
            npc.params?.get(param.asRSCM()) as? Int ?: 0
        }
    return levels.filterValues { it != 1 } + bonuses.filterValues { it != 0 }
}

private fun configKey(property: String): String =
    if (property.startsWith("param.")) property.asRSCM().toString() else property

/**
 * What every other npc config sets, by npc id. The mapper resolves symbols while it reads, so params
 * come back as ids too; [configKey] gives the matching key for a property.
 */
private fun configuredProperties(root: Path): Map<Int, Set<String>> {
    val mapper = tomlMapper { rsconfig { enableConstantProvider() } }
    val server = root.resolve(SERVER_CONFIGS).toFile().walk().filter { it.name != OUTPUT }
    val packs =
        root.resolve("content").toFile().walk().onEnter { it.name != "build" }.filter {
            "/resources/pack/" in it.invariantSeparatorsPath
        }
    val configured = HashMap<Int, MutableSet<String>>()
    for (file in (server + packs).filter { it.extension == "toml" }) {
        for (block in mapper.decodeRuneScapeBlocks(file.toPath())) {
            if (block.name != "npc") continue
            val properties = block.map.properties
            val npc =
                checkNotNull(properties["id"] as? TomlValue.Integer) { "npc without id in $file" }
            val params = (properties["params"] as? TomlValue.Map)?.properties?.keys.orEmpty()
            configured.getOrPut(npc.value.toInt(), ::HashSet) += properties.keys + params
        }
    }
    return configured
}

private fun toml(entries: List<Pair<String, Map<String, Int>>>): String = buildString {
    appendLine("# Generated from the wiki by `gradlew :tools:wiki-dumping:dumpNpcCombatStats`.")
    appendLine("# To correct an npc by hand, set the value in npcs.toml and generate this file again.")
    for ((symbol, stats) in entries) {
        val (params, levels) = stats.entries.partition { it.key.startsWith("param.") }
        appendLine()
        appendLine("[[npc]]")
        appendLine("id = \"$symbol\"")
        appendLine("inherit = \"$symbol\"")
        levels.forEach { (property, value) -> appendLine("$property = $value") }
        if (params.isNotEmpty()) appendLine("[npc.params]")
        params.forEach { (param, value) -> appendLine("\"$param\" = $value") }
    }
}
