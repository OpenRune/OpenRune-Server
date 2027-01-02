package org.rsmod.api.death

import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

public fun interface DeathLossListener {
    public fun onLoss(player: Player, itemId: Int, quantity: Int, fate: String)
}

public object DeathLossTracker {
    @Volatile
    public var listener: DeathLossListener? = null

    public fun lost(player: Player, items: List<InvObj>, fate: String) {
        val current = listener ?: return
        for (item in items) {
            if (item.count <= 0) continue
            current.onLoss(player, item.id, item.count, fate)
        }
    }

    public fun stored(lost: List<InvObj>, dropped: List<InvObj>): List<InvObj> {
        val leftover = LinkedHashMap<Pair<Int, Int>, Int>()
        for (item in dropped) {
            val key = item.id to item.vars
            leftover[key] = (leftover[key] ?: 0) + item.count
        }
        val stored = ArrayList<InvObj>()
        for (item in lost) {
            val key = item.id to item.vars
            val dropLeft = leftover[key] ?: 0
            val droppedCount = minOf(item.count, dropLeft)
            leftover[key] = dropLeft - droppedCount
            val kept = item.count - droppedCount
            if (kept > 0) {
                stored += item.copy(count = kept)
            }
        }
        return stored
    }
}
