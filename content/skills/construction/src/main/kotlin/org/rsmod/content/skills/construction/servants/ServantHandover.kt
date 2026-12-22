package org.rsmod.content.skills.construction.servants

import org.rsmod.api.invtx.invTransfer
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

internal fun handBackHeldItems(
    player: Player,
    held: Inventory,
    into: Inventory,
    overflow: Inventory?,
): Boolean {
    var usedOverflow = false
    for (slot in held.indices.reversed()) {
        val obj = held[slot] ?: continue
        player.invTransfer(from = held, fromSlot = slot, count = obj.count, into = into, strict = false)
        val remaining = held[slot] ?: continue
        if (overflow == null) continue
        val banked =
            player.invTransfer(
                from = held,
                fromSlot = slot,
                count = remaining.count,
                into = overflow,
                strict = false,
            )
        if (banked.success) usedOverflow = true
    }
    return usedOverflow
}
