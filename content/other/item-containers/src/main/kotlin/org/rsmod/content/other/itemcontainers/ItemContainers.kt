package org.rsmod.content.other.itemcontainers

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.ItemContainersRow
import org.rsmod.game.entity.Player

object ItemContainers {
    val all: List<ItemContainer> by lazy { ItemContainersRow.all().map(ItemContainer::from) }

    fun forObj(obj: String): ItemContainer? = all.firstOrNull { it.closed == obj || it.open == obj }

    /** The open container in [player]'s inventory that has room for [obj], if any. */
    fun openAccepting(player: Player, obj: String): ItemContainer? =
        all.firstOrNull { container ->
            val slot = container.slot(obj) ?: return@firstOrNull false
            container.open in player.inv && container.freeSpace(player, slot) > 0
        }

    fun name(obj: String): String =
        ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ))?.name?.lowercase() ?: obj
}

/** Moves every storable obj in [only] (default: all) from the inventory into [container]. */
fun ProtectedAccess.fillContainer(
    container: ItemContainer,
    only: List<ItemContainer.Slot> = container.slots,
): Int {
    var filled = 0
    var held = false
    for (slot in only) {
        val physical = inv.physicalCount(slot.obj)
        if (physical <= 0) {
            continue
        }
        held = true
        val amount = minOf(physical, container.freeSpace(player, slot))
        if (amount <= 0) {
            continue
        }
        if (invDel(inv, slot.obj, amount, ignoreVirtualStorage = true).failure) {
            continue
        }
        filled += container.add(player, slot, amount)
    }
    val name = ItemContainers.name(container.closed)
    when {
        filled > 0 -> mes("You fill your $name.")
        held -> mes("Your $name cannot hold any more of those.")
        else -> mes("You don't have anything to put in your $name.")
    }
    return filled
}

/** Moves as much of [container]'s contents as fits back into the inventory, in slot order. */
fun ProtectedAccess.emptyContainer(container: ItemContainer): Int {
    val name = ItemContainers.name(container.closed)
    if (container.total(player) == 0) {
        mes("The $name is empty.")
        return 0
    }
    var emptied = 0
    for (slot in container.slots) {
        val amount = minOf(container.stored(player, slot), inv.freeSpace())
        if (amount <= 0) {
            continue
        }
        val added =
            invAdd(inv, slot.obj, amount, strict = false, ignoreVirtualStorage = true).completed()
        emptied += container.remove(player, slot, added)
    }
    if (container.total(player) > 0) {
        mes("You don't have enough inventory space to empty the $name.")
    }
    return emptied
}

fun ProtectedAccess.checkContainer(container: ItemContainer) {
    val name = ItemContainers.name(container.closed)
    if (container.total(player) == 0) {
        mes("The $name is empty.")
        return
    }
    mes("You look in your $name and see:")
    for (slot in container.slots) {
        val stored = container.stored(player, slot)
        if (stored > 0) {
            mes("$stored x ${ItemContainers.name(slot.obj).replaceFirstChar { it.uppercase() }}")
        }
    }
}
