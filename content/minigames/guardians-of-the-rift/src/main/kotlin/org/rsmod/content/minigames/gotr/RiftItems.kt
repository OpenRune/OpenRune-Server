package org.rsmod.content.minigames.gotr

import dev.openrune.ServerCacheManager
import org.rsmod.api.invtx.invDel
import org.rsmod.api.table.GotrCellRow
import org.rsmod.content.skills.runecrafting.essencepouch.EssencePouch
import org.rsmod.game.entity.Player

internal object RiftItems {
    const val FRAGMENT = "obj.gotr_guardian_fragment"
    const val ESSENCE = "obj.gotr_guardian_essence"
    const val ELEMENTAL_STONE = "obj.gotr_guardian_stone_elemental"
    const val CATALYTIC_STONE = "obj.gotr_guardian_stone_catalytic"
    const val POLYELEMENTAL_STONE = "obj.gotr_guardian_stone_polyelemental"
    const val POLYCATALYTIC_STONE = "obj.gotr_guardian_stone_polycatalytic"
    const val UNCHARGED_CELL = "obj.gotr_cell_uncharged"

    val stones =
        listOf(ELEMENTAL_STONE, CATALYTIC_STONE, POLYELEMENTAL_STONE, POLYCATALYTIC_STONE)

    val cells: List<GotrCellRow> = GotrCellRow.all().sortedBy { it.tier }

    private val lostWhenPortalsClose = stones + FRAGMENT + cells.map { it.cellGameval }
    private val lostWhenGameStarts = RiftMap.portals.map { it.talismanGameval }

    fun nameOf(obj: String): String = checkNotNull(ServerCacheManager.getItem(obj)).name

    fun chargedCell(player: Player): GotrCellRow? =
        cells.lastOrNull { player.inv.count(it.cellGameval) > 0 }

    fun removeWhenPortalsClose(player: Player) {
        lostWhenPortalsClose.forEach { player.removeAll(it) }
    }

    fun removeWhenGameStarts(player: Player) {
        lostWhenGameStarts.forEach { player.removeAll(it) }
        player.removeAll(ESSENCE)
        val pouched = EssencePouch.storedAmountForType(player, ESSENCE)
        if (pouched > 0) {
            EssencePouch.removeStoredForType(player, ESSENCE, pouched)
        }
    }

    fun removeWhenLeaving(player: Player) {
        removeWhenPortalsClose(player)
        removeWhenGameStarts(player)
        player.removeAll(UNCHARGED_CELL)
    }

    private fun Player.removeAll(obj: String) {
        val held = inv.physicalCount(obj)
        if (held > 0) {
            invDel(inv, obj, held)
        }
    }
}
