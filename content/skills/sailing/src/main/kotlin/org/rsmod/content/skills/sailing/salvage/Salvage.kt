package org.rsmod.content.skills.sailing.salvage

import org.rsmod.api.table.sailing.SailingShipwreckRow
import org.rsmod.api.table.sailing.SailingShipwreckSiteRow
import org.rsmod.map.CoordGrid

/**
 * A kind of shipwreck: its raised ([active]) and sunken locs, the Sailing level and hook XP it
 * gives, the salvage it yields (and the XP for sorting it), how long it stays up once salvaged, and
 * the success chart per hook tier (bronze to dragon, out of 256 at levels 1 and 99).
 */
public data class WreckType(
    val key: String,
    val active: String,
    val sunken: String,
    val level: Int,
    val xp: Double,
    val salvage: String,
    val sortXp: Double,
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

public data class WreckSpot(val coords: CoordGrid, val rotation: Int)

/** A wreck site: its wrecks' type, how many of them are raised at once, and where they lie. */
public data class WreckSite(val type: WreckType, val raised: Int, val spots: List<WreckSpot>)

/** The shipwrecks and their sites, from the sailing pack. What sorting salvage gives is in the drop tables. */
public object Salvages {
    /** Each kind of wreck by its key, the lowest level first. */
    val wrecks: Map<String, WreckType> by lazy {
        SailingShipwreckRow.all().map { it.toWreck() }.sortedBy { it.level }.associateBy { it.key }
    }

    val wrecksByActive: Map<String, WreckType> by lazy { wrecks.values.associateBy { it.active } }

    val sites: List<WreckSite> by lazy {
        SailingShipwreckSiteRow.all().map { row ->
            WreckSite(wrecksByActive.getValue(row.wreck.internalName), row.raised, row.spots.zip(row.rotations, ::WreckSpot))
        }
    }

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

    private fun SailingShipwreckRow.toWreck(): WreckType =
        WreckType(
            key = key,
            active = active.internalName,
            sunken = sunken.internalName,
            level = level,
            xp = xp / XP_SCALE,
            salvage = salvage.internalName,
            sortXp = sortXp / XP_SCALE,
            despawnSeconds = despawnSeconds,
            success = success.chunked(2) { (low, high) -> low to high },
            salvageName = salvageName,
            inspectName = inspectName,
            idle = idle.internalName,
            sunkenIdle = sunkenIdle.internalName,
            sink = sink.internalName,
            rise = rise.internalName,
        )

    private const val XP_SCALE = 10.0
}
