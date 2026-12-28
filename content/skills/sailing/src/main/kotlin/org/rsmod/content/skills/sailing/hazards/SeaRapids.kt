package org.rsmod.content.skills.sailing.hazards

import dev.openrune.ServerCacheManager
import dev.openrune.types.varp.baseVar
import dev.openrune.types.varp.bits
import org.rsmod.api.table.sailing.SailingSeaRapidRow
import org.rsmod.content.skills.sailing.barracuda.CourseRapid
import org.rsmod.game.entity.Player

/** A rapid on the open sea, and the varbit that shows it (-1: one that always flows). */
public class SeaRapid(public val loc: String, public val rapid: CourseRapid, internal val type: Int, internal val varbit: Int)

/**
 * The open sea's rapids, from the sailing pack. Each sea's charting rapids
 * (`sailing_charting_rapids_<sea>`) are multilocs on the sea's
 * `sailing_sea_<sea>_charting_complete` varbit, so they flow only for a player who has fully charted
 * that sea (Wiki: Sea charting, "Fully charting this sea has unlocked the use of some rapids within
 * it."); the shown loc's name gives the tier (gentle, strong, powerful). The plain rapids always
 * flow. They work like the Barracuda Trials' rapids.
 */
public object SeaRapids {
    public val all: List<SeaRapid> = SailingSeaRapidRow.all().flatMap { it.toRapids() }

    private val bySquare: Map<Int, List<SeaRapid>> = groupBySquare()

    /** Reads every rapid at startup, so a gap in them stops the server from starting. */
    public fun load() {
        check(all.isNotEmpty()) { "The open sea has no rapids." }
    }

    /** The rapids in the mapsquare holding the tile. */
    public fun near(x: Int, z: Int): List<SeaRapid> = bySquare[square(x, z)].orEmpty()

    /** Whether [sea] flows for [player]. */
    public fun flows(player: Player, sea: SeaRapid): Boolean = shown(player, sea) != null

    /** The rapids near the tile that flow for [player]. */
    public fun flowing(player: Player, x: Int, z: Int): List<CourseRapid> =
        near(x, z).mapNotNull { sea -> shown(player, sea)?.let { tier -> if (tier == sea.rapid.tier) sea.rapid else sea.rapid.copy(tier = tier) } }

    /** The tier the player sees [sea] at, or null where it isn't shown. */
    private fun shown(player: Player, sea: SeaRapid): Int? {
        if (sea.varbit < 0) {
            return sea.rapid.tier
        }
        val type = ServerCacheManager.getObject(sea.type) ?: return null
        val varbit = ServerCacheManager.getVarbit(sea.varbit) ?: return null
        val bits = varbit.bits
        val value = (player.vars[varbit.baseVar] ushr bits.first) and ((1 shl (bits.last - bits.first + 1)) - 1)
        val shown = type.multiLoc.getOrNull(value)?.and(0xFFFF)?.takeIf { it != 0xFFFF } ?: return null
        return tierOf(shown)
    }

    private fun tierOf(loc: Int): Int? {
        val name = ServerCacheManager.getObject(loc)?.name?.lowercase() ?: return null
        val tier = CourseRapid.TIER_NAMES.indexOfFirst { name.startsWith(it) }
        return if (tier >= 0) tier + 1 else null
    }

    private fun square(x: Int, z: Int): Int = ((x shr 6) shl 8) or (z shr 6)

    private fun groupBySquare(): Map<Int, List<SeaRapid>> {
        val map = HashMap<Int, MutableList<SeaRapid>>()
        for (sea in all) {
            val sw = sea.rapid.southWest
            val size = sea.rapid.size
            val squares = setOf(square(sw.x, sw.z), square(sw.x + size - 1, sw.z), square(sw.x, sw.z + size - 1), square(sw.x + size - 1, sw.z + size - 1))
            for (key in squares) map.getOrPut(key) { ArrayList() } += sea
        }
        return map
    }

    private fun SailingSeaRapidRow.toRapids(): List<SeaRapid> {
        val shown = rapid.multiLoc.map { it and 0xFFFF }.filter { it != 0xFFFF }
        val tier = checkNotNull(shown.firstNotNullOfOrNull { tierOf(it) } ?: tierOf(rapid.id)) { "${rapid.internalName} has no tier." }
        val varbit = if (shown.isEmpty()) -1 else rapid.multiVarBit
        return spots.map { SeaRapid(rapid.internalName, CourseRapid(it, rapid.width, tier), rapid.id, varbit) }
    }
}
