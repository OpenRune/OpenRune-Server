package org.rsmod.content.other.itemcontainers

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.inv.storage.VirtualStorage
import org.rsmod.api.inv.storage.VirtualStorageTracking
import org.rsmod.api.inv.storage.mutate
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.ItemContainersRow
import org.rsmod.game.entity.Player

data class ItemContainer(
    val closed: String,
    val open: String,
    val capacity: Int,
    val slots: List<Slot>,
) : VirtualStorage {
    override val storeName: String
        get() = storeName()

    init {
        VirtualStorageTracking.register(this)
    }

    data class Slot(val obj: String, val varbit: String)

    fun slot(obj: String): Slot? = slots.firstOrNull { it.obj == obj }

    fun stored(player: Player, slot: Slot): Int = player.vars[slot.varbit]

    fun total(player: Player): Int = slots.sumOf { stored(player, it) }

    override fun snapshot(player: Player): Map<Int, Int> =
        slots.mapNotNull { slot ->
            val amount = stored(player, slot)
            if (amount > 0) slot.obj.asRSCM(RSCMType.OBJ) to amount else null
        }.toMap()

    fun freeSpace(player: Player, slot: Slot): Int =
        (capacity - stored(player, slot)).coerceAtLeast(0)

    fun add(player: Player, slot: Slot, amount: Int): Int =
        mutate(player) {
            val added = minOf(amount, freeSpace(player, slot)).coerceAtLeast(0)
            if (added > 0) {
                VarPlayerIntMapSetter.set(player, slot.varbit, stored(player, slot) + added)
            }
            added
        }

    fun remove(player: Player, slot: Slot, amount: Int): Int =
        mutate(player) {
            val removed = minOf(amount, stored(player, slot)).coerceAtLeast(0)
            if (removed > 0) {
                VarPlayerIntMapSetter.set(player, slot.varbit, stored(player, slot) - removed)
            }
            removed
        }

    fun storeName(): String =
        when (closed) {
            "obj.gem_bag" -> "gem_bag"
            "obj.gem_pouch" -> "gem_pouch"
            "obj.gem_satchel" -> "gem_satchel"
            "obj.gem_tote" -> "gem_tote"
            "obj.gem_sack" -> "gem_sack"
            "obj.slayer_herb_sack" -> "herb_sack"
            "obj.slayer_herb_sack_silk" -> "herb_sack_silk"
            else -> "item_container"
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
