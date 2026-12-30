package org.rsmod.content.drops

import org.rsmod.game.entity.Player

private val POUCHES_BY_SIZE =
    listOf(
        listOf("obj.rcu_pouch_small"),
        listOf("obj.rcu_pouch_medium", "obj.rcu_pouch_medium_degrade"),
        listOf("obj.rcu_pouch_large", "obj.rcu_pouch_large_degrade"),
        listOf("obj.rcu_pouch_giant", "obj.rcu_pouch_giant_degrade"),
    )

private val COLOSSAL_POUCHES = listOf("obj.rcu_pouch_colossal", "obj.rcu_pouch_colossal_degrade")

public fun Player.isNextAbyssalPouch(pouch: String): Boolean {
    if (COLOSSAL_POUCHES.any(::hasObjInInventoryOrBank)) {
        return false
    }
    val missing = POUCHES_BY_SIZE.firstOrNull { it.none(::hasObjInInventoryOrBank) }
    return missing != null && pouch in missing
}
