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

internal fun restoredPhase(held: Inventory, tripsUntilPay: Int): ServantState.Phase =
    when {
        held.isNotEmpty() -> ServantState.Phase.AwaitingPickup
        tripsUntilPay <= 0 -> ServantState.Phase.AwaitingPayment
        else -> ServantState.Phase.Idle
    }

internal fun depositSlots(player: Player, inv: Inventory, bank: Inventory, slots: List<Int>): Boolean {
    for (slot in slots) {
        val obj = inv[slot] ?: continue
        player.invTransfer(
            from = inv,
            fromSlot = slot,
            count = obj.count,
            into = bank,
            strict = false,
            uncert = true,
        )
    }
    return slots.all { inv[it] == null }
}
