package org.rsmod.api.death

import org.rsmod.api.invtx.InvDelta
import org.rsmod.api.invtx.publishInventoryChanged
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryMutationObserverHolder

public object DeathInventoryNet {
    public fun snapshot(player: Player): Map<Inventory, Map<Int, Int>> {
        val counts = LinkedHashMap<Inventory, Map<Int, Int>>()
        counts[player.inv] = countsOf(player.inv)
        counts[player.worn] = countsOf(player.worn)
        return counts
    }

    public fun <T> unobserved(action: () -> T): T =
        InventoryMutationObserverHolder.withoutObservation(action)

    public fun publishNet(player: Player, before: Map<Inventory, Map<Int, Int>>) {
        val deltas = ArrayList<InvDelta>()
        for ((inventory, previous) in before) {
            val current = countsOf(inventory)
            val ids = previous.keys + current.keys
            for (id in ids) {
                val delta = (current[id] ?: 0) - (previous[id] ?: 0)
                if (delta != 0) {
                    deltas += InvDelta(inventory, id, delta)
                }
            }
        }
        player.publishInventoryChanged(deltas)
    }

    public fun countsOf(inventory: Inventory): Map<Int, Int> {
        val totals = LinkedHashMap<Int, Int>()
        for (obj in inventory) {
            if (obj == null) continue
            totals[obj.id] = (totals[obj.id] ?: 0) + obj.count
        }
        return totals
    }

    public fun net(before: Map<Int, Int>, after: Map<Int, Int>): Map<Int, Int> {
        val ids = before.keys + after.keys
        val deltas = LinkedHashMap<Int, Int>()
        for (id in ids) {
            val delta = (after[id] ?: 0) - (before[id] ?: 0)
            if (delta != 0) {
                deltas[id] = delta
            }
        }
        return deltas
    }
}
