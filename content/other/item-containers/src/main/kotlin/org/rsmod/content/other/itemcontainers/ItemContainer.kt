package org.rsmod.content.other.itemcontainers

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.ItemContainersRow
import org.rsmod.game.entity.Player

data class ItemContainer(
    val closed: String,
    val open: String,
    val capacity: Int,
    val slots: List<Slot>,
) {
    data class Slot(val obj: String, val varbit: String)

    fun slot(obj: String): Slot? = slots.firstOrNull { it.obj == obj }

    fun stored(player: Player, slot: Slot): Int = player.vars[slot.varbit]

    fun total(player: Player): Int = slots.sumOf { stored(player, it) }

    fun freeSpace(player: Player, slot: Slot): Int =
        (capacity - stored(player, slot)).coerceAtLeast(0)

    fun add(player: Player, slot: Slot, amount: Int): Int {
        val added = minOf(amount, freeSpace(player, slot)).coerceAtLeast(0)
        if (added > 0) {
            VarPlayerIntMapSetter.set(player, slot.varbit, stored(player, slot) + added)
        }
        return added
    }

    fun remove(player: Player, slot: Slot, amount: Int): Int {
        val removed = minOf(amount, stored(player, slot)).coerceAtLeast(0)
        if (removed > 0) {
            VarPlayerIntMapSetter.set(player, slot.varbit, stored(player, slot) - removed)
        }
        return removed
    }

    companion object {
        fun from(row: ItemContainersRow): ItemContainer {
            val objs = row.contents.map { it.internalName }
            val varbits = row.storage.map { RSCM.getReverseMapping(RSCMType.VARBIT, it) }
            check(objs.size == varbits.size) { "Item container row ${row.rowId} is misaligned." }
            return ItemContainer(
                closed = row.closed.internalName,
                open = row.open.internalName,
                capacity = row.capacity,
                slots = objs.zip(varbits, ::Slot),
            )
        }
    }
}
