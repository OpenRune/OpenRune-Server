package org.rsmod.content.skills.construction.servants

import org.rsmod.api.invtx.invTransfer
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/**
 * Empties the servant's carried items into [into], sending whatever will not fit to [overflow].
 *
 * Each slot moves as its own transaction and nothing is deleted up front, so a destination that
 * fills part-way through leaves the remainder with the servant instead of destroying it. Returns
 * true if anything had to go to [overflow].
 */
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
