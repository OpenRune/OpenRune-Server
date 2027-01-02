package org.rsmod.api.invtx

import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.objtx.TransactionInventory
import org.rsmod.objtx.TransactionObj

public data class InvVarsDelta(
    val inv: Inventory,
    val obj: Int,
    val previousVars: Int,
    val vars: Int,
)

/**
 * Published when a player-owned obj keeps its id and count but its [InvObj.vars] change, such as a
 * charge update. Quantity provenance is unchanged.
 */
public class PlayerInvVarsChangedEvent(
    override val player: Player,
    public val deltas: List<InvVarsDelta>,
) : UnboundEvent, PlayerEvent

internal fun Player.publishInventoryVarsChanged(
    inventory: Inventory,
    obj: InvObj,
    previousVars: Int,
) {
    val bus = cachedEventBus ?: return
    if (publishing || bus.unbound[PlayerInvVarsChangedEvent::class.java] == null) {
        return
    }
    publishing = true
    try {
        bus.publish(
            PlayerInvVarsChangedEvent(
                this,
                listOf(InvVarsDelta(inventory, obj.id, previousVars, obj.vars)),
            ),
        )
    } finally {
        publishing = false
    }
}

internal fun varsDeltas(
    inventories: List<TransactionInventory<InvObj>>,
): Map<Player, List<InvVarsDelta>> {
    val result = LinkedHashMap<Player, MutableList<InvVarsDelta>>()
    for (transactionInv in inventories) {
        val inv = transactionInv.source as? Inventory ?: continue
        if (inv.type.dummyInv) continue
        val player = inv.owner ?: continue
        val deltas = result.getOrPut(player) { ArrayList() }
        deltas += invVarsChanges(inv, transactionInv.output, transactionInv.image)
    }
    return result
}

internal fun invVarsChanges(
    inventory: Inventory,
    before: Array<InvObj?>,
    after: Array<TransactionObj?>,
): List<InvVarsDelta> {
    val deltas = ArrayList<InvVarsDelta>()
    for (slot in before.indices) {
        val old = before[slot] ?: continue
        val new = after[slot] ?: continue
        if (old.id != new.id || old.count != new.count || old.vars == new.vars) {
            continue
        }
        deltas += InvVarsDelta(inventory, old.id, old.vars, new.vars)
    }
    return deltas
}
