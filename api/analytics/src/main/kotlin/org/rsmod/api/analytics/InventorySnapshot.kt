package org.rsmod.api.analytics

import org.rsmod.game.inv.Inventory

public object InventorySnapshot {
    public fun counts(inventory: Inventory): Map<Int, Int> {
        val totals = LinkedHashMap<Int, Int>()
        for (obj in inventory) {
            if (obj == null) continue
            totals[obj.id] = (totals[obj.id] ?: 0) + obj.count
        }
        return totals
    }

    public fun payload(characterId: Int, containers: Map<String, Map<Int, Int>>): String =
        buildString {
            append("{\"characterId\":").append(characterId).append(",\"containers\":{")
            var firstContainer = true
            for ((name, items) in containers) {
                if (items.isEmpty()) continue
                if (!firstContainer) append(',')
                firstContainer = false
                append('"').append(escapeJson(name)).append("\":{")
                var firstItem = true
                for ((itemId, quantity) in items) {
                    if (quantity == 0) continue
                    if (!firstItem) append(',')
                    firstItem = false
                    append('"').append(itemId).append("\":").append(quantity)
                }
                append('}')
            }
            append("}}")
        }
}
