package org.rsmod.content.skills.sailing.salvage

import kotlin.random.Random

/**
 * A kind of shipwreck: its raised ([active]) and sunken locs, the Sailing level and hook XP it
 * gives, the salvage it yields, how long it stays up once salvaged, and the success chart per
 * hook tier (bronze to dragon, out of 256 at levels 1 and 99).
 */
public data class WreckType(
    val key: String,
    val active: String,
    val sunken: String,
    val level: Int,
    val xp: Double,
    val salvage: String,
    val despawnSeconds: Int,
    val success: List<Pair<Int, Int>>,
    val salvageName: String,
    val inspectName: String,
    val idle: String,
    val sunkenIdle: String,
    val sink: String,
    val rise: String,
) {
    /** Game ticks (0.6s) from the first salvage until the wreck sinks. */
    val despawnTicks: Int
        get() = Math.round(despawnSeconds / 0.6).toInt()
}

public enum class ClueTier(val scroll: String, val prefix: String) {
    Beginner("obj.trail_clue_beginner", "trail_clue_beginner"),
    Easy("obj.trail_clue_easy_simple001", "trail_clue_easy"),
    Medium("obj.trail_clue_medium_sextant001", "trail_clue_medium"),
    Hard("obj.trail_clue_hard_map001", "trail_clue_hard"),
}

/** A salvage's clue scroll: one in [oneIn]; [preRoll] rolls it before the loot, in its place. */
public data class SalvageClue(val tier: ClueTier, val oneIn: Int, val preRoll: Boolean)

public data class SalvageFind(val obj: String, val min: Int, val max: Int, val collectionLog: Boolean = false)

/** A roll made before the table: one in [oneIn], skipped while the player owns [unlessOwned]. */
public data class PreRoll(val find: SalvageFind, val oneIn: Int, val unlessOwned: List<String> = emptyList())

public enum class SharedTable {
    RareSeed,
    UsefulHerb,
    CombatHerb,
    Gem,
}

/** A line of a salvage's table: a find, or a roll of a shared table ([empty] for its blank). */
public data class TableLine(
    val weight: Int,
    val find: SalvageFind? = null,
    val shared: SharedTable? = null,
    val empty: SalvageFind? = null,
)

public data class SalvageType(
    val obj: String,
    val name: String,
    val level: Int,
    val xp: Double,
    val clue: SalvageClue? = null,
    val preRolls: List<PreRoll>,
    val table: List<TableLine>,
) {
    val total: Int = table.sumOf { it.weight }
}

public data class WreckSpot(val x: Int, val z: Int, val level: Int, val rotation: Int)

/** A wreck site: its type's key, how many of its wrecks are raised at once, and its wrecks. */
public data class WreckSite(val type: String, val active: Int, val spots: List<WreckSpot>)

/** What sorting one salvage gives. */
public sealed interface SalvageRoll {
    data class Found(val obj: String, val count: Int, val collectionLog: Boolean) : SalvageRoll

    data class Shared(val table: SharedTable, val empty: SalvageFind?) : SalvageRoll

    data object Clue : SalvageRoll

    data object Nothing : SalvageRoll
}

public object Salvages {
    val wrecks: Map<String, WreckType> = SalvageData.wrecks.associateBy { it.key }
    val wrecksByActive: Map<String, WreckType> = SalvageData.wrecks.associateBy { it.active }
    val salvage: List<SalvageType> = SalvageData.salvage
    val bySalvageObj: Map<String, SalvageType> = salvage.associateBy { it.obj }

    /** Hook tiers, as the hooks' loc names spell them. */
    val hookTiers: List<String> = listOf("bronze", "iron", "steel", "mithril", "adamant", "rune", "dragon")

    /** A salvaging hook loc's tier (0 bronze to 6 dragon), or -1 if [locName] isn't a hook. */
    fun hookTier(locName: String): Int {
        val name = locName.removePrefix("loc.")
        if (!name.startsWith("salvaging_hook_")) {
            return -1
        }
        val parts = name.removePrefix("salvaging_hook_").split('_')
        return parts.firstNotNullOfOrNull { part -> hookTiers.indexOf(part).takeIf { it >= 0 } } ?: -1
    }

    /**
     * Rolls a salvage's find: a pre-roll clue first ([clueOneIn], 0 for none), then its pre-rolls
     * in order (skipping one whose items the player [owns]), then its weighted table.
     */
    fun roll(
        type: SalvageType,
        random: Random,
        owns: (List<String>) -> Boolean = { false },
        clueOneIn: Int = 0,
    ): SalvageRoll {
        if (clueOneIn > 0 && random.nextInt(clueOneIn) == 0) {
            return SalvageRoll.Clue
        }
        for (pre in type.preRolls) {
            if (pre.unlessOwned.isNotEmpty() && owns(pre.unlessOwned)) {
                continue
            }
            if (random.nextInt(pre.oneIn) == 0) {
                return found(pre.find, random)
            }
        }
        var roll = random.nextInt(type.total)
        for (line in type.table) {
            if (roll < line.weight) {
                val shared = line.shared
                if (shared != null) {
                    return SalvageRoll.Shared(shared, line.empty)
                }
                return found(checkNotNull(line.find), random)
            }
            roll -= line.weight
        }
        return SalvageRoll.Nothing
    }

    private fun found(find: SalvageFind, random: Random): SalvageRoll.Found =
        SalvageRoll.Found(find.obj, find.min + random.nextInt(find.max - find.min + 1), find.collectionLog)
}
