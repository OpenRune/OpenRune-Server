package org.rsmod.content.other.gravestones

import dev.openrune.definition.type.ObjStackability
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj

/**
 * Adds [items] to [grave] and sorts it by value, most valuable first, the order the client's fee
 * bands expect. The grave stacks everything like a bank (two 4-dose staminas in one slot). Returns
 * what doesn't fit: the part of a stack past `Int.MAX_VALUE`, and the least
 * valuable slots past the grave's size.
 */
internal fun storeInGrave(grave: Inventory, items: List<InvObj>, value: (InvObj) -> Long): List<InvObj> =
    storeStacked(grave, items) { stacks -> stacks.sortedByDescending(value) }

/**
 * Adds [items], lost on [player]'s death, to a retrieval service's [storage] in the order they were
 * carried, inventory first. Has to run before the death clears what the player carried. Stacks
 * everything and returns what doesn't fit, like a grave.
 */
fun storeForRetrieval(player: Player, storage: Inventory, items: List<InvObj>): List<InvObj> {
    val carried = player.inv.filterNotNull { true } + player.worn.filterNotNull { true }
    val ordered = items.sortedBy { carried.indexOf(it).toUInt() }
    return storeStacked(storage, ordered) { it }
}

/**
 * How many of a grouped [obj] one transfer may take: a transfer copies one obj's vars, and it
 * looks for objs that never stack in separate slots.
 */
internal fun transferCount(obj: InvObj): Int =
    if (obj.vars != 0 || getInvObj(obj).stacks == ObjStackability.Never) 1 else obj.count

private fun storeStacked(
    storage: Inventory,
    items: List<InvObj>,
    order: (List<InvObj>) -> List<InvObj>,
): List<InvObj> {
    val stacks = mutableListOf<InvObj>()
    val unheld = mutableListOf<InvObj>()
    for (obj in storage.filterNotNull { true } + items) {
        val index = stacks.indexOfFirst { it.id == obj.id && it.vars == obj.vars }
        if (index == -1) {
            stacks += obj
            continue
        }
        val stack = stacks[index]
        val total = stack.count.toLong() + obj.count
        val held = total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        stacks[index] = stack.copy(count = held)
        if (total > held) {
            unheld += obj.copy(count = (total - held).toInt())
        }
    }
    storage.fillNulls()
    for ((slot, obj) in order(stacks).withIndex()) {
        if (slot >= storage.size) {
            unheld += obj
            continue
        }
        storage[slot] = obj
    }
    return unheld
}

/**
 * Adds to [office] only the [items] that fit beside what it already holds, deleting and displacing
 * nothing. Returns the rest.
 */
internal fun addWithoutDiscarding(office: Inventory, items: List<InvObj>): List<InvObj> {
    val unheld = mutableListOf<InvObj>()
    for (obj in items) {
        val stack = office.indices.firstOrNull { office[it]?.let { held -> held.id == obj.id && held.vars == obj.vars } == true }
        val slot = stack ?: office.indices.firstOrNull { office[it] == null }
        if (slot == null) {
            unheld += obj
            continue
        }
        val held = office[slot]?.count ?: 0
        val total = held.toLong() + obj.count
        val count = total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        office[slot] = obj.copy(count = count)
        if (total > count) {
            unheld += obj.copy(count = (total - count).toInt())
        }
    }
    return unheld
}
