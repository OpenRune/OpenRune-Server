package org.rsmod.content.skills.construction.servants

import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

internal data class ObjCount(val obj: Int, val count: Int)

/**
 * Takes [cost] from [from] and hands [goods] to the servant in a single transaction, so a trip
 * that cannot be paid for or carried leaves both inventories exactly as they were.
 */
internal fun loadServant(
    player: Player,
    from: Inventory,
    held: Inventory,
    cost: List<ObjCount>,
    goods: ObjCount,
): Boolean {
    if (goods.count <= 0 || cost.any { it.count <= 0 }) return false
    val result =
        player.invTransaction(from, held) {
            val source = select(from)
            val servant = select(held)
            for (item in cost) {
                delete {
                    this.from = source
                    obj = item.obj
                    strictCount = item.count
                }
            }
            insert {
                into = servant
                obj = goods.obj
                strictCount = goods.count
            }
        }
    return result.success
}
