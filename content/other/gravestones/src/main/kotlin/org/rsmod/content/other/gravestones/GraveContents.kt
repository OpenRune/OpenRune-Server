package org.rsmod.content.other.gravestones

import org.rsmod.api.death.stackDeathLoot
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

/**
 * Adds [items] to [grave] and sorts it by value, most valuable first, the order the client's fee
 * bands expect. The grave stacks everything like a bank (two 4-dose staminas in one slot). Returns
 * what doesn't fit: the part of a stack past `Int.MAX_VALUE`, and the least
 * valuable slots past the grave's size.
 */
internal fun storeInGrave(grave: Inventory, items: List<InvObj>, value: (InvObj) -> Long): List<InvObj> {
    val (held, unheld) = stackDeathLoot(
        grave.filterNotNull { true } + items,
        grave.size,
        stackStatefulItems = true,
        value = value,
    )
    grave.fillNulls()
    for ((slot, obj) in held.withIndex()) grave[slot] = obj
    return unheld
}
