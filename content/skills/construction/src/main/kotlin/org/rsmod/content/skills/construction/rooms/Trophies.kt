package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.ItemServerType
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.construction.ConstructionTrophyMountRow
import org.rsmod.api.table.construction.ConstructionTrophyRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** A display for heads or fish as it hangs in a house, with the trophy it shows, if any. */
internal class TrophyDisplay(
    val mount: ConstructionTrophyMountRow,
    val tier: Int,
    val trophy: ConstructionTrophyRow?,
)

/** What an upgrade of a display costs, and what hangs there afterwards. */
internal class TrophyUpgrade(val cost: FurnitureRow, val result: FurnitureRow)

/** The trophies a player has mounted. They belong to the player and can be shown on any display. */
internal object Trophies {
    private val trophies = ConstructionTrophyRow.all()

    private val displays: Map<Int, TrophyDisplay> =
        buildMap {
            for (mount in ConstructionTrophyMountRow.all()) {
                for ((tier, blank) in mount.display.withIndex()) {
                    put(blank.rowId, TrophyDisplay(mount, tier, trophy = null))
                }
            }
            for (trophy in trophies) {
                for ((index, furniture) in trophy.furniture.withIndex()) {
                    val tier = trophy.lowestTier + index
                    put(furniture.rowId, TrophyDisplay(trophy.mount, tier, trophy))
                }
            }
        }

    private val upgrades: Set<Int> =
        displays.keys.mapNotNull { upgradeOf(FurnitureRow.getRow(it))?.cost?.rowId }.toSet()

    private var Player.mounted: Int by intVarp("varp.poh_trophies_mounted")

    /** Every trophy fits on the best display, so what is missing in its list are cheaper ones. */
    val ConstructionTrophyRow.lowestTier: Int
        get() = mount.display.size - furniture.size

    fun displayOf(furniture: FurnitureRow): TrophyDisplay? = displays[furniture.rowId]

    fun all(): Collection<FurnitureRow> = displays.keys.map(FurnitureRow::getRow)

    fun byLine(line: Int): ConstructionTrophyRow? = trophies.firstOrNull { it.line == line }

    fun ofStuffed(obj: ItemServerType): ConstructionTrophyRow? =
        trophies.firstOrNull { trophy -> trophy.stuffed.any { it.id == obj.id } }

    /** [trophy] on a display of [tier], or null when that display is too cheap for it. */
    fun onDisplay(trophy: ConstructionTrophyRow, tier: Int): FurnitureRow? =
        trophy.furniture.getOrNull(tier - trophy.lowestTier)

    fun upgradeOf(furniture: FurnitureRow): TrophyUpgrade? {
        val display = displayOf(furniture) ?: return null
        val next = display.tier + 1
        if (display.trophy != null) {
            return onDisplay(display.trophy, next)?.let { TrophyUpgrade(it, it) }
        }
        val cost = display.mount.upgrade.getOrNull(display.tier) ?: return null
        return TrophyUpgrade(cost, display.mount.display[next])
    }

    fun isUpgrade(furniture: FurnitureRow): Boolean = furniture.rowId in upgrades

    fun lines(player: Player): Int = player.mounted

    fun has(player: Player, trophy: ConstructionTrophyRow): Boolean =
        player.mounted and (1 shl trophy.line) != 0

    fun hasAny(player: Player, mount: ConstructionTrophyMountRow): Boolean =
        trophies.any { it.mount.rowId == mount.rowId && has(player, it) }

    /** Takes the stuffed [obj] of [trophy] out of [inv] and keeps the trophy, or does neither. */
    fun mount(
        player: Player,
        inv: Inventory,
        trophy: ConstructionTrophyRow,
        obj: ItemServerType,
    ): Boolean {
        if (!exchange(player, inv, take = listOf(some(obj)), give = emptyList())) return false
        player.mounted = player.mounted or (1 shl trophy.line)
        return true
    }
}
